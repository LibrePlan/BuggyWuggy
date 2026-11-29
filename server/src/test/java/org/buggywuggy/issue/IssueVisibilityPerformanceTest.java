/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.issue;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Speed of {@link IssueVisibility#ISSUE_VISIBLE} (docs/plan-processes.md, "Speed"): 100,000
 * issues in 50 projects, 1 % restricted. The issue list, search with count, the board and
 * My issues are measured with {@code explain analyze}, with the fragment and with
 * {@code true} in its place. A query with the fragment may be at most 20 % slower (plus 1 ms,
 * so that noise in queries of a few milliseconds does not fail the test; plus 6 ms for the
 * count over all issues, see {@link #FULL_SCAN_MARGIN_MS}), and the queries of one project or
 * one assignee must keep using an index.
 *
 * <p>Takes minutes, so it only runs with {@code ./mvnw verify -Pperformance} (scripts/ci-local.sh).
 */
@Tag("performance")
class IssueVisibilityPerformanceTest extends IntegrationTest {

    private static final int PROJECTS = 50;
    private static final int ISSUES = 100_000;
    private static final int RUNS = 9;
    /**
     * The check costs a fixed ~5 ms over all 100,000 issues, while the count itself takes 15 to
     * 65 ms depending on the machine and the plan Postgres picks: a fixed margin, not only 20 %.
     */
    private static final double FULL_SCAN_MARGIN_MS = 6.0;

    @Test
    void theVisibilityCheckDoesNotMakeIssueQueriesSlower() {
        ApiClient admin = setupAndLoginAdmin();
        for (int n = 1; n <= PROJECTS; n++) {
            createProject(admin, "PERF" + n, "Performance " + n);
        }
        long userId = createUser(admin, "worker", "worker-password-1");
        long groupId = ((Number) admin.post("/api/v1/admin/groups", """
                {"name": "Workers"}""").json("$.id")).longValue();
        admin.put("/api/v1/admin/groups/" + groupId + "/members/" + userId, null);
        long projectId = jdbc.queryForObject("select id from project where key = 'PERF25'", Long.class);

        // Every 100th issue restricted; every 20th assigned to the worker, some of them restricted.
        jdbc.update("""
                insert into issue (project_id, number, issue_type_id, status_id, summary, assignee_id,
                                   created_at, updated_at, restricted)
                select p.id, n / ? + 1,
                       (select id from issue_type where name = 'Task'),
                       (select id from status where name = 'Open'),
                       'Issue ' || n,
                       case when n % 20 = 0 then ? end,
                       now() - n * interval '1 minute', now() - n * interval '1 minute',
                       n % 100 = 7
                from generate_series(0, ? - 1) as n
                join project p on p.key = 'PERF' || (n % ? + 1)""", PROJECTS, userId, ISSUES, PROJECTS);
        jdbc.update("""
                insert into issue_viewer (issue_id, group_id)
                select id, ? from issue where restricted and id % 3 = 0""", groupId);
        jdbc.execute("analyze issue");
        jdbc.execute("analyze issue_viewer");
        assertThat(jdbc.queryForObject("select count(*) from issue where restricted", Long.class))
                .isEqualTo(ISSUES / 100);

        // Once per request: the restricted issues the worker sees. The worker sees no project's
        // restricted issues through the permission. Its time counts with every query below.
        String lookup = IssueVisibility.VIEWER_ISSUES.replace(":user", String.valueOf(userId))
                .replace(":groups", String.valueOf(groupId));
        List<Long> seen = jdbc.queryForList(lookup, Long.class);
        assertThat(seen).hasSizeGreaterThan(100);
        String visible = IssueVisibility.ISSUE_VISIBLE
                .replace(":visIssueIds", seen.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")))
                .replace(":visProjectIds", "-1");
        // As in the real search: only projects the user may browse.
        String browsable = org.buggywuggy.project.ProjectPermissionService.PROJECT_BROWSABLE
                .replace(":userId", String.valueOf(userId));
        List<Double> lookups = new ArrayList<>();
        for (int run = 0; run < RUNS; run++) {
            lookups.add(executionTime(lookup));
        }
        System.out.printf("ISSUE_VISIBLE lookup of %d visible restricted issues: %.2f ms%n", seen.size(),
                median(lookups));
        Map<String, String> queries = new LinkedHashMap<>();
        queries.put("issue list", """
                select i.id, i.summary from issue i join project p on p.id = i.project_id
                where BROWSABLE and i.project_id = %d and FRAGMENT
                order by i.updated_at desc, i.id desc limit 50""".formatted(projectId));
        queries.put("search with count", """
                select count(*) from issue i join project p on p.id = i.project_id
                where BROWSABLE and i.resolution_id is null and FRAGMENT""");
        queries.put("board", """
                select i.id from issue i
                where i.project_id = %d and FRAGMENT and i.resolution_id is null
                order by i.board_rank nulls last, i.id limit 2000""".formatted(projectId));
        queries.put("my issues", """
                select i.id from issue i
                join project p on p.id = i.project_id
                where BROWSABLE and i.assignee_id = %d and i.resolution_id is null and FRAGMENT
                order by i.updated_at desc, i.id desc limit 50""".formatted(userId));
        List<String> indexed = List.of("issue list", "board", "my issues");

        for (Map.Entry<String, String> query : queries.entrySet()) {
            String sql = query.getValue().replace("BROWSABLE", browsable);
            String with = sql.replace("FRAGMENT", visible);
            String without = sql.replace("FRAGMENT", "true");
            List<Double> withTimes = new ArrayList<>();
            List<Double> withoutTimes = new ArrayList<>();
            for (int run = 0; run < RUNS; run++) {
                withoutTimes.add(executionTime(without));
                withTimes.add(executionTime(with) + executionTime(lookup));
            }
            double slow = median(withTimes);
            double fast = median(withoutTimes);
            if (System.getenv("BW_PLANS") != null) {
                System.out.println("PLAN WITHOUT " + query.getKey() + "\n" + analyzed(without));
                System.out.println("PLAN WITH " + query.getKey() + "\n" + analyzed(with));
            }
            System.out.printf("ISSUE_VISIBLE %-18s without %8.2f ms, with %8.2f ms%n", query.getKey(), fast, slow);
            double margin = indexed.contains(query.getKey()) ? 1.0 : FULL_SCAN_MARGIN_MS;
            assertThat(slow).as("%s: %.2f ms with, %.2f ms without", query.getKey(), slow, fast)
                    .isLessThanOrEqualTo(fast * 1.2 + margin);
            if (indexed.contains(query.getKey())) {
                assertThat(plan(with)).as(query.getKey() + " uses an index").doesNotContain("Seq Scan on issue");
            }
        }
    }

    private double executionTime(String sql) {
        String json = jdbc.queryForObject("explain (analyze, timing off, format json) " + sql, String.class);
        int at = json.indexOf("\"Execution Time\": ") + "\"Execution Time\": ".length();
        return Double.parseDouble(json.substring(at, json.indexOf('\n', at)).replace(",", "").trim());
    }

    private String analyzed(String sql) {
        return String.join("\n", jdbc.queryForList("explain analyze " + sql, String.class));
    }

    private String plan(String sql) {
        return String.join("\n", jdbc.queryForList("explain " + sql, String.class));
    }

    private static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get(sorted.size() / 2);
    }
}
