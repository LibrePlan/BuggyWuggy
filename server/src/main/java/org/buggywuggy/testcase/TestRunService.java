/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.forbidden;
import static org.buggywuggy.common.ApiException.notFound;

import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.buggywuggy.issue.Issue;
import org.buggywuggy.issue.IssueDtos.TransitionRequest;
import org.buggywuggy.issue.IssueDtos.TransitionResponse;
import org.buggywuggy.issue.IssueHistory;
import org.buggywuggy.issue.IssueHistory.Changes;
import org.buggywuggy.issue.IssueService;
import org.buggywuggy.issue.IssueService.IssueAccess;
import org.buggywuggy.issue.IssueWorkflowService;
import org.buggywuggy.issue.Resolution;
import org.buggywuggy.issue.ResolutionRepository;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.testcase.TestCaseDtos.Outcome;
import org.buggywuggy.testcase.TestCaseDtos.SetStepResultRequest;
import org.buggywuggy.testcase.TestCaseDtos.TestRunResponse;
import org.buggywuggy.testcase.TestCaseDtos.TestRunStep;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The steps of a test run and their results (docs/plan-test-runs.md, "Recording results" and
 * "Complete"). Results may be set by the assignee, the reporter and holders of EDIT_ISSUE. The
 * run row is locked while a result changes, so two people finishing the last two steps at the
 * same moment still get one outcome, recorded once.
 */
@Service
@Transactional
public class TestRunService {

    private static final int STEP_TEXT = 80;

    private final IssueService issues;
    private final IssueWorkflowService workflow;
    private final ResolutionRepository resolutions;
    private final IssueHistory history;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;
    private final EntityManager entities;
    private final ApplicationEventPublisher publisher;

    public TestRunService(IssueService issues, IssueWorkflowService workflow, ResolutionRepository resolutions,
            IssueHistory history, NamedParameterJdbcTemplate jdbc, Clock clock, EntityManager entities,
            ApplicationEventPublisher publisher) {
        this.publisher = publisher;
        this.entities = entities;
        this.issues = issues;
        this.workflow = workflow;
        this.resolutions = resolutions;
        this.history = history;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    private record Run(Long testCaseId, String testCaseName, boolean autoResolve, Outcome outcome,
            Instant completedAt) {
    }

    @Transactional(readOnly = true)
    public TestRunResponse get(BuggyWuggyPrincipal user, String idOrKey) {
        IssueAccess access = issues.access(user, idOrKey);
        Run run = run(access.issue().getId(), false);
        return response(access, run);
    }

    public TestRunResponse setResult(BuggyWuggyPrincipal user, String idOrKey, long stepId,
            SetStepResultRequest request) {
        IssueAccess access = issues.access(user, idOrKey);
        long issueId = access.issue().getId();
        Run run = run(issueId, true);
        // Loaded before the lock: someone else may have changed it while this one waited.
        entities.refresh(access.issue());
        if (access.project().project().isArchived()) {
            throw conflict("project.archived", access.project().project().getProjectKey());
        }
        if (!mayRecord(access)) {
            throw forbidden("test-run.record-permission");
        }
        TestStepResult result;
        try {
            result = TestStepResult.valueOf(request.result().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw badRequest("test-run.result-invalid", request.result());
        }
        MapSqlParameterSource params = new MapSqlParameterSource("issue", issueId).addValue("step", stepId);
        TestRunStep step = jdbc.query("""
                select * from issue_test_step where id = :step and issue_id = :issue""", params,
                (rs, n) -> new TestRunStep(rs.getLong("id"), rs.getInt("position"), rs.getString("action"),
                        rs.getString("expected_result"), rs.getString("result"), rs.getString("note"), null, null))
                .stream().findFirst().orElseThrow(() -> notFound("test-run.step-not-found", stepId));

        String note = result == TestStepResult.NOT_RUN ? null : TestCaseService.blankToNull(request.note());
        if (step.result().equals(result.name()) && Objects.equals(step.note(), note)) {
            return response(access, run);
        }
        Instant now = clock.instant();
        boolean cleared = result == TestStepResult.NOT_RUN;
        jdbc.update("""
                update issue_test_step set result = :result, note = :note, result_by = :by, result_at = :at
                where id = :step""", params.addValue("result", result.name()).addValue("note", note)
                .addValue("by", cleared ? null : user.id())
                .addValue("at", cleared ? null : Timestamp.from(now)));

        Changes changes = new Changes();
        String label = "%d \"%s\"".formatted(step.position(), shorten(step.action()));
        changes.record(IssueHistory.Fields.TEST_STEP, step.result(), label + ": " + text(step.result(), step.note()),
                result.name(), label + ": " + text(result.name(), note));

        // Complete when no step has a result that is not final.
        List<TestStepResult> results = jdbc.queryForList(
                "select result from issue_test_step where issue_id = :issue", params, String.class)
                .stream().map(TestStepResult::valueOf).toList();
        long failed = results.stream().filter(TestStepResult::failsRun).count();
        Outcome outcome = TestStepResult.outcome(results);
        boolean completedNow = false;
        if (outcome != run.outcome()) {
            jdbc.update("update issue_test_run set outcome = :outcome, completed_at = :at where issue_id = :issue",
                    params.addValue("outcome", outcome == null ? null : outcome.name())
                            .addValue("at", outcome == null ? null : Timestamp.from(now)));
            changes.record(IssueHistory.Fields.TEST_RUN, run.outcome() == null ? null : run.outcome().name(),
                    run.outcome() == null ? null : outcomeText(run.outcome(), results.size(), failed),
                    outcome == null ? null : outcome.name(),
                    outcome == null ? "not complete" : outcomeText(outcome, results.size(), failed));
            completedNow = outcome == Outcome.PASSED;
        }
        Issue issue = access.issue();
        issue.setUpdatedAt(now);
        history.save(issueId, user.id(), now, changes);

        if (outcome != run.outcome() && outcome != null) {
            publisher.publishEvent(new TestRunCompleted(issueId, outcome == Outcome.PASSED, user.id()));
        }
        if (completedNow && run.autoResolve()) {
            autoResolve(user, access);
        }
        return response(issues.access(user, String.valueOf(issueId)), run(issueId, false));
    }

    /**
     * A passed run with auto-resolve: through a transition to a Done status, with resolution
     * Done, when the user may transition the issue and such a transition exists.
     */
    private void autoResolve(BuggyWuggyPrincipal user, IssueAccess access) {
        if (!access.project().has(ProjectPermission.TRANSITION_ISSUE)
                || access.issue().getResolution() != null) {
            return;
        }
        String key = String.valueOf(access.issue().getId());
        TransitionResponse transition = workflow.available(user, key).stream()
                .filter(TransitionResponse::setsResolution).findFirst().orElse(null);
        if (transition == null) {
            return;
        }
        Long done = resolutions.findAllOrdered().stream()
                .filter(r -> r.isSelectable() && "done".equalsIgnoreCase(r.getName()))
                .map(Resolution::getId).findFirst().orElse(null);
        workflow.transition(user, key, new TransitionRequest(transition.id(), done, null));
    }

    private boolean mayRecord(IssueAccess access) {
        Issue issue = access.issue();
        long me = access.project().user().id();
        return access.project().has(ProjectPermission.EDIT_ISSUE)
                || (issue.getAssignee() != null && issue.getAssignee().getId() == me)
                || (issue.getReporter() != null && issue.getReporter().getId() == me);
    }

    private Run run(long issueId, boolean lock) {
        return jdbc.query("select * from issue_test_run where issue_id = :issue" + (lock ? " for update" : ""),
                new MapSqlParameterSource("issue", issueId),
                (rs, n) -> new Run(rs.getObject("test_case_id") == null ? null : rs.getLong("test_case_id"),
                        rs.getString("test_case_name"), rs.getBoolean("auto_resolve"),
                        TestCaseService.outcome(rs.getString("outcome")), TestCaseService.instant(rs, "completed_at")))
                .stream().findFirst().orElseThrow(() -> notFound("test-run.not-found"));
    }

    private TestRunResponse response(IssueAccess access, Run run) {
        List<TestRunStep> steps = jdbc.query("""
                select s.*, u.username, u.display_name from issue_test_step s
                left join user_account u on u.id = s.result_by
                where s.issue_id = :issue order by s.position""",
                new MapSqlParameterSource("issue", access.issue().getId()),
                (rs, n) -> new TestRunStep(rs.getLong("id"), rs.getInt("position"), rs.getString("action"),
                        rs.getString("expected_result"), rs.getString("result"), rs.getString("note"),
                        rs.getObject("result_by") == null ? null : new UserRef(rs.getLong("result_by"),
                                rs.getString("username"), rs.getString("display_name")),
                        TestCaseService.instant(rs, "result_at")));
        boolean canRecord = !access.project().project().isArchived() && mayRecord(access);
        return new TestRunResponse(run.testCaseId(), run.testCaseName(), run.autoResolve(), run.outcome(),
                run.completedAt(), canRecord, steps);
    }

    private static String text(String result, String note) {
        String name = result.toLowerCase(Locale.ROOT).replace('_', ' ');
        return note == null ? name : name + " (" + shorten(note) + ")";
    }

    private static String outcomeText(Outcome outcome, int steps, long failed) {
        return outcome == Outcome.PASSED ? "passed (%d of %d steps passed)".formatted(steps, steps)
                : "failed (%d of %d steps failed)".formatted(failed, steps);
    }

    private static String shorten(String text) {
        String line = text.strip().replaceAll("\\s+", " ");
        return line.length() <= STEP_TEXT ? line : line.substring(0, STEP_TEXT - 1) + "…";
    }
}
