/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-time tickets: the only way the AI server learns who asks. BuggyWuggy writes one for the
 * user of the session, bound to a purpose and a subject (such as the issue), committed before the
 * AI server is called; the AI server reads it from ai_read.ticket and uses it once. Only the
 * SHA-256 of the token is stored.
 */
@Component
public class AiTickets {

    public enum Purpose { ASK, DRAFT, FEEDBACK, ADMIN }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;

    public AiTickets(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A new ticket, valid for two minutes; committed when this returns. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String create(long userId, Purpose purpose, String subject) {
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String token = "aiT_" + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        jdbc.update("""
                insert into ai_ticket (token_hash, purpose, subject_hash, user_id, expires_at)
                values (?, ?, ?, ?, now() + interval '2 minutes')""",
                sha256(token), purpose.name(), sha256(subject), userId);
        return token;
    }

    static byte[] sha256(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
