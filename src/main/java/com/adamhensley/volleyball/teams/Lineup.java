package com.adamhensley.volleyball.teams;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** All the teams in an event. */
public record Lineup(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Team 1 first") @NotNull @Size(max = 200)
        List<@NotNull @Valid Team> teams) {

    List<UUID> playerIds() {
        return teams.stream().flatMap(team -> team.playerIds().stream()).toList();
    }
}
