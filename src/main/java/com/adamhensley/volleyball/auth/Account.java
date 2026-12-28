package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.media.Schema;

/** The signed-in person, and what they may do. */
public record Account(
        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Permanent ID of the account",
                example = "Xk2pQ9vLr3TzWb7NfY1cHd5sJgA2")
        String id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Sam Rivera")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "sam@example.com")
        String email,

        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Can keep a player list and run events. Always true for an admin.")
        boolean director,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Can approve and remove directors")
        boolean admin,

        @Schema(description = "Their request to be a director. Left out if they haven't asked.")
        RequestStatus directorRequest,

        @Schema(
                description = "The company they run events as. Left out if they haven't named one.",
                example = "Sunset Volleyball Co.")
        String companyName) {}
