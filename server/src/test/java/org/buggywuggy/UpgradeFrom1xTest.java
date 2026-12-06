/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;

/**
 * The upgrade from 1.x to 2.0 (docs/plan-release-2.0.md, step 6): a database of the last 1.x
 * schema (V28) with data is migrated to the current version. Its data must survive, the new
 * columns and grants must be filled in, and its schema must be the same as that of a new
 * installation (the test database of the other tests).
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestDatabaseConfiguration.class)
class UpgradeFrom1xTest {

    /** The last migration of release 1.x. */
    static final String LAST_1X = "28";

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
    void aDatabaseOf1xWithDataUpgradesTo2() {
        database = "bw_upgrade_" + UUID.randomUUID().toString().replace("-", "");
        fresh.execute("create database " + database);
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                connection.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + database + "$1"),
                connection.getUsername(), connection.getPassword());
        JdbcTemplate old = new JdbcTemplate(dataSource);

        flyway(dataSource).target(LAST_1X).load().migrate();
        fill1x(old);

        MigrateResult result = flyway(dataSource).load().migrate();
        assertThat(result.success).isTrue();
        assertThat(result.initialSchemaVersion).isEqualTo(LAST_1X);
        assertThat(result.migrations).extracting(m -> m.version)
                .containsExactly("100", "101", "102", "103", "104", "105", "106", "107", "108", "109", "200",
                        "201", "202", "203", "204", "205", "206", "207", "208", "209");

        assertDataKept(old);
        assertNewDataFilledIn(old);
        List<String> schema = schema(old);
        assertThat(schema).hasSizeGreaterThan(900).anyMatch(line -> line.startsWith("column process_step."));
        assertThat(schema).isEqualTo(schema(fresh));
    }

    static org.flywaydb.core.api.configuration.FluentConfiguration flyway(DriverManagerDataSource dataSource) {
        return Flyway.configure().dataSource(dataSource).locations("classpath:db/migration");
    }

    /** What a 1.x installation has: users, a group, two permission schemes, issues with history. */
    static void fill1x(JdbcTemplate db) {
        db.update("""
                insert into user_account (username, display_name, email, password_hash, system_admin, created_at)
                values ('anna', 'Anna de Vries', 'anna@example.org', 'x', true, now()),
                       ('piet', 'Piet Jansen', 'piet@example.org', 'x', false, now())""");
        db.update("insert into user_group (name) values ('support')");
        // An own role with the name of a role of 2.0: it is kept, and gets the grants.
        db.update("insert into project_role (name, description) values ('testers', 'Our own testers')");
        // A second permission scheme, as an administrator could have made in the database: the
        // new permissions must be granted in every scheme.
        db.update("insert into permission_scheme (name, description, is_default) values ('Strict', 'Own', false)");
        db.update("""
                insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
                select ps.id, 'ADMINISTER_PROJECT', 'PROJECT_ROLE', r.id
                from permission_scheme ps, project_role r where ps.name = 'Strict' and r.name = 'Administrators'""");
        db.update("""
                insert into project (key, name, lead_id, permission_scheme_id, workflow_scheme_id, issue_counter, created_at)
                select 'ABC', 'Old project', u.id, ps.id, ws.id, 3, now()
                from user_account u, permission_scheme ps, workflow_scheme ws
                where u.username = 'anna' and ps.name = 'Strict'""");
        db.update("""
                insert into issue (project_id, number, issue_type_id, status_id, priority_id, resolution_id,
                                   summary, description, reporter_id, assignee_id, created_at, updated_at, resolved_at)
                select p.id, n.number, t.id, s.id, pr.id, r.id, n.summary, 'Seen in **1.x**.', a.id, b.id,
                       now(), now(), case when r.id is null then null else now() end
                from project p
                cross join (values (1, 'Bug', 'Login fails on Mondays', 'Fixed'),
                                   (2, 'Task', 'Write the manual', null),
                                   (3, 'Feature', 'Export to CSV', 'Won''t Fix')) as n (number, type, summary, resolution)
                join issue_type t on t.name = n.type
                join status s on s.name = case when n.resolution is null then 'Open' else 'Resolved' end
                join priority pr on pr.name = 'High'
                left join resolution r on r.name = n.resolution
                join user_account a on a.username = 'anna'
                join user_account b on b.username = 'piet'
                where p.key = 'ABC'""");
        db.update("""
                insert into comment (issue_id, author_id, body, created_at, updated_at)
                select i.id, i.reporter_id, 'Reproduced with a fresh account.', now(), now() from issue i where i.number = 1""");
        db.update("""
                insert into watcher (issue_id, user_id, created_at)
                select i.id, i.assignee_id, now() from issue i""");
        db.update("""
                insert into issue_link (link_type_id, source_issue_id, target_issue_id, created_at)
                select lt.id, a.id, b.id, now() from issue_link_type lt, issue a, issue b
                where lt.name = 'Blocks' and a.number = 1 and b.number = 2""");
        db.update("""
                insert into change_group (issue_id, author_id, created_at)
                select i.id, i.assignee_id, now() from issue i where i.number = 1""");
        db.update("""
                insert into change_item (change_group_id, field_key, old_text, new_text)
                select id, 'status', 'Open', 'Resolved' from change_group""");
    }

    static void assertDataKept(JdbcTemplate db) {
        assertThat(db.queryForList("""
                select p.key || '-' || i.number || ' ' || t.name || ' ' || coalesce(r.name, '-')
                from issue i join project p on p.id = i.project_id join issue_type t on t.id = i.issue_type_id
                left join resolution r on r.id = i.resolution_id order by i.number""", String.class))
                .containsExactly("ABC-1 Bug Fixed", "ABC-2 Task -", "ABC-3 Feature Won't Fix");
        assertThat(count(db, "comment")).isEqualTo(1);
        assertThat(count(db, "watcher")).isEqualTo(3);
        assertThat(count(db, "issue_link")).isEqualTo(1);
        assertThat(count(db, "change_item")).isEqualTo(1);
        assertThat(db.queryForObject(
                "select count(*) from issue where search_vector @@ plainto_tsquery('english', 'mondays')",
                Integer.class)).isEqualTo(1);
    }

    static void assertNewDataFilledIn(JdbcTemplate db) {
        // Existing issues are not restricted and wait in no group.
        assertThat(db.queryForObject(
                "select count(*) from issue where restricted or assignee_group_id is not null", Integer.class))
                .isZero();
        // Fixed and Done count as done for a process step; the other resolutions reject it.
        assertThat(db.queryForList("select name from resolution where successful order by name", String.class))
                .containsExactly("Done", "Fixed");
        // The new permissions go to Administrators in every scheme, the own one included.
        for (String permission : List.of("MANAGE_BUDGET", "VIEW_RESTRICTED_ISSUES", "MANAGE_TESTS",
                "MANAGE_PROCESSES")) {
            assertThat(db.queryForList("""
                    select ps.name from permission_grant g
                    join permission_scheme ps on ps.id = g.permission_scheme_id
                    join project_role r on r.id = g.holder_ref
                    where g.permission = ? and g.holder_type = 'PROJECT_ROLE' and r.name = 'Administrators'
                    order by ps.name""", String.class, permission))
                    .as(permission).hasSize(count(db, "permission_scheme")).contains("Strict");
        }
        // The roles of V105, with their permissions in every scheme; the own role "testers" is kept.
        assertThat(db.queryForList("select name from project_role order by lower(name)", String.class))
                .containsExactly("Administrators", "Auditors", "Budget managers", "Developers", "Process owners",
                        "testers", "Users");
        assertThat(db.queryForObject("select description from project_role where name = 'testers'", String.class))
                .isEqualTo("Our own testers");
        for (String[] grant : List.of(new String[] {"Budget managers", "MANAGE_BUDGET"},
                new String[] {"testers", "MANAGE_TESTS"}, new String[] {"Auditors", "VIEW_RESTRICTED_ISSUES"},
                new String[] {"Process owners", "MANAGE_PROCESSES"})) {
            assertThat(db.queryForList("""
                    select ps.name from permission_grant g
                    join permission_scheme ps on ps.id = g.permission_scheme_id
                    join project_role r on r.id = g.holder_ref
                    where g.permission = ? and g.holder_type = 'PROJECT_ROLE' and r.name = ?""",
                    String.class, grant[1], grant[0]))
                    .as(grant[0]).hasSize(count(db, "permission_scheme")).contains("Strict");
        }
        // Test right after Feature, Process right after Test, positions still unique.
        assertThat(db.queryForList("select icon from issue_type order by position", String.class))
                .containsSubsequence("feature", "test", "process")
                .doesNotHaveDuplicates();
        assertThat(db.queryForObject("select count(distinct position) = count(*) from issue_type", Boolean.class))
                .isTrue();
        // Nothing of the new features exists yet.
        for (String table : List.of("time_entry", "project_budget", "issue_viewer", "test_case",
                "process_definition", "process_run")) {
            assertThat(count(db, table)).as(table).isZero();
        }
    }

    /** Tables, columns, indexes and constraints of the public schema, as comparable text. */
    static List<String> schema(JdbcTemplate db) {
        return db.queryForList("""
                select 'column ' || table_name || '.' || column_name || ' ' || data_type || ' '
                       || is_nullable || ' ' || coalesce(column_default, '') || ' ' || is_identity
                from information_schema.columns where table_schema = 'public'
                union all
                select 'index ' || indexname || ' ' || indexdef from pg_indexes where schemaname = 'public'
                union all
                select 'constraint ' || c.conrelid::regclass || ' ' || c.conname || ' ' || pg_get_constraintdef(c.oid)
                from pg_constraint c join pg_namespace n on n.oid = c.connamespace where n.nspname = 'public'
                order by 1""", String.class);
    }

    static int count(JdbcTemplate db, String table) {
        return db.queryForObject("select count(*) from " + table, Integer.class);
    }
}
