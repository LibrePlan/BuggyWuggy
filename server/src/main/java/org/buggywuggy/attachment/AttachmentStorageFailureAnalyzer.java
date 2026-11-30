/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Reports wrong attachment storage settings at the end of the log, as "APPLICATION FAILED TO
 * START" with what is wrong and what to do, instead of only deep in a chain of exceptions.
 * Registered in {@code META-INF/spring.factories}.
 */
public class AttachmentStorageFailureAnalyzer extends AbstractFailureAnalyzer<AttachmentStorageException> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, AttachmentStorageException cause) {
        return new FailureAnalysis(cause.getMessage(), "Check the attachment storage settings"
                + " (buggywuggy.attachment-storage.* in the configuration file, or BUGGYWUGGY_ATTACHMENT_STORAGE,"
                + " BUGGYWUGGY_S3_* and AWS_* environment variables); see \"Attachment storage\" in"
                + " docs/installation.md.", cause);
    }
}
