/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

/**
 * The result of one step of a test run (docs/plan-test-runs.md, "Step results are open for
 * extension"). The completion rule and the UI work only from {@link #isFinal()} and
 * {@link #failsRun()}: a new state is one value here plus a migration that widens the check
 * constraint {@code issue_test_step_result_ck}.
 */
public enum TestStepResult implements TestStepState {
    NOT_RUN(false, false),
    PASSED(true, false),
    FAILED(true, true);

    private final boolean isFinal;
    private final boolean failsRun;

    TestStepResult(boolean isFinal, boolean failsRun) {
        this.isFinal = isFinal;
        this.failsRun = failsRun;
    }

    /**
     * The outcome of a run with these step results: null while a step is not final, otherwise
     * FAILED when a step fails the run and PASSED when none does.
     */
    public static TestCaseDtos.Outcome outcome(java.util.Collection<? extends TestStepState> results) {
        if (!results.stream().allMatch(TestStepState::isFinal)) {
            return null;
        }
        return results.stream().anyMatch(TestStepState::failsRun) ? TestCaseDtos.Outcome.FAILED : TestCaseDtos.Outcome.PASSED;
    }

    /** Counts as run: a run is complete when every step has a final result. */
    @Override
    public boolean isFinal() {
        return isFinal;
    }

    /** A complete run with such a step has the outcome FAILED. */
    @Override
    public boolean failsRun() {
        return failsRun;
    }
}
