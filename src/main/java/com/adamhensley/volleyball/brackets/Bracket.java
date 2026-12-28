package com.adamhensley.volleyball.brackets;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Who plays whom in an event, and where winners and losers go next. */
public record Bracket(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Elimination elimination,

        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Whether anyone with the event's code can see it, and its teams")
        boolean published,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Match 1 first. Leaves out byes.")
        List<Match> matches) {}
