package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * The signed-in person, as described by their Google ID token.
 */
public record Organizer(
        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Google's permanent ID for the account",
                example = "110169484474386276334")
        String id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Sam Rivera")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "sam@example.com")
        String email) {

    public static Organizer from(Jwt token) {
        String email = token.getClaimAsString("email");
        String name = token.getClaimAsString("name");
        // Google doesn't promise a name in every token.
        return new Organizer(token.getSubject(), name != null ? name : email, email);
    }
}
