package com.adamhensley.volleyball.profiles;

import com.adamhensley.volleyball.players.Gender;
import com.adamhensley.volleyball.players.SkillLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** What a director sees about a player they searched for. Never the player's account or email address. */
public record FoundProfile(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Samantha “Sam” Rivera")
        String name,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Phoenix")
        String city,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UsState state,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Gender gender,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = SkillLevel.DESCRIPTION)
        SkillLevel skillLevel,

        @Schema(description = "Left out without a photo") UUID photoId,

        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Whether they are already on your list")
        boolean onYourList) {}
