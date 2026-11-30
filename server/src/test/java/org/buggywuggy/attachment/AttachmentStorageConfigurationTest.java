/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.buggywuggy.common.CommonConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.support.SpringFactoriesLoader;

/** The setting {@code buggywuggy.attachment-storage.type} chooses the {@link BlobStore}. */
class AttachmentStorageConfigurationTest {

    @TempDir
    Path dataDir;

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(CommonConfiguration.class, AttachmentStorageConfiguration.class)
                .withPropertyValues("buggywuggy.data-dir=" + dataDir);
    }

    @Test
    void storesFilesInTheDataDirectoryByDefault() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(BlobStore.class)).isInstanceOf(FileSystemBlobStore.class);
            assertThat(context.getBean(BlobStore.class).location())
                    .isEqualTo(dataDir.resolve("attachments").toString());
        });
        // As the environment variable leaves it when it is set but empty.
        runner().withPropertyValues("buggywuggy.attachment-storage.type=").run(context ->
                assertThat(context.getBean(BlobStore.class)).isInstanceOf(FileSystemBlobStore.class));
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
