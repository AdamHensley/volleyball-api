package com.adamhensley.volleyball.status;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Basic service information, used by the client to confirm it can reach the API.
 */
public record StatusResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "volleyball-api")
        String service,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "0.1.0")
        String version,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "UP")
        String status) {}
