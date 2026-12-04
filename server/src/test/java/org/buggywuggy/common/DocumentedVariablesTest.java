/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Every environment variable of BuggyWuggy is in a table of docs/installation.md. */
class DocumentedVariablesTest {

    private static String resource(String name) throws IOException {
        try (InputStream in = DocumentedVariablesTest.class.getResourceAsStream(name)) {
            assertThat(in).as(name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void everyVariableIsInATableOfTheInstallationGuide() throws IOException {
        Set<String> variables = new TreeSet<>();
        Matcher m = Pattern.compile("\\$\\{(BUGGYWUGGY_[A-Z0-9_]+)").matcher(resource("/application.yml"));
        while (m.find()) {
            variables.add(m.group(1));
        }
        SecretKeys.ALL.forEach(k -> variables.add(k.variable()));

        Set<String> documented = new TreeSet<>();
        resource("/help/installation.md").lines().filter(l -> l.startsWith("|")).forEach(line -> {
            Matcher v = Pattern.compile("`(BUGGYWUGGY_[A-Z0-9_]+)`").matcher(line);
            while (v.find()) {
                documented.add(v.group(1));
            }
        });
        assertThat(variables).hasSizeGreaterThan(20);
        assertThat(documented).containsAll(variables);
    }
}
