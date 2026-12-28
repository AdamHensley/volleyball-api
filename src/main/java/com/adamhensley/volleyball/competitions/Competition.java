package com.adamhensley.volleyball.competitions;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

/** An event that an organizer runs. Anyone with the join code can read all of this. */
public record Competition(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) CompetitionType type,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Saturday Sunset 4s")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate startsOn,

        @Schema(
                type = "string",
                format = "time",
                description = "On the clock where the event is. Left out if the organizer hasn't set one.",
                example = "09:00:00")
        LocalTime startTime,

        @Schema(type = "string", description = "Only with a start time", example = "America/Phoenix")
        ZoneId timeZone,

        @Schema(description = "The moment it starts, to count down to. Only with a start time.")
        Instant startsAt,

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
