package com.adamhensley.volleyball.competitions;

import com.adamhensley.volleyball.auth.SecurityConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The signed-in organizer's events. Someone else's event is reported as not found. */
@RestController
@RequestMapping(path = "/api/v1/competitions", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Competitions")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Not a director", content = @Content)
public class CompetitionController {

    private final CompetitionRepository competitions;

    CompetitionController(CompetitionRepository competitions) {
        this.competitions = competitions;
    }

    @GetMapping
    @Operation(operationId = "listCompetitions", summary = "Your events, latest date first")
    @ApiResponse(responseCode = "200", description = "Your events", useReturnTypeSchema = true)
    public List<Competition> listCompetitions(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return competitions.findAll(token.getSubject());
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createCompetition", summary = "Create an event")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description =
                    "Invalid details, a coed mix that doesn't fit the format, or a start time without a time zone",
            content = @Content)
    public Competition createCompetition(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token,
            @Valid @RequestBody CompetitionRequest competition) {
        check(competition);
        return competitions.create(token.getSubject(), competition);
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "updateCompetition", summary = "Change an event")
    @ApiResponse(responseCode = "200", description = "Changed", useReturnTypeSchema = true)
    @ApiResponse(
            responseCode = "400",
            description =
                    "Invalid details, a coed mix that doesn't fit the format, or a start time without a time zone",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "Not one of your events", content = @Content)
    public Competition updateCompetition(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token,
            @PathVariable UUID id,
            @Valid @RequestBody CompetitionRequest competition) {
        check(competition);
        return competitions.update(token.getSubject(), id, competition).orElseThrow(CompetitionController::notFound);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteCompetition", summary = "Remove an event")
    @ApiResponse(responseCode = "204", description = "Removed")
    @ApiResponse(responseCode = "404", description = "Not one of your events", content = @Content)
    public void deleteCompetition(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        if (!competitions.delete(token.getSubject(), id)) {
            throw notFound();
        }
    }

    private static void check(CompetitionRequest competition) {
        if (!competition.hasValidMix() || !competition.hasValidStart()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
