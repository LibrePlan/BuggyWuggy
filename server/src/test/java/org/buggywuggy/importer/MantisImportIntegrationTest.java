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
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Import from MantisBT (docs/plan-mantis-import.md), against {@link FakeMantis}. */
class MantisImportIntegrationTest extends IssueTestSupport {

    private FakeMantis mantis;
    private String base;
    private ApiClient admin;

    private static Map<String, Object> value(int id, String name) {
        return map("id", id, "name", name, "label", name);
    }

    private static Map<String, Object> person(int id, String login, String realName, String email) {
        Map<String, Object> p = map("id", id, "name", login, "real_name", realName);
        if (email != null) {
            p.put("email", email);
        }
        return p;
    }

    private static final Map<String, Object> ALICE = person(3, "alice", "Alice Liddell", "alice@example.org");
    private static final Map<String, Object> BOB = person(4, "bob", "Bob Builder", null);
    private static final Map<String, Object> DAVE = person(5, "dave", "Dave Example", null);

    private static Map<String, Object> issue(long id, long project, String summary, Map<String, Object> reporter,
            Map<String, Object> status, Map<String, Object> resolution) {
        return map("id", id, "summary", summary, "description", "", "project", map("id", project, "name", "Web Shop"),
                "category", map("id", 1, "name", "General"), "reporter", reporter, "status", status,
                "resolution", resolution, "view_state", value(10, "public"), "priority", value(30, "normal"),
                "severity", value(50, "minor"), "reproducibility", value(70, "have not tried"),
                "created_at", "2026-01-05T10:00:00+01:00", "updated_at", "2026-01-09T12:00:00+01:00",
                "tags", list(), "attachments", list(), "notes", list(), "relationships", list(), "history", list(),
                "custom_fields", list());
    }

    private static Map<String, Object> history(String at, Map<String, Object> user, String field, Object from,
            Object to) {
        return map("created_at", at, "user", user, "field", map("name", field, "label", field),
                "type", map("id", 0, "name", "field-updated"), "old_value", from, "new_value", to);
    }

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from import_source");
        jdbc.update("delete from outbox_event");
        mantis = new FakeMantis();
        base = mantis.url();
        admin = setupAndLoginAdmin();
        // alice@example.org: matched by e-mail address.
        createUser(admin, "alice", "alice-password-123");

        mantis.json("/users/me", map("id", 1, "name", "importer", "real_name", "Im Porter"));
        mantis.json("/projects", map("projects", list(
                map("id", 1, "name", "Web Shop", "description", "The shop", "enabled", true,
                        "view_state", value(10, "public"),
                        "categories", list(map("id", 1, "name", "General"), map("id", 2, "name", "Backend")),
                        "versions", list(map("id", 1, "name", "1.0", "released", true, "obsolete", false,
                                "timestamp", "2026-01-20T00:00:00+00:00"),
                                map("id", 2, "name", "1.1", "released", false, "obsolete", false)),
                        "subProjects", list(map("id", 10, "name", "Web Shop Mobile", "description", "The app",
                                "enabled", true, "view_state", value(50, "private")))),
                map("id", 2, "name", "Operations", "description", "", "enabled", true))));

        Map<String, Object> one = issue(11, 1, "Crash on start", ALICE, value(80, "resolved"), value(20, "fixed"));
        one.putAll(map("description", "Starting crashes, see #12 and *not bold*.",
                "steps_to_reproduce", "1. Open the shop\n2. It crashes",
                "additional_information", "Seen on Firefox.", "category", map("id", 2, "name", "Backend"),
                "priority", value(60, "immediate"), "severity", value(70, "crash"), "handler", DAVE,
                "target_version", map("id", 2, "name", "1.1"), "fixed_in_version", map("id", 1, "name", "1.0"),
                "platform", "PC", "os", "Linux", "reproducibility", value(10, "always"),
                "due_date", "2026-02-01T00:00:00+01:00", "tags", list(map("id", 1, "name", "regression")),
                "custom_fields", list(map("field", map("id", 1, "name", "Browser"), "value", "Firefox"))));
        one.put("attachments", list(
                map("id", 21, "reporter", ALICE, "created_at", "2026-01-08T10:00:00+01:00", "size", 4,
                        "content_type", "image/png", "filename", "shot.png"),
                map("id", 22, "reporter", ALICE, "created_at", "2026-01-05T10:00:00+01:00", "size", 3,
                        "content_type", "text/plain", "filename", "log.txt")));
        one.put("notes", list(
                map("id", 100, "reporter", BOB, "text", "Same here, see #12.", "view_state", value(10, "public"),
                        "type", "note", "time_tracking", map("duration", "1:30"),
                        "created_at", "2026-01-06T10:00:00+01:00", "updated_at", "2026-01-06T10:00:00+01:00"),
                map("id", 101, "reporter", BOB, "text", "Only for insiders", "view_state", value(50, "private"),
                        "type", "note", "created_at", "2026-01-07T10:00:00+01:00"),
                map("id", 102, "reporter", ALICE, "text", "Screenshot", "view_state", value(10, "public"),
                        "type", "note", "created_at", "2026-01-08T10:00:00+01:00",
                        "attachments", list(map("id", 21, "filename", "shot.png", "size", 4)))));
        one.put("relationships", list(
                map("id", 1, "issue", map("id", 12, "summary", "Show the basket", "project", map("id", 1,
                        "name", "Web Shop")), "type", map("id", 2, "name", "parent-of", "label", "parent of")),
                map("id", 2, "issue", map("id", 13), "type", map("id", 4, "name", "has-duplicate"))));
        one.put("history", list(
                map("created_at", "2026-01-05T10:00:00+01:00", "user", ALICE, "type",
                        map("id", 0, "name", "issue-new"), "message", "New Issue"),
                history("2026-01-07T09:00:00+01:00", ALICE, "summary", "Crash", "Crash on start"),
                history("2026-01-07T09:00:00+01:00", ALICE, "handler", BOB, DAVE),
                history("2026-01-07T09:00:00+01:00", ALICE, "priority", value(40, "high"), value(60, "immediate")),
                history("2026-01-09T12:00:00+01:00", DAVE, "status", value(50, "assigned"), value(80, "resolved")),
                history("2026-01-09T12:00:00+01:00", DAVE, "resolution", value(10, "open"), value(20, "fixed"))));

        Map<String, Object> two = issue(12, 1, "Show the basket", BOB, value(10, "new"), value(10, "open"));
        two.putAll(map("description", "Please show it.", "severity", value(10, "feature"),
                "relationships", list(map("id", 1, "issue", map("id", 11), "type", map("id", 3, "name", "child-of")))));
        Map<String, Object> three = issue(13, 1, "Crashes too", BOB, value(90, "closed"), value(60, "duplicate"));
        three.putAll(map("description", "Same crash.", "view_state", value(50, "private"), "handler", DAVE,
                "relationships", list(map("id", 2, "issue", map("id", 11), "type",
                        map("id", 0, "name", "duplicate-of")))));
        Map<String, Object> sub = issue(14, 10, "In the app", BOB, value(10, "new"), value(10, "open"));
        Map<String, Object> other = issue(15, 2, "In operations", BOB, value(10, "new"), value(10, "open"));
        mantis.issue(one);
        mantis.issue(two);
        mantis.issue(sub);
        mantis.issue(three);
        mantis.issue(other);

        mantis.json("/issues/11/files/21", map("files", list(map("id", 21, "filename", "shot.png", "size", 4,
                "content_type", "image/png",
                "content", Base64.getEncoder().encodeToString("PNG!".getBytes(StandardCharsets.UTF_8))))));
        mantis.json("/issues/11/files/22", map("files", list(map("id", 22, "filename", "log.txt", "size", 3,
                "content_type", "text/plain",
                "content", Base64.getEncoder().encodeToString("log".getBytes(StandardCharsets.UTF_8))))));
    }

    @AfterEach
    void tearDown() {
        mantis.close();
    }

    private Map<String, Object> waitFor(long jobId) throws InterruptedException {
        for (int i = 0; i < 300; i++) {
            Map<String, Object> job = admin.get("/api/v1/admin/import/jobs/" + jobId).json("$");
            if (!"RUNNING".equals(job.get("status"))) {
                return job;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("import did not finish");
    }

    @Test
    void connectsListsProjectsAndSuggestsAMapping() {
        var anonymous = admin.post("/api/v1/admin/import/mantis/connection", "{\"url\": \"%s\"}".formatted(base));
        assertThat(anonymous.status()).as(anonymous.toString()).isEqualTo(200);
        assertThat((String) anonymous.json("$.version")).isEqualTo("MantisBT 2.27.1");
        assertThat((Object) anonymous.json("$.login")).isNull();

        var connection = admin.post("/api/v1/admin/import/mantis/connection",
                "{\"url\": \"%s/view.php?id=11\", \"token\": \"%s\"}".formatted(base, FakeMantis.TOKEN));
        assertThat(connection.status()).as(connection.toString()).isEqualTo(200);
        assertThat((String) connection.json("$.url")).isEqualTo(base);
        assertThat((String) connection.json("$.login")).isEqualTo("importer");

        var wrongToken = admin.post("/api/v1/admin/import/mantis/connection",
                "{\"url\": \"%s\", \"token\": \"wrong\"}".formatted(base));
        assertThat(wrongToken.status()).isEqualTo(400);

        // No MantisBT 2.x there (a MantisBT 1.x, or another server): the message says so.
        var noRest = admin.post("/api/v1/admin/import/mantis/connection",
                "{\"url\": \"%s/elsewhere\"}".formatted(base.replace(FakeMantis.PATH, "")));
        assertThat(noRest.status()).isEqualTo(400);
        assertThat(noRest.body()).contains("MantisBT 2.0 or newer");

        var all = admin.post("/api/v1/admin/import/mantis/repositories",
                "{\"url\": \"%s\", \"token\": \"%s\", \"query\": \"\"}".formatted(base, FakeMantis.TOKEN));
        assertThat((List<String>) all.json("$[*].fullName")).containsExactly("Web Shop", "Web Shop Mobile",
                "Operations");
        assertThat((String) all.json("$[1].description")).isEqualTo("Subproject of Web Shop. The app");
        assertThat((Boolean) all.json("$[1].isPrivate")).isTrue();
        var search = admin.post("/api/v1/admin/import/mantis/repositories",
                "{\"url\": \"%s\", \"token\": \"%s\", \"query\": \"mobile\"}".formatted(base, FakeMantis.TOKEN));
        assertThat((List<String>) search.json("$[*].fullName")).containsExactly("Web Shop Mobile");

        var analysis = admin.post("/api/v1/admin/import/mantis/analysis",
                "{\"url\": \"%s\", \"token\": \"%s\", \"repository\": \"Web Shop\"}".formatted(base, FakeMantis.TOKEN));
        assertThat(analysis.status()).as(analysis.toString()).isEqualTo(200);
        // Not the issue of the subproject.
        assertThat((Integer) analysis.json("$.issues")).isEqualTo(3);
        assertThat((Integer) analysis.json("$.openIssues")).isEqualTo(1);
        assertThat((List<Integer>) analysis.json("$.labels[?(@.name == 'type:bug')].suggestion.id"))
                .containsExactly((int) typeId("Bug"));
        assertThat((List<Integer>) analysis.json("$.labels[?(@.name == 'type:feature')].suggestion.id"))
                .containsExactly((int) typeId("Feature"));
        assertThat((List<String>) analysis.json("$.labels[?(@.name == 'priority/immediate')].suggestion.target"))
                .containsExactly("PRIORITY");
        assertThat((List<String>) analysis.json("$.labels[?(@.name == 'component/Backend')].suggestion.target"))
                .containsExactly("COMPONENT");
        assertThat((List<String>) analysis.json("$.users[?(@.login == 'alice')].suggestion.username"))
                .containsExactly("alice"); // by e-mail address
        // Paged: the fake gives two issues per page.
        assertThat(mantis.requests).anyMatch(r -> r.startsWith("/mantis/api/rest/index.php/issues ")
                && r.contains("project_id=1") && r.contains("page=2"));
    }

    @Test
    void importsIssuesWithNotesTimeHistoryRelationshipsFilesAndPrivacyAndOnlyReads() throws Exception {
        var started = admin.post("/api/v1/admin/import/mantis/jobs", """
                {"url": "%s", "token": "%s", "repository": "Web Shop",
                 "newProject": {"key": "SHOP", "name": "Shop"}, "issueTypeId": %d,
                 "labels": {"type:bug": {"target": "ISSUE_TYPE", "id": %d},
                            "type:feature": {"target": "ISSUE_TYPE", "id": %d},
                            "priority/immediate": {"target": "PRIORITY", "id": %d},
                            "priority/normal": {"target": "IGNORE"},
                            "severity/minor": {"target": "IGNORE"},
                            "severity/crash": {"target": "LABEL"},
                            "component/Backend": {"target": "COMPONENT"},
                            "component/General": {"target": "IGNORE"}},
                 "users": {}}"""
                .formatted(base, FakeMantis.TOKEN, typeId("Task"), typeId("Bug"), typeId("Feature"),
                        jdbc.queryForObject("select id from priority where name = 'Highest'", Long.class)));
        assertThat(started.status()).as(started.toString()).isEqualTo(201);
        Map<String, Object> job = waitFor(((Number) started.json("$.id")).longValue());
        assertThat(job.get("status")).as(job.toString()).isEqualTo("SUCCEEDED");
        assertThat(job).extractingByKey("counters").asString()
                .contains("issuesTotal=3", "issuesImported=3", "comments=2", "attachments=2");

        var one = admin.get("/api/v1/issues/SHOP-1");
        assertThat((String) one.json("$.origin.kind")).isEqualTo("MANTIS");
        assertThat((String) one.json("$.origin.key")).isEqualTo("#11");
        assertThat((String) one.json("$.origin.url")).isEqualTo(base + "/view.php?id=11");
        assertThat((String) one.json("$.issueType.name")).isEqualTo("Bug");
        assertThat((String) one.json("$.priority.name")).isEqualTo("Highest");
        assertThat((List<String>) one.json("$.components[*].name")).containsExactly("Backend");
        assertThat((List<String>) one.json("$.labels")).contains("regression", "severity/crash");
        // Fixed in 1.0 (planned for 1.1).
        assertThat((String) one.json("$.fixVersions[0].name")).isEqualTo("1.0");
        assertThat((String) one.json("$.dueDate")).isEqualTo("2026-02-01");
        assertThat((String) one.json("$.reporter.username")).isEqualTo("alice");
        assertThat((String) one.json("$.assignee.displayName")).isEqualTo("Dave Example");
        assertThat((String) one.json("$.resolvedAt")).startsWith("2026-01-09T11:00");
        assertThat((String) one.json("$.description")).startsWith("Starting crashes, see ").contains(
                "SHOP-2", "\\*not bold\\*.", "### Steps to reproduce\n\n1. Open the shop\n2. It crashes",
                "### Additional information\n\nSeen on Firefox.",
                "| Field | Value |\n|---|---|\n| Platform | PC |\n| OS | Linux |\n| Reproducibility | always |\n"
                        + "| Browser | Firefox |");

        // The private note is left out; the time of a note is its time spent; the file of a
        // note is on that note, the other one on the issue.
        var comments = admin.get("/api/v1/issues/SHOP-1/comments");
        assertThat((List<String>) comments.json("$[*].body")).hasSize(2);
        assertThat((String) comments.json("$[0].body")).startsWith("Same here, see ").contains("SHOP-2");
        assertThat((String) comments.json("$[0].author.displayName")).isEqualTo("Bob Builder");
        assertThat(jdbc.queryForObject("""
                select t.minutes from time_entry t join comment c on c.id = t.comment_id
                where c.body like 'Same here%'""", Integer.class)).isEqualTo(90);
        assertThat(jdbc.queryForList("""
                select a.file_name from attachment a join issue i on i.id = a.issue_id
                where i.origin_key = '#11' order by a.file_name""", String.class))
                .containsExactly("log.txt", "shot.png");

        // 11 is the parent of 12 (12 blocks 11); 13 is a duplicate of 11.
        assertThat(admin.get("/api/v1/issues/SHOP-1/links").body())
                .contains("is blocked by", "is duplicated by", "SHOP-2", "SHOP-3");
        assertThat(jdbc.queryForObject("select count(*) from issue_link", Long.class)).isEqualTo(2);

        var two = admin.get("/api/v1/issues/SHOP-2");
        assertThat((String) two.json("$.issueType.name")).isEqualTo("Feature");
        assertThat((String) two.json("$.description")).isEqualTo("Please show it.");
        assertThat((Boolean) jdbc.queryForObject("select restricted from issue where origin_key = '#12'",
                Boolean.class)).isFalse();

        // The private issue is restricted, with its reporter as viewer (the assignee sees it anyway).
        var three = admin.get("/api/v1/issues/SHOP-3");
        assertThat((String) three.json("$.resolution.name")).isEqualTo("Duplicate");
        assertThat((List<String>) three.json("$.labels")).doesNotContain("restricted");
        assertThat((Boolean) jdbc.queryForObject("select restricted from issue where origin_key = '#13'",
                Boolean.class)).isTrue();
        assertThat(jdbc.queryForList("""
                select u.display_name from issue_viewer v join user_account u on u.id = v.user_id
                join issue i on i.id = v.issue_id where i.origin_key = '#13'""", String.class))
                .containsExactly("Bob Builder");

        var history = admin.get("/api/v1/issues/SHOP-1/history");
        assertThat(history.body()).contains("\"fromText\":\"Crash\"", "\"toText\":\"Crash on start\"",
                "\"toText\":\"MantisBT #11\"");
        List<String> assignees = history.json("$[*].items[?(@.field == 'assignee')].fromText");
        assertThat(assignees).containsExactly("Bob Builder");

        assertThat(mantis.methods).isNotEmpty().containsOnly("GET");
        assertThat(mantis.requests).allMatch(r -> !r.contains("/api/rest/index.php/") || r.endsWith(FakeMantis.TOKEN));
        assertThat(jdbc.queryForObject("select count(*) from outbox_event", Long.class)).isZero();

        // A second run only adds: nothing new here.
        long projectId = jdbc.queryForObject("select id from project where key = 'SHOP'", Long.class);
        var again = admin.post("/api/v1/admin/import/mantis/jobs", """
                {"url": "%s", "token": "%s", "repository": "Web Shop", "projectId": %d, "issueTypeId": %d,
                 "labels": {}, "users": {}}""".formatted(base, FakeMantis.TOKEN, projectId, typeId("Task")));
        assertThat(again.status()).as(again.toString()).isEqualTo(201);
        Map<String, Object> second = waitFor(((Number) again.json("$.id")).longValue());
        assertThat(second.get("status")).as(second.toString()).isEqualTo("SUCCEEDED");
        assertThat(jdbc.queryForObject("select count(*) from issue where origin_key like '#%'", Long.class))
                .isEqualTo(3);
    }
}
