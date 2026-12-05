/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.buggywuggy.importer.FakeBugzilla.map;
import static org.buggywuggy.importer.FakeMantis.list;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Migrating a whole server, project by project (docs/plan-server-import.md), against {@link FakeMantis}. */
class ServerMigrationIntegrationTest extends IssueTestSupport {

    @Autowired
    private ImportMigrations migrations;

    private FakeMantis mantis;
    private String base;
    private ApiClient admin;

    private static Map<String, Object> value(int id, String name) {
        return map("id", id, "name", name, "label", name);
    }

    private static final Map<String, Object> ALICE = map("id", 3, "name", "alice", "real_name", "Alice Liddell",
            "email", "alice@example.org");
    private static final Map<String, Object> BOB = map("id", 4, "name", "bob", "real_name", "Bob Builder");

    private static Map<String, Object> issue(long id, long project, String summary, String description,
            Map<String, Object> reporter) {
        return map("id", id, "summary", summary, "description", description, "project", map("id", project),
                "category", map("id", 1, "name", "General"), "reporter", reporter, "status", value(10, "new"),
                "resolution", value(10, "open"), "view_state", value(10, "public"), "priority", value(30, "normal"),
                "severity", value(50, "minor"), "created_at", "2026-01-05T10:00:00+01:00",
                "updated_at", "2026-01-09T12:00:00+01:00");
    }

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from import_migration");
        jdbc.update("delete from import_source");
        jdbc.update("delete from outbox_event");
        mantis = new FakeMantis();
        base = mantis.url();
        admin = setupAndLoginAdmin();
        createUser(admin, "alice", "alice-password-123");

        List<Object> projects = new ArrayList<>(List.of(
                map("id", 1, "name", "Web Shop", "description", "The shop", "enabled", true,
                        "view_state", value(10, "public"),
                        "subProjects", list(map("id", 10, "name", "Web Shop Mobile", "enabled", true,
                                "view_state", value(50, "private")))),
                map("id", 2, "name", "Operations", "enabled", true, "view_state", value(50, "private"))));
        // More than the 50 the wizard lists.
        for (int i = 1; i <= 60; i++) {
            projects.add(map("id", 100 + i, "name", "Extra " + i, "enabled", true, "view_state", value(10, "public")));
        }
        mantis.json("/users/me", map("id", 1, "name", "importer"));
        mantis.json("/projects", map("projects", projects));

        // #11 mentions and relates to #15 in Operations, imported after it.
        Map<String, Object> crash = issue(11, 1, "Crash on start", "Starting crashes, see #15.", ALICE);
        crash.putAll(map("severity", value(70, "crash"), "handler", BOB, "relationships", list(
                map("id", 1, "issue", map("id", 15), "type", map("id", 1, "name", "related-to")))));
        mantis.issue(crash);
        mantis.issue(issue(12, 1, "Show the basket", "Please.", BOB));
        Map<String, Object> ops = issue(15, 2, "Server down", "Also #11.", ALICE);
        ops.put("notes", list(map("id", 200, "reporter", BOB, "text", "Looking", "view_state", value(10, "public"),
                "type", "note", "created_at", "2026-01-06T10:00:00+01:00")));
        mantis.issue(ops);
    }

    @AfterEach
    void tearDown() {
        mantis.close();
    }

    private Map<String, Object> migration(long id) {
        var response = admin.get("/api/v1/admin/import/migrations/" + id);
        assertThat(response.status()).as(response.toString()).isEqualTo(200);
        return response.json("$");
    }

    private long projectId(long migration, String name) {
        List<Integer> ids = admin.get("/api/v1/admin/import/migrations/" + migration)
                .json("$.projects[?(@.name == '" + name + "')].id");
        return ids.getFirst();
    }

    private String state(long migration, String name) {
        List<String> states = admin.get("/api/v1/admin/import/migrations/" + migration)
                .json("$.projects[?(@.name == '" + name + "')].state");
        return states.getFirst();
    }

    /** Until nothing of the migration waits or runs. */
    private void waitForQueue(long migration) throws InterruptedException {
        for (int i = 0; i < 400; i++) {
            Map<String, Object> totals = admin.get("/api/v1/admin/import/migrations/" + migration).json("$.totals");
            if (((Number) totals.get("waiting")).intValue() == 0 && ((Number) totals.get("running")).intValue() == 0) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("the queue did not finish");
    }

    private Map<String, Object> waitForJob(long jobId) throws InterruptedException {
        for (int i = 0; i < 300; i++) {
            Map<String, Object> job = admin.get("/api/v1/admin/import/jobs/" + jobId).json("$");
            if (!"RUNNING".equals(job.get("status"))) {
                return job;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("job did not finish");
    }

    private long create() {
        var created = admin.post("/api/v1/admin/import/migrations", """
                {"kind": "mantis", "url": "%s", "token": "%s"}""".formatted(base, FakeMantis.TOKEN));
        assertThat(created.status()).as(created.toString()).isEqualTo(201);
        return ((Number) created.json("$.id")).longValue();
    }

    @Test
    void proposedKeysKeepNumbersWhole() {
        assertThat(ImportMigrations.suggestKey("Team 10")).isEqualTo("T10");
        assertThat(ImportMigrations.suggestKey("Web Shop")).isEqualTo("WS");
        assertThat(ImportMigrations.suggestKey("Operations")).isEqualTo("OPE");
        assertThat(ImportMigrations.suggestKey("2026")).isEqualTo("PRJ");
    }

    @Test
    void importsAServerProjectByProjectAndUpdatesReferencesAcrossProjects() throws Exception {
        long id = create();
        Map<String, Object> m = migration(id);
        assertThat(m.get("name")).isEqualTo("127.0.0.1");
        assertThat(m.get("version")).isEqualTo("MantisBT 2.27.1");
        assertThat(m.get("tokenAvailable")).isEqualTo(true);
        assertThat(m.toString()).doesNotContain(FakeMantis.TOKEN);
        // Stored encrypted, not as it is.
        byte[] stored = jdbc.queryForObject("select token_encrypted from import_migration where id = ?", byte[].class,
                id);
        assertThat(stored).isNotNull();
        assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain(FakeMantis.TOKEN);

        // All projects, also past 50; proposals for new projects; private ones restricted.
        assertThat(((Map<?, ?>) m.get("totals")).get("projects")).isEqualTo(63);
        var get = admin.get("/api/v1/admin/import/migrations/" + id);
        assertThat((List<String>) get.json("$.projects[?(@.name == 'Web Shop')].newKey")).containsExactly("WS");
        assertThat((List<String>) get.json("$.projects[?(@.name == 'Web Shop Mobile')].newKey")).containsExactly("WSM");
        assertThat((List<Boolean>) get.json("$.projects[?(@.name == 'Web Shop Mobile')].restricted"))
                .containsExactly(true);
        assertThat((List<Boolean>) get.json("$.projects[?(@.name == 'Web Shop')].restricted")).containsExactly(false);
        assertThat((List<String>) get.json("$.projects[?(@.name == 'Extra 1')].state")).containsExactly("NOT_STARTED");

        long shop = projectId(id, "Web Shop");
        long operations = projectId(id, "Operations");
        var target = admin.put("/api/v1/admin/import/migrations/%d/projects/%d".formatted(id, operations),
                "{\"newKey\": \"ops\", \"newName\": \"Operations\"}");
        assertThat(target.status()).as(target.toString()).isEqualTo(200);

        // Two at once: the second waits for the first.
        var queued = admin.post("/api/v1/admin/import/migrations/%d/import".formatted(id),
                "{\"projectIds\": [%d, %d]}".formatted(shop, operations));
        assertThat(queued.status()).as(queued.toString()).isEqualTo(200);
        assertThat(state(id, "Operations")).isIn("WAITING", "RUNNING", "DONE");
        waitForQueue(id);
        assertThat(state(id, "Web Shop")).isEqualTo("DONE");
        assertThat(state(id, "Operations")).isEqualTo("DONE");

        // Created on import; WS-1 waited for #15.
        var crash = admin.get("/api/v1/issues/WS-1");
        assertThat((String) crash.json("$.description")).contains(base + "/view.php?id=15");
        assertThat((String) admin.get("/api/v1/issues/OPS-1").json("$.description")).contains("WS-1");
        assertThat(((Number) migration(id).get("pendingLinks")).intValue()).isEqualTo(1);

        // People are the same accounts in both projects: one bob.
        assertThat(jdbc.queryForObject("select count(*) from user_account where display_name = 'Bob Builder'",
                Integer.class)).isEqualTo(1);
        var mapping = admin.get("/api/v1/admin/import/migrations/%d/mapping".formatted(id));
        assertThat((List<String>) mapping.json("$.users[*].login")).contains("alice", "bob");
        assertThat((List<String>) mapping.json("$.labels[?(@.name == 'type:bug')].rule.target"))
                .containsExactly("ISSUE_TYPE");
        // Suggested and used: the crash is a Bug.
        assertThat((String) crash.json("$.issueType.name")).isEqualTo("Bug");

        // Operations was private: only its own people, not the group users.
        long opsProject = jdbc.queryForObject("select id from project where key = 'OPS'", Long.class);
        assertThat(jdbc.queryForObject("""
                select count(*) from project_role_actor a join project_role r on r.id = a.project_role_id
                where a.project_id = ? and r.name = 'Users' and a.group_id is not null""", Integer.class, opsProject))
                .isZero();
        assertThat(jdbc.queryForList("""
                select u.username from project_role_actor a join project_role r on r.id = a.project_role_id
                join user_account u on u.id = a.user_id where a.project_id = ? and r.name = 'Users'""", String.class,
                opsProject)).containsExactly("alice");
        long shopProject = jdbc.queryForObject("select id from project where key = 'WS'", Long.class);
        assertThat(jdbc.queryForObject("""
                select count(*) from project_role_actor a join project_role r on r.id = a.project_role_id
                where a.project_id = ? and r.name = 'Users' and a.group_id is not null""", Integer.class, shopProject))
                .isEqualTo(1);

        // Update references: the link to #15 becomes OPS-1, the waiting link is made.
        var relink = admin.post("/api/v1/admin/import/migrations/%d/relink".formatted(id), "{}");
        assertThat(relink.status()).as(relink.toString()).isEqualTo(200);
        Map<String, Object> job = waitForJob(((Number) relink.json("$.relinkJob.id")).longValue());
        assertThat(job.get("status")).as(job.toString()).isEqualTo("SUCCEEDED");
        assertThat((String) admin.get("/api/v1/issues/WS-1").json("$.description"))
                .isEqualTo("Starting crashes, see OPS-1.");
        assertThat((List<String>) admin.get("/api/v1/issues/WS-1/links").json("$[*].issue.key")).contains("OPS-1");
        assertThat(((Number) migration(id).get("pendingLinks")).intValue()).isZero();

        // Again: only what is new; nothing new.
        admin.post("/api/v1/admin/import/migrations/%d/import".formatted(id), "{\"projectIds\": [%d]}".formatted(shop));
        waitForQueue(id);
        var again = admin.get("/api/v1/admin/import/migrations/" + id);
        assertThat((List<Integer>) again.json("$.projects[?(@.name == 'Web Shop')].lastJob.counters.issuesImported"))
                .containsExactly(0);
        assertThat((List<Integer>) again.json("$.projects[?(@.name == 'Web Shop')].jobs")).containsExactly(2);

        assertThat(mantis.methods).containsOnly("GET");

        // Finished: read-only, the token is gone.
        var finished = admin.post("/api/v1/admin/import/migrations/%d/finish".formatted(id), "{}");
        assertThat((String) finished.json("$.status")).isEqualTo("FINISHED");
        assertThat(jdbc.queryForObject("select token_encrypted from import_migration where id = ?", byte[].class, id))
                .isNull();
        assertThat(admin.post("/api/v1/admin/import/migrations/%d/import".formatted(id),
                "{\"projectIds\": [%d]}".formatted(shop)).status()).isEqualTo(409);
    }

    @Test
    void forgetsTheTokenAfter24HoursWithoutUseAndAsksForIt() throws Exception {
        long id = create();
        jdbc.update("update import_migration set token_used_at = now() - interval '23 hours' where id = ?", id);
        migrations.forgetUnusedTokens();
        assertThat(migrations.tokenFor(id)).contains(FakeMantis.TOKEN);

        jdbc.update("update import_migration set token_used_at = now() - interval '25 hours' where id = ?", id);
        migrations.forgetUnusedTokens();
        assertThat(migrations.tokenFor(id)).isEmpty();
        assertThat(migration(id).get("tokenAvailable")).isEqualTo(false);

        // Nothing can be queued without it; given again, it is.
        long shop = projectId(id, "Web Shop");
        var refused = admin.post("/api/v1/admin/import/migrations/%d/import".formatted(id),
                "{\"projectIds\": [%d]}".formatted(shop));
        assertThat(refused.status()).isEqualTo(409);
        assertThat(refused.body()).contains("Enter it again");
        var wrong = admin.put("/api/v1/admin/import/migrations/%d/token".formatted(id), "{\"token\": \"wrong\"}");
        assertThat(wrong.status()).isEqualTo(400);
        var again = admin.put("/api/v1/admin/import/migrations/%d/token".formatted(id),
                "{\"token\": \"%s\"}".formatted(FakeMantis.TOKEN));
        assertThat(again.status()).as(again.toString()).isEqualTo(200);
        assertThat((Boolean) again.json("$.tokenAvailable")).isTrue();
    }

    @Test
    void withoutCreatingProjectsEveryProjectNeedsATargetAndKeysStayUnique() {
        admin.post("/api/v1/projects", "{\"key\": \"WS\", \"name\": \"Web Shop\"}");
        long id = create();
        var get = admin.get("/api/v1/admin/import/migrations/" + id);
        // WS and the name are taken already.
        assertThat((List<String>) get.json("$.projects[?(@.name == 'Web Shop')].newKey")).containsExactly("WS2");
        assertThat((List<String>) get.json("$.projects[?(@.name == 'Web Shop')].newName"))
                .containsExactly("Web Shop (2)");
        // Extra 1 … Extra 60 all propose E1 … : unique.
        List<String> keys = get.json("$.projects[*].newKey");
        assertThat(keys).doesNotHaveDuplicates();

        admin.put("/api/v1/admin/import/migrations/" + id, "{\"createProjects\": false}");
        long shop = projectId(id, "Web Shop");
        var refused = admin.post("/api/v1/admin/import/migrations/%d/import".formatted(id),
                "{\"projectIds\": [%d]}".formatted(shop));
        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.body()).contains("creating projects on import is switched off");

        // The key of a new project is checked again just before queueing.
        admin.put("/api/v1/admin/import/migrations/" + id, "{\"createProjects\": true}");
        admin.put("/api/v1/admin/import/migrations/%d/projects/%d".formatted(id, shop), "{\"newKey\": \"WS\"}");
        var taken = admin.post("/api/v1/admin/import/migrations/%d/import".formatted(id),
                "{\"projectIds\": [%d]}".formatted(shop));
        assertThat(taken.status()).isEqualTo(409);
        assertThat(taken.body()).contains("WS");
    }
}
