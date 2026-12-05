/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * {@code java -jar buggywuggy.jar secrets generate|export ...}: makes the keys for secrets once,
 * or prints those of an existing installation, without starting the server or touching the
 * database (docs/plan-env-config.md).
 *
 * <pre>
 * secrets generate --out DIR          two-factor.key, webhook.key, ai-server.key, storage.key, import.key in DIR
 * secrets generate --format env       BUGGYWUGGY_..._KEY=... lines
 * secrets export --format env         the keys in use (variables, _FILE, data-dir/secrets/)
 * secrets export --out DIR            the same as key files
 *         [--data-dir DIR]            default: BUGGYWUGGY_DATA_DIR, else "data"
 * </pre>
 */
public final class SecretsCommand {

    public static final String COMMAND = "secrets";

    private final Function<String, String> variables;
    private final PrintStream out;
    private final PrintStream err;

    public SecretsCommand(Function<String, String> variables, PrintStream out, PrintStream err) {
        this.variables = variables;
        this.out = out;
        this.err = err;
    }

    /** {@code args}: everything after "secrets". Returns the exit code. */
    public int run(List<String> args) {
        if (args.isEmpty() || !List.of("generate", "export").contains(args.get(0))) {
            return usage();
        }
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 1; i < args.size(); i++) {
            String a = args.get(i);
            if (!List.of("--out", "--format", "--data-dir").contains(a) || i + 1 == args.size()) {
                return usage();
            }
            options.put(a, args.get(++i));
        }
        String format = options.getOrDefault("--format", options.containsKey("--out") ? "files" : "");
        if (!List.of("files", "env").contains(format) || format.equals("files") != options.containsKey("--out")) {
            return usage();
        }
        Map<SecretKeys.Key, byte[]> keys = new LinkedHashMap<>();
        try {
            if (args.get(0).equals("generate")) {
                SecureRandom random = new SecureRandom();
                for (SecretKeys.Key key : SecretKeys.ALL) {
                    byte[] bytes = new byte[SecretKeys.KEY_BYTES];
                    random.nextBytes(bytes);
                    keys.put(key, bytes);
                }
            } else {
                String dir = options.getOrDefault("--data-dir", variables.apply("BUGGYWUGGY_DATA_DIR"));
                Path dataDir = Path.of(dir == null || dir.isBlank() ? "data" : dir);
                List<String> missing = new ArrayList<>();
                for (SecretKeys.Key key : SecretKeys.ALL) {
                    SecretKeys.Resolved r = SecretKeys.resolve(key, variables, dataDir);
                    if (r.bytes() == null && key.optional()) {
                        err.println("No key for " + key.purpose() + " secrets; skipped (it is optional).");
                    } else if (r.bytes() == null) {
                        missing.add(key.name() + " (looked in " + key.variable() + ", " + key.fileVariable()
                                + " and " + r.where() + ")");
                    } else {
                        keys.put(key, r.bytes());
                    }
                }
                if (!missing.isEmpty()) {
                    err.println("No key for: " + String.join("; ", missing)
                            + ". Give --data-dir, or run this where BuggyWuggy runs, with its environment.");
                    return 1;
                }
            }
            if (format.equals("env")) {
                keys.forEach((key, bytes) -> out.println(key.variable() + "=" + Base64.getEncoder().encodeToString(bytes)));
            } else {
                write(Path.of(options.get("--out")), keys);
            }
            return 0;
        } catch (FileAlreadyExistsException e) {
            err.println(e.getFile() + " exists already; it is never overwritten.");
            return 1;
        } catch (IOException | RuntimeException e) {
            err.println(e.getMessage());
            return 1;
        } finally {
            keys.values().forEach(b -> Arrays.fill(b, (byte) 0));
        }
    }

    private void write(Path dir, Map<SecretKeys.Key, byte[]> keys) throws IOException {
        boolean posix = dir.toAbsolutePath().getFileSystem().supportedFileAttributeViews().contains("posix");
        if (!Files.isDirectory(dir)) {
            if (posix) {
                Files.createDirectories(dir, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
            } else {
                Files.createDirectories(dir);
            }
        }
        for (SecretKeys.Key key : keys.keySet()) {
            if (Files.exists(dir.resolve(key.name() + ".key"))) {
                throw new FileAlreadyExistsException(dir.resolve(key.name() + ".key").toString());
            }
        }
        for (Map.Entry<SecretKeys.Key, byte[]> e : keys.entrySet()) {
            Path file = dir.resolve(e.getKey().name() + ".key");
            if (posix) {
                Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
                Files.write(file, e.getValue(), StandardOpenOption.TRUNCATE_EXISTING);
            } else {
                Files.write(file, e.getValue(), StandardOpenOption.CREATE_NEW);
            }
            out.println("Wrote " + file);
        }
    }

    private int usage() {
        err.println("""
                Usage:
                  java -jar buggywuggy.jar secrets generate --out DIR
                  java -jar buggywuggy.jar secrets generate --format env
                  java -jar buggywuggy.jar secrets export --format env [--data-dir DIR]
                  java -jar buggywuggy.jar secrets export --out DIR [--data-dir DIR]
                generate makes new keys for secrets in the database; export gives those an
                installation uses now (from its variables, _FILE variables or data-dir/secrets/).
                Files are never overwritten. See "Keys for secrets" in docs/installation.md.""");
        return 2;
    }
}
