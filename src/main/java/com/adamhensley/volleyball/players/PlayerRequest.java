package com.adamhensley.volleyball.players;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** What an organizer enters about a player. */
public record PlayerRequest(
        @Schema(example = "Sam Rivera") @NotBlank @Size(max = 80)
        String name,

        @NotNull Gender gender,

        @Schema(description = "Skill, from 1 to 5, with at most one decimal place", example = "3.5")
        @NotNull
        @DecimalMin("1")
        @DecimalMax("5")
        @Digits(integer = 1, fraction = 1)
        BigDecimal rating) {

    public PlayerRequest {
        name = name == null ? null : name.strip();
    }
}
