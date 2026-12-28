package com.adamhensley.volleyball.brackets;

import io.swagger.v3.oas.annotations.media.Schema;

/** A match in a bracket. */
public record Match(
        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Counts from 1. A match comes after the ones that decide who plays in it.")
        int number,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Section section,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Counts from 1 in each section")
        int round,

        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Whether it's only played if the team from the losers bracket wins the first final")
        boolean ifNeeded,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Drawn on top")
        Entry first,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Entry second) {

    /** The part of the bracket a match is drawn in. */
    public enum Section {
        /** Teams that haven't lost. In single elimination, that's every match. */
        WINNERS,
        /** Teams with one loss, in double elimination. */
        LOSERS,
        /** Where the winners of the other two meet, in double elimination. */
        FINALS
    }
}
