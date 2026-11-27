/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.buggywuggy.backup.BackupDtos.BackupStatusResponse;
import org.buggywuggy.backup.BackupDtos.RestoreCheckResponse;
import org.buggywuggy.backup.BackupDtos.StartRestoreRequest;
import org.buggywuggy.backup.Maintenance.MaintenanceResponse;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Backup and restore for administrators ({@code /api/v1/admin/**}), and the progress of a
 * restore for everyone ({@code /api/v1/maintenance}, also while the rest of the API answers 503).
 */
@RestController
public class BackupController {

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")
            .withZone(ZoneOffset.UTC);

    private final BackupService backups;
    private final RestoreService restores;
    private final Maintenance maintenance;
    private final java.time.Clock clock;

    public BackupController(BackupService backups, RestoreService restores, Maintenance maintenance,
            java.time.Clock clock) {
        this.backups = backups;
        this.restores = restores;
        this.maintenance = maintenance;
        this.clock = clock;
    }

    /** The backup zip, streamed to the browser as it is made. */
    @GetMapping("/api/v1/admin/backup")
    public void backup(@AuthenticationPrincipal BuggyWuggyPrincipal user, HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        String host = request.getServerName().replaceAll("[^A-Za-z0-9.-]", "");
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"buggywuggy-" + host + "-" + FILE_TIME.format(clock.instant()) + ".zip\"");
        response.setHeader("Cache-Control", "no-store");
        backups.write(response.getOutputStream(), user.getUsername());
        response.flushBuffer();
    }

    @GetMapping("/api/v1/admin/backup/status")
    public BackupStatusResponse status(@AuthenticationPrincipal BuggyWuggyPrincipal user) {
        return restores.status(user);
    }

    /** The zip as the request body (not multipart: it may be far larger than an attachment). */
    @PostMapping(value = "/api/v1/admin/restore",
            consumes = {"application/zip", "application/x-zip-compressed", MediaType.APPLICATION_OCTET_STREAM_VALUE})
    public RestoreCheckResponse upload(HttpServletRequest request) throws IOException {
        return restores.upload(request.getInputStream());
    }

    @GetMapping("/api/v1/admin/restore/{id}")
    public RestoreCheckResponse get(@PathVariable String id) {
        return restores.get(id);
    }

    @DeleteMapping("/api/v1/admin/restore/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discard(@PathVariable String id) {
        restores.discard(id);
    }

    @PostMapping("/api/v1/admin/restore/{id}/start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void start(@AuthenticationPrincipal BuggyWuggyPrincipal user, @PathVariable String id,
            @RequestBody StartRestoreRequest request) {
        restores.start(user, id, request);
    }

    /** Whether a restore runs, and how far it is; needs no login. */
    @GetMapping("/api/v1/maintenance")
    public MaintenanceResponse maintenance() {
        return maintenance.state();
    }
}
