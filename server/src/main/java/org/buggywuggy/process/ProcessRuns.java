/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;

import java.sql.Timestamp;
import java.util.List;
import java.util.Set;
import org.buggywuggy.issue.IssueDtos.ProcessInfo;
import org.buggywuggy.issue.IssueDtos.ProcessWaitingRef;
import org.buggywuggy.issue.IssueType;
import org.buggywuggy.issue.IssueVisibility;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermission;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The part of processes (docs/plan-processes.md) that the issue module uses: the rules for new
 * issues of type Process, type and parent changes and transitions, and what the issue page shows
 * about the process. Depends on nothing of the issue services, so they can use it; the run engine
 * ({@link ProcessEngine}) uses them.
 */
@Component
public class ProcessRuns {

    /** The icon of the issue type Process (V104); also how the type is recognised. */
    public static final String PROCESS_ICON = "process";

    /**
     * SQL condition: issue {@code i} is not a waiting process step. Lists and the board leave
     * waiting steps out unless a search asks for them.
     */
    public static final String NOT_WAITING =
            "not exists (select 1 from process_step ps where ps.issue_id = i.id and ps.state = 'WAITING')";

    private final NamedParameterJdbcTemplate jdbc;
    private final IssueVisibility visibility;

    public ProcessRuns(NamedParameterJdbcTemplate jdbc, IssueVisibility visibility) {
        this.jdbc = jdbc;
        this.visibility = visibility;
    }

    public static boolean isProcessType(IssueType type) {
        return type != null && PROCESS_ICON.equals(type.getIcon());
    }

    /**
     * Checks the process definition of a new issue: required for type Process, refused for every
     * other type. It must be in the project and not archived.
     */
    public void validate(long projectId, IssueType type, Long definitionId) {
        if (!isProcessType(type)) {
            if (definitionId != null) {
                throw badRequest("issue.process-not-allowed", type.getName());
            }
            return;
        }
        if (definitionId == null) {
            throw badRequest("issue.process-required");
        }
        Boolean ok = jdbc.queryForObject("""
                select exists (select 1 from process_definition where id = :id and project_id = :project
                               and not archived)""",
                new MapSqlParameterSource("id", definitionId).addValue("project", projectId), Boolean.class);
        if (!Boolean.TRUE.equals(ok)) {
            throw badRequest("issue.process-invalid", definitionId);
        }
    }

    /** Whether the issue is a process run or one of its steps: their type and parent stay. */
    public boolean isPart(long issueId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from process_run where issue_id = :id)
                    or exists (select 1 from process_step where issue_id = :id)""",
                new MapSqlParameterSource("id", issueId), Boolean.class));
    }

    /** Whether the issue is a step of a process run: it stays a sub-task of its run. */
    public boolean isStep(long issueId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from process_step where issue_id = :id)",
                new MapSqlParameterSource("id", issueId), Boolean.class));
    }

    /**
     * Refuses a transition of a step that may not be worked on: it waits for other steps, the
     * process skipped or finished it, it was rejected (only the initiator reopens it), or the
     * process was stopped. Other issues are not affected.
     */
    public void requireTransitionable(long issueId) {
        List<String[]> rows = jdbc.query("""
                select ps.state, ps.escalation, r.state from process_step ps
                join process_run r on r.issue_id = ps.run_issue_id where ps.issue_id = :id""",
                new MapSqlParameterSource("id", issueId),
                (rs, n) -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)});
        if (rows.isEmpty()) {
            return;
        }
        String[] row = rows.getFirst();
        StepState state = StepState.valueOf(row[0]);
        RunState run = RunState.valueOf(row[2]);
        if (state == StepState.WAITING) {
            throw conflict("process.step-waiting");
        }
        if (run == RunState.STOPPED || run == RunState.COMPLETED || state == StepState.DONE
                || state == StepState.SKIPPED) {
            throw conflict("process.step-finished");
        }
        if (state == StepState.ESCALATED && Escalation.REJECTED.name().equals(row[1])) {
            throw conflict("process.step-rejected");
        }
    }

    /**
     * What the issue page shows of the process: for a run its name and state, for a step also
     * its own state and the steps it waits for (hidden ones without key and summary). Null for
     * other issues.
     */
    public ProcessInfo info(long issueId, ProjectAccess access) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", issueId);
        List<ProcessInfo> run = jdbc.query("""
                select r.definition_name, r.state, r.initiator_id, coalesce(u.active, false) as initiator_active,
                       p.key || '-' || i.number as run_key
                from process_run r join issue i on i.id = r.issue_id join project p on p.id = i.project_id
                left join user_account u on u.id = r.initiator_id
                where r.issue_id = :id""", params, (rs, n) -> new ProcessInfo(rs.getString("run_key"),
                rs.getString("definition_name"), rs.getString("state"), true, null, null, null, List.of(),
                mayManage(access, rs.getObject("initiator_id", Long.class), rs.getBoolean("initiator_active"))));
        if (!run.isEmpty()) {
            return run.getFirst();
        }
        record Step(String runKey, String name, String runState, String state, String escalation, Timestamp due,
                Long initiator, boolean initiatorActive) {
        }
        List<Step> step = jdbc.query("""
                select p.key || '-' || ri.number as run_key, r.definition_name, r.state as run_state, ps.state,
                       ps.escalation, ps.due_at, r.initiator_id, coalesce(u.active, false) as initiator_active
                from process_step ps join process_run r on r.issue_id = ps.run_issue_id
                join issue ri on ri.id = r.issue_id join project p on p.id = ri.project_id
                left join user_account u on u.id = r.initiator_id
                where ps.issue_id = :id""", params, (rs, n) -> new Step(rs.getString("run_key"),
                rs.getString("definition_name"), rs.getString("run_state"), rs.getString("state"),
                rs.getString("escalation"), rs.getTimestamp("due_at"), rs.getObject("initiator_id", Long.class),
                rs.getBoolean("initiator_active")));
        if (step.isEmpty()) {
            return null;
        }
        Step s = step.getFirst();
        record Dep(long id, int position, String key, String summary, boolean restricted) {
        }
        List<Dep> deps = jdbc.query("""
                select d.depends_on_issue_id, dep.position, p.key || '-' || i.number as key, i.summary, i.restricted
                from process_step_dependency d join process_step dep on dep.issue_id = d.depends_on_issue_id
                join issue i on i.id = dep.issue_id join project p on p.id = i.project_id
                where d.step_issue_id = :id and dep.state not in ('DONE', 'SKIPPED')
                order by dep.position""", params, (rs, n) -> new Dep(rs.getLong(1), rs.getInt(2), rs.getString(3),
                rs.getString(4), rs.getBoolean(5)));
        boolean viewRestricted = access.has(ProjectPermission.VIEW_RESTRICTED_ISSUES);
        Set<Long> visible = viewRestricted ? Set.of()
                : visibility.visibleIds(access.user(), deps.stream().filter(Dep::restricted).map(Dep::id).toList());
        List<ProcessWaitingRef> waiting = deps.stream().map(d -> !d.restricted() || viewRestricted
                        || visible.contains(d.id())
                ? new ProcessWaitingRef(d.position(), d.key(), d.summary())
                : new ProcessWaitingRef(d.position(), null, null)).toList();
        return new ProcessInfo(s.runKey(), s.name(), s.runState(), false, s.state(), s.escalation(),
                s.due() == null ? null : s.due().toInstant(), waiting,
                mayManage(access, s.initiator(), s.initiatorActive()));
    }

    /**
     * Only the initiator changes a running process; when the initiator is deactivated, the
     * project administrators take over.
     */
    static boolean mayManage(ProjectAccess access, Long initiatorId, boolean initiatorActive) {
        if (access.project().isArchived()) {
            return false;
        }
        if (initiatorId != null && initiatorActive) {
            return initiatorId == access.user().id();
        }
        return access.has(ProjectPermission.ADMINISTER_PROJECT);
    }
}
