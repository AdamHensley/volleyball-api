package com.adamhensley.volleyball.players;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Every query takes the organizer's ID, so nobody can reach a player on someone else's list. */
@Repository
class PlayerRepository {

    private static final String FIELDS = """
            id, name, gender, skill_level, profile_id,
            (SELECT photo.id FROM player_photos photo WHERE photo.profile_id = players.profile_id) AS photo_id
            """;

    private final JdbcClient jdbc;

    PlayerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Player> findAll(String organizerId) {
        return jdbc.sql("""
                        SELECT %s FROM players
                        WHERE organizer_id = :organizerId
                        ORDER BY lower(name), id
                        """.formatted(FIELDS))
                .param("organizerId", organizerId)
                .query(PlayerRepository::toPlayer)
                .list();
    }

    Player create(String organizerId, PlayerRequest player) {
        return jdbc.sql("""
                        INSERT INTO players (organizer_id, name, gender, skill_level)
                        VALUES (:organizerId, :name, :gender, :skillLevel)
                        RETURNING %s
                        """.formatted(FIELDS))
                .param("organizerId", organizerId)
                .param("name", player.name())
                .param("gender", player.gender().name())
                .param("skillLevel", player.skillLevel().name())
                .query(PlayerRepository::toPlayer)
                .single();
    }

    /**
     * Copies a profile to the organizer's list. Adding it again changes nothing. Empty if there is no such profile
     * that organizers can find.
     */
    Optional<Player> addProfile(String organizerId, UUID profileId) {
        return jdbc.sql("""
                        INSERT INTO players (organizer_id, name, gender, skill_level, profile_id)
                        SELECT :organizerId, concat_ws(' ', first_name, '“' || nickname || '”', last_name), gender,
                            skill_level, id
                        FROM player_profiles
                        WHERE id = :profileId AND searchable
                        -- An update without a change, because RETURNING leaves out rows that were skipped.
                        ON CONFLICT (organizer_id, profile_id) DO UPDATE SET profile_id = excluded.profile_id
                        RETURNING %s
                        """.formatted(FIELDS))
                .param("organizerId", organizerId)
                .param("profileId", profileId)
                .query(PlayerRepository::toPlayer)
                .optional();
    }

    /** Keeps the name and gender of a player who has a profile, because those are the player's to change. */
    Optional<Player> update(String organizerId, UUID id, PlayerRequest player) {
        return jdbc.sql("""
                        UPDATE players
                        SET name = CASE WHEN profile_id IS NULL THEN :name ELSE name END,
                            gender = CASE WHEN profile_id IS NULL THEN :gender ELSE gender END,
                            skill_level = :skillLevel
                        WHERE id = :id AND organizer_id = :organizerId
                        RETURNING %s
                        """.formatted(FIELDS))
                .param("organizerId", organizerId)
                .param("id", id)
                .param("name", player.name())
                .param("gender", player.gender().name())
                .param("skillLevel", player.skillLevel().name())
                .query(PlayerRepository::toPlayer)
                .optional();
    }

    boolean delete(String organizerId, UUID id) {
        return jdbc.sql("DELETE FROM players WHERE id = :id AND organizer_id = :organizerId")
                        .param("organizerId", organizerId)
                        .param("id", id)
                        .update()
                > 0;
    }

    private static Player toPlayer(ResultSet row, int rowNumber) throws SQLException {
        return new Player(
                row.getObject("id", UUID.class),
                row.getString("name"),
                Gender.valueOf(row.getString("gender")),
                SkillLevel.valueOf(row.getString("skill_level")),
                row.getObject("profile_id") != null,
                row.getObject("photo_id", UUID.class));
    }
}
