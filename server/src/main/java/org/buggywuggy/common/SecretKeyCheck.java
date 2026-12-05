/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stops BuggyWuggy at start-up instead of replacing a key for secrets in the database
 * (docs/plan-env-config.md). The fingerprint of every key is recorded in
 * {@code application_setting} ({@value #SETTING}); at each start the keys must match it. A key
 * is created (in the secrets directory) only when nothing was recorded for it and the database
 * holds nothing it would have encrypted, and only when {@code buggywuggy.secrets.generate} allows.
 */
@Component
public class SecretKeyCheck {

    public static final String SETTING = "secrets.keys";

    private static final Logger log = LoggerFactory.getLogger(SecretKeyCheck.class);

    /** Per key: whether the database holds secrets encrypted with it. */
    private static final Map<String, String> ENCRYPTED = Map.of(
            SecretKeys.TWO_FACTOR.name(), "select exists (select 1 from user_two_factor)",
            SecretKeys.WEBHOOK.name(), "select exists (select 1 from webhook where length(secret_encrypted) > 0)",
            SecretKeys.AI_SERVER.name(), "select exists (select 1 from application_setting where key = 'ai-server.api-key')",
            SecretKeys.STORAGE.name(), "select exists (select 1 from application_setting where key = 'storage.s3.secret')",
            SecretKeys.IMPORT.name(), "select exists (select 1 from import_migration where token_encrypted is not null)");

    private final List<SecretKeyFile> keys;
    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper json;
    private final boolean generate;

    public SecretKeyCheck(List<SecretKeyFile> keys, NamedParameterJdbcTemplate jdbc, JsonMapper json,
            @Value("${buggywuggy.secrets.generate:true}") boolean generate) {
        this.keys = keys;
        this.jdbc = jdbc;
        this.json = json;
        this.generate = generate;
    }

    @PostConstruct
    void check() {
        Map<String, String> recorded = recorded();
        Map<String, String> current = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
        for (SecretKeyFile key : keys) {
            SecretKeys.Key spec = key.spec();
            String expected = recorded.get(spec.name());
            String actual = key.fingerprintIfPresent();
            if (actual == null) {
                if (expected != null || hasEncrypted(spec)) {
                    problems.add("The key for " + spec.purpose() + " secrets is missing. " + where(key)
                            + " The secrets in the database were encrypted with it; with a new key they"
                            + " would be lost. Restore the key (from a backup of " + key.file().getParent()
                            + " or of the Kubernetes Secret).");
                    continue;
                }
                if (!generate && spec.optional()) {
                    log.info("There is no key for {} secrets; what needs it is not available. {}", spec.purpose(),
                            where(key));
                    continue;
                }
                if (!generate) {
                    problems.add("There is no key for " + spec.purpose() + " secrets, and buggywuggy.secrets"
                            + ".generate (BUGGYWUGGY_SECRETS_GENERATE) is false. " + where(key)
                            + " Generate the keys once with: java -jar buggywuggy.jar secrets generate --out <dir>");
                    continue;
                }
                key.createIfMissing();
                actual = key.fingerprintIfPresent();
            } else if (expected != null && !expected.equals(actual)) {
                problems.add("The key for " + spec.purpose() + " secrets (" + key.source().where()
                        + ") is not the key this installation used. The secrets in the database were"
                        + " encrypted with the other one and cannot be read with this one. Give the"
                        + " original key.");
                continue;
            }
            current.put(spec.name(), actual);
        }
        if (!problems.isEmpty()) {
            throw new SecretKeyException(problems);
        }
        if (!current.equals(recorded)) {
            record(current);
            if (recorded.isEmpty()) {
                log.info("Recorded the fingerprints of the keys for secrets; from now on a missing or"
                        + " changed key stops BuggyWuggy at start-up");
            }
        }
        for (SecretKeyFile key : keys) {
            log.debug("Key for {} secrets: {}", key.spec().purpose(), key.source().where());
        }
    }

    /** Records the fingerprints of the current keys (after a restore, which replaced the setting). */
    public void recordCurrent() {
        Map<String, String> current = new LinkedHashMap<>();
        for (SecretKeyFile key : keys) {
            String fingerprint = key.fingerprintIfPresent();
            if (fingerprint != null) {
                current.put(key.spec().name(), fingerprint);
            }
        }
        record(current);
    }

    private static String where(SecretKeyFile key) {
        SecretKeys.Key spec = key.spec();
        return "Looked in " + spec.variable() + ", " + spec.fileVariable() + " and " + key.file() + ".";
    }

    private boolean hasEncrypted(SecretKeys.Key spec) {
        String sql = ENCRYPTED.get(spec.name());
        return sql != null && Boolean.TRUE.equals(jdbc.getJdbcOperations().queryForObject(sql, Boolean.class));
    }

    private Map<String, String> recorded() {
        List<String> values = jdbc.queryForList(
                "select value::text from application_setting where key = :key", Map.of("key", SETTING), String.class);
        if (values.isEmpty()) {
            return Map.of();
        }
        return json.readValue(values.get(0), new TypeReference<LinkedHashMap<String, String>>() { });
    }

    private void record(Map<String, String> fingerprints) {
        jdbc.update("""
                insert into application_setting (key, value) values (:key, cast(:value as jsonb))
                on conflict (key) do update set value = excluded.value""",
                Map.of("key", SETTING, "value", json.writeValueAsString(fingerprints)));
    }

    /** One or more keys are missing or wrong; the message lists them. */
    public static class SecretKeyException extends IllegalStateException {

        private final List<String> problems;

        public SecretKeyException(List<String> problems) {
            super(String.join("\n", problems));
            this.problems = List.copyOf(problems);
        }

        public List<String> problems() {
            return problems;
        }
    }
}
