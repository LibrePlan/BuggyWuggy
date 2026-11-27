package org.buggywuggy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDatabaseConfiguration.class)
@Transactional
class DatabaseMigrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void seedsDefaultLookups() {
        assertThat(count("issue_type")).isEqualTo(8);
        assertThat(count("priority")).isEqualTo(5);
        assertThat(count("resolution")).isEqualTo(6);
        assertThat(count("status")).isEqualTo(5);
        assertThat(count("project_role")).isEqualTo(7);
    }

    @Test
    void defaultWorkflowHasOneInitialStatusAndAllTransitions() {
        Integer initial = jdbc.queryForObject("""
                select count(*) from workflow_status ws join workflow w on w.id = ws.workflow_id
                where w.name = 'Default' and ws.initial""", Integer.class);
        Integer transitions = jdbc.queryForObject("""
                select count(*) from workflow_transition t join workflow w on w.id = t.workflow_id
                where w.name = 'Default'""", Integer.class);
        assertThat(initial).isEqualTo(1);
        assertThat(transitions).isEqualTo(12);
    }

    @Test
    void theTestsMigrationAddsItsTypeAndGrantsOnce() throws Exception {
        String sql = new String(getClass().getResourceAsStream("/db/migration/V103__tests.sql").readAllBytes(),
                java.nio.charset.StandardCharsets.UTF_8);
        // Everything before the new tables: the issue type and the grants. Without the check
        // constraint, which a later migration (V104) extends.
        String again = sql.substring(0, sql.indexOf("create table test_case"));
        again = again.substring(0, again.indexOf("alter table permission_grant drop"))
                + again.substring(again.indexOf("insert into permission_grant"));
        Integer grants = jdbc.queryForObject(
                "select count(*) from permission_grant where permission = 'MANAGE_TESTS'", Integer.class);
        jdbc.execute(again);
        assertThat(jdbc.queryForObject("select count(*) from issue_type where lower(name) = 'test'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select icon from issue_type where lower(name) = 'test'", String.class))
                .isEqualTo("test");
        assertThat(jdbc.queryForObject(
                "select count(*) from permission_grant where permission = 'MANAGE_TESTS'", Integer.class))
                .isEqualTo(grants).isPositive();
        assertThat(jdbc.queryForObject("select count(distinct position) = count(*) from issue_type", Boolean.class))
                .isTrue();
    }

    @Test
    void theProcessesMigrationAddsItsTypeAndGrantsOnce() throws Exception {
        String sql = new String(getClass().getResourceAsStream("/db/migration/V104__processes.sql").readAllBytes(),
                java.nio.charset.StandardCharsets.UTF_8);
        // The issue type, the permission and its grants; not the new column and tables.
        String again = sql.substring(0, sql.indexOf("alter table resolution"));
        Integer grants = jdbc.queryForObject(
                "select count(*) from permission_grant where permission = 'MANAGE_PROCESSES'", Integer.class);
        jdbc.execute(again);
        assertThat(jdbc.queryForObject("select count(*) from issue_type where lower(name) = 'process'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select icon from issue_type where lower(name) = 'process'", String.class))
                .isEqualTo("process");
        assertThat(jdbc.queryForObject(
                "select count(*) from permission_grant where permission = 'MANAGE_PROCESSES'", Integer.class))
                .isEqualTo(grants).isPositive();
        assertThat(jdbc.queryForObject("select count(distinct position) = count(*) from issue_type", Boolean.class))
                .isTrue();
        assertThat(jdbc.queryForList("select name from resolution where successful order by name", String.class))
                .containsExactly("Done", "Fixed");
    }

    @Test
    void administratorsRoleHasEveryProjectPermission() {
        Integer perms = jdbc.queryForObject("""
                select count(distinct pg.permission) from permission_grant pg
                join project_role r on r.id = pg.holder_ref
                where pg.holder_type = 'PROJECT_ROLE' and r.name = 'Administrators'""", Integer.class);
        assertThat(perms).isEqualTo(org.buggywuggy.project.ProjectPermission.values().length);
    }

    @Test
    void fullTextSearchFindsIssueBySummaryAndStemmedWord() {
        long issueId = createIssue("Login fails when password contains unicode", "Users report errors.");

        assertThat(searchIssues("login")).containsExactly(issueId);
        assertThat(searchIssues("failing")).containsExactly(issueId);   // English stemming
        assertThat(searchIssues("reporting")).containsExactly(issueId); // matches description
        assertThat(searchIssues("logout")).isEmpty();
    }

    @Test
    void trigramIndexSupportsPartialSummaryMatch() {
        long issueId = createIssue("Authentication timeout on slow networks", null);
        Long found = jdbc.queryForObject(
                "select id from issue where summary ilike ? ", Long.class, "%authent%");
        assertThat(found).isEqualTo(issueId);
    }

    /**
     * Issues and comments are deleted in bulk (a project, an issue with its comments). A foreign
     * key to them without an index makes every deleted row scan the referring table (V106).
     */
    @Test
    void everyForeignKeyToIssuesAndCommentsHasAnIndex() {
        assertThat(jdbc.queryForList("""
                select c.conrelid::regclass::text || '.' || a.attname
                from pg_constraint c
                join pg_attribute a on a.attrelid = c.conrelid and a.attnum = c.conkey[1]
                where c.contype = 'f' and c.connamespace = current_schema()::regnamespace
                  and c.confrelid in ('issue'::regclass, 'comment'::regclass)
                  and not exists (select 1 from pg_index i
                                  where i.indrelid = c.conrelid and i.indkey[0] = c.conkey[1])""", String.class))
                .isEmpty();
    }

    @Test
    void rejectsInvalidProjectKey() {
        long userId = createUser("keytester");
        assertThatThrownBy(() -> createProject("bad-key", userId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- helpers ---------------------------------------------------------------

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private java.util.List<Long> searchIssues(String term) {
        return jdbc.queryForList(
                "select id from issue where search_vector @@ (plainto_tsquery('simple', ?) || plainto_tsquery('english', ?))",
                Long.class, term, term);
    }

    private long createUser(String username) {
        return jdbc.queryForObject("""
                insert into user_account (username, display_name, email, created_at)
                values (?, ?, ?, now()) returning id""", Long.class, username, username, username + "@example.org");
    }

    private long createProject(String key, long leadId) {
        return jdbc.queryForObject("""
                insert into project (key, name, lead_id, permission_scheme_id, workflow_scheme_id, created_at)
                values (?, ?, ?,
                        (select id from permission_scheme where name = 'Default Permission Scheme'),
                        (select id from workflow_scheme where name = 'Default Workflow Scheme'),
                        now())
                returning id""", Long.class, key, "Project " + key, leadId);
    }

    private long createIssue(String summary, String description) {
        long userId = createUser("user" + System.nanoTime());
        long projectId = createProject("T" + (System.nanoTime() % 1_000_000), userId);
        long number = jdbc.queryForObject(
                "update project set issue_counter = issue_counter + 1 where id = ? returning issue_counter",
                Long.class, projectId);
        return jdbc.queryForObject("""
                insert into issue (project_id, number, issue_type_id, status_id, summary, description,
                                   reporter_id, creator_id, created_at, updated_at)
                values (?, ?, (select id from issue_type where name = 'Bug'),
                        (select id from status where name = 'Open'), ?, ?, ?, ?, now(), now())
                returning id""", Long.class, projectId, number, summary, description, userId, userId);
    }
}
