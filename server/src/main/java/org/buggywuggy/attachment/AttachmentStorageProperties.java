/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.attachment;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code buggywuggy.attachment-storage.*} in the configuration file: where attachment files are
 * stored (docs/installation.md, "Attachment storage").
 *
 * @param type {@code file}: under {@code data-dir/attachments}; {@code s3}: in a bucket of an
 *     S3-compatible object store
 * @param s3 the bucket, used with type {@code s3} only
 */
@ConfigurationProperties("buggywuggy.attachment-storage")
public record AttachmentStorageProperties(
        @DefaultValue("file") Type type,
        @DefaultValue S3 s3) {

    public AttachmentStorageProperties {
        type = type == null ? Type.FILE : type;
    }

    public enum Type {
        FILE, S3
    }

    /**
     * An S3 bucket. Settings left empty fall back to the AWS SDK's defaults, so the standard
     * environment variables ({@code AWS_ACCESS_KEY_ID}, {@code AWS_SECRET_ACCESS_KEY},
     * {@code AWS_REGION}, {@code AWS_ENDPOINT_URL_S3}, ...) and an instance role also work.
     *
     * @param bucket the bucket; it must exist
     * @param prefix put in front of every object key, e.g. {@code attachments/}; may be empty
     * @param endpoint the address of an S3-compatible service, e.g. {@code https://s3.example.org};
     *     empty: AWS S3 (or {@code AWS_ENDPOINT_URL_S3})
     * @param region the region; empty: the SDK's default ({@code AWS_REGION}, the AWS profile),
     *     and {@code us-east-1} when neither sets one
     * @param pathStyleAccess address the bucket as {@code endpoint/bucket/key} rather than
     *     {@code bucket.endpoint/key}; most self-hosted services (Garage, MinIO, Ceph) need this
     * @param accessKeyId with {@code secretAccessKey}; empty: the SDK's default credentials
     * @param secretAccessKey with {@code accessKeyId}
     */
    public record S3(
            String bucket,
            @DefaultValue("attachments/") String prefix,
            String endpoint,
            String region,
            @DefaultValue("false") boolean pathStyleAccess,
            String accessKeyId,
            String secretAccessKey) {

        public S3 {
            bucket = blankToNull(bucket);
            prefix = prefix == null ? "" : prefix.strip();
            endpoint = blankToNull(endpoint);
            region = blankToNull(region);
            accessKeyId = blankToNull(accessKeyId);
            secretAccessKey = blankToNull(secretAccessKey);
        }

        @Override
        public String toString() {
            // Never the secret, e.g. in a failure analysis of the startup.
            return "S3[bucket=" + bucket + ", prefix=" + prefix + ", endpoint=" + endpoint + ", region=" + region
                    + ", pathStyleAccess=" + pathStyleAccess + ", accessKeyId=" + accessKeyId + "]";
        }

        private static String blankToNull(String value) {
            return value == null || value.isBlank() ? null : value.strip();
        }
    }
}
