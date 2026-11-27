/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.issue.IssueDtos.StatusRef;
import org.buggywuggy.user.UserDtos.GroupRef;
import org.buggywuggy.user.UserDtos.UserRef;

/** Requests and responses of processes (docs/plan-processes.md, "REST API"). */
public final class ProcessDtos {

    /** The longest duration of a step: a year, in hours. */
    public static final int MAX_DURATION_HOURS = 24 * 366;

    private ProcessDtos() {
    }

    // --- definitions ---------------------------------------------------------------------

    /**
     * A step of a definition. {@code waitsFor}: the indexes (from 0) of the steps in the same
     * request it waits for; empty for a step that starts right away. {@code userId} for kind
     * {@code USER}, {@code groupId} for {@code GROUP}, {@code roleId} for {@code ROLE}; ignored
     * for the other kinds. {@code key}:
     * unique in the definition ({@link StepKeys}); made from the summary when left out.
     */
    public record DefinitionStepRequest(
            @Size(max = StepKeys.MAX_LENGTH) String key,
            @NotBlank @Size(max = 255) String summary,
            @Size(max = 100_000) String description,
            @NotNull AssigneeKind assigneeKind,
            Long userId,
            Long groupId,
            Long roleId,
            Boolean hidden,
            @Positive @Max(MAX_DURATION_HOURS) Integer durationHours,
            Long testCaseId,
            @Size(max = 100) List<@NotNull Integer> waitsFor) {
    }

    public record DefinitionRequest(
            @NotBlank @Size(max = 255) String name,
            @Size(max = 100_000) String description,
            Boolean autoResolve,
            @NotNull @Size(min = 1, max = 100) List<@Valid @NotNull DefinitionStepRequest> steps) {
    }

    public record TestCaseRef(long id, String name) {
    }

    /** A project role. */
    public record RoleRef(long id, String name) {
    }

    /**
     * The members of a role in a project that can get a step (docs/plan-process-roles.md): one
     * gets it without asking; with several, one of them is chosen; with none, anyone is chosen.
     * {@code notAssignable}: active users and groups in the role that do not count, because they
     * may not be assigned issues in the project (so the role is not empty, only not usable).
     */
    public record ProcessRoleMembers(RoleRef role, List<UserRef> users, List<GroupRef> groups,
            int notAssignable) {
    }

    /** {@code waitsFor}: the indexes (from 0) of the steps it waits for. */
    public record DefinitionStep(long id, String key, String summary, @ApiNullable String description,
            AssigneeKind assigneeKind, @ApiNullable UserRef user, @ApiNullable GroupRef group,
            @ApiNullable RoleRef role, boolean hidden,
            @ApiNullable Integer durationHours, @ApiNullable TestCaseRef testCase, List<Integer> waitsFor) {
    }

    /** {@code runs}: all runs; {@code activeRuns}: those still running or escalated. */
    public record DefinitionResponse(long id, String name, @ApiNullable String description, boolean autoResolve,
            boolean archived, int runs, int activeRuns, List<DefinitionStep> steps, @ApiNullable UserRef createdBy,
            Instant createdAt, Instant updatedAt) {
    }

    public record DefinitionSummary(long id, String name, @ApiNullable String description, boolean autoResolve,
            boolean archived, int steps, int runs, int activeRuns) {
    }

    // --- runs ----------------------------------------------------------------------------

    /**
     * A step in the process view. Without access ({@code accessible} false) only position,
     * state, depth and dependencies are given. {@code planned}: the step waits, so
     * {@code assignee} / {@code group} are who will do it. {@code depth}: the longest chain of
     * steps it waits for; {@code waitsFor}: the positions of those steps. {@code role}: the
     * project role the step was given through, until it is reassigned.
     */
    public record ProcessStepView(int position, boolean accessible, @ApiNullable String key,
            @ApiNullable String summary, StepState state, @ApiNullable Escalation escalation,
            @ApiNullable StatusRef status, @ApiNullable UserRef assignee, @ApiNullable GroupRef group,
            @ApiNullable RoleRef role, boolean planned, boolean hidden, boolean testRun, @ApiNullable Instant activatedAt,
            @ApiNullable Instant dueAt, @ApiNullable Instant doneAt, @ApiNullable Instant escalatedAt, int depth,
            List<Integer> waitsFor) {
    }

    /**
     * The flow of a process run. {@code canManage}: the user may use the initiator's actions
     * (the initiator, or the project administrators when the initiator is deactivated).
     */
    public record ProcessView(String key, String name, RunState state, @ApiNullable UserRef initiator,
            boolean initiatorActive, boolean canManage, boolean autoResolve, @ApiNullable Instant completedAt,
            @ApiNullable Long definitionId, List<ProcessStepView> steps) {
    }

    public record ReassignRequest(Long userId, Long groupId) {
    }

    public record SkipRequest(@Size(max = 1000) String reason) {
    }

    /** {@code dueAt} null removes the deadline. */
    public record DeadlineRequest(Instant dueAt) {
    }

    /**
     * A step added to a running process. {@code waitsFor}: keys of steps of the run;
     * {@code assigneeKind} USER, GROUP, INITIATOR or ROLE. For ROLE, {@code userId} or
     * {@code groupId} is the member chosen when the role has more than one, or anyone when it
     * has none.
     */
    public record AddStepRequest(
            @NotBlank @Size(max = 255) String summary,
            @Size(max = 100_000) String description,
            @NotNull AssigneeKind assigneeKind,
            Long userId,
            Long groupId,
            Long roleId,
            Boolean hidden,
            @Positive @Max(MAX_DURATION_HOURS) Integer durationHours,
            @Size(max = 100) List<@NotBlank String> waitsFor) {
    }
}
