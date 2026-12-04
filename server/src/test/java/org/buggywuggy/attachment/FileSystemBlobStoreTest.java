/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.buggywuggy.attachment.BlobStore.StoredBlob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSystemBlobStoreTest {

    @TempDir
    Path dataDir;

    private static byte[] read(BlobStore store, String key) throws IOException {
        try (InputStream in = store.get(key).getInputStream()) {
            return in.readAllBytes();
        }
    }

    @Test
    void storesFilesUnderTheirKey() throws IOException {
        FileSystemBlobStore store = new FileSystemBlobStore(dataDir);

        StoredBlob blob = store.put(new ByteArrayInputStream("hello".getBytes()));

        assertThat(dataDir.resolve("attachments").resolve(blob.key().substring(0, 2)).resolve(blob.key()))
                .hasContent("hello");
        assertThat(blob.size()).isEqualTo(5);
        assertThat(blob.sha256()).isEqualTo("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824");
        store.delete(blob.key());
        assertThat(store.get(blob.key()).exists()).isFalse();
        assertThatThrownBy(() -> store.get(blob.key()).getInputStream()).isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void putUnderAKeyReplacesTheFileAndLeavesNoTemporaryFile() throws IOException {
        FileSystemBlobStore store = new FileSystemBlobStore(dataDir);
        String key = BlobStore.newKey();
        store.put(key, new ByteArrayInputStream("first".getBytes()));

        store.put(key, new ByteArrayInputStream("second".getBytes()));

        assertThat(read(store, key)).isEqualTo("second".getBytes());
        try (var files = Files.list(dataDir.resolve("attachments").resolve(key.substring(0, 2)))) {
            assertThat(files).containsExactly(dataDir.resolve("attachments").resolve(key.substring(0, 2)).resolve(key));
        }
    }

    @Test
    void knowsTheFreeSpace() throws IOException {
        var free = new FileSystemBlobStore(dataDir).usableSpace();
        assertThat(free).isPresent();
        assertThat(free.getAsLong()).isPositive();
    }

    @Test
    void refusesAnythingThatIsNotAStorageKey() throws IOException {
        FileSystemBlobStore store = new FileSystemBlobStore(dataDir);
        assertThatThrownBy(() -> store.get("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> store.put("../x", InputStream.nullInputStream()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
