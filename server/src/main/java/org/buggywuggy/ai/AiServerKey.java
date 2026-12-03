/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import java.nio.file.Path;
import org.buggywuggy.common.SecretKeyFile;
import org.buggywuggy.common.SecretKeys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Encrypts the API key of the AI server in the database, with {@code data-dir/secrets/ai-server.key}.
 * Without it, the API key must be entered again.
 */
@Component
public class AiServerKey extends SecretKeyFile {

    /** Only the secrets directory (tests). */
    public AiServerKey(Path dataDir) {
        super(dataDir, SecretKeys.AI_SERVER);
    }

    @Autowired
    public AiServerKey(@Value("${buggywuggy.data-dir}") Path dataDir, Environment environment) {
        super(dataDir, SecretKeys.AI_SERVER, environment::getProperty);
    }
}
