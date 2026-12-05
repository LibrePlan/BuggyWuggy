/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.notFound;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.sql.DataSource;
import org.buggywuggy.attachment.BlobStore;
import org.buggywuggy.storage.StorageSettings;
import org.buggywuggy.attachment.BlobStore.StoredBlob;
import org.buggywuggy.backup.BackupDtos.Problem;
import org.buggywuggy.backup.BackupDtos.RestoreCheckResponse;
import org.buggywuggy.backup.BackupDtos.SecretOutcome;
import org.buggywuggy.backup.BackupDtos.StartRestoreRequest;
import org.buggywuggy.backup.BackupDtos.Summary;
import org.buggywuggy.backup.Maintenance.Phase;
import org.buggywuggy.common.SecretKeyCheck;
import org.buggywuggy.demo.DemoMode;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.security.twofactor.TwoFactorService;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Restores a backup zip (docs/plan-backup-restore.md). An upload is checked completely before
 * anything changes. The restore loads the backup into a separate schema made by the migrations
 * of the backup's version, migrates it to this version, stores the attachments the current data
 * does not have in the {@link BlobStore}, and only then replaces all data in one transaction.
 * Until that transaction commits, the current data and its attachments are untouched; after it,
 * the attachments only the old data referred to are deleted.
 */
@Service
public class RestoreService {

    private static final Logger log = LoggerFactory.getLogger(RestoreService.class);

    /** The schema the backup is loaded into before it replaces the data. */
    static final String STAGING = "bw_restore";
    /** Users who log in with single sign-on only confirm a restore within this time after logging in. */
    private static final Duration RECENT_LOGIN = Duration.ofMinutes(15);
    private static final String CONFIRMATION = "RESTORE";

    /** An uploaded and checked zip. */
    private record Upload(String id, Path file, BackupManifest manifest, List<Problem> problems) {
    }

    private final DataSource dataSource;
    private final JdbcConnectionDetails connection;
    private final BackupService backups;
    private final Maintenance maintenance;
    private final DemoMode demo;
    private final PasswordEncoder passwords;
    private final TwoFactorService twoFactor;
    private final MessageSource messages;
    private final JsonMapper json;
    private final Clock clock;
    private final BlobStore blobs;
    private final RestoreUploads uploads;
    private final Map<String, Upload> checked = new ConcurrentHashMap<>();

    public RestoreService(DataSource dataSource, JdbcConnectionDetails connection, BackupService backups,
            Maintenance maintenance, DemoMode demo, PasswordEncoder passwords, TwoFactorService twoFactor,
            MessageSource messages, JsonMapper json, Clock clock, BlobStore blobs, RestoreUploads uploads) {
        this.dataSource = dataSource;
        this.connection = connection;
        this.backups = backups;
        this.maintenance = maintenance;
        this.demo = demo;
        this.passwords = passwords;
        this.twoFactor = twoFactor;
        this.messages = messages;
        this.json = json;
        this.clock = clock;
        this.blobs = blobs;
        this.uploads = uploads;
    }

    // --- upload and check ------------------------------------------------------------

    /** Stores an uploaded zip (replacing an earlier upload) and checks it; changes nothing else. */
    public RestoreCheckResponse upload(InputStream body) {
        if (maintenance.restoring()) {
            throw conflict("backup.restore-running");
        }
        // A move changes where the upload would be kept.
        Integer storageJobs = queryInt("select count(*) from storage_job where status = 'RUNNING' and kind = 'MOVE'");
        if (storageJobs != null && storageJobs > 0) {
            throw conflict("backup.storage-job-running");
        }
        discardAll();
        String id = UUID.randomUUID().toString();
        Path file;
        try {
            file = uploads.save(id, body);
        } catch (IOException e) {
            log.warn("Restore: storing the upload failed", e);
            throw badRequest("backup.upload-failed", e.getMessage());
        }
        Upload upload = check(id, file);
        checked.put(id, upload);
        return response(upload);
    }

    public RestoreCheckResponse get(String id) {
        return response(find(id));
    }

    public void discard(String id) {
        find(id);
        checked.remove(id);
        uploads.delete(id);
    }

    private Upload check(String id, Path file) {
        List<Problem> problems = new ArrayList<>();
        BackupManifest manifest = null;
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry manifestEntry = zip.getEntry(BackupManifest.MANIFEST);
            if (manifestEntry == null) {
                problems.add(problem("backup.no-manifest"));
                return new Upload(id, file, null, problems);
            }
            try (InputStream in = zip.getInputStream(manifestEntry)) {
                manifest = json.readValue(in.readNBytes(10 * 1024 * 1024), BackupManifest.class);
            } catch (RuntimeException e) {
                problems.add(problem("backup.unknown-format"));
                return new Upload(id, file, null, problems);
            }
            if (!BackupManifest.FORMAT.equals(manifest.format())
                    || manifest.formatVersion() != BackupManifest.FORMAT_VERSION
                    || manifest.tables() == null || manifest.attachments() == null
                    || manifest.databaseVersion() == null) {
                problems.add(problem("backup.unknown-format"));
                return new Upload(id, file, null, problems);
            }
            checkVersions(manifest, problems);
            checkEntries(zip, manifest, problems);
            checkSpace(manifest, problems);
        } catch (IOException e) {
            problems.add(problem("backup.not-a-zip"));
        }
        return new Upload(id, file, manifest, problems);
    }

    private void checkVersions(BackupManifest manifest, List<Problem> problems) {
        String current = currentDatabaseVersion();
        if (MigrationVersion.fromVersion(manifest.databaseVersion())
                .isNewerThan(MigrationVersion.fromVersion(current).getVersion())) {
            problems.add(problem("backup.newer-version", manifest.applicationVersion(), backups.applicationVersion()));
        }
        if (manifest.demo() != demo.enabled()) {
            problems.add(problem(manifest.demo() ? "backup.demo-backup" : "backup.demo-installation"));
        }
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("select has_database_privilege(current_database(), 'CREATE')")) {
            if (rs.next() && !rs.getBoolean(1)) {
                problems.add(problem("backup.no-create-privilege"));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Every entry of the manifest exists with its checksum; no other entries. */
    private void checkEntries(ZipFile zip, BackupManifest manifest, List<Problem> problems) throws IOException {
        Set<String> expected = new HashSet<>();
        expected.add(BackupManifest.MANIFEST);
        for (BackupManifest.Table t : manifest.tables()) {
            if (t.name() == null || !t.name().matches("[a-z_][a-z0-9_]*") || t.columns() == null || t.columns().isEmpty()
                    || t.columns().stream().anyMatch(col -> col == null || !col.matches("[a-z_][a-z0-9_]*"))) {
                problems.add(problem("backup.unknown-format"));
                return;
            }
            expected.add(t.entry());
        }
        for (BackupManifest.Attachment a : manifest.attachments()) {
            if (a.key() == null || !a.key().matches("[0-9a-f]{32}")) {
                problems.add(problem("backup.unknown-format"));
                return;
            }
            expected.add(a.entry());
        }
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            if (!expected.contains(name)) {
                problems.add(problem("backup.unexpected-entry", name));
                return;
            }
        }
        for (BackupManifest.Table t : manifest.tables()) {
            if (!verify(zip, t.entry(), t.bytes(), t.sha256(), t.rows(), problems)) {
                return;
            }
        }
        for (BackupManifest.Attachment a : manifest.attachments()) {
            if (!verify(zip, a.entry(), a.bytes(), a.sha256(), -1, problems)) {
                return;
            }
        }
    }

    /** Reads an entry, never more than its size in the manifest; rows: newlines of a COPY file, -1 to skip. */
    private boolean verify(ZipFile zip, String name, long bytes, String sha256, long rows, List<Problem> problems)
            throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) {
            problems.add(problem("backup.missing-entry", name));
            return false;
        }
        BackupService.Digesting digest = new BackupService.Digesting(OutputStream.nullOutputStream());
        long lines = 0;
        try (InputStream in = zip.getInputStream(entry)) {
            byte[] buffer = new byte[64 * 1024];
            int n;
            while ((n = in.read(buffer)) > 0) {
                digest.write(buffer, 0, n);
                if (digest.bytes > bytes) {
                    break;
                }
                for (int i = 0; i < n; i++) {
                    if (buffer[i] == '\n') {
                        lines++;
                    }
                }
            }
        }
        if (digest.bytes != bytes || !digest.sha256().equals(sha256) || (rows >= 0 && lines != rows)) {
            problems.add(problem("backup.checksum", name));
            return false;
        }
        return true;
    }

    private void checkSpace(BackupManifest manifest, List<Problem> problems) {
        OptionalLong free = blobs.usableSpace();
        if (free.isEmpty()) {
            return;  // e.g. object storage, which has no fixed size
        }
        long attachments = manifest.attachments().stream().mapToLong(BackupManifest.Attachment::bytes).sum();
        // The attachments are stored next to the current ones before the swap.
        if (free.getAsLong() < attachments + 100L * 1024 * 1024) {
            problems.add(problem("backup.disk-space", attachments / (1024 * 1024) + 100,
                    free.getAsLong() / (1024 * 1024)));
        }
    }

    private RestoreCheckResponse response(Upload u) {
        BackupManifest m = u.manifest();
        Summary summary = null;
        if (m != null) {
            Map<String, String> current = backups.secretKeyFingerprints();
            Map<String, String> theirs = m.secretKeys() == null ? Map.of() : m.secretKeys();
            boolean sameTwoFactorKey = current.get("two-factor").equals(theirs.get("two-factor"));
            boolean sameWebhookKey = current.get("webhook").equals(theirs.get("webhook"));
            summary = new Summary(m.applicationVersion(), m.commit(), m.demo(), m.databaseVersion(),
                    MigrationVersion.fromVersion(m.databaseVersion())
                            .compareTo(MigrationVersion.fromVersion(currentDatabaseVersion())) < 0,
                    m.createdAt(), m.createdBy(), m.rowsOf("project"), m.rowsOf("issue"), m.rowsOf("user_account"),
                    m.attachments().size(), m.attachments().stream().mapToLong(BackupManifest.Attachment::bytes).sum(),
                    m.missingAttachments() == null ? 0 : m.missingAttachments().size(),
                    sameTwoFactorKey ? SecretOutcome.KEPT : SecretOutcome.RESET, m.rowsOf("user_two_factor"),
                    sameWebhookKey ? SecretOutcome.KEPT : SecretOutcome.RESET, m.rowsOf("webhook"));
        }
        return new RestoreCheckResponse(u.id(), u.problems().isEmpty(), u.problems(), summary);
    }

    // --- start -----------------------------------------------------------------------

    /**
     * Starts the restore of a checked upload after the confirmation: "RESTORE", the password (or
     * a recent login with single sign-on) and the second factor when the user has one.
     */
    public void start(BuggyWuggyPrincipal user, String id, StartRestoreRequest request) {
        Upload upload = find(id);
        if (!upload.problems().isEmpty()) {
            throw conflict("backup.not-restorable");
        }
        if (!CONFIRMATION.equals(request.confirmation())) {
            throw badRequest("backup.confirmation", CONFIRMATION);
        }
        confirmIdentity(user, request);
        Integer imports = queryInt("select count(*) from import_job where status = 'RUNNING'");
        if (imports != null && imports > 0) {
            throw conflict("backup.import-running");
        }
        Integer storageJobs = queryInt("select count(*) from storage_job where status = 'RUNNING'");
        if (storageJobs != null && storageJobs > 0) {
            throw conflict("backup.storage-job-running");
        }
        if (!maintenance.begin()) {
            throw conflict("backup.restore-running");
        }
        checked.remove(id);
        log.info("Restore started by {} from a backup of {} made on {} by {}", user.getUsername(),
                upload.manifest().applicationVersion(), upload.manifest().createdAt(), upload.manifest().createdBy());
        boolean verify = request.verify();
        Thread.ofPlatform().name("restore").start(() -> run(upload, user.getUsername(), verify));
    }

    private void confirmIdentity(BuggyWuggyPrincipal user, StartRestoreRequest request) {
        record Account(String passwordHash, Instant lastLogin) {
        }
        Account account;
        try (Connection c = dataSource.getConnection();
                PreparedStatement s = c.prepareStatement(
                        "select password_hash, last_login_at from user_account where id = ?")) {
            s.setLong(1, user.id());
            try (ResultSet rs = s.executeQuery()) {
                rs.next();
                Timestamp last = rs.getTimestamp(2);
                account = new Account(rs.getString(1), last == null ? null : last.toInstant());
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        if (account.passwordHash() != null) {
            if (request.password() == null || !passwords.matches(request.password(), account.passwordHash())) {
                throw badRequest("backup.password");
            }
        } else if (account.lastLogin() == null || account.lastLogin().isBefore(clock.instant().minus(RECENT_LOGIN))) {
            throw badRequest("backup.login-again", RECENT_LOGIN.toMinutes());
        }
        if (twoFactor.isEnrolled(user.id())
                && (request.code() == null || twoFactor.verify(user.id(), request.code())
                        == TwoFactorService.Verification.FAILED)) {
            throw badRequest("backup.two-factor-code");
        }
    }

    // --- the restore -----------------------------------------------------------------

    private void run(Upload upload, String username, boolean verify) {
        BackupManifest manifest = upload.manifest();
        // Attachments this restore stored that the current data does not refer to: deleted again
        // when the restore fails before the swap.
        Set<String> stored = new HashSet<>();
        DriverManagerDataSource staging = stagingDataSource();
        try (ZipFile zip = new ZipFile(upload.file().toFile())) {
            maintenance.progress(Phase.STAGING, 0, 0, null);
            execute("drop schema if exists " + STAGING + " cascade");
            execute("create schema " + STAGING);
            flyway(staging).target(manifest.databaseVersion()).load().migrate();

            load(staging, zip, manifest);

            maintenance.progress(Phase.MIGRATING, 0, 0, null);
            flyway(staging).load().migrate();

            Set<String> current = currentAttachmentKeys();
            int repaired = storeAttachments(zip, manifest, current, stored, verify);

            maintenance.progress(Phase.SWAPPING, 0, 0, null);
            swap(manifest, username, verify ? repaired : null);
            stored.clear();  // the restored data refers to them now
            deleteAttachmentsOfOldData(current, manifest);

            execute("drop schema " + STAGING + " cascade");
            uploads.delete(upload.id());
            maintenance.done(clock.instant());
            log.info("Restore done: the data of the backup made on {} by {} replaced all data",
                    manifest.createdAt(), manifest.createdBy());
        } catch (Exception e) {
            log.error("Restore failed; the data is unchanged", e);
            try {
                execute("drop schema if exists " + STAGING + " cascade");
            } catch (RuntimeException cleanup) {
                log.warn("Restore: cannot drop the schema {}", STAGING, cleanup);
            }
            stored.forEach(blobs::delete);
            uploads.delete(upload.id());
            maintenance.failed(clock.instant(), e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    /** The backup into the staging schema, which the migrations made at the backup's version. */
    private void load(DataSource staging, ZipFile zip, BackupManifest manifest) throws SQLException, IOException {
        try (Connection c = staging.getConnection()) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                s.execute("set search_path to " + STAGING + ", public");
            }
            List<DatabaseSchema.ForeignKey> keys = DatabaseSchema.foreignKeys(c, STAGING);
            DatabaseSchema.dropForeignKeys(c, STAGING, keys);
            Map<String, List<String>> tables = DatabaseSchema.dataTables(c, STAGING);
            try (Statement s = c.createStatement()) {
                s.execute("truncate table " + String.join(", ",
                        tables.keySet().stream().map(t -> STAGING + "." + DatabaseSchema.q(t)).toList()));
            }
            CopyManager copy = c.unwrap(PGConnection.class).getCopyAPI();
            int n = 0;
            for (BackupManifest.Table t : manifest.tables()) {
                maintenance.progress(Phase.LOADING, ++n, manifest.tables().size(), t.name());
                if (!tables.containsKey(t.name())) {
                    throw new IllegalStateException("The backup has a table " + t.name()
                            + " that database version " + manifest.databaseVersion() + " does not have");
                }
                try (InputStream in = zip.getInputStream(zip.getEntry(t.entry()))) {
                    long rows = copy.copyIn("copy " + STAGING + "." + DatabaseSchema.q(t.name()) + " ("
                            + DatabaseSchema.columnList(t.columns()) + ") from stdin", in);
                    if (rows != t.rows()) {
                        throw new IllegalStateException("Table " + t.name() + ": " + rows + " rows loaded, "
                                + t.rows() + " in the backup");
                    }
                }
            }
            DatabaseSchema.addForeignKeys(c, STAGING, keys);
            c.commit();
        }
    }

    private Set<String> currentAttachmentKeys() throws SQLException {
        Set<String> keys = new HashSet<>();
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("select storage_key from attachment")) {
            while (rs.next()) {
                keys.add(rs.getString(1));
            }
        }
        return keys;
    }

    /**
     * Stores the backup's attachments under their own keys, except those the current data
     * already has. A key is a random UUID that is never reused for other contents, so a stored
     * blob with the key and the size of the backup's file is that file; the current data keeps
     * it as it is. Only a blob of the current data that is missing or damaged (of another size)
     * is written, with the backup's contents. The others the restore stores are added to
     * {@code stored}, so a failed restore can delete them.
     */
    /** Returns the number of damaged attachments replaced (only found with {@code verify}). */
    private int storeAttachments(ZipFile zip, BackupManifest manifest, Set<String> current, Set<String> stored,
            boolean verify) throws IOException {
        int n = 0;
        int kept = 0;
        int repaired = 0;
        for (BackupManifest.Attachment a : manifest.attachments()) {
            if (++n % 50 == 1 || n == manifest.attachments().size()) {
                maintenance.progress(Phase.ATTACHMENTS, n, manifest.attachments().size(), null);
            }
            if (current.contains(a.key()) && hasSize(a.key(), a.bytes())) {
                if (!verify || hasChecksum(a.key(), a.sha256())) {
                    kept++;
                    continue;
                }
                // Damaged without changing its size: the backup has the right contents.
                log.warn("Restore: attachment {} differs from the backup's checksum; replaced by the backup's copy",
                        a.key());
                repaired++;
            }
            if (!current.contains(a.key())) {
                stored.add(a.key());
            }
            StoredBlob blob;
            try (InputStream in = zip.getInputStream(zip.getEntry(a.entry()))) {
                blob = blobs.put(a.key(), in);
            }
            if (blob.size() != a.bytes() || !blob.sha256().equals(a.sha256())) {
                throw new IOException("Attachment " + a.key() + " differs from the backup's checksum");
            }
        }
        log.info("Restore: {} attachments stored, {} already present{}", manifest.attachments().size() - kept, kept,
                verify ? " and verified with SHA-256, " + repaired + " damaged ones replaced" : "");
        return repaired;
    }

    /** Whether the stored blob has this SHA-256; reads all of it. */
    private boolean hasChecksum(String key, String sha256) throws IOException {
        BackupService.Digesting digest = new BackupService.Digesting(OutputStream.nullOutputStream());
        try (InputStream in = blobs.get(key).getInputStream()) {
            in.transferTo(digest);
        }
        return digest.sha256().equals(sha256);
    }

    private boolean hasSize(String key, long bytes) throws IOException {
        Resource blob = blobs.get(key);
        return blob.exists() && blob.contentLength() == bytes;
    }

    /** After the swap: the attachments that only the replaced data referred to. */
    private void deleteAttachmentsOfOldData(Set<String> current, BackupManifest manifest) {
        Set<String> restored = new HashSet<>();
        manifest.attachments().forEach(a -> restored.add(a.key()));
        int deleted = 0;
        for (String key : current) {
            if (!restored.contains(key) && BlobStore.isKey(key)) {
                blobs.delete(key);
                deleted++;
            }
        }
        log.info("Restore: {} attachments of the replaced data deleted", deleted);
    }

    /** Replaces all data with that of the staging schema, in one transaction. */
    /** {@code repaired}: damaged attachments replaced; null when existing ones were not verified. */
    private void swap(BackupManifest manifest, String username, Integer repaired) throws SQLException {
        try (Connection c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try {
                String schema;
                try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("select current_schema()")) {
                    rs.next();
                    schema = rs.getString(1);
                }
                try (Statement s = c.createStatement()) {
                    s.execute("set local lock_timeout = '60s'");
                }
                // Where the attachments are is a fact of this installation, not of the backup: a
                // test copy restored from production must never write into production's bucket.
                Map<String, String> storage = new LinkedHashMap<>();
                try (PreparedStatement s = c.prepareStatement(
                        "select key, value::text from application_setting where key like ?")) {
                    s.setString(1, StorageSettings.KEYS_LIKE);
                    try (ResultSet rs = s.executeQuery()) {
                        while (rs.next()) {
                            storage.put(rs.getString(1), rs.getString(2));
                        }
                    }
                }
                Map<String, List<String>> tables = DatabaseSchema.tables(c, schema);
                tables.remove("flyway_schema_history");
                Map<String, List<String>> staged = DatabaseSchema.dataTables(c, STAGING);
                Map<String, String> identities = DatabaseSchema.identityColumns(c, schema);
                List<DatabaseSchema.ForeignKey> keys = DatabaseSchema.foreignKeys(c, schema);
                DatabaseSchema.dropForeignKeys(c, schema, keys);
                try (Statement s = c.createStatement()) {
                    // The login sessions too: everyone logs in again, with the accounts of the backup.
                    s.execute("truncate table " + String.join(", ",
                            tables.keySet().stream().map(t -> DatabaseSchema.q(schema) + "." + DatabaseSchema.q(t))
                                    .toList()));
                    for (Map.Entry<String, List<String>> t : staged.entrySet()) {
                        List<String> columns = tables.get(t.getKey());
                        if (columns == null) {
                            throw new IllegalStateException("Table " + t.getKey() + " is not in this database");
                        }
                        String list = DatabaseSchema.columnList(columns);
                        s.execute("insert into " + DatabaseSchema.q(schema) + "." + DatabaseSchema.q(t.getKey())
                                + " (" + list + ")" + (identities.containsKey(t.getKey()) ? " overriding system value" : "")
                                + " select " + list + " from " + STAGING + "." + DatabaseSchema.q(t.getKey()));
                    }
                    for (Map.Entry<String, String> id : identities.entrySet()) {
                        String table = DatabaseSchema.q(schema) + "." + DatabaseSchema.q(id.getKey());
                        s.execute("select setval(pg_get_serial_sequence('" + table.replace("'", "''") + "', '"
                                + id.getValue() + "'), coalesce((select max(" + DatabaseSchema.q(id.getValue())
                                + ") from " + table + "), 0) + 1, false)");
                    }
                }
                DatabaseSchema.addForeignKeys(c, schema, keys);
                afterLoad(c, manifest, username, repaired, storage);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    /**
     * Nothing waiting in the backup is sent now; secrets of another key are reset; the restore
     * is remembered.
     */
    private void afterLoad(Connection c, BackupManifest manifest, String username, Integer repaired,
            Map<String, String> storage) throws SQLException {
        Map<String, String> current = backups.secretKeyFingerprints();
        Map<String, String> theirs = manifest.secretKeys() == null ? Map.of() : manifest.secretKeys();
        Timestamp now = Timestamp.from(clock.instant());
        try (PreparedStatement mail = c.prepareStatement("""
                update mail_message set status = 'FAILED', last_error = 'Not sent: a backup was restored'
                where status = 'PENDING'""");
                PreparedStatement outbox = c.prepareStatement("""
                update outbox_event set processed_at = ?, last_error = 'Not processed: a backup was restored'
                where processed_at is null""");
                PreparedStatement webhooks = c.prepareStatement("""
                update webhook_delivery set status = 'FAILED', last_error = 'Not sent: a backup was restored'
                where status = 'PENDING'""")) {
            mail.executeUpdate();
            outbox.setTimestamp(1, now);
            outbox.executeUpdate();
            webhooks.executeUpdate();
        }
        try (Statement s = c.createStatement()) {
            // Other data, other ids: an AI server must rebuild its index, not follow the changes
            // the load wrote.
            s.execute("delete from integration_change");
            s.execute("insert into integration_change (kind) values ('RESET')");
            s.execute("delete from ai_instance");
            s.execute("insert into ai_instance default values");
            // A backup made during a storage job has it as running: it runs here no more.
            s.execute("update storage_job set status = 'INTERRUPTED', finished_at = now()"
                    + " where status = 'RUNNING'");
            // Tokens of server migrations are temporary: asked for again after a restore.
            s.execute("""
                    do $$ begin
                        if to_regclass('import_migration') is not null then
                            update import_migration set token_encrypted = null, token_used_at = null;
                            update import_migration_project set queued_at = null;
                        end if;
                    end $$""");
        }
        try (Statement s = c.createStatement()) {
            if (!current.get("two-factor").equals(theirs.get("two-factor"))) {
                // The secrets were encrypted with another key: set up again at the next login.
                s.execute("delete from user_recovery_code");
                s.execute("delete from user_two_factor");
                log.warn("Restore: the backup has another two-factor key; second-factor login was reset");
            }
            if (!current.get("webhook").equals(theirs.get("webhook"))) {
                s.execute("update webhook set active = false, secret_encrypted = ''::bytea");
                log.warn("Restore: the backup has another webhook key; webhooks were switched off without secret");
            }
            // Older backups did not record the AI server key: then its secret is kept.
            if (theirs.containsKey("ai-server") && !current.get("ai-server").equals(theirs.get("ai-server"))) {
                s.execute("delete from application_setting where key = 'ai-server.api-key'");
                log.warn("Restore: the backup has another AI server key; the AI server's API key was removed");
            }
        }
        try (PreparedStatement s = c.prepareStatement("""
                insert into application_setting (key, value) values ('%s', cast(? as jsonb))
                on conflict (key) do update set value = excluded.value""".formatted(SecretKeyCheck.SETTING))) {
            // The keys of this installation, not those the backup recorded (SecretKeyCheck).
            s.setString(1, json.writeValueAsString(current));
            s.executeUpdate();
        }
        try (PreparedStatement delete = c.prepareStatement("delete from application_setting where key like ?");
                PreparedStatement insert = c.prepareStatement(
                        "insert into application_setting (key, value) values (?, cast(? as jsonb))")) {
            delete.setString(1, StorageSettings.KEYS_LIKE);
            delete.executeUpdate();
            for (Map.Entry<String, String> setting : storage.entrySet()) {
                insert.setString(1, setting.getKey());
                insert.setString(2, setting.getValue());
                insert.executeUpdate();
            }
        }
        try (PreparedStatement s = c.prepareStatement("""
                insert into application_setting (key, value) values ('backup.last-restore', cast(? as jsonb))
                on conflict (key) do update set value = excluded.value""")) {
            Map<String, String> record = new LinkedHashMap<>(Map.of(
                    "restoredAt", clock.instant().toString(), "restoredBy", username,
                    "backupCreatedAt", String.valueOf(manifest.createdAt()),
                    "backupCreatedBy", String.valueOf(manifest.createdBy()),
                    "backupVersion", String.valueOf(manifest.applicationVersion())));
            if (repaired != null) {
                record.put("attachmentsRepaired", String.valueOf(repaired));
            }
            s.setString(1, json.writeValueAsString(record));
            s.executeUpdate();
        }
    }

    public BackupDtos.BackupStatusResponse status(BuggyWuggyPrincipal user) {
        boolean password;
        try (Connection c = dataSource.getConnection();
                PreparedStatement s = c.prepareStatement("select password_hash is not null from user_account where id = ?")) {
            s.setLong(1, user.id());
            try (ResultSet rs = s.executeQuery()) {
                password = rs.next() && rs.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return new BackupDtos.BackupStatusResponse(lastRestore(), password, twoFactor.isEnrolled(user.id()),
                (int) RECENT_LOGIN.toMinutes(), backups.keySources());
    }

    /** When the last restore was, from {@code application_setting}; null when never. */
    public String lastRestore() {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
                ResultSet rs = s.executeQuery(
                        "select value::text from application_setting where key = 'backup.last-restore'")) {
            return rs.next() ? rs.getString(1) : null;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    // --- helpers ---------------------------------------------------------------------

    private org.flywaydb.core.api.configuration.FluentConfiguration flyway(DataSource staging) {
        return Flyway.configure().dataSource(staging).schemas(STAGING).defaultSchema(STAGING)
                .locations("classpath:db/migration");
    }

    /** Own connections for the staging schema, so a changed search path never reaches the pool. */
    private DriverManagerDataSource stagingDataSource() {
        DriverManagerDataSource ds = new DriverManagerDataSource(connection.getJdbcUrl(), connection.getUsername(),
                connection.getPassword());
        java.util.Properties properties = new java.util.Properties();
        properties.setProperty("options", "-c search_path=" + STAGING + ",public");
        ds.setConnectionProperties(properties);
        return ds;
    }

    private String currentDatabaseVersion() {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
                ResultSet rs = s.executeQuery("select current_schema()")) {
            rs.next();
            return DatabaseSchema.flywayVersion(c, rs.getString(1));
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private void execute(String sql) {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    private Integer queryInt(String sql) {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement();
                ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : null;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The checked upload; one this instance does not know (with S3: received by another instance,
     * or before a restart) is fetched from the bucket and checked again.
     */
    private Upload find(String id) {
        Upload upload = checked.get(id);
        if (upload != null) {
            return upload;
        }
        Path file;
        try {
            file = uploads.fetch(id);
        } catch (IOException e) {
            log.warn("Restore: fetching upload {} from {} failed", id, uploads.location(), e);
            throw badRequest("backup.upload-failed", e.getMessage());
        }
        if (file == null) {
            throw notFound("backup.upload-not-found");
        }
        return checked.computeIfAbsent(id, i -> check(i, file));
    }

    private Problem problem(String code, Object... args) {
        return new Problem(code, messages.getMessage(code, args, code, LocaleContextHolder.getLocale()));
    }

    private void discardAll() {
        checked.clear();
        uploads.deleteAll();
    }

}
