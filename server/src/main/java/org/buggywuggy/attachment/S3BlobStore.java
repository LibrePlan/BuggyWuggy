/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.OptionalLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.Resource;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.regions.providers.DefaultAwsRegionProviderChain;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Stores blobs as objects {@code <prefix><xx>/<key>} in a bucket of an S3-compatible object
 * store (AWS S3, Garage, MinIO, Ceph, ...); see docs/installation.md, "Attachment storage". The
 * names are those of {@link FileSystemBlobStore} under {@code <data dir>/attachments/}, so moving
 * attachments between the two is a plain copy.
 *
 * <p>An upload streams with a bounded amount of memory, whatever the size of the file: a file
 * smaller than one part is stored with a single {@code PutObject}, a larger one as a multipart
 * upload of parts of {@value #DEFAULT_PART_SIZE} bytes, which is aborted when anything fails, so
 * no object (and no unfinished upload) is left behind. The object store makes the object
 * visible only once it is complete, so readers never see a part of it.
 *
 * <p>The client computes no extra checksums ({@code WHEN_REQUIRED}): the AWS SDK's default
 * since 2.30 sends them in a streaming form that several S3-compatible stores refuse (Garage
 * answers "Invalid payload signature"). The SHA-256 of every file is still computed while it
 * streams and kept in the database, as with files on disk.
 */
public class S3BlobStore implements BlobStore, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(S3BlobStore.class);

    /** The size of the parts of a multipart upload; S3 needs at least 5 MiB for all but the last. */
    static final int DEFAULT_PART_SIZE = 8 * 1024 * 1024;

    private static final String CONTENT_TYPE = "application/octet-stream";

    private final S3Client s3;
    private final String bucket;
    private final String prefix;
    private final int partSize;

    /** A store in {@code bucket}, with objects {@code <prefix><xx>/<key>}; the client is closed with the store. */
    public S3BlobStore(S3Client s3, String bucket, String prefix) {
        this(s3, bucket, prefix, DEFAULT_PART_SIZE);
    }

    S3BlobStore(S3Client s3, String bucket, String prefix, int partSize) {
        this.s3 = s3;
        this.bucket = bucket;
        this.prefix = prefix == null ? "" : prefix;
        this.partSize = partSize;
    }

    /**
     * The store of the settings, after checking that the bucket can be reached with them, so a
     * wrong setting stops BuggyWuggy at startup rather than at the first upload.
     */
    public static S3BlobStore create(AttachmentStorageProperties.S3 settings) {
        S3BlobStore store = open(settings);
        log.info("Attachments are stored in {}", store.location());
        return store;
    }

    /** As {@link #create}, without saying in the log that the attachments are there (a test, a move). */
    public static S3BlobStore open(AttachmentStorageProperties.S3 settings) {
        if (settings.bucket() == null) {
            throw new AttachmentStorageException("Attachment storage type s3 needs a bucket: set "
                    + "buggywuggy.attachment-storage.s3.bucket [BUGGYWUGGY_S3_BUCKET]");
        }
        S3Client client = client(settings);
        S3BlobStore store = new S3BlobStore(client, settings.bucket(), settings.prefix());
        try {
            store.checkBucket();
        } catch (RuntimeException e) {
            client.close();
            throw e;
        }
        return store;
    }

    /** The client of the settings; settings that are not given are left to the AWS SDK's defaults. */
    static S3Client client(AttachmentStorageProperties.S3 settings) {
        S3ClientBuilder builder = S3Client.builder()
                .forcePathStyle(settings.pathStyleAccess())
                .region(region(settings))
                .credentialsProvider(credentials(settings))
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
        if (settings.endpoint() != null) {
            builder.endpointOverride(endpoint(settings.endpoint()));
        }
        return builder.build();
    }

    private static URI endpoint(String endpoint) {
        try {
            URI uri = new URI(endpoint);
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                throw new URISyntaxException(endpoint, "not an http or https address");
            }
            return uri;
        } catch (URISyntaxException e) {
            throw new AttachmentStorageException("buggywuggy.attachment-storage.s3.endpoint [BUGGYWUGGY_S3_ENDPOINT]"
                    + " must be an address such as https://s3.example.org, not \"" + endpoint + "\"", e);
        }
    }

    private static Region region(AttachmentStorageProperties.S3 settings) {
        if (settings.region() != null) {
            return Region.of(settings.region());
        }
        try {
            return new DefaultAwsRegionProviderChain().getRegion();
        } catch (SdkClientException e) {
            // Many S3-compatible stores ignore the region; it is still part of every signature.
            return Region.US_EAST_1;
        }
    }

    private static AwsCredentialsProvider credentials(AttachmentStorageProperties.S3 settings) {
        if (settings.accessKeyId() == null && settings.secretAccessKey() == null) {
            return DefaultCredentialsProvider.builder().build();
        }
        if (settings.accessKeyId() == null || settings.secretAccessKey() == null) {
            throw new AttachmentStorageException("Set both buggywuggy.attachment-storage.s3.access-key-id"
                    + " [BUGGYWUGGY_S3_ACCESS_KEY_ID] and secret-access-key [BUGGYWUGGY_S3_SECRET_ACCESS_KEY],"
                    + " or neither to use the AWS SDK's default credentials");
        }
        return StaticCredentialsProvider.create(
                AwsBasicCredentials.create(settings.accessKeyId(), settings.secretAccessKey()));
    }

    /** Fails with a message that says what is wrong when the bucket cannot be used. */
    void checkBucket() {
        try {
            s3.headBucket(b -> b.bucket(bucket));
        } catch (S3Exception e) {
            String reason = switch (e.statusCode()) {
                case 301, 400 -> "check the region and the endpoint";
                case 403 -> "access denied: check the credentials and their permissions on the bucket";
                case 404 -> "the bucket does not exist";
                default -> e.awsErrorDetails() == null ? e.getMessage() : e.awsErrorDetails().errorMessage();
            };
            throw new AttachmentStorageException("Cannot use the attachment bucket " + bucket
                    + " (HTTP " + e.statusCode() + "): " + reason, e);
        } catch (SdkException e) {
            throw new AttachmentStorageException("Cannot reach the attachment bucket " + bucket + ": "
                    + e.getMessage(), e);
        }
    }

    @Override
    public StoredBlob put(String key, InputStream content) throws IOException {
        return putObject(object(key), key, content);
    }

    private StoredBlob putObject(String object, String key, InputStream content) throws IOException {
        MessageDigest sha256 = sha256();
        InputStream in = new DigestInputStream(content, sha256);
        byte[] part = in.readNBytes(partSize);
        long size = part.length;
        try {
            if (part.length < partSize) {
                s3.putObject(b -> b.bucket(bucket).key(object).contentType(CONTENT_TYPE), body(part));
            } else {
                size = multipartUpload(object, part, in);
            }
        } catch (SdkException e) {
            throw new IOException("Storing " + location(object) + " failed: " + e.getMessage(), e);
        }
        return new StoredBlob(key, size, HexFormat.of().formatHex(sha256.digest()));
    }

    /** Uploads {@code first} and the rest of {@code in} in parts; returns the size. */
    private long multipartUpload(String object, byte[] first, InputStream in) throws IOException {
        String uploadId = s3.createMultipartUpload(b -> b.bucket(bucket).key(object).contentType(CONTENT_TYPE))
                .uploadId();
        try {
            List<CompletedPart> parts = new ArrayList<>();
            long size = 0;
            byte[] part = first;
            while (part.length > 0) {
                int number = parts.size() + 1;
                byte[] bytes = part;
                String etag = s3.uploadPart(b -> b.bucket(bucket).key(object).uploadId(uploadId).partNumber(number)
                        .contentLength((long) bytes.length), body(bytes)).eTag();
                parts.add(CompletedPart.builder().partNumber(number).eTag(etag).build());
                size += bytes.length;
                part = in.readNBytes(partSize);
            }
            s3.completeMultipartUpload(b -> b.bucket(bucket).key(object).uploadId(uploadId)
                    .multipartUpload(m -> m.parts(parts)));
            return size;
        } catch (IOException | RuntimeException e) {
            try {
                s3.abortMultipartUpload(b -> b.bucket(bucket).key(object).uploadId(uploadId));
            } catch (SdkException abort) {
                e.addSuppressed(abort);
                log.warn("Could not abort the upload of {}; a lifecycle rule of the bucket removes it later: {}",
                        location(object), abort.toString());
            }
            throw e;
        }
    }

    /** A body that can be read again when the SDK retries, without copying the bytes. */
    private static RequestBody body(byte[] bytes) {
        return RequestBody.fromContentProvider(() -> new ByteArrayInputStream(bytes), bytes.length, CONTENT_TYPE);
    }

    // --- other files in the bucket, outside the attachments (uploaded backups to restore) ------

    /**
     * Stores a file as {@code object}, a full object name that the caller chose and checked;
     * streamed in parts like an attachment.
     */
    public void putFile(String object, Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            putObject(object, null, in);
        }
    }

    /** Copies {@code object} to {@code target}; false when there is no such object. */
    public boolean getFile(String object, Path target) throws IOException {
        try (ResponseInputStream<GetObjectResponse> in = s3.getObject(b -> b.bucket(bucket).key(object))) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (S3Exception e) {
            if (notFound(e)) {
                return false;
            }
            throw new IOException("Reading " + location(object) + " failed: " + e.getMessage(), e);
        } catch (SdkException e) {
            throw new IOException("Reading " + location(object) + " failed: " + e.getMessage(), e);
        }
    }

    /** Deletes {@code object}; a missing object is not an error, a failure is logged. */
    public void deleteFile(String object) {
        try {
            s3.deleteObject(b -> b.bucket(bucket).key(object));
        } catch (SdkException e) {
            log.warn("Could not delete {}: {}", location(object), e.toString());
        }
    }

    /** The names of the objects that start with {@code prefix}. */
    public List<String> listFiles(String prefix) {
        List<String> names = new ArrayList<>();
        s3.listObjectsV2Paginator(b -> b.bucket(bucket).prefix(prefix)).contents()
                .forEach(o -> names.add(o.key()));
        return names;
    }

    /** {@code s3://bucket/object}, for messages. */
    public String locationOf(String object) {
        return location(object);
    }

    @Override
    public Resource get(String key) {
        return new S3Resource(object(key));
    }

    @Override
    public void delete(String key) {
        String object = object(key);
        try {
            s3.deleteObject(b -> b.bucket(bucket).key(object));
        } catch (SdkException e) {
            // The database no longer refers to it; a leftover object only costs space.
            log.warn("Could not delete attachment {}: {}", location(object), e.toString());
        }
    }

    @Override
    public OptionalLong usableSpace() {
        return OptionalLong.empty();
    }

    @Override
    public String location() {
        return "s3://" + bucket + "/" + prefix;
    }

    @Override
    public void close() {
        s3.close();
    }

    private String object(String key) {
        BlobStore.checkKey(key);
        return prefix + key.substring(0, 2) + "/" + key;
    }

    private String location(String object) {
        return "s3://" + bucket + "/" + object;
    }

    private static boolean notFound(S3Exception e) {
        return e instanceof NoSuchKeyException || e.statusCode() == 404;
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One object, read when it is asked for; its metadata is read once. */
    private final class S3Resource extends AbstractResource {

        private final String object;
        private HeadObjectResponse head;
        private boolean missing;

        S3Resource(String object) {
            this.object = object;
        }

        /** The object's metadata; null when it does not exist. */
        private HeadObjectResponse head() {
            if (head == null && !missing) {
                try {
                    head = s3.headObject(b -> b.bucket(bucket).key(object));
                } catch (S3Exception e) {
                    if (!notFound(e)) {
                        throw e;
                    }
                    missing = true;
                }
            }
            return head;
        }

        @Override
        public boolean exists() {
            return head() != null;
        }

        @Override
        public long contentLength() throws IOException {
            return existing().contentLength();
        }

        @Override
        public long lastModified() throws IOException {
            return existing().lastModified().toEpochMilli();
        }

        private HeadObjectResponse existing() throws IOException {
            HeadObjectResponse h;
            try {
                h = head();
            } catch (SdkException e) {
                throw new IOException("Reading " + getDescription() + " failed: " + e.getMessage(), e);
            }
            if (h == null) {
                throw new FileNotFoundException(getDescription() + " does not exist");
            }
            return h;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            ResponseInputStream<GetObjectResponse> in;
            try {
                in = s3.getObject(b -> b.bucket(bucket).key(object));
            } catch (S3Exception e) {
                if (notFound(e)) {
                    throw new FileNotFoundException(getDescription() + " does not exist");
                }
                throw new IOException("Reading " + getDescription() + " failed: " + e.getMessage(), e);
            } catch (SdkException e) {
                throw new IOException("Reading " + getDescription() + " failed: " + e.getMessage(), e);
            }
            return new AbortingInputStream(in);
        }

        @Override
        public String getDescription() {
            return "S3 object " + location(object);
        }
    }

    /**
     * Closing the stream of an object that was not read to the end aborts the connection
     * (a browser that cancels a download), instead of reading the rest of the object to reuse it.
     */
    private static final class AbortingInputStream extends FilterInputStream {

        private final ResponseInputStream<?> response;
        private boolean eof;

        AbortingInputStream(ResponseInputStream<?> response) {
            super(response);
            this.response = response;
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            eof |= b < 0;
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            eof |= n < 0;
            return n;
        }

        @Override
        public void close() throws IOException {
            if (!eof) {
                response.abort();
            }
            super.close();
        }
    }
}
