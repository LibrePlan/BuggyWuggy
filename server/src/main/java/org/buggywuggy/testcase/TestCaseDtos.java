/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.user.UserDtos.UserRef;

/** Requests and responses of test cases and test runs (docs/plan-test-runs.md). */
public final class TestCaseDtos {

    private TestCaseDtos() {
    }

    public enum Outcome { PASSED, FAILED }

    public record TestCaseStep(@ApiNullable Long id, String action, @ApiNullable String expectedResult) {
    }

    /** One line of the Tests tab. */
    public record TestCaseSummary(long id, String name, boolean autoResolve, boolean archived, int steps,
            int runs, @ApiNullable Outcome lastOutcome, @ApiNullable Instant lastRunAt) {
    }

    public record TestCaseResponse(long id, String name, @ApiNullable String description, boolean autoResolve,
            boolean archived, int runs, List<TestCaseStep> steps, @ApiNullable UserRef createdBy,
            Instant createdAt, Instant updatedAt) {
    }

    public record TestCaseStepRequest(@NotBlank @Size(max = 20_000) String action,
            @Size(max = 20_000) String expectedResult) {
    }

    /** Creates a test case or saves it with all its steps at once. */
    public record TestCaseRequest(@NotBlank @Size(max = 255) String name, @Size(max = 100_000) String description,
            Boolean autoResolve, @NotNull @Size(min = 1, max = 500) List<@Valid @NotNull TestCaseStepRequest> steps) {
    }

    /** A possible step result, for the UI and API clients (lookups). */
    public record TestStepResultResponse(String name, boolean isFinal, boolean failsRun) {
    }

    public record TestRunStep(long id, int position, String action, @ApiNullable String expectedResult,
            String result, @ApiNullable String note, @ApiNullable UserRef resultBy, @ApiNullable Instant resultAt) {
    }

    /** The steps of a run with its outcome; {@code canRecord}: the user may set results now. */
    public record TestRunResponse(@ApiNullable Long testCaseId, String testCaseName, boolean autoResolve,
            @ApiNullable Outcome outcome, @ApiNullable Instant completedAt, boolean canRecord,
            List<TestRunStep> steps) {
    }

    public record SetStepResultRequest(@NotBlank String result, @Size(max = 20_000) String note) {
    }
}
