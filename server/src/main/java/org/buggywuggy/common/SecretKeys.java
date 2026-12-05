/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Function;

/**
 * Where the keys for secrets in the database come from (docs/plan-env-config.md): the first of
 * <ol>
 * <li>an environment variable with the key in Base64, e.g. {@code BUGGYWUGGY_TWO_FACTOR_KEY};</li>
 * <li>the same name with {@code _FILE}: a file with the 32 bytes, or with them in Base64;</li>
 * <li>{@code data-dir/secrets/<name>.key}.</li>
 * </ol>
 * Without Spring, so that {@code java -jar buggywuggy.jar secrets ...} can use it too.
 */
public final class SecretKeys {

    public static final int KEY_BYTES = 32;

    /** Where a key was found. */
    public enum Source { ENVIRONMENT, FILE, DIRECTORY, NONE }

    /**
     * One key: its file name without ".key", its variable, and what it encrypts (for messages).
     * An optional key may be missing when nothing was encrypted with it: what needs it is then
     * not available (the storage key, added after the others: installations that do not
     * generate keys keep starting without it).
     */
    public record Key(String name, String variable, String purpose, boolean optional) {

        public Key(String name, String variable, String purpose) {
            this(name, variable, purpose, false);
        }

        public String fileVariable() {
            return variable + "_FILE";
        }
    }

    public static final Key TWO_FACTOR = new Key("two-factor", "BUGGYWUGGY_TWO_FACTOR_KEY", "two-factor");
    public static final Key WEBHOOK = new Key("webhook", "BUGGYWUGGY_WEBHOOK_KEY", "webhook");
    public static final Key AI_SERVER = new Key("ai-server", "BUGGYWUGGY_AI_SERVER_KEY", "AI server");
    public static final Key STORAGE = new Key("storage", "BUGGYWUGGY_STORAGE_KEY", "storage", true);
    /** The tokens of server migrations (docs/plan-server-import.md); optional, as the storage key. */
    public static final Key IMPORT = new Key("import", "BUGGYWUGGY_IMPORT_KEY", "import", true);
    public static final List<Key> ALL = List.of(TWO_FACTOR, WEBHOOK, AI_SERVER, STORAGE, IMPORT);

    /** A key and where it came from; {@code bytes} null with {@link Source#NONE}. */
    public record Resolved(Source source, String where, byte[] bytes) {
    }

    private SecretKeys() {
    }

    /** The file of a key in the secrets directory. */
    public static Path directoryFile(Path dataDir, Key key) {
        return dataDir.toAbsolutePath().normalize().resolve("secrets").resolve(key.name() + ".key");
    }

    /**
     * The key from the first source that has it. {@code variables}: the value of an environment
     * variable, null when not set. A source that is set but unusable (bad Base64, wrong length,
     * unreadable file) is an error, never skipped: the next source could hold another key.
     */
    public static Resolved resolve(Key key, Function<String, String> variables, Path dataDir) {
        String value = variables.apply(key.variable());
        if (value != null && !value.isBlank()) {
            return new Resolved(Source.ENVIRONMENT, key.variable(),
                    decode(value.getBytes(StandardCharsets.US_ASCII), "the variable " + key.variable()));
        }
        String path = variables.apply(key.fileVariable());
        if (path != null && !path.isBlank()) {
            Path file = Path.of(path.strip());
            String where = file + " (" + key.fileVariable() + ")";
            return new Resolved(Source.FILE, where, decode(read(file, where), "the file " + where));
        }
        Path file = directoryFile(dataDir, key);
        if (Files.exists(file)) {
            byte[] bytes = read(file, file.toString());
            if (bytes.length != KEY_BYTES) {
                throw new IllegalStateException(file + " must hold exactly " + KEY_BYTES + " bytes");
            }
            return new Resolved(Source.DIRECTORY, file.toString(), bytes);
        }
        return new Resolved(Source.NONE, file.toString(), null);
    }

    /** SHA-256 of a key, in hex: tells keys apart without revealing them. */
    public static String fingerprint(byte[] key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 32 bytes as they are, or Base64 text of them (surrounding white space allowed). */
    static byte[] decode(byte[] content, String where) {
        if (content.length == KEY_BYTES) {
            return content;
        }
        String text = new String(content, StandardCharsets.US_ASCII).strip();
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(text);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(where + " must hold a key of " + KEY_BYTES
                    + " bytes, as such or in Base64; it holds neither");
        }
        if (bytes.length != KEY_BYTES) {
            Arrays.fill(bytes, (byte) 0);
            throw new IllegalStateException(where + " must hold a key of " + KEY_BYTES + " bytes; it holds "
                    + "Base64 of another length");
        }
        return bytes;
    }

    private static byte[] read(Path file, String where) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + where, e);
        }
    }
}
