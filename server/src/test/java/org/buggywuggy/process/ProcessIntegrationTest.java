/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.buggywuggy.mail.MailOutbox;
import org.buggywuggy.notification.NotificationDispatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Processes (docs/plan-processes.md, "Tests"). The admin is a project administrator of PR and
 * so a process creator; ini (the initiator), dev and eve are developers; fin is a developer in
 * the group Finance; out only has the role Users.
 */
class ProcessIntegrationTest extends IssueTestSupport {

    @RegisterExtension
    static final GreenMailExtension smtp = new GreenMailExtension(ServerSetupTest.SMTP);

    @Autowired
    ProcessEngine engine;
    @Autowired
    NotificationDispatcher dispatcher;
    @Autowired
    MailOutbox outbox;
    @Autowired
    TransactionTemplate transactions;

    private ApiClient admin;
    private ApiClient ini;
    private ApiClient dev;
    private ApiClient eve;
    private ApiClient fin;
    private ApiClient out;
    private long iniId;
    private long devId;
    private long finId;
    private long finance;

    @BeforeEach
    void setUp() {
        jdbc.update("delete from outbox_event");
        jdbc.update("delete from mail_message");
        jdbc.update("update resolution set successful = lower(name) in ('fixed', 'done')");
        admin = setupAndLoginAdmin();
        createProject(admin, "PR", "Processes");
        iniId = createUser(admin, "ini", "ini-password-1234");
        devId = createUser(admin, "dev", "dev-password-1234");
        long eveId = createUser(admin, "eve", "eve-password-1234");
        finId = createUser(admin, "fin", "fin-password-1234");
        createUser(admin, "out", "out-password-1234");
        long developers = roleId("Developers");
        for (long user : new long[] {iniId, devId, eveId, finId}) {
            admin.put("/api/v1/projects/PR/roles/" + developers + "/users/" + user, null);
        }
        long users = roleId("Users");
        long outId = jdbc.queryForObject("select id from user_account where username = 'out'", Long.class);
        admin.put("/api/v1/projects/PR/roles/" + users + "/users/" + outId, null);
        finance = ((Number) admin.post("/api/v1/admin/groups", """
                {"name": "Finance"}""").json("$.id")).longValue();
        admin.put("/api/v1/admin/groups/" + finance + "/members/" + finId, null);
        ini = loginAs("ini", "ini-password-1234");
        dev = loginAs("dev", "dev-password-1234");
        eve = loginAs("eve", "eve-password-1234");
        fin = loginAs("fin", "fin-password-1234");
        out = loginAs("out", "out-password-1234");
    }

    // --- helpers -------------------------------------------------------------------------

    /** A step for {@link #definition}: {@code who} is "user:<id>", "group:<id>", "initiator" or "chosen". */
    private static String step(String summary, String who, int... waitsFor) {
        return step(summary, who, "", waitsFor);
    }

    private static String step(String summary, String who, String extra, int... waitsFor) {
        String assignee = switch (who.split(":")[0]) {
            case "user" -> "\"assigneeKind\": \"USER\", \"userId\": " + who.split(":")[1];
            case "group" -> "\"assigneeKind\": \"GROUP\", \"groupId\": " + who.split(":")[1];
            case "initiator" -> "\"assigneeKind\": \"INITIATOR\"";
            default -> "\"assigneeKind\": \"CHOSEN_AT_START\"";
        };
        return "{\"summary\": \"%s\", %s, \"waitsFor\": %s%s}".formatted(summary, assignee,
                Arrays.toString(waitsFor), extra);
    }

    private static String body(String name, boolean autoResolve, String... steps) {
        return "{\"name\": \"%s\", \"autoResolve\": %s, \"steps\": [%s]}".formatted(name, autoResolve,
                String.join(", ", steps));
    }

    private long definition(String name, boolean autoResolve, String... steps) {
        var response = admin.post("/api/v1/projects/PR/process-definitions", body(name, autoResolve, steps));
        assertThat(response.status()).as(response.toString()).isEqualTo(201);
        return ((Number) response.json("$.id")).longValue();
    }

    private ApiClient.Response start(ApiClient client, long definitionId, String extra) {
        return client.post("/api/v1/issues", """
                {"project": "PR", "issueTypeId": %d, "summary": "Run", "processDefinitionId": %d%s}"""
                .formatted(typeId("Process"), definitionId, extra));
    }

    private String startRun(long definitionId) {
        var response = start(ini, definitionId, "");
        assertThat(response.status()).as(response.toString()).isEqualTo(201);
        return response.json("$.key");
    }

    private Map<String, Object> view(ApiClient client, String key) {
        var response = client.get("/api/v1/issues/" + key + "/process");
        assertThat(response.status()).as(response.toString()).isEqualTo(200);
        return response.json("$");
    }

    private List<String> states(String run) {
        return admin.get("/api/v1/issues/" + run + "/process").json("$.steps[*].state");
    }

    private String stepKey(String run, int position) {
        return admin.get("/api/v1/issues/" + run + "/process").json("$.steps[" + (position - 1) + "].key");
    }

    /** Resolves through the first transition to a Done status, with the resolution. */
    private ApiClient.Response resolve(ApiClient client, String key, String resolution) {
        List<Map<String, Object>> transitions = admin.get("/api/v1/issues/" + key + "/transitions").json("$");
        Object id = transitions.stream().filter(t -> Boolean.TRUE.equals(t.get("setsResolution"))).findFirst()
                .orElseThrow().get("id");
        return client.post("/api/v1/issues/" + key + "/transitions", """
                {"transitionId": %s, "resolutionId": %d}""".formatted(id, resolutionId(resolution)));
    }

    private void done(ApiClient client, String key) {
        var response = resolve(client, key, "Done");
        assertThat(response.status()).as(response.toString()).isEqualTo(200);
    }

    private long events(String type, String key) {
        return jdbc.queryForObject("""
                select count(*) from outbox_event e join issue i on i.id = e.issue_id join project p on p.id = i.project_id
                where e.event_type = ? and p.key || '-' || i.number = ?""", Long.class, type, key);
    }

    // --- definitions ---------------------------------------------------------------------

    @Test
    void definitionsAreCheckedAndOnlyProcessCreatorsManageThem() {
        String linear = body("Onboarding", false, step("Account", "user:" + devId),
                step("Laptop", "group:" + finance, 0));
        assertThat(dev.post("/api/v1/projects/PR/process-definitions", linear).status()).isEqualTo(403);
        long id = definition("Onboarding", false, step("Account", "user:" + devId),
                step("Laptop", "group:" + finance, 0));
        assertThat(admin.post("/api/v1/projects/PR/process-definitions", linear).status()).isEqualTo(409);

        // A loop, also through three steps; no step that starts; a reference to nothing.
        var loop = admin.post("/api/v1/projects/PR/process-definitions", body("Loop", false,
                step("Start", "initiator"), step("A", "initiator", 0, 3), step("B", "initiator", 1),
                step("C", "initiator", 2)));
        assertThat(loop.status()).isEqualTo(400);
        assertThat(loop.<String>json("$.code")).isEqualTo("process-definition.loop");
        var noStart = admin.post("/api/v1/projects/PR/process-definitions", body("Circle", false,
                step("A", "initiator", 1), step("B", "initiator", 0)));
        assertThat(noStart.<String>json("$.code")).isEqualTo("process-definition.no-start");
        assertThat(admin.post("/api/v1/projects/PR/process-definitions", body("Bad", false,
                step("A", "initiator", 4))).<String>json("$.code")).isEqualTo("process-definition.dependency-invalid");
        // A user who may not be assigned (out only has the role Users).
        long outId = jdbc.queryForObject("select id from user_account where username = 'out'", Long.class);
        assertThat(admin.post("/api/v1/projects/PR/process-definitions", body("Out", false,
                step("A", "user:" + outId))).<String>json("$.code"))
                .isEqualTo("process-definition.user-not-assignable");

        // Everyone who may browse sees them; the steps keep what they wait for.
        assertThat(out.get("/api/v1/projects/PR/process-definitions").<List<String>>json("$[*].name"))
                .containsExactly("Onboarding");
        assertThat(out.get("/api/v1/projects/PR/process-definitions/" + id).<List<Integer>>json("$.steps[1].waitsFor"))
                .containsExactly(0);

        // Delete refused once started; archived: not started any more, existing runs continue.
        String run = startRun(id);
        assertThat(admin.delete("/api/v1/projects/PR/process-definitions/" + id).status()).isEqualTo(409);
        assertThat(admin.post("/api/v1/projects/PR/process-definitions/" + id + "/archive", null).status())
                .isEqualTo(200);
        var refused = start(ini, id, "");
        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.<String>json("$.code")).isEqualTo("issue.process-invalid");
        assertThat(view(ini, run).get("state")).isEqualTo("RUNNING");

        // The type Process needs a definition; another type cannot have one.
        assertThat(ini.post("/api/v1/issues", """
                {"project": "PR", "issueTypeId": %d, "summary": "No"}""".formatted(typeId("Process")))
                .<String>json("$.code")).isEqualTo("issue.process-required");
    }

    // --- activation ----------------------------------------------------------------------

    @Test
    void aLinearProcessActivatesOneStepAtATime() {
        long id = definition("Linear", false, step("First", "user:" + devId), step("Second", "initiator", 0),
                step("Third", "group:" + finance, 1));
        String run = startRun(id);
        assertThat(states(run)).containsExactly("ACTIVE", "WAITING", "WAITING");
        String first = stepKey(run, 1);
        String second = stepKey(run, 2);
        String third = stepKey(run, 3);
        assertThat(dev.get("/api/v1/issues/" + first).<String>json("$.assignee.username")).isEqualTo("dev");
        assertThat(dev.get("/api/v1/issues/" + first).<String>json("$.process.runKey")).isEqualTo(run);

        // A waiting step: nobody's yet, left out of lists, transitions refused, comments allowed.
        assertThat(admin.get("/api/v1/issues/" + second).<Object>json("$.assignee")).isNull();
        assertThat(admin.get("/api/v1/issues/" + second).<String>json("$.process.stepState")).isEqualTo("WAITING");
        assertThat(admin.get("/api/v1/issues/" + second).<List<String>>json("$.process.waitingFor[*].key"))
                .containsExactly(first);
        assertThat(searchKeys(admin, "{\"projectIds\": [%d]}".formatted(projectId()))).contains(first)
                .doesNotContain(second, third);
        assertThat(searchKeys(admin, "{\"projectIds\": [%d], \"processStepStates\": [\"WAITING\"]}"
                .formatted(projectId()))).containsExactlyInAnyOrder(second, third);
        assertThat(searchKeys(fin, "{\"assigneeGroups\": [\"mine\"]}")).doesNotContain(third);
        var refused = resolve(ini, second, "Done");
        assertThat(refused.status()).isEqualTo(409);
        assertThat(refused.<String>json("$.code")).isEqualTo("process.step-waiting");
        assertThat(ini.post("/api/v1/issues/" + second + "/comments", """
                {"body": "Ready when you are"}""").status()).isEqualTo(201);

        done(dev, first);
        assertThat(states(run)).containsExactly("DONE", "ACTIVE", "WAITING");
        assertThat(ini.get("/api/v1/issues/" + second).<String>json("$.assignee.username")).isEqualTo("ini");
        assertThat(resolve(dev, first, "Done").status()).isEqualTo(409); // done steps stay done

        done(ini, second);
        assertThat(fin.get("/api/v1/issues/" + third).<String>json("$.assigneeGroup.name")).isEqualTo("Finance");
        assertThat(searchKeys(fin, "{\"assigneeGroups\": [\"mine\"]}")).contains(third);
        done(fin, third);

        // Completed, but without auto-resolve the process issue stays open.
        assertThat(view(ini, run).get("state")).isEqualTo("COMPLETED");
        assertThat(ini.get("/api/v1/issues/" + run).<Object>json("$.resolution")).isNull();
        assertThat(events("process.completed", run)).isEqualTo(1);
        assertThat(events("process.step_activated", third)).isEqualTo(1);
    }

    @Test
    void parallelStepsActivateTogetherAndAJoinExactlyOnce() throws Exception {
        long id = definition("Parallel", true, step("Left", "user:" + devId), step("Right", "user:" + finId),
                step("Join", "initiator", 0, 1));
        for (int round = 0; round < 3; round++) {
            String run = startRun(id);
            assertThat(states(run)).containsExactly("ACTIVE", "ACTIVE", "WAITING");
            String left = stepKey(run, 1);
            String right = stepKey(run, 2);
            String join = stepKey(run, 3);
            if (round == 0) {
                done(dev, left);
                assertThat(states(run)).containsExactly("DONE", "ACTIVE", "WAITING");
                done(fin, right);
            } else {
                // Both at the same moment: the join activates exactly once.
                ExecutorService pool = Executors.newFixedThreadPool(2);
                CountDownLatch go = new CountDownLatch(1);
                List<Future<Integer>> results = new ArrayList<>();
                results.add(pool.submit(() -> {
                    go.await();
                    return resolve(dev, left, "Done").status();
                }));
                results.add(pool.submit(() -> {
                    go.await();
                    return resolve(fin, right, "Done").status();
                }));
                go.countDown();
                for (Future<Integer> result : results) {
                    assertThat(result.get()).isEqualTo(200);
                }
                pool.shutdown();
            }
            assertThat(states(run)).containsExactly("DONE", "DONE", "ACTIVE");
            assertThat(events("process.step_activated", join)).isEqualTo(1);
            assertThat(jdbc.queryForObject("""
                    select count(*) from change_item ci join change_group g on g.id = ci.change_group_id
                    where g.issue_id = (select issue_id from process_step where position = 3
                                        and run_issue_id = (select id from issue where summary = 'Run'
                                                            order by id desc limit 1))
                      and ci.field_key = 'process' and ci.new_value = 'ACTIVE'""", Long.class)).isEqualTo(1);

            // With auto-resolve the process issue is resolved when the last step is done.
            done(ini, join);
            assertThat(view(ini, run).get("state")).isEqualTo("COMPLETED");
            assertThat(ini.get("/api/v1/issues/" + run).<String>json("$.resolution.name")).isEqualTo("Done");
        }
    }

    // --- rejection and escalation --------------------------------------------------------

    @Test
    void aRejectionEscalatesToTheInitiatorWhoCanReopenTheStep() throws Exception {
        long id = definition("Review", false, step("Review", "user:" + devId), step("Publish", "initiator", 0));
        String run = startRun(id);
        String review = stepKey(run, 1);
        jdbc.update("delete from outbox_event");

        assertThat(resolve(dev, review, "Won't Fix").status()).isEqualTo(200);
        assertThat(states(run)).containsExactly("ESCALATED", "WAITING");
        assertThat(view(ini, run).get("state")).isEqualTo("ESCALATED");
        assertThat(ini.get("/api/v1/issues/" + review).<String>json("$.process.escalation")).isEqualTo("REJECTED");
        assertThat(events("process.escalated", review)).isEqualTo(1);
        // Only the initiator reopens it; the assignee cannot just go on.
        List<Map<String, Object>> transitions = admin.get("/api/v1/issues/" + review + "/transitions").json("$");
        var again = dev.post("/api/v1/issues/" + review + "/transitions", """
                {"transitionId": %s}""".formatted(transitions.getFirst().get("id")));
        assertThat(again.<String>json("$.code")).isEqualTo("process.step-rejected");
        assertThat(dev.post("/api/v1/issues/" + run + "/process/steps/" + review + "/reopen", null).status())
                .isEqualTo(403);

        // The mail goes to the initiator, once.
        MimeMessage[] mails = deliver();
        assertThat(Arrays.stream(mails).filter(m -> subject(m).contains("Process escalated")).toList()).hasSize(1);
        MimeMessage escalated = Arrays.stream(mails).filter(m -> subject(m).contains("Process escalated"))
                .findFirst().orElseThrow();
        assertThat(escalated.getRecipients(Message.RecipientType.TO)[0].toString()).contains("ini@");
        assertThat(subject(escalated)).contains("Rejected");

        var reopened = ini.post("/api/v1/issues/" + run + "/process/steps/" + review + "/reopen", null);
        assertThat(reopened.status()).as(reopened.toString()).isEqualTo(200);
        assertThat(states(run)).containsExactly("ACTIVE", "WAITING");
        assertThat(view(ini, run).get("state")).isEqualTo("RUNNING");
        assertThat(dev.get("/api/v1/issues/" + review).<Object>json("$.resolution")).isNull();

        // A resolution that is not successful any more is a rejection too.
        var setting = admin.put("/api/v1/admin/resolutions/" + resolutionId("Done"), """
                {"successful": false}""");
        assertThat(setting.status()).as(setting.toString()).isEqualTo(200);
        assertThat(out.put("/api/v1/admin/resolutions/" + resolutionId("Done"), """
                {"successful": true}""").status()).isEqualTo(403);
        done(dev, review);
        assertThat(states(run)).containsExactly("ESCALATED", "WAITING");
        admin.put("/api/v1/admin/resolutions/" + resolutionId("Done"), """
                {"successful": true}""");
        ini.post("/api/v1/issues/" + run + "/process/steps/" + review + "/reopen", null);
        done(dev, review);
        assertThat(states(run)).containsExactly("DONE", "ACTIVE");
    }

    @Test
    void aTestStepIsDoneWhenItsTestPassesAndEscalatesWhenItFails() {
        var testCase = admin.post("/api/v1/projects/PR/test-cases", """
                {"name": "Smoke", "steps": [{"action": "Open"}, {"action": "Log in"}]}""");
        long testCaseId = ((Number) testCase.json("$.id")).longValue();
        long id = definition("Release", false,
                step("Test the release", "user:" + devId, ", \"testCaseId\": " + testCaseId),
                step("Ship", "initiator", 0));
        String run = startRun(id);
        String test = stepKey(run, 1);
        List<Integer> steps = dev.get("/api/v1/issues/" + test + "/test-steps").json("$.steps[*].id");
        assertThat(steps).hasSize(2);

        dev.put("/api/v1/issues/" + test + "/test-steps/" + steps.get(0), "{\"result\": \"PASSED\"}");
        dev.put("/api/v1/issues/" + test + "/test-steps/" + steps.get(1), "{\"result\": \"FAILED\"}");
        assertThat(states(run)).containsExactly("ESCALATED", "WAITING");
        assertThat(admin.get("/api/v1/issues/" + test).<String>json("$.process.escalation")).isEqualTo("TEST_FAILED");
        assertThat(events("process.escalated", test)).isEqualTo(1);

        // Passed now: the step is resolved with Done, also without auto-resolve on the test case.
        var passed = dev.put("/api/v1/issues/" + test + "/test-steps/" + steps.get(1), "{\"result\": \"PASSED\"}");
        assertThat(passed.status()).as(passed.toString()).isEqualTo(200);
        assertThat(states(run)).containsExactly("DONE", "ACTIVE");
        assertThat(dev.get("/api/v1/issues/" + test).<String>json("$.resolution.name")).isEqualTo("Done");
    }

    @Test
    void anOverdueStepEscalatesExactlyOnceAlsoWithTwoInstances() throws Exception {
        long id = definition("Deadline", false, step("Quick", "user:" + devId, ", \"durationHours\": 2"),
                step("Later", "initiator", 0));
        String run = startRun(id);
        String quick = stepKey(run, 1);
        assertThat(view(ini, run).get("steps").toString()).contains("dueAt");
        assertThat(engine.escalateOverdue()).isZero();
        jdbc.update("update process_step set due_at = now() - interval '1 minute' where position = 1");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            results.add(pool.submit(() -> {
                go.await();
                return engine.escalateOverdue();
            }));
        }
        go.countDown();
        int total = 0;
        for (Future<Integer> result : results) {
            total += result.get();
        }
        pool.shutdown();
        assertThat(total).isEqualTo(1);
        assertThat(engine.escalateOverdue()).isZero();
        assertThat(events("process.escalated", quick)).isEqualTo(1);
        assertThat(dev.get("/api/v1/issues/" + quick).<String>json("$.process.escalation")).isEqualTo("OVERDUE");

        // The assignee can go on; a later deadline ends the escalation.
        var later = ini.post("/api/v1/issues/" + run + "/process/steps/" + quick + "/deadline", """
                {"dueAt": "2999-01-01T00:00:00Z"}""");
        assertThat(later.status()).as(later.toString()).isEqualTo(200);
        assertThat(states(run)).containsExactly("ACTIVE", "WAITING");
        assertThat(view(ini, run).get("state")).isEqualTo("RUNNING");
        done(dev, quick);
        assertThat(states(run)).containsExactly("DONE", "ACTIVE");
    }

    // --- the initiator -------------------------------------------------------------------

    @Test
    void onlyTheInitiatorChangesARunningProcess() {
        long id = definition("Steps", false, step("One", "user:" + devId), step("Two", "user:" + devId, 0),
                step("Three", "initiator", 1));
        String run = startRun(id);
        String one = stepKey(run, 1);
        String two = stepKey(run, 2);
        String base = "/api/v1/issues/" + run + "/process";
        assertThat(view(dev, run).get("canManage")).isEqualTo(false);
        assertThat(view(ini, run).get("canManage")).isEqualTo(true);
        assertThat(dev.post(base + "/steps/" + one + "/skip", "{}").status()).isEqualTo(403);
        assertThat(dev.post(base + "/steps/" + two + "/reassign", "{\"userId\": %d}".formatted(finId)).status())
                .isEqualTo(403);
        assertThat(dev.post(base + "/steps/" + one + "/deadline", "{\"dueAt\": null}").status()).isEqualTo(403);
        assertThat(dev.post(base + "/steps", step("Four", "initiator")).status()).isEqualTo(403);
        assertThat(dev.post(base + "/stop", null).status()).isEqualTo(403);

        // Reassign a waiting step: only the plan changes.
        var reassigned = ini.post(base + "/steps/" + two + "/reassign", "{\"userId\": %d}".formatted(finId));
        assertThat(reassigned.status()).as(reassigned.toString()).isEqualTo(200);
        assertThat(reassigned.<String>json("$.steps[1].assignee.username")).isEqualTo("fin");
        assertThat(reassigned.<Boolean>json("$.steps[1].planned")).isTrue();
        assertThat(admin.get("/api/v1/issues/" + two).<Object>json("$.assignee")).isNull();

        // Skip: counts as done for the steps that wait for it; the issue is closed.
        var skipped = ini.post(base + "/steps/" + one + "/skip", "{\"reason\": \"Not needed\"}");
        assertThat(skipped.status()).as(skipped.toString()).isEqualTo(200);
        assertThat(states(run)).containsExactly("SKIPPED", "ACTIVE", "WAITING");
        assertThat(admin.get("/api/v1/issues/" + one).<String>json("$.resolution.name")).isEqualTo("Won't Fix");
        assertThat(fin.get("/api/v1/issues/" + two).<String>json("$.assignee.username")).isEqualTo("fin");

        // Add a step that waits for step 2.
        var added = ini.post(base + "/steps", """
                {"summary": "Extra check", "assigneeKind": "USER", "userId": %d, "waitsFor": ["%s"]}"""
                .formatted(devId, two));
        assertThat(added.status()).as(added.toString()).isEqualTo(200);
        assertThat(added.<List<String>>json("$.steps[*].state")).containsExactly("SKIPPED", "ACTIVE", "WAITING",
                "WAITING");
        assertThat(added.<List<Integer>>json("$.steps[3].waitsFor")).containsExactly(2);

        // Stop: open steps closed with Won't Fix.
        var stopped = ini.post(base + "/stop", null);
        assertThat(stopped.status()).as(stopped.toString()).isEqualTo(200);
        assertThat(stopped.<String>json("$.state")).isEqualTo("STOPPED");
        assertThat(admin.get("/api/v1/issues/" + two).<String>json("$.resolution.name")).isEqualTo("Won't Fix");
        assertThat(admin.get("/api/v1/issues/" + run).<String>json("$.resolution.name")).isEqualTo("Won't Fix");
        assertThat(ini.post(base + "/stop", null).status()).isEqualTo(409);
    }

    @Test
    void chosenAssigneesAreAskedAtTheStartAndEditsDoNotChangeRunningProcesses() {
        long id = definition("Chosen", false, step("Pick", "chosen"), step("After", "initiator", 0));
        var missing = start(ini, id, "");
        assertThat(missing.status()).isEqualTo(400);
        assertThat(missing.<String>json("$.code")).isEqualTo("process.assignee-required");
        long pickStep = ((Number) admin.get("/api/v1/projects/PR/process-definitions/" + id)
                .json("$.steps[0].id")).longValue();
        var started = start(ini, id, ", \"processAssignees\": [{\"definitionStepId\": %d, \"groupId\": %d}]"
                .formatted(pickStep, finance));
        assertThat(started.status()).as(started.toString()).isEqualTo(201);
        String run = started.json("$.key");
        assertThat(started.<String>json("$.process.processName")).isEqualTo("Chosen");
        assertThat(fin.get("/api/v1/issues/" + stepKey(run, 1)).<String>json("$.assigneeGroup.name"))
                .isEqualTo("Finance");

        // Snapshot: editing the definition does not change the run.
        assertThat(admin.put("/api/v1/projects/PR/process-definitions/" + id, body("Chosen", false,
                step("Renamed", "initiator"))).status()).isEqualTo(200);
        assertThat(admin.get("/api/v1/issues/" + run + "/process").<List<String>>json("$.steps[*].summary"))
                .containsExactly("Pick", "After");

        // Runs and steps keep their type and parent.
        long version = ((Number) ini.get("/api/v1/issues/" + run).json("$.version")).longValue();
        assertThat(admin.patch("/api/v1/issues/" + run, "{\"version\": %d, \"issueTypeId\": %d}"
                .formatted(version, typeId("Task"))).<String>json("$.code")).isEqualTo("issue.type-change-process");
        String task = createIssue(admin, "PR", "Task", "Other");
        String pick = stepKey(run, 1);
        long stepVersion = ((Number) admin.get("/api/v1/issues/" + pick).json("$.version")).longValue();
        assertThat(admin.patch("/api/v1/issues/" + pick, "{\"version\": %d, \"parent\": \"%s\"}"
                .formatted(stepVersion, task)).<String>json("$.code")).isEqualTo("issue.parent-change-process");
        // The hierarchy options say the same (docs/plan-issue-hierarchy-edit.md).
        var stepOptions = admin.get("/api/v1/issues/" + pick + "/hierarchy");
        assertThat(stepOptions.<Boolean>json("$.parentChangeable")).isFalse();
        assertThat(stepOptions.<String>json("$.parentReason")).isEqualTo("A step of a process stays a sub-task of its process.");
        assertThat(stepOptions.<List<String>>json("$.types[?(@.allowed == true)].type.name")).containsExactly("Sub-task");
        assertThat(admin.get("/api/v1/issues/" + run + "/hierarchy").<List<String>>json(
                "$.types[?(@.allowed == true)].type.name")).containsExactly("Process");
    }

    // --- hidden steps --------------------------------------------------------------------

    @Test
    void aHiddenStepIsOnlyVisibleToTheInitiatorItsAssigneeAndAuditors() {
        long id = definition("Secret", false, step("Open", "user:" + devId),
                step("Background check", "user:" + devId, ", \"hidden\": true", 0));
        String run = startRun(id);
        String hidden = stepKey(run, 2);
        assertThat(hidden).isNotNull(); // the admin holds View restricted issues

        assertThat(eve.get("/api/v1/issues/" + hidden).status()).isEqualTo(404);
        assertThat(ini.get("/api/v1/issues/" + hidden).status()).isEqualTo(200);
        assertThat(dev.get("/api/v1/issues/" + hidden).status()).isEqualTo(200);
        assertThat(searchKeys(eve, "{\"projectIds\": [%d], \"processStepStates\": [\"WAITING\", \"ACTIVE\"]}"
                .formatted(projectId()))).doesNotContain(hidden);
        Map<String, Object> seen = eve.get("/api/v1/issues/" + run + "/process").json("$.steps[1]");
        assertThat(seen.get("accessible")).isEqualTo(false);
        assertThat(seen.get("key")).isNull();
        assertThat(seen.get("summary")).isNull();
        assertThat(seen.get("state")).isEqualTo("WAITING");
        assertThat(dev.get("/api/v1/issues/" + run + "/process").<String>json("$.steps[1].summary"))
                .isEqualTo("Background check");
        // The run lists the hidden sub-task without content.
        assertThat(eve.get("/api/v1/issues/" + run).<Integer>json("$.restriction.hiddenChildren")).isEqualTo(1);

        // Reassigned: the new person sees it, the previous one no longer; the initiator still does.
        var reassigned = ini.post("/api/v1/issues/" + run + "/process/steps/" + hidden + "/reassign",
                "{\"userId\": %d}".formatted(finId));
        assertThat(reassigned.status()).as(reassigned.toString()).isEqualTo(200);
        assertThat(fin.get("/api/v1/issues/" + hidden).status()).isEqualTo(200);
        assertThat(dev.get("/api/v1/issues/" + hidden).status()).isEqualTo(404);
        assertThat(ini.get("/api/v1/issues/" + hidden).status()).isEqualTo(200);
    }

    @Test
    void itIsYourTurnIsMailedToTheAssigneeAndTheGroup() throws Exception {
        long id = definition("Mail", false, step("Mine", "user:" + devId), step("Ours", "group:" + finance, 0));
        String run = startRun(id);
        MimeMessage[] first = deliver();
        assertThat(Arrays.stream(first).filter(m -> subject(m).contains("Your turn")).map(ProcessIntegrationTest::to)
                .toList()).containsExactly("dev@example.org");
        smtp.purgeEmailFromAllMailboxes();
        done(dev, stepKey(run, 1));
        MimeMessage[] second = deliver();
        assertThat(Arrays.stream(second).filter(m -> subject(m).contains("Your turn"))
                .map(ProcessIntegrationTest::to).toList()).containsExactly("fin@example.org");
        assertThat(Arrays.stream(second).filter(m -> subject(m).contains("Your turn")).findFirst().map(this::html)
                .orElseThrow()).contains("Mail", run);
    }

    // --- helpers -------------------------------------------------------------------------

    private long projectId() {
        return jdbc.queryForObject("select id from project where key = 'PR'", Long.class);
    }

    private List<String> searchKeys(ApiClient client, String query) {
        var response = client.post("/api/v1/issues/search?size=100", query);
        assertThat(response.status()).as(response.toString()).isEqualTo(200);
        return response.json("$.items[*].key");
    }

    private MimeMessage[] deliver() {
        jdbc.update("update outbox_event set created_at = created_at - interval '10 minutes'");
        transactions.executeWithoutResult(s -> dispatcher.dispatch());
        outbox.sendPending();
        return smtp.getReceivedMessages();
    }

    private static String subject(MimeMessage m) {
        try {
            return m.getSubject();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String to(MimeMessage m) {
        try {
            return m.getRecipients(Message.RecipientType.TO)[0].toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String html(MimeMessage m) {
        try {
            return text(m);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String text(jakarta.mail.Part part) throws Exception {
        Object content = part.getContent();
        if (content instanceof jakarta.mail.Multipart multipart) {
            StringBuilder all = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                all.append(text(multipart.getBodyPart(i)));
            }
            return all.toString();
        }
        return content.toString();
    }
}
