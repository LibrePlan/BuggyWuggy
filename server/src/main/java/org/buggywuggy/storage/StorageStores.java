/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.storage;

import java.io.IOException;
import java.nio.file.Path;
import org.buggywuggy.attachment.AttachmentStorageException;
import org.buggywuggy.attachment.AttachmentStorageProperties;
import org.buggywuggy.attachment.AttachmentStorageProperties.Type;
import org.buggywuggy.attachment.BlobStore;
import org.buggywuggy.attachment.FileSystemBlobStore;
import org.buggywuggy.attachment.S3BlobStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Opens the attachment stores of the settings, and makes the {@link RoutingBlobStore}. */
@Configuration(proxyBeanMethods = false)
public class StorageStores {

    private static final Logger log = LoggerFactory.getLogger(StorageStores.class);

    private final StorageSettings settings;
    private final Path dataDir;

    public StorageStores(StorageSettings settings, @Value("${buggywuggy.data-dir}") Path dataDir) {
        this.settings = settings;
        this.dataDir = dataDir;
    }

    /**
     * The store of the attachments: a wrong setting of the active store stops BuggyWuggy at
     * start-up; the previous store only has old copies, so without it BuggyWuggy starts anyway.
     */
    @Bean(destroyMethod = "close")
    RoutingBlobStore blobStore() {
        BlobStore active = open(settings.active(), settings.s3().settings());
        Type previousType = settings.previous();
        BlobStore previous = null;
        if (previousType != null && previousType != settings.active()) {
            try {
                previous = open(previousType, settings.s3().settings());
            } catch (RuntimeException e) {
                log.warn("The old copies of the attachments cannot be reached ({}); they are not needed: {}",
                        previousType, e.getMessage());
            }
        }
        log.info("Attachments are stored in {}{}", active.location(),
                previous == null ? "" : "; old copies remain in " + previous.location());
        return new RoutingBlobStore(active, previous);
    }

    /** A store; for S3 after checking that the bucket can be used. */
    BlobStore open(Type type, AttachmentStorageProperties.S3 s3) {
        return switch (type) {
            case FILE -> {
                try {
                    yield new FileSystemBlobStore(dataDir);
                } catch (IOException e) {
                    throw new AttachmentStorageException(e.getMessage(), e);
                }
            }
            case S3 -> S3BlobStore.open(s3);
        };
    }

    /** The data directory's attachment folder, for messages. */
    String fileLocation() {
        return dataDir.toAbsolutePath().normalize().resolve("attachments").toString();
    }
}
