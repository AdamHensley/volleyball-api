package com.adamhensley.volleyball.auth;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The company names of directors, who have one at most. */
@Repository
class CompanyRepository {

    private final JdbcClient jdbc;

    CompanyRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<String> findName(String accountId) {
        return jdbc.sql("SELECT name FROM director_companies WHERE account_id = :accountId")
                .param("accountId", accountId)
                .query(String.class)
                .optional();
    }

    /** An empty name removes the company. */
    void save(String accountId, String name) {
        if (name.isEmpty()) {
            jdbc.sql("DELETE FROM director_companies WHERE account_id = :accountId")
                    .param("accountId", accountId)
                    .update();
            return;
        }
        jdbc.sql("""
                        INSERT INTO director_companies (account_id, name) VALUES (:accountId, :name)
                        ON CONFLICT (account_id) DO UPDATE SET name = excluded.name
                        """).param("accountId", accountId).param("name", name).update();
    }
}
