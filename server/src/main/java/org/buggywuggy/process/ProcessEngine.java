/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.forbidden;
import static org.buggywuggy.common.ApiException.notFound;

import jakarta.persistence.EntityManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.buggywuggy.issue.Issue;
import org.buggywuggy.issue.IssueDtos.CreateIssueRequest;
import org.buggywuggy.issue.IssueDtos.IssueResponse;
import org.buggywuggy.issue.IssueDtos.ProcessAssigneeRequest;
import org.buggywuggy.issue.IssueDtos.StatusRef;
import org.buggywuggy.issue.IssueHistory;
import org.buggywuggy.issue.IssueHistory.Changes;
import org.buggywuggy.issue.IssueHistory.Fields;
import org.buggywuggy.issue.IssueRepository;
import org.buggywuggy.issue.IssueService;
import org.buggywuggy.issue.IssueService.IssueAccess;
import org.buggywuggy.issue.IssueVisibility;
import org.buggywuggy.issue.IssueWorkflowService;
import org.buggywuggy.issue.IssueWorkflowService.IssueTransitioned;
import org.buggywuggy.issue.Resolution;
import org.buggywuggy.issue.ResolutionRepository;
import org.buggywuggy.issue.Status;
import org.buggywuggy.notification.IssueEvents;
import org.buggywuggy.notification.IssueEvents.ProcessEvent;
import org.buggywuggy.process.ProcessDtos.AddStepRequest;
import org.buggywuggy.process.ProcessDtos.DeadlineRequest;
import org.buggywuggy.process.ProcessDtos.ProcessStepView;
import org.buggywuggy.process.ProcessDtos.ProcessView;
import org.buggywuggy.process.ProcessDtos.RoleRef;
import org.buggywuggy.process.ProcessDtos.ReassignRequest;
import org.buggywuggy.process.ProcessDtos.SkipRequest;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectPermissionService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.testcase.TestRunCompleted;
import org.buggywuggy.testcase.TestRuns;
import org.buggywuggy.user.UserAccount;
import org.buggywuggy.user.UserAccountRepository;
import org.buggywuggy.user.UserDtos.GroupRef;
import org.buggywuggy.user.UserDtos.UserRef;
import org.buggywuggy.user.UserGroup;
import org.buggywuggy.user.UserGroupRepository;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs of processes (docs/plan-processes.md): starting a run from a definition, activating
 * steps when the steps they wait for are done, done and rejection, escalation to the initiator,
 * the initiator's actions, completion with auto-resolve, and the deadlines.
 *
 * <p>Everything that changes a run first locks its row ({@code process_run ... for update}), in
 * the transaction of the change that causes it, so two steps finishing at the same moment still
 * activate a shared next step exactly once.
 */
@Service
@Transactional
public class ProcessEngine {

    /** At most this many overdue steps per run of the deadline job. */
    private static final int DEADLINE_BATCH = 100;

    private final IssueService issueService;
    private final IssueWorkflowService workflow;
    private final IssueRepository issues;
    private final UserAccountRepository users;
    private final UserGroupRepository groups;
    private final ResolutionRepository resolutions;
    private final IssueHistory history;
    private final IssueEvents events;
    private final IssueVisibility visibility;
    private final TestRuns testRuns;
    private final ProjectPermissionService permissions;
    private final NamedParameterJdbcTemplate jdbc;
    private final EntityManager entities;
    private final Clock clock;
    private final ProcessRoles roles;

    public ProcessEngine(IssueService issueService, IssueWorkflowService workflow, IssueRepository issues,
            UserAccountRepository users, UserGroupRepository groups, ResolutionRepository resolutions,
            IssueHistory history, IssueEvents events, IssueVisibility visibility, TestRuns testRuns,
            ProjectPermissionService permissions, NamedParameterJdbcTemplate jdbc, EntityManager entities,
            Clock clock, ProcessRoles roles) {
        this.roles = roles;
        this.issueService = issueService;
        this.workflow = workflow;
        this.issues = issues;
        this.users = users;
        this.groups = groups;
        this.resolutions = resolutions;
        this.history = history;
        this.events = events;
        this.visibility = visibility;
        this.testRuns = testRuns;
        this.permissions = permissions;
        this.jdbc = jdbc;
        this.entities = entities;
        this.clock = clock;
    }

    /** A run, as read with its lock. */
    private record Run(long issueId, String key, long projectId, String name, Long initiatorId,
            boolean initiatorActive, boolean autoResolve, RunState state) {
    }

    /** A step of a run. */
    private record Step(long issueId, long runIssueId, int position, Long plannedUserId, Long plannedGroupId,
            boolean hidden, Integer durationHours, StepState state, Escalation escalation, Instant dueAt,
            String summary, String key) {
    }

    private record DefinitionStepRow(long id, int position, String summary, String description, AssigneeKind kind,
            Long userId, Long groupId, Long roleId, boolean hidden, Integer durationHours, Long testCaseId) {
    }

    // --- start ---------------------------------------------------------------------------

    /**
     * Creates an issue; for type Process also the run: one sub-task per step of the definition,
     * the run and its steps, in one transaction. Steps that wait for nothing activate right away.
     */
    public IssueResponse create(BuggyWuggyPrincipal user, CreateIssueRequest request) {
        IssueResponse created = issueService.create(user, request);
        if (request.processDefinitionId() == null) {
            return created;
        }
        start(user, created.id(), request.processDefinitionId(),
                request.processAssignees() == null ? List.of() : request.processAssignees());
        return issueService.get(user, String.valueOf(created.id()));
    }

    private void start(BuggyWuggyPrincipal user, long runId, long definitionId, List<ProcessAssigneeRequest> chosen) {
        Issue runIssue = issues.findById(runId).orElseThrow();
        long projectId = runIssue.getProjectId();
        MapSqlParameterSource params = new MapSqlParameterSource("definition", definitionId);
        Map<String, Object> definition = jdbc.queryForMap(
                "select name, auto_resolve from process_definition where id = :definition", params);
        List<DefinitionStepRow> steps = jdbc.query("""
                select * from process_definition_step where definition_id = :definition order by position""",
                params, (rs, n) -> new DefinitionStepRow(rs.getLong("id"), rs.getInt("position"),
                        rs.getString("summary"), rs.getString("description"),
                        AssigneeKind.valueOf(rs.getString("assignee_kind")),
                        rs.getObject("assignee_user_id", Long.class), rs.getObject("assignee_group_id", Long.class),
                        rs.getObject("assignee_role_id", Long.class), rs.getBoolean("hidden"), rs.getObject("duration_hours", Integer.class),
                        rs.getObject("test_case_id", Long.class)));
        Map<Long, List<Long>> dependsOn = new HashMap<>();
        jdbc.query("""
                select d.step_id, d.depends_on_step_id from process_definition_dependency d
                join process_definition_step s on s.id = d.step_id where s.definition_id = :definition""", params,
                rs -> {
                    dependsOn.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getLong(2));
                });
        Map<Long, ProcessAssigneeRequest> byStep = new HashMap<>();
        chosen.forEach(a -> byStep.put(a.definitionStepId(), a));

        Instant now = clock.instant();
        String name = (String) definition.get("name");
        jdbc.update("""
                insert into process_run (issue_id, definition_id, definition_name, initiator_id, auto_resolve, state)
                values (:run, :definition, :name, :initiator, :autoResolve, 'RUNNING')""",
                new MapSqlParameterSource("run", runId).addValue("definition", definitionId).addValue("name", name)
                        .addValue("initiator", user.id())
                        .addValue("autoResolve", Boolean.TRUE.equals(definition.get("auto_resolve"))));

        Map<Long, Long> issueOfStep = new HashMap<>();
        for (DefinitionStepRow s : steps) {
            Long plannedUser;
            Long plannedGroup;
            Long plannedRole = null;
            switch (s.kind()) {
                case USER -> {
                    plannedUser = s.userId();
                    plannedGroup = null;
                }
                case GROUP -> {
                    plannedUser = null;
                    plannedGroup = s.groupId();
                }
                case INITIATOR -> {
                    plannedUser = user.id();
                    plannedGroup = null;
                }
                case ROLE -> {
                    ProcessAssigneeRequest a = byStep.get(s.id());
                    ProcessRoles.Planned planned = roles.resolve(projectId, s.roleId(),
                            a == null ? null : a.userId(), a == null ? null : a.groupId(), s.position());
                    plannedUser = planned.userId();
                    plannedGroup = planned.groupId();
                    plannedRole = planned.roleId();
                }
                default -> {
                    ProcessAssigneeRequest a = byStep.get(s.id());
                    if (a == null || (a.userId() == null) == (a.groupId() == null)) {
                        throw badRequest("process.assignee-required", s.position(), s.summary());
                    }
                    plannedUser = a.userId();
                    plannedGroup = a.groupId();
                }
            }
            if (plannedUser == null && plannedGroup == null) {
                throw badRequest("process.assignee-missing", s.position(), s.summary());
            }
            requireAssignable(projectId, plannedUser, plannedGroup, s.position());

            Issue step = issueService.createProcessStep(runIssue, s.summary(), s.description(), user.id(), now);
            long stepId = step.getId();
            issueOfStep.put(s.id(), stepId);
            jdbc.update("""
                    insert into process_step (issue_id, run_issue_id, definition_step_id, position,
                        planned_assignee_user_id, planned_assignee_group_id, planned_role_id, hidden, duration_hours,
                        test_case_id, state)
                    values (:issue, :run, :definitionStep, :position, :user, :group, :role, :hidden, :duration,
                            :testCase, 'WAITING')""",
                    new MapSqlParameterSource("issue", stepId).addValue("run", runId).addValue("definitionStep", s.id())
                            .addValue("position", s.position()).addValue("user", plannedUser)
                            .addValue("group", plannedGroup).addValue("role", plannedRole).addValue("hidden", s.hidden())
                            .addValue("duration", s.durationHours()).addValue("testCase", s.testCaseId()));
            if (s.hidden()) {
                hide(step, user.id(), plannedUser, plannedGroup);
            }
            if (s.testCaseId() != null) {
                testRuns.create(stepId, s.testCaseId());
            }
        }
        for (DefinitionStepRow s : steps) {
            for (long dep : dependsOn.getOrDefault(s.id(), List.of())) {
                jdbc.update("""
                        insert into process_step_dependency (step_issue_id, depends_on_issue_id)
                        values (:step, :dep)""",
                        new MapSqlParameterSource("step", issueOfStep.get(s.id())).addValue("dep", issueOfStep.get(dep)));
            }
        }
        entities.flush();
        Changes changes = new Changes();
        changes.record(Fields.PROCESS, null, null, RunState.RUNNING.name(),
                "Started process \"" + name + "\" with " + steps.size() + " steps");
        history.record(runId, user.id(), now, changes);
        Run run = lockRun(runId);
        activateReady(run, user.id(), now);
    }

    /** A hidden step: restricted, visible to the initiator and the planned user or group (and auditors). */
    private void hide(Issue step, long initiatorId, Long userId, Long groupId) {
        step.setRestricted(true);
        addViewer(step.getId(), initiatorId, null);
        addViewer(step.getId(), userId, groupId);
    }

    private void removeViewer(long issueId, Long userId, Long groupId, Long initiatorId) {
        if (userId != null && !userId.equals(initiatorId)) {
            jdbc.update("delete from issue_viewer where issue_id = :issue and user_id = :user",
                    Map.of("issue", issueId, "user", userId));
        } else if (groupId != null) {
            jdbc.update("delete from issue_viewer where issue_id = :issue and group_id = :group",
                    Map.of("issue", issueId, "group", groupId));
        }
    }

    private void addViewer(long issueId, Long userId, Long groupId) {
        if (userId == null && groupId == null) {
            return;
        }
        jdbc.update("""
                insert into issue_viewer (issue_id, user_id, group_id) values (:issue, :user, :group)
                on conflict do nothing""",
                new MapSqlParameterSource("issue", issueId).addValue("user", userId).addValue("group", groupId));
    }

    private void requireAssignable(long projectId, Long userId, Long groupId, int position) {
        if (userId != null) {
            boolean active = users.findById(userId).map(UserAccount::isActive).orElse(false);
            if (!active || !permissions.userHas(userId, projectId, ProjectPermission.ASSIGNABLE_USER)) {
                throw badRequest("process.user-not-assignable", position);
            }
        } else if (groupId != null
                && !permissions.groupHasMemberWith(groupId, projectId, ProjectPermission.ASSIGNABLE_USER)) {
            throw badRequest("process.group-not-assignable", position);
        }
    }

    // --- the engine ----------------------------------------------------------------------

    /** Activates every waiting step of the run whose steps it waits for are all done or skipped. */
    private void activateReady(Run run, Long actorId, Instant now) {
        List<Long> ready = jdbc.queryForList("""
                select ps.issue_id from process_step ps
                where ps.run_issue_id = :run and ps.state = 'WAITING'
                  and not exists (select 1 from process_step_dependency d
                                  join process_step dep on dep.issue_id = d.depends_on_issue_id
                                  where d.step_issue_id = ps.issue_id and dep.state not in ('DONE', 'SKIPPED'))
                order by ps.position""", new MapSqlParameterSource("run", run.issueId()), Long.class);
        for (long stepId : ready) {
            activate(run, step(stepId), actorId, now);
        }
    }

    /**
     * It is the step's turn: its planned user or group becomes its assignee (history "by the
     * process"), its deadline starts, and the assignee or every member of the group is mailed.
     */
    private void activate(Run run, Step step, Long actorId, Instant now) {
        Issue issue = issues.findById(step.issueId()).orElseThrow();
        Changes changes = new Changes();
        setAssignee(issue, step.plannedUserId(), step.plannedGroupId(), changes);
        changes.record(Fields.PROCESS, step.state().name(), null, StepState.ACTIVE.name(), "It is this step's turn");
        issue.setUpdatedAt(now);
        history.record(step.issueId(), null, now, changes);
        Instant due = step.durationHours() != null ? now.plus(Duration.ofHours(step.durationHours())) : step.dueAt();
        jdbc.update("""
                update process_step set state = 'ACTIVE', activated_at = :now, due_at = :due where issue_id = :step""",
                new MapSqlParameterSource("step", step.issueId()).addValue("now", Timestamp.from(now))
                        .addValue("due", due == null ? null : Timestamp.from(due)));
        List<Long> recipients = step.plannedUserId() != null ? List.of(step.plannedUserId())
                : step.plannedGroupId() == null ? List.of()
                : jdbc.queryForList("select user_id from group_membership where group_id = :g",
                        Map.of("g", step.plannedGroupId()), Long.class);
        events.process(IssueEvents.PROCESS_STEP_ACTIVATED, step.issueId(), actorId, now,
                new ProcessEvent(recipients, run.issueId(), run.key(), run.name(), StepState.ACTIVE.name(), null));
    }

    /** Sets the user, or the group without user (its queue), on the issue, with history. */
    private void setAssignee(Issue issue, Long userId, Long groupId, Changes changes) {
        UserAccount oldUser = issue.getAssignee();
        UserGroup oldGroup = issue.getAssigneeGroup();
        UserAccount user = userId == null ? null : users.findById(userId).orElse(null);
        UserGroup group = groupId == null ? null : groups.findById(groupId).orElse(null);
        changes.record(Fields.ASSIGNEE, oldUser == null ? null : oldUser.getId(),
                oldUser == null ? null : oldUser.getDisplayName(), user == null ? null : user.getId(),
                user == null ? null : user.getDisplayName());
        changes.record(Fields.ASSIGNEE_GROUP, oldGroup == null ? null : oldGroup.getId(),
                oldGroup == null ? null : oldGroup.getName(), group == null ? null : group.getId(),
                group == null ? null : group.getName());
        issue.setAssignee(user);
        issue.setAssigneeGroup(group);
    }

    private void finish(Run run, Step step, StepState state, Long actorId, Instant now, String text) {
        jdbc.update("update process_step set state = :state, done_at = :now where issue_id = :step",
                new MapSqlParameterSource("step", step.issueId()).addValue("state", state.name())
                        .addValue("now", Timestamp.from(now)));
        Changes onStep = new Changes();
        onStep.record(Fields.PROCESS, step.state().name(), null, state.name(), text);
        history.record(step.issueId(), actorId, now, onStep);
        Changes onRun = new Changes();
        onRun.record(Fields.PROCESS, null, null, state.name(), label(step) + ": " + text);
        history.record(run.issueId(), actorId, now, onRun);
        activateReady(run, actorId, now);
        update(run, actorId, now);
    }

    /**
     * Escalates the step to the initiator (or the project administrators when the initiator is
     * deactivated): the step and the run are escalated, with history and a mail.
     */
    private void escalate(Run run, Step step, Escalation reason, Long actorId, Instant now) {
        jdbc.update("""
                update process_step set state = 'ESCALATED', escalation = :reason, escalated_at = :now
                where issue_id = :step""", new MapSqlParameterSource("step", step.issueId())
                .addValue("reason", reason.name()).addValue("now", Timestamp.from(now)));
        String text = "Escalated: " + reasonText(reason);
        Changes onStep = new Changes();
        onStep.record(Fields.PROCESS, step.state().name(), null, StepState.ESCALATED.name(), text);
        history.record(step.issueId(), actorId, now, onStep);
        Changes onRun = new Changes();
        onRun.record(Fields.PROCESS, null, null, StepState.ESCALATED.name(), label(step) + ": " + text);
        history.record(run.issueId(), actorId, now, onRun);
        events.process(IssueEvents.PROCESS_ESCALATED, step.issueId(), actorId, now,
                new ProcessEvent(responsible(run), run.issueId(), run.key(), run.name(), StepState.ESCALATED.name(),
                        reason.name()));
        update(run, actorId, now);
    }

    /**
     * The state of the run from its steps: completed when every step is done or skipped,
     * escalated while a step is escalated, otherwise running. On completion the initiator is
     * mailed and, with auto-resolve, the process issue resolved.
     */
    private void update(Run run, Long actorId, Instant now) {
        Map<String, Object> counts = jdbc.queryForMap("""
                select count(*) filter (where state not in ('DONE', 'SKIPPED')) as open,
                       count(*) filter (where state = 'ESCALATED') as escalated
                from process_step where run_issue_id = :run""", Map.of("run", run.issueId()));
        long open = ((Number) counts.get("open")).longValue();
        long escalated = ((Number) counts.get("escalated")).longValue();
        RunState state = open == 0 ? RunState.COMPLETED : escalated > 0 ? RunState.ESCALATED : RunState.RUNNING;
        RunState current = currentState(run.issueId());
        if (state == current) {
            return;
        }
        jdbc.update("update process_run set state = :state, completed_at = :completed where issue_id = :run",
                new MapSqlParameterSource("run", run.issueId()).addValue("state", state.name())
                        .addValue("completed", state == RunState.COMPLETED ? Timestamp.from(now) : null));
        if (state == RunState.ESCALATED) {
            return; // the escalation wrote its own history
        }
        Changes changes = new Changes();
        changes.record(Fields.PROCESS, current.name(), null, state.name(),
                state == RunState.COMPLETED ? "Completed: every step is done" : "Running again: no step is escalated");
        history.record(run.issueId(), actorId, now, changes);
        if (state == RunState.COMPLETED) {
            events.process(IssueEvents.PROCESS_COMPLETED, run.issueId(), actorId, now,
                    new ProcessEvent(responsible(run), run.issueId(), run.key(), run.name(), state.name(), null));
            if (run.autoResolve() && actorId != null
                    && permissions.userHas(actorId, run.projectId(), ProjectPermission.TRANSITION_ISSUE)) {
                workflow.transitionBySystem(run.issueId(), actorId, true, doneResolution());
            }
        }
    }

    // --- reactions to issues and tests ---------------------------------------------------

    /**
     * A step entered a status of category Done: with a successful resolution it is done,
     * otherwise rejected. Other transitions (and steps the process itself closes) change nothing.
     */
    @EventListener
    public void transitioned(IssueTransitioned event) {
        if (!event.done() || !isStep(event.issueId())) {
            return;
        }
        Run run = lockRun(runOf(event.issueId()));
        Step step = step(event.issueId());
        if (!isOpen(run, step)) {
            return;
        }
        Instant now = clock.instant();
        boolean successful = event.resolutionId() != null
                && resolutions.findById(event.resolutionId()).map(Resolution::isSuccessful).orElse(false);
        if (successful) {
            finish(run, step, StepState.DONE, event.actorId(), now, "Done");
        } else if (step.escalation() != Escalation.REJECTED) {
            escalate(run, step, Escalation.REJECTED, event.actorId(), now);
        }
    }

    /**
     * The test run of a step completed: passed resolves the step with Done (so the step's state
     * and its issue agree), failed escalates it.
     */
    @EventListener
    public void testCompleted(TestRunCompleted event) {
        if (!isStep(event.issueId())) {
            return;
        }
        Run run = lockRun(runOf(event.issueId()));
        Step step = step(event.issueId());
        if (!isOpen(run, step)) {
            return;
        }
        Instant now = clock.instant();
        if (event.passed()) {
            workflow.transitionBySystem(step.issueId(), event.actorId(), true, doneResolution());
            Step after = step(step.issueId());
            if (isOpen(run, after)) {
                // No transition to Done in the workflow, or the issue was resolved already.
                finish(run, after, StepState.DONE, event.actorId(), now, "Done: the test passed");
            }
        } else if (step.escalation() != Escalation.TEST_FAILED) {
            escalate(run, step, Escalation.TEST_FAILED, event.actorId(), now);
        }
    }

    private static boolean isOpen(Run run, Step step) {
        return (run.state() == RunState.RUNNING || run.state() == RunState.ESCALATED)
                && (step.state() == StepState.ACTIVE || step.state() == StepState.ESCALATED);
    }

    /**
     * Escalates the active steps whose deadline passed, each once. Several instances may share
     * the database: the steps are claimed with {@code skip locked}. Returns the number escalated.
     */
    public int escalateOverdue() {
        Instant now = clock.instant();
        List<long[]> due = jdbc.query("""
                select issue_id, run_issue_id from process_step
                where state = 'ACTIVE' and escalated_at is null and due_at <= :now
                order by due_at limit :limit for update skip locked""",
                new MapSqlParameterSource("now", Timestamp.from(now)).addValue("limit", DEADLINE_BATCH),
                (rs, n) -> new long[] {rs.getLong(1), rs.getLong(2)});
        int count = 0;
        for (long[] row : due) {
            Run run = lockRun(row[1]);
            Step step = step(row[0]);
            if (run.state() == RunState.RUNNING || run.state() == RunState.ESCALATED) {
                escalate(run, step, Escalation.OVERDUE, null, now);
                count++;
            }
        }
        return count;
    }

    // --- the initiator -------------------------------------------------------------------

    /** Back to active after an escalation; a rejected step's issue is reopened. */
    public ProcessView reopen(BuggyWuggyPrincipal user, String key, String stepKey) {
        Managed m = manage(user, key, stepKey);
        Step step = m.step();
        if (step.state() != StepState.ESCALATED) {
            throw conflict("process.step-not-escalated", step.key());
        }
        Instant now = clock.instant();
        jdbc.update("""
                update process_step set state = 'ACTIVE', escalation = null,
                       escalated_at = case when escalation = 'OVERDUE' then escalated_at end
                where issue_id = :step""", Map.of("step", step.issueId()));
        if (step.escalation() == Escalation.REJECTED
                && !workflow.transitionBySystem(step.issueId(), user.id(), false, null)) {
            throw conflict("process.reopen-impossible", step.key());
        }
        record(m, step, StepState.ACTIVE, "Reopened by " + user.displayName(), user.id(), now);
        update(m.run(), user.id(), now);
        return view(user, key);
    }

    /** Another user or group for the step; while it waits only the plan changes. */
    public ProcessView reassign(BuggyWuggyPrincipal user, String key, String stepKey, ReassignRequest request) {
        Managed m = manage(user, key, stepKey);
        Step step = m.step();
        requireNotFinished(step);
        if ((request.userId() == null) == (request.groupId() == null)) {
            throw badRequest("process.reassign-one");
        }
        requireAssignable(m.run().projectId(), request.userId(), request.groupId(), step.position());
        Instant now = clock.instant();
        jdbc.update("""
                update process_step set planned_assignee_user_id = :user, planned_assignee_group_id = :group,
                    planned_role_id = null
                where issue_id = :step""", new MapSqlParameterSource("step", step.issueId())
                .addValue("user", request.userId()).addValue("group", request.groupId()));
        if (step.hidden()) {
            // Only the initiator and whoever does the step see a hidden step: the previous one
            // no longer does (the initiator stays a viewer, also when the step was theirs).
            removeViewer(step.issueId(), step.plannedUserId(), step.plannedGroupId(), m.run().initiatorId());
            addViewer(step.issueId(), request.userId(), request.groupId());
        }
        String to = request.userId() != null ? users.findById(request.userId()).orElseThrow().getDisplayName()
                : groups.findById(request.groupId()).orElseThrow().getName();
        if (step.state() != StepState.WAITING) {
            Issue issue = issues.findById(step.issueId()).orElseThrow();
            Changes changes = new Changes();
            setAssignee(issue, request.userId(), request.groupId(), changes);
            issue.setUpdatedAt(now);
            history.save(step.issueId(), user.id(), now, changes); // the usual mail to the new assignee
        }
        record(m, step, step.state(), "Reassigned to " + to, user.id(), now);
        return view(user, key);
    }

    /** The step counts as done for the steps that wait for it; its issue is closed. */
    public ProcessView skip(BuggyWuggyPrincipal user, String key, String stepKey, SkipRequest request) {
        Managed m = manage(user, key, stepKey);
        Step step = m.step();
        requireNotFinished(step);
        Instant now = clock.instant();
        String reason = request == null || request.reason() == null || request.reason().isBlank() ? ""
                : ": " + request.reason().strip();
        // First the state, so the transition below is not taken for a rejection.
        jdbc.update("update process_step set state = 'SKIPPED' where issue_id = :step", Map.of("step", step.issueId()));
        workflow.transitionBySystem(step.issueId(), user.id(), true, wontFixResolution());
        finish(m.run(), step, StepState.SKIPPED, user.id(), now, "Skipped by " + user.displayName() + reason);
        return view(user, key);
    }

    /** A new deadline, or none; an overdue escalation ends when the new deadline is later. */
    public ProcessView deadline(BuggyWuggyPrincipal user, String key, String stepKey, DeadlineRequest request) {
        Managed m = manage(user, key, stepKey);
        Step step = m.step();
        requireNotFinished(step);
        Instant now = clock.instant();
        Instant due = request.dueAt();
        boolean ends = step.escalation() == Escalation.OVERDUE && (due == null || due.isAfter(now));
        jdbc.update("""
                update process_step set due_at = :due, escalated_at = case when state = 'ESCALATED' and not :ends
                                                                      then escalated_at end,
                       state = case when :ends then 'ACTIVE' else state end,
                       escalation = case when :ends then null else escalation end
                where issue_id = :step""", new MapSqlParameterSource("step", step.issueId())
                .addValue("due", due == null ? null : Timestamp.from(due)).addValue("ends", ends));
        record(m, step, ends ? StepState.ACTIVE : step.state(),
                due == null ? "Deadline removed" : "Deadline set to " + due, user.id(), now);
        update(m.run(), user.id(), now);
        return view(user, key);
    }

    /** A new step at the end, waiting for steps of the run (it cannot make a loop: nothing waits for it). */
    public ProcessView addStep(BuggyWuggyPrincipal user, String key, AddStepRequest request) {
        Managed m = manage(user, key, null);
        Run run = m.run();
        Long userId;
        Long groupId;
        Long roleId = null;
        int position = jdbc.queryForObject("select coalesce(max(position), 0) + 1 from process_step where run_issue_id = :run",
                Map.of("run", run.issueId()), Integer.class);
        switch (request.assigneeKind()) {
            case USER -> {
                userId = request.userId();
                groupId = null;
            }
            case GROUP -> {
                userId = null;
                groupId = request.groupId();
            }
            case INITIATOR -> {
                userId = run.initiatorId() != null && run.initiatorActive() ? run.initiatorId() : user.id();
                groupId = null;
            }
            case ROLE -> {
                if (request.roleId() == null) {
                    throw badRequest("process.add-role-required");
                }
                ProcessRoles.Planned planned = roles.resolve(run.projectId(), request.roleId(), request.userId(),
                        request.groupId(), position);
                userId = planned.userId();
                groupId = planned.groupId();
                roleId = planned.roleId();
            }
            default -> throw badRequest("process.add-kind");
        }
        if (userId == null && groupId == null) {
            throw badRequest("process.assignee-missing", position, request.summary());
        }
        requireAssignable(run.projectId(), userId, groupId, position);
        List<Long> deps = new ArrayList<>();
        for (String dep : request.waitsFor() == null ? List.<String>of() : request.waitsFor()) {
            long depId = issueService.access(user, dep.strip()).issue().getId();
            if (!Boolean.TRUE.equals(jdbc.queryForObject("""
                    select exists (select 1 from process_step where issue_id = :step and run_issue_id = :run)""",
                    Map.of("step", depId, "run", run.issueId()), Boolean.class))) {
                throw badRequest("process.dependency-invalid", dep);
            }
            if (!deps.contains(depId)) {
                deps.add(depId);
            }
        }
        Instant now = clock.instant();
        Issue runIssue = issues.findById(run.issueId()).orElseThrow();
        Issue issue = issueService.createProcessStep(runIssue, request.summary(), request.description(),
                run.initiatorId() != null ? run.initiatorId() : user.id(), now);
        boolean hidden = Boolean.TRUE.equals(request.hidden());
        jdbc.update("""
                insert into process_step (issue_id, run_issue_id, position, planned_assignee_user_id,
                    planned_assignee_group_id, planned_role_id, hidden, duration_hours, state)
                values (:issue, :run, :position, :user, :group, :role, :hidden, :duration, 'WAITING')""",
                new MapSqlParameterSource("issue", issue.getId()).addValue("run", run.issueId())
                        .addValue("position", position).addValue("user", userId).addValue("group", groupId)
                        .addValue("role", roleId)
                        .addValue("hidden", hidden).addValue("duration", request.durationHours()));
        for (long dep : deps) {
            jdbc.update("insert into process_step_dependency (step_issue_id, depends_on_issue_id) values (:s, :d)",
                    Map.of("s", issue.getId(), "d", dep));
        }
        if (hidden) {
            hide(issue, run.initiatorId() != null ? run.initiatorId() : user.id(), userId, groupId);
        }
        entities.flush();
        Changes changes = new Changes();
        changes.record(Fields.PROCESS, null, null, StepState.WAITING.name(),
                "Step " + position + " added by " + user.displayName()
                        + (hidden ? "" : ": " + request.summary().strip()));
        history.record(run.issueId(), user.id(), now, changes);
        activateReady(run, user.id(), now);
        update(run, user.id(), now);
        return view(user, key);
    }

    /** Stops the run: open steps are closed with Won't Fix, the run is stopped. */
    public ProcessView stop(BuggyWuggyPrincipal user, String key) {
        Managed m = manage(user, key, null);
        Run run = m.run();
        Instant now = clock.instant();
        // First the states, so the transitions below change nothing in the run.
        jdbc.update("update process_run set state = 'STOPPED', completed_at = :now where issue_id = :run",
                new MapSqlParameterSource("run", run.issueId()).addValue("now", Timestamp.from(now)));
        List<Long> open = jdbc.queryForList("""
                select issue_id from process_step where run_issue_id = :run and state not in ('DONE', 'SKIPPED')
                order by position""", Map.of("run", run.issueId()), Long.class);
        jdbc.update("""
                update process_step set state = 'SKIPPED', done_at = :now
                where run_issue_id = :run and state not in ('DONE', 'SKIPPED')""",
                new MapSqlParameterSource("run", run.issueId()).addValue("now", Timestamp.from(now)));
        Long wontFix = wontFixResolution();
        for (long stepId : open) {
            workflow.transitionBySystem(stepId, user.id(), true, wontFix);
            Changes changes = new Changes();
            changes.record(Fields.PROCESS, null, null, StepState.SKIPPED.name(), "Process stopped");
            history.record(stepId, user.id(), now, changes);
        }
        Changes changes = new Changes();
        changes.record(Fields.PROCESS, run.state().name(), null, RunState.STOPPED.name(),
                "Stopped by " + user.displayName());
        history.record(run.issueId(), user.id(), now, changes);
        workflow.transitionBySystem(run.issueId(), user.id(), true, wontFix);
        return view(user, key);
    }

    private record Managed(Run run, Step step) {
    }

    /**
     * The run of {@code key} (the run or one of its steps), locked, for the initiator, or the
     * project administrators when the initiator is deactivated; with the step when given.
     */
    private Managed manage(BuggyWuggyPrincipal user, String key, String stepKey) {
        IssueAccess access = issueService.access(user, key);
        access.requireWritable();
        long runId = runOf(access.issue().getId());
        IssueAccess runAccess = runId == access.issue().getId() ? access
                : issueService.access(user, String.valueOf(runId));
        Run run = lockRun(runId);
        if (!ProcessRuns.mayManage(runAccess.project(), run.initiatorId(), run.initiatorActive())) {
            throw forbidden("process.manage-permission");
        }
        if (run.state() == RunState.COMPLETED || run.state() == RunState.STOPPED) {
            throw conflict("process.finished", run.key());
        }
        Step step = null;
        if (stepKey != null) {
            long stepId = issueService.access(user, stepKey).issue().getId();
            if (!isStep(stepId) || runOf(stepId) != runId) {
                throw notFound("process.step-not-found", stepKey);
            }
            step = step(stepId);
        }
        return new Managed(run, step);
    }

    private static void requireNotFinished(Step step) {
        if (step.state() == StepState.DONE || step.state() == StepState.SKIPPED) {
            throw conflict("process.step-finished");
        }
    }

    /** History of an initiator's action, on the step and on the run. */
    private void record(Managed m, Step step, StepState state, String text, long userId, Instant now) {
        Changes onStep = new Changes();
        onStep.record(Fields.PROCESS, step.state().name(), null, state.name(), text);
        history.record(step.issueId(), userId, now, onStep);
        Changes onRun = new Changes();
        onRun.record(Fields.PROCESS, null, null, state.name(), label(step) + ": " + text);
        history.record(m.run().issueId(), userId, now, onRun);
    }

    // --- the process view ----------------------------------------------------------------

    /**
     * The flow of the run of {@code key} (the run or one of its steps). Steps the user may not
     * see keep their place, state and dependencies, without content.
     */
    @Transactional(readOnly = true)
    public ProcessView view(BuggyWuggyPrincipal user, String key) {
        IssueAccess access = issueService.access(user, key);
        Long runId = isRun(access.issue().getId()) ? access.issue().getId()
                : isStep(access.issue().getId()) ? runOf(access.issue().getId()) : null;
        if (runId == null) {
            throw notFound("process.not-found", key);
        }
        IssueAccess runAccess = runId == access.issue().getId() ? access
                : issueService.access(user, String.valueOf(runId));
        ProjectAccess project = runAccess.project();
        record Row(long id, int position, String key, String summary, boolean restricted, StepState state,
                Escalation escalation, StatusRef status, UserRef assignee, GroupRef group, UserRef plannedUser,
                GroupRef plannedGroup, RoleRef role, boolean hidden, boolean testRun, Instant activatedAt, Instant dueAt,
                Instant doneAt, Instant escalatedAt) {
        }
        MapSqlParameterSource params = new MapSqlParameterSource("run", runId);
        List<Row> rows = jdbc.query("""
                select ps.*, p.key || '-' || i.number as key, i.summary, i.restricted,
                       s.id as status_id, s.name as status_name, s.category,
                       u.id as u_id, u.username as u_username, u.display_name as u_name,
                       g.id as g_id, g.name as g_name,
                       pu.id as pu_id, pu.username as pu_username, pu.display_name as pu_name,
                       pg.id as pg_id, pg.name as pg_name, pr.name as role_name,
                       exists (select 1 from issue_test_run tr where tr.issue_id = ps.issue_id) as test_run
                from process_step ps join issue i on i.id = ps.issue_id join project p on p.id = i.project_id
                join status s on s.id = i.status_id
                left join user_account u on u.id = i.assignee_id
                left join user_group g on g.id = i.assignee_group_id
                left join user_account pu on pu.id = ps.planned_assignee_user_id
                left join user_group pg on pg.id = ps.planned_assignee_group_id
                left join project_role pr on pr.id = ps.planned_role_id
                where ps.run_issue_id = :run order by ps.position""", params, (rs, n) -> new Row(
                rs.getLong("issue_id"), rs.getInt("position"), rs.getString("key"), rs.getString("summary"),
                rs.getBoolean("restricted"), StepState.valueOf(rs.getString("state")),
                escalation(rs.getString("escalation")),
                new StatusRef(rs.getLong("status_id"), rs.getString("status_name"),
                        Status.Category.valueOf(rs.getString("category"))),
                user(rs, "u"), group(rs, "g"), user(rs, "pu"), group(rs, "pg"),
                rs.getObject("planned_role_id") == null ? null
                        : new RoleRef(rs.getLong("planned_role_id"), rs.getString("role_name")),
                rs.getBoolean("hidden"),
                rs.getBoolean("test_run"), instant(rs, "activated_at"), instant(rs, "due_at"),
                instant(rs, "done_at"), instant(rs, "escalated_at")));
        Map<Long, List<Long>> dependsOn = new HashMap<>();
        jdbc.query("""
                select d.step_issue_id, d.depends_on_issue_id from process_step_dependency d
                join process_step ps on ps.issue_id = d.step_issue_id where ps.run_issue_id = :run""", params,
                rs -> {
                    dependsOn.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getLong(2));
                });
        Map<Long, Integer> positionOf = new HashMap<>();
        rows.forEach(r -> positionOf.put(r.id(), r.position()));
        Map<Long, Integer> depth = depths(rows.stream().map(Row::id).toList(), dependsOn);
        boolean viewRestricted = project.has(ProjectPermission.VIEW_RESTRICTED_ISSUES);
        Set<Long> visible = viewRestricted ? Set.of() : visibility.visibleIds(user,
                rows.stream().filter(Row::restricted).map(Row::id).toList());

        List<ProcessStepView> steps = new ArrayList<>();
        for (Row r : rows) {
            List<Integer> waitsFor = dependsOn.getOrDefault(r.id(), List.of()).stream().map(positionOf::get)
                    .sorted().toList();
            boolean accessible = !r.restricted() || viewRestricted || visible.contains(r.id());
            boolean planned = r.state() == StepState.WAITING;
            steps.add(accessible
                    ? new ProcessStepView(r.position(), true, r.key(), r.summary(), r.state(), r.escalation(),
                            r.status(), planned ? r.plannedUser() : r.assignee(),
                            planned ? r.plannedGroup() : r.group(), r.role(), planned, r.hidden(), r.testRun(),
                            r.activatedAt(), r.dueAt(), r.doneAt(), r.escalatedAt(), depth.get(r.id()), waitsFor)
                    : new ProcessStepView(r.position(), false, null, null, r.state(), null, null, null, null, null,
                            planned, true, false, null, null, null, null, depth.get(r.id()), waitsFor));
        }
        Map<String, Object> run = jdbc.queryForMap("""
                select r.*, u.username, u.display_name, coalesce(u.active, false) as initiator_active
                from process_run r left join user_account u on u.id = r.initiator_id where r.issue_id = :run""",
                Map.of("run", runId));
        Long initiatorId = run.get("initiator_id") == null ? null : ((Number) run.get("initiator_id")).longValue();
        boolean initiatorActive = Boolean.TRUE.equals(run.get("initiator_active"));
        RunState state = RunState.valueOf((String) run.get("state"));
        boolean finished = state == RunState.COMPLETED || state == RunState.STOPPED;
        return new ProcessView(runAccess.key(), (String) run.get("definition_name"), state,
                initiatorId == null ? null : new UserRef(initiatorId, (String) run.get("username"),
                        (String) run.get("display_name")),
                initiatorActive, !finished && ProcessRuns.mayManage(project, initiatorId, initiatorActive),
                Boolean.TRUE.equals(run.get("auto_resolve")),
                run.get("completed_at") == null ? null : ((Timestamp) run.get("completed_at")).toInstant(),
                run.get("definition_id") == null ? null : ((Number) run.get("definition_id")).longValue(), steps);
    }

    /** The depth of each step: the longest chain of steps it waits for (0 for a start step). */
    static Map<Long, Integer> depths(List<Long> ids, Map<Long, List<Long>> dependsOn) {
        Map<Long, Integer> depth = new LinkedHashMap<>();
        for (long id : ids) {
            depthOf(id, dependsOn, depth, new HashSet<>());
        }
        return depth;
    }

    private static int depthOf(long id, Map<Long, List<Long>> dependsOn, Map<Long, Integer> depth, Set<Long> path) {
        Integer known = depth.get(id);
        if (known != null) {
            return known;
        }
        if (!path.add(id)) {
            return 0; // a loop cannot be saved, but never recurse forever
        }
        int d = 0;
        for (long dep : dependsOn.getOrDefault(id, List.of())) {
            d = Math.max(d, depthOf(dep, dependsOn, depth, path) + 1);
        }
        path.remove(id);
        depth.put(id, d);
        return d;
    }

    // --- helpers -------------------------------------------------------------------------

    private boolean isStep(long issueId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from process_step where issue_id = :id)", Map.of("id", issueId),
                Boolean.class));
    }

    private boolean isRun(long issueId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from process_run where issue_id = :id)", Map.of("id", issueId),
                Boolean.class));
    }

    /** The run of a step, or the run itself. */
    private long runOf(long issueId) {
        List<Long> run = jdbc.queryForList("""
                select run_issue_id from process_step where issue_id = :id
                union all select issue_id from process_run where issue_id = :id""", Map.of("id", issueId), Long.class);
        if (run.isEmpty()) {
            throw notFound("process.not-found", issueId);
        }
        return run.getFirst();
    }

    private Run lockRun(long runId) {
        return jdbc.query("""
                select r.issue_id, p.key || '-' || i.number as key, i.project_id, r.definition_name, r.initiator_id,
                       coalesce(u.active, false) as initiator_active, r.auto_resolve, r.state
                from process_run r join issue i on i.id = r.issue_id join project p on p.id = i.project_id
                left join user_account u on u.id = r.initiator_id
                where r.issue_id = :run for update of r""", Map.of("run", runId), (rs, n) -> new Run(rs.getLong(1),
                rs.getString(2), rs.getLong(3), rs.getString(4), rs.getObject(5, Long.class), rs.getBoolean(6),
                rs.getBoolean(7), RunState.valueOf(rs.getString(8))))
                .stream().findFirst().orElseThrow(() -> notFound("process.not-found", runId));
    }

    private RunState currentState(long runId) {
        return RunState.valueOf(jdbc.queryForObject("select state from process_run where issue_id = :run",
                Map.of("run", runId), String.class));
    }

    private Step step(long issueId) {
        return jdbc.query("""
                select ps.*, i.summary, p.key || '-' || i.number as key from process_step ps
                join issue i on i.id = ps.issue_id join project p on p.id = i.project_id
                where ps.issue_id = :id""", Map.of("id", issueId), (rs, n) -> new Step(rs.getLong("issue_id"),
                rs.getLong("run_issue_id"), rs.getInt("position"), rs.getObject("planned_assignee_user_id", Long.class),
                rs.getObject("planned_assignee_group_id", Long.class), rs.getBoolean("hidden"),
                rs.getObject("duration_hours", Integer.class), StepState.valueOf(rs.getString("state")),
                escalation(rs.getString("escalation")), instant(rs, "due_at"), rs.getString("summary"),
                rs.getString("key"))).stream().findFirst().orElseThrow();
    }

    /** The initiator, or the project administrators when the initiator is deactivated. */
    private List<Long> responsible(Run run) {
        if (run.initiatorId() != null && run.initiatorActive()) {
            return List.of(run.initiatorId());
        }
        return permissions.usersWith(run.projectId(), ProjectPermission.ADMINISTER_PROJECT);
    }

    /** "Step 3 (KEY-12)" in the history of the run; a hidden step without its summary. */
    private static String label(Step step) {
        return "Step " + step.position() + " (" + step.key() + ")";
    }

    private static String reasonText(Escalation reason) {
        return switch (reason) {
            case REJECTED -> "rejected";
            case TEST_FAILED -> "the test failed";
            case OVERDUE -> "the deadline passed";
        };
    }

    /** The resolution Done (selectable, by name), else the first successful one. */
    private Long doneResolution() {
        List<Resolution> all = resolutions.findAllOrdered();
        return all.stream().filter(r -> "done".equalsIgnoreCase(r.getName())).map(Resolution::getId).findFirst()
                .or(() -> all.stream().filter(Resolution::isSuccessful).map(Resolution::getId).findFirst())
                .orElse(null);
    }

    /** The resolution Won't Fix, else the first one that is not successful. */
    private Long wontFixResolution() {
        List<Resolution> all = resolutions.findAllOrdered();
        return all.stream().filter(r -> r.getName().toLowerCase(java.util.Locale.ROOT).startsWith("won"))
                .map(Resolution::getId).findFirst()
                .or(() -> all.stream().filter(r -> !r.isSuccessful() && r.isSelectable()).map(Resolution::getId)
                        .findFirst())
                .orElse(null);
    }

    private static Escalation escalation(String value) {
        return value == null ? null : Escalation.valueOf(value);
    }

    private static UserRef user(ResultSet rs, String prefix) throws SQLException {
        Long id = rs.getObject(prefix + "_id", Long.class);
        return id == null ? null : new UserRef(id, rs.getString(prefix + "_username"), rs.getString(prefix + "_name"));
    }

    private static GroupRef group(ResultSet rs, String prefix) throws SQLException {
        Long id = rs.getObject(prefix + "_id", Long.class);
        return id == null ? null : new GroupRef(id, rs.getString(prefix + "_name"));
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp t = rs.getTimestamp(column);
        return t == null ? null : t.toInstant();
    }
}
