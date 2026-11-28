/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The schema ai_read, which an AI server reads. Most important: its permission functions must
 * say for every user and issue what BuggyWuggy itself says (the matrix test), because the AI
 * server shows nothing else to a user.
 */
class AiReadIntegrationTest extends IssueTestSupport {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private AiReadCleanup cleanup;

    private final Map<String, ApiClient> clients = new LinkedHashMap<>();
    private final Map<String, Long> userIds = new LinkedHashMap<>();

    private long user(ApiClient admin, String name) {
        long id = createUser(admin, name, name + "-password-1234");
        userIds.put(name, id);
        return id;
    }

    private long issueId(String key) {
        return jdbc.queryForObject("""
                select i.id from issue i join project p on p.id = i.project_id
                where p.key || '-' || i.number = ?""", Long.class, key);
    }

    private void restrict(ApiClient admin, String key, String viewers) {
        var response = admin.put("/api/v1/issues/" + key + "/restriction", """
                {"restricted": true%s}""".formatted(viewers.isEmpty() ? "" : ", " + viewers));
        assertThat(response.status()).as(response.toString()).isEqualTo(200);
    }

    /**
     * Open project OP (everyone browses) and private project PP (only its developers). dev is a
     * developer of both, asg of OP; vic is a viewer of one restricted issue, gus is in the group
     * Security, which views another; out has no role anywhere; aud is an auditor of OP and so holds
     * View restricted issues there.
     */
    @Test
    void permissionFunctionsAgreeWithBuggyWuggy() {
        ApiClient admin = setupAndLoginAdmin();
        userIds.put("admin", jdbc.queryForObject("select id from user_account where username = 'admin'", Long.class));
        clients.put("admin", admin);
        createProject(admin, "OP", "Open");
        createProject(admin, "PP", "Private");
        admin.delete("/api/v1/projects/PP/roles/" + roleId("Users") + "/groups/" + groupId("users"));
        long dev = user(admin, "dev");
        long asg = user(admin, "asg");
        long vic = user(admin, "vic");
        long gus = user(admin, "gus");
        user(admin, "out");
        long aud = user(admin, "aud");
        long developers = roleId("Developers");
        for (String project : List.of("OP", "PP")) {
            admin.put("/api/v1/projects/" + project + "/roles/" + developers + "/users/" + dev, null);
        }
        admin.put("/api/v1/projects/OP/roles/" + developers + "/users/" + asg, null);
        admin.put("/api/v1/projects/OP/roles/" + roleId("Auditors") + "/users/" + aud, null);
        long security = ((Number) admin.post("/api/v1/admin/groups", """
                {"name": "Security"}""").json("$.id")).longValue();
        admin.put("/api/v1/admin/groups/" + security + "/members/" + gus, null);

        List<String> keys = new ArrayList<>();
        keys.add(createIssue(admin, "OP", "Bug", "Ordinary"));
        String forVic = createIssue(admin, "OP", "Bug", "Viewer vic");
        restrict(admin, forVic, "\"userIds\": [%d]".formatted(vic));
        String forSecurity = createIssue(admin, "OP", "Bug", "Viewer group Security");
        restrict(admin, forSecurity, "\"groupIds\": [%d]".formatted(security));
        String forAsg = createIssue(admin, "OP", "Bug", "Assigned to asg");
        restrict(admin, forAsg, "");
        assertThat(admin.patch("/api/v1/issues/" + forAsg, """
                {"assigneeId": %d}""".formatted(asg)).status()).isEqualTo(200);
        String nobody = createIssue(admin, "OP", "Bug", "Restricted, no viewers");
        restrict(admin, nobody, "");
        keys.addAll(List.of(forVic, forSecurity, forAsg, nobody));
        keys.add(createIssue(admin, "PP", "Bug", "Private"));
        String privateRestricted = createIssue(admin, "PP", "Bug", "Private, restricted");
        restrict(admin, privateRestricted, "\"userIds\": [%d]".formatted(vic));
        keys.add(privateRestricted);

        for (String name : userIds.keySet()) {
            clients.computeIfAbsent(name, n -> loginAs(n, n + "-password-1234"));
        }
        Long[] ids = keys.stream().map(this::issueId).toArray(Long[]::new);
        int checked = 0;
        for (var user : userIds.entrySet()) {
            Set<Long> visible = new HashSet<>(jdbc.queryForList(
                    "select ai_read.visible_issues(?, ?::bigint[])", Long.class, user.getValue(), ids));
            for (int i = 0; i < keys.size(); i++) {
                boolean bw = clients.get(user.getKey()).get("/api/v1/issues/" + keys.get(i)).status() == 200;
                assertThat(visible.contains(ids[i])).as("%s sees %s", user.getKey(), keys.get(i)).isEqualTo(bw);
                checked++;
            }
            Set<Long> projects = new HashSet<>(jdbc.queryForList(
                    "select ai_read.browsable_projects(?)", Long.class, user.getValue()));
            for (String project : List.of("OP", "PP")) {
                boolean bw = clients.get(user.getKey()).get("/api/v1/projects/" + project).status() == 200;
                long id = jdbc.queryForObject("select id from project where key = ?", Long.class, project);
                assertThat(projects.contains(id)).as("%s browses %s", user.getKey(), project).isEqualTo(bw);
            }
        }
        assertThat(checked).isEqualTo(userIds.size() * keys.size());
        // The matrix is not trivial: someone sees each restricted issue, and someone does not.
        assertThat(jdbc.queryForList("select ai_read.visible_issues(?, ?::bigint[])", Long.class, vic, ids))
                .contains(issueId(forVic))
                .doesNotContain(issueId(forSecurity), issueId(privateRestricted));
        assertThat(jdbc.queryForList("select ai_read.visible_issues(?, ?::bigint[])", Long.class, aud, ids))
                .contains(issueId(nobody)).doesNotContain(issueId(privateRestricted));

        // Comments follow their issue.
        long comment = ((Number) admin.post("/api/v1/issues/" + forSecurity + "/comments", """
                {"body": "Only for Security."}""").json("$.id")).longValue();
        assertThat(jdbc.queryForList("select ai_read.visible_comments(?, ?::bigint[])", Long.class, gus,
                new Long[] {comment})).containsExactly(comment);
        assertThat(jdbc.queryForList("select ai_read.visible_comments(?, ?::bigint[])", Long.class, vic,
                new Long[] {comment})).isEmpty();

        // Global permissions: everyone may use the AI by default, an inactive user nothing.
        assertThat(jdbc.queryForMap("select * from ai_read.user_access(?)", userIds.get("admin")))
                .containsEntry("active", true).containsEntry("use_ai", true).containsEntry("administer", true);
        assertThat(jdbc.queryForMap("select * from ai_read.user_access(?)", gus))
                .containsEntry("active", true).containsEntry("use_ai", true).containsEntry("administer", false);
        long before = jdbc.queryForObject("select ai_read.ai_user_count()", Long.class);
        assertThat(before).isEqualTo(userIds.size());
        jdbc.update("update user_account set active = false where id = ?", out());
        assertThat(jdbc.queryForMap("select * from ai_read.user_access(?)", out()))
                .containsEntry("active", false).containsEntry("use_ai", false);
        assertThat(jdbc.queryForList("select ai_read.browsable_projects(?)", Long.class, out())).isEmpty();
        assertThat(jdbc.queryForObject("select ai_read.ai_user_count()", Long.class)).isEqualTo(before - 1);
        assertThat(jdbc.queryForMap("select * from ai_read.user_access(?)", -5L)).containsEntry("active", false);
    }

    private long out() {
        return userIds.get("out");
    }

    @Test
    void changesOfIssuesCommentsAndProjectsAreFed() {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "CF", "Change feed");
        long horizon = jdbc.queryForObject("select ai_read.changes_horizon()", Long.class);
        String key = createIssue(admin, "CF", "Bug", "Fed");
        long issue = issueId(key);
        admin.post("/api/v1/issues/" + key + "/comments", """
                {"body": "A comment."}""");
        admin.patch("/api/v1/projects/CF", """
                {"aiExcluded": true}""");
        var excluded = jdbc.queryForObject("select ai_excluded from ai_read.project where key = 'CF'", Boolean.class);
        assertThat(excluded).isTrue();

        List<Map<String, Object>> changes = jdbc.queryForList(
                "select * from ai_read.changes_after(?, 0, 1000)", horizon);
        assertThat(changes).isNotEmpty()
                .allSatisfy(c -> assertThat((Long) c.get("xid")).isGreaterThanOrEqualTo(horizon));
        // In (xid, seq) order, and the cursor of the last row leaves nothing more.
        var last = changes.getLast();
        assertThat(jdbc.queryForList("select * from ai_read.changes_after(?, ?, 1000)", last.get("xid"),
                last.get("seq"))).isEmpty();
        assertThat(jdbc.queryForList("select * from ai_read.changes_after(?, 0, 2)", horizon)).hasSize(2)
                .isEqualTo(changes.subList(0, 2));
        assertThat(changes).anySatisfy(c -> {
            assertThat(c.get("kind")).isEqualTo("CHANGED");
            assertThat(c.get("issue_id")).isEqualTo(issue);
        });
        assertThat(changes).anySatisfy(c -> assertThat(c.get("kind")).isEqualTo("PROJECT_CHANGED"));

        admin.delete("/api/v1/issues/" + key);
        assertThat(jdbc.queryForList("select kind from ai_read.changes_after(?, 0, 1000) where issue_id = ?",
                String.class, horizon, issue)).contains("DELETED");

        // Old changes are removed, and readers learn up to where.
        assertThat(jdbc.queryForObject("select ai_read.changes_pruned_until()", Long.class)).isZero();
        jdbc.update("update integration_change set at = now() - interval '31 days' where issue_id = ?", issue);
        long oldest = jdbc.queryForObject(
                "select max(xid::text::bigint) from integration_change where issue_id = ?", Long.class, issue);
        cleanup.clean();
        assertThat(jdbc.queryForObject("select count(*) from integration_change where issue_id = ?", Long.class,
                issue)).isZero();
        assertThat(jdbc.queryForObject("select ai_read.changes_pruned_until()", Long.class)).isEqualTo(oldest);
        jdbc.update("delete from integration_change_pruned");
        assertThat(jdbc.queryForObject("select ai_read.interface_version()", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select ai_read.instance_id()", String.class)).hasSize(36);
    }

    /** The statements of Administration → AI server give an account ai_read, and no table of BuggyWuggy. */
    @Test
    void anAccountWithTheGrantsReadsOnlyAiRead() throws SQLException {
        setupAndLoginAdmin();
        String database = jdbc.queryForObject("select current_database()", String.class);
        String owner = jdbc.queryForObject(
                "select nspowner::regrole::text from pg_namespace where nspname = 'ai_read'", String.class);
        String account = "ai_read_test_" + System.nanoTime();
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            for (String sql : List.of(
                    "create role " + account + " login password 'not-used'",
                    "alter role " + account + " set default_transaction_read_only = on",
                    "grant connect on database " + database + " to " + account,
                    "grant usage on schema ai_read to " + account,
                    "grant select on all tables in schema ai_read to " + account,
                    "grant execute on all functions in schema ai_read to " + account,
                    "alter default privileges for role " + owner + " in schema ai_read grant select on tables to " + account,
                    "alter default privileges for role " + owner + " in schema ai_read grant execute on functions to " + account)) {
                s.execute(sql);
            }
            try {
                s.execute("set role " + account);
                s.executeQuery("select count(*) from ai_read.issue").close();
                s.executeQuery("select ai_read.ai_user_count()").close();
                s.executeQuery("select * from ai_read.changes_after(0, 0, 10)").close();
                assertThatThrownBy(() -> s.executeQuery("select * from public.user_account").close())
                        .hasMessageContaining("permission denied");
                assertThatThrownBy(() -> s.executeQuery("select * from public.comment").close())
                        .hasMessageContaining("permission denied");
            } finally {
                s.execute("reset role");
                s.execute("drop owned by " + account);
                s.execute("drop role " + account);
            }
        }
    }
}
