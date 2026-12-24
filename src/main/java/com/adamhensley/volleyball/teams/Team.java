package com.adamhensley.volleyball.teams;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** The players on one team. It may break the event's team size or coed mix while it's being built. */
public record Team(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull @Size(max = 50)
        List<@NotNull UUID> playerIds) {}
