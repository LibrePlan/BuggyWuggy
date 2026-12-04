/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.buggywuggy.attachment.AttachmentStorageProperties;
import org.buggywuggy.attachment.AttachmentStorageProperties.Type;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Where the attachments are and how to reach S3 (docs/plan-storage-admin.md). Each S3 setting
 * comes from the first of: an environment variable (or system property, command line), the
 * configuration file, Administration → Storage ({@code application_setting} {@code storage.s3},
 * the secret encrypted with {@link StorageKey} in {@code storage.s3.secret}), the default.
 * The store that holds the attachments is {@code storage.active} (set by a move), or the
 * configured type; when the type is given in the environment or the configuration file, that
 * wins and the page cannot move. {@code storage.previous}: the store that still has the copies
 * of before the last move, until they are removed.
 */
@Component
public class StorageSettings {

    static final String S3 = "storage.s3";
    static final String SECRET = "storage.s3.secret";
    static final String ACTIVE = "storage.active";
    static final String PREVIOUS = "storage.previous";
    /** Every setting of this page: a restore keeps them as they are (RestoreService). */
    public static final String KEYS_LIKE = "storage.%";

    private static final String KEY_CONTEXT = SECRET;
    private static final String PROPERTIES = "buggywuggy.attachment-storage.";

    /** Where a value comes from. */
    public enum Origin { ENVIRONMENT, CONFIG_FILE, PAGE, DEFAULT }

    /** The S3 fields, with their property (under {@value #PROPERTIES}) and variable. */
    public enum Field {
        BUCKET("s3.bucket", "BUGGYWUGGY_S3_BUCKET"),
        PREFIX("s3.prefix", "BUGGYWUGGY_S3_PREFIX"),
        ENDPOINT("s3.endpoint", "BUGGYWUGGY_S3_ENDPOINT"),
        REGION("s3.region", "BUGGYWUGGY_S3_REGION"),
        PATH_STYLE_ACCESS("s3.path-style-access", "BUGGYWUGGY_S3_PATH_STYLE_ACCESS"),
        ACCESS_KEY_ID("s3.access-key-id", "BUGGYWUGGY_S3_ACCESS_KEY_ID"),
        SECRET_ACCESS_KEY("s3.secret-access-key", "BUGGYWUGGY_S3_SECRET_ACCESS_KEY");

        final String property;
        final String variable;

        Field(String property, String variable) {
            this.property = PROPERTIES + property;
            this.variable = variable;
        }
    }

    /** The settings of this page, without the secret. */
    public record PageS3(String bucket, String prefix, String endpoint, String region, Boolean pathStyleAccess,
            String accessKeyId) {
    }

    /** The S3 settings in effect, where each comes from, and whether a secret is set (never the secret). */
    public record EffectiveS3(AttachmentStorageProperties.S3 settings, Map<Field, Origin> origins, boolean secretSet) {
    }

    private final AttachmentStorageProperties properties;
    private final ConfigurableEnvironment environment;
    private final NamedParameterJdbcTemplate jdbc;
    private final StorageKey key;
    private final JsonMapper json;

    public StorageSettings(AttachmentStorageProperties properties, ConfigurableEnvironment environment,
            NamedParameterJdbcTemplate jdbc, StorageKey key, JsonMapper json) {
        this.properties = properties;
        this.environment = environment;
        this.jdbc = jdbc;
        this.key = key;
        this.json = json;
    }

    // --- the store type ---------------------------------------------------------------

    /** Where the store type comes from: ENVIRONMENT or CONFIG_FILE fix it; else DEFAULT. */
    public Origin typeOrigin() {
        Origin origin = origin(PROPERTIES + "type", "BUGGYWUGGY_ATTACHMENT_STORAGE");
        return origin == null ? Origin.DEFAULT : origin;
    }

    /** Whether the type is given outside this page, so the page cannot move the attachments. */
    public boolean typeFixed() {
        return typeOrigin() != Origin.DEFAULT;
    }

    /** The store that holds the attachments now. */
    public Type active() {
        if (typeFixed()) {
            return properties.type();
        }
        String stored = values().get(ACTIVE);
        return stored == null ? properties.type() : Type.valueOf(stored);
    }

    /** The store that still has the copies of before the last move; null when none. */
    public Type previous() {
        if (typeFixed()) {
            return null;
        }
        String stored = values().get(PREVIOUS);
        return stored == null ? null : Type.valueOf(stored);
    }

    /** After a move: {@code active} holds the attachments, {@code previous} still has the old copies. */
    void switched(Type active, Type previous) {
        save(ACTIVE, json.writeValueAsString(active.name()));
        if (previous == null) {
            delete(PREVIOUS);
        } else {
            save(PREVIOUS, json.writeValueAsString(previous.name()));
        }
    }

    // --- the S3 settings --------------------------------------------------------------

    public EffectiveS3 s3() {
        AttachmentStorageProperties.S3 configured = properties.s3();
        Map<String, String> values = values();
        PageS3 page = values.containsKey(S3) ? json.readValue(values.get(S3), PageS3.class) : null;
        Map<Field, Origin> origins = new HashMap<>();
        for (Field field : Field.values()) {
            Origin outside = origin(field.property, field.variable);
            if (outside != null) {
                origins.put(field, outside);
            } else if (field == Field.SECRET_ACCESS_KEY ? values.containsKey(SECRET) : pageValue(page, field) != null) {
                origins.put(field, Origin.PAGE);
            } else {
                origins.put(field, Origin.DEFAULT);
            }
        }
        String secret = switch (origins.get(Field.SECRET_ACCESS_KEY)) {
            case PAGE -> decrypt(values.get(SECRET));
            case DEFAULT -> null;
            default -> configured.secretAccessKey();
        };
        AttachmentStorageProperties.S3 settings = new AttachmentStorageProperties.S3(
                pick(origins, Field.BUCKET, configured.bucket(), page),
                pick(origins, Field.PREFIX, configured.prefix(), page),
                pick(origins, Field.ENDPOINT, configured.endpoint(), page),
                pick(origins, Field.REGION, configured.region(), page),
                origins.get(Field.PATH_STYLE_ACCESS) == Origin.PAGE ? page.pathStyleAccess()
                        : configured.pathStyleAccess(),
                pick(origins, Field.ACCESS_KEY_ID, configured.accessKeyId(), page),
                secret);
        return new EffectiveS3(settings, Map.copyOf(origins), secret != null);
    }

    /**
     * The S3 settings with the values of the form for every field not given outside this page;
     * {@code secret} null keeps the stored one. For a test and before saving.
     */
    public AttachmentStorageProperties.S3 withForm(PageS3 form, String secret) {
        EffectiveS3 current = s3();
        AttachmentStorageProperties.S3 c = current.settings();
        Map<Field, Origin> o = current.origins();
        return new AttachmentStorageProperties.S3(
                form(o, Field.BUCKET, c.bucket(), form.bucket()),
                form(o, Field.PREFIX, c.prefix(), form.prefix() == null ? "" : form.prefix()),
                form(o, Field.ENDPOINT, c.endpoint(), form.endpoint()),
                form(o, Field.REGION, c.region(), form.region()),
                outside(o, Field.PATH_STYLE_ACCESS) || form.pathStyleAccess() == null ? c.pathStyleAccess()
                        : form.pathStyleAccess(),
                form(o, Field.ACCESS_KEY_ID, c.accessKeyId(), form.accessKeyId()),
                outside(o, Field.SECRET_ACCESS_KEY) || secret == null || secret.isBlank() ? c.secretAccessKey()
                        : secret.strip());
    }

    /** Saves the form (only fields not given outside this page); {@code secret} null keeps the stored one. */
    void save(PageS3 form, String secret) {
        PageS3 clean = new PageS3(blank(form.bucket()), form.prefix() == null ? null : form.prefix().strip(),
                blank(form.endpoint()), blank(form.region()), form.pathStyleAccess(), blank(form.accessKeyId()));
        save(S3, json.writeValueAsString(clean));
        if (secret != null && !secret.isBlank()) {
            if (!key.available()) {
                throw new IllegalStateException("No storage key");
            }
            byte[] sealed = key.encrypt(secret.strip().getBytes(StandardCharsets.UTF_8), KEY_CONTEXT);
            save(SECRET, json.writeValueAsString(Base64.getEncoder().encodeToString(sealed)));
        }
    }

    void deleteSecret() {
        delete(SECRET);
    }

    /** Whether a secret can be stored on this page. */
    public boolean keyAvailable() {
        return key.available();
    }

    // --- helpers ----------------------------------------------------------------------

    /**
     * ENVIRONMENT or CONFIG_FILE when a source outside the jar sets the property or its variable
     * to something; null when only the built-in defaults have it.
     */
    private Origin origin(String property, String variable) {
        for (PropertySource<?> source : environment.getPropertySources()) {
            String name = source.getName();
            if (name.equals("configurationProperties") || name.contains("class path resource")) {
                continue;
            }
            for (String candidate : List.of(property, variable)) {
                Object value = source.getProperty(candidate);
                if (value != null && !value.toString().isBlank()) {
                    return name.contains("file [") ? Origin.CONFIG_FILE : Origin.ENVIRONMENT;
                }
            }
        }
        return null;
    }

    private static String pick(Map<Field, Origin> origins, Field field, String configured, PageS3 page) {
        return origins.get(field) == Origin.PAGE ? (String) pageValue(page, field) : configured;
    }

    private static boolean outside(Map<Field, Origin> origins, Field field) {
        Origin o = origins.get(field);
        return o == Origin.ENVIRONMENT || o == Origin.CONFIG_FILE;
    }

    private static String form(Map<Field, Origin> origins, Field field, String current, String value) {
        return outside(origins, field) ? current : value;
    }

    private static Object pageValue(PageS3 page, Field field) {
        if (page == null) {
            return null;
        }
        return switch (field) {
            case BUCKET -> page.bucket();
            case PREFIX -> page.prefix();
            case ENDPOINT -> page.endpoint();
            case REGION -> page.region();
            case PATH_STYLE_ACCESS -> page.pathStyleAccess();
            case ACCESS_KEY_ID -> page.accessKeyId();
            case SECRET_ACCESS_KEY -> null;
        };
    }

    private String decrypt(String stored) {
        if (!key.available()) {
            return null;
        }
        return new String(key.decrypt(Base64.getDecoder().decode(stored), KEY_CONTEXT), StandardCharsets.UTF_8);
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private Map<String, String> values() {
        return jdbc.query("select key, value #>> '{}' as value from application_setting where key in (:keys)",
                Map.of("keys", List.of(S3, SECRET, ACTIVE, PREVIOUS)), rs -> {
                    Map<String, String> map = new HashMap<>();
                    while (rs.next()) {
                        map.put(rs.getString("key"), rs.getString("value"));
                    }
                    return map;
                });
    }

    private void save(String settingKey, String json) {
        jdbc.update("""
                insert into application_setting (key, value) values (:key, cast(:value as jsonb))
                on conflict (key) do update set value = excluded.value""", Map.of("key", settingKey, "value", json));
    }

    private void delete(String settingKey) {
        jdbc.update("delete from application_setting where key = :key", Map.of("key", settingKey));
    }
}
