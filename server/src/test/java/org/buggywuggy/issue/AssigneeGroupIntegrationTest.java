/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.issue;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.buggywuggy.ApiClient;
import org.junit.jupiter.api.Test;

/**
 * Assigning to a group, Take and Release (docs/plan-processes.md, "Assigning to a group").
 * ada and carl are developers (assignable) of AG; bob only has the role Users. Support has
 * ada and bob as members; Watchers has only bob, so nobody in it can be assigned.
 */
class AssigneeGroupIntegrationTest extends IssueTestSupport {

    private ApiClient admin;
    private ApiClient ada;
    private ApiClient bob;
    private ApiClient carl;
    private long adaId;
    private long support;
    private long watchers;

    private void setUp() {
        admin = setupAndLoginAdmin();
        createProject(admin, "AG", "Assignee groups");
        adaId = createUser(admin, "ada", "ada-password-123");
        long bobId = createUser(admin, "bob", "bob-password-123");
        long carlId = createUser(admin, "carl", "carl-password-12");
        long developers = roleId("Developers");
        admin.put("/api/v1/projects/AG/roles/" + developers + "/users/" + adaId, null);
        admin.put("/api/v1/projects/AG/roles/" + developers + "/users/" + carlId, null);
        support = group("Support", adaId, bobId);
        watchers = group("Watchers", bobId);
        ada = loginAs("ada", "ada-password-123");
        bob = loginAs("bob", "bob-password-123");
        carl = loginAs("carl", "carl-password-12");
    }

    private long group(String name, long... members) {
        var created = admin.post("/api/v1/admin/groups", """
                {"name": "%s"}""".formatted(name));
        assertThat(created.status()).as(created.toString()).isEqualTo(201);
        long id = ((Number) created.json("$.id")).longValue();
        for (long member : members) {
            assertThat(admin.put("/api/v1/admin/groups/" + id + "/members/" + member, null).status()).isEqualTo(204);
        }
        return id;
    }

    private ApiClient.Response createForGroup(long groupId, String summary) {
        return admin.post("/api/v1/issues", """
                {"project": "AG", "issueTypeId": %d, "summary": "%s", "assigneeGroupId": %d}"""
                .formatted(typeId("Task"), summary, groupId));
    }

    private static List<String> keys(ApiClient.Response search) {
        return search.json("$.items[*].key");
    }

    @Test
    void onlyGroupsWithAnAssignableMemberCanBeChosen() {
        setUp();
        List<String> groups = admin.get("/api/v1/projects/AG/assignable-groups").json("$[*].name");
        assertThat(groups).contains("Support").doesNotContain("Watchers");

        var refused = createForGroup(watchers, "Nobody can take this");
        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.<String>json("$.code")).isEqualTo("issue.group-not-assignable");

        // Setting the group needs Assign issues: bob only has the role Users.
        String key = createIssue(admin, "AG", "Task", "Plain task");
        var forbidden = bob.patch("/api/v1/issues/" + key, """
                {"assigneeGroupId": %d}""".formatted(support));
        assertThat(forbidden.status()).isEqualTo(403);
        var set = ada.patch("/api/v1/issues/" + key, """
                {"assigneeGroupId": %d}""".formatted(support));
        assertThat(set.status()).as(set.toString()).isEqualTo(200);
        assertThat(set.<String>json("$.assigneeGroup.name")).isEqualTo("Support");
        var cleared = ada.patch("/api/v1/issues/" + key, """
                {"clearAssigneeGroup": true}""");
        assertThat(cleared.<Object>json("$.assigneeGroup")).isNull();
        List<String> fields = ada.get("/api/v1/issues/" + key + "/history").json("$[*].items[*].field");
        assertThat(fields).containsExactly("assigneegroup", "assigneegroup");
    }

    @Test
    void onlyAssignableMembersCanTakeAndTheAssigneeCanRelease() {
        setUp();
        var created = createForGroup(support, "Printer on fire");
        assertThat(created.status()).as(created.toString()).isEqualTo(201);
        String key = created.json("$.key");
        assertThat(created.<Object>json("$.assignee")).isNull();
        assertThat(created.<String>json("$.assigneeGroup.name")).isEqualTo("Support");

        // bob is a member but cannot be assigned, carl may be assigned but is no member.
        var asBob = bob.get("/api/v1/issues/" + key);
        assertThat(asBob.<Boolean>json("$.queue.canTake")).isFalse();
        assertThat(asBob.<String>json("$.queue.takeBlocked")).isEqualTo("NOT_ASSIGNABLE");
        assertThat(carl.get("/api/v1/issues/" + key).<String>json("$.queue.takeBlocked")).isEqualTo("NOT_MEMBER");
        var notMember = carl.post("/api/v1/issues/" + key + "/take", null);
        assertThat(notMember.status()).isEqualTo(403);
        assertThat(notMember.<String>json("$.code")).isEqualTo("issue.take-not-member");
        assertThat(bob.post("/api/v1/issues/" + key + "/take", null).<String>json("$.code"))
                .isEqualTo("issue.take-not-assignable");

        assertThat(ada.get("/api/v1/myself/groups").<List<String>>json("$[*].name")).containsExactly("Support", "users");

        // Waiting in ada's groups, until she takes it.
        String waiting = """
                {"assigneeGroups": ["mine"], "assignees": ["none"]}""";
        assertThat(keys(ada.post("/api/v1/issues/search", waiting))).containsExactly(key);
        assertThat(ada.get("/api/v1/issues/" + key).<Boolean>json("$.queue.canTake")).isTrue();
        var taken = ada.post("/api/v1/issues/" + key + "/take", null);
        assertThat(taken.status()).as(taken.toString()).isEqualTo(200);
        assertThat(taken.<String>json("$.assignee.username")).isEqualTo("ada");
        assertThat(taken.<String>json("$.assigneeGroup.name")).isEqualTo("Support");
        assertThat(taken.<Boolean>json("$.queue.canTake")).isFalse();
        assertThat(taken.<Boolean>json("$.queue.canRelease")).isTrue();
        assertThat(keys(ada.post("/api/v1/issues/search", waiting))).isEmpty();
        assertThat(keys(ada.post("/api/v1/issues/search", """
                {"assigneeGroups": [%d]}""".formatted(support)))).containsExactly(key);

        // Release: not by bob, by ada (the assignee); back in the queue.
        assertThat(bob.post("/api/v1/issues/" + key + "/release", null).status()).isEqualTo(403);
        var released = ada.post("/api/v1/issues/" + key + "/release", null);
        assertThat(released.status()).isEqualTo(200);
        assertThat(released.<Object>json("$.assignee")).isNull();
        assertThat(released.<String>json("$.assigneeGroup.name")).isEqualTo("Support");
        assertThat(keys(ada.post("/api/v1/issues/search", waiting))).containsExactly(key);

        List<Map<String, Object>> items = ada.get("/api/v1/issues/" + key + "/history").json("$[*].items[*]");
        assertThat(items).extracting(i -> i.get("field") + ":" + i.get("toText"))
                .containsExactly("assignee:ada", "assignee:null");
    }

    @Test
    void deletingAGroupClearsItOnItsIssues() {
        setUp();
        String queued = createForGroup(support, "Waiting").json("$.key");
        String taken = createForGroup(support, "Taken").json("$.key");
        ada.post("/api/v1/issues/" + taken + "/take", null);

        assertThat(admin.delete("/api/v1/admin/groups/" + support).status()).isEqualTo(204);

        var waiting = admin.get("/api/v1/issues/" + queued);
        assertThat(waiting.<Object>json("$.assigneeGroup")).isNull();
        assertThat(waiting.<Object>json("$.assignee")).isNull();
        var kept = admin.get("/api/v1/issues/" + taken);
        assertThat(kept.<Object>json("$.assigneeGroup")).isNull();
        assertThat(kept.<String>json("$.assignee.username")).isEqualTo("ada");
        List<Map<String, Object>> items = admin.get("/api/v1/issues/" + queued + "/history").json("$[*].items[*]");
        assertThat(items).singleElement().satisfies(i -> {
            assertThat(i.get("field")).isEqualTo("assigneegroup");
            assertThat(i.get("fromText")).isEqualTo("Support");
            assertThat(i.get("toText")).isNull();
        });
    }

    @Test
    void movingKeepsTheGroupOnlyWhenItCanBeAssignedThere() {
        setUp();
        createProject(admin, "OT", "Other");
        String key = createForGroup(support, "Move me").json("$.key");
        // In OT, ada is no developer: no member of Support can be assigned there.
        var preview = admin.get("/api/v1/issues/" + key + "/move/preview?project=OT");
        assertThat(preview.<String>json("$.removedAssigneeGroup.name")).isEqualTo("Support");
        var moved = admin.post("/api/v1/issues/" + key + "/move", """
                {"project": "OT"}""");
        assertThat(moved.status()).as(moved.toString()).isEqualTo(200);
        assertThat(moved.<Object>json("$.assigneeGroup")).isNull();
    }
}
