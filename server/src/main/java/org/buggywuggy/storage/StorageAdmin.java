/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.buggywuggy.attachment.AttachmentStorageProperties;
import org.buggywuggy.attachment.AttachmentStorageProperties.Type;
import org.buggywuggy.attachment.BlobStore;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.storage.StorageSettings.EffectiveS3;
import org.buggywuggy.storage.StorageSettings.Field;
import org.buggywuggy.storage.StorageSettings.Origin;
import org.buggywuggy.storage.StorageSettings.PageS3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/** What Administration → Storage shows and changes (docs/plan-storage-admin.md). */
@Service
public class StorageAdmin {

    private static final Logger log = LoggerFactory.getLogger(StorageAdmin.class);
    private static final byte[] TEST_CONTENT = "BuggyWuggy storage test\n".getBytes(StandardCharsets.UTF_8);

    /** The S3 settings in effect (never the secret), and where each comes from. */
    public record StorageS3Status(@ApiNullable String bucket, String prefix, @ApiNullable String endpoint,
            @ApiNullable String region, boolean pathStyleAccess, @ApiNullable String accessKeyId, boolean secretSet,
            Map<String, Origin> origins) {
    }

    /**
     * {@code previous}: the store with the old copies of before the last move, null when none.
     * {@code typeFixed}: the type is given in the environment or the configuration file, so the
     * attachments cannot be moved here.
     */
    public record StorageStatus(Type active, String activeLocation, @ApiNullable Type previous,
            @ApiNullable String previousLocation, boolean typeFixed, Origin typeOrigin, String fileLocation,
            @ApiNullable Long fileFreeBytes, StorageS3Status s3, boolean storageKeyAvailable, long attachmentCount,
            long attachmentBytes, @ApiNullable StorageJobs.StorageJob job) {
    }

    /** The S3 form; {@code secretAccessKey} null or blank keeps the stored secret. */
    public record StorageS3Request(@ApiNullable String bucket, @ApiNullable String prefix, @ApiNullable String endpoint,
            @ApiNullable String region, @ApiNullable Boolean pathStyleAccess, @ApiNullable String accessKeyId,
            @ApiNullable String secretAccessKey) {

        PageS3 page() {
            return new PageS3(bucket, prefix, endpoint, region, pathStyleAccess, accessKeyId);
        }
    }

    /** {@code s3}: the values on the form to test; null tests the saved settings. */
    public record StorageTestRequest(Type type, @ApiNullable StorageS3Request s3) {
    }

    public enum Step { CONNECT, WRITE, READ, DELETE }

    public record StorageTestStep(Step step, boolean ok, long millis, @ApiNullable String error) {
    }

    public record StorageTestResult(boolean ok, String location, List<StorageTestStep> steps) {
    }

    private final StorageSettings settings;
    private final StorageStores stores;
    private final RoutingBlobStore blobs;
    private final StorageJobs jobs;
    private final NamedParameterJdbcTemplate jdbc;

    public StorageAdmin(StorageSettings settings, StorageStores stores, RoutingBlobStore blobs, StorageJobs jobs,
            NamedParameterJdbcTemplate jdbc) {
        this.settings = settings;
        this.stores = stores;
        this.blobs = blobs;
        this.jobs = jobs;
        this.jdbc = jdbc;
    }

    public StorageStatus status() {
        EffectiveS3 s3 = settings.s3();
        AttachmentStorageProperties.S3 c = s3.settings();
        Map<String, Origin> origins = new LinkedHashMap<>();
        Arrays.stream(Field.values()).forEach(f -> origins.put(camel(f), s3.origins().get(f)));
        Map<String, Object> counts = jdbc.queryForMap(
                "select count(*) as n, coalesce(sum(size_bytes), 0) as bytes from attachment", Map.of());
        Long free = null;
        if (blobs.active().usableSpace().isPresent() && settings.active() == Type.FILE) {
            free = blobs.active().usableSpace().getAsLong();
        }
        BlobStore previous = blobs.previous();
        return new StorageStatus(settings.active(), blobs.active().location(), settings.previous(),
                previous == null ? null : previous.location(), settings.typeFixed(), settings.typeOrigin(),
                stores.fileLocation(), free,
                new StorageS3Status(c.bucket(), c.prefix(), c.endpoint(), c.region(), c.pathStyleAccess(), c.accessKeyId(),
                        s3.secretSet(), origins),
                settings.keyAvailable(), ((Number) counts.get("n")).longValue(),
                ((Number) counts.get("bytes")).longValue(), jobs.current());
    }

    /**
     * Saves the S3 settings of the page after a test. While the attachments, or old copies, are
     * in S3, the bucket may not change to one that does not have them.
     */
    public StorageStatus saveS3(StorageS3Request request) {
        if (jobs.running() != null) {
            throw conflict("storage.job-running");
        }
        String secret = request.secretAccessKey();
        if (secret != null && !secret.isBlank() && !settings.keyAvailable()) {
            throw badRequest("storage.no-key");
        }
        AttachmentStorageProperties.S3 current = settings.s3().settings();
        AttachmentStorageProperties.S3 next = settings.withForm(request.page(), secret);
        StorageTestResult test = test(Type.S3, next);
        if (!test.ok()) {
            throw badRequest("storage.test-failed", firstError(test));
        }
        boolean moved = !Objects.equals(current.bucket(), next.bucket())
                || !Objects.equals(current.prefix(), next.prefix())
                || !Objects.equals(current.endpoint(), next.endpoint());
        if (moved && settings.previous() == Type.S3) {
            throw conflict("storage.old-copies-in-s3");
        }
        BlobStore opened = null;
        if (settings.active() == Type.S3) {
            opened = stores.open(Type.S3, next);
            if (moved && !hasSample(opened)) {
                RoutingBlobStore.close(opened);
                throw conflict("storage.attachments-not-there", opened.location());
            }
        }
        settings.save(request.page(), secret);
        if (opened != null) {
            blobs.switchTo(opened, blobs.previous());
        }
        log.info("Storage: the S3 settings were changed under Administration → Storage");
        return status();
    }

    public StorageStatus deleteSecret() {
        if (jobs.running() != null) {
            throw conflict("storage.job-running");
        }
        settings.deleteSecret();
        return status();
    }

    /** Tests a store with the saved settings, or with those of the form. */
    public StorageTestResult test(StorageTestRequest request) {
        AttachmentStorageProperties.S3 s3 = request.s3() == null ? settings.s3().settings()
                : settings.withForm(request.s3().page(), request.s3().secretAccessKey());
        return test(request.type(), s3);
    }

    /** Connects, writes a small object, reads it back, deletes it; each step with its time. */
    StorageTestResult test(Type type, AttachmentStorageProperties.S3 s3) {
        List<StorageTestStep> steps = new ArrayList<>();
        String location = type == Type.FILE ? stores.fileLocation() : "s3://" + s3.bucket() + "/" + s3.prefix();
        long t = System.nanoTime();
        BlobStore store;
        try {
            if (type == Type.S3 && s3.bucket() == null) {
                throw new IllegalArgumentException("No bucket");
            }
            store = type == Type.FILE && settings.active() == Type.FILE ? blobs.active() : stores.open(type, s3);
            steps.add(new StorageTestStep(Step.CONNECT, true, ms(t), null));
        } catch (RuntimeException e) {
            steps.add(new StorageTestStep(Step.CONNECT, false, ms(t), e.getMessage()));
            return new StorageTestResult(false, location, steps);
        }
        String key = BlobStore.newKey();
        boolean ok = false;
        try {
            t = System.nanoTime();
            try {
                store.put(key, new ByteArrayInputStream(TEST_CONTENT));
                steps.add(new StorageTestStep(Step.WRITE, true, ms(t), null));
            } catch (IOException | RuntimeException e) {
                steps.add(new StorageTestStep(Step.WRITE, false, ms(t), e.getMessage()));
                return new StorageTestResult(false, location, steps);
            }
            t = System.nanoTime();
            try (InputStream in = store.get(key).getInputStream()) {
                if (!Arrays.equals(in.readAllBytes(), TEST_CONTENT)) {
                    throw new IOException("What was read back differs from what was written");
                }
                steps.add(new StorageTestStep(Step.READ, true, ms(t), null));
            } catch (IOException | RuntimeException e) {
                steps.add(new StorageTestStep(Step.READ, false, ms(t), e.getMessage()));
            }
            t = System.nanoTime();
            try {
                store.delete(key);
                ok = !store.get(key).exists() && steps.stream().allMatch(StorageTestStep::ok);
                steps.add(new StorageTestStep(Step.DELETE, !store.get(key).exists(), ms(t),
                        store.get(key).exists() ? "The test object is still there" : null));
            } catch (RuntimeException e) {
                steps.add(new StorageTestStep(Step.DELETE, false, ms(t), e.getMessage()));
            }
            return new StorageTestResult(ok, store.location(), steps);
        } finally {
            if (store != blobs.active()) {
                RoutingBlobStore.close(store);
            }
        }
    }

    /** Whether a store has some of the attachments (the first, the last): the right bucket. */
    private boolean hasSample(BlobStore store) {
        List<String> keys = jdbc.queryForList("""
                (select storage_key from attachment order by id limit 1)
                union (select storage_key from attachment order by id desc limit 1)""", Map.of(), String.class);
        return keys.stream().allMatch(k -> store.get(k).exists());
    }

    private static String firstError(StorageTestResult test) {
        return test.steps().stream().filter(s -> !s.ok()).map(StorageTestStep::error).filter(Objects::nonNull).findFirst()
                .orElse("");
    }

    private static long ms(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private static String camel(Field field) {
        String[] parts = field.name().toLowerCase(java.util.Locale.ROOT).split("_");
        StringBuilder out = new StringBuilder(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            out.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        }
        return out.toString();
    }
}
