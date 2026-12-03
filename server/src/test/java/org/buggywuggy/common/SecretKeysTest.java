/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecretKeysTest {

    @TempDir
    Path dataDir;

    @TempDir
    Path mounted;

    private final Map<String, String> env = new HashMap<>();

    private static byte[] key(int fill) {
        byte[] b = new byte[SecretKeys.KEY_BYTES];
        Arrays.fill(b, (byte) fill);
        return b;
    }

    private SecretKeys.Resolved resolve() {
        return SecretKeys.resolve(SecretKeys.TWO_FACTOR, env::get, dataDir);
    }

    @Test
    void takesTheVariableThenTheFileVariableThenTheSecretsDirectory() throws Exception {
        assertThat(resolve().source()).isEqualTo(SecretKeys.Source.NONE);
        assertThat(resolve().where()).endsWith("secrets/two-factor.key");

        Path dir = SecretKeys.directoryFile(dataDir, SecretKeys.TWO_FACTOR);
        Files.createDirectories(dir.getParent());
        Files.write(dir, key(1));
        assertThat(resolve().source()).isEqualTo(SecretKeys.Source.DIRECTORY);
        assertThat(resolve().bytes()).isEqualTo(key(1));

        // A file as kubectl create secret --from-file makes it: the raw bytes.
        Path raw = Files.write(mounted.resolve("two-factor.key"), key(2));
        env.put("BUGGYWUGGY_TWO_FACTOR_KEY_FILE", raw.toString());
        assertThat(resolve().source()).isEqualTo(SecretKeys.Source.FILE);
        assertThat(resolve().where()).contains("BUGGYWUGGY_TWO_FACTOR_KEY_FILE");
        assertThat(resolve().bytes()).isEqualTo(key(2));

        // Or Base64 text with a line break.
        Path text = Files.writeString(mounted.resolve("two-factor.txt"),
                Base64.getEncoder().encodeToString(key(3)) + "\n");
        env.put("BUGGYWUGGY_TWO_FACTOR_KEY_FILE", text.toString());
        assertThat(resolve().bytes()).isEqualTo(key(3));

        env.put("BUGGYWUGGY_TWO_FACTOR_KEY", Base64.getEncoder().encodeToString(key(4)));
        assertThat(resolve().source()).isEqualTo(SecretKeys.Source.ENVIRONMENT);
        assertThat(resolve().bytes()).isEqualTo(key(4));
    }

    @Test
    void refusesAnUnusableSourceWithoutShowingTheValue() throws Exception {
        env.put("BUGGYWUGGY_TWO_FACTOR_KEY", "not-base64!!");
        assertThatThrownBy(this::resolve).hasMessageContaining("BUGGYWUGGY_TWO_FACTOR_KEY")
                .hasMessageNotContaining("not-base64");

        env.put("BUGGYWUGGY_TWO_FACTOR_KEY", Base64.getEncoder().encodeToString(new byte[16]));
        assertThatThrownBy(this::resolve).hasMessageContaining("32 bytes");

        // An unusable source is never skipped for the next one.
        env.remove("BUGGYWUGGY_TWO_FACTOR_KEY");
        env.put("BUGGYWUGGY_TWO_FACTOR_KEY_FILE", mounted.resolve("missing.key").toString());
        Path dir = SecretKeys.directoryFile(dataDir, SecretKeys.TWO_FACTOR);
        Files.createDirectories(dir.getParent());
        Files.write(dir, key(1));
        assertThatThrownBy(this::resolve).hasMessageContaining("Cannot read").hasMessageContaining("missing.key");

        env.remove("BUGGYWUGGY_TWO_FACTOR_KEY_FILE");
        Files.write(dir, "short".getBytes(StandardCharsets.US_ASCII));
        assertThatThrownBy(this::resolve).hasMessageContaining("exactly 32 bytes");
    }

    @Test
    void fingerprintsTellKeysApart() {
        assertThat(SecretKeys.fingerprint(key(1))).hasSize(64).isEqualTo(SecretKeys.fingerprint(key(1)))
                .isNotEqualTo(SecretKeys.fingerprint(key(2)));
    }
}
