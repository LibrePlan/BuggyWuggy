/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.example;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.junit.jupiter.api.Test;

/** The example projects of a new installation (docs/plan-example-data.md). */
class ExampleDataIntegrationTest extends IntegrationTest {

    private static final String SETUP = """
            {"setupToken": "%s", "username": "%s", "displayName": "Administrator",
             "email": "admin@example.org", "password": "%s"%s}""";

    private ApiClient setup(String acceptLanguage, String examples) {
        ApiClient client = client();
        if (acceptLanguage != null) {
            client.withAcceptLanguage(acceptLanguage);
        }
        var created = client.post("/api/v1/setup/admin", SETUP.formatted(SETUP_TOKEN, ADMIN, ADMIN_PASSWORD, examples));
        assertThat(created.status()).as(created.toString()).isEqualTo(201);
        assertThat(client.login(ADMIN, ADMIN_PASSWORD).status()).isEqualTo(200);
        return client;
    }

    private long maxId(String table) {
        Long id = jdbc.queryForObject("select max(id) from " + table, Long.class);
        return id == null ? 0 : id;
    }

    /** The steps of a process run, {@code key=STATE} in their order. */
    private List<String> steps(String runSummary) {
        return jdbc.queryForList("""
                select d.key || '=' || s.state from process_step s
                join process_definition_step d on d.id = s.definition_step_id
                join issue r on r.id = s.run_issue_id where r.summary = ? order by s.position""", String.class,
                runSummary);
    }

    private String one(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }

    @Test
    void setupAddsTheStoryInThePast() {
        // Other tests may leave rows behind: only what the setup added counts.
        long outbox = maxId("outbox_event");
        long mail = maxId("mail_message");
        long webhook = maxId("webhook_delivery");
        ApiClient admin = setup(null, "");

        var status = admin.get("/api/v1/admin/examples");
        assertThat(status.status()).as(status.toString()).isEqualTo(200);
        assertThat((Boolean) status.json("$.present")).isTrue();
        assertThat((List<String>) status.json("$.projects")).containsExactly("EX", "PROC", "TEST");

        // EX-1 is the customer's mail, with Sam as reporter, in progress with Daan.
        Map<String, Object> ex1 = jdbc.queryForMap("""
                select i.summary, s.category, a.username as assignee, r.display_name as reporter, i.created_at
                from issue i join project p on p.id = i.project_id join status s on s.id = i.status_id
                left join user_account a on a.id = i.assignee_id left join user_account r on r.id = i.reporter_id
                where p.key = 'EX' and i.number = 1""");
        assertThat(ex1.get("summary")).isEqualTo("No confirmation e-mail after sending the contact form");
        assertThat(ex1.get("category")).isEqualTo("IN_PROGRESS");
        assertThat(ex1.get("assignee")).isEqualTo("ex.daan");
        assertThat(ex1.get("reporter")).isEqualTo("Sam Peters");
        Instant created = ((Timestamp) ex1.get("created_at")).toInstant();
        assertThat(Duration.between(created, Instant.now()).toDays()).isBetween(9L, 11L);

        // Support answered twice externally; Sam's reply is threaded in between.
        List<Map<String, Object>> comments = jdbc.queryForList("""
                select c.external, c.received, c.mail_message_id, c.created_at from comment c
                join issue i on i.id = c.issue_id join project p on p.id = i.project_id
                where p.key = 'EX' and i.number = 1 order by c.created_at""");
        assertThat(comments).extracting(c -> c.get("external")).containsExactly(true, false, false, true, false, false, false);
        assertThat(comments).extracting(c -> c.get("received")).containsExactly(false, true, false, false, false, false, false);

        // Budgets: EX with time and cost; TEST requires time, only some people have a rate.
        var ex = admin.get("/api/v1/projects/EX/budget");
        assertThat(ex.status()).as(ex.toString()).isEqualTo(200);
        assertThat(((Number) ex.json("$.amount")).doubleValue()).isEqualTo(2500.0);
        // Robin 25m at 65, Tess 1h30m at 75, Daan 10h30m at 90, Eva 45m at 60.
        assertThat(((Number) ex.json("$.used")).doubleValue()).isEqualTo(1129.58);
        var test = admin.get("/api/v1/projects/TEST/budget");
        assertThat((Boolean) test.json("$.timeRequired")).isTrue();
        assertThat((List<String>) test.json("$.blockedUsers[*].username")).contains("ex.robin")
                .doesNotContain("ex.tess", ADMIN);
        assertThat(jdbc.queryForObject("""
                select sum(t.minutes) from time_entry t join project p on p.id = t.project_id
                where p.key = 'PROC' and t.cost is null""", Long.class)).isEqualTo(1175L);
        assertThat(comments.getFirst().get("mail_message_id")).isNotNull();

        // EX has a column of custom statuses before Done: the fix waits for the retest, Robin's
        // draft text for a review.
        var board = admin.get("/api/v1/projects/EX/board/config");
        assertThat((List<String>) board.json("$.columns[*].name")).containsExactly("To Do", "In Progress", "Review",
                "Done");
        assertThat(one("""
                select s.name from issue i join project p on p.id = i.project_id join status s on s.id = i.status_id
                where p.key = 'EX' and i.number = 1 and s.project_id = p.id""")).isEqualTo("Ready for testing");
        assertThat(one("""
                select s.name from issue i join status s on s.id = i.status_id
                where i.summary = 'Check the text of the confirmation e-mail'""")).isEqualTo("In review");
        assertThat((List<String>) admin.get("/api/v1/projects/TEST/board/config").json("$.columns[*].name"))
                .doesNotContain("Review");

        // The test run of the valid submission failed; the keyboard run is not done.
        assertThat(one("""
                select r.outcome from issue_test_run r join issue i on i.id = r.issue_id
                where i.summary like 'Valid submission%'""")).isEqualTo("FAILED");

        // Alex's onboarding: two branches after the start date; the first day waits for both.
        assertThat(steps("Start of new employee Alex")).containsExactly("start-date=DONE", "accounts=DONE",
                "laptop=ACTIVE", "workplace=DONE", "first-day=WAITING", "access=WAITING", "first-week=WAITING");
        // The laptop purchase: the budget manager (a role) rejected it, so it is escalated.
        assertThat(steps("Laptop for Alex")).containsExactly("quote=DONE", "budget=ESCALATED", "order=WAITING",
                "receive=WAITING");
        assertThat(one("""
                select u.username from process_step s join issue i on i.id = s.issue_id
                join user_account u on u.id = i.assignee_id join process_definition_step d on d.id = s.definition_step_id
                join issue r on r.id = s.run_issue_id where r.summary = 'Laptop for Alex' and d.key = 'budget'"""))
                .isEqualTo("ex.lotte");
        // The release: acceptance rejected, reopened and done; the approval waits for two branches.
        assertThat(steps("Release and demonstrate the contact form")).containsExactly("scope=DONE",
                "acceptance=DONE", "packages=DONE", "demo-install=DONE", "release-notes=DONE", "demo-check=ACTIVE",
                "approve=WAITING", "announcement=WAITING", "demo-script=WAITING", "publish=WAITING");
        // The website update is finished, with the flyer skipped.
        assertThat(steps("Publish the new opening hours")).containsExactly("prepare=DONE", "review=DONE",
                "translate=DONE", "flyer=SKIPPED", "publish=DONE");
        assertThat(one("""
                select s.category from issue i join status s on s.id = i.status_id
                where i.summary = 'Publish the new opening hours'""")).isEqualTo("DONE");

        // Nothing waits to be sent, and nothing is dated today.
        assertThat(jdbc.queryForObject("select count(*) from outbox_event where processed_at is null and id > ?",
                Long.class, outbox)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from mail_message where id > ?", Long.class, mail)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from webhook_delivery where id > ?", Long.class, webhook))
                .isZero();
        assertThat(jdbc.queryForObject("""
                select count(*) from issue i join project p on p.id = i.project_id
                where p.key in ('EX', 'TEST', 'PROC') and i.updated_at > now() - interval '1 day'""", Long.class))
                .isZero();

        // The example people cannot log in.
        assertThat(client().login("ex.robin", "").status()).isNotEqualTo(200);
    }

    @Test
    void removeAndAddAgain() {
        ApiClient admin = setup(null, "");

        var removed = admin.delete("/api/v1/admin/examples");
        assertThat(removed.status()).as(removed.toString()).isEqualTo(200);
        assertThat((Boolean) removed.json("$.present")).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from project", Long.class)).isZero();
        assertThat(jdbc.queryForList("select username from user_account", String.class)).containsExactly(ADMIN);
        // EX's custom statuses and its own workflow scheme went with the project.
        assertThat(jdbc.queryForObject("""
                select (select count(*) from status where project_id is not null)
                     + (select count(*) from workflow_scheme where project_id is not null)
                     + (select count(*) from workflow where project_id is not null)""", Long.class)).isZero();

        var added = admin.post("/api/v1/admin/examples", "{}");
        assertThat(added.status()).as(added.toString()).isEqualTo(200);
        assertThat((List<String>) added.json("$.projects")).containsExactly("EX", "PROC", "TEST");

        var twice = admin.post("/api/v1/admin/examples", "{}");
        assertThat(twice.status()).isEqualTo(409);
        assertThat((String) twice.json("$.code")).isEqualTo("examples.present");
    }

    @Test
    void setupWithoutExamplesAndTakenKeys() {
        ApiClient admin = setup(null, ", \"examples\": false");
        assertThat(jdbc.queryForObject("select count(*) from project", Long.class)).isZero();

        var project = admin.post("/api/v1/projects", """
                {"key": "TEST", "name": "Our tests"}""");
        assertThat(project.status()).as(project.toString()).isEqualTo(201);

        var status = admin.get("/api/v1/admin/examples");
        assertThat((Boolean) status.json("$.present")).isFalse();
        assertThat((List<String>) status.json("$.keysTaken")).containsExactly("TEST");

        var added = admin.post("/api/v1/admin/examples", "{}");
        assertThat(added.status()).isEqualTo(409);
        assertThat((String) added.json("$.code")).isEqualTo("examples.keys-taken");
    }

    @Test
    void dutchSetupGetsDutchTexts() {
        setup("nl", "");
        assertThat(one("select name from project where key = 'EX'")).isEqualTo("Voorbeeldproject");
    }

    /** Every translation plays through, as German does here (the others have the same structure). */
    @Test
    void germanSetupGetsGermanTexts() {
        // The test database has only English and Dutch; German must be an enabled language.
        jdbc.update("insert into language (code, name, enabled, is_default) values ('de', 'Deutsch', true, false)");
        setup("de", "");
        assertThat(one("select name from project where key = 'EX'")).isEqualTo("Beispielprojekt");
        assertThat(one("select name from project where key = 'TEST'")).isEqualTo("Beispiel mit Tests");
    }

    @Test
    void otherLanguagesFallBackToEnglish() {
        assertThat(ExampleData.fileLanguage("nl-BE")).isEqualTo("nl");
        assertThat(ExampleData.fileLanguage("de")).isEqualTo("de");
        assertThat(ExampleData.fileLanguage("pt-BR")).isEqualTo("pt");
        assertThat(ExampleData.fileLanguage("pl")).isEqualTo("en");
        assertThat(ExampleData.fileLanguage(null)).isEqualTo("en");
        assertThat(ExampleData.fileLanguage("../../etc")).isEqualTo("en");
    }
}
