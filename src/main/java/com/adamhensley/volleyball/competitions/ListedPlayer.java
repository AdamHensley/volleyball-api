package com.adamhensley.volleyball.competitions;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What anyone with an event's code can see about a player in it. Gender and skill level stay private, and so does
 * their team until the organizer publishes the bracket.
 */
public record ListedPlayer(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Sam Rivera")
        String name) {}
