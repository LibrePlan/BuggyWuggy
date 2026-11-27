/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.buggywuggy.process.ProcessDtos.DefinitionResponse;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessImportCheckResponse;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessImportRequest;
import org.buggywuggy.process.ProcessTemplateDtos.SaveAsProcessTemplateRequest;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessTemplateContentResponse;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessTemplateRequest;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessTemplateResponse;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessTemplateSource;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

/** Export and import of process definitions, and the library of templates (docs/plan-process-templates.md). */
@RestController
public class ProcessTemplateController {

    private static final MediaType YAML = new MediaType("application", "yaml", StandardCharsets.UTF_8);

    private final ProcessTemplateService files;
    private final ProcessTemplateLibrary library;
    private final ProcessDefinitionService definitions;

    public ProcessTemplateController(ProcessTemplateService files, ProcessTemplateLibrary library,
            ProcessDefinitionService definitions) {
        this.files = files;
        this.library = library;
        this.definitions = definitions;
    }

    // --- export and import ---------------------------------------------------------------

    /** The definition as YAML, as a download named after it. */
    @GetMapping("/api/v1/projects/{projectKey}/process-definitions/{id}/export")
    public ResponseEntity<String> export(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id) {
        String yaml = files.export(user, projectKey, id);
        String name = StepKeys.fromSummary(definitions.get(user, projectKey, id).name()) + ".process.yaml";
        return ResponseEntity.ok().contentType(YAML)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(yaml);
    }

    @PostMapping("/api/v1/projects/{projectKey}/process-definitions/import/check")
    public ProcessImportCheckResponse check(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @Valid @RequestBody ProcessImportRequest request) {
        return files.check(user, projectKey, request);
    }

    @PostMapping("/api/v1/projects/{projectKey}/process-definitions/import")
    @ResponseStatus(HttpStatus.CREATED)
    public DefinitionResponse importNew(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @Valid @RequestBody ProcessImportRequest request) {
        return files.importNew(user, projectKey, request);
    }

    @PutMapping("/api/v1/projects/{projectKey}/process-definitions/{id}/import")
    public DefinitionResponse importReplace(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String projectKey, @PathVariable long id, @Valid @RequestBody ProcessImportRequest request) {
        return files.importReplace(user, projectKey, id, request);
    }

    // --- library ---------------------------------------------------------------------------

    /** {@code language}: of the shipped templates; the user's language when left out. */
    @GetMapping("/api/v1/process-templates")
    public List<ProcessTemplateResponse> templates(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @RequestParam(required = false) String language) {
        return library.list(user, language);
    }

    /** A shipped template in {@code language} (the user's language when left out). */
    @GetMapping("/api/v1/process-templates/shipped/{id}")
    public ProcessTemplateContentResponse shipped(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @PathVariable String id, @RequestParam(required = false) String language) {
        return library.content(user, ProcessTemplateSource.SHIPPED, id, language);
    }

    @GetMapping("/api/v1/process-templates/own/{id}")
    public ProcessTemplateContentResponse own(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String id) {
        return library.content(user, ProcessTemplateSource.OWN, id, null);
    }

    @PostMapping("/api/v1/admin/process-templates")
    @ResponseStatus(HttpStatus.CREATED)
    public ProcessTemplateResponse create(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody ProcessTemplateRequest request) {
        return library.create(user, request);
    }

    @PutMapping("/api/v1/admin/process-templates/{id}")
    public ProcessTemplateResponse update(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String id,
            @Valid @RequestBody ProcessTemplateRequest request) {
        return library.update(user, id, request);
    }

    @DeleteMapping("/api/v1/admin/process-templates/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        library.delete(id);
    }

    @PostMapping("/api/v1/admin/process-templates/from-definition")
    @ResponseStatus(HttpStatus.CREATED)
    public ProcessTemplateResponse saveDefinition(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody SaveAsProcessTemplateRequest request) {
        return library.saveDefinition(user, request.projectKey(), request.definitionId(), request.language());
    }

    @PostMapping("/api/v1/admin/process-templates/shipped/{id}/hide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(@PathVariable String id) {
        library.setHidden(id, true);
    }

    @PostMapping("/api/v1/admin/process-templates/shipped/{id}/show")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void show(@PathVariable String id) {
        library.setHidden(id, false);
    }
}
