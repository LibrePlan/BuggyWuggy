/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy;

import java.io.IOException;
import java.net.URI;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Garage (https://garagehq.deuxfleurs.fr), an S3-compatible object store, as a single node with
 * one bucket and one key that may use it, for the tests of {@code S3BlobStore}. A real object
 * store rather than a mock: it refuses what S3 refuses (unsigned requests, a wrong region, an
 * unknown bucket) and needs path-style addresses, as most self-hosted stores do.
 */
public class GarageContainer extends GenericContainer<GarageContainer> {

    public static final String BUCKET = "attachments";
    public static final String REGION = "garage";
    /** Garage's key ids are "GK" and 24 hex digits; the secret 64 hex digits. */
    public static final String ACCESS_KEY_ID = "GK0123456789abcdef01234567";
    public static final String SECRET_ACCESS_KEY = "0123456789abcdef".repeat(4);

    private static final int S3_PORT = 3900;

    private static final String CONFIG = """
            metadata_dir = "/var/lib/garage/meta"
            data_dir = "/var/lib/garage/data"
            db_engine = "sqlite"
            replication_factor = 1
            rpc_bind_addr = "[::]:3901"
            rpc_public_addr = "127.0.0.1:3901"
            rpc_secret = "%s"

            [s3_api]
            s3_region = "%s"
            api_bind_addr = "[::]:%d"
            """.formatted("0".repeat(64), REGION, S3_PORT);

    private static GarageContainer shared;

    public GarageContainer() {
        super(DockerImageName.parse("dxflrs/garage:v2.6.0"));
        withCopyToContainer(Transferable.of(CONFIG), "/etc/garage.toml");
        withExposedPorts(S3_PORT);
        waitingFor(Wait.forLogMessage(".*S3 API server listening.*", 1));
    }

    /** One container for all test classes, started on first use; Testcontainers removes it after the run. */
    public static synchronized GarageContainer shared() {
        if (shared == null) {
            shared = new GarageContainer();
            shared.start();
        }
        return shared;
    }

    @Override
    public void start() {
        super.start();
        // A new node has no storage until it is given a role in the cluster layout.
        String node = garage("node", "id", "-q").split("@")[0].strip();
        garage("layout", "assign", "-z", "dc1", "-c", "1G", node);
        garage("layout", "apply", "--version", "1");
        garage("key", "import", "--yes", "-n", "buggywuggy", ACCESS_KEY_ID, SECRET_ACCESS_KEY);
        createBucket(BUCKET);
    }

    /** Creates a bucket that the test key may read and write. */
    public void createBucket(String name) {
        garage("bucket", "create", name);
        garage("bucket", "allow", "--read", "--write", "--owner", name, "--key", ACCESS_KEY_ID);
    }

    /**
     * Configures BuggyWuggy to store attachments in the shared container's bucket, under
     * {@code prefix}, as an administrator would (docs/installation.md, "Attachment storage").
     */
    public static void registerAttachmentStorage(DynamicPropertyRegistry registry, String prefix) {
        registry.add("buggywuggy.attachment-storage.type", () -> "s3");
        registry.add("buggywuggy.attachment-storage.s3.bucket", () -> BUCKET);
        registry.add("buggywuggy.attachment-storage.s3.prefix", () -> prefix);
        registry.add("buggywuggy.attachment-storage.s3.endpoint", () -> shared().endpoint());
        registry.add("buggywuggy.attachment-storage.s3.region", () -> REGION);
        registry.add("buggywuggy.attachment-storage.s3.path-style-access", () -> "true");
        registry.add("buggywuggy.attachment-storage.s3.access-key-id", () -> ACCESS_KEY_ID);
        registry.add("buggywuggy.attachment-storage.s3.secret-access-key", () -> SECRET_ACCESS_KEY);
    }

    public String endpoint() {
        return "http://" + getHost() + ":" + getMappedPort(S3_PORT);
    }

    /** A client with the test key, to look at the bucket from outside BuggyWuggy. */
    public S3Client client() {
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint()))
                .region(Region.of(REGION))
                .forcePathStyle(true)
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(ACCESS_KEY_ID, SECRET_ACCESS_KEY)))
                .build();
    }

    private String garage(String... args) {
        String[] command = new String[args.length + 1];
        command[0] = "/garage";
        System.arraycopy(args, 0, command, 1, args.length);
        try {
            ExecResult result = execInContainer(command);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException(String.join(" ", command) + " failed: " + result.getStderr());
            }
            return result.getStdout();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
