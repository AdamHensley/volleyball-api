package com.adamhensley.volleyball.teams;

import com.adamhensley.volleyball.auth.SecurityConfig;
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
import java.util.Random;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The teams in one of the signed-in organizer's events. Someone else's event is reported as not found. */
@RestController
@RequestMapping(path = "/api/v1/competitions/{competitionId}/teams", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Teams")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Not a director", content = @Content)
@ApiResponse(responseCode = "404", description = "Not one of your events", content = @Content)
public class TeamController {

    private final TeamRepository teams;

    TeamController(TeamRepository teams) {
        this.teams = teams;
    }

    @GetMapping
    @Transactional
    @Operation(operationId = "getTeams", summary = "An event's teams")
    @ApiResponse(responseCode = "200", description = "The teams", useReturnTypeSchema = true)
    public Lineup getTeams(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @PathVariable UUID competitionId) {
        checkOwner(token, competitionId);
        return new Lineup(teams.findAll(competitionId));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    @Operation(
            operationId = "replaceTeams",
            summary = "Replace an event's teams",
            description = "Accepts teams that break the event's team size or coed mix, so that unfinished ones can be"
                    + " saved. Teams are numbered in the order given. A different number of teams removes the event's"
                    + " bracket, because teams can then get other numbers.")
    @ApiResponse(responseCode = "200", description = "Replaced", useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "Invalid details, a player who is on two teams, or one who isn't on your list",
            content = @Content)
    @ApiResponse(
            responseCode = "409",
            description = "The number of teams can't change while the bracket is published",
            content = @Content)
    public Lineup replaceTeams(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token,
            @PathVariable UUID competitionId,
            @Valid @RequestBody Lineup lineup) {
        checkOwner(token, competitionId);
        List<UUID> playerIds = lineup.playerIds();
        boolean repeated = new HashSet<>(playerIds).size() < playerIds.size();
        if (repeated || !teams.lockPlayers(token.getSubject(), playerIds)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (teams.count(competitionId) != lineup.teams().size()) {
            if (teams.hasPublishedBracket(competitionId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            teams.removeBracket(competitionId);
        }
        teams.replaceAll(competitionId, lineup.teams());
        return new Lineup(teams.findAll(competitionId));
    }

    @PostMapping(path = "/balanced", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "balanceTeams",
            summary = "Suggest balanced teams",
            description = "Splits the players into full teams with the event's size and coed mix, and with total skill"
                    + " as even as it can get. Saves nothing. Asking again can give different teams.")
    @ApiResponse(
            responseCode = "200",
            description = "Teams with every player on one of them",
            useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description = "Invalid details, or a player who isn't on your list",
            content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "The players can't fill the teams. The detail says why, for showing to the organizer.",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    public Lineup balanceTeams(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token,
            @PathVariable UUID competitionId,
            @Valid @RequestBody Roster roster) {
        TeamMix mix = teams.findMix(token.getSubject(), competitionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        List<RatedPlayer> players = teams.findPlayers(token.getSubject(), roster.playerIds());
        if (players.size() < roster.playerIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return new Lineup(TeamBalancer.balance(players, mix, new Random()).stream()
                .map(team -> new Team(team.stream().map(RatedPlayer::id).toList()))
                .toList());
    }

    @ExceptionHandler
    ProblemDetail explain(RosterException problem) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, problem.getMessage());
    }

    private void checkOwner(Jwt token, UUID competitionId) {
        if (!teams.lockCompetition(token.getSubject(), competitionId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
