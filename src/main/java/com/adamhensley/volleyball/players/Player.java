package com.adamhensley.volleyball.players;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.UUID;

/** Someone on an organizer's player list, who can be picked for any of their events. */
public record Player(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Sam Rivera")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Gender gender,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Skill, from 1 to 5", example = "3.5")
        BigDecimal rating) {}
