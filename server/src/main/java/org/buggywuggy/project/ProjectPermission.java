/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.project;

/** Project-level permissions, granted through a project's permission scheme. */
public enum ProjectPermission {
    BROWSE_PROJECT,
    CREATE_ISSUE,
    EDIT_ISSUE,
    DELETE_ISSUE,
    ASSIGN_ISSUE,
    ASSIGNABLE_USER,
    TRANSITION_ISSUE,
    ADD_COMMENT,
    EDIT_ALL_COMMENTS,
    EDIT_OWN_COMMENTS,
    DELETE_ALL_COMMENTS,
    DELETE_OWN_COMMENTS,
    CREATE_ATTACHMENT,
    DELETE_ALL_ATTACHMENTS,
    DELETE_OWN_ATTACHMENTS,
    LINK_ISSUE,
    MANAGE_WATCHERS,
    ADMINISTER_PROJECT,
    /** Budget manager: the budget, the cost rates and "time required" of a project; sees costs. */
    MANAGE_BUDGET,
    /**
     * Sees every restricted issue of the project, and may restrict issues and choose their
     * viewers (docs/plan-processes.md, "Restricted issues").
     */
    VIEW_RESTRICTED_ISSUES,
    /** Test creator: creates, edits, archives and deletes the project's test cases (docs/plan-test-runs.md). */
    MANAGE_TESTS,
    /** Process creator: creates, edits, archives and deletes the project's process definitions (docs/plan-processes.md). */
    MANAGE_PROCESSES
}
