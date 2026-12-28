package com.adamhensley.volleyball.brackets;

import io.swagger.v3.oas.annotations.media.Schema;

/** One side of a match: a team, or whoever wins or loses an earlier match. Exactly one of these is set. */
public record Entry(
        @Schema(description = "A team's number", example = "3")
        Integer team,

        @Schema(description = "The number of the match whose winner plays here")
        Integer winnerOf,

        @Schema(description = "The number of the match whose loser plays here")
        Integer loserOf) {

    static Entry team(int number) {
        return new Entry(number, null, null);
    }

    static Entry winnerOf(int match) {
        return new Entry(null, match, null);
    }

    static Entry loserOf(int match) {
        return new Entry(null, null, match);
    }
}
