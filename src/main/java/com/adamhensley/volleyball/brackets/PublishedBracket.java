package com.adamhensley.volleyball.brackets;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** What anyone with an event's code can see once its organizer publishes the bracket. */
public record PublishedBracket(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Bracket bracket,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Every team in the event, team 1 first")
        List<NamedTeam> teams) {

    /** A team and its players' names. Their genders and skill levels stay private. */
    public record NamedTeam(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
            int number,

            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "[\"Jo Park\", \"Sam Rivera\"]")
            List<String> playerNames) {}
}
