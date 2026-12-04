/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.buggywuggy.attachment.AttachmentStorageProperties;
import org.buggywuggy.attachment.AttachmentStorageProperties.Type;
import org.buggywuggy.storage.StorageSettings.Field;
import org.buggywuggy.storage.StorageSettings.Origin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import tools.jackson.databind.json.JsonMapper;

/** Where each storage setting comes from (docs/plan-storage-admin.md). */
class StorageSettingsTest {

    @TempDir
    Path dataDir;

    @Test
    void theEnvironmentAndTheConfigurationFileWinOverThePage() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("variables",
                Map.of("BUGGYWUGGY_S3_BUCKET", "from-env")));
        environment.getPropertySources().addLast(new MapPropertySource(
                "Config resource 'file [config/application.yml]' via location 'optional:file:./config/'",
                Map.of("buggywuggy.attachment-storage.s3.region", "eu-west-1")));
        // The built-in defaults in the jar do not count.
        environment.getPropertySources().addLast(new MapPropertySource(
                "Config resource 'class path resource [application.yml]' via location 'optional:classpath:/'",
                Map.of("buggywuggy.attachment-storage.s3.prefix", "attachments/",
                        "buggywuggy.attachment-storage.type", "file")));
        var configured = new AttachmentStorageProperties(Type.FILE, new AttachmentStorageProperties.S3(
                "from-env", "attachments/", null, "eu-west-1", false, null, null));
        StorageSettings settings = settings(environment, configured, Map.of("storage.s3",
                "{\"bucket\": \"from-page\", \"endpoint\": \"https://s3.example.org\"}"));

        var s3 = settings.s3();
        assertThat(s3.origins()).containsEntry(Field.BUCKET, Origin.ENVIRONMENT)
                .containsEntry(Field.REGION, Origin.CONFIG_FILE)
                .containsEntry(Field.ENDPOINT, Origin.PAGE)
                .containsEntry(Field.PREFIX, Origin.DEFAULT)
                .containsEntry(Field.SECRET_ACCESS_KEY, Origin.DEFAULT);
        assertThat(s3.settings().bucket()).isEqualTo("from-env");
        assertThat(s3.settings().endpoint()).isEqualTo("https://s3.example.org");
        assertThat(s3.settings().region()).isEqualTo("eu-west-1");
        assertThat(settings.typeFixed()).isFalse();
        assertThat(settings.active()).isEqualTo(Type.FILE);
    }

    @Test
    void aTypeInTheEnvironmentFixesTheStore() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("variables",
                Map.of("BUGGYWUGGY_ATTACHMENT_STORAGE", "s3")));
        var configured = new AttachmentStorageProperties(Type.S3, new AttachmentStorageProperties.S3(
                "bucket", "attachments/", null, null, false, null, null));
        // What the page recorded after a move does not count then.
        StorageSettings settings = settings(environment, configured,
                Map.of("storage.active", "FILE", "storage.previous", "S3"));
        assertThat(settings.typeOrigin()).isEqualTo(Origin.ENVIRONMENT);
        assertThat(settings.typeFixed()).isTrue();
        assertThat(settings.active()).isEqualTo(Type.S3);
        assertThat(settings.previous()).isNull();
    }

    private StorageSettings settings(StandardEnvironment environment, AttachmentStorageProperties configured,
            Map<String, String> stored) {
        NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(new DriverManagerDataSource()) {
            @Override
            @SuppressWarnings("unchecked")
            public <T> T query(String sql, Map<String, ?> params, ResultSetExtractor<T> extractor) {
                return (T) new HashMap<>(stored);
            }
        };
        return new StorageSettings(configured, environment, jdbc, new StorageKey(dataDir), new JsonMapper());
    }
}
