/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import java.time.Instant;
import java.util.List;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.common.SecretKeys;

/** Request and response bodies of backup and restore. */
public final class BackupDtos {

    private BackupDtos() {
    }

    /** Why a zip cannot be restored: {@code code} is the message key, {@code message} its text. */
    public record Problem(String code, String message) {
    }

    /** Whether second-factor logins or webhook secrets survive the restore (same key) or are reset. */
    public enum SecretOutcome {
        KEPT, RESET
    }

    /** What a backup holds, from its manifest. */
    public record Summary(String applicationVersion, @ApiNullable String commit, boolean demo, String databaseVersion,
            /** Made by an older version: the migrations bring its data up to date. */
            boolean olderVersion,
            Instant createdAt, String createdBy, long projects, long issues, long users, long attachments,
            long attachmentBytes, int missingAttachments, SecretOutcome twoFactor, long twoFactorUsers,
            SecretOutcome webhooks, long webhookCount) {
    }

    /** The result of checking an uploaded zip; {@code summary} null when it is no backup at all. */
    public record RestoreCheckResponse(String id, boolean restorable, List<Problem> problems,
            @ApiNullable Summary summary) {
    }

    /**
     * {@code confirmation} must be "RESTORE"; {@code password} and {@code code} as far as the user
     * has them. {@code verifyAttachments}: also compare the SHA-256 of attachments that are already
     * stored with the backup's, and replace damaged ones (slower: every such file is read).
     */
    public record StartRestoreRequest(String confirmation, String password, String code,
            @ApiNullable Boolean verifyAttachments) {

        public boolean verify() {
            return Boolean.TRUE.equals(verifyAttachments);
        }
    }

    /**
     * Administration → Backup: the last restore (JSON as stored), and what the current user must
     * enter to confirm a restore: the password, a second-factor code; without a password a login
     * of at most {@code recentLoginMinutes} ago. {@code keys}: where each key for secrets comes
     * from (docs/plan-env-config.md), never the key itself.
     */
    public record BackupStatusResponse(@ApiNullable String lastRestore, boolean passwordRequired,
            boolean codeRequired, int recentLoginMinutes, List<KeySource> keys) {
    }

    /** {@code name}: two-factor, webhook or ai-server; {@code where}: the variable or file. */
    public record KeySource(String name, SecretKeys.Source source, String where) {
    }
}
