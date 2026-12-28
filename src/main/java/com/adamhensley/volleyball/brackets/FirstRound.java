package com.adamhensley.volleyball.brackets;

import java.util.List;
import java.util.stream.Stream;

/** Arranges ranked teams so that the best ones get the byes and can only meet late. */
final class FirstRound {

    private FirstRound() {}

    /**
     * The first round from top to bottom, where each pair of slots is a match. The number of slots is a power of two,
     * and a null is a bye for the other team in the pair.
     *
     * @param teams at least two, best first
     */
    static List<Integer> seed(List<Integer> teams) {
        // Each step makes room for twice as many seeds, by giving every seed the weakest opponent left.
        List<Integer> seeds = List.of(1);
        while (seeds.size() < teams.size()) {
            int sum = seeds.size() * 2 + 1;
            seeds = seeds.stream().flatMap(seed -> Stream.of(seed, sum - seed)).toList();
        }
        // Stream.toList allows nulls.
        return seeds.stream()
                .map(seed -> seed <= teams.size() ? teams.get(seed - 1) : null)
                .toList();
    }
}
