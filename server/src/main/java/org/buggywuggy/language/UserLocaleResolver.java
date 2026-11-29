/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.language;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.LocaleResolver;

/**
 * The language of server messages (errors, validation, texts in responses), the same as the web
 * interface uses: the language in the user's profile if it is enabled, otherwise the first enabled
 * language of {@code Accept-Language}, otherwise the installation's default language. API token
 * requests count as their user's.
 *
 * <p>Spring resolves the locale lazily, so the database is only asked when a message is needed;
 * the result is kept per request.
 */
@Component(DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
public class UserLocaleResolver implements LocaleResolver {

    private static final String ATTRIBUTE = UserLocaleResolver.class.getName() + ".locale";

    private final LanguageService languages;
    private final JdbcTemplate jdbc;

    public UserLocaleResolver(LanguageService languages, JdbcTemplate jdbc) {
        this.languages = languages;
        this.jdbc = jdbc;
    }

    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        if (request.getAttribute(ATTRIBUTE) instanceof Locale cached) {
            return cached;
        }
        Locale locale = Locale.forLanguageTag(language(request));
        request.setAttribute(ATTRIBUTE, locale);
        return locale;
    }

    private String language(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof BuggyWuggyPrincipal user) {
            String profile = jdbc.query("select locale from user_account where id = ?",
                    rs -> rs.next() ? rs.getString(1) : null, user.id());
            if (profile != null && !profile.isBlank()) {
                var match = languages.match(List.of(profile));
                if (match.isPresent()) {
                    return match.get();
                }
            }
        }
        return languages.match(acceptLanguage(request.getHeader("Accept-Language")))
                .orElseGet(languages::defaultCode);
    }

    /** The tags of an {@code Accept-Language} header, most wanted first; empty when absent or invalid. */
    static List<String> acceptLanguage(String header) {
        if (header == null || header.isBlank()) {
            return List.of();
        }
        try {
            return Locale.LanguageRange.parse(header).stream()
                    .sorted(Comparator.comparingDouble(Locale.LanguageRange::getWeight).reversed())
                    .map(Locale.LanguageRange::getRange)
                    .toList();
        } catch (IllegalArgumentException e) {
            return List.of();
        }
    }

    @Override
    public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
        throw new UnsupportedOperationException("The language is set in the user's profile");
    }
}
