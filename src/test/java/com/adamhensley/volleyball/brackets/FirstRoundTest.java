package com.adamhensley.volleyball.brackets;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class FirstRoundTest {

    @Test
    void keepsTheBestTeamsApart() {
        assertThat(FirstRound.seed(List.of(1, 2, 3, 4, 5, 6, 7, 8))).containsExactly(1, 8, 4, 5, 2, 7, 3, 6);
    }

    @Test
    void usesTheOrderGivenAndNotTheTeamNumbers() {
        assertThat(FirstRound.seed(List.of(9, 4, 7))).containsExactly(9, null, 4, 7);
    }

    @ParameterizedTest
    @MethodSource("teamCounts")
    void givesTheByesToTheBestTeams(int teamCount) {
        List<Integer> slots =
                FirstRound.seed(IntStream.rangeClosed(1, teamCount).boxed().toList());

        assertThat(Integer.bitCount(slots.size())).isEqualTo(1);
        assertThat(slots.stream().filter(team -> team != null))
                .containsExactlyInAnyOrderElementsOf(
                        IntStream.rangeClosed(1, teamCount).boxed().toList());
        int byes = slots.size() - teamCount;
        assertThat(byes).isLessThan(teamCount);
        for (int i = 0; i < slots.size(); i += 2) {
            assertThat(slots.get(i)).isNotNull();
            assertThat(slots.get(i + 1) == null).isEqualTo(slots.get(i) <= byes);
        }
    }

    static IntStream teamCounts() {
        return IntStream.concat(IntStream.rangeClosed(2, 40), IntStream.of(200));
    }
}
