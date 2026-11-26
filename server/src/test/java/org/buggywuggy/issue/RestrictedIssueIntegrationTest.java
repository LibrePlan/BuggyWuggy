/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.issue;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.buggywuggy.ApiClient;
import org.junit.jupiter.api.Test;

/**
 * Restricted issues (docs/plan-processes.md, "Restricted issues"). The admin is a project
 * administrator of RI and so holds View restricted issues; dev and asg are developers, vic only
 * has the role Users, and gus is in the group Security.
 */
class RestrictedIssueIntegrationTest extends IssueTestSupport {

    private ApiClient admin;
    private ApiClient dev;
    private ApiClient vic;
    private ApiClient gus;
    private ApiClient asg;
    private long vicId;
    private long asgId;
    private long security;

    private void setUp() {
        admin = setupAndLoginAdmin();
        createProject(admin, "RI", "Restricted issues");
        long devId = createUser(admin, "dev", "dev-password-1234");
        vicId = createUser(admin, "vic", "vic-password-1234");
        long gusId = createUser(admin, "gus", "gus-password-1234");
        asgId = createUser(admin, "asg", "asg-password-1234");
        long developers = roleId("Developers");
        admin.put("/api/v1/projects/RI/roles/" + developers + "/users/" + devId, null);
        admin.put("/api/v1/projects/RI/roles/" + developers + "/users/" + asgId, null);
        security = ((Number) admin.post("/api/v1/admin/groups", """
                {"name": "Security"}""").json("$.id")).longValue();
        admin.put("/api/v1/admin/groups/" + security + "/members/" + gusId, null);
        dev = loginAs("dev", "dev-password-1234");
        vic = loginAs("vic", "vic-password-1234");
        gus = loginAs("gus", "gus-password-1234");
        asg = loginAs("asg", "asg-password-1234");
    }

    private ApiClient.Response restrict(ApiClient client, String key, boolean restricted, String viewers) {
        return client.put("/api/v1/issues/" + key + "/restriction", """
                {"restricted": %s%s}""".formatted(restricted, viewers.isEmpty() ? "" : ", " + viewers));
    }

    private static List<String> keys(ApiClient client, String project) {
        return client.post("/api/v1/issues/search", """
                {"projectIds": [%s]}""".formatted(project)).json("$.items[*].key");
    }

    private long projectId(String key) {
        return jdbc.queryForObject("select id from project where key = ?", Long.class, key);
    }

    @Test
    void onlyViewersAndPermissionHoldersSeeARestrictedIssue() {
        setUp();
        String key = createIssue(admin, "RI", "Bug", "Password leak in logs");
        String other = createIssue(admin, "RI", "Bug", "Ordinary bug");
        admin.patch("/api/v1/issues/" + key, """
                {"labels": ["secret-label"]}""");
        admin.post("/api/v1/issues/" + key + "/comments", """
                {"body": "The token is in line 12."}""");

        // Only holders of View restricted issues may restrict.
        assertThat(restrict(dev, key, true, "").status()).isEqualTo(403);
        var restricted = restrict(admin, key, true, """
                "userIds": [%d], "groupIds": [%d]""".formatted(vicId, security));
        assertThat(restricted.status()).as(restricted.toString()).isEqualTo(200);
        assertThat(restricted.<List<String>>json("$.users[*].username")).containsExactly("vic");
        assertThat(restricted.<List<String>>json("$.groups[*].name")).containsExactly("Security");

        // dev may browse the project, but the issue does not exist for dev: not even its parts.
        for (String path : List.of("", "/comments", "/history", "/attachments", "/links", "/restriction",
                "/urgency", "/watchers")) {
            assertThat(dev.get("/api/v1/issues/" + key + path).status()).as(path).isEqualTo(404);
        }
        assertThat(dev.post("/api/v1/issues/" + key + "/comments", """
                {"body": "Hello?"}""").status()).isEqualTo(404);
        long ri = projectId("RI");
        assertThat(keys(dev, String.valueOf(ri))).containsExactly(other);
        var counted = dev.post("/api/v1/issues/search", """
                {"projectIds": [%d]}""".formatted(ri));
        assertThat(counted.<Integer>json("$.total")).isEqualTo(1);
        assertThat(dev.post("/api/v1/issues/search", """
                {"text": "token"}""").<List<String>>json("$.items[*].key")).isEmpty();
        assertThat(dev.get("/api/v1/labels?query=secret").<List<String>>json("$")).isEmpty();
        assertThat(dev.get("/api/v1/projects/RI/board").<List<String>>json("$.issues[*].key"))
                .containsExactly(other);

        // vic as a viewer, gus through the group Security, the admin through the permission.
        var asVic = vic.get("/api/v1/issues/" + key);
        assertThat(asVic.status()).isEqualTo(200);
        assertThat(asVic.<Boolean>json("$.restriction.restricted")).isTrue();
        assertThat(asVic.<Boolean>json("$.restriction.canRestrict")).isFalse();
        assertThat(gus.get("/api/v1/issues/" + key).status()).isEqualTo(200);
        assertThat(keys(gus, String.valueOf(ri))).containsExactlyInAnyOrder(key, other);
        assertThat(vic.get("/api/v1/labels?query=secret").<List<String>>json("$")).containsExactly("secret-label");
        var asAdmin = admin.get("/api/v1/issues/" + key);
        assertThat(asAdmin.<Boolean>json("$.restriction.canRestrict")).isTrue();
        List<String> fields = admin.get("/api/v1/issues/" + key + "/history").json("$[*].items[*].field");
        assertThat(fields).contains("restricted", "viewers");

        // Lifted: everyone who may browse the project sees it again.
        assertThat(restrict(admin, key, false, "").status()).isEqualTo(200);
        assertThat(dev.get("/api/v1/issues/" + key).status()).isEqualTo(200);
        assertThat(restrict(admin, key, true, """
                "userIds": [999999]""").status()).isEqualTo(400);
    }

    @Test
    void theAssigneeSeesItWhileAssigned() {
        setUp();
        String key = createIssue(admin, "RI", "Bug", "Breach");
        restrict(admin, key, true, "");
        assertThat(asg.get("/api/v1/issues/" + key).status()).isEqualTo(404);
        int version = admin.get("/api/v1/issues/" + key).json("$.version");
        admin.patch("/api/v1/issues/" + key, """
                {"version": %d, "assigneeId": %d}""".formatted(version, asgId));
        assertThat(asg.get("/api/v1/issues/" + key).status()).isEqualTo(200);
        assertThat(asg.post("/api/v1/issues/search", """
                {"assignees": ["me"]}""").<List<String>>json("$.items[*].key")).containsExactly(key);
        admin.patch("/api/v1/issues/" + key, """
                {"unassign": true}""");
        assertThat(asg.get("/api/v1/issues/" + key).status()).isEqualTo(404);
    }

    @Test
    void parentsSubTasksAndLinksKeepTheirPlaceWithoutContent() {
        setUp();
        String hiddenParent = createIssue(admin, "RI", "Task", "Hidden parent");
        String child = createIssue(admin, "RI", "Sub-task", "Visible child", hiddenParent);
        String visibleParent = createIssue(admin, "RI", "Task", "Visible parent");
        String hiddenChild = createIssue(admin, "RI", "Sub-task", "Hidden child", visibleParent);
        long blocks = jdbc.queryForObject("select id from issue_link_type where name = 'Blocks'", Long.class);
        admin.post("/api/v1/issues/" + visibleParent + "/links", """
                {"linkTypeId": %d, "issue": "%s"}""".formatted(blocks, hiddenParent));
        restrict(admin, hiddenParent, true, "");
        restrict(admin, hiddenChild, true, "");

        var asDev = dev.get("/api/v1/issues/" + child);
        assertThat(asDev.<Object>json("$.parent")).isNull();
        assertThat(asDev.<Boolean>json("$.restriction.parentHidden")).isTrue();
        var parent = dev.get("/api/v1/issues/" + visibleParent);
        assertThat(parent.<List<String>>json("$.children[*].key")).isEmpty();
        assertThat(parent.<Integer>json("$.restriction.hiddenChildren")).isEqualTo(1);
        assertThat(dev.get("/api/v1/issues/" + visibleParent + "/links").<List<Object>>json("$")).isEmpty();
        assertThat(admin.get("/api/v1/issues/" + visibleParent + "/links").<List<Object>>json("$")).hasSize(1);
        assertThat(admin.get("/api/v1/issues/" + visibleParent).<List<String>>json("$.children[*].key"))
                .containsExactly(hiddenChild);

        var board = dev.get("/api/v1/projects/RI/board");
        assertThat(board.<List<String>>json("$.issues[*].key")).containsExactlyInAnyOrder(child, visibleParent);
        assertThat(board.<List<Object>>json("$.issues[?(@.key == '" + child + "')].parent")).containsOnlyNulls();

        // A hidden issue cannot be chosen as parent: it does not exist for dev.
        var refused = dev.post("/api/v1/issues", """
                {"project": "RI", "issueTypeId": %d, "summary": "Sneaky", "parent": "%s"}"""
                .formatted(typeId("Sub-task"), hiddenParent));
        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.<String>json("$.code")).isEqualTo("issue.parent-not-found");
    }

    @Test
    void theStubOfAMovedRestrictedIssueIsRestrictedToo() {
        setUp();
        createProject(admin, "OT", "Other");
        String key = createIssue(admin, "RI", "Bug", "Secret bug");
        restrict(admin, key, true, """
                "userIds": [%d]""".formatted(vicId));
        var moved = admin.post("/api/v1/issues/" + key + "/move", """
                {"project": "OT"}""");
        assertThat(moved.status()).as(moved.toString()).isEqualTo(200);
        assertThat(moved.<Boolean>json("$.restriction.restricted")).isTrue();
        long stub = jdbc.queryForObject("""
                select i.id from issue i join project p on p.id = i.project_id
                where p.key = 'RI' and i.moved_to_id is not null""", Long.class);
        assertThat(dev.get("/api/v1/issues/" + stub).status()).isEqualTo(404);
        assertThat(vic.get("/api/v1/issues/" + stub).status()).isEqualTo(200);
    }
}
