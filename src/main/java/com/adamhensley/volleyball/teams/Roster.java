package com.adamhensley.volleyball.teams;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

/** The players to make teams from. Limited to what fits in the most teams that can be saved, which are 2s teams. */
public record Roster(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotEmpty @Size(max = 400)
        Set<@NotNull UUID> playerIds) {}
