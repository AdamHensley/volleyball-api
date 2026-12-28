package com.adamhensley.volleyball.teams;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

/**
 * Splits players into full teams whose total skill is as close as it can get them. A snake draft gives
 * every team its men and women, and then teams swap players of the same gender while that evens them out.
 */
final class TeamBalancer {

    /** Enough that small events nearly always get the best teams possible, and big ones take well under a second. */
    private static final int ATTEMPTS = 50;

    private TeamBalancer() {}

    /**
     * Players of equal skill are shuffled, so the same players can get different teams each time.
     *
     * @throws RosterException if the players can't fill every team
     */
    static List<List<RatedPlayer>> balance(List<RatedPlayer> players, TeamMix mix, Random random) {
        List<List<RatedPlayer>> best = swapUntilEven(snakeDraft(players, mix, random));
        // Swapping can get stuck where only a bigger change would help, so then it also tries random starts.
        for (int attempt = 1; attempt < ATTEMPTS && spread(best) > smallestSpread(best); attempt++) {
            List<List<RatedPlayer>> teams = swapUntilEven(deal(shuffleByGender(players, random), mix));
            if (spread(teams) < spread(best)) {
                best = teams;
            }
        }
        return best;
    }

    /** Teams pick the best player left, first to last and then last to first. */
    static List<List<RatedPlayer>> snakeDraft(List<RatedPlayer> players, TeamMix mix, Random random) {
        List<RatedPlayer> ranked = shuffleByGender(players, random);
        // Sorting is stable, so players of equal skill stay shuffled.
        ranked.sort(Comparator.comparing(RatedPlayer::gender)
                .thenComparing(Comparator.comparingInt(RatedPlayer::skill).reversed()));
        return deal(ranked, mix);
    }

    /** How far apart the strongest and weakest teams are. */
    static int spread(List<List<RatedPlayer>> teams) {
        IntSummaryStatistics totals =
                teams.stream().mapToInt(TeamBalancer::total).summaryStatistics();
        return totals.getMax() - totals.getMin();
    }

    /** 0 if the skill in the event divides evenly between the teams, and otherwise 1. */
    private static int smallestSpread(List<List<RatedPlayer>> teams) {
        int skill = teams.stream().mapToInt(TeamBalancer::total).sum();
        return skill % teams.size() == 0 ? 0 : 1;
    }

    private static List<RatedPlayer> shuffleByGender(List<RatedPlayer> players, Random random) {
        List<RatedPlayer> shuffled = new ArrayList<>(players);
        Collections.shuffle(shuffled, random);
        shuffled.sort(Comparator.comparing(RatedPlayer::gender));
        return shuffled;
    }

    /** Hands out players in snake order. They must be grouped by gender, so that every team gets the same mix. */
    private static List<List<RatedPlayer>> deal(List<RatedPlayer> players, TeamMix mix) {
        int teamCount = mix.countTeams(players);
        List<List<RatedPlayer>> teams = Stream.generate(() -> (List<RatedPlayer>) new ArrayList<RatedPlayer>())
                .limit(teamCount)
                .toList();
        for (int pick = 0; pick < players.size(); pick++) {
            int place = pick % teamCount;
            boolean forward = pick / teamCount % 2 == 0;
            teams.get(forward ? place : teamCount - 1 - place).add(players.get(pick));
        }
        return teams;
    }

    private static List<List<RatedPlayer>> swapUntilEven(List<List<RatedPlayer>> teams) {
        boolean swapped;
        do {
            // Each swap brings two totals closer together, so this ends.
            swapped = swapOnce(teams);
        } while (swapped);
        return teams;
    }

    /** Makes the first swap that brings two teams' totals closer together, if there is one. */
    private static boolean swapOnce(List<List<RatedPlayer>> teams) {
        for (List<RatedPlayer> stronger : teams) {
            for (List<RatedPlayer> weaker : teams) {
                int gap = total(stronger) - total(weaker);
                // A gap of 1 can't get smaller, only change sides.
                if (gap > 1 && swapBetween(stronger, weaker, gap)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean swapBetween(List<RatedPlayer> stronger, List<RatedPlayer> weaker, int gap) {
        for (int i = 0; i < stronger.size(); i++) {
            for (int j = 0; j < weaker.size(); j++) {
                RatedPlayer down = stronger.get(i);
                RatedPlayer up = weaker.get(j);
                int moved = down.skill() - up.skill();
                if (down.gender() == up.gender() && moved > 0 && moved < gap) {
                    stronger.set(i, up);
                    weaker.set(j, down);
                    return true;
                }
            }
        }
        return false;
    }

    private static int total(List<RatedPlayer> team) {
        return team.stream().mapToInt(RatedPlayer::skill).sum();
    }
}
