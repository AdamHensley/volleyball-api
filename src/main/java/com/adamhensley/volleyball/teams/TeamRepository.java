package com.adamhensley.volleyball.teams;

import com.adamhensley.volleyball.competitions.Division;
import com.adamhensley.volleyball.competitions.Format;
import com.adamhensley.volleyball.players.Gender;
import com.adamhensley.volleyball.players.SkillLevel;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads and writes teams by event. Callers check first that the event and players are the organizer's. */
@Repository
class TeamRepository {

    private final JdbcClient jdbc;
    private final JdbcTemplate batches;

    TeamRepository(JdbcClient jdbc, JdbcTemplate batches) {
        this.jdbc = jdbc;
        this.batches = batches;
    }

    /** Also makes other changes to the event wait until this transaction ends. */
    boolean lockCompetition(String organizerId, UUID competitionId) {
        return jdbc.sql("SELECT id FROM competitions WHERE id = :id AND organizer_id = :organizerId FOR UPDATE")
                .param("id", competitionId)
                .param("organizerId", organizerId)
                .query(UUID.class)
                .optional()
                .isPresent();
    }

    /** Whether all of these are on the organizer's list. They can't be removed until this transaction ends. */
    boolean lockPlayers(String organizerId, List<UUID> playerIds) {
        if (playerIds.isEmpty()) {
            return true;
        }
        return jdbc.sql("""
                                SELECT id FROM players
                                WHERE organizer_id = :organizerId AND id IN (:playerIds)
                                ORDER BY id
                                FOR KEY SHARE
                                """)
                        .param("organizerId", organizerId)
                        .param("playerIds", playerIds)
                        .query(UUID.class)
                        .list()
                        .size()
                == playerIds.size();
    }

    Optional<TeamMix> findMix(String organizerId, UUID competitionId) {
        return jdbc.sql("""
                        SELECT format, division, coed_men, coed_women FROM competitions
                        WHERE id = :id AND organizer_id = :organizerId
                        """)
                .param("id", competitionId)
                .param("organizerId", organizerId)
                .query((row, rowNumber) -> TeamMix.of(
                        Division.valueOf(row.getString("division")),
                        Format.valueOf(row.getString("format")).teamSize(),
                        row.getInt("coed_men"),
                        row.getInt("coed_women")))
                .optional();
    }

    /** The ones that are on the organizer's list. */
    List<RatedPlayer> findPlayers(String organizerId, Set<UUID> playerIds) {
        return jdbc.sql("""
                        SELECT id, gender, skill_level FROM players
                        WHERE organizer_id = :organizerId AND id IN (:playerIds)
                        """)
                .param("organizerId", organizerId)
                .param("playerIds", playerIds)
                .query((row, rowNumber) -> new RatedPlayer(
                        row.getObject("id", UUID.class),
                        Gender.valueOf(row.getString("gender")),
                        SkillLevel.valueOf(row.getString("skill_level"))))
                .list();
    }

    List<Team> findAll(UUID competitionId) {
        return jdbc.sql("""
                        SELECT array_agg(p.id ORDER BY lower(p.name), p.id) FILTER (WHERE p.id IS NOT NULL) AS player_ids
                        FROM teams t
                        LEFT JOIN team_players tp ON tp.competition_id = t.competition_id AND tp.team_number = t.number
                        LEFT JOIN players p ON p.id = tp.player_id
                        WHERE t.competition_id = :competitionId
                        GROUP BY t.number
                        ORDER BY t.number
                        """)
                .param("competitionId", competitionId)
                .query(TeamRepository::toTeam)
                .list();
    }

    int count(UUID competitionId) {
        return jdbc.sql("SELECT count(*) FROM teams WHERE competition_id = :competitionId")
                .param("competitionId", competitionId)
                .query(Integer.class)
                .single();
    }

    boolean hasPublishedBracket(UUID competitionId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM brackets WHERE competition_id = :competitionId AND published)")
                .param("competitionId", competitionId)
                .query(Boolean.class)
                .single();
    }

    void removeBracket(UUID competitionId) {
        jdbc.sql("DELETE FROM brackets WHERE competition_id = :competitionId")
                .param("competitionId", competitionId)
                .update();
    }

    void replaceAll(UUID competitionId, List<Team> teams) {
        List<Object[]> teamRows = new ArrayList<>();
        List<Object[]> playerRows = new ArrayList<>();
        for (Team team : teams) {
            int number = teamRows.size() + 1;
            teamRows.add(new Object[] {competitionId, number});
            team.playerIds().forEach(playerId -> playerRows.add(new Object[] {competitionId, number, playerId}));
        }
        jdbc.sql("DELETE FROM team_players WHERE competition_id = :competitionId")
                .param("competitionId", competitionId)
                .update();
        // Teams that keep their number stay, because the bracket refers to them.
        jdbc.sql("DELETE FROM teams WHERE competition_id = :competitionId AND number > :last")
                .param("competitionId", competitionId)
                .param("last", teams.size())
                .update();
        batches.batchUpdate(
                "INSERT INTO teams (competition_id, number) VALUES (?, ?) ON CONFLICT DO NOTHING", teamRows);
        batches.batchUpdate(
                "INSERT INTO team_players (competition_id, team_number, player_id) VALUES (?, ?, ?)", playerRows);
    }

    private static Team toTeam(ResultSet row, int rowNumber) throws SQLException {
        Array playerIds = row.getArray("player_ids");
        return new Team(playerIds == null ? List.of() : List.of((UUID[]) playerIds.getArray()));
    }
}
