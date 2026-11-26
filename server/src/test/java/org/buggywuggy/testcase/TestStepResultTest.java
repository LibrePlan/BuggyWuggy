/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.buggywuggy.testcase.TestCaseDtos.Outcome;
import org.junit.jupiter.api.Test;

/** The completion rule works from the properties of a result, not from a fixed list. */
class TestStepResultTest {

    /** States that do not exist (yet): a later BLOCKED and SKIPPED. */
    private enum Later implements TestStepState {
        BLOCKED(false, false),
        SKIPPED(true, false);

        private final boolean isFinal;
        private final boolean failsRun;

        Later(boolean isFinal, boolean failsRun) {
            this.isFinal = isFinal;
            this.failsRun = failsRun;
        }

        @Override
        public boolean isFinal() {
            return isFinal;
        }

        @Override
        public boolean failsRun() {
            return failsRun;
        }
    }

    @Test
    void aRunIsCompleteWhenEveryResultIsFinal() {
        assertThat(TestStepResult.outcome(List.of(TestStepResult.PASSED, TestStepResult.NOT_RUN))).isNull();
        assertThat(TestStepResult.outcome(List.of(TestStepResult.PASSED, TestStepResult.PASSED)))
                .isEqualTo(Outcome.PASSED);
        assertThat(TestStepResult.outcome(List.of(TestStepResult.PASSED, TestStepResult.FAILED)))
                .isEqualTo(Outcome.FAILED);
    }

    @Test
    void aNewStateNeedsNoChangeToTheRule() {
        List<TestStepState> blocked = List.of(TestStepResult.PASSED, Later.BLOCKED);
        assertThat(TestStepResult.outcome(blocked)).as("not final keeps the run incomplete").isNull();
        List<TestStepState> skipped = List.of(TestStepResult.PASSED, Later.SKIPPED);
        assertThat(TestStepResult.outcome(skipped)).isEqualTo(Outcome.PASSED);
    }
}
