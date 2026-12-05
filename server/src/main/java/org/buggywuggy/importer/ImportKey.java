/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer;

import java.nio.file.Path;
import org.buggywuggy.common.SecretKeyFile;
import org.buggywuggy.common.SecretKeys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Encrypts the token of a server migration while it is stored, with {@code data-dir/secrets/import.key}
 * or {@code BUGGYWUGGY_IMPORT_KEY}. Optional: without it, the token is not stored and the page of
 * the migration asks for it whenever it needs it (docs/plan-server-import.md).
 */
@Component
public class ImportKey extends SecretKeyFile {

    /** Only the secrets directory (tests). */
    public ImportKey(Path dataDir) {
        super(dataDir, SecretKeys.IMPORT);
    }

    @Autowired
    public ImportKey(@Value("${buggywuggy.data-dir}") Path dataDir, Environment environment) {
        super(dataDir, SecretKeys.IMPORT, environment::getProperty);
    }

    /** Whether the key is there, so a token can be stored. */
    public boolean available() {
        return fingerprintIfPresent() != null;
    }
}
