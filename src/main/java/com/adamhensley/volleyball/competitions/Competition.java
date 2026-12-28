package com.adamhensley.volleyball.competitions;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;

/** An event that an organizer runs. Anyone with the join code can read all of this. */
public record Competition(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) CompetitionType type,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Saturday Sunset 4s")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate startsOn,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Format format,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Follows the format", example = "4")
        int teamSize,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Division division,

        @Schema(description = "Only for coed") CoedMix coedMix,

        @Schema(
                description = "Opens the event without an account. Left out once the event is over.",
                example = "K7MP2XQ9")
        String joinCode,

        @Schema(
                description = "The company that runs it. Left out if its organizer hasn't named one.",
                example = "Sunset Volleyball Co.")
        String companyName) {}
