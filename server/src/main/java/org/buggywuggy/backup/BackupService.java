/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import java.io.FileNotFoundException;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.sql.DataSource;
import org.buggywuggy.ai.AiServerKey;
import org.buggywuggy.attachment.BlobStore;
import org.buggywuggy.common.SecretKeys;
import org.buggywuggy.demo.DemoMode;
import org.buggywuggy.security.twofactor.TwoFactorKey;
import org.buggywuggy.importer.ImportKey;
import org.buggywuggy.storage.StorageKey;
import org.buggywuggy.webhook.WebhookKey;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.info.GitProperties;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes a backup zip (docs/plan-backup-restore.md): every table in PostgreSQL's COPY format,
 * read in one snapshot, then the attachments of that snapshot from the {@link BlobStore}, then
 * {@code manifest.json}. Needs no {@code pg_dump} and streams: the memory used does not grow
 * with the data.
 */
@Service
public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);

    private final DataSource dataSource;
    private final BlobStore blobs;
    private final DemoMode demo;
    private final String version;
    private final String commit;
    private final TwoFactorKey twoFactorKey;
    private final WebhookKey webhookKey;
    private final AiServerKey aiServerKey;
    private final StorageKey storageKey;
    private final ImportKey importKey;
    private final JsonMapper json;
    private final Clock clock;

    public BackupService(DataSource dataSource, BlobStore blobs, DemoMode demo,
            ObjectProvider<BuildProperties> build, ObjectProvider<GitProperties> git, TwoFactorKey twoFactorKey,
            WebhookKey webhookKey, AiServerKey aiServerKey, StorageKey storageKey, ImportKey importKey, JsonMapper json,
            Clock clock) {
        this.dataSource = dataSource;
        this.blobs = blobs;
        this.demo = demo;
        BuildProperties b = build.getIfAvailable();
        GitProperties g = git.getIfAvailable();
        this.version = b == null ? "development" : b.getVersion();
        this.commit = g == null ? null : g.getShortCommitId();
        this.twoFactorKey = twoFactorKey;
        this.webhookKey = webhookKey;
        this.aiServerKey = aiServerKey;
        this.storageKey = storageKey;
        this.importKey = importKey;
        this.json = json;
        this.clock = clock;
    }

    /** The version of this BuggyWuggy, for the manifest and the checks of a restore. */
    String applicationVersion() {
        return version;
    }

    /** Where each key for secrets comes from, for Administration → Backup. */
    List<BackupDtos.KeySource> keySources() {
        return Stream.of(twoFactorKey, webhookKey, aiServerKey, storageKey, importKey).map(k -> {
            SecretKeys.Resolved r = k.source();
            return new BackupDtos.KeySource(k.spec().name(), r.source(), r.where());
        }).toList();
    }

    Map<String, String> secretKeyFingerprints() {
        Map<String, String> keys = new LinkedHashMap<>();
        keys.put("two-factor", twoFactorKey.fingerprint());
        keys.put("webhook", webhookKey.fingerprint());
        keys.put("ai-server", aiServerKey.fingerprint());
        // Optional: recorded only when there is one.
        String storage = storageKey.fingerprintIfPresent();
        if (storage != null) {
            keys.put("storage", storage);
        }
        String imports = importKey.fingerprintIfPresent();
        if (imports != null) {
            keys.put("import", imports);
        }
        return keys;
    }

    /** Writes the backup of this installation to {@code out}, which is left open. */
    public BackupManifest write(OutputStream out, String createdBy) throws IOException {
        return write(dataSource, blobs, out, createdBy);
    }

    /** As {@link #write(OutputStream, String)}, of another database and attachment store (tests). */
    BackupManifest write(DataSource source, BlobStore attachmentStore, OutputStream out, String createdBy)
            throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out);
        List<BackupManifest.Table> tables = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        String databaseVersion;
        String postgresVersion;
        try (Connection c = source.getConnection()) {
            c.setAutoCommit(false);
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            c.setReadOnly(true);
            try {
                String schema = currentSchema(c);
                databaseVersion = DatabaseSchema.flywayVersion(c, schema);
                postgresVersion = queryString(c, "show server_version");
                CopyManager copy = c.unwrap(PGConnection.class).getCopyAPI();
                for (Map.Entry<String, List<String>> t : DatabaseSchema.dataTables(c, schema).entrySet()) {
                    String entry = BackupManifest.DATABASE_DIR + t.getKey() + ".copy";
                    zip.putNextEntry(new ZipEntry(entry));
                    Digesting body = new Digesting(zip);
                    long rows = copy.copyOut("copy " + DatabaseSchema.q(schema) + "." + DatabaseSchema.q(t.getKey())
                            + " (" + DatabaseSchema.columnList(t.getValue()) + ") to stdout", body);
                    zip.closeEntry();
                    tables.add(new BackupManifest.Table(t.getKey(), t.getValue(), rows, body.bytes, body.sha256()));
                }
                try (Statement s = c.createStatement();
                        ResultSet rs = s.executeQuery("select storage_key from attachment order by storage_key")) {
                    while (rs.next()) {
                        keys.add(rs.getString(1));
                    }
                }
            } finally {
                c.rollback();
            }
        } catch (SQLException e) {
            throw new IOException("Cannot read the database for the backup: " + e.getMessage(), e);
        }

        // Attachments are never changed, only added and deleted: those of the snapshot suffice.
        List<BackupManifest.Attachment> attachments = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String key : keys) {
            if (!BlobStore.isKey(key)) {
                missing.add(key);
                continue;
            }
            // Opened before the zip entry starts, so a missing file leaves no empty entry behind.
            InputStream in;
            try {
                in = attachmentStore.get(key).getInputStream();
            } catch (FileNotFoundException e) {
                missing.add(key);
                continue;
            } catch (IOException e) {
                throw new IOException("Cannot read attachment " + key + ": " + e.getMessage(), e);
            }
            BackupManifest.Attachment entry = new BackupManifest.Attachment(key, 0, "");
            Digesting body;
            try (in) {
                zip.putNextEntry(new ZipEntry(entry.entry()));
                body = new Digesting(zip);
                in.transferTo(body);
            } catch (IOException e) {
                throw new IOException("Cannot read attachment " + key + ": " + e.getMessage(), e);
            }
            zip.closeEntry();
            attachments.add(new BackupManifest.Attachment(key, body.bytes, body.sha256()));
        }
        if (!missing.isEmpty()) {
            log.warn("Backup: {} attachment files are missing in {}", missing.size(), attachmentStore.location());
        }

        BackupManifest manifest = new BackupManifest(BackupManifest.FORMAT, BackupManifest.FORMAT_VERSION, version,
                commit, demo.enabled(), databaseVersion, clock.instant(), createdBy, postgresVersion, tables,
                attachments, missing, secretKeyFingerprints());
        zip.putNextEntry(new ZipEntry(BackupManifest.MANIFEST));
        zip.write(json.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest));
        zip.closeEntry();
        zip.finish();
        log.info("Backup made by {}: {} tables, {} attachments, database version {}", createdBy, tables.size(),
                attachments.size(), databaseVersion);
        return manifest;
    }

    private static String currentSchema(Connection c) throws SQLException {
        return queryString(c, "select current_schema()");
    }

    private static String queryString(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    static MessageDigest newSha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Passes bytes on, counting them and computing their SHA-256; closing it leaves the target open. */
    static final class Digesting extends FilterOutputStream {

        private final MessageDigest digest = newSha256();
        long bytes;

        Digesting(OutputStream target) {
            super(target);
        }

        @Override
        public void write(int b) throws IOException {
            out.write(b);
            digest.update((byte) b);
            bytes++;
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            out.write(b, off, len);
            digest.update(b, off, len);
            bytes += len;
        }

        @Override
        public void close() {
            // The zip stays open for the next entry.
        }

        String sha256() {
            return HexFormat.of().formatHex(digest.digest());
        }
    }
}
