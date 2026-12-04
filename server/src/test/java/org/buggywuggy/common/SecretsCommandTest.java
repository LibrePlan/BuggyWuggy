/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecretsCommandTest {

    @TempDir
    Path dir;

    private final Map<String, String> env = new HashMap<>();
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        out.reset();
        err.reset();
        return new SecretsCommand(env::get, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8)).run(List.of(args));
    }

    private String out() {
        return out.toString(StandardCharsets.UTF_8);
    }

    @Test
    void generatesKeyFilesOnceAndNeverOverwrites() throws Exception {
        Path target = dir.resolve("bw-secrets");
        assertThat(run("generate", "--out", target.toString())).isZero();
        for (String name : List.of("two-factor", "webhook", "ai-server")) {
            Path file = target.resolve(name + ".key");
            assertThat(file).hasSize(32);
            assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(file))).isEqualTo("rw-------");
        }
        byte[] before = Files.readAllBytes(target.resolve("webhook.key"));
        assertThat(run("generate", "--out", target.toString())).isEqualTo(1);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("never overwritten");
        assertThat(Files.readAllBytes(target.resolve("webhook.key"))).isEqualTo(before);
    }

    @Test
    void generatesVariables() {
        assertThat(run("generate", "--format", "env")).isZero();
        assertThat(out().lines()).hasSize(4).allMatch(l -> l.matches("BUGGYWUGGY_[A-Z_]+_KEY=[A-Za-z0-9+/]{43}="));
    }

    @Test
    void exportsTheKeysInUse() throws Exception {
        Path dataDir = dir.resolve("data");
        assertThat(run("generate", "--out", dataDir.resolve("secrets").toString())).isZero();
        byte[] twoFactor = Files.readAllBytes(dataDir.resolve("secrets/two-factor.key"));

        env.put("BUGGYWUGGY_DATA_DIR", dataDir.toString());
        env.put("BUGGYWUGGY_WEBHOOK_KEY", Base64.getEncoder().encodeToString(new byte[32]));
        assertThat(run("export", "--format", "env")).isZero();
        assertThat(out()).contains("BUGGYWUGGY_TWO_FACTOR_KEY=" + Base64.getEncoder().encodeToString(twoFactor))
                .contains("BUGGYWUGGY_WEBHOOK_KEY=" + Base64.getEncoder().encodeToString(new byte[32]));

        Path copy = dir.resolve("copy");
        assertThat(run("export", "--out", copy.toString())).isZero();
        assertThat(copy.resolve("two-factor.key")).hasBinaryContent(twoFactor);

        assertThat(run("export", "--format", "env", "--data-dir", dir.resolve("empty").toString())).isEqualTo(1);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("No key for: two-factor");
    }

    @Test
    void explainsItsUsage() {
        assertThat(run()).isEqualTo(2);
        assertThat(run("generate")).isEqualTo(2);
        assertThat(run("generate", "--out", "x", "--format", "env")).isEqualTo(2);
        assertThat(run("rotate")).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("secrets generate --out DIR");
    }
}
