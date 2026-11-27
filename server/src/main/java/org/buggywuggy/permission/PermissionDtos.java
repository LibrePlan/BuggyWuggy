/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.permission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.issue.IssueDtos.ProjectRef;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.user.UserDtos.UserRef;

/** Request and response bodies of permission schemes, project roles and the access check. */
public final class PermissionDtos {

    private PermissionDtos() {
    }

    // --- permission schemes ----------------------------------------------------------

    /** A grant of a scheme; {@code holderId} and {@code holderName} for roles, groups and users. */
    public record Grant(long id, ProjectPermission permission, HolderType holderType, @ApiNullable Long holderId,
            @ApiNullable String holderName) {
    }

    public record SchemeSummary(long id, String name, @ApiNullable String description, boolean isDefault,
            List<ProjectRef> projects, @ApiNullable Instant updatedAt, @ApiNullable UserRef updatedBy) {
    }

    public record SchemeResponse(long id, String name, @ApiNullable String description, boolean isDefault,
            List<ProjectRef> projects, List<Grant> grants, @ApiNullable Instant updatedAt,
            @ApiNullable UserRef updatedBy) {
    }

    /** A new scheme, empty or as a copy of {@code copyOfId}. */
    public record CreateSchemeRequest(@NotBlank @Size(max = 255) String name, @Size(max = 2000) String description,
            Long copyOfId) {
    }

    /** Partial update; {@code makeDefault} true makes it the scheme of new projects. */
    public record UpdateSchemeRequest(@Size(min = 1, max = 255) String name, @Size(max = 2000) String description,
            Boolean makeDefault) {
    }

    public record GrantRequest(@NotNull ProjectPermission permission, @NotNull HolderType holderType, Long holderId) {
    }

    // --- project roles ---------------------------------------------------------------

    /** A project role with how many projects use it and how many people and groups are in it. */
    public record RoleResponse(long id, String name, @ApiNullable String description, boolean builtIn,
            int projects, int members, @ApiNullable Instant updatedAt, @ApiNullable UserRef updatedBy) {
    }

    public record RoleRequest(@NotBlank @Size(max = 255) String name, @Size(max = 2000) String description) {
    }

    // --- access check ----------------------------------------------------------------

    /** How a permission reaches a user. {@code role} and {@code group} as far as they apply. */
    public record AccessSource(SourceKind kind, @ApiNullable String role, @ApiNullable String group) {
    }

    public enum SourceKind {
        ROLE, GROUP, USER, PROJECT_LEAD, ANYONE_LOGGED_IN, GLOBAL_ADMINISTRATOR
    }

    /** One permission: whether the user has it and why, and which roles would give it. */
    public record PermissionAccess(ProjectPermission permission, boolean granted, List<AccessSource> sources,
            List<String> rolesThatGive) {
    }

    public record AccessResponse(UserRef user, boolean active, String schemeName,
            List<PermissionAccess> permissions) {
    }
}
