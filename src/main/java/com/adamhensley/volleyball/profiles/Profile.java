package com.adamhensley.volleyball.profiles;

import com.adamhensley.volleyball.players.Gender;
import com.adamhensley.volleyball.players.SkillLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** A player's own profile, as they see it. */
public record Profile(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Samantha")
        String firstName,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Rivera")
        String lastName,

        @Schema(description = "Left out if they have none", example = "Sam")
        String nickname,

        @Schema(
                requiredMode = Schema.RequiredMode.REQUIRED,
                description = "The name that organizers and events show",
                example = "Samantha “Sam” Rivera")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Phoenix")
        String city,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UsState state,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Gender gender,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = SkillLevel.DESCRIPTION)
        SkillLevel skillLevel,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Whether directors can find it")
        boolean searchable,

        @Schema(description = "Changes with every upload. Left out without a photo.")
        UUID photoId) {}
