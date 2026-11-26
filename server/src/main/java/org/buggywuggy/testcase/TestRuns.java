/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

import static org.buggywuggy.common.ApiException.badRequest;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.buggywuggy.issue.IssueType;
import org.buggywuggy.issue.IssueDtos.TestProgress;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The part of test runs that the issue module uses: creating a run with a copy of the steps
 * when an issue of type Test is created, the rules for type changes and moves, and the progress
 * shown in lists. Depends on nothing of the issue services, so {@code IssueService} can use it.
 */
@Component
public class TestRuns {

    /** The icon of the issue type Test (V103); also how the type is recognised. */
    public static final String TEST_ICON = "test";

    private final NamedParameterJdbcTemplate jdbc;

    public TestRuns(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public static boolean isTestType(IssueType type) {
        return type != null && TEST_ICON.equals(type.getIcon());
    }

    /**
     * Checks the test case of a new issue: required for type Test, refused for every other type.
     * The test case must be in the project and not archived.
     */
    public void validate(long projectId, IssueType type, Long testCaseId) {
        if (!isTestType(type)) {
            if (testCaseId != null) {
                throw badRequest("issue.test-case-not-allowed", type.getName());
            }
            return;
        }
        if (testCaseId == null) {
            throw badRequest("issue.test-case-required");
        }
        Boolean ok = jdbc.queryForObject("""
                select exists (select 1 from test_case where id = :id and project_id = :project
                               and not archived)""",
                new MapSqlParameterSource("id", testCaseId).addValue("project", projectId), Boolean.class);
        if (!Boolean.TRUE.equals(ok)) {
            throw badRequest("issue.test-case-invalid", testCaseId);
        }
    }

    /** Makes the issue a run of the test case, with a copy of its steps, all not run. */
    public void create(long issueId, long testCaseId) {
        MapSqlParameterSource params = new MapSqlParameterSource("issue", issueId).addValue("testCase", testCaseId);
        jdbc.update("""
                insert into issue_test_run (issue_id, test_case_id, test_case_name, auto_resolve)
                select :issue, id, name, auto_resolve from test_case where id = :testCase""", params);
        jdbc.update("""
                insert into issue_test_step (issue_id, position, action, expected_result)
                select :issue, position, action, expected_result from test_case_step
                where test_case_id = :testCase""", params);
    }

    public boolean isRun(long issueId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from issue_test_run where issue_id = :issue)",
                new MapSqlParameterSource("issue", issueId), Boolean.class));
    }

    /** After a move to another project: the run keeps its steps, but no longer points to the old test case. */
    public void moved(long issueId) {
        jdbc.update("update issue_test_run set test_case_id = null where issue_id = :issue",
                new MapSqlParameterSource("issue", issueId));
    }

    /** Progress of the runs among the issues, for lists and the board; issues that are no run are left out. */
    public Map<Long, TestProgress> progress(Collection<Long> issueIds) {
        Map<Long, TestProgress> result = new HashMap<>();
        if (issueIds.isEmpty()) {
            return result;
        }
        Map<Long, int[]> counts = new HashMap<>();
        Map<Long, String> outcomes = new HashMap<>();
        jdbc.query("""
                select r.issue_id, r.outcome, s.result, count(s.id) as n
                from issue_test_run r left join issue_test_step s on s.issue_id = r.issue_id
                where r.issue_id in (:ids)
                group by r.issue_id, r.outcome, s.result""",
                new MapSqlParameterSource("ids", issueIds), rs -> {
                    long id = rs.getLong("issue_id");
                    int[] c = counts.computeIfAbsent(id, k -> new int[3]);
                    String value = rs.getString("result");
                    int n = rs.getInt("n");
                    if (value != null) {
                        TestStepResult step = TestStepResult.valueOf(value);
                        c[1] += n;
                        if (step.isFinal()) {
                            c[0] += n;
                        }
                        if (step.failsRun()) {
                            c[2] += n;
                        }
                    }
                    outcomes.put(id, rs.getString("outcome"));
                });
        counts.forEach((id, c) -> result.put(id, new TestProgress(c[0], c[1], c[2], outcomes.get(id))));
        return result;
    }
}
