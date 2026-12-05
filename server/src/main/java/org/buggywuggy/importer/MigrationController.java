/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer;

import jakarta.validation.Valid;
import java.util.List;
import org.buggywuggy.importer.MigrationDtos.CreateMigrationRequest;
import org.buggywuggy.importer.MigrationDtos.MigrationImportRequest;
import org.buggywuggy.importer.MigrationDtos.MigrationMapping;
import org.buggywuggy.importer.MigrationDtos.MigrationResponse;
import org.buggywuggy.importer.MigrationDtos.MigrationSummary;
import org.buggywuggy.importer.MigrationDtos.MigrationTokenRequest;
import org.buggywuggy.importer.MigrationDtos.UpdateMigrationMappingRequest;
import org.buggywuggy.importer.MigrationDtos.UpdateMigrationRequest;
import org.buggywuggy.importer.MigrationDtos.UpdateMigrationProjectRequest;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Server migrations: all projects of one server, imported one at a time (docs/plan-server-import.md). */
@RestController
@RequestMapping("/api/v1/admin/import/migrations")
public class MigrationController {

    private final ImportMigrations migrations;

    public MigrationController(ImportMigrations migrations) {
        this.migrations = migrations;
    }

    @GetMapping
    public List<MigrationSummary> list() {
        return migrations.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MigrationResponse create(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody CreateMigrationRequest request) {
        return migrations.create(user, request);
    }

    @GetMapping("/{id}")
    public MigrationResponse get(@PathVariable long id) {
        return migrations.get(id);
    }

    @PutMapping("/{id}")
    public MigrationResponse update(@PathVariable long id, @Valid @RequestBody UpdateMigrationRequest request) {
        return migrations.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        migrations.delete(id);
    }

    @PostMapping("/{id}/refresh")
    public MigrationResponse refresh(@PathVariable long id) {
        return migrations.refresh(id);
    }

    @PutMapping("/{id}/token")
    public MigrationResponse setToken(@PathVariable long id, @Valid @RequestBody MigrationTokenRequest request) {
        return migrations.setToken(id, request.token());
    }

    @DeleteMapping("/{id}/token")
    public MigrationResponse forgetToken(@PathVariable long id) {
        return migrations.forgetToken(id);
    }

    @PostMapping("/{id}/finish")
    public MigrationResponse finish(@PathVariable long id) {
        return migrations.finish(id);
    }

    @PutMapping("/{id}/projects/{projectId}")
    public MigrationResponse updateProject(@PathVariable long id, @PathVariable long projectId,
            @Valid @RequestBody UpdateMigrationProjectRequest request) {
        return migrations.updateProject(id, projectId, request);
    }

    @PostMapping("/{id}/import")
    public MigrationResponse enqueue(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable long id,
            @Valid @RequestBody MigrationImportRequest request) {
        return migrations.enqueue(user, id, request.projectIds());
    }

    @PostMapping("/{id}/projects/{projectId}/dequeue")
    public MigrationResponse dequeue(@PathVariable long id, @PathVariable long projectId) {
        return migrations.dequeue(id, projectId);
    }

    @PostMapping("/{id}/relink")
    public MigrationResponse relink(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable long id) {
        return migrations.relink(user, id);
    }

    @GetMapping("/{id}/mapping")
    public MigrationMapping mapping(@PathVariable long id) {
        return migrations.mapping(id);
    }

    @PutMapping("/{id}/mapping")
    public MigrationMapping updateMapping(@PathVariable long id, @Valid @RequestBody UpdateMigrationMappingRequest request) {
        return migrations.updateMapping(id, request);
    }
}
