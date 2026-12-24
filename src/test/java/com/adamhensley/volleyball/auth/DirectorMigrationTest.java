package com.adamhensley.volleyball.auth;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Upgrades a database from before directors needed approval, in a schema of its own. */
@SpringBootTest
class DirectorMigrationTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void makesEveryoneWithAPlayerOrAnEventADirector() {
        migrateTo("4");
        jdbc.sql("""
                        INSERT INTO upgrade.players (organizer_id, name, gender, skill_level)
                        VALUES ('players-only', 'Sam', 'WOMAN', 'BB'), ('both', 'Alex', 'MAN', 'C'), ('both', 'Jo', 'MAN', 'B')
                        """).update();
        jdbc.sql("""
                        INSERT INTO upgrade.competitions
                            (organizer_id, type, name, starts_on, format, division, join_code)
                        VALUES ('events-only', 'TOURNAMENT', 'Sunset', '2099-05-01', 'TWOS', 'MENS', 'A'),
                            ('both', 'TOURNAMENT', 'Kings', '2099-05-01', 'TWOS', 'MENS', 'B')
                        """).update();

        migrateTo("5");

        assertThat(jdbc.sql("SELECT account_id FROM upgrade.director_access WHERE source = 'EXISTING'")
                        .query(String.class)
                        .list())
                .containsExactlyInAnyOrder("players-only", "events-only", "both");
    }

    private void migrateTo(String version) {
        Flyway.configure()
                .dataSource(dataSource)
                .schemas("upgrade")
                .target(version)
                .load()
                .migrate();
    }
}
