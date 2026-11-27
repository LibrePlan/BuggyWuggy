package org.buggywuggy.process;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.buggywuggy.TestDatabaseConfiguration;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;

/** V107 gives existing definition steps keys made from their summaries, unique per definition. */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestDatabaseConfiguration.class)
class StepKeyMigrationTest {

    @Autowired
    JdbcTemplate fresh;

    @Autowired
    JdbcConnectionDetails connection;

    String database;

    @AfterEach
    void dropDatabase() {
        if (database != null) {
            fresh.execute("drop database if exists " + database + " with (force)");
        }
    }

    @Test
    void existingStepsGetUniqueKeys() {
        database = "bw_keys_" + UUID.randomUUID().toString().replace("-", "");
        fresh.execute("create database " + database);
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                connection.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + database + "$1"),
                connection.getUsername(), connection.getPassword());
        JdbcTemplate db = new JdbcTemplate(dataSource);
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").target("106").load().migrate();

        db.update("""
                insert into user_account (username, display_name, email, password_hash, system_admin, created_at)
                values ('lead', 'Lead', 'lead@example.org', 'x', true, now())""");
        db.update("""
                insert into project (key, name, lead_id, permission_scheme_id, workflow_scheme_id, created_at)
                values ('KY', 'Keys', (select id from user_account), (select min(id) from permission_scheme),
                        (select min(id) from workflow_scheme), now())""");
        for (String name : List.of("One", "Two")) {
            db.update("insert into process_definition (project_id, name) select id, ? from project", name);
        }
        String[] summaries = {"Review the code", "Review the code!", "Één — check", "???",
                "A very long summary that goes on and on and on and on and on and on"};
        for (String definition : List.of("One", "Two")) {
            for (int i = 0; i < summaries.length; i++) {
                db.update("""
                        insert into process_definition_step (definition_id, position, summary, assignee_kind)
                        select id, ?, ?, 'INITIATOR' from process_definition where name = ?""",
                        i + 1, summaries[i], definition);
            }
        }

        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate();

        for (String definition : List.of("One", "Two")) {
            List<String> keys = db.queryForList("""
                    select s.key from process_definition_step s join process_definition d on d.id = s.definition_id
                    where d.name = ? order by s.position""", String.class, definition);
            assertThat(keys).hasSize(5).doesNotHaveDuplicates().allMatch(StepKeys::valid);
            assertThat(keys.get(0)).isEqualTo("review-the-code");
            assertThat(keys.get(1)).matches("review-the-code-\\d+");
            // Without unaccent in the database, accented letters fall out; the key is still valid.
            assertThat(keys.get(2)).isEqualTo("n-check");
            assertThat(keys.get(3)).isEqualTo("step");
            assertThat(keys.get(4)).hasSizeLessThanOrEqualTo(40);
        }
    }
}
