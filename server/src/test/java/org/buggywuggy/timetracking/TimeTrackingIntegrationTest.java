/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.Test;

/**
 * Time spent with comments, cost rates and budgets (docs/plan-time-tracking.md). The admin is a
 * project administrator and so a budget manager; otto is in the role Users of every project.
 */
class TimeTrackingIntegrationTest extends IssueTestSupport {

    private long otto;

    private ApiClient setUp() {
        ApiClient admin = setupAndLoginAdmin();
        otto = createUser(admin, "otto", "otto-password-12");
        createProject(admin, "TT", "Time tracking");
        return admin;
    }

    private static ApiClient.Response comment(ApiClient client, String key, String body, Integer minutes) {
        return client.post("/api/v1/issues/" + key + "/comments", minutes == null
                ? "{\"body\": \"%s\"}".formatted(body)
                : "{\"body\": \"%s\", \"timeSpentMinutes\": %d}".formatted(body, minutes));
    }

    private static long id(ApiClient.Response response) {
        return ((Number) response.json("$.id")).longValue();
    }

    private static BigDecimal amount(ApiClient.Response response, String path) {
        return new BigDecimal(response.json(path).toString());
    }

    private void rate(ApiClient admin, long userId, String rate) {
        var set = admin.put("/api/v1/projects/TT/cost-rates/" + userId, """
                {"hourlyRate": %s}""".formatted(rate));
        assertThat(set.status()).as(set.toString()).isEqualTo(204);
    }

    private long adminId() {
        return jdbc.queryForObject("select id from user_account where username = ?", Long.class, ADMIN);
    }

    @Test
    void requiredTimeNeedsATimeAndARate() {
        ApiClient admin = setUp();
        String key = createIssue(admin, "TT", "Task", "Paint the fence");
        assertThat(admin.put("/api/v1/projects/TT/budget", """
                {"amount": 1000, "timeRequired": true}""").status()).isEqualTo(200);

        // No rate yet: blocked, and the issue says so with the names of the budget managers.
        var blocked = comment(admin, key, "Started", 60);
        assertThat(blocked.status()).isEqualTo(422);
        assertThat(blocked.<String>json("$.code")).isEqualTo("time.cost-rate-missing");
        var issue = admin.get("/api/v1/issues/" + key);
        assertThat(issue.<Boolean>json("$.timeTracking.canComment")).isFalse();
        assertThat(issue.<String>json("$.timeTracking.blockedReason")).isEqualTo("COST_RATE_MISSING");
        assertThat(issue.<List<String>>json("$.timeTracking.budgetManagers[*].username")).containsExactly(ADMIN);
        var budget = admin.get("/api/v1/projects/TT/budget");
        assertThat(budget.<List<String>>json("$.blockedUsers[*].username")).contains(ADMIN, "otto");

        rate(admin, adminId(), "50");
        var withoutTime = comment(admin, key, "Started", null);
        assertThat(withoutTime.status()).isEqualTo(422);
        assertThat(withoutTime.<String>json("$.code")).isEqualTo("time.required");
        assertThat(comment(admin, key, "Only looked", 0).status()).isEqualTo(201);
        assertThat(admin.get("/api/v1/issues/" + key).<Boolean>json("$.timeTracking.canComment")).isTrue();

        // A required time cannot be removed, only set to 0.
        long commentId = id(comment(admin, key, "Painted", 90));
        var cleared = admin.put("/api/v1/issues/" + key + "/comments/" + commentId + "/time", """
                {"timeSpentMinutes": null}""");
        assertThat(cleared.status()).isEqualTo(422);
        assertThat(cleared.<String>json("$.code")).isEqualTo("time.cannot-clear");

        // Answers by mail and imports are written elsewhere: nothing to check here. Out of range:
        assertThat(comment(admin, key, "Too long", 60000).<String>json("$.code")).isEqualTo("time.out-of-range");
    }

    @Test
    void aTimeEntryKeepsTheRateOfItsMoment() {
        ApiClient admin = setUp();
        String key = createIssue(admin, "TT", "Task", "Build the shed");
        rate(admin, adminId(), "50");
        long first = id(comment(admin, key, "Foundation", 120));
        rate(admin, adminId(), "60");
        comment(admin, key, "Walls", 60);
        assertThat(amount(admin.get("/api/v1/projects/TT/budget"), "$.used")).isEqualByComparingTo("160");

        // 3 hours at the old rate of 50.
        var changed = admin.put("/api/v1/issues/" + key + "/comments/" + first + "/time", """
                {"timeSpentMinutes": 180}""");
        assertThat(changed.status()).as(changed.toString()).isEqualTo(200);
        assertThat(changed.<Integer>json("$.timeSpentMinutes")).isEqualTo(180);
        var budget = admin.get("/api/v1/projects/TT/budget");
        assertThat(amount(budget, "$.used")).isEqualByComparingTo("210");
        assertThat(budget.<Integer>json("$.minutesBooked")).isEqualTo(240);
        assertThat(budget.<Object>json("$.amount")).isNull();
        assertThat(budget.<Object>json("$.remaining")).isNull();

        // The history shows the change in hours and minutes.
        var history = admin.get("/api/v1/issues/" + key + "/history");
        assertThat(history.body()).contains("\"field\":\"time_spent\"").contains("2h").contains("3h");
    }

    @Test
    void withoutARateTimeIsBookedWithoutCost() {
        ApiClient admin = setUp();
        String key = createIssue(admin, "TT", "Task", "Mow the lawn");
        ApiClient ottoClient = loginAs("otto", "otto-password-12");
        assertThat(comment(ottoClient, key, "Done the front", 120).status()).isEqualTo(201);

        var budget = admin.get("/api/v1/projects/TT/budget");
        assertThat(budget.<Integer>json("$.minutesWithoutRate")).isEqualTo(120);
        assertThat(amount(budget, "$.used")).isEqualByComparingTo("0");
        assertThat(budget.<Object>json("$.amount")).isNull();
        assertThat(budget.<Object>json("$.remaining")).isNull();
        var rates = admin.get("/api/v1/projects/TT/cost-rates");
        assertThat(rates.<List<String>>json("$[?(@.user.username == 'otto')].minutes").toString()).contains("120");
    }

    @Test
    void currentRatesCanBeAppliedToTimeBookedWithoutARate() {
        ApiClient admin = setUp();
        String key = createIssue(admin, "TT", "Task", "Clean the windows");
        ApiClient ottoClient = loginAs("otto", "otto-password-12");
        comment(ottoClient, key, "Front", 90);
        comment(admin, key, "Back", 30);
        rate(admin, otto, "40");
        long withRate = id(comment(ottoClient, key, "Sides", 60));
        rate(admin, otto, "50");

        var rates = admin.get("/api/v1/projects/TT/cost-rates");
        assertThat(rates.<List<Integer>>json("$[?(@.user.username == 'otto')].minutesWithoutRate"))
                .containsExactly(90);
        assertThat(ottoClient.post("/api/v1/projects/TT/budget/apply-rates", "").status()).isEqualTo(403);

        // Otto's 90 minutes get his current rate of 50; the admin has no rate, so stays without.
        var applied = admin.post("/api/v1/projects/TT/budget/apply-rates", "");
        assertThat(applied.status()).as(applied.toString()).isEqualTo(200);
        assertThat(applied.<Integer>json("$.minutesApplied")).isEqualTo(90);
        assertThat(amount(applied, "$.cost")).isEqualByComparingTo("75");
        assertThat(applied.<Integer>json("$.minutesWithoutRate")).isEqualTo(30);
        // The entry that had a rate keeps the rate of its moment.
        assertThat(jdbc.queryForObject("select cost from time_entry where comment_id = ?", BigDecimal.class,
                withRate)).isEqualByComparingTo("40");
        var budget = admin.get("/api/v1/projects/TT/budget");
        assertThat(amount(budget, "$.used")).isEqualByComparingTo("115");
        assertThat(budget.<Integer>json("$.minutesWithoutRate")).isEqualTo(30);

        // Again: nothing left to apply.
        assertThat(admin.post("/api/v1/projects/TT/budget/apply-rates", "").<Integer>json("$.minutesApplied"))
                .isZero();
    }

    @Test
    void moneyIsOnlyForBudgetManagersAndTimeFollowsTheEditRights() {
        ApiClient admin = setUp();
        String key = createIssue(admin, "TT", "Task", "Fix the roof");
        ApiClient ottoClient = loginAs("otto", "otto-password-12");
        rate(admin, otto, "40");
        var own = comment(ottoClient, key, "Climbed up", 30);
        long ottoComment = id(own);
        assertThat(own.<Integer>json("$.timeSpentMinutes")).isEqualTo(30);
        // Hours are open, money is not.
        assertThat(own.body()).doesNotContain("hourlyRate").doesNotContain("cost");
        assertThat(ottoClient.get("/api/v1/projects/TT/budget").status()).isEqualTo(403);
        assertThat(ottoClient.get("/api/v1/projects/TT/cost-rates").status()).isEqualTo(403);
        assertThat(ottoClient.get("/api/v1/issues/" + key + "/time").status()).isEqualTo(403);
        assertThat(ottoClient.put("/api/v1/projects/TT/budget", """
                {"amount": 5, "timeRequired": false}""").status()).isEqualTo(403);

        // Otto changes his own time, not that of others; the budget manager may correct any.
        assertThat(ottoClient.put("/api/v1/issues/" + key + "/comments/" + ottoComment + "/time", """
                {"timeSpentMinutes": 45}""").status()).isEqualTo(200);
        long adminComment = id(comment(admin, key, "Ordered tiles", 15));
        assertThat(ottoClient.put("/api/v1/issues/" + key + "/comments/" + adminComment + "/time", """
                {"timeSpentMinutes": 5}""").status()).isEqualTo(403);
        assertThat(admin.put("/api/v1/issues/" + key + "/comments/" + ottoComment + "/time", """
                {"timeSpentMinutes": 60}""").status()).isEqualTo(200);
        // The entry stays otto's, at his rate.
        assertThat(jdbc.queryForObject("select user_id from time_entry where comment_id = ?", Long.class,
                ottoComment)).isEqualTo(otto);
        assertThat(jdbc.queryForObject("select cost from time_entry where comment_id = ?", BigDecimal.class,
                ottoComment)).isEqualByComparingTo("40");

        var time = admin.get("/api/v1/issues/" + key + "/time");
        assertThat(time.<Integer>json("$.minutes")).isEqualTo(75);
        assertThat(amount(time, "$.cost")).isEqualByComparingTo("40");
        assertThat(time.<Integer>json("$.minutesWithoutRate")).isEqualTo(15);
    }

    @Test
    void deletingACommentRemovesItsTimeWithAHistoryItem() {
        ApiClient admin = setUp();
        String key = createIssue(admin, "TT", "Task", "Clean the gutter");
        long commentId = id(comment(admin, key, "Wrong issue", 90));
        assertThat(admin.delete("/api/v1/issues/" + key + "/comments/" + commentId).status()).isEqualTo(204);
        assertThat(jdbc.queryForObject("select count(*) from time_entry", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("""
                select count(*) from change_item where field_key = 'time_spent' and old_text = '1h 30m'
                and new_value is null""", Integer.class)).isEqualTo(1);
    }

    @Test
    void timeStaysInTheProjectWhereItWasSpent() {
        ApiClient admin = setUp();
        createProject(admin, "NEW", "New home");
        String key = createIssue(admin, "TT", "Bug", "Leaking tap");
        rate(admin, adminId(), "100");
        comment(admin, key, "Replaced the washer", 30);
        var moved = admin.post("/api/v1/issues/" + key + "/move", """
                {"project": "NEW"}""");
        assertThat(moved.status()).as(moved.toString()).isEqualTo(200);
        String newKey = moved.json("$.key");

        assertThat(amount(admin.get("/api/v1/projects/TT/budget"), "$.used")).isEqualByComparingTo("50");
        assertThat(amount(admin.get("/api/v1/projects/NEW/budget"), "$.used")).isEqualByComparingTo("0");
        var time = admin.get("/api/v1/issues/" + newKey + "/time");
        assertThat(time.<Integer>json("$.minutes")).isEqualTo(30);
        assertThat(time.<List<String>>json("$.otherProjects[*].projectKey")).containsExactly("TT");
        assertThat(admin.get("/api/v1/issues/" + newKey + "/comments").<List<Integer>>json("$[*].timeSpentMinutes"))
                .containsExactly(30);
    }

    @Test
    void subTasksCountInTheirParent() {
        ApiClient admin = setUp();
        String parent = createIssue(admin, "TT", "Task", "Renovate the kitchen");
        String child = createIssue(admin, "TT", "Sub-task", "Tiles", parent);
        rate(admin, adminId(), "60");
        comment(admin, parent, "Planning", 60);
        comment(admin, child, "Tiling", 120);
        var time = admin.get("/api/v1/issues/" + parent + "/time");
        assertThat(time.<Boolean>json("$.hasSubTasks")).isTrue();
        assertThat(time.<Integer>json("$.minutes")).isEqualTo(60);
        assertThat(time.<Integer>json("$.minutesWithSubTasks")).isEqualTo(180);
        assertThat(amount(time, "$.costWithSubTasks")).isEqualByComparingTo("180");
        assertThat(time.<String>json("$.project.projectKey")).isEqualTo("TT");
    }
}
