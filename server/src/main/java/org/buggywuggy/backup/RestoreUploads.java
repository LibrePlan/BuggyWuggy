/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.buggywuggy.attachment.BlobStore;
import org.buggywuggy.attachment.S3BlobStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Where an uploaded backup waits until it is restored (docs/plan-s3-storage.md). A restore
 * reads the zip from a local file. With attachments on disk that file is all there is, in
 * {@code data-dir/restore/}. With attachments in S3 the upload is stored in the bucket as well,
 * under {@code buggywuggy.backup.s3-prefix} ({@code restore/}), and the local file is only a
 * working copy in the temporary directory: on a platform without a persistent disk no volume is
 * needed for it, and an instance that lost its working copy (a restart, or another instance
 * than the one that received it) fetches it again.
 */
@Component
public class RestoreUploads {

    private static final Logger log = LoggerFactory.getLogger(RestoreUploads.class);
    private static final Pattern ID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private final S3BlobStore bucket;
    private final String prefix;
    private final Path dir;

    public RestoreUploads(BlobStore blobs, @Value("${buggywuggy.data-dir}") Path dataDir,
            @Value("${buggywuggy.backup.s3-prefix:restore/}") String prefix) {
        this.bucket = blobs instanceof S3BlobStore s3 ? s3 : null;
        this.prefix = prefix == null ? "" : prefix.strip();
        this.dir = bucket == null
                ? dataDir.toAbsolutePath().normalize().resolve("restore")
                : Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().resolve("buggywuggy-restore");
    }

    /** Where uploads are kept, for messages. */
    public String location() {
        return bucket == null ? dir.toString() : bucket.locationOf(prefix);
    }

    /** The local file of an upload; it may not exist (yet). */
    public Path file(String id) {
        return dir.resolve(check(id) + ".zip");
    }

    /** Stores the upload: in the local file and, with S3, in the bucket. Nothing is left on failure. */
    public Path save(String id, InputStream body) throws IOException {
        Path file = file(id);
        try {
            Files.createDirectories(dir);
            try (OutputStream out = Files.newOutputStream(file)) {
                body.transferTo(out);
            }
            if (bucket != null) {
                bucket.putFile(object(id), file);
            }
            return file;
        } catch (IOException | RuntimeException e) {
            delete(id);
            throw e;
        }
    }

    /**
     * The local file of an upload, fetched from the bucket when this instance does not have it
     * (another instance received it, or this one restarted); null when there is no such upload.
     */
    public Path fetch(String id) throws IOException {
        if (!ID.matcher(id).matches()) {
            return null;
        }
        Path file = file(id);
        if (Files.exists(file)) {
            return file;
        }
        if (bucket == null) {
            return null;
        }
        Files.createDirectories(dir);
        Path part = dir.resolve(id + ".part");
        try {
            if (!bucket.getFile(object(id), part)) {
                return null;
            }
            Files.move(part, file);
            return file;
        } finally {
            Files.deleteIfExists(part);
        }
    }

    /** Deletes an upload, here and in the bucket. */
    public void delete(String id) {
        deleteQuietly(file(id));
        if (bucket != null) {
            bucket.deleteFile(object(id));
        }
    }

    /** Deletes every upload, before a new one: there is at most one. */
    public void deleteAll() {
        if (Files.isDirectory(dir)) {
            try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
                files.forEach(RestoreUploads::deleteQuietly);
            } catch (IOException e) {
                log.warn("Restore: cannot clean {}", dir, e);
            }
        }
        if (bucket != null) {
            try {
                for (String object : bucket.listFiles(prefix)) {
                    String name = object.substring(prefix.length());
                    // Only what this class wrote: the prefix may be shared with other files.
                    if (name.endsWith(".zip") && ID.matcher(name.substring(0, name.length() - 4)).matches()) {
                        bucket.deleteFile(object);
                    }
                }
            } catch (RuntimeException e) {
                log.warn("Restore: cannot clean {}: {}", location(), e.toString());
            }
        }
    }

    private String object(String id) {
        return prefix + check(id) + ".zip";
    }

    private static String check(String id) {
        if (!ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid upload id");
        }
        return id;
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Cannot delete {}", file, e);
        }
    }
}
