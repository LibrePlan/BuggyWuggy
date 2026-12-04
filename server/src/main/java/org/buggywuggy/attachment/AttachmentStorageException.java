/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

/**
 * The attachment storage cannot be used with its settings, e.g. a bucket that does not exist.
 * Stops BuggyWuggy at startup; {@link AttachmentStorageFailureAnalyzer} reports it.
 */
public class AttachmentStorageException extends IllegalStateException {

    public AttachmentStorageException(String message) {
        super(message);
    }

    public AttachmentStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
