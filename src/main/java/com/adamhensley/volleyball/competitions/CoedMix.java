package com.adamhensley.volleyball.competitions;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;

/** How many men and women play on each coed team. */
public record CoedMix(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2") @Min(1)
        int men,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2") @Min(1)
        int women) {

    /** Half and half. */
    static CoedMix defaultFor(Format format) {
        int half = format.teamSize() / 2;
        return new CoedMix(half, half);
    }

    boolean fills(Format format) {
        // As longs, so that huge numbers can't wrap around to the team size.
        return (long) men + women == format.teamSize();
    }
}
