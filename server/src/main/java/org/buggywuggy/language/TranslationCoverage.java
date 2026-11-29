/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.language;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * How much of the built-in texts of the server exists in each language: the messages
 * ({@code i18n/messages_<language>.properties}) and the mail templates
 * ({@code mail-templates/<language>/}), read once at startup. The web interface's own
 * translations are known to the browser (docs/plan-i18n.md, section 6).
 */
@Component
public class TranslationCoverage {

    /** For a language: translated messages and built-in mail templates, each of the English total. */
    public record Coverage(int messages, int messagesTotal, Set<String> mailTemplates, int mailTemplatesTotal) {
    }

    private final Set<String> englishMessages;
    private final Map<String, Set<String>> messages = new HashMap<>();
    private final Map<String, Set<String>> mailTemplates = new HashMap<>();

    public TranslationCoverage() {
        var resolver = new PathMatchingResourcePatternResolver(getClass().getClassLoader());
        try {
            Set<String> english = Set.of();
            for (Resource r : resolver.getResources("classpath*:i18n/messages*.properties")) {
                String name = r.getFilename();
                if (name == null) {
                    continue;
                }
                Set<String> keys = keys(r);
                if (name.equals("messages.properties")) {
                    english = keys;
                } else {
                    String code = name.substring("messages_".length(), name.length() - ".properties".length());
                    messages.put(code.toLowerCase(Locale.ROOT).replace('_', '-'), keys);
                }
            }
            englishMessages = english;
            for (Resource r : resolver.getResources("classpath*:mail-templates/*/*.html")) {
                String path = r.getURL().getPath();
                String[] parts = path.split("/");
                String language = parts[parts.length - 2];
                String key = parts[parts.length - 1].replaceFirst("\\.html$", "");
                mailTemplates.computeIfAbsent(language, l -> new HashSet<>()).add(key);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Set<String> keys(Resource resource) throws IOException {
        Properties properties = new Properties();
        try (InputStream in = resource.getInputStream()) {
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return properties.stringPropertyNames();
    }

    /** The coverage of {@code code}, or of its base language when only that one has files. */
    public Coverage of(String code) {
        String base = code.contains("-") ? code.substring(0, code.indexOf('-')) : code;
        Set<String> english = mailTemplates.getOrDefault(LanguageService.FALLBACK, Set.of());
        if (code.equals(LanguageService.FALLBACK) || base.equals(LanguageService.FALLBACK)) {
            return new Coverage(englishMessages.size(), englishMessages.size(), english, english.size());
        }
        Set<String> keys = messages.getOrDefault(code, messages.getOrDefault(base, Set.of()));
        Set<String> templates = mailTemplates.getOrDefault(code, mailTemplates.getOrDefault(base, Set.of()));
        int translated = (int) keys.stream().filter(englishMessages::contains).count();
        Set<String> builtIn = new HashSet<>(templates);
        builtIn.retainAll(english);
        return new Coverage(translated, englishMessages.size(), builtIn, english.size());
    }
}
