package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * The signed-in person, as described by their Firebase ID token.
 */
public record Organizer(
        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Permanent ID of the account",
                example = "Xk2pQ9vLr3TzWb7NfY1cHd5sJgA2")
        String id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Sam Rivera")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "sam@example.com")
        String email) {

    public static Organizer from(Jwt token) {
        String email = token.getClaimAsString("email");
        String name = token.getClaimAsString("name");
        // Accounts that sign in with an emailed link have no name.
        return new Organizer(token.getSubject(), name != null ? name : email, email);
    }
}
