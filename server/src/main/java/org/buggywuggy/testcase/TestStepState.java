/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

/** What the completion rule knows of a step result; a state added later only has to say these two things. */
public interface TestStepState {

    /** Counts as run: a run is complete when every step has a final result. */
    boolean isFinal();

    /** A complete run with such a step has the outcome FAILED. */
    boolean failsRun();
}
