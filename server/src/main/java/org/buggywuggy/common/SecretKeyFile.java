/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.function.Function;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A key of 32 random bytes that encrypts secrets in the database with AES-256-GCM: a copy of the
 * database alone (e.g. a backup) does not give them away. Each kind of secret has a key of its
 * own, from an environment variable, a {@code _FILE} variable or {@code data-dir/secrets/}
 * ({@link SecretKeys}). Without the key, the secrets it encrypted cannot be read any more:
 * {@link SecretKeyCheck} stops BuggyWuggy at start-up when a key is missing or changed, and makes
 * a new one (readable only for BuggyWuggy) only for an installation that never had one.
 */
public class SecretKeyFile {

    private static final Logger log = LoggerFactory.getLogger(SecretKeyFile.class);
    private static final int KEY_BYTES = SecretKeys.KEY_BYTES;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final Path file;
    private final SecretKeys.Key spec;
    private final Function<String, String> variables;
    private final Path dataDir;
    private final SecureRandom random = new SecureRandom();
    private volatile SecretKey key;

    private final String purpose;

    /** Only the secrets directory (tests). */
    protected SecretKeyFile(Path dataDir, SecretKeys.Key spec) {
        this(dataDir, spec, name -> null);
    }

    /** {@code variables}: environment variables (or settings of the same name), null when not set. */
    protected SecretKeyFile(Path dataDir, SecretKeys.Key spec, Function<String, String> variables) {
        this.dataDir = dataDir;
        this.spec = spec;
        this.variables = variables;
        this.file = SecretKeys.directoryFile(dataDir, spec);
        this.purpose = spec.purpose();
    }

    /** The key file in the secrets directory, whether used or not. */
    public Path file() {
        return file;
    }

    public SecretKeys.Key spec() {
        return spec;
    }

    /** Where the key comes from now, without creating it. */
    public SecretKeys.Resolved source() {
        SecretKeys.Resolved r = SecretKeys.resolve(spec, variables, dataDir);
        if (r.bytes() != null) {
            Arrays.fill(r.bytes(), (byte) 0);
        }
        return new SecretKeys.Resolved(r.source(), r.where(), null);
    }

    /**
     * SHA-256 of the key, in hex: tells whether a backup was made with the same key without
     * revealing it (docs/plan-backup-restore.md).
     */
    public String fingerprint() {
        return SecretKeys.fingerprint(key().getEncoded());
    }

    /** Nonce followed by ciphertext and tag. {@code context} must be the same when decrypting. */
    public byte[] encrypt(byte[] plain, String context) {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(context.getBytes(StandardCharsets.UTF_8));
            byte[] sealed = cipher.doFinal(plain);
            return ByteBuffer.allocate(NONCE_BYTES + sealed.length).put(nonce).put(sealed).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public byte[] decrypt(byte[] encrypted, String context) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, encrypted, 0, NONCE_BYTES));
            cipher.updateAAD(context.getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(encrypted, NONCE_BYTES, encrypted.length - NONCE_BYTES);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot decrypt a " + purpose + " secret: was " + file + " replaced?", e);
        }
    }

    private SecretKey key() {
        SecretKey k = key;
        if (k == null) {
            synchronized (this) {
                k = key;
                if (k == null) {
                    k = new SecretKeySpec(loadOrCreate(), "AES");
                    key = k;
                }
            }
        }
        return k;
    }

    private byte[] loadOrCreate() {
        SecretKeys.Resolved r = SecretKeys.resolve(spec, variables, dataDir);
        if (r.bytes() == null) {
            // Only SecretKeyCheck creates a key, at start-up, when that loses nothing.
            throw new IllegalStateException("There is no key for " + purpose + " secrets: give it with "
                    + spec.variable() + ", " + spec.fileVariable() + " or in " + file);
        }
        return r.bytes();
    }

    /**
     * SHA-256 of the key in hex, or null when there is none; never creates it. Reads the source
     * again, so a key that changed since start-up is noticed.
     */
    public String fingerprintIfPresent() {
        SecretKeys.Resolved r = SecretKeys.resolve(spec, variables, dataDir);
        if (r.bytes() == null) {
            return null;
        }
        try {
            return SecretKeys.fingerprint(r.bytes());
        } finally {
            Arrays.fill(r.bytes(), (byte) 0);
        }
    }

    /** Creates the key in the secrets directory when no source has one; true when it did. */
    public synchronized boolean createIfMissing() {
        if (SecretKeys.resolve(spec, variables, dataDir).bytes() != null) {
            return false;
        }
        try {
            create();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the key for " + purpose + " secrets in " + file
                    + "; give it with " + spec.variable() + " or " + spec.fileVariable() + " instead", e);
        }
        return true;
    }

    private void create() throws IOException {
        Path dir = file.getParent();
        boolean posix = dir.getFileSystem().supportedFileAttributeViews().contains("posix");
        if (!Files.isDirectory(dir)) {
            if (posix) {
                Files.createDirectories(dir, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
            } else {
                Files.createDirectories(dir);
            }
        }
        byte[] bytes = new byte[KEY_BYTES];
        random.nextBytes(bytes);
        // Written to a temporary file first, so a half-written key file never exists.
        Path temp = posix
                ? Files.createTempFile(dir, "key", ".tmp",
                        PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
                : Files.createTempFile(dir, "key", ".tmp");
        try {
            Files.write(temp, bytes);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Arrays.fill(bytes, (byte) 0);
            Files.deleteIfExists(temp);
        }
        log.info("Created the key for {} secrets: {}. Keep it with the backups of the data directory.", purpose, file);
    }
}
