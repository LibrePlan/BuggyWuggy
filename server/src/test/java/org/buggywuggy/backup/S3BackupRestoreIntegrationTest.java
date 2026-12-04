/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.buggywuggy.GarageContainer;
import org.buggywuggy.attachment.S3BlobStore;
import org.buggywuggy.storage.RoutingBlobStore;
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
        assertThat(((RoutingBlobStore) blobs).active()).isInstanceOf(S3BlobStore.class);
    }

    @Test
    void anUploadToRestoreIsKeptInTheBucket() throws Exception {
        S3BlobStore bucket = ((RoutingBlobStore) blobs).bucket();
        String id = "0f8fad5b-d9cb-469f-a165-70867728950e";
        byte[] zip = "a backup".getBytes(StandardCharsets.UTF_8);
        Path file = uploads.save(id, new ByteArrayInputStream(zip));
        assertThat(file).hasBinaryContent(zip);
        assertThat(bucket.listFiles("restore/")).containsExactly("restore/" + id + ".zip");

        // Another instance, or this one after a restart: only the bucket has it.
        Files.delete(file);
        assertThat(uploads.fetch(id)).hasBinaryContent(zip);
        assertThat(uploads.fetch("1f8fad5b-d9cb-469f-a165-70867728950e")).isNull();
        assertThat(uploads.fetch("../../etc/passwd")).isNull();

        // Cleaning removes only uploads, not other files under the prefix.
        Path other = Files.writeString(Files.createTempFile("other", ".txt"), "other");
        bucket.putFile("restore/notes.txt", other);
        uploads.deleteAll();
        assertThat(bucket.listFiles("restore/")).containsExactly("restore/notes.txt");
        assertThat(uploads.file(id)).doesNotExist();
        bucket.deleteFile("restore/notes.txt");
        Files.delete(other);
    }
}
