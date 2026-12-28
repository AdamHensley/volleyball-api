package com.adamhensley.volleyball.brackets;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** How to make a bracket. */
public record BracketRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull
        Elimination elimination,

        @Schema(
                description =
                        "The teams that play, best first. The best get the byes. If it's left out, every team that"
                                + " has players is in, ranked by the total skill of its players.",
                example = "[2, 1, 3]")
        @Size(min = 2, max = 200)
        List<@NotNull Integer> teamNumbers) {}
