package com.adamhensley.volleyball.teams;

import com.adamhensley.volleyball.competitions.Division;
import com.adamhensley.volleyball.players.Gender;
import java.util.ArrayList;
import java.util.List;

/** How many men and women a full team has. One of them is 0 unless the event is coed. */
record TeamMix(int men, int women) {

    static TeamMix of(Division division, int teamSize, int coedMen, int coedWomen) {
        return switch (division) {
            case MENS -> new TeamMix(teamSize, 0);
            case WOMENS -> new TeamMix(0, teamSize);
            case COED -> new TeamMix(coedMen, coedWomen);
        };
    }

    int places(Gender gender) {
        return gender == Gender.MAN ? men : women;
    }

    /**
     * How many teams these players fill with nobody left over.
     *
     * @throws RosterException if they don't, saying what would fix it
     */
    int countTeams(List<RatedPlayer> players) {
        int womenPlaying = (int) players.stream()
                .filter(player -> player.gender() == Gender.WOMAN)
                .count();
        int menPlaying = players.size() - womenPlaying;
        if (men == 0 && menPlaying > 0) {
            throw new RosterException("Women’s teams can’t have men.");
        }
        if (women == 0 && womenPlaying > 0) {
            throw new RosterException("Men’s teams can’t have women.");
        }

        // The most teams these players could fill, and the fewest that would have a place for everyone.
        int most = Math.min(fullTeams(menPlaying, men), fullTeams(womenPlaying, women));
        int fewest = Math.max(teamsToFit(menPlaying, men), teamsToFit(womenPlaying, women));
        if (most == fewest) {
            return most;
        }
        String add = describe(fewest * men - menPlaying, fewest * women - womenPlaying);
        String fix = most == 0
                ? "Add " + add + "."
                : "Leave out " + describe(menPlaying - most * men, womenPlaying - most * women) + ", or add " + add
                        + ".";
        throw new RosterException(
                describe(menPlaying, womenPlaying) + " can’t make full teams of " + describe(men, women) + ". " + fix);
    }

    private static int fullTeams(int playing, int places) {
        return places == 0 ? Integer.MAX_VALUE : playing / places;
    }

    private static int teamsToFit(int playing, int places) {
        return places == 0 ? 0 : Math.ceilDiv(playing, places);
    }

    /** Such as "1 man and 2 women". Leaves out whichever is 0. */
    private static String describe(int men, int women) {
        List<String> parts = new ArrayList<>();
        if (men > 0) {
            parts.add(men + (men == 1 ? " man" : " men"));
        }
        if (women > 0) {
            parts.add(women + (women == 1 ? " woman" : " women"));
        }
        return String.join(" and ", parts);
    }
}
