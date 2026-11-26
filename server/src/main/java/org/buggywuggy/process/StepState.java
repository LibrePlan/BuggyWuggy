/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

/** The state of a step of a process run. (docs/plan-processes.md) */
public enum StepState {
    WAITING, ACTIVE, DONE, SKIPPED, ESCALATED
}
