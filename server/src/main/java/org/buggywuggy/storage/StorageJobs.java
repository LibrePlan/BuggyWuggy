/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.notFound;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.buggywuggy.attachment.AttachmentStorageException;
import org.buggywuggy.attachment.AttachmentStorageProperties.Type;
import org.buggywuggy.attachment.BlobStore;
import org.buggywuggy.attachment.BlobStore.StoredBlob;
import org.buggywuggy.backup.Maintenance;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.importer.ImportJobs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * The background jobs of Administration → Storage (docs/plan-storage-admin.md), one at a time:
 * <ul>
 * <li>CHECK: every attachment of the database against the active store (present, size, and
 * optionally SHA-256); changes nothing;</li>
 * <li>MOVE: copies every attachment to the other store and checks each copy, then switches the
 * active store with new writes held back for a moment; the old copies stay. Continues after a
 * restart where it was; a copy already there with the right size is skipped;</li>
 * <li>REMOVE_OLD: deletes the old copies of before the last move, each only when the active
 * store has the attachment.</li>
 * </ul>
 */
@Service
public class StorageJobs implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(StorageJobs.class);
    private static final int PAGE = 200;

    public enum Kind { CHECK, MOVE, REMOVE_OLD }

    public enum Status { RUNNING, DONE, FAILED, CANCELLED, INTERRUPTED }

    public enum ProblemKind { MISSING, SIZE, CHECKSUM, COPY }

    public record StorageJob(long id, Kind kind, Type source, @ApiNullable Type target, Status status,
            boolean verifyChecksums, int total, int done, int skipped, int failed, long bytes,
            @ApiNullable String message, @ApiNullable String startedBy, Instant startedAt,
            @ApiNullable Instant finishedAt) {
    }

    public record StorageProblem(long attachmentId, String issueKey, String fileName, ProblemKind kind,
            @ApiNullable String detail) {
    }

    private record Attachment(long id, String key, long size, String sha256) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final RoutingBlobStore blobs;
    private final StorageSettings settings;
    private final StorageStores stores;
    private final Maintenance maintenance;
    private final ImportJobs imports;
    private final Clock clock;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("storage-job").daemon(true).factory());
    private final AtomicBoolean cancel = new AtomicBoolean();

    public StorageJobs(NamedParameterJdbcTemplate jdbc, RoutingBlobStore blobs, StorageSettings settings,
            StorageStores stores, Maintenance maintenance, ImportJobs imports, Clock clock) {
        this.jdbc = jdbc;
        this.blobs = blobs;
        this.settings = settings;
        this.stores = stores;
        this.maintenance = maintenance;
        this.imports = imports;
        this.clock = clock;
    }

    // --- starting, stopping, reading -------------------------------------------------

    /** Starts a job; refused while another job, a restore or (for a move) an import runs. */
    public StorageJob start(Kind kind, boolean verifyChecksums, long userId) {
        if (maintenance.restoring()) {
            throw conflict("storage.restore-running");
        }
        if (running() != null) {
            throw conflict("storage.job-running");
        }
        Type active = settings.active();
        Type target = null;
        BlobStore targetStore = null;
        switch (kind) {
            case CHECK -> {
            }
            case MOVE -> {
                if (settings.typeFixed()) {
                    throw conflict("storage.type-fixed");
                }
                if (imports.anyRunning()) {
                    throw conflict("storage.import-running");
                }
                target = active == Type.FILE ? Type.S3 : Type.FILE;
                targetStore = openTarget(target);
            }
            case REMOVE_OLD -> {
                if (blobs.previous() == null) {
                    throw conflict("storage.no-old-copies");
                }
                target = settings.previous();
            }
        }
        long id;
        try {
            id = jdbc.queryForObject("""
                    insert into storage_job (kind, source, target, status, verify_checksums, total, started_by, started_at)
                    values (:kind, :source, :target, 'RUNNING', :verify, (select count(*) from attachment), :user, :now)
                    returning id""", new MapSqlParameterSource().addValue("kind", kind.name())
                    .addValue("source", active.name()).addValue("target", target == null ? null : target.name())
                    .addValue("verify", verifyChecksums || kind == Kind.MOVE).addValue("user", userId)
                    .addValue("now", Timestamp.from(clock.instant())), Long.class);
        } catch (DuplicateKeyException e) {
            RoutingBlobStore.close(targetStore);
            throw conflict("storage.job-running");
        }
        log.info("Storage: {} started ({} → {})", kind, active, target);
        submit(id, kind, active, target, targetStore);
        return job(id);
    }

    /** Asks the running job to stop; it stops after the attachment it is busy with. */
    public void cancel(long id) {
        StorageJob job = running();
        if (job == null || job.id() != id) {
            throw conflict("storage.job-not-running");
        }
        cancel.set(true);
        jdbc.update("update storage_job set cancel_requested = true where id = :id", Map.of("id", id));
    }

    /** The running job; null when none runs. */
    public StorageJob running() {
        List<Long> ids = jdbc.queryForList("select id from storage_job where status = 'RUNNING'", Map.of(), Long.class);
        return ids.isEmpty() ? null : job(ids.get(0));
    }

    /** The running job, else the last one; null when there was none. */
    public StorageJob current() {
        List<Long> ids = jdbc.queryForList(
                "select id from storage_job order by (status = 'RUNNING') desc, id desc limit 1", Map.of(), Long.class);
        return ids.isEmpty() ? null : job(ids.get(0));
    }

    public StorageJob job(long id) {
        List<StorageJob> jobs = jdbc.query("""
                select j.*, u.username from storage_job j left join user_account u on u.id = j.started_by
                where j.id = :id""", Map.of("id", id), (rs, n) -> {
            Timestamp finished = rs.getTimestamp("finished_at");
            String target = rs.getString("target");
            return new StorageJob(rs.getLong("id"), Kind.valueOf(rs.getString("kind")), Type.valueOf(rs.getString("source")),
                    target == null ? null : Type.valueOf(target), Status.valueOf(rs.getString("status")),
                    rs.getBoolean("verify_checksums"), rs.getInt("total"), rs.getInt("done"), rs.getInt("skipped"),
                    rs.getInt("failed"), rs.getLong("bytes"), rs.getString("message"), rs.getString("username"),
                    rs.getTimestamp("started_at").toInstant(), finished == null ? null : finished.toInstant());
        });
        if (jobs.isEmpty()) {
            throw notFound("storage.job-not-found", id);
        }
        return jobs.get(0);
    }

    /** The first problems a job found, with the issue and file name of each attachment. */
    public List<StorageProblem> problems(long id, int limit) {
        return jdbc.query("""
                select p.attachment_id, pr.key || '-' || i.number as issue_key, a.file_name, p.kind, p.detail
                from storage_job_problem p
                join attachment a on a.id = p.attachment_id
                join issue i on i.id = a.issue_id
                join project pr on pr.id = i.project_id
                where p.job_id = :id order by p.id limit :limit""", Map.of("id", id, "limit", limit),
                (rs, n) -> new StorageProblem(rs.getLong(1), rs.getString(2), rs.getString(3),
                        ProblemKind.valueOf(rs.getString(4)), rs.getString(5)));
    }

    /** A move continues after a restart; another job that was running is marked interrupted. */
    @EventListener(ApplicationReadyEvent.class)
    void resume() {
        StorageJob job = running();
        if (job == null) {
            return;
        }
        if (job.kind() == Kind.CHECK) {
            finish(job.id(), Status.INTERRUPTED, null);
            return;
        }
        BlobStore targetStore = null;
        if (job.kind() == Kind.MOVE) {
            if (settings.active() != job.source()) {
                // The switch was made already; only the end of the job was not recorded.
                finish(job.id(), Status.DONE, null);
                return;
            }
            try {
                targetStore = stores.open(job.target(), settings.s3().settings());
            } catch (RuntimeException e) {
                finish(job.id(), Status.FAILED, "The target cannot be used: " + e.getMessage());
                return;
            }
        }
        log.info("Storage: {} continues after the restart", job.kind());
        submit(job.id(), job.kind(), job.source(), job.target(), targetStore);
    }

    @Override
    public void close() {
        cancel.set(true);
        executor.shutdownNow();
    }

    // --- the jobs ---------------------------------------------------------------------

    private void submit(long id, Kind kind, Type source, Type target, BlobStore targetStore) {
        cancel.set(false);
        if (kind == Kind.MOVE) {
            blobs.moveTarget(targetStore);
        }
        executor.submit(() -> run(id, kind, source, target, targetStore));
    }

    private void run(long id, Kind kind, Type source, Type target, BlobStore targetStore) {
        Counts counts = counts(id);
        try {
            boolean verify = job(id).verifyChecksums();
            long last = counts.last;
            for (List<Attachment> page = page(last); !page.isEmpty(); page = page(last)) {
                for (Attachment a : page) {
                    if (cancel.get()) {
                        cancelled(id, kind, counts, targetStore);
                        return;
                    }
                    switch (kind) {
                        case CHECK -> check(id, a, verify, counts);
                        case MOVE -> copy(id, a, targetStore, counts);
                        case REMOVE_OLD -> removeOld(id, a, counts);
                    }
                    last = a.id;
                    counts.last = last;
                }
                save(id, counts);
            }
            switch (kind) {
                case CHECK -> finish(id, Status.DONE, null);
                case MOVE -> endMove(id, source, target, targetStore, counts);
                case REMOVE_OLD -> endRemoveOld(id, counts);
            }
        } catch (Exception e) {
            log.error("Storage: {} failed", kind, e);
            save(id, counts);
            if (kind == Kind.MOVE) {
                blobs.moveTarget(null);
                RoutingBlobStore.closeLater(targetStore);
            }
            finish(id, Status.FAILED, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private void check(long id, Attachment a, boolean verify, Counts counts) throws IOException {
        Resource r = blobs.active().get(a.key);
        if (!r.exists()) {
            problem(id, a, ProblemKind.MISSING, null, counts);
            return;
        }
        long size = r.contentLength();
        if (size != a.size) {
            problem(id, a, ProblemKind.SIZE, size + " bytes instead of " + a.size, counts);
            return;
        }
        if (verify) {
            try (InputStream in = r.getInputStream()) {
                if (!sha256(in).equals(a.sha256)) {
                    problem(id, a, ProblemKind.CHECKSUM, null, counts);
                    return;
                }
            }
        }
        counts.done++;
        counts.bytes += a.size;
    }

    private void copy(long id, Attachment a, BlobStore target, Counts counts) {
        Resource there = target.get(a.key);
        try {
            if (there.exists() && there.contentLength() == a.size) {
                counts.skipped++;
                return;
            }
        } catch (IOException e) {
            // Copy it again.
        }
        StoredBlob stored;
        try (InputStream in = blobs.get(a.key).getInputStream()) {
            stored = target.put(a.key, in);
        } catch (FileNotFoundException e) {
            problem(id, a, ProblemKind.MISSING, null, counts);
            return;
        } catch (IOException e) {
            problem(id, a, ProblemKind.COPY, e.getMessage(), counts);
            return;
        }
        if (stored.size() != a.size || !stored.sha256().equals(a.sha256)) {
            // The original is damaged: the copy would be too.
            target.delete(a.key);
            problem(id, a, stored.size() != a.size ? ProblemKind.SIZE : ProblemKind.CHECKSUM,
                    stored.size() + " bytes", counts);
            return;
        }
        counts.done++;
        counts.bytes += a.size;
    }

    private void removeOld(long id, Attachment a, Counts counts) {
        BlobStore old = blobs.previous();
        if (old == null) {
            throw new IllegalStateException("There are no old copies");
        }
        if (!blobs.active().get(a.key).exists()) {
            // The only copy may be the old one: keep it.
            problem(id, a, ProblemKind.MISSING, null, counts);
            return;
        }
        old.delete(a.key);
        counts.done++;
        counts.bytes += a.size;
    }

    /** The last attachments with writes held back, then the switch. */
    private void endMove(long id, Type source, Type target, BlobStore targetStore, Counts counts) throws Exception {
        if (counts.failed > 0) {
            blobs.moveTarget(null);
            RoutingBlobStore.closeLater(targetStore);
            finish(id, Status.FAILED, counts.failed + " attachments could not be copied; nothing was switched");
            return;
        }
        blobs.withWritesPaused(() -> {
            for (List<Attachment> page = page(counts.last); !page.isEmpty(); page = page(counts.last)) {
                for (Attachment a : page) {
                    copy(id, a, targetStore, counts);
                    counts.last = a.id;
                }
            }
            save(id, counts);
            if (counts.failed > 0) {
                return null;
            }
            settings.switched(target, source);
            blobs.switchTo(targetStore, blobs.active());
            return null;
        });
        if (counts.failed > 0) {
            blobs.moveTarget(null);
            RoutingBlobStore.closeLater(targetStore);
            finish(id, Status.FAILED, counts.failed + " attachments could not be copied; nothing was switched");
            return;
        }
        log.info("Storage: the attachments were moved from {} to {}: {} copied, {} already there",
                source, target, counts.done, counts.skipped);
        finish(id, Status.DONE, null);
    }

    private void endRemoveOld(long id, Counts counts) {
        if (counts.failed > 0) {
            finish(id, Status.FAILED, counts.failed + " attachments are missing in the active store;"
                    + " their old copies were kept");
            return;
        }
        BlobStore old = blobs.previous();
        settings.switched(settings.active(), null);
        blobs.switchTo(blobs.active(), null);
        log.info("Storage: the old copies in {} were removed", old == null ? "?" : old.location());
        finish(id, Status.DONE, null);
    }

    private void cancelled(long id, Kind kind, Counts counts, BlobStore targetStore) {
        save(id, counts);
        if (kind == Kind.MOVE) {
            // The copies made so far stay: a next move skips them.
            blobs.moveTarget(null);
            RoutingBlobStore.closeLater(targetStore);
        }
        log.info("Storage: {} cancelled", kind);
        finish(id, Status.CANCELLED, null);
    }

    // --- helpers ----------------------------------------------------------------------

    private static final class Counts {
        int done;
        int skipped;
        int failed;
        long bytes;
        long last;
    }

    private Counts counts(long id) {
        return jdbc.queryForObject("select done, skipped, failed, bytes, last_attachment_id from storage_job where id = :id",
                Map.of("id", id), (rs, n) -> {
                    Counts c = new Counts();
                    c.done = rs.getInt(1);
                    c.skipped = rs.getInt(2);
                    c.failed = rs.getInt(3);
                    c.bytes = rs.getLong(4);
                    c.last = rs.getLong(5);
                    return c;
                });
    }

    private void save(long id, Counts c) {
        jdbc.update("""
                update storage_job set done = :done, skipped = :skipped, failed = :failed, bytes = :bytes,
                       last_attachment_id = :last, total = greatest(total, :done + :skipped + :failed)
                where id = :id""", new MapSqlParameterSource().addValue("id", id).addValue("done", c.done)
                .addValue("skipped", c.skipped).addValue("failed", c.failed).addValue("bytes", c.bytes)
                .addValue("last", c.last));
    }

    private void problem(long id, Attachment a, ProblemKind kind, String detail, Counts counts) {
        counts.failed++;
        jdbc.update("""
                insert into storage_job_problem (job_id, attachment_id, kind, detail)
                values (:job, :attachment, :kind, :detail)""", new MapSqlParameterSource().addValue("job", id)
                .addValue("attachment", a.id).addValue("kind", kind.name()).addValue("detail", detail));
    }

    private void finish(long id, Status status, String message) {
        jdbc.update("""
                update storage_job set status = :status, message = :message, finished_at = :now
                where id = :id""", new MapSqlParameterSource().addValue("id", id).addValue("status", status.name())
                .addValue("message", message).addValue("now", Timestamp.from(clock.instant())));
    }

    private List<Attachment> page(long after) {
        return jdbc.query("""
                select id, storage_key, size_bytes, sha256 from attachment where id > :after order by id limit :limit""",
                Map.of("after", after, "limit", PAGE),
                (rs, n) -> new Attachment(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getString(4)));
    }

    private BlobStore openTarget(Type target) {
        if (target == Type.S3 && settings.s3().settings().bucket() == null) {
            throw badRequest("storage.s3-incomplete");
        }
        try {
            return stores.open(target, settings.s3().settings());
        } catch (AttachmentStorageException e) {
            throw badRequest("storage.target-unusable", e.getMessage());
        }
    }

    static String sha256(InputStream in) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        try (DigestInputStream d = new DigestInputStream(in, digest)) {
            d.transferTo(java.io.OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}
