/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.testcase.TestCaseDtos.SetStepResultRequest;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseRequest;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseResponse;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseSummary;
import org.buggywuggy.testcase.TestCaseDtos.TestRunResponse;
import org.buggywuggy.testcase.TestCaseDtos.TestStepResultResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Test cases of a project and the steps of test runs (docs/plan-test-runs.md, "REST API"). */
@RestController
public class TestCaseController {

    private final TestCaseService testCases;
    private final TestRunService runs;

    public TestCaseController(TestCaseService testCases, TestRunService runs) {
        this.testCases = testCases;
        this.runs = runs;
    }

    @GetMapping("/api/v1/projects/{projectKey}/test-cases")
    public List<TestCaseSummary> list(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @RequestParam(defaultValue = "false") boolean archived) {
        return testCases.list(user, projectKey, archived);
    }

    @PostMapping("/api/v1/projects/{projectKey}/test-cases")
    @ResponseStatus(HttpStatus.CREATED)
    public TestCaseResponse create(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @Valid @RequestBody TestCaseRequest request) {
        return testCases.create(user, projectKey, request);
    }

    @GetMapping("/api/v1/projects/{projectKey}/test-cases/{id}")
    public TestCaseResponse get(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id) {
        return testCases.get(user, projectKey, id);
    }

    @PutMapping("/api/v1/projects/{projectKey}/test-cases/{id}")
    public TestCaseResponse update(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id, @Valid @RequestBody TestCaseRequest request) {
        return testCases.update(user, projectKey, id, request);
    }

    @PostMapping("/api/v1/projects/{projectKey}/test-cases/{id}/archive")
    public TestCaseResponse archive(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id) {
        return testCases.setArchived(user, projectKey, id, true);
    }

    @PostMapping("/api/v1/projects/{projectKey}/test-cases/{id}/unarchive")
    public TestCaseResponse unarchive(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id) {
        return testCases.setArchived(user, projectKey, id, false);
    }

    @DeleteMapping("/api/v1/projects/{projectKey}/test-cases/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String projectKey,
            @PathVariable long id) {
        testCases.delete(user, projectKey, id);
    }

    /** The projects where the user may add test cases, e.g. as the target of a copy. */
    @GetMapping("/api/v1/test-case-projects")
    public List<org.buggywuggy.issue.IssueDtos.ProjectRef> targetProjects(
            @AuthenticationPrincipal BuggyWuggyPrincipal user) {
        return testCases.targetProjects(user);
    }

    @GetMapping("/api/v1/test-step-results")
    public List<TestStepResultResponse> stepResults() {
        return Arrays.stream(TestStepResult.values())
                .map(r -> new TestStepResultResponse(r.name(), r.isFinal(), r.failsRun())).toList();
    }

    @GetMapping("/api/v1/issues/{idOrKey}/test-steps")
    public TestRunResponse steps(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey) {
        return runs.get(user, idOrKey);
    }

    @PutMapping("/api/v1/issues/{idOrKey}/test-steps/{stepId}")
    public TestRunResponse setResult(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String idOrKey, @PathVariable long stepId, @Valid @RequestBody SetStepResultRequest request) {
        return runs.setResult(user, idOrKey, stepId, request);
    }
}
