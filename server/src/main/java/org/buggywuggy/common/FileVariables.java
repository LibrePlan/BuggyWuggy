/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.apache.commons.logging.Log;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

/**
 * Every environment variable {@code BUGGYWUGGY_<X>} can also be given as
 * {@code BUGGYWUGGY_<X>_FILE}: the path of a file with the value, e.g. a mounted Kubernetes or
 * Docker secret (docs/plan-env-config.md). The value is added as {@code BUGGYWUGGY_<X>} right
 * after the environment variables, so a plain variable wins (with a warning) and both win over
 * the configuration files. One trailing line break is dropped. The keys for secrets are left to
 * {@link SecretKeys}: their files may hold raw bytes.
 */
public class FileVariables implements EnvironmentPostProcessor, Ordered {

    public static final String SOURCE = "buggywuggyFileVariables";
    private static final String PREFIX = "BUGGYWUGGY_";
    private static final String SUFFIX = "_FILE";
    private static final Set<String> KEYS = SecretKeys.ALL.stream()
            .map(SecretKeys.Key::fileVariable).collect(Collectors.toUnmodifiableSet());

    private final Log log;

    public FileVariables(DeferredLogFactory logs) {
        this.log = logs.getLog(FileVariables.class);
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> values = read(environment.getSystemEnvironment());
        if (values.isEmpty()) {
            return;
        }
        for (String name : values.keySet()) {
            if (environment.getSystemEnvironment().get(name) != null) {
                log.warn(name + " and " + name + SUFFIX + " are both set; " + name + " is used");
            }
        }
        MapPropertySource source = new MapPropertySource(SOURCE, values);
        if (environment.getPropertySources().contains(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME)) {
            environment.getPropertySources().addAfter(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, source);
        } else {
            environment.getPropertySources().addLast(source);
        }
    }

    /** The values of the {@code _FILE} variables, by the name of the variable they stand for. */
    static Map<String, Object> read(Map<String, Object> variables) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : new TreeMap<>(variables).entrySet()) {
            String name = e.getKey();
            if (!name.startsWith(PREFIX) || !name.endsWith(SUFFIX) || name.length() <= PREFIX.length() + SUFFIX.length()
                    || KEYS.contains(name) || e.getValue() == null || e.getValue().toString().isBlank()) {
                continue;
            }
            Path file = Path.of(e.getValue().toString().strip());
            String value;
            try {
                value = Files.readString(file, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                throw new UncheckedIOException("Cannot read " + file + ", given with " + name, ex);
            }
            if (value.endsWith("\r\n")) {
                value = value.substring(0, value.length() - 2);
            } else if (value.endsWith("\n")) {
                value = value.substring(0, value.length() - 1);
            }
            values.put(name.substring(0, name.length() - SUFFIX.length()), value);
        }
        return values;
    }

    @Override
    public int getOrder() {
        // Before the configuration files are read: they may refer to these variables.
        return Ordered.HIGHEST_PRECEDENCE + 5;
    }
}
