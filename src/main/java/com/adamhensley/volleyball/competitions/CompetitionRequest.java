package com.adamhensley.volleyball.competitions;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/** What an organizer enters about an event. */
public record CompetitionRequest(
        @NotNull CompetitionType type,

        @Schema(example = "Saturday Sunset 4s") @NotBlank @Size(max = 80)
        String name,

        @NotNull LocalDate startsOn,

        @Schema(
                type = "string",
                format = "time",
                description = "On the clock where the event is. Needs a time zone.",
                example = "09:00:00")
        LocalTime startTime,

        @Schema(type = "string", description = "Only with a start time", example = "America/Phoenix")
        ZoneId timeZone,

        @Schema(description = "Sets the team size") @NotNull Format format,

        @NotNull Division division,

        @Schema(description = "Only for coed. Must add up to the team size. Half and half if left out.") @Valid
        CoedMix coedMix) {

    public CompetitionRequest {
        name = name == null ? null : name.strip();
        if (coedMix == null && division == Division.COED && format != null) {
            coedMix = CoedMix.defaultFor(format);
        }
    }

    /** A time means nothing without its zone. Neither is fine, because the time may not be known yet. */
    boolean hasValidStart() {
        return (startTime == null) == (timeZone == null);
    }

    boolean hasValidMix() {
        return division == Division.COED ? coedMix.fills(format) : coedMix == null;
    }
}
