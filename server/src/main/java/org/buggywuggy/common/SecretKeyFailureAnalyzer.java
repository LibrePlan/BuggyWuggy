/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/** A readable start-up failure for missing or changed keys, instead of a stack trace. */
public class SecretKeyFailureAnalyzer extends AbstractFailureAnalyzer<SecretKeyCheck.SecretKeyException> {

    @Override
    protected FailureAnalysis analyze(Throwable root, SecretKeyCheck.SecretKeyException cause) {
        return new FailureAnalysis(
                "BuggyWuggy did not start: a key for secrets in the database is missing or wrong.\n\n- "
                        + String.join("\n- ", cause.problems()),
                "See \"Keys for secrets\" in docs/installation.md. Never start BuggyWuggy with new keys"
                        + " to get past this: the secrets encrypted with the old ones would be lost.",
                cause);
    }
}
