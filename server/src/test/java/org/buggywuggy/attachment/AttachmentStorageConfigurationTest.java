/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.buggywuggy.common.CommonConfiguration;
import org.buggywuggy.storage.RoutingBlobStore;
import org.buggywuggy.storage.StorageKey;
import org.buggywuggy.storage.StorageSettings;
import org.buggywuggy.storage.StorageStores;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import tools.jackson.databind.json.JsonMapper;

/** The setting {@code buggywuggy.attachment-storage.type} chooses the {@link BlobStore}. */
class AttachmentStorageConfigurationTest {

    @TempDir
    Path dataDir;

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(CommonConfiguration.class, AttachmentStorageConfiguration.class,
                        StorageStores.class, StorageSettings.class, StorageKey.class)
                .withBean(JsonMapper.class, JsonMapper::new)
                .withBean(NamedParameterJdbcTemplate.class, NoSettings::new)
                .withPropertyValues("buggywuggy.data-dir=" + dataDir);
    }

    /** A database without settings of Administration → Storage. */
    static final class NoSettings extends NamedParameterJdbcTemplate {

        NoSettings() {
            super(new DriverManagerDataSource());
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T query(String sql, Map<String, ?> params, ResultSetExtractor<T> extractor) {
            return (T) new HashMap<String, String>();
        }
    }

    @Test
    void storesFilesInTheDataDirectoryByDefault() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(RoutingBlobStore.class).active()).isInstanceOf(FileSystemBlobStore.class);
            assertThat(context.getBean(BlobStore.class).location())
                    .isEqualTo(dataDir.resolve("attachments").toString());
        });
        // As the environment variable leaves it when it is set but empty.
        runner().withPropertyValues("buggywuggy.attachment-storage.type=").run(context ->
                assertThat(context.getBean(RoutingBlobStore.class).active()).isInstanceOf(FileSystemBlobStore.class));
    }

    @Test
    void s3NeedsABucket() {
        runner().withPropertyValues("buggywuggy.attachment-storage.type=s3").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().isInstanceOf(AttachmentStorageException.class)
                    .hasMessageContaining("BUGGYWUGGY_S3_BUCKET");
        });
    }

    @Test
    void wrongSettingsAreReportedAtTheEndOfTheLog() {
        runner().withPropertyValues("buggywuggy.attachment-storage.type=s3").run(context -> {
            FailureAnalysis analysis = new AttachmentStorageFailureAnalyzer().analyze(context.getStartupFailure());
            assertThat(analysis.getDescription()).contains("needs a bucket");
            assertThat(analysis.getAction()).contains("Attachment storage", "docs/installation.md");
        });
        assertThat(SpringFactoriesLoader.loadFactoryNames(FailureAnalyzer.class, getClass().getClassLoader()))
                .contains(AttachmentStorageFailureAnalyzer.class.getName());
    }

    @Test
    void refusesAnUnknownType() {
        runner().withPropertyValues("buggywuggy.attachment-storage.type=ftp").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("buggywuggy.attachment-storage.type");
        });
    }

    @Test
    void neverShowsTheSecret() {
        var s3 = new AttachmentStorageProperties.S3("bucket", null, " ", null, false, "id", "very-secret");
        assertThat(s3.toString()).contains("bucket", "id").doesNotContain("very-secret");
        assertThat(s3.prefix()).isEmpty();
        assertThat(s3.endpoint()).isNull();
    }
}
