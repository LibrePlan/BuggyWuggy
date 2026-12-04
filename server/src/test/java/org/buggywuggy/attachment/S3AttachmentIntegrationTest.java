/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import static org.assertj.core.api.Assertions.assertThat;

import org.buggywuggy.GarageContainer;
import org.buggywuggy.storage.RoutingBlobStore;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.services.s3.S3Client;

/** The tests of {@link AttachmentIntegrationTest}, with attachments in S3-compatible object storage. */
@Testcontainers(disabledWithoutDocker = true)
class S3AttachmentIntegrationTest extends AttachmentIntegrationTest {

    private static final String PREFIX = "attachment-test/";

    @DynamicPropertySource
    static void s3(DynamicPropertyRegistry registry) {
        GarageContainer.registerAttachmentStorage(registry, PREFIX);
    }

    @Override
    protected long storedFiles() {
        try (S3Client client = GarageContainer.shared().client()) {
            return client.listObjectsV2Paginator(b -> b.bucket(GarageContainer.BUCKET).prefix(PREFIX)).contents()
                    .stream().count();
        }
    }

    @Test
    void usesTheBucket() {
        assertThat(((RoutingBlobStore) blobs).active()).isInstanceOf(S3BlobStore.class);
        assertThat(blobs.location()).isEqualTo("s3://" + GarageContainer.BUCKET + "/" + PREFIX);
    }
}
