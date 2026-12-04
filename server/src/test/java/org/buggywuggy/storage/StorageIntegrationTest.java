/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.buggywuggy.ApiClient;
import org.buggywuggy.ApiClient.FilePart;
import org.buggywuggy.GarageContainer;
import org.buggywuggy.attachment.AttachmentStorageProperties.Type;
import org.buggywuggy.backup.Maintenance;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/**
 * Administration → Storage (docs/plan-storage-admin.md): the settings, the test, moving the
 * attachments to S3 (Garage) and back, removing the old copies, the check, and a restore.
 */
@Testcontainers(disabledWithoutDocker = true)
class StorageIntegrationTest extends IssueTestSupport {

    private static final String BUCKET = "storage-admin";
    private static final String PREFIX = "att/";

    @Autowired
    RoutingBlobStore blobs;

    @Autowired
    StorageStores stores;

    @Autowired
    Maintenance maintenance;

    @BeforeAll
    static void bucket() {
        GarageContainer.shared().createBucket(BUCKET);
    }

    @BeforeEach
    @AfterEach
    void attachmentsOnDisk() {
        awaitNoJob();
        jdbc.update("delete from storage_job");
        jdbc.update("delete from application_setting where key like 'storage.%'");
        blobs.switchTo(stores.open(Type.FILE, null), null);
        if (maintenance.restoring()) {
            throw new IllegalStateException("A restore is still running");
        }
    }

    @Test
    void showsTheStoreAndTestsIt() {
        ApiClient admin = setupAndLoginAdmin();
        var status = admin.get("/api/v1/admin/storage");
        assertThat((String) status.json("$.active")).isEqualTo("FILE");
        assertThat((Boolean) status.json("$.typeFixed")).isFalse();
        assertThat((String) status.json("$.s3.origins.bucket")).isEqualTo("DEFAULT");
        assertThat((Boolean) status.json("$.storageKeyAvailable")).isTrue();

        var file = admin.post("/api/v1/admin/storage/test", "{\"type\": \"FILE\"}");
        assertThat((Boolean) file.json("$.ok")).as(file.toString()).isTrue();
        assertThat((List<?>) file.json("$.steps")).hasSize(4);

        var s3 = admin.post("/api/v1/admin/storage/test", "{\"type\": \"S3\", \"s3\": " + form(BUCKET, GarageContainer.SECRET_ACCESS_KEY) + "}");
        assertThat((Boolean) s3.json("$.ok")).as(s3.toString()).isTrue();

        var noBucket = admin.post("/api/v1/admin/storage/test",
                "{\"type\": \"S3\", \"s3\": " + form("no-such-bucket", GarageContainer.SECRET_ACCESS_KEY) + "}");
        assertThat((Boolean) noBucket.json("$.ok")).isFalse();
        assertThat((String) noBucket.json("$.steps[0].step")).isEqualTo("CONNECT");
        assertThat((String) noBucket.json("$.steps[0].error")).contains("does not exist");
    }

    @Test
    void savesTheSettingsWithTheSecretEncrypted() {
        ApiClient admin = setupAndLoginAdmin();
        var wrong = admin.put("/api/v1/admin/storage/s3", form(BUCKET, "f".repeat(64)));
        assertThat(wrong.status()).isEqualTo(400);
        assertThat((String) wrong.json("$.code")).isEqualTo("storage.test-failed");
        assertThat(jdbc.queryForObject("select count(*) from application_setting where key like 'storage.%'",
                Integer.class)).isZero();

        var saved = admin.put("/api/v1/admin/storage/s3", form(BUCKET, GarageContainer.SECRET_ACCESS_KEY));
        assertThat(saved.status()).as(saved.toString()).isEqualTo(200);
        assertThat((Boolean) saved.json("$.s3.secretSet")).isTrue();
        assertThat((String) saved.json("$.s3.origins.bucket")).isEqualTo("PAGE");
        assertThat((String) saved.json("$.s3.origins.secretAccessKey")).isEqualTo("PAGE");
        assertThat(saved.body()).doesNotContain(GarageContainer.SECRET_ACCESS_KEY);
        assertThat(jdbc.queryForObject("select value::text from application_setting where key = 'storage.s3.secret'",
                String.class)).doesNotContain(GarageContainer.SECRET_ACCESS_KEY);
        assertThat(admin.get("/api/v1/admin/storage").body()).doesNotContain(GarageContainer.SECRET_ACCESS_KEY);

        // Without a secret on the form the stored one is kept.
        var again = admin.put("/api/v1/admin/storage/s3", form(BUCKET, null));
        assertThat(again.status()).as(again.toString()).isEqualTo(200);
        assertThat((Boolean) again.json("$.s3.secretSet")).isTrue();

        assertThat((Boolean) admin.delete("/api/v1/admin/storage/s3/secret").json("$.s3.secretSet")).isFalse();
    }

    @Test
    void movesTheAttachmentsToS3AndBack() {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "MOV", "Moving");
        String issue = createIssue(admin, "MOV", "Bug", "Attachments that move");
        long a = upload(admin, issue, "a.txt", "first");
        long b = upload(admin, issue, "b.txt", "second");
        assertThat(admin.put("/api/v1/admin/storage/s3", form(BUCKET, GarageContainer.SECRET_ACCESS_KEY)).status())
                .isEqualTo(200);

        var toS3 = runJob(admin, "MOVE", false);
        assertThat((String) toS3.json("$.job.status")).as(toS3.toString()).isEqualTo("DONE");
        assertThat((Integer) toS3.json("$.job.done")).isEqualTo(2);
        var status = admin.get("/api/v1/admin/storage");
        assertThat((String) status.json("$.active")).isEqualTo("S3");
        assertThat((String) status.json("$.previous")).isEqualTo("FILE");
        assertThat(inBucket(a)).isTrue();
        assertThat(content(admin, a)).isEqualTo("first");

        // New attachments go to the bucket; a delete removes the old copy as well.
        long c = upload(admin, issue, "c.txt", "third");
        assertThat(inBucket(c)).isTrue();
        assertThat(blobs.previous().get(storageKey(c)).exists()).isFalse();
        String keyOfA = storageKey(a);
        assertThat(admin.delete("/api/v1/issues/" + issue + "/attachments/" + a).status()).isEqualTo(204);
        assertThat(blobs.previous().get(keyOfA).exists()).isFalse();
        assertThat(blobs.active().get(keyOfA).exists()).isFalse();

        // Back: only what was added since is copied.
        var back = runJob(admin, "MOVE", false);
        assertThat((String) back.json("$.job.status")).as(back.toString()).isEqualTo("DONE");
        assertThat((Integer) back.json("$.job.skipped")).isEqualTo(1);
        assertThat((Integer) back.json("$.job.done")).isEqualTo(1);
        status = admin.get("/api/v1/admin/storage");
        assertThat((String) status.json("$.active")).isEqualTo("FILE");
        assertThat((String) status.json("$.previous")).isEqualTo("S3");
        assertThat(content(admin, c)).isEqualTo("third");

        var removed = runJob(admin, "REMOVE_OLD", false);
        assertThat((String) removed.json("$.job.status")).as(removed.toString()).isEqualTo("DONE");
        assertThat((String) admin.get("/api/v1/admin/storage").json("$.previous")).isNull();
        assertThat(inBucket(b)).isFalse();
        assertThat(inBucket(c)).isFalse();
        assertThat(content(admin, b)).isEqualTo("second");
    }

    @Test
    void aDamagedAttachmentStopsTheMoveWithoutSwitching() throws Exception {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "DMG", "Damaged");
        String issue = createIssue(admin, "DMG", "Bug", "A damaged attachment");
        long a = upload(admin, issue, "a.txt", "intact");
        blobs.put(storageKey(a), new ByteArrayInputStream("damage".getBytes(StandardCharsets.UTF_8)));
        assertThat(admin.put("/api/v1/admin/storage/s3", form(BUCKET, GarageContainer.SECRET_ACCESS_KEY)).status())
                .isEqualTo(200);

        var move = runJob(admin, "MOVE", false);
        assertThat((String) move.json("$.job.status")).isEqualTo("FAILED");
        assertThat((String) move.json("$.problems[0].kind")).isEqualTo("CHECKSUM");
        assertThat((String) move.json("$.problems[0].issueKey")).isEqualTo(issue);
        assertThat((String) admin.get("/api/v1/admin/storage").json("$.active")).isEqualTo("FILE");
        assertThat(inBucket(a)).isFalse();
    }

    @Test
    void theCheckFindsMissingAndDamagedAttachments() throws Exception {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "CHK", "Checked");
        String issue = createIssue(admin, "CHK", "Bug", "Attachments to check");
        upload(admin, issue, "fine.txt", "fine");
        long missing = upload(admin, issue, "missing.txt", "gone");
        long damaged = upload(admin, issue, "damaged.txt", "12345");
        blobs.active().delete(storageKey(missing));
        blobs.put(storageKey(damaged), new ByteArrayInputStream("12346".getBytes(StandardCharsets.UTF_8)));

        var quick = runJob(admin, "CHECK", false);
        assertThat((String) quick.json("$.job.status")).isEqualTo("DONE");
        assertThat((Integer) quick.json("$.job.failed")).isEqualTo(1);
        assertThat((String) quick.json("$.problems[0].kind")).isEqualTo("MISSING");
        assertThat((String) quick.json("$.problems[0].fileName")).isEqualTo("missing.txt");

        var thorough = runJob(admin, "CHECK", true);
        assertThat((Integer) thorough.json("$.job.failed")).isEqualTo(2);
        assertThat((List<String>) thorough.json("$.problems[*].kind")).containsExactly("MISSING", "CHECKSUM");
    }

    @Test
    void oneJobAtATimeAndNoOldCopiesToRemove() {
        ApiClient admin = setupAndLoginAdmin();
        var nothing = admin.post("/api/v1/admin/storage/jobs", "{\"kind\": \"REMOVE_OLD\"}");
        assertThat(nothing.status()).isEqualTo(409);
        assertThat((String) nothing.json("$.code")).isEqualTo("storage.no-old-copies");
        var noBucket = admin.post("/api/v1/admin/storage/jobs", "{\"kind\": \"MOVE\"}");
        assertThat(noBucket.status()).isEqualTo(400);
        assertThat((String) noBucket.json("$.code")).isEqualTo("storage.s3-incomplete");
    }

    @Test
    void aRestoreKeepsTheStorageSettingsOfThisInstallation() {
        ApiClient admin = setupAndLoginAdmin();
        assertThat(admin.put("/api/v1/admin/storage/s3", form(BUCKET, GarageContainer.SECRET_ACCESS_KEY)).status())
                .isEqualTo(200);
        byte[] backup = admin.download("/api/v1/admin/backup").body();
        // After the backup this installation gets other settings: the restore must keep them.
        String other = form(BUCKET, null).replace("\"" + PREFIX + "\"", "\"elsewhere/\"");
        assertThat(admin.put("/api/v1/admin/storage/s3", other).status()).isEqualTo(200);

        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", backup);
        assertThat((Boolean) check.json("$.restorable")).as(check.toString()).isTrue();
        var started = admin.post("/api/v1/admin/restore/" + check.json("$.id") + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat(started.status()).as(started.toString()).isEqualTo(202);
        awaitRestore();

        ApiClient again = client();
        again.login(ADMIN, ADMIN_PASSWORD);
        var status = again.get("/api/v1/admin/storage");
        assertThat((String) status.json("$.s3.prefix")).isEqualTo("elsewhere/");
        assertThat((Boolean) status.json("$.s3.secretSet")).isTrue();
    }

    // --- helpers ----------------------------------------------------------------------

    private static String form(String bucket, String secret) {
        return """
                {"bucket": "%s", "prefix": "%s", "endpoint": "%s", "region": "%s", "pathStyleAccess": true,
                 "accessKeyId": "%s", "secretAccessKey": %s}""".formatted(bucket, PREFIX,
                GarageContainer.shared().endpoint(), GarageContainer.REGION, GarageContainer.ACCESS_KEY_ID,
                secret == null ? "null" : "\"" + secret + "\"");
    }

    private long upload(ApiClient admin, String issue, String name, String text) {
        var response = admin.upload("/api/v1/issues/" + issue + "/attachments",
                List.of(new FilePart(name, "text/plain", text.getBytes(StandardCharsets.UTF_8))));
        assertThat(response.status()).as(response.toString()).isEqualTo(201);
        return ((Number) response.json("$[0].id")).longValue();
    }

    private String content(ApiClient admin, long attachment) {
        var download = admin.download("/api/v1/attachments/" + attachment + "/content");
        assertThat(download.status()).isEqualTo(200);
        return new String(download.body(), StandardCharsets.UTF_8);
    }

    private String storageKey(long attachment) {
        return jdbc.queryForObject("select storage_key from attachment where id = ?", String.class, attachment);
    }

    private boolean inBucket(long attachment) {
        String key = storageKey(attachment);
        try (S3Client s3 = GarageContainer.shared().client()) {
            s3.headObject(b -> b.bucket(BUCKET).key(PREFIX + key.substring(0, 2) + "/" + key));
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (software.amazon.awssdk.services.s3.model.S3Exception e) {
            if (e.statusCode() == 404) {
                return false;
            }
            throw e;
        }
    }

    private ApiClient.Response runJob(ApiClient admin, String kind, boolean verify) {
        var started = admin.post("/api/v1/admin/storage/jobs",
                "{\"kind\": \"" + kind + "\", \"verifyChecksums\": " + verify + "}");
        assertThat(started.status()).as(started.toString()).isEqualTo(200);
        long id = ((Number) started.json("$.job.id")).longValue();
        Instant until = Instant.now().plus(Duration.ofSeconds(60));
        while (Instant.now().isBefore(until)) {
            var job = admin.get("/api/v1/admin/storage/jobs/" + id);
            if (!"RUNNING".equals(job.json("$.job.status"))) {
                return job;
            }
            sleep();
        }
        throw new AssertionError("The job did not finish");
    }

    private void awaitNoJob() {
        Instant until = Instant.now().plus(Duration.ofSeconds(60));
        while (Instant.now().isBefore(until)) {
            Integer running = jdbc.queryForObject("select count(*) from storage_job where status = 'RUNNING'",
                    Integer.class);
            if (running == null || running == 0) {
                return;
            }
            sleep();
        }
        throw new AssertionError("A storage job is still running");
    }

    private void awaitRestore() {
        Instant until = Instant.now().plus(Duration.ofSeconds(120));
        while (Instant.now().isBefore(until)) {
            Map<?, ?> state = client().get("/api/v1/maintenance").json("$");
            if (!(Boolean) state.get("restoring")) {
                assertThat(state.get("phase")).as(state.toString()).isEqualTo("DONE");
                return;
            }
            sleep();
        }
        throw new AssertionError("The restore did not finish");
    }

    private static void sleep() {
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
