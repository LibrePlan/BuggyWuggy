/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import java.io.IOException;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The {@link BlobStore} of the setting {@code buggywuggy.attachment-storage.type}. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AttachmentStorageProperties.class)
public class AttachmentStorageConfiguration {

    @Bean
    BlobStore blobStore(AttachmentStorageProperties properties, @Value("${buggywuggy.data-dir}") Path dataDir)
            throws IOException {
        return switch (properties.type()) {
            case FILE -> new FileSystemBlobStore(dataDir);
            case S3 -> S3BlobStore.create(properties.s3());
        };
    }
}
