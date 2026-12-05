/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer.mantis;

import java.util.ArrayList;
import java.util.List;
import org.buggywuggy.common.PlainText;

/**
 * MantisBT texts (plain text) as Markdown that looks the same (see {@link PlainText}). The
 * import turns {@code #12} into a link to the issue; {@code ~12} (a note) stays text, because
 * the issue of the note is not known.
 */
final class MantisText {

    private MantisText() {
    }

    static String toMarkdown(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return PlainText.toMarkdown(text.strip());
    }

    /** A table of name and value, for the fields BuggyWuggy has no place for; null when empty. */
    static String table(List<String[]> rows) {
        List<String> lines = new ArrayList<>();
        for (String[] row : rows) {
            if (row[1] != null && !row[1].isBlank()) {
                lines.add("| " + cell(row[0]) + " | " + cell(row[1]) + " |");
            }
        }
        if (lines.isEmpty()) {
            return null;
        }
        return "| Field | Value |\n|---|---|\n" + String.join("\n", lines);
    }

    /** One line; PlainText escapes the | too. */
    private static String cell(String value) {
        return PlainText.toMarkdown(value.strip().replaceAll("\\s*\\R\\s*", " "));
    }
}
