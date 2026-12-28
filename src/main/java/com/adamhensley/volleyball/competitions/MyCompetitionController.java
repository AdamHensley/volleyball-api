package com.adamhensley.volleyball.competitions;

import com.adamhensley.volleyball.auth.SecurityConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The events that the signed-in person plays in. */
@RestController
@RequestMapping(path = "/api/v1/me/competitions", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Player profiles")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
public class MyCompetitionController {

    private final CompetitionRepository competitions;

    MyCompetitionController(CompetitionRepository competitions) {
        this.competitions = competitions;
    }

    @GetMapping
    @Operation(
            operationId = "listMyCompetitions",
            summary = "The events you play in, latest date first",
            description = "Every upcoming and past event where a director put your profile on a team. Doesn't say"
                    + " which team.")
    @ApiResponse(responseCode = "200", description = "The events", useReturnTypeSchema = true)
    public List<Competition> listMyCompetitions(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return competitions.findAllWithPlayer(token.getSubject());
    }
}
