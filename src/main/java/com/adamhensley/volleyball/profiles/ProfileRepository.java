package com.adamhensley.volleyball.profiles;

import com.adamhensley.volleyball.players.Gender;
import com.adamhensley.volleyball.players.SkillLevel;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Players' profiles and photos. Players change only their own, and directors read only what players let them find. */
@Repository
class ProfileRepository {

    /** The same name as {@link ProfileRequest#name()}. */
    private static final String NAME = "concat_ws(' ', p.first_name, '“' || p.nickname || '”', p.last_name)";

    /** Few enough that nobody can read the whole list of players in a handful of searches. */
    private static final int MOST_FOUND = 20;

    private final JdbcClient jdbc;

    ProfileRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Profile> find(String accountId) {
        return jdbc.sql("""
                        SELECT p.first_name, p.last_name, p.nickname, %s AS name, p.city, p.state, p.gender,
                            p.skill_level, p.searchable, photo.id AS photo_id
                        FROM player_profiles p
                        LEFT JOIN player_photos photo ON photo.profile_id = p.id
                        WHERE p.account_id = :accountId
                        """.formatted(NAME))
                .param("accountId", accountId)
                .query(ProfileRepository::toProfile)
                .optional();
    }

    /** Also renames the player on every list they are on. Their skill level there is the organizer's to change. */
    @Transactional
    void save(String accountId, ProfileRequest profile) {
        UUID id = jdbc.sql("""
                        INSERT INTO player_profiles
                            (account_id, first_name, last_name, nickname, city, state, gender, skill_level, searchable)
                        VALUES (:accountId, :firstName, :lastName, :nickname, :city, :state, :gender, :skillLevel,
                            :searchable)
                        ON CONFLICT (account_id) DO UPDATE
                        SET first_name = excluded.first_name, last_name = excluded.last_name,
                            nickname = excluded.nickname, city = excluded.city, state = excluded.state,
                            gender = excluded.gender, skill_level = excluded.skill_level,
                            searchable = excluded.searchable
                        RETURNING id
                        """)
                .param("accountId", accountId)
                .param("firstName", profile.firstName())
                .param("lastName", profile.lastName())
                .param("nickname", profile.nickname())
                .param("city", profile.city())
                .param("state", profile.state().name())
                .param("gender", profile.gender().name())
                .param("skillLevel", profile.skillLevel().name())
                .param("searchable", profile.searchable())
                .query(UUID.class)
                .single();
        jdbc.sql("UPDATE players SET name = :name, gender = :gender WHERE profile_id = :id")
                .param("name", profile.name())
                .param("gender", profile.gender().name())
                .param("id", id)
                .update();
    }

    boolean delete(String accountId) {
        return jdbc.sql("DELETE FROM player_profiles WHERE account_id = :accountId")
                        .param("accountId", accountId)
                        .update()
                > 0;
    }

    /** Returns false if this person has no profile. */
    boolean savePhoto(String accountId, byte[] jpeg) {
        return jdbc.sql("""
                        INSERT INTO player_photos (profile_id, jpeg)
                        SELECT id, :jpeg FROM player_profiles WHERE account_id = :accountId
                        ON CONFLICT (profile_id) DO UPDATE SET id = gen_random_uuid(), jpeg = excluded.jpeg
                        """).param("accountId", accountId).param("jpeg", jpeg).update() > 0;
    }

    void deletePhoto(String accountId) {
        jdbc.sql("""
                        DELETE FROM player_photos
                        WHERE profile_id = (SELECT id FROM player_profiles WHERE account_id = :accountId)
                        """).param("accountId", accountId).update();
    }

    Optional<byte[]> findPhoto(String accountId) {
        return jdbc.sql("""
                        SELECT photo.jpeg
                        FROM player_photos photo
                        JOIN player_profiles p ON p.id = photo.profile_id
                        WHERE p.account_id = :accountId
                        """)
                .param("accountId", accountId)
                .query((row, rowNumber) -> row.getBytes("jpeg"))
                .optional();
    }

    /** A photo that the organizer can see: the player is on their list, or can be found. */
    Optional<byte[]> findPhoto(String organizerId, UUID photoId) {
        return jdbc.sql("""
                        SELECT photo.jpeg
                        FROM player_photos photo
                        JOIN player_profiles p ON p.id = photo.profile_id
                        WHERE photo.id = :photoId
                            AND (p.searchable OR EXISTS (
                                SELECT 1 FROM players WHERE organizer_id = :organizerId AND profile_id = p.id))
                        """)
                .param("photoId", photoId)
                .param("organizerId", organizerId)
                .query((row, rowNumber) -> row.getBytes("jpeg"))
                .optional();
    }

    /** Every word has to start one of the player's names. */
    List<FoundProfile> search(String organizerId, String words) {
        return jdbc.sql("""
                        SELECT p.id, %s AS name, p.city, p.state, p.gender, p.skill_level, photo.id AS photo_id,
                            EXISTS (
                                SELECT 1 FROM players WHERE organizer_id = :organizerId AND profile_id = p.id
                            ) AS on_your_list
                        FROM player_profiles p
                        LEFT JOIN player_photos photo ON photo.profile_id = p.id
                        WHERE p.searchable AND NOT EXISTS (
                            SELECT 1 FROM regexp_split_to_table(lower(:words), '\\s+') AS word
                            WHERE position(
                                ' ' || word IN lower(concat_ws(' ', '', p.first_name, p.nickname, p.last_name))) = 0)
                        ORDER BY lower(p.first_name), lower(p.last_name), p.id
                        LIMIT :most
                        """.formatted(NAME))
                .param("organizerId", organizerId)
                .param("words", words)
                .param("most", MOST_FOUND)
                .query(ProfileRepository::toFoundProfile)
                .list();
    }

    private static Profile toProfile(ResultSet row, int rowNumber) throws SQLException {
        return new Profile(
                row.getString("first_name"),
                row.getString("last_name"),
                row.getString("nickname"),
                row.getString("name"),
                row.getString("city"),
                UsState.valueOf(row.getString("state")),
                Gender.valueOf(row.getString("gender")),
                SkillLevel.valueOf(row.getString("skill_level")),
                row.getBoolean("searchable"),
                row.getObject("photo_id", UUID.class));
    }

    private static FoundProfile toFoundProfile(ResultSet row, int rowNumber) throws SQLException {
        return new FoundProfile(
                row.getObject("id", UUID.class),
                row.getString("name"),
                row.getString("city"),
                UsState.valueOf(row.getString("state")),
                Gender.valueOf(row.getString("gender")),
                SkillLevel.valueOf(row.getString("skill_level")),
                row.getObject("photo_id", UUID.class),
                row.getBoolean("on_your_list"));
    }
}
