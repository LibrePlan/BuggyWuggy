/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import org.buggywuggy.IntegrationTest;
import org.buggywuggy.ai.AiServerKey;
import org.buggywuggy.security.twofactor.TwoFactorKey;
import org.buggywuggy.webhook.WebhookKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.json.JsonMapper;

/** The start-up check of the keys, on its own data directory and the test database. */
class SecretKeyCheckIntegrationTest extends IntegrationTest {

    @TempDir
    Path dataDir;

    @Autowired
    NamedParameterJdbcTemplate named;

    @Autowired
    JsonMapper json;

    @Autowired
    SecretKeyCheck running;

    private MockEnvironment env;

    @BeforeEach
    void forget() {
        env = new MockEnvironment();
        jdbc.update("delete from application_setting where key = ?", SecretKeyCheck.SETTING);
    }

    @AfterEach
    void recordTheKeysOfTheRunningServerAgain() {
        jdbc.update("delete from application_setting where key = 'ai-server.api-key'");
        running.recordCurrent();
    }

    private SecretKeyCheck check(boolean generate) {
        return new SecretKeyCheck(List.of(new TwoFactorKey(dataDir, env), new WebhookKey(dataDir, env),
                new AiServerKey(dataDir, env)), named, json, generate);
    }

    private String recorded() {
        return jdbc.queryForObject("select value::text from application_setting where key = ?", String.class,
                SecretKeyCheck.SETTING);
    }

    @Test
    void aNewInstallationGetsItsKeysAndRecordsThem() {
        check(true).check();
        assertThat(dataDir.resolve("secrets/two-factor.key")).hasSize(32);
        assertThat(dataDir.resolve("secrets/ai-server.key")).hasSize(32);
        assertThat(recorded()).contains("two-factor", "webhook", "ai-server")
                .contains(new TwoFactorKey(dataDir).fingerprint());
        // The next start finds the same keys.
        check(false).check();
    }

    @Test
    void aMissingRecordedKeyStopsStartUpInsteadOfBeingReplaced() throws Exception {
        check(true).check();
        Files.delete(dataDir.resolve("secrets/webhook.key"));

        assertThatThrownBy(() -> check(true).check()).isInstanceOf(SecretKeyCheck.SecretKeyException.class)
                .hasMessageContaining("The key for webhook secrets is missing")
                .hasMessageContaining("BUGGYWUGGY_WEBHOOK_KEY_FILE");
        assertThat(dataDir.resolve("secrets/webhook.key")).doesNotExist();
    }

    @Test
    void anotherKeyStopsStartUp() {
        check(true).check();
        env.setProperty("BUGGYWUGGY_TWO_FACTOR_KEY", Base64.getEncoder().encodeToString(new byte[32]));
        assertThatThrownBy(() -> check(true).check())
                .hasMessageContaining("(BUGGYWUGGY_TWO_FACTOR_KEY) is not the key this installation used")
                .hasMessageNotContaining("AAAAAAAA");
    }

    @Test
    void theSameKeysAsVariablesAreFine() throws Exception {
        check(true).check();
        for (String name : List.of("two-factor", "webhook", "ai-server")) {
            Path file = dataDir.resolve("secrets/" + name + ".key");
            env.setProperty("BUGGYWUGGY_" + name.toUpperCase().replace('-', '_') + "_KEY",
                    Base64.getEncoder().encodeToString(Files.readAllBytes(file)));
            Files.delete(file);
        }
        check(false).check();
        assertThat(new TwoFactorKey(dataDir, env).source().source()).isEqualTo(SecretKeys.Source.ENVIRONMENT);
    }

    @Test
    void encryptedDataWithoutAKeyStopsStartUpEvenWhenNothingWasRecorded() {
        // An installation from before this check, whose secrets directory is gone.
        jdbc.update("""
                insert into application_setting (key, value) values ('ai-server.api-key', '"x"')
                on conflict (key) do nothing""");
        assertThatThrownBy(() -> check(true).check()).hasMessageContaining("The key for AI server secrets is missing");
        assertThat(dataDir.resolve("secrets/ai-server.key")).doesNotExist();
    }

    @Test
    void withoutGenerationTheKeysMustBeGiven() {
        assertThatThrownBy(() -> check(false).check())
                .hasMessageContaining("BUGGYWUGGY_SECRETS_GENERATE")
                .hasMessageContaining("secrets generate --out");
        assertThat(dataDir.resolve("secrets")).doesNotExist();
    }
}
