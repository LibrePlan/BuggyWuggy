/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.issue;

import org.buggywuggy.common.ApiNullable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.buggywuggy.issue.IssueFieldStore.Named;
import org.buggywuggy.user.UserDtos.GroupRef;
import org.buggywuggy.user.UserDtos.UserRef;

/** Request and response bodies of the issue API. */
public final class IssueDtos {

    private IssueDtos() {
    }

    public static final String LABEL_PATTERN = "^\\S{1,255}$";

    // --- references ------------------------------------------------------------------

    public record ProjectRef(long id, String key, String name) {
    }

    public record IssueTypeRef(long id, String name, @ApiNullable String icon, int hierarchyLevel) {
        static IssueTypeRef of(IssueType t) {
            return new IssueTypeRef(t.getId(), t.getName(), t.getIcon(), t.getHierarchyLevel());
        }
    }

    public record StatusRef(long id, String name, Status.Category category) {
        static StatusRef of(Status s) {
            return new StatusRef(s.getId(), s.getName(), s.getCategory());
        }
    }

    public record PriorityRef(long id, String name, @ApiNullable String icon, @ApiNullable String color) {
        static PriorityRef of(Priority p) {
            return p == null ? null : new PriorityRef(p.getId(), p.getName(), p.getIcon(), p.getColor());
        }
    }

    public record ResolutionRef(long id, String name) {
        static ResolutionRef of(Resolution r) {
            return r == null ? null : new ResolutionRef(r.getId(), r.getName());
        }
    }

    /** Short reference to another issue (e.g. the parent). */
    public record IssueRef(long id, String key, String summary) {
    }

    /** A child issue: a sub-task of a standard issue, or an issue in an epic. */
    public record ChildIssueRef(long id, String key, String summary, IssueTypeRef issueType, StatusRef status) {
    }

    // --- issues ----------------------------------------------------------------------

    public record IssueResponse(
            long id, String key, ProjectRef project, IssueTypeRef issueType, StatusRef status,
            @ApiNullable PriorityRef priority, @ApiNullable ResolutionRef resolution, String summary,
            @ApiNullable String description, @ApiNullable UserRef reporter, @ApiNullable UserRef assignee,
            @ApiNullable UserRef creator, List<String> labels, List<Named> components,
            List<Named> affectsVersions, List<Named> fixVersions, @ApiNullable LocalDate dueDate,
            @ApiNullable IssueRef parent, List<ChildIssueRef> children,
            Instant createdAt, Instant updatedAt, @ApiNullable Instant resolvedAt, long version,
            @ApiNullable IssueOrigin origin, List<RemoteLink> remoteLinks,
            @ApiNullable IssueRef movedTo,
            org.buggywuggy.timetracking.TimeEntryService.CommentTimeInfo timeTracking,
            @ApiNullable GroupRef assigneeGroup, QueueActions queue, Restriction restriction, boolean testRun,
            @ApiNullable ProcessInfo process) {
    }

    /**
     * The process an issue is part of (docs/plan-processes.md): for a run ({@code run}) its name
     * and state; for a step also its own state, escalation, deadline and the steps it still waits
     * for. {@code canManage}: the user may use the initiator's actions.
     */
    public record ProcessInfo(String runKey, String processName, String runState, boolean run,
            @ApiNullable String stepState, @ApiNullable String escalation, @ApiNullable Instant dueAt,
            List<ProcessWaitingRef> waitingFor, boolean canManage) {
    }

    /** A step another step waits for; key and summary are null when the user may not see it. */
    public record ProcessWaitingRef(int position, @ApiNullable String key, @ApiNullable String summary) {
    }

    /** The user or group for a step whose assignee is chosen at the start of a process. */
    public record ProcessAssigneeRequest(@NotNull Long definitionStepId, Long userId, Long groupId) {
    }

    /**
     * Per-issue visibility. {@code restricted}: only the assignee, the assignee group, the viewers
     * and holders of View restricted issues see the issue. {@code canRestrict}: the user may change
     * that and the viewers. {@code parentHidden}: the issue has a parent the user may not see
     * ({@code parent} is then null); {@code hiddenChildren}: sub-tasks or epic issues left out.
     */
    public record Restriction(boolean restricted, boolean canRestrict, boolean parentHidden, int hiddenChildren) {
    }

    /**
     * Take and Release of an issue with an assignee group. {@code takeBlocked}: why the user
     * cannot take it ({@code NOT_MEMBER}, {@code NOT_ASSIGNABLE}, {@code ARCHIVED}), null when
     * Take is possible or not relevant (no group, or the user has it already).
     */
    public record QueueActions(boolean canTake, @ApiNullable TakeBlocker takeBlocked, boolean canRelease) {
    }

    public enum TakeBlocker { NOT_MEMBER, NOT_ASSIGNABLE, ARCHIVED }

    /** Where an imported issue came from: e.g. kind FORGEJO, key {@code owner/repo#12}. */
    public record IssueOrigin(String kind, @ApiNullable String baseUrl, String key, @ApiNullable String url) {
    }

    /** A link to something outside BuggyWuggy; {@code relation} is PULL_REQUEST or OTHER. */
    public record RemoteLink(long id, String url, String title, String relation, Instant createdAt) {
    }

    /**
     * An issue in a list or search result. {@code urgency} is TaskWarrior's urgency, null for a
     * resolved issue.
     */
    public record IssueSummaryResponse(long id, String key, ProjectRef project, String summary,
            IssueTypeRef issueType, StatusRef status, @ApiNullable PriorityRef priority,
            @ApiNullable ResolutionRef resolution, @ApiNullable UserRef assignee, Instant createdAt,
            Instant updatedAt, @ApiNullable Double urgency, @ApiNullable GroupRef assigneeGroup, boolean restricted,
            @ApiNullable TestProgress test) {

        public IssueSummaryResponse withUrgency(Double value) {
            return new IssueSummaryResponse(id, key, project, summary, issueType, status, priority, resolution,
                    assignee, createdAt, updatedAt, value, assigneeGroup, restricted, test);
        }

        public IssueSummaryResponse withTest(TestProgress value) {
            return new IssueSummaryResponse(id, key, project, summary, issueType, status, priority, resolution,
                    assignee, createdAt, updatedAt, urgency, assigneeGroup, restricted, value);
        }
    }

    /**
     * Progress of a test run (docs/plan-test-runs.md): steps with a final result, all steps, steps
     * that fail the run, and the outcome ({@code PASSED} or {@code FAILED}) once complete.
     */
    public record TestProgress(int run, int total, int failed, @ApiNullable String outcome) {
    }

    /**
     * {@code parent} (issue key or id) is required for sub-tasks and optional for standard
     * issues, where it must be an epic of the same project.
     */
    public record CreateIssueRequest(
            @NotBlank String project,
            @NotNull Long issueTypeId,
            String parent,
            @NotBlank @Size(max = 255) String summary,
            @Size(max = 100_000) String description,
            Long priorityId,
            Long assigneeId,
            Long reporterId,
            List<@Pattern(regexp = LABEL_PATTERN, message = "{validation.label.pattern}") String> labels,
            List<Long> componentIds,
            List<Long> affectsVersionIds,
            List<Long> fixVersionIds,
            LocalDate dueDate,
            Long assigneeGroupId,
            Long testCaseId,
            Long processDefinitionId,
            @Size(max = 100) List<@Valid ProcessAssigneeRequest> processAssignees) {
    }

    /**
     * Partial update: {@code null} fields are left unchanged; list fields replace the current
     * values. When {@code version} is given, the update fails with 409 if the issue has been
     * changed in the meantime.
     */
    /**
     * What an issue's type and parent may change to (docs/plan-issue-hierarchy-edit.md): every
     * issue type, allowed or not with the reason, and whether the parent may change.
     */
    public record HierarchyOptions(List<TypeOption> types, boolean parentChangeable,
            @ApiNullable String parentReason) {
    }

    public record TypeOption(IssueTypeRef type, boolean allowed, @ApiNullable String reason) {
    }

    public record UpdateIssueRequest(
            Long version,
            @Size(min = 1, max = 255) String summary,
            @Size(max = 100_000) String description,
            Long issueTypeId,
            String parent,
            Boolean clearParent,
            Long priorityId,
            Long assigneeId,
            Boolean unassign,
            Long reporterId,
            List<@Pattern(regexp = LABEL_PATTERN, message = "{validation.label.pattern}") String> labels,
            List<Long> componentIds,
            List<Long> affectsVersionIds,
            List<Long> fixVersionIds,
            LocalDate dueDate,
            Boolean clearDueDate,
            Long assigneeGroupId,
            Boolean clearAssigneeGroup) {

        boolean editsFields() {
            return summary != null || description != null || issueTypeId != null || priorityId != null
                    || changesHierarchy()
                    || labels != null || componentIds != null || affectsVersionIds != null || fixVersionIds != null
                    || dueDate != null || Boolean.TRUE.equals(clearDueDate);
        }

        boolean changesAssignee() {
            return assigneeId != null || Boolean.TRUE.equals(unassign);
        }

        boolean changesAssigneeGroup() {
            return assigneeGroupId != null || Boolean.TRUE.equals(clearAssigneeGroup);
        }

        boolean changesHierarchy() {
            return issueTypeId != null || parent != null || Boolean.TRUE.equals(clearParent);
        }
    }

    // --- workflow --------------------------------------------------------------------

    public record TransitionResponse(long id, String name, StatusRef to, boolean setsResolution) {
    }

    /**
     * {@code resolutionId} may only be given when moving to a done status; if omitted there,
     * the current or default resolution is used.
     */
    public record TransitionRequest(@NotNull Long transitionId, Long resolutionId, Long version) {
    }

    // --- lookups ---------------------------------------------------------------------

    public record IssueTypeResponse(long id, String name, @ApiNullable String description, @ApiNullable String icon, int hierarchyLevel) {
        static IssueTypeResponse of(IssueType t) {
            return new IssueTypeResponse(t.getId(), t.getName(), t.getDescription(), t.getIcon(),
                    t.getHierarchyLevel());
        }
    }

    public record PriorityResponse(long id, String name, @ApiNullable String description, @ApiNullable String icon,
            @ApiNullable String color,
            boolean isDefault) {
        static PriorityResponse of(Priority p) {
            return new PriorityResponse(p.getId(), p.getName(), p.getDescription(), p.getIcon(), p.getColor(),
                    p.isDefault());
        }
    }

    public record StatusResponse(long id, String name, @ApiNullable String description, Status.Category category) {
        static StatusResponse of(Status s) {
            return new StatusResponse(s.getId(), s.getName(), s.getDescription(), s.getCategory());
        }
    }

    /** {@code selectable}: false for resolutions only BuggyWuggy sets (Moved); not offered when resolving. */
    /** {@code successful}: counts as done for a process step; otherwise as a rejection. */
    public record ResolutionResponse(long id, String name, @ApiNullable String description, boolean isDefault,
            boolean selectable, boolean successful) {
        static ResolutionResponse of(Resolution r) {
            return new ResolutionResponse(r.getId(), r.getName(), r.getDescription(), r.isDefault(), r.isSelectable(),
                    r.isSuccessful());
        }
    }

    // --- moving to another project ------------------------------------------------------

    /**
     * Why an issue cannot be moved, if it cannot: {@code MOVED} (it is the stub of an issue that
     * moved), {@code ARCHIVED} (its project is archived),
     * {@code PERMISSION} (no right to delete issues in its project), {@code EPIC}, {@code SUBTASK},
     * {@code HAS_SUBTASKS}, or {@code NO_TARGETS} (no other project where the user may create issues).
     */
    public enum MoveBlocker { MOVED, ARCHIVED, PERMISSION, EPIC, SUBTASK, HAS_SUBTASKS, NO_TARGETS }

    /** Whether the issue can be moved, and to which projects (not archived, with CREATE_ISSUE). */
    public record MoveOptions(boolean movable, @ApiNullable MoveBlocker blocker, List<ProjectRef> targets) {
    }

    /**
     * What changes when the issue moves to a project: components and versions without a namesake
     * there are dropped, an assignee who cannot be assigned there is removed, and the issue leaves
     * its epic. For an issue that came by e-mail, {@code mailboxFrom} is the mailbox its answers
     * go through now, {@code mailboxTo} the one after the move: that of the new project, or the
     * same when the new project has no mailbox. Both null for other issues.
     */
    public record MovePreview(ProjectRef target, List<String> droppedComponents, List<String> droppedAffectsVersions,
            List<String> droppedFixVersions, @ApiNullable UserRef removedAssignee, @ApiNullable IssueRef leavesEpic,
            @ApiNullable String mailboxFrom, @ApiNullable String mailboxTo,
            @ApiNullable GroupRef removedAssigneeGroup, @ApiNullable StatusRef newStatus) {
    }

    /** {@code version}: the issue's version as the client saw it, to detect concurrent changes. */
    public record MoveIssueRequest(@NotBlank String project, @ApiNullable Long version) {
    }
}
