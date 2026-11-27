/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.snakeyaml.engine.v2.api.LoadSettings;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.dataformat.yaml.YAMLFactory;
import tools.jackson.dataformat.yaml.YAMLMapper;
import tools.jackson.dataformat.yaml.YAMLParser;
import tools.jackson.dataformat.yaml.YAMLWriteFeature;

/**
 * Reads and writes the YAML of process files (docs/plan-process-templates.md). Reading builds a
 * small tree of maps, lists and scalars, each with its line, so problems can name the line.
 * Refused while reading, before anything is built from it: more than {@link #MAX_BYTES}, YAML
 * tags (e.g. {@code !!java...}), anchors and aliases, duplicate keys, keys that are not plain
 * text, nesting deeper than {@link #MAX_DEPTH}, and more than one document.
 */
final class ProcessYaml {

    static final int MAX_BYTES = 1_000_000;
    static final int MAX_DEPTH = 20;

    /** Kind of a scalar as YAML typed it. */
    enum Scalar {
        TEXT, NUMBER, BOOLEAN, NULL
    }

    /**
     * A node: {@code map} (fields in file order), {@code list}, or a scalar ({@code text} with
     * its {@code scalar} kind); {@code line} from 1.
     */
    record Node(int line, Map<String, Node> map, List<Node> list, Scalar scalar, String text) {

        boolean isMap() {
            return map != null;
        }

        boolean isList() {
            return list != null;
        }

        boolean isScalar() {
            return scalar != null;
        }
    }

    /** A problem with the YAML itself; {@code line} null when unknown. */
    static final class YamlProblem extends Exception {

        final Integer line;
        final String code;
        final transient Object[] args;

        YamlProblem(Integer line, String code, Object... args) {
            super(code);
            this.line = line;
            this.code = code;
            this.args = args;
        }
    }

    private static final YAMLMapper READER = YAMLMapper.builder(YAMLFactory.builder()
            .loadSettings(LoadSettings.builder()
                    .setAllowDuplicateKeys(false)
                    .setAllowRecursiveKeys(false)
                    .setAllowNonScalarKeys(false)
                    .setMaxAliasesForCollections(0)
                    .setCodePointLimit(MAX_BYTES)
                    .build())
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(MAX_DEPTH).build())
            .build()).build();

    private static final YAMLMapper WRITER = YAMLMapper.builder()
            .enable(YAMLWriteFeature.MINIMIZE_QUOTES)
            .enable(YAMLWriteFeature.LITERAL_BLOCK_STYLE)
            .disable(YAMLWriteFeature.WRITE_DOC_START_MARKER)
            .enable(YAMLWriteFeature.INDENT_ARRAYS_WITH_INDICATOR)
            .build();

    private ProcessYaml() {
    }

    static Node read(String yaml) throws YamlProblem {
        if (yaml == null || yaml.isBlank()) {
            throw new YamlProblem(null, "process-file.empty");
        }
        if (yaml.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new YamlProblem(null, "process-file.too-large", MAX_BYTES / 1_000_000);
        }
        try (JsonParser p = READER.createParser(yaml)) {
            if (next(p) == null) {
                throw new YamlProblem(null, "process-file.empty");
            }
            Node root = node(p);
            if (next(p) != null) {
                throw new YamlProblem(line(p), "process-file.more-documents");
            }
            return root;
        } catch (JacksonException e) {
            Integer line = e.getLocation() == null || e.getLocation().getLineNr() < 1 ? null : e.getLocation().getLineNr();
            String message = e.getOriginalMessage() == null ? e.getClass().getSimpleName() : e.getOriginalMessage();
            throw new YamlProblem(line, "process-file.syntax", message.lines().findFirst().orElse(message));
        } catch (RuntimeException e) {
            // snakeyaml-engine reports some limits (aliases, size) with its own exceptions.
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            throw new YamlProblem(null, "process-file.syntax", message.lines().findFirst().orElse(message));
        }
    }

    private static JsonToken next(JsonParser p) throws YamlProblem {
        JsonToken token = p.nextToken();
        if (token != null && p instanceof YAMLParser y) {
            if (y.isCurrentAlias() || y.getObjectId() != null) {
                throw new YamlProblem(line(p), "process-file.anchor");
            }
            if (y.getTypeId() != null) {
                throw new YamlProblem(line(p), "process-file.tag", y.getTypeId());
            }
        }
        return token;
    }

    private static Node node(JsonParser p) throws YamlProblem {
        int line = line(p);
        JsonToken token = p.currentToken();
        switch (token) {
            case START_OBJECT -> {
                Map<String, Node> map = new LinkedHashMap<>();
                while (next(p) == JsonToken.PROPERTY_NAME) {
                    String name = p.currentName();
                    next(p);
                    map.put(name, node(p));
                }
                return new Node(line, map, null, null, null);
            }
            case START_ARRAY -> {
                List<Node> list = new ArrayList<>();
                while (next(p) != JsonToken.END_ARRAY) {
                    list.add(node(p));
                }
                return new Node(line, null, list, null, null);
            }
            case VALUE_STRING -> {
                return new Node(line, null, null, Scalar.TEXT, p.getString());
            }
            case VALUE_NUMBER_INT, VALUE_NUMBER_FLOAT -> {
                return new Node(line, null, null, Scalar.NUMBER, p.getString());
            }
            case VALUE_TRUE, VALUE_FALSE -> {
                return new Node(line, null, null, Scalar.BOOLEAN, String.valueOf(token == JsonToken.VALUE_TRUE));
            }
            case VALUE_NULL -> {
                return new Node(line, null, null, Scalar.NULL, null);
            }
            default -> throw new YamlProblem(line, "process-file.syntax", token.name());
        }
    }

    private static int line(JsonParser p) {
        return p.currentTokenLocation().getLineNr();
    }

    /** Writes maps, lists and scalars (in insertion order) as YAML. */
    static String write(Map<String, Object> content) {
        return WRITER.writeValueAsString(content);
    }
}
