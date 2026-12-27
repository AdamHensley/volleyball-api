package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Someone who is a director or asked to be one, as an admin sees them. */
public record DirectorAccount(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Xk2pQ9vLr3TzWb7NfY1cHd5sJgA2")
        String accountId,

        @Schema(description = "Left out for directors from before approval was needed, who never asked")
        String name,

        @Schema(description = "Left out for directors from before approval was needed, who never asked")
        String email,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "APPROVED for every current director")
        RequestStatus status,

        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "When they became a director, or when they asked if they aren't one")
        Instant since) {}
