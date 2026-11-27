/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import jakarta.validation.Valid;
import java.util.List;
import org.buggywuggy.process.ProcessDtos.AddStepRequest;
import org.buggywuggy.process.ProcessDtos.DeadlineRequest;
import org.buggywuggy.process.ProcessDtos.DefinitionRequest;
import org.buggywuggy.process.ProcessDtos.DefinitionResponse;
import org.buggywuggy.process.ProcessDtos.DefinitionSummary;
import org.buggywuggy.process.ProcessDtos.ProcessView;
import org.buggywuggy.process.ProcessDtos.ReassignRequest;
import org.buggywuggy.process.ProcessDtos.SkipRequest;
import org.buggywuggy.security.BuggyWuggyPrincipal;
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

/** Process definitions and runs (docs/plan-processes.md, "REST API"). */
@RestController
public class ProcessController {

    private final ProcessDefinitionService definitions;
    private final ProcessEngine engine;
    private final ProcessRoles roles;
    private final org.buggywuggy.project.ProjectService projects;

    public ProcessController(ProcessDefinitionService definitions, ProcessEngine engine, ProcessRoles roles,
            org.buggywuggy.project.ProjectService projects) {
        this.roles = roles;
        this.projects = projects;
        this.definitions = definitions;
        this.engine = engine;
    }

    /**
     * The members of a project role that can get a process step: for the start dialog and
     * <em>Add step</em> (docs/plan-process-roles.md). Needs <em>Browse project</em>.
     */
    @GetMapping("/api/v1/projects/{projectKey}/process-roles/{roleId}/members")
    public ProcessDtos.ProcessRoleMembers roleMembers(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long roleId) {
        return roles.members(projects.access(user, projectKey)
                .require(org.buggywuggy.project.ProjectPermission.BROWSE_PROJECT).projectId(), roleId);
    }

    @GetMapping("/api/v1/projects/{projectKey}/process-definitions")
    public List<DefinitionSummary> list(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @RequestParam(defaultValue = "false") boolean archived) {
        return definitions.list(user, projectKey, archived);
    }

    @PostMapping("/api/v1/projects/{projectKey}/process-definitions")
    @ResponseStatus(HttpStatus.CREATED)
    public DefinitionResponse create(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @Valid @RequestBody DefinitionRequest request) {
        return definitions.create(user, projectKey, request);
    }

    @GetMapping("/api/v1/projects/{projectKey}/process-definitions/{id}")
    public DefinitionResponse get(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id) {
        return definitions.get(user, projectKey, id);
    }

    @PutMapping("/api/v1/projects/{projectKey}/process-definitions/{id}")
    public DefinitionResponse update(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id, @Valid @RequestBody DefinitionRequest request) {
        return definitions.update(user, projectKey, id, request);
    }

    @PostMapping("/api/v1/projects/{projectKey}/process-definitions/{id}/archive")
    public DefinitionResponse archive(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id) {
        return definitions.setArchived(user, projectKey, id, true);
    }

    @PostMapping("/api/v1/projects/{projectKey}/process-definitions/{id}/unarchive")
    public DefinitionResponse unarchive(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id) {
        return definitions.setArchived(user, projectKey, id, false);
    }

    @DeleteMapping("/api/v1/projects/{projectKey}/process-definitions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String projectKey,
            @PathVariable long id) {
        definitions.delete(user, projectKey, id);
    }

    /** The flow of the process of the issue: the process issue or one of its steps. */
    @GetMapping("/api/v1/issues/{idOrKey}/process")
    public ProcessView view(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey) {
        return engine.view(user, idOrKey);
    }

    @PostMapping("/api/v1/issues/{idOrKey}/process/steps/{stepKey}/reopen")
    public ProcessView reopen(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @PathVariable String stepKey) {
        return engine.reopen(user, idOrKey, stepKey);
    }

    @PostMapping("/api/v1/issues/{idOrKey}/process/steps/{stepKey}/reassign")
    public ProcessView reassign(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @PathVariable String stepKey, @Valid @RequestBody ReassignRequest request) {
        return engine.reassign(user, idOrKey, stepKey, request);
    }

    @PostMapping("/api/v1/issues/{idOrKey}/process/steps/{stepKey}/skip")
    public ProcessView skip(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @PathVariable String stepKey, @Valid @RequestBody(required = false) SkipRequest request) {
        return engine.skip(user, idOrKey, stepKey, request);
    }

    @PostMapping("/api/v1/issues/{idOrKey}/process/steps/{stepKey}/deadline")
    public ProcessView deadline(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @PathVariable String stepKey, @Valid @RequestBody DeadlineRequest request) {
        return engine.deadline(user, idOrKey, stepKey, request);
    }

    @PostMapping("/api/v1/issues/{idOrKey}/process/steps")
    public ProcessView addStep(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @Valid @RequestBody AddStepRequest request) {
        return engine.addStep(user, idOrKey, request);
    }

    @PostMapping("/api/v1/issues/{idOrKey}/process/stop")
    public ProcessView stop(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey) {
        return engine.stop(user, idOrKey);
    }
}
