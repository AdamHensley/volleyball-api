package com.adamhensley.volleyball.players;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Someone on an organizer's player list, who can be picked for any of their events. */
public record Player(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Sam Rivera")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Gender gender,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = SkillLevel.DESCRIPTION)
        SkillLevel skillLevel,

        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Whether you added them from their own profile. Their name and gender then follow it.")
        boolean hasProfile,

        @Schema(description = "The photo in their profile, if there is one")
        UUID photoId) {}
