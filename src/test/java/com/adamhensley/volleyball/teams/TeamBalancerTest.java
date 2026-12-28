package com.adamhensley.volleyball.teams;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.adamhensley.volleyball.players.Gender;
import com.adamhensley.volleyball.players.SkillLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class TeamBalancerTest {

    /** Every mix an event can have. */
    private static final List<TeamMix> MIXES = List.of(
            new TeamMix(2, 0),
            new TeamMix(0, 2),
            new TeamMix(1, 1),
            new TeamMix(4, 0),
            new TeamMix(0, 4),
            new TeamMix(1, 3),
            new TeamMix(2, 2),
            new TeamMix(3, 1));

    /** 100 random events for each mix. The seed is in the test's name, so a failure can be repeated. */
    static Stream<Event> events() {
        return MIXES.stream().flatMap(mix -> IntStream.range(0, 100).mapToObj(seed -> new Event(mix, seed)));
    }

    record Event(TeamMix mix, long seed) {

        List<RatedPlayer> players() {
            Random random = new Random(seed);
            int teams = 1 + random.nextInt(20);
            List<RatedPlayer> players = new ArrayList<>();
            for (Gender gender : Gender.values()) {
                for (int i = 0; i < teams * mix.places(gender); i++) {
                    players.add(player(gender, SkillLevel.values()[random.nextInt(SkillLevel.values().length)]));
                }
            }
            Collections.shuffle(players, random);
            return players;
        }
    }

    @ParameterizedTest
    @MethodSource("events")
    void putsEveryoneOnOneTeamWithTheRequiredMix(Event event) {
        List<RatedPlayer> players = event.players();

        List<List<RatedPlayer>> teams = TeamBalancer.balance(players, event.mix(), new Random(event.seed()));

        assertThat(teams.stream().flatMap(List::stream)).containsExactlyInAnyOrderElementsOf(players);
        assertThat(teams).allSatisfy(team -> {
            for (Gender gender : Gender.values()) {
                assertThat(team)
                        .filteredOn(player -> player.gender() == gender)
                        .hasSize(event.mix().places(gender));
            }
        });
    }

    @ParameterizedTest
    @MethodSource("events")
    void isAtLeastAsEvenAsASnakeDraft(Event event) {
        List<RatedPlayer> players = event.players();

        int balanced = TeamBalancer.spread(TeamBalancer.balance(players, event.mix(), new Random(event.seed())));
        int drafted = TeamBalancer.spread(TeamBalancer.snakeDraft(players, event.mix(), new Random(event.seed())));

        assertThat(balanced).isLessThanOrEqualTo(drafted);
    }

    @Test
    void evensOutTeamsThatASnakeDraftDoesNot() {
        // The draft makes AAA + BB + BB + B and A + A + B + B, which are 10 and 8.
        List<RatedPlayer> players = Stream.of(
                        SkillLevel.AAA,
                        SkillLevel.A,
                        SkillLevel.A,
                        SkillLevel.BB,
                        SkillLevel.BB,
                        SkillLevel.B,
                        SkillLevel.B,
                        SkillLevel.B)
                .map(level -> player(Gender.MAN, level))
                .toList();
        TeamMix mix = new TeamMix(4, 0);

        assertThat(TeamBalancer.spread(TeamBalancer.snakeDraft(players, mix, new Random(1))))
                .isEqualTo(2);
        assertThat(TeamBalancer.spread(TeamBalancer.balance(players, mix, new Random(1))))
                .isZero();
    }

    @Test
    void variesTheTeamsOfEquallySkilledPlayers() {
        List<RatedPlayer> players = Stream.generate(() -> player(Gender.WOMAN, SkillLevel.B))
                .limit(8)
                .toList();
        TeamMix mix = new TeamMix(0, 2);

        assertThat(TeamBalancer.balance(players, mix, new Random(1)))
                .isNotEqualTo(TeamBalancer.balance(players, mix, new Random(2)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
                    2 | 0 | 5 | 0 | 5 men can’t make full teams of 2 men. Leave out 1 man, or add 1 man.
                    0 | 4 | 0 | 3 | 3 women can’t make full teams of 4 women. Add 1 woman.
                    2 | 2 | 5 | 4 | 5 men and 4 women can’t make full teams of 2 men and 2 women. Leave out 1 man, or add 1 man and 2 women.
                    1 | 3 | 1 | 6 | 1 man and 6 women can’t make full teams of 1 man and 3 women. Leave out 3 women, or add 1 man.
                    1 | 1 | 4 | 0 | 4 men can’t make full teams of 1 man and 1 woman. Add 4 women.
                    2 | 0 | 2 | 1 | Men’s teams can’t have women.
                    0 | 2 | 1 | 4 | Women’s teams can’t have men.
                    """)
    void explainsWhyPlayersCannotFillTheTeams(int men, int women, int menPlaying, int womenPlaying, String message) {
        List<RatedPlayer> players = new ArrayList<>();
        players.addAll(Collections.nCopies(menPlaying, player(Gender.MAN, SkillLevel.B)));
        players.addAll(Collections.nCopies(womenPlaying, player(Gender.WOMAN, SkillLevel.B)));

        assertThatThrownBy(() -> TeamBalancer.balance(players, new TeamMix(men, women), new Random(1)))
                .isInstanceOf(RosterException.class)
                .hasMessage(message);
    }

    private static RatedPlayer player(Gender gender, SkillLevel level) {
        return new RatedPlayer(UUID.randomUUID(), gender, level);
    }
}
