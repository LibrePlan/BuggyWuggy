/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * {@code manifest.json} of a backup zip (docs/plan-backup-restore.md): what the backup is, and a
 * checksum of every other entry. It is the last entry of the zip, as the checksums are only known
 * once everything else is written; a zip that broke off while downloading has no manifest.
 */
public record BackupManifest(
        String format,
        int formatVersion,
        String applicationVersion,
        String commit,
        boolean demo,
        String databaseVersion,
        Instant createdAt,
        String createdBy,
        String postgresVersion,
        List<Table> tables,
        List<Attachment> attachments,
        List<String> missingAttachments,
        /** SHA-256 of each key file in {@code <data dir>/secrets/}: "two-factor", "webhook". */
        Map<String, String> secretKeys) {

    public static final String FORMAT = "buggywuggy-backup";
    public static final int FORMAT_VERSION = 1;
    public static final String MANIFEST = "manifest.json";
    public static final String DATABASE_DIR = "database/";
    public static final String ATTACHMENTS_DIR = "attachments/";

    /** {@code database/<name>.copy}: PostgreSQL's COPY text format of {@code columns}. */
    public record Table(String name, List<String> columns, long rows, long bytes, String sha256) {

        public String entry() {
            return DATABASE_DIR + name + ".copy";
        }
    }

    /** {@code attachments/<xx>/<key>}, as in the data directory. */
    public record Attachment(String key, long bytes, String sha256) {

        public String entry() {
            return ATTACHMENTS_DIR + key.substring(0, 2) + "/" + key;
        }
    }

    public long rowsOf(String table) {
        return tables.stream().filter(t -> t.name().equals(table)).mapToLong(Table::rows).findFirst().orElse(0);
    }
}
