/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.ZipFile;
import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/**
 * A large backup (docs/plan-backup-restore.md, "Tests"): 50,000 issues with 200,000 comments
 * and 1 GB of attachments (256 files of 4 MB, random so the zip cannot compress them). The
 * backup is downloaded to a file and restored from it, through the API as the browser does.
 *
 * <p>Memory: a sampler forces a garbage collection every second and records the heap still in
 * use, so only data that is kept counts, not garbage. Backup and restore may keep at most
 * 256 MB more than before, a quarter of the attachments: they stream. Time: generous bounds
 * that only catch something going badly wrong; the times are printed.
 *
 * <p>Needs about 4 GB of free disk in {@code target}. Takes minutes, so it only runs with
 * {@code ./mvnw verify -Pperformance} (scripts/ci-local.sh).
 */
@Tag("performance")
class BackupRestorePerformanceTest extends IntegrationTest {

    private static final int ISSUES = 50_000;
    private static final int COMMENTS_PER_ISSUE = 4;
    private static final int FILES = 256;
    private static final int FILE_SIZE = 4 * 1024 * 1024;
    private static final long MAX_RETAINED = 256L * 1024 * 1024;

    @Autowired
    Maintenance maintenance;

    @Value("${buggywuggy.data-dir}")
    Path dataDir;

    Path zip;

    @AfterEach
    void cleanUp() throws IOException {
        if (zip != null) {
            Files.deleteIfExists(zip);
        }
        for (String key : jdbc.queryForList("select storage_key from attachment", String.class)) {
            Files.deleteIfExists(dataDir.resolve("attachments").resolve(key.substring(0, 2)).resolve(key));
        }
        jdbc.update("delete from attachment");
    }

    @Test
    void aLargeBackupStreamsBothWays() throws Exception {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BIG", "Big project");
        seed();
        String firstChecksum = jdbc.queryForObject("select sha256 from attachment order by id limit 1", String.class);
        long comments = jdbc.queryForObject("select count(*) from comment", Long.class);

        zip = Files.createTempFile(dataDir.toAbsolutePath(), "perf-backup-", ".zip");
        Sampler sampler = new Sampler();
        Instant t0 = Instant.now();
        assertThat(admin.downloadTo("/api/v1/admin/backup", zip)).isEqualTo(200);
        Duration backupTime = Duration.between(t0, Instant.now());
        long backupRetained = sampler.stop();
        long zipSize = Files.size(zip);
        try (ZipFile z = new ZipFile(zip.toFile())) {
            assertThat(z.getEntry("manifest.json")).isNotNull();
        }
        assertThat(zipSize).isGreaterThan((long) FILES * FILE_SIZE);

        // Something the restore takes back. Deleting 100,000 comments took over ten minutes before
        // the indexes of V106; the bound catches it coming back.
        jdbc.update("update comment set body = 'changed after the backup' where id % 4 = 1");
        Instant deleting = Instant.now();
        jdbc.update("delete from comment where id % 2 = 0");
        assertThat(Duration.between(deleting, Instant.now())).isLessThan(Duration.ofSeconds(60));
        // The restore keeps the attachments that are still there: without their files, it streams
        // all of them from the zip into the store.
        for (String key : jdbc.queryForList("select storage_key from attachment", String.class)) {
            Files.delete(dataDir.resolve("attachments").resolve(key.substring(0, 2)).resolve(key));
        }

        sampler = new Sampler();
        t0 = Instant.now();
        var check = admin.postFile("/api/v1/admin/restore", "application/zip", zip);
        Duration checkTime = Duration.between(t0, Instant.now());
        assertThat((Boolean) check.json("$.restorable")).as(check.toString()).isTrue();
        assertThat((Integer) check.json("$.summary.issues")).isEqualTo(ISSUES);
        t0 = Instant.now();
        var started = admin.post("/api/v1/admin/restore/" + check.json("$.id") + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat(started.status()).as(started.toString()).isEqualTo(202);
        while (maintenance.restoring()) {
            assertThat(Duration.between(t0, Instant.now())).isLessThan(Duration.ofMinutes(15));
            Thread.sleep(500);
        }
        Duration restoreTime = Duration.between(t0, Instant.now());
        long restoreRetained = sampler.stop();
        assertThat(maintenance.state().phase()).as(String.valueOf(maintenance.state().error()))
                .isEqualTo(Maintenance.Phase.DONE);

        System.out.printf("""
                Backup/restore performance: %,d issues, %,d comments, %d attachments of %d MB
                  backup  %6.1f s, zip %,d MB, retained heap %,d MB
                  check   %6.1f s (upload and checksums)
                  restore %6.1f s, retained heap %,d MB%n""",
                ISSUES, comments, FILES, FILE_SIZE / (1024 * 1024),
                backupTime.toMillis() / 1000.0, zipSize / (1024 * 1024), backupRetained / (1024 * 1024),
                checkTime.toMillis() / 1000.0, restoreTime.toMillis() / 1000.0, restoreRetained / (1024 * 1024));

        assertThat(jdbc.queryForObject("select count(*) from issue", Long.class)).isEqualTo(ISSUES);
        assertThat(jdbc.queryForObject("select count(*) from comment", Long.class)).isEqualTo(comments);
        assertThat(jdbc.queryForObject("select count(*) from comment where body = 'changed after the backup'",
                Long.class)).isZero();
        String key = jdbc.queryForObject("select storage_key from attachment order by id limit 1", String.class);
        assertThat(sha256(dataDir.resolve("attachments").resolve(key.substring(0, 2)).resolve(key)))
                .isEqualTo(firstChecksum);
        assertThat(backupRetained).as("heap kept during the backup").isLessThan(MAX_RETAINED);
        assertThat(restoreRetained).as("heap kept during the restore").isLessThan(MAX_RETAINED);
        assertThat(backupTime).isLessThan(Duration.ofMinutes(5));
        assertThat(restoreTime).isLessThan(Duration.ofMinutes(15));
    }

    /** Issues and comments with SQL; attachment files of random bytes, written directly. */
    private void seed() throws Exception {
        long project = jdbc.queryForObject("select id from project where key = 'BIG'", Long.class);
        jdbc.update("""
                insert into issue (project_id, number, issue_type_id, status_id, summary, description,
                                   created_at, updated_at)
                select ?, n, (select id from issue_type where name = 'Task'), (select id from status where name = 'Open'),
                       'Issue ' || n || ' about the performance of backups',
                       repeat('A description that makes the row a bit larger. ', 6),
                       now() - n * interval '1 minute', now() - n * interval '1 minute'
                from generate_series(1, ?) as n""", project, ISSUES);
        jdbc.update("update project set issue_counter = ? where id = ?", ISSUES, project);
        jdbc.update("""
                insert into comment (issue_id, body, created_at, updated_at)
                select i.id, 'Comment ' || c || ' on issue ' || i.number || ': ' || repeat('words and more words ', 5),
                       now(), now()
                from issue i cross join generate_series(1, ?) as c""", COMMENTS_PER_ISSUE);
        long firstIssue = jdbc.queryForObject("select min(id) from issue", Long.class);

        SplittableRandom random = new SplittableRandom(42);
        byte[] buffer = new byte[FILE_SIZE];
        HexFormat hex = HexFormat.of();
        Path root = dataDir.resolve("attachments");
        for (int f = 0; f < FILES; f++) {
            random.nextBytes(buffer);
            String key = hex.formatHex(MessageDigest.getInstance("MD5").digest(("perf-" + f).getBytes()));
            Path file = root.resolve(key.substring(0, 2)).resolve(key);
            Files.createDirectories(file.getParent());
            try (OutputStream out = Files.newOutputStream(file)) {
                out.write(buffer);
            }
            jdbc.update("""
                    insert into attachment (issue_id, file_name, media_type, size_bytes, sha256, storage_key, created_at)
                    values (?, ?, 'application/octet-stream', ?, ?, ?, now())""",
                    firstIssue + f, "file-" + f + ".bin", FILE_SIZE,
                    hex.formatHex(MessageDigest.getInstance("SHA-256").digest(buffer)), key);
        }
        jdbc.execute("analyze");
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (var in = Files.newInputStream(file)) {
            byte[] b = new byte[1 << 16];
            int n;
            while ((n = in.read(b)) > 0) {
                digest.update(b, 0, n);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /** The highest heap use right after a garbage collection, above that at the start. */
    private static final class Sampler {

        private final MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        private final AtomicLong peak = new AtomicLong();
        private final long baseline;
        private volatile boolean running = true;
        private final Thread thread;

        Sampler() {
            baseline = live();
            thread = Thread.ofPlatform().daemon().name("heap-sampler").start(() -> {
                while (running) {
                    peak.accumulateAndGet(live(), Math::max);
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            });
        }

        long stop() throws InterruptedException {
            running = false;
            thread.interrupt();
            thread.join();
            return Math.max(0, peak.get() - baseline);
        }

        private long live() {
            System.gc();
            return memory.getHeapMemoryUsage().getUsed();
        }
    }
}
