package com.adamhensley.volleyball.brackets;

import static org.assertj.core.api.Assertions.assertThat;

import com.adamhensley.volleyball.brackets.Match.Section;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MatchPlanTest {

    @Test
    void plansSingleEliminationWithAByeForTheBestTeam() {
        assertThat(MatchPlan.of(FirstRound.seed(List.of(1, 2, 3)), Elimination.SINGLE))
                .containsExactly(
                        new Match(1, Section.WINNERS, 1, false, Entry.team(2), Entry.team(3)),
                        new Match(2, Section.WINNERS, 2, false, Entry.team(1), Entry.winnerOf(1)));
    }

    @Test
    void plansDoubleElimination() {
        assertThat(MatchPlan.of(FirstRound.seed(List.of(1, 2, 3, 4)), Elimination.DOUBLE))
                .containsExactly(
                        new Match(1, Section.WINNERS, 1, false, Entry.team(1), Entry.team(4)),
                        new Match(2, Section.WINNERS, 1, false, Entry.team(2), Entry.team(3)),
                        new Match(3, Section.WINNERS, 2, false, Entry.winnerOf(1), Entry.winnerOf(2)),
                        new Match(4, Section.LOSERS, 1, false, Entry.loserOf(1), Entry.loserOf(2)),
                        new Match(5, Section.LOSERS, 2, false, Entry.winnerOf(4), Entry.loserOf(3)),
                        new Match(6, Section.FINALS, 1, false, Entry.winnerOf(3), Entry.winnerOf(5)),
                        new Match(7, Section.FINALS, 2, true, Entry.winnerOf(6), Entry.loserOf(6)));
    }

    /** Plays every size many times with random results, and byes both where seeding puts them and anywhere else. */
    @ParameterizedTest
    @EnumSource
    void alwaysLeavesExactlyOneTeam(Elimination elimination) {
        Random random = new Random(14);
        for (int teamCount = 2; teamCount <= 40; teamCount++) {
            List<Integer> seeded =
                    FirstRound.seed(IntStream.rangeClosed(1, teamCount).boxed().toList());
            for (int attempt = 0; attempt < 50; attempt++) {
                List<Integer> firstRound = new ArrayList<>(seeded);
                if (attempt % 2 == 1) {
                    Collections.shuffle(firstRound, random);
                }
                play(firstRound, teamCount, elimination, random);
            }
        }
    }

    private static void play(List<Integer> firstRound, int teamCount, Elimination elimination, Random random) {
        List<Match> matches = MatchPlan.of(firstRound, elimination);
        int allowedLosses = elimination == Elimination.SINGLE ? 1 : 2;
        Map<Integer, Integer> winners = new HashMap<>();
        Map<Integer, Integer> losers = new HashMap<>();
        Map<Integer, Integer> losses = new HashMap<>();
        Set<Entry> used = new HashSet<>();
        for (Match match : matches) {
            // Matches are in playing order, so both teams are known by now.
            assertThat(match.number()).isEqualTo(winners.size() + 1);
            int first = find(match.first(), winners, losers);
            int second = find(match.second(), winners, losers);
            assertThat(first).isNotEqualTo(second);
            assertThat(used.add(match.first()) && used.add(match.second())).isTrue();
            if (match.ifNeeded() && losses.getOrDefault(first, 0) + losses.getOrDefault(second, 0) < 2) {
                throw new AssertionError("The last match is planned with a team that can't be in it");
            }
            boolean firstWins = random.nextBoolean();
            // The unbeaten team won the first final, so the other one is out and there is nothing left to play.
            if (match.ifNeeded() && losses.getOrDefault(second, 0) == 2) {
                firstWins = true;
            } else {
                losses.merge(firstWins ? second : first, 1, Integer::sum);
            }
            winners.put(match.number(), firstWins ? first : second);
            losers.put(match.number(), firstWins ? second : first);
        }

        List<Integer> left = IntStream.rangeClosed(1, teamCount)
                .filter(team -> losses.getOrDefault(team, 0) < allowedLosses)
                .boxed()
                .toList();
        assertThat(left).containsExactly(winners.get(matches.size()));
        assertThat(losses.values()).allMatch(count -> count <= allowedLosses);
        assertThat(matches).hasSize(elimination == Elimination.SINGLE ? teamCount - 1 : 2 * teamCount - 1);
    }

    private static int find(Entry entry, Map<Integer, Integer> winners, Map<Integer, Integer> losers) {
        if (entry.team() != null) {
            return entry.team();
        }
        return entry.winnerOf() != null ? winners.get(entry.winnerOf()) : losers.get(entry.loserOf());
    }
}
