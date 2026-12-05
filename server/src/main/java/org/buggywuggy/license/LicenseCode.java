/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.license;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Challenges, references and license (donation) codes, signed by the BuggyWuggy project with the
 * private key that belongs to {@link #PUBLIC_KEY}. A code is a prefix and, in base64url, the last
 * valid day (epoch day, 4 bytes) and an Ed25519 signature:
 * <ul>
 * <li>{@code BWL1-}: of "BuggyWuggy license v1|CHALLENGE|VALID-UNTIL", for a code answering a
 * quotation request (before donations went through Open Collective);
 * <li>{@code BWL2-}: of "BuggyWuggy license v2|REFERENCE|VALID-UNTIL", where the reference is
 * derived from the challenge ({@link #reference}). The reference is public (it goes with the
 * donation to Open Collective); the challenge stays secret, so only the installation that holds
 * it can show that a code is its own.
 * </ul>
 */
@Component
public class LicenseCode {

    /**
     * The public key of the license codes (X.509, base64): codes signed with another key are
     * refused.
     */
    static final String PUBLIC_KEY = "MCowBQYDK2VwAyEA7Qq8r4iVOGYM/UnLfb81CgnUHLxSoErriXnB50vqK2k=";

    static final String PREFIX = "BWL1-";
    static final String PREFIX_V2 = "BWL2-";

    /** A reference: D and four groups of four characters of Crockford's base32. */
    public static final Pattern REFERENCE = Pattern.compile("D(-[0-9A-HJKMNP-TV-Z]{4}){4}");

    /** Crockford's base32: no I, L, O or U, so a challenge can be read and typed. */
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();

    private final PublicKey key;
    private final SecureRandom random = new SecureRandom();

    public LicenseCode() {
        this(PUBLIC_KEY);
    }

    LicenseCode(String publicKey) {
        try {
            this.key = KeyFactory.getInstance("Ed25519")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publicKey)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Invalid license public key", e);
        }
    }

    /** A new challenge such as BW-7K2D-QX9M-4RTA-P0ZC (80 random bits). */
    public String newChallenge() {
        StringBuilder challenge = new StringBuilder("BW");
        for (int i = 0; i < 16; i++) {
            if (i % 4 == 0) {
                challenge.append('-');
            }
            challenge.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return challenge.toString();
    }

    /**
     * The public reference of a challenge, such as D-4RTA-P0ZC-7K2D-QX9M: the first 80 bits of the
     * SHA-256 of the challenge (in capitals), in Crockford's base32.
     */
    public static String reference(String challenge) {
        byte[] hash;
        try {
            hash = MessageDigest.getInstance("SHA-256")
                    .digest(challenge.strip().toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        StringBuilder reference = new StringBuilder("D");
        for (int i = 0; i < 16; i++) {
            // Character i holds bits 5i to 5i+4 of the hash.
            int bit = 5 * i;
            int value = ((hash[bit / 8] & 0xff) << 8 | (hash[bit / 8 + 1] & 0xff)) >> (11 - bit % 8) & 0x1f;
            if (i % 4 == 0) {
                reference.append('-');
            }
            reference.append(ALPHABET[value]);
        }
        return reference.toString();
    }

    static byte[] message(String challenge, LocalDate until) {
        return ("BuggyWuggy license v1|" + challenge.toUpperCase(Locale.ROOT) + "|" + until)
                .getBytes(StandardCharsets.UTF_8);
    }

    static byte[] messageV2(String reference, LocalDate until) {
        return ("BuggyWuggy license v2|" + reference.toUpperCase(Locale.ROOT) + "|" + until)
                .getBytes(StandardCharsets.UTF_8);
    }

    /** The format of a code (1 or 2), or 0 when it is neither. */
    static int version(String code) {
        String value = code == null ? "" : code.replaceAll("\\s", "");
        return value.startsWith(PREFIX) ? 1 : value.startsWith(PREFIX_V2) ? 2 : 0;
    }

    /**
     * The last valid day of the code, when it answers the challenge: a v1 code signed for the
     * challenge, or a v2 code signed for its {@link #reference}.
     */
    public Optional<LocalDate> verify(String challenge, String code) {
        String value = code == null ? "" : code.replaceAll("\\s", "");
        int version = version(value);
        if (version == 0) {
            return Optional.empty();
        }
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(value.substring(PREFIX.length()));
            if (bytes.length != 4 + 64) {
                return Optional.empty();
            }
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            LocalDate until = LocalDate.ofEpochDay(buffer.getInt());
            byte[] signature = new byte[64];
            buffer.get(signature);
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(key);
            verifier.update(version == 1 ? message(challenge, until) : messageV2(reference(challenge), until));
            return verifier.verify(signature) ? Optional.of(until) : Optional.empty();
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            return Optional.empty();
        }
    }
}
