package com.adamhensley.volleyball.players;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What an organizer enters about a player. */
public record PlayerRequest(
        @Schema(example = "Sam Rivera") @NotBlank @Size(max = 80)
        String name,

        @NotNull Gender gender,

        @Schema(description = SkillLevel.DESCRIPTION) @NotNull
        SkillLevel skillLevel) {

    public PlayerRequest {
        name = name == null ? null : name.strip();
    }
}
