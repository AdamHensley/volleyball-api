package com.adamhensley.volleyball.brackets;

import com.adamhensley.volleyball.brackets.Match.Section;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Works out every match from the first round. Null stands for a bye: whoever meets one goes through without a match,
 * and passes the bye on to wherever the loser would have gone.
 */
final class MatchPlan {

    private final List<Match> matches = new ArrayList<>();
    private int winnersRound;
    private int losersRound;

    private MatchPlan() {}

    /** @param firstRound a power of two slots, at least two, where each pair is a match and null is a bye */
    static List<Match> of(List<Integer> firstRound, Elimination elimination) {
        List<Entry> entries = firstRound.stream()
                .map(team -> team == null ? null : Entry.team(team))
                .toList();
        MatchPlan plan = new MatchPlan();
        if (elimination == Elimination.SINGLE) {
            plan.playWinners(entries);
        } else {
            plan.playDouble(entries);
        }
        return List.copyOf(plan.matches);
    }

    private void playWinners(List<Entry> entries) {
        List<Entry> left = entries;
        while (left.size() > 1) {
            left = playWinnersRound(left).winners();
        }
    }

    private void playDouble(List<Entry> entries) {
        Round round = playWinnersRound(entries);
        List<Entry> unbeaten = round.winners();
        List<Entry> beatenOnce = round.losers();
        for (int drop = 1; unbeaten.size() > 1; drop++) {
            round = playWinnersRound(unbeaten);
            unbeaten = round.winners();
            // The teams that already lost halve their number, and then meet the ones that just lost.
            beatenOnce = playLosersRound(beatenOnce);
            beatenOnce = playLosersRound(alternate(beatenOnce, moveApart(round.losers(), drop)));
        }
        Entry unbeatenTeam = unbeaten.getFirst();
        Entry beatenTeam = beatenOnce.getFirst();
        int last = play(Section.FINALS, 1, false, unbeatenTeam, beatenTeam);
        play(Section.FINALS, 2, true, Entry.winnerOf(last), Entry.loserOf(last));
    }

    private Round playWinnersRound(List<Entry> entries) {
        return playRound(Section.WINNERS, ++winnersRound, entries);
    }

    /** Rounds that turn out to be all byes don't count. */
    private List<Entry> playLosersRound(List<Entry> entries) {
        int before = matches.size();
        List<Entry> winners =
                playRound(Section.LOSERS, losersRound + 1, entries).winners();
        if (matches.size() > before) {
            losersRound++;
        }
        return winners;
    }

    private Round playRound(Section section, int round, List<Entry> entries) {
        List<Entry> winners = new ArrayList<>();
        List<Entry> losers = new ArrayList<>();
        for (int i = 0; i < entries.size(); i += 2) {
            Entry first = entries.get(i);
            Entry second = entries.get(i + 1);
            if (first == null || second == null) {
                winners.add(first == null ? second : first);
                losers.add(null);
            } else {
                int match = play(section, round, false, first, second);
                winners.add(Entry.winnerOf(match));
                losers.add(Entry.loserOf(match));
            }
        }
        return new Round(winners, losers);
    }

    private int play(Section section, int round, boolean ifNeeded, Entry first, Entry second) {
        int number = matches.size() + 1;
        matches.add(new Match(number, section, round, ifNeeded, first, second));
        return number;
    }

    /** Sends losers to another part of the losers bracket, so that teams don't soon meet again. */
    private static List<Entry> moveApart(List<Entry> losers, int drop) {
        List<Entry> moved = new ArrayList<>(losers);
        if (drop % 2 == 1) {
            Collections.reverse(moved);
        } else {
            Collections.rotate(moved, moved.size() / 2);
        }
        return moved;
    }

    private static List<Entry> alternate(List<Entry> firsts, List<Entry> seconds) {
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < firsts.size(); i++) {
            entries.add(firsts.get(i));
            entries.add(seconds.get(i));
        }
        return entries;
    }

    /** Who goes where after a round, from top to bottom. */
    private record Round(List<Entry> winners, List<Entry> losers) {}
}
