/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.Test;

/**
 * Test cases and test runs (docs/plan-test-runs.md, "Tests"). The admin is a project
 * administrator of TC and so a test creator; dev is a developer; vic only has the role Users
 * (may create issues, may not edit or transition them).
 */
class TestRunIntegrationTest extends IssueTestSupport {

    private ApiClient admin;
    private ApiClient dev;
    private ApiClient vic;
    private long devId;

    private void setUp() {
        admin = setupAndLoginAdmin();
        createProject(admin, "TC", "Test cases");
        devId = createUser(admin, "dev", "dev-password-1234");
        createUser(admin, "vic", "vic-password-1234");
        admin.put("/api/v1/projects/TC/roles/" + roleId("Developers") + "/users/" + devId, null);
        dev = loginAs("dev", "dev-password-1234");
        vic = loginAs("vic", "vic-password-1234");
    }

    private long testCase(String name, boolean autoResolve, String... actions) {
        var response = admin.post("/api/v1/projects/TC/test-cases", body(name, autoResolve, actions));
        assertThat(response.status()).as(response.toString()).isEqualTo(201);
        return ((Number) response.json("$.id")).longValue();
    }

    private static String body(String name, boolean autoResolve, String... actions) {
        List<String> steps = new ArrayList<>();
        for (String action : actions) {
            steps.add("{\"action\": \"%s\", \"expectedResult\": \"%s works\"}".formatted(action, action));
        }
        return """
                {"name": "%s", "autoResolve": %s, "steps": [%s]}""".formatted(name, autoResolve,
                String.join(", ", steps));
    }

    private ApiClient.Response run(ApiClient client, long testCaseId) {
        return client.post("/api/v1/issues", """
                {"project": "TC", "issueTypeId": %d, "summary": "Test: login", "testCaseId": %d}"""
                .formatted(typeId("Test"), testCaseId));
    }

    private String newRun(ApiClient client, long testCaseId) {
        var response = run(client, testCaseId);
        assertThat(response.status()).as(response.toString()).isEqualTo(201);
        return response.json("$.key");
    }

    private List<Integer> stepIds(String key) {
        return admin.get("/api/v1/issues/" + key + "/test-steps").json("$.steps[*].id");
    }

    private ApiClient.Response set(ApiClient client, String key, long stepId, String result) {
        return client.put("/api/v1/issues/" + key + "/test-steps/" + stepId, """
                {"result": "%s", "note": "seen on %s"}""".formatted(result, key));
    }

    @Test
    void onlyTestCreatorsManageTestCases() {
        setUp();
        assertThat(dev.post("/api/v1/projects/TC/test-cases", body("Login", false, "Open")).status())
                .isEqualTo(403);
        long id = testCase("Login", false, "Open the login page", "Log in as admin");
        assertThat(admin.post("/api/v1/projects/TC/test-cases", body("login", false, "x")).status())
                .isEqualTo(409);
        assertThat(admin.post("/api/v1/projects/TC/test-cases", """
                {"name": "Empty", "steps": []}""").status()).isEqualTo(400);
        assertThat(dev.put("/api/v1/projects/TC/test-cases/" + id, body("Login", false, "x")).status())
                .isEqualTo(403);

        // Everyone who may browse sees them, with their steps.
        var listed = dev.get("/api/v1/projects/TC/test-cases");
        assertThat(listed.<List<String>>json("$[*].name")).containsExactly("Login");
        assertThat(listed.<Integer>json("$[0].steps")).isEqualTo(2);
        assertThat(dev.get("/api/v1/projects/TC/test-cases/" + id).<List<String>>json("$.steps[*].action"))
                .containsExactly("Open the login page", "Log in as admin");

        // Archived: no new runs, not listed unless asked; delete refused while runs exist.
        String key = newRun(dev, id);
        assertThat(admin.delete("/api/v1/projects/TC/test-cases/" + id).status()).isEqualTo(409);
        assertThat(admin.post("/api/v1/projects/TC/test-cases/" + id + "/archive", null).status()).isEqualTo(200);
        assertThat(dev.get("/api/v1/projects/TC/test-cases").<List<Object>>json("$")).isEmpty();
        assertThat(dev.get("/api/v1/projects/TC/test-cases?archived=true").<List<Object>>json("$")).hasSize(1);
        var refused = run(dev, id);
        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.<String>json("$.code")).isEqualTo("issue.test-case-invalid");
        assertThat(dev.get("/api/v1/issues/" + key + "/test-steps").status()).isEqualTo(200);

        // A copy can go to another project where the user is a test creator.
        createProject(admin, "OT", "Other tests");
        createProject(admin, "AR", "Archived tests");
        jdbc.update("update project set archived = true where key = 'AR'");
        assertThat(admin.get("/api/v1/test-case-projects").<List<String>>json("$[*].key"))
                .containsExactly("OT", "TC");
        assertThat(dev.get("/api/v1/test-case-projects").<List<Object>>json("$")).isEmpty();
        assertThat(admin.post("/api/v1/projects/OT/test-cases", body("Login", false, "Open")).status())
                .isEqualTo(201);

        long unused = testCase("Unused", false, "Nothing");
        assertThat(admin.delete("/api/v1/projects/TC/test-cases/" + unused).status()).isEqualTo(204);
        assertThat(admin.get("/api/v1/test-step-results").<List<String>>json("$[*].name"))
                .containsExactly("NOT_RUN", "PASSED", "FAILED");
    }

    @Test
    void aRunCopiesTheStepsAndCompletes() {
        setUp();
        long id = testCase("Login", false, "Open the login page", "Log in as admin");
        String key = newRun(dev, id);
        var created = dev.get("/api/v1/issues/" + key);
        assertThat(created.<Boolean>json("$.testRun")).isTrue();
        String status = created.json("$.status.name");

        // Editing the test case leaves the run as it was.
        admin.put("/api/v1/projects/TC/test-cases/" + id, body("Login", true, "Something else"));
        var steps = dev.get("/api/v1/issues/" + key + "/test-steps");
        assertThat(steps.<List<String>>json("$.steps[*].action")).containsExactly("Open the login page", "Log in as admin");
        assertThat(steps.<List<String>>json("$.steps[*].result")).containsOnly("NOT_RUN");
        assertThat(steps.<Boolean>json("$.autoResolve")).isFalse();
        assertThat(steps.<Boolean>json("$.canRecord")).isTrue();

        // vic is neither assignee nor reporter, and may not edit.
        List<Integer> ids = stepIds(key);
        assertThat(vic.get("/api/v1/issues/" + key + "/test-steps").<Boolean>json("$.canRecord")).isFalse();
        assertThat(set(vic, key, ids.get(0), "PASSED").status()).isEqualTo(403);
        assertThat(set(dev, key, ids.get(0), "MAYBE").status()).isEqualTo(400);

        var first = set(dev, key, ids.get(0), "PASSED");
        assertThat(first.<Object>json("$.completedAt")).isNull();
        assertThat(first.<String>json("$.steps[0].resultBy.username")).isEqualTo("dev");
        assertThat(first.<Object>json("$.steps[0].note")).isEqualTo("seen on " + key);
        var failed = set(dev, key, ids.get(1), "FAILED");
        assertThat(failed.<String>json("$.outcome")).isEqualTo("FAILED");
        assertThat(failed.<Object>json("$.completedAt")).isNotNull();
        assertThat(set(dev, key, ids.get(1), "PASSED").<String>json("$.outcome")).isEqualTo("PASSED");
        var reopened = set(dev, key, ids.get(1), "NOT_RUN");
        assertThat(reopened.<Object>json("$.outcome")).isNull();
        assertThat(reopened.<Object>json("$.completedAt")).isNull();
        assertThat(reopened.<Object>json("$.steps[1].resultBy")).isNull();
        assertThat(reopened.<Object>json("$.steps[1].note")).isNull();
        set(dev, key, ids.get(1), "PASSED");

        // Without auto-resolve the status never changes because of results.
        assertThat(dev.get("/api/v1/issues/" + key).<String>json("$.status.name")).isEqualTo(status);
        List<String> fields = dev.get("/api/v1/issues/" + key + "/history").json("$[*].items[*].field");
        assertThat(fields).contains("teststep", "testrun");
        List<String> texts = dev.get("/api/v1/issues/" + key + "/history").json("$[*].items[*].toText");
        assertThat(texts).contains("failed (1 of 2 steps failed)", "passed (2 of 2 steps passed)",
                "2 \"Log in as admin\": failed (seen on " + key + ")");

        // Lists show the progress; search finds runs by test case and outcome.
        var found = dev.post("/api/v1/issues/search", """
                {"testCaseIds": [%d], "testOutcomes": ["PASSED"]}""".formatted(id));
        assertThat(found.<List<String>>json("$.items[*].key")).containsExactly(key);
        assertThat(found.<Integer>json("$.items[0].test.run")).isEqualTo(2);
        assertThat(found.<String>json("$.items[0].test.outcome")).isEqualTo("PASSED");
        assertThat(dev.post("/api/v1/issues/search", """
                {"testOutcomes": ["INCOMPLETE", "FAILED"]}""").<List<Object>>json("$.items")).isEmpty();
        assertThat(dev.get("/api/v1/projects/TC/board").<Integer>json("$.issues[0].test.total")).isEqualTo(2);
    }

    @Test
    void autoResolveResolvesAPassedRunOnly() {
        setUp();
        long id = testCase("Smoke", true, "Start", "Stop");
        long other = testCase("Other", false, "Start");

        String passed = newRun(dev, id);
        List<Integer> ids = stepIds(passed);
        set(dev, passed, ids.get(0), "PASSED");
        set(dev, passed, ids.get(1), "PASSED");
        var resolved = dev.get("/api/v1/issues/" + passed);
        assertThat(resolved.<String>json("$.resolution.name")).isEqualTo("Done");
        assertThat(resolved.<String>json("$.status.category")).isEqualTo("DONE");

        String failed = newRun(dev, id);
        ids = stepIds(failed);
        set(dev, failed, ids.get(0), "PASSED");
        set(dev, failed, ids.get(1), "FAILED");
        assertThat(dev.get("/api/v1/issues/" + failed).<Object>json("$.resolution")).isNull();

        // vic reports the run and may record, but may not transition: the run only completes.
        String byVic = newRun(vic, id);
        ids = stepIds(byVic);
        set(vic, byVic, ids.get(0), "PASSED");
        assertThat(set(vic, byVic, ids.get(1), "PASSED").<String>json("$.outcome")).isEqualTo("PASSED");
        assertThat(dev.get("/api/v1/issues/" + byVic).<Object>json("$.resolution")).isNull();

        // Switching auto-resolve on later does not change existing runs.
        String old = newRun(dev, other);
        admin.put("/api/v1/projects/TC/test-cases/" + other, body("Other", true, "Start"));
        set(dev, old, stepIds(old).get(0), "PASSED");
        assertThat(dev.get("/api/v1/issues/" + old).<Object>json("$.resolution")).isNull();
    }

    @Test
    void runsFollowTheRules() {
        setUp();
        long id = testCase("Login", false, "Open");
        var bug = dev.post("/api/v1/issues", """
                {"project": "TC", "issueTypeId": %d, "summary": "Bug", "testCaseId": %d}"""
                .formatted(typeId("Bug"), id));
        assertThat(bug.status()).isEqualTo(400);
        assertThat(bug.<String>json("$.code")).isEqualTo("issue.test-case-not-allowed");
        var missing = dev.post("/api/v1/issues", """
                {"project": "TC", "issueTypeId": %d, "summary": "Test"}""".formatted(typeId("Test")));
        assertThat(missing.<String>json("$.code")).isEqualTo("issue.test-case-required");

        String key = newRun(dev, id);
        String task = createIssue(dev, "TC", "Task", "A task");
        var toBug = dev.patch("/api/v1/issues/" + key, """
                {"issueTypeId": %d}""".formatted(typeId("Bug")));
        assertThat(toBug.<String>json("$.code")).isEqualTo("issue.type-change-test");
        var toTest = dev.patch("/api/v1/issues/" + task, """
                {"issueTypeId": %d}""".formatted(typeId("Test")));
        assertThat(toTest.<String>json("$.code")).isEqualTo("issue.type-change-test");
        // The hierarchy options say the same (docs/plan-issue-hierarchy-edit.md).
        assertThat(dev.get("/api/v1/issues/" + key + "/hierarchy").<List<String>>json(
                "$.types[?(@.allowed == true)].type.name")).containsExactly("Test");
        assertThat(dev.get("/api/v1/issues/" + task + "/hierarchy").<List<String>>json(
                "$.types[?(@.type.name == 'Test')].reason")).containsExactly(toTest.<String>json("$.detail"));

        // A move keeps steps and results, without the test case of the old project.
        createProject(admin, "OT", "Other");
        set(dev, key, stepIds(key).get(0), "FAILED");
        var moved = admin.post("/api/v1/issues/" + key + "/move", """
                {"project": "OT"}""");
        assertThat(moved.status()).as(moved.toString()).isEqualTo(200);
        var steps = admin.get("/api/v1/issues/" + moved.<String>json("$.key") + "/test-steps");
        assertThat(steps.<Object>json("$.testCaseId")).isNull();
        assertThat(steps.<String>json("$.testCaseName")).isEqualTo("Login");
        assertThat(steps.<List<String>>json("$.steps[*].result")).containsExactly("FAILED");
        assertThat(steps.<String>json("$.outcome")).isEqualTo("FAILED");
    }

    @Test
    void twoPeopleFinishingTheLastStepsGetOneOutcome() throws Exception {
        setUp();
        long id = testCase("Pair", false, "One", "Two");
        for (int round = 0; round < 5; round++) {
            String key = newRun(dev, id);
            List<Integer> ids = stepIds(key);
            CountDownLatch start = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Future<Integer> a = pool.submit(() -> {
                    start.await();
                    return set(dev, key, ids.get(0), "PASSED").status();
                });
                Future<Integer> b = pool.submit(() -> {
                    start.await();
                    return set(admin, key, ids.get(1), "FAILED").status();
                });
                start.countDown();
                assertThat(a.get()).isEqualTo(200);
                assertThat(b.get()).isEqualTo(200);
            } finally {
                pool.shutdown();
            }
            assertThat(dev.get("/api/v1/issues/" + key + "/test-steps").<String>json("$.outcome")).isEqualTo("FAILED");
            List<String> fields = dev.get("/api/v1/issues/" + key + "/history").json("$[*].items[*].field");
            assertThat(fields.stream().filter("testrun"::equals).count()).as("completion recorded once").isEqualTo(1);
        }
    }
}
