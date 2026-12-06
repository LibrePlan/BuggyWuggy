/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import static org.buggywuggy.report.ReportDocument.cell;
import static org.buggywuggy.report.ReportDocument.widths;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.issue.IssueDtos.IssueResponse;
import org.buggywuggy.issue.IssueService;
import org.buggywuggy.issue.IssueVisibility;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.report.ReportDocument.Box;
import org.buggywuggy.report.ReportDocument.Cell;
import org.buggywuggy.report.ReportDocument.Text;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseResponse;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseStep;
import org.buggywuggy.testcase.TestCaseDtos.TestRunResponse;
import org.buggywuggy.testcase.TestCaseDtos.TestRunStep;
import org.buggywuggy.testcase.TestCaseService;
import org.buggywuggy.testcase.TestRunService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The reports about tests (docs/plan-reports.md): the blank test script of a test case to fill
 * in on paper, the filled-in report of a test run, and the overview of the runs of a project.
 * They read through the services of the screens, so rights and visibility are the same.
 */
@Service
@Transactional(readOnly = true)
public class TestReports {

    private final TestCaseService testCases;
    private final TestRunService testRuns;
    private final IssueService issues;
    private final ProjectService projects;
    private final IssueVisibility visibility;
    private final IssueImages images;
    private final NamedParameterJdbcTemplate jdbc;

    public TestReports(TestCaseService testCases, TestRunService testRuns, IssueService issues, ProjectService projects,
            IssueVisibility visibility, IssueImages images, NamedParameterJdbcTemplate jdbc) {
        this.testCases = testCases;
        this.testRuns = testRuns;
        this.issues = issues;
        this.projects = projects;
        this.visibility = visibility;
        this.images = images;
        this.jdbc = jdbc;
    }

    /** 1. The test script: the steps with empty boxes and room for notes, to fill in on paper. */
    public ReportDocument script(ReportContext c, String projectKey, long testCaseId) {
        ProjectAccess access = projects.access(c.user(), projectKey);
        TestCaseResponse testCase = testCases.get(c.user(), projectKey, testCaseId);
        MarkdownToReport markdown = new MarkdownToReport(c.baseUrl(), src -> java.util.Optional.empty());
        ReportDocument document = new ReportDocument(c.t("report.script.title", testCase.name()))
                .fileName(access.project().getProjectKey() + "-test-" + ReportRenderer.filePart(testCase.name()) + "-" + c.today())
                .scope(project(access))
                .scope(c.t("report.script.scope", testCase.steps().size()));
        document.add(ReportDocument.fields(List.<String[]>of(
                new String[] {c.t("report.tester"), ""},
                new String[] {c.t("report.date"), ""},
                new String[] {c.t("report.environment"), ""}), 8));
        if (testCase.description() != null && !testCase.description().isBlank()) {
            document.heading(2, c.t("report.description"));
            document.addAll(markdown.blocks(testCase.description()));
        }
        document.heading(2, c.t("report.steps"));
        List<List<Cell>> rows = new ArrayList<>();
        int number = 0;
        for (TestCaseStep step : testCase.steps()) {
            rows.add(List.of(cell(String.valueOf(++number)), cell(markdown.blocks(step.action())),
                    cell(markdown.blocks(step.expectedResult())), resultBoxes(c), cell("")));
        }
        document.add(ReportDocument.table(widths(2, 14, 12, 9, 13), List.of("#", c.t("report.action"),
                c.t("report.expected"), c.t("report.result"), c.t("report.notesColumn")), rows, 14));
        document.heading(2, c.t("report.outcome"));
        document.paragraph(new Box(false), Text.plain(c.t("report.passed") + "    "), new Box(false),
                Text.plain(c.t("report.failed")));
        document.add(ReportDocument.fields(List.<String[]>of(new String[] {c.t("report.signature"), ""}), 14));
        return document;
    }

    private static Cell resultBoxes(ReportContext c) {
        return cell(List.of(ReportDocument.para(new Box(false), Text.plain(c.t("report.passed"))),
                ReportDocument.para(new Box(false), Text.plain(c.t("report.failed")))));
    }

    /** 2. The report of a test run: every step with its result, note, by whom and when. */
    public ReportDocument run(ReportContext c, String issueKey) {
        IssueResponse issue = issues.get(c.user(), issueKey);
        if (!issue.testRun()) {
            throw ApiException.badRequest("report.not-a-test-run", issue.key());
        }
        TestRunResponse run = testRuns.get(c.user(), issueKey);
        MarkdownToReport markdown = images.markdown(c, issue.key());
        ReportDocument document = new ReportDocument(c.t("report.run.title", issue.key(), issue.summary()))
                .fileName(issue.key() + "-test-report-" + c.today())
                .scope(issue.project().name() + " (" + issue.project().key() + ")")
                .scope(c.t("report.run.testCase", run.testCaseName()));
        document.add(ReportDocument.fields(List.<String[]>of(
                new String[] {c.t("report.outcome"), outcome(c, run.outcome() == null ? null : run.outcome().name())
                        + (run.completedAt() == null ? "" : " · " + c.dateTime(run.completedAt()))},
                new String[] {c.t("report.status"), issue.status().name()},
                new String[] {c.t("report.assignee"), issue.assignee() == null ? "" : issue.assignee().displayName()},
                new String[] {c.t("report.reporter"), issue.reporter() == null ? "" : issue.reporter().displayName()},
                new String[] {c.t("report.created"), c.dateTime(issue.createdAt())}), 0));
        Map<String, Integer> counts = new LinkedHashMap<>();
        List<List<Cell>> rows = new ArrayList<>();
        for (TestRunStep step : run.steps()) {
            counts.merge(step.result(), 1, Integer::sum);
            String by = step.resultBy() == null ? "" : step.resultBy().displayName()
                    // Date and time on lines of their own: a narrow column breaks the time apart.
                    + (step.resultAt() == null ? "" : "\n" + c.date(step.resultAt()) + "\n" + c.time(step.resultAt()));
            rows.add(List.of(cell(String.valueOf(step.position())), cell(markdown.blocks(step.action())),
                    cell(markdown.blocks(step.expectedResult())),
                    cell(Text.bold(stepResult(c, step.result()))), cell(markdown.blocks(step.note())),
                    cell(by.lines().map(l -> (ReportDocument.Block) ReportDocument.para(Text.plain(l))).toList())));
        }
        document.small(c.t("report.run.counts", counts.getOrDefault("PASSED", 0), counts.getOrDefault("FAILED", 0),
                counts.getOrDefault("NOT_RUN", 0)));
        document.heading(2, c.t("report.steps"));
        document.add(ReportDocument.table(widths(2, 11, 10, 6, 9, 9), List.of("#", c.t("report.action"),
                c.t("report.expected"), c.t("report.result"), c.t("report.note"), c.t("report.by")), rows, 0));
        if (issue.description() != null && !issue.description().isBlank()) {
            document.heading(2, c.t("report.description"));
            document.addAll(markdown.blocks(issue.description()));
        }
        return document;
    }

    /** One run in the overview. */
    record RunRow(long issueId, String key, String summary, String testCase, String assignee, String outcome,
            Instant completedAt, String version) {
    }

    /**
     * 3. All test runs of a project the user may see, optionally of one fix version or one
     * process (the sub-tasks of a process issue), with totals and the last outcome per test case.
     */
    public ReportDocument overview(ReportContext c, String projectKey, Long versionId, String processKey) {
        ProjectAccess access = projects.access(c.user(), projectKey);
        long projectId = access.projectId();
        MapSqlParameterSource params = new MapSqlParameterSource("project", projectId);
        visibility.bind(c.user(), params);
        StringBuilder where = new StringBuilder("i.project_id = :project and " + IssueVisibility.ISSUE_VISIBLE);
        ReportDocument document = new ReportDocument(c.t("report.overview.title"))
                .scope(project(access));
        String filePart = access.project().getProjectKey() + "-tests";
        if (versionId != null) {
            String version = jdbc.query("select name from project_version where id = :id and project_id = :project",
                    params.addValue("version", versionId).addValue("id", versionId),
                    rs -> rs.next() ? rs.getString(1) : null);
            if (version == null) {
                throw ApiException.notFound("report.version-not-found", versionId);
            }
            where.append(" and exists (select 1 from issue_version v where v.issue_id = i.id and v.kind = 'FIX'"
                    + " and v.version_id = :version)");
            document.scope(c.t("report.overview.version", version));
            filePart += "-" + ReportRenderer.filePart(version);
        }
        if (processKey != null && !processKey.isBlank()) {
            IssueResponse process = issues.get(c.user(), processKey);
            if (process.project().id() != projectId) {
                throw ApiException.badRequest("report.process-other-project", process.key());
            }
            where.append(" and (i.parent_id = :process or i.id = :process)");
            params.addValue("process", process.id());
            document.scope(c.t("report.overview.process", process.key(), process.summary()));
            filePart += "-" + process.key();
        }
        List<RunRow> runs = jdbc.query("""
                select i.id, p.key || '-' || i.number as key, i.summary, r.test_case_name, u.display_name, r.outcome,
                       r.completed_at
                from issue i
                join project p on p.id = i.project_id
                join issue_test_run r on r.issue_id = i.id
                left join user_account u on u.id = i.assignee_id
                where %s
                order by r.test_case_name, i.number""".formatted(where), params, (rs, n) -> {
                    Timestamp completed = rs.getTimestamp("completed_at");
                    return new RunRow(rs.getLong("id"), rs.getString("key"), rs.getString("summary"),
                            rs.getString("test_case_name"), rs.getString("display_name"), rs.getString("outcome"),
                            completed == null ? null : completed.toInstant(), null);
                });
        document.fileName(filePart + "-" + c.today());
        long passed = runs.stream().filter(r -> "PASSED".equals(r.outcome())).count();
        long failed = runs.stream().filter(r -> "FAILED".equals(r.outcome())).count();
        document.add(ReportDocument.table(widths(1, 1, 1, 1), List.of(c.t("report.overview.runs"),
                c.t("report.passed"), c.t("report.failed"), c.t("report.overview.incomplete")),
                List.of(List.of(cell(String.valueOf(runs.size())), cell(String.valueOf(passed)),
                        cell(String.valueOf(failed)), cell(String.valueOf(runs.size() - passed - failed)))), 0));
        if (runs.isEmpty()) {
            document.paragraph(Text.italic(c.t("report.overview.none")));
            return document;
        }
        // The last outcome per test case: the run completed last.
        Map<String, RunRow> last = new LinkedHashMap<>();
        for (RunRow run : runs) {
            RunRow before = last.get(run.testCase());
            if (before == null || (run.completedAt() != null
                    && (before.completedAt() == null || run.completedAt().isAfter(before.completedAt())))) {
                last.put(run.testCase(), run);
            }
        }
        document.heading(2, c.t("report.overview.perTestCase"));
        document.add(ReportDocument.table(widths(8, 3, 4, 3), List.of(c.t("report.overview.testCase"),
                c.t("report.overview.lastOutcome"), c.t("report.overview.completed"), c.t("report.overview.run")),
                last.values().stream().map(r -> List.of(cell(r.testCase()), cell(Text.bold(outcome(c, r.outcome()))),
                        cell(c.dateTime(r.completedAt())), cell(r.key()))).toList(), 0));
        document.heading(2, c.t("report.overview.allRuns"));
        document.add(ReportDocument.table(widths(3, 8, 6, 4, 3, 4), List.of(c.t("report.issue"),
                c.t("report.summary"), c.t("report.overview.testCase"), c.t("report.assignee"),
                c.t("report.outcome"), c.t("report.overview.completed")),
                runs.stream().map(r -> List.of(cell(r.key()), cell(r.summary()), cell(r.testCase()),
                        cell(r.assignee() == null ? "" : r.assignee()), cell(outcome(c, r.outcome())),
                        cell(c.dateTime(r.completedAt())))).toList(), 0));
        return document;
    }

    static String project(ProjectAccess access) {
        return access.project().getName() + " (" + access.project().getProjectKey() + ")";
    }

    static String outcome(ReportContext c, String outcome) {
        return outcome == null ? c.t("report.overview.incomplete") : stepResult(c, outcome);
    }

    static String stepResult(ReportContext c, String result) {
        return c.t("report.step." + result);
    }
}
