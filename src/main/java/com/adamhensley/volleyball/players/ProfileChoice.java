package com.adamhensley.volleyball.players;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** The profile of a player to add to the organizer's list. */
public record ProfileChoice(@NotNull UUID profileId) {}
