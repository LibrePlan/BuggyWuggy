/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import static org.assertj.core.api.Assertions.assertThat;

import org.buggywuggy.GarageContainer;
import org.buggywuggy.attachment.S3BlobStore;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;

/** The tests of {@link BackupRestoreIntegrationTest}, with attachments in S3-compatible object storage. */
@Testcontainers(disabledWithoutDocker = true)
class S3BackupRestoreIntegrationTest extends BackupRestoreIntegrationTest {

    @DynamicPropertySource
    static void s3(DynamicPropertyRegistry registry) {
        GarageContainer.registerAttachmentStorage(registry, "backup-test/");
    }

    @Test
    void usesTheBucket() {
        assertThat(blobs).isInstanceOf(S3BlobStore.class);
    }
}
