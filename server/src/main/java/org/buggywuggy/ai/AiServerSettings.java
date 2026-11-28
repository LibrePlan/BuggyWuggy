/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import static org.buggywuggy.common.ApiException.badRequest;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.buggywuggy.common.ApiNullable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The connection with an optional AI server, in {@code application_setting}: its URL (https://
 * only), the API key it issued (encrypted, never returned), the certificate to trust (such as the
 * AI server's self-signed one; see {@link AiTls}), the timeout and whether it is used. Without a
 * URL, or not enabled, BuggyWuggy behaves as without an AI server.
 */
@Service
@Transactional
public class AiServerSettings {

    static final String URL = "ai-server.url";
    static final String API_KEY = "ai-server.api-key";
    static final String TIMEOUT = "ai-server.timeout-seconds";
    static final String ENABLED = "ai-server.enabled";
    static final String CERTIFICATE = "ai-server.certificate";
    public static final int DEFAULT_TIMEOUT = 10;
    private static final String KEY_CONTEXT = "ai-server.api-key";

    /**
     * {@code databaseName}, {@code databaseOwner}: for the statements that give the AI server's
     * database account read access to the schema ai_read (the owner of its views and functions).
     */
    public record AiServerSettingsResponse(@ApiNullable String url, boolean apiKeySet, int timeoutSeconds,
            boolean enabled, @ApiNullable String certificate, String databaseName, String databaseOwner) {
    }

    /** {@code apiKey}: null or blank keeps the stored key. {@code certificate}: PEM; null or blank: none. */
    public record UpdateAiServerRequest(@ApiNullable String url, @ApiNullable String apiKey,
            @NotNull Integer timeoutSeconds, @NotNull Boolean enabled, @ApiNullable String certificate) {
    }

    /** What a connection uses: the stored values, or the ones on the form. {@code certificate}: PEM or null. */
    public record Connection(URI url, String apiKey, int timeoutSeconds, String certificate) {

        public boolean https() {
            return "https".equalsIgnoreCase(url.getScheme());
        }
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final AiServerKey key;

    public AiServerSettings(NamedParameterJdbcTemplate jdbc, AiServerKey key) {
        this.jdbc = jdbc;
        this.key = key;
    }

    @Transactional(readOnly = true)
    public AiServerSettingsResponse get() {
        Map<String, String> values = values();
        Map<String, Object> db = jdbc.queryForMap("""
                select current_database() as name,
                       (select n.nspowner::regrole::text from pg_namespace n where n.nspname = 'ai_read') as owner""",
                Map.of());
        return new AiServerSettingsResponse(values.get(URL), values.containsKey(API_KEY), timeout(values),
                Boolean.parseBoolean(values.getOrDefault(ENABLED, "false")), values.get(CERTIFICATE), (String) db.get("name"),
                (String) db.get("owner"));
    }

    public AiServerSettingsResponse update(UpdateAiServerRequest request) {
        String url = request.url() == null ? "" : request.url().strip();
        if (!url.isEmpty()) {
            parseUrl(url, true);
        }
        String certificate = certificate(request.certificate());
        checkTimeout(request.timeoutSeconds());
        boolean keySet = request.apiKey() != null && !request.apiKey().isBlank();
        if (request.enabled() && (url.isEmpty() || !(keySet || values().containsKey(API_KEY)))) {
            throw badRequest("ai-server.incomplete");
        }
        if (url.isEmpty()) {
            delete(URL);
        } else {
            save(URL, quote(url));
        }
        if (keySet) {
            byte[] sealed = key.encrypt(request.apiKey().strip().getBytes(StandardCharsets.UTF_8), KEY_CONTEXT);
            save(API_KEY, quote(Base64.getEncoder().encodeToString(sealed)));
        }
        if (certificate == null) {
            delete(CERTIFICATE);
        } else {
            save(CERTIFICATE, quote(certificate));
        }
        save(TIMEOUT, Integer.toString(request.timeoutSeconds()));
        save(ENABLED, Boolean.toString(request.enabled()));
        return get();
    }

    /**
     * The connection for a test: the given URL and timeout, with the given API key or, when
     * none is given, the stored one.
     */
    @Transactional(readOnly = true)
    public Connection forTest(String url, String apiKey, Integer timeoutSeconds, String certificate) {
        if (url == null || url.isBlank()) {
            throw badRequest("ai-server.url-invalid", "");
        }
        int timeout = timeoutSeconds == null ? DEFAULT_TIMEOUT : timeoutSeconds;
        checkTimeout(timeout);
        String usedKey = apiKey != null && !apiKey.isBlank() ? apiKey.strip() : storedApiKey();
        if (usedKey == null) {
            throw badRequest("ai-server.api-key-required");
        }
        return new Connection(parseUrl(url.strip(), true), usedKey, timeout, certificate(certificate));
    }

    /** The stored connection, when the AI server is enabled and complete; else empty. */
    @Transactional(readOnly = true)
    public java.util.Optional<Connection> active() {
        Map<String, String> values = values();
        if (!Boolean.parseBoolean(values.getOrDefault(ENABLED, "false")) || values.get(URL) == null
                || !values.containsKey(API_KEY)) {
            return java.util.Optional.empty();
        }
        // An http:// URL from before HTTPS was required is still returned: the status then says why
        // the AI cannot be used (ai-server.test.not-https), instead of the button disappearing.
        return java.util.Optional.of(new Connection(parseUrl(values.get(URL), false), storedApiKey(), timeout(values),
                values.get(CERTIFICATE)));
    }

    private String storedApiKey() {
        String stored = values().get(API_KEY);
        return stored == null ? null
                : new String(key.decrypt(Base64.getDecoder().decode(stored), KEY_CONTEXT), StandardCharsets.UTF_8);
    }

    /**
     * An absolute https URL without user info, query or fragment; with {@code requireHttps} false
     * also http (only to read a URL stored before HTTPS was required).
     */
    static URI parseUrl(String url, boolean requireHttps) {
        try {
            URI uri = new URI(url.endsWith("/") ? url.substring(0, url.length() - 1) : url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(java.util.Locale.ROOT);
            if (!(scheme.equals("http") || scheme.equals("https")) || uri.getHost() == null
                    || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
                throw badRequest("ai-server.url-invalid", url);
            }
            if (requireHttps && !scheme.equals("https")) {
                throw badRequest("ai-server.url-https", url);
            }
            return uri;
        } catch (URISyntaxException e) {
            throw badRequest("ai-server.url-invalid", url);
        }
    }

    /** The PEM text, checked and without surrounding blanks; null when there is none. */
    private static String certificate(String pem) {
        if (pem == null || pem.isBlank()) {
            return null;
        }
        AiTls.parse(pem);
        return pem.strip() + "\n";
    }

    private static void checkTimeout(int seconds) {
        if (seconds < 1 || seconds > 120) {
            throw badRequest("ai-server.timeout-range");
        }
    }

    private static int timeout(Map<String, String> values) {
        return values.containsKey(TIMEOUT) ? Integer.parseInt(values.get(TIMEOUT)) : DEFAULT_TIMEOUT;
    }

    private Map<String, String> values() {
        return jdbc.query("select key, value #>> '{}' as value from application_setting where key in (:keys)",
                Map.of("keys", List.of(URL, API_KEY, TIMEOUT, ENABLED, CERTIFICATE)), rs -> {
                    Map<String, String> map = new HashMap<>();
                    while (rs.next()) {
                        map.put(rs.getString("key"), rs.getString("value"));
                    }
                    return map;
                });
    }

    /** A JSON string; also line breaks and other control characters (a PEM certificate has them). */
    private static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private void save(String settingKey, String json) {
        jdbc.update("""
                insert into application_setting (key, value) values (:key, cast(:value as jsonb))
                on conflict (key) do update set value = excluded.value""", Map.of("key", settingKey, "value", json));
    }

    private void delete(String settingKey) {
        jdbc.update("delete from application_setting where key = :key", Map.of("key", settingKey));
    }
}
