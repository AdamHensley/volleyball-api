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

    private final JdbcClient jdbc;

    PlayerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Player> findAll(String organizerId) {
        return jdbc.sql("""
                        SELECT id, name, gender, rating FROM players
                        WHERE organizer_id = :organizerId
                        ORDER BY lower(name), id
                        """)
                .param("organizerId", organizerId)
                .query(PlayerRepository::toPlayer)
                .list();
    }

    Player create(String organizerId, PlayerRequest player) {
        return jdbc.sql("""
                        INSERT INTO players (organizer_id, name, gender, rating)
                        VALUES (:organizerId, :name, :gender, :rating)
                        RETURNING id, name, gender, rating
                        """)
                .param("organizerId", organizerId)
                .param("name", player.name())
                .param("gender", player.gender().name())
                .param("rating", player.rating())
                .query(PlayerRepository::toPlayer)
                .single();
    }

    Optional<Player> update(String organizerId, UUID id, PlayerRequest player) {
        return jdbc.sql("""
                        UPDATE players SET name = :name, gender = :gender, rating = :rating
                        WHERE id = :id AND organizer_id = :organizerId
                        RETURNING id, name, gender, rating
                        """)
                .param("organizerId", organizerId)
                .param("id", id)
                .param("name", player.name())
                .param("gender", player.gender().name())
                .param("rating", player.rating())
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
                row.getBigDecimal("rating"));
    }
}
