package com.adamhensley.volleyball.competitions;

import io.swagger.v3.oas.annotations.media.Schema;

/** What anyone with an event's code can see about a player in it. Gender, skill level and team stay private. */
public record ListedPlayer(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Sam Rivera")
        String name) {}
