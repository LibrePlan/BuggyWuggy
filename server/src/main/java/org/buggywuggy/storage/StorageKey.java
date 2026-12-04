/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import java.nio.file.Path;
import org.buggywuggy.common.SecretKeyFile;
import org.buggywuggy.common.SecretKeys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Encrypts the S3 secret set under Administration → Storage, with {@code data-dir/secrets/storage.key}
 * or {@code BUGGYWUGGY_STORAGE_KEY}. Optional: without it, the secret cannot be set on that page
 * (docs/plan-storage-admin.md).
 */
@Component
public class StorageKey extends SecretKeyFile {

    /** Only the secrets directory (tests). */
    public StorageKey(Path dataDir) {
        super(dataDir, SecretKeys.STORAGE);
    }

    @Autowired
    public StorageKey(@Value("${buggywuggy.data-dir}") Path dataDir, Environment environment) {
        super(dataDir, SecretKeys.STORAGE, environment::getProperty);
    }

    /** Whether the key is there, so the secret can be stored. */
    public boolean available() {
        return fingerprintIfPresent() != null;
    }
}
