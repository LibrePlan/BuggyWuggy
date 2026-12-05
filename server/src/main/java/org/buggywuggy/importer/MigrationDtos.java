/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.importer.ImportDtos.LabelRule;
import org.buggywuggy.importer.ImportJobs.JobResponse;
import org.buggywuggy.user.UserDtos.UserRef;

/**
 * Requests and responses of server migrations (docs/plan-server-import.md). The token is never
 * part of a response.
 */
public final class MigrationDtos {

    private MigrationDtos() {
    }

    public enum MigrationStatus { ACTIVE, FINISHED }

    /** Where a project of the server stands, from its last job. */
    public enum MigrationProjectState { NOT_STARTED, WAITING, RUNNING, DONE, DONE_WITH_WARNINGS, FAILED, SKIPPED }

    public record CreateMigrationRequest(@NotBlank @Size(max = 40) String kind, @NotBlank @Size(max = 500) String url,
            @Size(max = 500) String token, @Size(max = 200) String name, Boolean createProjects) {
    }

    public record UpdateMigrationRequest(@Size(max = 200) String name, Boolean createProjects, Long issueTypeId,
            Boolean matchUsernames) {
    }

    public record MigrationTokenRequest(@NotBlank @Size(max = 500) String token) {
    }

    /**
     * Where a project goes: an existing project ({@code targetProjectId}), else a new one with
     * {@code newKey} and {@code newName}, {@code restricted} for only its own people.
     */
    public record UpdateMigrationProjectRequest(Long targetProjectId, @Size(max = 10) String newKey,
            @Size(max = 255) String newName, Boolean restricted, Boolean skipped) {
    }

    public record MigrationImportRequest(@NotNull @Size(min = 1, max = 1000) List<Long> projectIds) {
    }

    public record MigrationTotals(int projects, int done, int failed, int waiting, int running, int notStarted,
            int skipped, long issuesImported) {
    }

    public record MigrationSummary(long id, String kind, String name, String baseUrl, MigrationStatus status,
            MigrationTotals totals, Instant createdAt, @ApiNullable Instant lastActivity) {
    }

    public record MigrationProject(long id, String path, String name, @ApiNullable String description,
            @ApiNullable String htmlUrl, boolean sourcePrivate, boolean hasIssues, int openIssues, boolean gone,
            @ApiNullable Long targetProjectId, @ApiNullable String targetProjectKey,
            @ApiNullable String targetProjectName, @ApiNullable String newKey, @ApiNullable String newName,
            boolean restricted, boolean skipped, MigrationProjectState state, @ApiNullable Integer queuePosition,
            @ApiNullable JobResponse lastJob, int jobs) {
    }

    public record MigrationResponse(long id, String kind, String name, String url, String baseUrl,
            @ApiNullable String version, MigrationStatus status, boolean withToken, boolean tokenAvailable,
            @ApiNullable Instant tokenExpiresAt, boolean tokenStored, boolean keyAvailable, boolean createProjects,
            @ApiNullable Long issueTypeId, boolean matchUsernames, @ApiNullable String createdBy, Instant createdAt,
            @ApiNullable Instant finishedAt, MigrationTotals totals, List<MigrationProject> projects,
            @ApiNullable JobResponse relinkJob, int pendingLinks) {
    }

    public record MigrationLabel(String name, int issues, LabelRule rule) {
    }

    public record MigrationUser(String sourceId, String login, @ApiNullable String name, @ApiNullable UserRef user) {
    }

    public record MigrationMapping(List<MigrationLabel> labels, List<MigrationUser> users) {
    }

    /** Changes for the next imports; {@code users} maps a person of the source to an account. */
    public record UpdateMigrationMappingRequest(Map<String, @Valid LabelRule> labels, Map<String, Long> users) {
    }
}
