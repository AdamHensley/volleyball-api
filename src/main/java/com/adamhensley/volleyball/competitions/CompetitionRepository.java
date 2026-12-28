package com.adamhensley.volleyball.competitions;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

/**
 * Every query takes the organizer's ID, so nobody can reach someone else's event. The exceptions are for
 * people with a join code, who can read the event that has it and that event's players, and for players, who
 * can read the events they are in.
 */
@Repository
class CompetitionRepository {

    private static final String COLUMNS = """
            id, type, name, starts_on, start_time, time_zone, format, division, coed_men, coed_women, join_code,
            (SELECT c.name FROM director_companies c WHERE c.account_id = organizer_id) AS company_name""";

    private final JdbcClient jdbc;

    CompetitionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Competition> findAll(String organizerId) {
        return jdbc.sql("""
                        SELECT %s
                        FROM competitions
                        WHERE organizer_id = :organizerId
                        ORDER BY starts_on DESC, start_time DESC NULLS LAST, lower(name), id
                        """.formatted(COLUMNS))
                .param("organizerId", organizerId)
                .query(CompetitionRepository::toCompetition)
                .list();
    }

    /** The events, whoever runs them, where this person's profile is on a team. */
    List<Competition> findAllWithPlayer(String accountId) {
        return jdbc.sql("""
                        SELECT %s
                        FROM competitions
                        WHERE id IN (
                            SELECT tp.competition_id
                            FROM team_players tp
                            JOIN players p ON p.id = tp.player_id
                            JOIN player_profiles profile ON profile.id = p.profile_id
                            WHERE profile.account_id = :accountId)
                        ORDER BY starts_on DESC, start_time DESC NULLS LAST, lower(name), id
                        """.formatted(COLUMNS))
                .param("accountId", accountId)
                .query(CompetitionRepository::toCompetition)
                .list();
    }

    Optional<Competition> findByJoinCode(String joinCode) {
        return jdbc.sql("""
                        SELECT %s
                        FROM competitions
                        WHERE join_code = :joinCode AND starts_on >= :earliestOpen
                        """.formatted(COLUMNS))
                .param("joinCode", joinCode)
                .param("earliestOpen", earliestOpen())
                .query(CompetitionRepository::toCompetition)
                .optional();
    }

    /** Sorted by name, so that the order gives away nothing about the teams. */
    List<ListedPlayer> findPlayers(UUID id) {
        return jdbc.sql("""
                        SELECT p.name
                        FROM team_players tp
                        JOIN players p ON p.id = tp.player_id
                        WHERE tp.competition_id = :id
                        ORDER BY lower(p.name), p.id
                        """)
                .param("id", id)
                .query((row, rowNumber) -> new ListedPlayer(row.getString("name")))
                .list();
    }

    Competition create(String organizerId, CompetitionRequest competition) {
        StatementSpec insert = jdbc.sql("""
                        INSERT INTO competitions
                            (organizer_id, type, name, starts_on, start_time, time_zone, format, division,
                             coed_men, coed_women)
                        VALUES (:organizerId, :type, :name, :startsOn, :startTime, :timeZone, :format, :division,
                                :coedMen, :coedWomen)
                        RETURNING %s
                        """.formatted(COLUMNS)).param("organizerId", organizerId);
        return withFields(insert, competition)
                .query(CompetitionRepository::toCompetition)
                .single();
    }

    Optional<Competition> update(String organizerId, UUID id, CompetitionRequest competition) {
        StatementSpec update = jdbc.sql("""
                        UPDATE competitions
                        SET type = :type, name = :name, starts_on = :startsOn, start_time = :startTime,
                            time_zone = :timeZone, format = :format, division = :division, coed_men = :coedMen,
                            coed_women = :coedWomen
                        WHERE id = :id AND organizer_id = :organizerId
                        RETURNING %s
                        """.formatted(COLUMNS))
                .param("organizerId", organizerId)
                .param("id", id);
        return withFields(update, competition)
                .query(CompetitionRepository::toCompetition)
                .optional();
    }

    boolean delete(String organizerId, UUID id) {
        return jdbc.sql("DELETE FROM competitions WHERE id = :id AND organizer_id = :organizerId")
                        .param("organizerId", organizerId)
                        .param("id", id)
                        .update()
                > 0;
    }

    /**
     * The earliest date whose join codes still work. Events have no time zone, so this includes yesterday:
     * the day of the event is then over everywhere before its code stops working.
     */
    private static LocalDate earliestOpen() {
        return LocalDate.now(ZoneOffset.UTC).minusDays(1);
    }

    private static StatementSpec withFields(StatementSpec statement, CompetitionRequest competition) {
        CoedMix mix = competition.coedMix();
        return statement
                .param("type", competition.type().name())
                .param("name", competition.name())
                .param("startsOn", competition.startsOn())
                .param("startTime", competition.startTime())
                .param(
                        "timeZone",
                        competition.timeZone() == null
                                ? null
                                : competition.timeZone().getId())
                .param("format", competition.format().name())
                .param("division", competition.division().name())
                .param("coedMen", mix == null ? null : mix.men())
                .param("coedWomen", mix == null ? null : mix.women());
    }

    private static Competition toCompetition(ResultSet row, int rowNumber) throws SQLException {
        Format format = Format.valueOf(row.getString("format"));
        Division division = Division.valueOf(row.getString("division"));
        LocalDate startsOn = row.getObject("starts_on", LocalDate.class);
        LocalTime startTime = row.getObject("start_time", LocalTime.class);
        ZoneId timeZone = startTime == null ? null : ZoneId.of(row.getString("time_zone"));
        return new Competition(
                row.getObject("id", UUID.class),
                CompetitionType.valueOf(row.getString("type")),
                row.getString("name"),
                startsOn,
                startTime,
                timeZone,
                startTime == null
                        ? null
                        : startsOn.atTime(startTime).atZone(timeZone).toInstant(),
                format,
                format.teamSize(),
                division,
                division == Division.COED ? new CoedMix(row.getInt("coed_men"), row.getInt("coed_women")) : null,
                startsOn.isBefore(earliestOpen()) ? null : row.getString("join_code"),
                row.getString("company_name"));
    }
}
