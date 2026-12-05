/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import jakarta.validation.Valid;
import java.time.LocalDate;
import org.buggywuggy.issue.IssueService;
import org.buggywuggy.report.IssueReports.IssueListReportRequest;
import org.buggywuggy.report.ProjectReports.Per;
import org.buggywuggy.report.ReportRenderer.ReportFormat;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reports as PDF or ODT (docs/plan-reports.md). Every report contains only what its user may
 * see on the screens; {@code pdfa} makes a PDF/A-2b for archiving.
 */
@RestController
public class ReportController {

    /** The limits, so the web can disable an export that would be refused. */
    public record ReportLimits(int maxIssues, int maxTimeEntries) {
    }

    private final ReportRenderer renderer;
    private final TestReports tests;
    private final IssueReports issueReports;
    private final ProjectReports projectReports;
    private final IssueService issues;
    private final int maxTimeEntries;

    public ReportController(ReportRenderer renderer, TestReports tests, IssueReports issueReports,
            ProjectReports projectReports, IssueService issues,
            @Value("${buggywuggy.reports.max-time-entries:20000}") int maxTimeEntries) {
        this.renderer = renderer;
        this.tests = tests;
        this.issueReports = issueReports;
        this.projectReports = projectReports;
        this.issues = issues;
        this.maxTimeEntries = maxTimeEntries;
    }

    @GetMapping("/api/v1/reports/limits")
    public ReportLimits limits() {
        return new ReportLimits(issueReports.maxIssues(), maxTimeEntries);
    }

    /** The blank test script of a test case, to fill in on paper. */
    @GetMapping("/api/v1/projects/{projectKey}/test-cases/{id}/report")
    public ResponseEntity<byte[]> testScript(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id, @RequestParam ReportFormat format,
            @RequestParam(defaultValue = "false") boolean pdfa) {
        ReportContext c = renderer.context(user);
        ReportDocument document = tests.script(c, projectKey, id);
        return renderer.response(document, c, document.scope().getFirst(), format, pdfa);
    }

    /**
     * An issue: {@code kind=test} the report of its test run, {@code issue} the issue with its
     * comments (and {@code history}); without kind the test report for a test run.
     */
    @GetMapping("/api/v1/issues/{idOrKey}/report")
    public ResponseEntity<byte[]> issue(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String idOrKey, @RequestParam ReportFormat format,
            @RequestParam(required = false) String kind, @RequestParam(defaultValue = "false") boolean history,
            @RequestParam(defaultValue = "false") boolean pdfa) {
        ReportContext c = renderer.context(user);
        boolean test = kind == null ? issues.get(user, idOrKey).testRun() : "test".equals(kind);
        ReportDocument document = test ? tests.run(c, idOrKey) : issueReports.issue(c, idOrKey, history);
        return renderer.response(document, c, document.scope().getFirst(), format, pdfa);
    }

    /** The test runs of a project, optionally of one fix version or one process. */
    @GetMapping("/api/v1/projects/{projectKey}/reports/tests")
    public ResponseEntity<byte[]> testOverview(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @RequestParam ReportFormat format,
            @RequestParam(required = false) Long version, @RequestParam(required = false) String process,
            @RequestParam(defaultValue = "false") boolean pdfa) {
        ReportContext c = renderer.context(user);
        ReportDocument document = tests.overview(c, projectKey, version, process);
        return renderer.response(document, c, document.scope().getFirst(), format, pdfa);
    }

    /** The issues of a search, as in the Issues list. A POST: the query is the body, as for the search. */
    @PostMapping("/api/v1/issues/search/report")
    public ResponseEntity<byte[]> issueList(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @RequestParam ReportFormat format, @RequestParam(defaultValue = "false") boolean pdfa,
            @Valid @RequestBody IssueListReportRequest request) {
        ReportContext c = renderer.context(user);
        ReportDocument document = issueReports.list(c, request);
        return renderer.response(document, c, "", format, pdfa);
    }

    /** The time booked in a project in a period; {@code costs} only for budget managers. */
    @GetMapping("/api/v1/projects/{projectKey}/reports/time")
    public ResponseEntity<byte[]> time(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @RequestParam ReportFormat format,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "user", required = false) Long person,
            @RequestParam(defaultValue = "WEEK") Per per, @RequestParam(defaultValue = "false") boolean costs,
            @RequestParam(defaultValue = "false") boolean pdfa) {
        ReportContext c = renderer.context(user);
        ReportDocument document = projectReports.time(c, projectKey, from, to, person, per, costs);
        return renderer.response(document, c, document.scope().getFirst(), format, pdfa);
    }

    /** The release notes of a version; {@code public}: only issues everyone in the project may see. */
    @GetMapping("/api/v1/projects/{projectKey}/versions/{versionId}/release-notes")
    public ResponseEntity<byte[]> releaseNotes(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long versionId, @RequestParam ReportFormat format,
            @RequestParam(name = "public", defaultValue = "true") boolean onlyPublic,
            @RequestParam(defaultValue = "false") boolean descriptions,
            @RequestParam(defaultValue = "false") boolean pdfa) {
        ReportContext c = renderer.context(user);
        ReportDocument document = projectReports.releaseNotes(c, projectKey, versionId, onlyPublic, descriptions);
        return renderer.response(document, c, document.scope().getFirst(), format, pdfa);
    }
}
