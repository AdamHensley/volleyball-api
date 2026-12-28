package com.adamhensley.volleyball.brackets;

import com.adamhensley.volleyball.auth.SecurityConfig;
import com.adamhensley.volleyball.brackets.BracketRepository.RankedTeam;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The bracket of one of the signed-in organizer's events. Someone else's event is reported as not found. */
@RestController
@RequestMapping(path = "/api/v1/competitions/{competitionId}/bracket", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Brackets")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Not a director", content = @Content)
@ApiResponse(responseCode = "404", description = "Not one of your events", content = @Content)
public class BracketController {

    private final BracketRepository brackets;

    BracketController(BracketRepository brackets) {
        this.brackets = brackets;
    }

    @GetMapping
    @Transactional
    @Operation(operationId = "getBracket", summary = "An event's bracket, published or not")
    @ApiResponse(responseCode = "200", description = "The bracket", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "204", description = "The event has no bracket yet", content = @Content)
    public ResponseEntity<Bracket> getBracket(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @PathVariable UUID competitionId) {
        checkOwner(token, competitionId);
        return brackets.find(competitionId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    @Operation(
            operationId = "makeBracket",
            summary = "Make an event's bracket",
            description = "Replaces the one there was, if any. Only you can see it until you publish it. Adding or"
                    + " removing a team removes the bracket, and moving players between teams keeps it.")
    @ApiResponse(responseCode = "200", description = "Made", useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "Invalid details, or a team that is repeated or isn't in the event",
            content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "The bracket is published. Unpublish it first.",
            content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "Not enough teams have players. The detail says so, for showing to the organizer.",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    public Bracket makeBracket(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token,
            @PathVariable UUID competitionId,
            @Valid @RequestBody BracketRequest request) {
        checkOwner(token, competitionId);
        if (brackets.find(competitionId).filter(Bracket::published).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        List<RankedTeam> teams = brackets.findTeams(competitionId);
        List<Integer> ranked = request.teamNumbers() == null ? rank(teams) : check(request.teamNumbers(), teams);
        brackets.replace(competitionId, request.elimination(), FirstRound.seed(ranked));
        return brackets.find(competitionId).orElseThrow();
    }

    @PutMapping("/publication")
    @Transactional
    @Operation(
            operationId = "publishBracket",
            summary = "Publish an event's bracket",
            description = "Anyone with the event's code can then see the bracket and who is on each team.")
    @ApiResponse(responseCode = "200", description = "Published", useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "422",
            description = "There is no bracket, or a team in it has no players. The detail says which, for showing to"
                    + " the organizer.",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    public Bracket publishBracket(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @PathVariable UUID competitionId) {
        checkOwner(token, competitionId);
        Bracket bracket = brackets.find(competitionId)
                .orElseThrow(() -> new BracketException("Make the bracket before you publish it."));
        checkPlayers(bracket, brackets.findTeams(competitionId));
        brackets.setPublished(competitionId, true);
        return brackets.find(competitionId).orElseThrow();
    }

    @DeleteMapping("/publication")
    @Transactional
    @Operation(
            operationId = "unpublishBracket",
            summary = "Hide an event's bracket and teams again",
            description = "Keeps the bracket, so that it can be published again.")
    @ApiResponse(responseCode = "200", description = "Hidden", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "204", description = "The event has no bracket", content = @Content)
    public ResponseEntity<Bracket> unpublishBracket(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @PathVariable UUID competitionId) {
        checkOwner(token, competitionId);
        brackets.setPublished(competitionId, false);
        return getBracket(token, competitionId);
    }

    @ExceptionHandler
    ProblemDetail explain(BracketException problem) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, problem.getMessage());
    }

    private void checkOwner(Jwt token, UUID competitionId) {
        if (!brackets.lockCompetition(token.getSubject(), competitionId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private static List<Integer> rank(List<RankedTeam> teams) {
        List<Integer> ranked = teams.stream()
                .filter(team -> !team.isEmpty())
                .sorted(RankedTeam.BEST_FIRST)
                .map(RankedTeam::number)
                .toList();
        if (ranked.size() < 2) {
            throw new BracketException("A bracket needs at least 2 teams with players.");
        }
        return ranked;
    }

    private static List<Integer> check(List<Integer> teamNumbers, List<RankedTeam> teams) {
        Set<Integer> chosen = new HashSet<>(teamNumbers);
        Set<Integer> existing = teams.stream().map(RankedTeam::number).collect(Collectors.toSet());
        if (chosen.size() < teamNumbers.size() || !existing.containsAll(chosen)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return teamNumbers;
    }

    private static void checkPlayers(Bracket bracket, List<RankedTeam> teams) {
        Set<Integer> playing = bracket.matches().stream()
                .flatMap(match -> Stream.of(match.first(), match.second()))
                .map(Entry::team)
                .collect(Collectors.toSet());
        teams.stream()
                .filter(team -> team.isEmpty() && playing.contains(team.number()))
                .findFirst()
                .ifPresent(team -> {
                    throw new BracketException("Team %d has no players.".formatted(team.number()));
                });
    }
}
