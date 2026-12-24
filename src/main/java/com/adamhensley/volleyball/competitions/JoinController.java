package com.adamhensley.volleyball.competitions;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Opens an event for players and spectators, who have its code but no account. */
@RestController
@RequestMapping(path = "/api/v1/join", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Competitions")
public class JoinController {

    private final CompetitionRepository competitions;

    JoinController(CompetitionRepository competitions) {
        this.competitions = competitions;
    }

    @GetMapping("/{code}")
    @Operation(
            operationId = "joinCompetition",
            summary = "The event with this code",
            description = "Needs no sign-in. Ignores case, spaces and dashes in the code.")
    @ApiResponse(responseCode = "200", description = "The event", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No such code, or the event is over", content = @Content)
    public Competition joinCompetition(@PathVariable String code) {
        String plainCode = code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        return competitions
                .findByJoinCode(plainCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
