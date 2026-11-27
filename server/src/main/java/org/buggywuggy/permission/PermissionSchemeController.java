/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.permission;

import jakarta.validation.Valid;
import java.util.List;
import org.buggywuggy.permission.PermissionDtos.AccessResponse;
import org.buggywuggy.permission.PermissionDtos.CreateSchemeRequest;
import org.buggywuggy.permission.PermissionDtos.GrantRequest;
import org.buggywuggy.permission.PermissionDtos.RoleRequest;
import org.buggywuggy.permission.PermissionDtos.RoleResponse;
import org.buggywuggy.permission.PermissionDtos.SchemeResponse;
import org.buggywuggy.permission.PermissionDtos.SchemeSummary;
import org.buggywuggy.permission.PermissionDtos.UpdateSchemeRequest;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Permission schemes and project roles (BuggyWuggy administrators: /api/v1/admin/** is
 * restricted in SecurityConfiguration), and the access check of a person in a project.
 */
@RestController
public class PermissionSchemeController {

    private final PermissionSchemeService schemes;
    private final AccessCheckService access;

    public PermissionSchemeController(PermissionSchemeService schemes, AccessCheckService access) {
        this.schemes = schemes;
        this.access = access;
    }

    @GetMapping("/api/v1/admin/permission-schemes")
    public List<SchemeSummary> list() {
        return schemes.list();
    }

    @PostMapping("/api/v1/admin/permission-schemes")
    @ResponseStatus(HttpStatus.CREATED)
    public SchemeResponse create(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody CreateSchemeRequest request) {
        return schemes.create(user, request);
    }

    @GetMapping("/api/v1/admin/permission-schemes/{id}")
    public SchemeResponse get(@PathVariable long id) {
        return schemes.get(id);
    }

    @PatchMapping("/api/v1/admin/permission-schemes/{id}")
    public SchemeResponse update(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable long id,
            @Valid @RequestBody UpdateSchemeRequest request) {
        return schemes.update(user, id, request);
    }

    @DeleteMapping("/api/v1/admin/permission-schemes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        schemes.delete(id);
    }

    @PostMapping("/api/v1/admin/permission-schemes/{id}/grants")
    public SchemeResponse addGrant(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable long id,
            @Valid @RequestBody GrantRequest request) {
        return schemes.addGrant(user, id, request);
    }

    @DeleteMapping("/api/v1/admin/permission-schemes/{id}/grants/{grantId}")
    public SchemeResponse removeGrant(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable long id,
            @PathVariable long grantId) {
        return schemes.removeGrant(user, id, grantId);
    }

    @GetMapping("/api/v1/admin/project-roles")
    public List<RoleResponse> roles() {
        return schemes.roles();
    }

    @PostMapping("/api/v1/admin/project-roles")
    @ResponseStatus(HttpStatus.CREATED)
    public RoleResponse createRole(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody RoleRequest request) {
        return schemes.createRole(user, request);
    }

    @PutMapping("/api/v1/admin/project-roles/{id}")
    public RoleResponse updateRole(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable long id,
            @Valid @RequestBody RoleRequest request) {
        return schemes.updateRole(user, id, request);
    }

    @DeleteMapping("/api/v1/admin/project-roles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRole(@PathVariable long id) {
        schemes.deleteRole(id);
    }

    @GetMapping("/api/v1/projects/{idOrKey}/access/{userId}")
    public AccessResponse check(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String idOrKey,
            @PathVariable long userId) {
        return access.check(user, idOrKey, userId);
    }
}
