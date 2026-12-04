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
import java.io.SequenceInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import org.buggywuggy.GarageContainer;
import org.buggywuggy.attachment.BlobStore.StoredBlob;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

/** {@link S3BlobStore} against a real S3-compatible store (Garage in a container). */
@Testcontainers(disabledWithoutDocker = true)
class S3BlobStoreTest {

    /** The smallest part size S3 allows, so a multipart upload needs only a few MB. */
    private static final int PART_SIZE = 5 * 1024 * 1024;
    private static final String PREFIX = "blob-store-test/";

    static GarageContainer garage;
    static S3Client client;
    static S3BlobStore store;

    @BeforeAll
    static void start() {
        garage = GarageContainer.shared();
        client = garage.client();
        // The client as BuggyWuggy configures it.
        store = new S3BlobStore(S3BlobStore.client(settings(GarageContainer.BUCKET, GarageContainer.ACCESS_KEY_ID,
                GarageContainer.SECRET_ACCESS_KEY)), GarageContainer.BUCKET, PREFIX, PART_SIZE);
    }

    @AfterAll
    static void stop() {
        store.close();
        client.close();
    }

    private static AttachmentStorageProperties.S3 settings(String bucket, String accessKeyId, String secret) {
        return new AttachmentStorageProperties.S3(bucket, PREFIX, garage.endpoint(), GarageContainer.REGION, true,
                accessKeyId, secret);
    }

    private static byte[] random(int size) {
        byte[] bytes = new byte[size];
        new Random(size).nextBytes(bytes);
        return bytes;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static List<String> objects() {
        return client.listObjectsV2Paginator(b -> b.bucket(GarageContainer.BUCKET).prefix(PREFIX)).contents()
                .stream().map(S3Object::key).toList();
    }

    private static byte[] read(Resource resource) throws IOException {
        try (InputStream in = resource.getInputStream()) {
            return in.readAllBytes();
        }
    }

    @Test
    void storesReadsAndDeletesAFile() throws Exception {
        byte[] content = "the contents of an attachment".getBytes();

        StoredBlob blob = store.put(new ByteArrayInputStream(content));

        assertThat(BlobStore.isKey(blob.key())).isTrue();
        assertThat(blob.size()).isEqualTo(content.length);
        assertThat(blob.sha256()).isEqualTo(sha256(content));
        // Named as under data-dir/attachments, so moving files between the stores is a plain copy.
        assertThat(objects()).contains(PREFIX + blob.key().substring(0, 2) + "/" + blob.key());
        Resource resource = store.get(blob.key());
        assertThat(resource.exists()).isTrue();
        assertThat(resource.contentLength()).isEqualTo(content.length);
        assertThat(resource.lastModified()).isPositive();
        assertThat(read(resource)).isEqualTo(content);

        store.delete(blob.key());

        assertThat(objects()).noneMatch(name -> name.endsWith(blob.key()));
        Resource gone = store.get(blob.key());
        assertThat(gone.exists()).isFalse();
        assertThatThrownBy(gone::getInputStream).isInstanceOf(FileNotFoundException.class);
        assertThatThrownBy(gone::contentLength).isInstanceOf(FileNotFoundException.class);
        // Deleting what is not there is no error.
        store.delete(blob.key());
    }

    @Test
    void storesAnEmptyFile() throws Exception {
        StoredBlob blob = store.put(InputStream.nullInputStream());

        assertThat(blob.size()).isZero();
        assertThat(blob.sha256()).isEqualTo(sha256(new byte[0]));
        assertThat(read(store.get(blob.key()))).isEmpty();
    }

    @Test
    void uploadsALargeFileInParts() throws Exception {
        // Two full parts and a last, smaller one.
        byte[] content = random(2 * PART_SIZE + 12345);

        StoredBlob blob = store.put(new ByteArrayInputStream(content));

        assertThat(blob.size()).isEqualTo(content.length);
        assertThat(blob.sha256()).isEqualTo(sha256(content));
        assertThat(read(store.get(blob.key()))).isEqualTo(content);
        // A multipart upload has an ETag of the form "<md5 of the part md5s>-<parts>".
        String object = PREFIX + blob.key().substring(0, 2) + "/" + blob.key();
        assertThat(client.headObject(b -> b.bucket(GarageContainer.BUCKET).key(object)).eTag())
                .endsWith("-3\"");
    }

    @Test
    void storesAFileOfExactlyOnePart() throws Exception {
        byte[] content = random(PART_SIZE);

        StoredBlob blob = store.put(new ByteArrayInputStream(content));

        assertThat(blob.size()).isEqualTo(PART_SIZE);
        assertThat(read(store.get(blob.key()))).isEqualTo(content);
    }

    @Test
    void aFailedUploadLeavesNothingBehind() {
        String key = BlobStore.newKey();
        // The stream breaks in the second part, after the first was uploaded.
        InputStream broken = new SequenceInputStream(new ByteArrayInputStream(random(PART_SIZE + 1000)),
                new InputStream() {
                    @Override
                    public int read() throws IOException {
                        throw new IOException("connection reset by browser");
                    }
                });

        assertThatThrownBy(() -> store.put(key, broken)).hasMessageContaining("connection reset by browser");

        assertThat(store.get(key).exists()).isFalse();
        assertThat(client.listMultipartUploads(b -> b.bucket(GarageContainer.BUCKET).prefix(PREFIX)).uploads())
                .isEmpty();
    }

    @Test
    void putUnderAKeyReplacesTheContents() throws Exception {
        String key = BlobStore.newKey();
        store.put(key, new ByteArrayInputStream("first".getBytes()));

        StoredBlob blob = store.put(key, new ByteArrayInputStream("second".getBytes()));

        assertThat(blob.key()).isEqualTo(key);
        assertThat(read(store.get(key))).isEqualTo("second".getBytes());
    }

    @Test
    void readingPartOfAnObjectAndClosingIsFine() throws Exception {
        byte[] content = random(1024 * 1024);
        StoredBlob blob = store.put(new ByteArrayInputStream(content));

        // As when a browser cancels a download: the connection is aborted, not read to the end.
        try (InputStream in = store.get(blob.key()).getInputStream()) {
            assertThat(in.readNBytes(10)).isEqualTo(java.util.Arrays.copyOf(content, 10));
        }
        assertThat(read(store.get(blob.key()))).isEqualTo(content);
    }

    @Test
    void refusesAnythingThatIsNotAStorageKey() {
        for (String key : List.of("../secret", "ABCDEF0123456789ABCDEF0123456789", "0123", "")) {
            assertThatThrownBy(() -> store.get(key)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> store.put(key, InputStream.nullInputStream()))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> store.delete(key)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void createChecksTheBucketAtStartup() throws Exception {
        try (S3BlobStore created = S3BlobStore.create(
                settings(GarageContainer.BUCKET, GarageContainer.ACCESS_KEY_ID, GarageContainer.SECRET_ACCESS_KEY))) {
            StoredBlob blob = created.put(new ByteArrayInputStream("x".getBytes()));
            assertThat(read(store.get(blob.key()))).isEqualTo("x".getBytes());
            assertThat(created.location()).isEqualTo("s3://attachments/" + PREFIX);
            assertThat(created.usableSpace()).isEmpty();
        }
    }

    @Test
    void createExplainsWhatIsWrong() {
        String id = GarageContainer.ACCESS_KEY_ID;
        String secret = GarageContainer.SECRET_ACCESS_KEY;

        assertThatThrownBy(() -> S3BlobStore.create(settings(null, id, secret)))
                .hasMessageContaining("BUGGYWUGGY_S3_BUCKET");
        assertThatThrownBy(() -> S3BlobStore.create(settings("no-such-bucket", id, secret)))
                .hasMessageContaining("no-such-bucket").hasMessageContaining("does not exist");
        assertThatThrownBy(() -> S3BlobStore.create(settings(GarageContainer.BUCKET, id, "f".repeat(64))))
                .hasMessageContaining("HTTP 403");
        assertThatThrownBy(() -> S3BlobStore.create(settings(GarageContainer.BUCKET, id, null)))
                .hasMessageContaining("BUGGYWUGGY_S3_SECRET_ACCESS_KEY");
        assertThatThrownBy(() -> S3BlobStore.create(new AttachmentStorageProperties.S3(GarageContainer.BUCKET, "",
                "s3.example.org", null, true, id, secret)))
                .hasMessageContaining("BUGGYWUGGY_S3_ENDPOINT");
    }
}
