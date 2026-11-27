/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Keys of definition steps (docs/plan-process-templates.md): lower case letters and digits
 * joined by "-", at most 50 characters, unique in their definition. Made from the summary when
 * none is given, as migration V107 did for existing steps.
 */
public final class StepKeys {

    public static final int MAX_LENGTH = 50;
    public static final String REGEX = "^[a-z0-9]+(-[a-z0-9]+)*$";
    private static final Pattern VALID = Pattern.compile(REGEX);

    private StepKeys() {
    }

    public static boolean valid(String key) {
        return key != null && key.length() <= MAX_LENGTH && VALID.matcher(key).matches();
    }

    /** "Prepare the laptop" → "prepare-the-laptop"; accents are dropped ("Één" → "een"). */
    public static String fromSummary(String summary) {
        String plain = Normalizer.normalize(summary == null ? "" : summary, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        String key = plain.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (key.length() > 40) {
            key = key.substring(0, 40).replaceAll("-+$", "");
        }
        return key.isEmpty() ? "step" : key;
    }

    /** {@code key}, or {@code key-2}, {@code key-3}, ... when it is taken. */
    public static String free(String key, Collection<String> taken) {
        if (!taken.contains(key)) {
            return key;
        }
        for (int n = 2;; n++) {
            String candidate = key + "-" + n;
            if (!taken.contains(candidate)) {
                return candidate;
            }
        }
    }
}
