package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/me", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Sign-in")
public class MeController {

    @GetMapping
    @Operation(operationId = "getMe", summary = "The signed-in organizer")
    @SecurityRequirement(name = SecurityConfig.GOOGLE_SIGN_IN)
    @ApiResponse(responseCode = "200", description = "Signed in", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
    public Organizer getMe(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return Organizer.from(token);
    }
}
