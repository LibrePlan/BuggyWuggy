/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

/**
 * Who does a step of a process definition: a fixed user, a group queue, whoever starts the
 * process, a user or group chosen in the start dialog, or a project role, resolved in the
 * project when the process starts (docs/plan-processes.md, docs/plan-process-roles.md).
 */
public enum AssigneeKind {
    USER, GROUP, INITIATOR, CHOSEN_AT_START, ROLE
}
