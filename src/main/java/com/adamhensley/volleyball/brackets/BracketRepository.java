package com.adamhensley.volleyball.brackets;

import com.adamhensley.volleyball.brackets.PublishedBracket.NamedTeam;
import com.adamhensley.volleyball.players.SkillLevel;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Reads and writes brackets by event. Callers check first that the event is the organizer's, or that the reader has
 * its code and only gets what is published.
 */
@Repository
public class BracketRepository {

    private final JdbcClient jdbc;
    private final JdbcTemplate batches;

    BracketRepository(JdbcClient jdbc, JdbcTemplate batches) {
        this.jdbc = jdbc;
        this.batches = batches;
    }

    /** The bracket and teams for people with the event's code, or nothing unless the organizer published them. */
    public Optional<PublishedBracket> findPublished(UUID competitionId) {
        return find(competitionId)
                .filter(Bracket::published)
                .map(bracket -> new PublishedBracket(bracket, findNamedTeams(competitionId)));
    }

    /** Also makes other changes to the event and its teams wait until this transaction ends. */
    boolean lockCompetition(String organizerId, UUID competitionId) {
        return jdbc.sql("SELECT id FROM competitions WHERE id = :id AND organizer_id = :organizerId FOR UPDATE")
                .param("id", competitionId)
                .param("organizerId", organizerId)
                .query(UUID.class)
                .optional()
                .isPresent();
    }

    Optional<Bracket> find(UUID competitionId) {
        return jdbc.sql("""
                        SELECT b.elimination, b.published, array_agg(s.team_number ORDER BY s.slot) AS first_round
                        FROM brackets b
                        JOIN bracket_slots s USING (competition_id)
                        WHERE b.competition_id = :competitionId
                        GROUP BY b.competition_id
                        """)
                .param("competitionId", competitionId)
                .query(BracketRepository::toBracket)
                .optional();
    }

    /** Every team, team 1 first. */
    List<RankedTeam> findTeams(UUID competitionId) {
        return jdbc.sql("""
                        SELECT tm.number, array_agg(p.skill_level) FILTER (WHERE p.id IS NOT NULL) AS skill_levels
                        FROM teams tm
                        LEFT JOIN team_players tp ON tp.competition_id = tm.competition_id AND tp.team_number = tm.number
                        LEFT JOIN players p ON p.id = tp.player_id
                        WHERE tm.competition_id = :competitionId
                        GROUP BY tm.number
                        ORDER BY tm.number
                        """)
                .param("competitionId", competitionId)
                .query((row, rowNumber) -> new RankedTeam(
                        row.getInt("number"),
                        strings(row, "skill_levels").map(SkillLevel::valueOf).toList()))
                .list();
    }

    /** Replaces the bracket with one that isn't published. */
    void replace(UUID competitionId, Elimination elimination, List<Integer> firstRound) {
        jdbc.sql("DELETE FROM brackets WHERE competition_id = :competitionId")
                .param("competitionId", competitionId)
                .update();
        jdbc.sql("INSERT INTO brackets (competition_id, elimination) VALUES (:competitionId, :elimination)")
                .param("competitionId", competitionId)
                .param("elimination", elimination.name())
                .update();
        List<Object[]> slots = new ArrayList<>();
        for (Integer team : firstRound) {
            slots.add(new Object[] {competitionId, slots.size() + 1, team});
        }
        batches.batchUpdate("INSERT INTO bracket_slots (competition_id, slot, team_number) VALUES (?, ?, ?)", slots);
    }

    void setPublished(UUID competitionId, boolean published) {
        jdbc.sql("UPDATE brackets SET published = :published WHERE competition_id = :competitionId")
                .param("published", published)
                .param("competitionId", competitionId)
                .update();
    }

    private List<NamedTeam> findNamedTeams(UUID competitionId) {
        return jdbc.sql("""
                        SELECT tm.number, array_agg(p.name ORDER BY lower(p.name), p.id) FILTER (WHERE p.id IS NOT NULL) AS names
                        FROM teams tm
                        LEFT JOIN team_players tp ON tp.competition_id = tm.competition_id AND tp.team_number = tm.number
                        LEFT JOIN players p ON p.id = tp.player_id
                        WHERE tm.competition_id = :competitionId
                        GROUP BY tm.number
                        ORDER BY tm.number
                        """)
                .param("competitionId", competitionId)
                .query((row, rowNumber) -> new NamedTeam(
                        row.getInt("number"), strings(row, "names").toList()))
                .list();
    }

    private static Bracket toBracket(ResultSet row, int rowNumber) throws SQLException {
        Elimination elimination = Elimination.valueOf(row.getString("elimination"));
        // The column is a smallint, so these may not be Integers.
        List<Integer> firstRound = Stream.of(
                        (Object[]) row.getArray("first_round").getArray())
                .map(team -> team == null ? null : ((Number) team).intValue())
                .toList();
        return new Bracket(elimination, row.getBoolean("published"), MatchPlan.of(firstRound, elimination));
    }

    private static Stream<String> strings(ResultSet row, String column) throws SQLException {
        Array array = row.getArray(column);
        return array == null ? Stream.empty() : Stream.of((String[]) array.getArray());
    }

    /** A team and how good its players are. */
    record RankedTeam(int number, List<SkillLevel> skillLevels) {

        /** Teams of equal skill keep the order of their numbers. */
        static final Comparator<RankedTeam> BEST_FIRST =
                Comparator.comparingInt(RankedTeam::skill).reversed().thenComparingInt(RankedTeam::number);

        boolean isEmpty() {
            return skillLevels.isEmpty();
        }

        /** Counts each level as one step above the last, like balancing does. */
        private int skill() {
            return skillLevels.stream().mapToInt(SkillLevel::ordinal).sum();
        }
    }
}
