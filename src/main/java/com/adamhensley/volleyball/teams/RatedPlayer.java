package com.adamhensley.volleyball.teams;

import com.adamhensley.volleyball.players.Gender;
import com.adamhensley.volleyball.players.SkillLevel;
import java.util.UUID;

/** What balancing needs to know about a player. */
record RatedPlayer(UUID id, Gender gender, SkillLevel skillLevel) {

    /** Counts each level as one step above the last. */
    int skill() {
        return skillLevel.ordinal();
    }
}
