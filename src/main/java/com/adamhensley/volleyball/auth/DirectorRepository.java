package com.adamhensley.volleyball.auth;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Who is a director, and who asked to be one. */
@Repository
class DirectorRepository {

    private final JdbcClient jdbc;

    DirectorRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean hasAccess(String accountId) {
        return jdbc.sql("""
                        SELECT EXISTS (
                            SELECT 1 FROM director_access
                            WHERE account_id = :accountId AND (ends_at IS NULL OR ends_at > now()))
                        """).param("accountId", accountId).query(Boolean.class).single();
    }

    Optional<RequestStatus> findRequest(String accountId) {
        return jdbc.sql("SELECT status FROM director_requests WHERE account_id = :accountId")
                .param("accountId", accountId)
                .query((row, rowNumber) -> RequestStatus.valueOf(row.getString("status")))
                .optional();
    }

    /**
     * Asking again changes nothing, so a declined request stays declined. Returns whether this is a new request.
     */
    boolean request(String accountId, String name, String email) {
        return jdbc.sql("""
                        INSERT INTO director_requests (account_id, name, email)
                        VALUES (:accountId, :name, :email)
                        ON CONFLICT (account_id) DO NOTHING
                        """)
                        .param("accountId", accountId)
                        .param("name", name)
                        .param("email", email)
                        .update()
                > 0;
    }

    /** Waiting requests first, oldest at the top. Then directors, then declined requests. */
    List<DirectorAccount> findAll() {
        return jdbc.sql("""
                        SELECT account_id, name, email, status, since
                        FROM (
                            SELECT account_id, r.name, r.email,
                                CASE WHEN a.account_id IS NULL THEN r.status ELSE 'APPROVED' END AS status,
                                coalesce(a.granted_at, r.requested_at) AS since
                            FROM (
                                SELECT * FROM director_access WHERE ends_at IS NULL OR ends_at > now()
                            ) a
                            FULL JOIN director_requests r USING (account_id)
                            WHERE a.account_id IS NOT NULL OR r.status <> 'APPROVED'
                        ) accounts
                        ORDER BY array_position(ARRAY['WAITING', 'APPROVED', 'DECLINED'], status), since, account_id
                        """).query(DirectorRepository::toDirectorAccount).list();
    }

    /** Returns false if this person never asked. */
    @Transactional
    boolean approve(String accountId) {
        int approved = jdbc.sql("UPDATE director_requests SET status = 'APPROVED' WHERE account_id = :accountId")
                .param("accountId", accountId)
                .update();
        if (approved == 0) {
            return false;
        }
        jdbc.sql("""
                        INSERT INTO director_access (account_id, source) VALUES (:accountId, 'APPROVAL')
                        ON CONFLICT (account_id) DO UPDATE
                        SET source = excluded.source, granted_at = excluded.granted_at, ends_at = NULL
                        WHERE director_access.ends_at IS NOT NULL
                        """).param("accountId", accountId).update();
        return true;
    }

    /** Returns false if no request from this person is waiting. */
    boolean decline(String accountId) {
        return jdbc.sql("""
                        UPDATE director_requests SET status = 'DECLINED'
                        WHERE account_id = :accountId AND status = 'WAITING'
                        """).param("accountId", accountId).update() > 0;
    }

    /** Removes the request too, so that they can ask again. Returns false if they aren't a director. */
    @Transactional
    boolean remove(String accountId) {
        int removed = jdbc.sql("DELETE FROM director_access WHERE account_id = :accountId")
                .param("accountId", accountId)
                .update();
        if (removed == 0) {
            return false;
        }
        jdbc.sql("DELETE FROM director_requests WHERE account_id = :accountId")
                .param("accountId", accountId)
                .update();
        return true;
    }

    private static DirectorAccount toDirectorAccount(ResultSet row, int rowNumber) throws SQLException {
        return new DirectorAccount(
                row.getString("account_id"),
                row.getString("name"),
                row.getString("email"),
                RequestStatus.valueOf(row.getString("status")),
                row.getObject("since", OffsetDateTime.class).toInstant());
    }
}
