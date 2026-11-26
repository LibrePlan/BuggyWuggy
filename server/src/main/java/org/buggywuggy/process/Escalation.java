/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

/** Why a step escalated to the initiator. (docs/plan-processes.md) */
public enum Escalation {
    REJECTED, TEST_FAILED, OVERDUE
}
