/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import java.io.IOException;
import java.io.InputStream;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.core.io.Resource;

/**
 * Stores file contents outside the database, addressed by a generated storage key: a random
 * UUID as 32 lower-case hex digits. A blob is never changed once it is stored; it is only
 * added and deleted. Implementations: {@link FileSystemBlobStore} (the default) and
 * {@link S3BlobStore}, chosen with {@code buggywuggy.attachment-storage.type}.
 */
public interface BlobStore {

    /** The result of storing a file. */
    record StoredBlob(String key, long size, String sha256) {
    }

    /** Stores the stream's contents under a new key. Nothing is left behind if this fails. */
    default StoredBlob put(InputStream content) throws IOException {
        return put(newKey(), content);
    }

    /**
     * Stores the stream's contents under the given key, replacing a blob with that key; readers
     * see the old or the new contents, never a part. Used to restore a backup. Nothing is left
     * behind if this fails.
     */
    StoredBlob put(String key, InputStream content) throws IOException;

    /**
     * The contents of a stored blob; {@code exists()} is false when it is missing, and
     * {@code getInputStream()} then throws {@link java.io.FileNotFoundException}.
     */
    Resource get(String key);

    /** Deletes a blob; a missing blob is not an error. */
    void delete(String key);

    /** Free space for new blobs, for the check of a restore; empty when the store does not know. */
    OptionalLong usableSpace();

    /** Where the blobs are, for the log, e.g. a directory or a bucket. */
    String location();

    /** A new random storage key. */
    static String newKey() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** Whether {@code key} has the form of a storage key. */
    static boolean isKey(String key) {
        return key != null && key.length() == 32
                && key.chars().allMatch(c -> c >= '0' && c <= '9' || c >= 'a' && c <= 'f');
    }

    /** Refuses anything that is not a storage key, so a key can never address another file or object. */
    static String checkKey(String key) {
        if (!isKey(key)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return key;
    }
}
