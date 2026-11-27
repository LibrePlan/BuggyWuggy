/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A project role as who does a process step (docs/plan-process-roles.md, "Tests"). In PR:
 * Developers are dev and eve; Testers is tess, who is only a tester (V109 lets testers be
 * assigned issues), and gone, who is deactivated; Process owners is the group Owners (own, only
 * through that group); out only has the role Users and may not be assigned issues; Budget
 * managers is empty.
 */
class ProcessRoleIntegrationTest extends IssueTestSupport {

    private ApiClient admin;
    private long devId;
    private long eveId;
    private long tessId;
    private long outId;
    private long owners;
    private long developers;
    private long testers;
    private long processOwners;
    private long budgetManagers;

    @BeforeEach
    void setUp() {
        admin = setupAndLoginAdmin();
        createProject(admin, "PR", "Processes");
        devId = createUser(admin, "dev", "dev-password-1234");
        eveId = createUser(admin, "eve", "eve-password-1234");
        tessId = createUser(admin, "tess", "tess-password-1234");
        outId = createUser(admin, "out", "out-password-1234");
        long ownId = createUser(admin, "own", "own-password-1234");
        long goneId = createUser(admin, "gone", "gone-password-1234");
        developers = roleId("Developers");
        testers = roleId("Testers");
        processOwners = roleId("Process owners");
        budgetManagers = roleId("Budget managers");
        for (long user : new long[] {devId, eveId}) {
            admin.put("/api/v1/projects/PR/roles/" + developers + "/users/" + user, null);
        }
        admin.put("/api/v1/projects/PR/roles/" + testers + "/users/" + tessId, null);
        admin.put("/api/v1/projects/PR/roles/" + testers + "/users/" + goneId, null);
        admin.patch("/api/v1/admin/users/" + goneId, """
                {"active": false}""");
        admin.put("/api/v1/projects/PR/roles/" + roleId("Users") + "/users/" + outId, null);
        owners = ((Number) admin.post("/api/v1/admin/groups", """
                {"name": "Owners"}""").json("$.id")).longValue();
        admin.put("/api/v1/admin/groups/" + owners + "/members/" + ownId, null);
        admin.put("/api/v1/projects/PR/roles/" + processOwners + "/groups/" + owners, null);
    }

    // --- helpers -------------------------------------------------------------------------

    private static String roleStep(String summary, long roleId, int... waitsFor) {
        return "{\"summary\": \"%s\", \"assigneeKind\": \"ROLE\", \"roleId\": %d, \"waitsFor\": %s}".formatted(summary,
                roleId, java.util.Arrays.toString(waitsFor));
    }

    private long definition(String project, String name, String... steps) {
        var response = admin.post("/api/v1/projects/" + project + "/process-definitions",
                "{\"name\": \"%s\", \"steps\": [%s]}".formatted(name, String.join(", ", steps)));
        assertThat(response.status()).as(response.toString()).isEqualTo(201);
        return ((Number) response.json("$.id")).longValue();
    }

    private long stepId(long definitionId, int index) {
        return ((Number) admin.get("/api/v1/projects/PR/process-definitions/" + definitionId)
                .json("$.steps[" + index + "].id")).longValue();
    }

    private ApiClient.Response start(long definitionId, String assignees) {
        return admin.post("/api/v1/issues", """
                {"project": "PR", "issueTypeId": %d, "summary": "Run", "processDefinitionId": %d,
                 "processAssignees": [%s]}""".formatted(typeId("Process"), definitionId, assignees));
    }

    private static String chosen(long stepId, String who) {
        return "{\"definitionStepId\": %d, %s}".formatted(stepId, who);
    }

    private Map<String, Object> step(String run, int index) {
        return admin.get("/api/v1/issues/" + run + "/process").json("$.steps[" + index + "]");
    }

    @SuppressWarnings("unchecked")
    private static Object field(Map<String, Object> step, String object, String field) {
        Map<String, Object> value = (Map<String, Object>) step.get(object);
        return value == null ? null : value.get(field);
    }

    // --- tests ---------------------------------------------------------------------------

    @Test
    void aRoleWithOneMemberGetsTheStepWithoutAsking() {
        long id = definition("PR", "Release", roleStep("Test", testers), roleStep("Approve", processOwners, 0));
        var response = start(id, "");
        assertThat(response.status()).as(response.toString()).isEqualTo(201);
        String run = response.json("$.key");

        Map<String, Object> test = step(run, 0);
        assertThat(((Number) field(test, "assignee", "id")).longValue()).isEqualTo(tessId);
        assertThat(field(test, "role", "name")).isEqualTo("Testers");
        Map<String, Object> approve = step(run, 1);
        assertThat(((Number) field(approve, "group", "id")).longValue()).isEqualTo(owners);
        assertThat(field(approve, "role", "name")).isEqualTo("Process owners");
    }

    @Test
    void aRoleWithSeveralMembersAsksAmongThem() {
        long id = definition("PR", "Build", roleStep("Build", developers));
        long step = stepId(id, 0);

        var none = start(id, "");
        assertThat(none.status()).isEqualTo(400);
        assertThat((String) none.json("$.code")).isEqualTo("process.role-choice-required");

        var outsider = start(id, chosen(step, "\"userId\": " + outId));
        assertThat(outsider.status()).isEqualTo(400);
        assertThat((String) outsider.json("$.code")).isEqualTo("process.role-not-member");

        var members = admin.get("/api/v1/projects/PR/process-roles/" + developers + "/members");
        assertThat((List<String>) members.json("$.users[*].username")).containsExactlyInAnyOrder("dev", "eve");

        var ok = start(id, chosen(step, "\"userId\": " + eveId));
        assertThat(ok.status()).as(ok.toString()).isEqualTo(201);
        assertThat(((Number) field(step(ok.json("$.key"), 0), "assignee", "id")).longValue()).isEqualTo(eveId);
    }

    @Test
    void anEmptyRoleAsksAmongEveryoneWhoMayBeAssigned() {
        long id = definition("PR", "Purchase", roleStep("Approve the budget", budgetManagers));
        long step = stepId(id, 0);

        var none = start(id, "");
        assertThat(none.status()).isEqualTo(400);
        assertThat((String) none.json("$.code")).isEqualTo("process.role-empty-choice");
        assertThat((String) none.json("$.detail")).contains("Budget managers");

        var notAssignable = start(id, chosen(step, "\"userId\": " + outId));
        assertThat(notAssignable.status()).isEqualTo(400);
        assertThat((String) notAssignable.json("$.code")).isEqualTo("process.user-not-assignable");

        var ok = start(id, chosen(step, "\"userId\": " + devId));
        assertThat(ok.status()).as(ok.toString()).isEqualTo(201);
        assertThat(field(step(ok.json("$.key"), 0), "role", "name")).isEqualTo("Budget managers");
    }

    @Test
    void aMemberWhoMayNotBeAssignedDoesNotCount() {
        var members = admin.get("/api/v1/projects/PR/process-roles/" + testers + "/members");
        assertThat((List<String>) members.json("$.users[*].username")).containsExactly("tess");
        assertThat((List<?>) members.json("$.groups")).isEmpty();
        // gone is deactivated: not counted, and not a member who "may not be assigned".
        assertThat(((Number) members.json("$.notAssignable")).intValue()).isZero();
    }

    @Test
    void aRoleWhoseMembersMayNotBeAssignedSaysSo() {
        long auditors = roleId("Auditors");
        admin.put("/api/v1/projects/PR/roles/" + auditors + "/users/" + outId, null);
        var members = admin.get("/api/v1/projects/PR/process-roles/" + auditors + "/members");
        assertThat((List<?>) members.json("$.users")).isEmpty();
        assertThat(((Number) members.json("$.notAssignable")).intValue()).isEqualTo(1);
        assertThat(((Number) admin.get("/api/v1/projects/PR/process-roles/" + budgetManagers + "/members")
                .json("$.notAssignable")).intValue()).isZero();

        long id = definition("PR", "Audit", roleStep("Audit", auditors));
        var none = start(id, "");
        assertThat(none.status()).isEqualTo(400);
        assertThat((String) none.json("$.code")).isEqualTo("process.role-not-assignable-choice");
        assertThat((String) none.json("$.detail")).contains("Auditors", "may not be assigned issues");
    }

    @Test
    void aTesterCanFinishTheStep() {
        long id = definition("PR", "Release", roleStep("Test", testers));
        String run = start(id, "").json("$.key");
        String stepKey = (String) step(run, 0).get("key");
        ApiClient tess = loginAs("tess", "tess-password-1234");
        List<Map<String, Object>> transitions = tess.get("/api/v1/issues/" + stepKey + "/transitions").json("$");
        Map<String, Object> resolve = transitions.stream()
                .filter(t -> Boolean.TRUE.equals(t.get("setsResolution"))).findFirst().orElseThrow();
        long done = jdbc.queryForObject("select id from resolution where name = 'Done'", Long.class);
        var resolved = tess.post("/api/v1/issues/" + stepKey + "/transitions",
                "{\"transitionId\": %s, \"resolutionId\": %d}".formatted(resolve.get("id"), done));
        assertThat(resolved.status()).as(resolved.toString()).isEqualTo(200);
        assertThat(step(run, 0).get("state")).isEqualTo("DONE");
    }

    @Test
    void joiningTheRoleLaterChangesNoRunningStep() {
        long id = definition("PR", "Release", roleStep("Start", testers), roleStep("Test", testers, 0));
        String run = start(id, "").json("$.key");
        admin.put("/api/v1/projects/PR/roles/" + testers + "/users/" + eveId, null);
        assertThat(((Number) field(step(run, 1), "assignee", "id")).longValue()).isEqualTo(tessId);
    }

    @Test
    void reassigningForgetsTheRole() {
        long id = definition("PR", "Release", roleStep("Start", testers), roleStep("Test", testers, 0));
        String run = start(id, "").json("$.key");
        String stepKey = (String) step(run, 1).get("key");
        var reassigned = admin.post("/api/v1/issues/" + run + "/process/steps/" + stepKey + "/reassign",
                "{\"userId\": " + eveId + "}");
        assertThat(reassigned.status()).as(reassigned.toString()).isEqualTo(200);
        assertThat(step(run, 1).get("role")).isNull();
        assertThat(((Number) field(step(run, 1), "assignee", "id")).longValue()).isEqualTo(eveId);
    }

    @Test
    void addStepWithARole() {
        long id = definition("PR", "Release", roleStep("Test", testers));
        String run = start(id, "").json("$.key");
        String first = (String) step(run, 0).get("key");

        var oneMember = admin.post("/api/v1/issues/" + run + "/process/steps", """
                {"summary": "Retest", "assigneeKind": "ROLE", "roleId": %d, "waitsFor": ["%s"]}"""
                .formatted(testers, first));
        assertThat(oneMember.status()).as(oneMember.toString()).isEqualTo(200);
        assertThat(field(step(run, 1), "role", "name")).isEqualTo("Testers");

        var unchosen = admin.post("/api/v1/issues/" + run + "/process/steps", """
                {"summary": "Fix", "assigneeKind": "ROLE", "roleId": %d}""".formatted(developers));
        assertThat((String) unchosen.json("$.code")).isEqualTo("process.role-choice-required");
        var chosen = admin.post("/api/v1/issues/" + run + "/process/steps", """
                {"summary": "Fix", "assigneeKind": "ROLE", "roleId": %d, "userId": %d}""".formatted(developers, devId));
        assertThat(chosen.status()).as(chosen.toString()).isEqualTo(200);
        assertThat(((Number) field(step(run, 2), "assignee", "id")).longValue()).isEqualTo(devId);
        assertThat(field(step(run, 2), "role", "name")).isEqualTo("Developers");
    }

    @Test
    void aRoleUsedByADefinitionCannotBeDeleted() {
        long reviewers = ((Number) admin.post("/api/v1/admin/project-roles", """
                {"name": "Reviewers"}""").json("$.id")).longValue();
        long id = definition("PR", "Review", roleStep("Review", reviewers));
        admin.post("/api/v1/projects/PR/process-definitions/" + id + "/archive", null);

        var refused = admin.delete("/api/v1/admin/project-roles/" + reviewers);
        assertThat(refused.status()).isEqualTo(409);
        assertThat((String) refused.json("$.code")).isEqualTo("project-role.in-process");
        assertThat((String) refused.json("$.detail")).contains("PR: Review");

        admin.put("/api/v1/admin/project-roles/" + reviewers, """
                {"name": "Peer reviewers"}""");
        assertThat((String) admin.get("/api/v1/projects/PR/process-definitions/" + id + "/export").body())
                .contains("role: Peer reviewers");

        admin.delete("/api/v1/projects/PR/process-definitions/" + id);
        assertThat(admin.delete("/api/v1/admin/project-roles/" + reviewers).status()).isEqualTo(204);
    }

    @Test
    void processFilesNameRoles() {
        long id = definition("PR", "Release", roleStep("Test", testers), roleStep("Build", developers, 0));
        String yaml = admin.get("/api/v1/projects/PR/process-definitions/" + id + "/export").body();
        assertThat(yaml).contains("role: Testers").contains("role: Developers");

        createProject(admin, "OT", "Other");
        var imported = admin.post("/api/v1/projects/OT/process-definitions/import",
                "{\"yaml\": %s}".formatted(json(yaml)));
        assertThat(imported.status()).as(imported.toString()).isEqualTo(201);
        assertThat((List<String>) imported.json("$.steps[*].role.name")).containsExactly("Testers", "Developers");

        String unknown = yaml.replace("role: Testers", "role: Auditeurs").replace("name: Release", "name: Other");
        var refused = admin.post("/api/v1/projects/OT/process-definitions/import/check",
                "{\"yaml\": %s}".formatted(json(unknown)));
        assertThat((List<String>) refused.json("$.problems[*].code")).containsExactly("process-file.role-unknown");
        var asked = admin.post("/api/v1/projects/OT/process-definitions/import/check",
                "{\"yaml\": %s, \"missingAsChosenAtStart\": true}".formatted(json(unknown)));
        assertThat((Boolean) asked.json("$.valid")).isTrue();
        assertThat((List<String>) asked.json("$.chosenAtStart")).hasSize(1);
    }

    @Test
    void shippedTemplatesUseRolesAndStartInAFreshProject() {
        createProject(admin, "FR", "Fresh");
        String yaml = admin.get("/api/v1/process-templates/shipped/release?language=en").json("$.yaml");
        assertThat(yaml).contains("role: Testers");
        var imported = admin.post("/api/v1/projects/FR/process-definitions/import",
                "{\"yaml\": %s}".formatted(json(yaml)));
        assertThat(imported.status()).as(imported.toString()).isEqualTo(201);

        // In a fresh project the roles have no member who may be assigned: every role step is asked.
        long definitionId = ((Number) imported.json("$.id")).longValue();
        List<Map<String, Object>> steps = imported.json("$.steps");
        StringBuilder assignees = new StringBuilder();
        for (Map<String, Object> s : steps) {
            if (!"INITIATOR".equals(s.get("assigneeKind"))) {
                assignees.append(assignees.isEmpty() ? "" : ", ")
                        .append(chosen(((Number) s.get("id")).longValue(), "\"userId\": " + adminId()));
            }
        }
        var started = admin.post("/api/v1/issues", """
                {"project": "FR", "issueTypeId": %d, "summary": "2.1", "processDefinitionId": %d,
                 "processAssignees": [%s]}""".formatted(typeId("Process"), definitionId, assignees));
        assertThat(started.status()).as(started.toString()).isEqualTo(201);
    }

    private long adminId() {
        return jdbc.queryForObject("select id from user_account where username = 'admin'", Long.class);
    }

    private static String json(String text) {
        return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(text);
    }
}
