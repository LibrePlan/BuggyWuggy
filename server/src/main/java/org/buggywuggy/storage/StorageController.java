/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.storage.StorageAdmin.StorageS3Request;
import org.buggywuggy.storage.StorageAdmin.StorageStatus;
import org.buggywuggy.storage.StorageAdmin.StorageTestRequest;
import org.buggywuggy.storage.StorageAdmin.StorageTestResult;
import org.buggywuggy.storage.StorageJobs.StorageJob;
import org.buggywuggy.storage.StorageJobs.Kind;
import org.buggywuggy.storage.StorageJobs.StorageProblem;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Administration → Storage (docs/plan-storage-admin.md); for administrators only, as all of /api/v1/admin. */
@RestController
@RequestMapping("/api/v1/admin/storage")
public class StorageController {

    /** {@code verifyChecksums}: a check also compares the SHA-256 of every attachment (slower). */
    public record StartStorageJobRequest(@NotNull Kind kind, boolean verifyChecksums) {
    }

    /** A job with the first problems it found. */
    public record StorageJobResponse(StorageJob job, List<StorageProblem> problems) {
    }

    private static final int PROBLEMS = 200;

    private final StorageAdmin admin;
    private final StorageJobs jobs;

    public StorageController(StorageAdmin admin, StorageJobs jobs) {
        this.admin = admin;
        this.jobs = jobs;
    }

    @GetMapping
    public StorageStatus storageStatus() {
        return admin.status();
    }

    @PutMapping("/s3")
    public StorageStatus updateStorageS3(@RequestBody StorageS3Request request) {
        return admin.saveS3(request);
    }

    @DeleteMapping("/s3/secret")
    public StorageStatus deleteStorageS3Secret() {
        return admin.deleteSecret();
    }

    @PostMapping("/test")
    public StorageTestResult testStorage(@RequestBody StorageTestRequest request) {
        return admin.test(request);
    }

    @PostMapping("/jobs")
    public StorageJobResponse startStorageJob(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Validated @RequestBody StartStorageJobRequest request) {
        StorageJob job = jobs.start(request.kind(), request.verifyChecksums(), user.id());
        return new StorageJobResponse(job, List.of());
    }

    @GetMapping("/jobs/{id}")
    public StorageJobResponse storageJob(@PathVariable long id) {
        return new StorageJobResponse(jobs.job(id), jobs.problems(id, PROBLEMS));
    }

    @PostMapping("/jobs/{id}/cancel")
    public StorageJobResponse cancelStorageJob(@PathVariable long id) {
        jobs.cancel(id);
        return new StorageJobResponse(jobs.job(id), jobs.problems(id, PROBLEMS));
    }
}
