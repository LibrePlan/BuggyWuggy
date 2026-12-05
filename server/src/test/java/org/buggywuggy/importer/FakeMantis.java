/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import tools.jackson.databind.json.JsonMapper;

/**
 * A MantisBT 2.x for tests, under the path /mantis, with its REST API under
 * /api/rest/index.php (as on a web server that does not rewrite /api/rest), in the shape of the
 * real one. Issue lists are paged two at a time, whatever page size is asked for, and include
 * the issues of subprojects (as MantisBT does). It takes the API token as the Authorization
 * header, or no token at all.
 */
final class FakeMantis implements AutoCloseable {

    static final String TOKEN = "mantisTokenOfTheImporter0123456789";
    static final String PATH = "/mantis";
    static final String REST = "/api/rest/index.php";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpServer server;
    private final Map<String, Object> json = new ConcurrentHashMap<>();
    private final List<Map<String, Object>> issues = new CopyOnWriteArrayList<>();
    final List<String> methods = new CopyOnWriteArrayList<>();
    /** Path, query and the Authorization header of each request. */
    final List<String> requests = new CopyOnWriteArrayList<>();

    FakeMantis() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String full = exchange.getRequestURI().getRawPath();
            String raw = exchange.getRequestURI().getRawQuery();
            Map<String, String> query = query(raw);
            methods.add(exchange.getRequestMethod());
            String token = exchange.getRequestHeaders().getFirst("Authorization");
            requests.add(full + " " + (raw == null ? "" : URLDecoder.decode(raw, StandardCharsets.UTF_8)) + " " + token);
            if (token != null && !token.equals(TOKEN)) {
                send(exchange, 401, Map.of("message", "API token not found"));
                return;
            }
            if (!full.startsWith(PATH + REST + "/")) {
                byte[] html = "<html>Not the API</html>".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "text/html");
                exchange.sendResponseHeaders(404, html.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(html);
                }
                exchange.close();
                return;
            }
            String path = full.substring((PATH + REST).length());
            if (path.equals("/issues")) {
                long project = Long.parseLong(query.getOrDefault("project_id", "0"));
                int page = Integer.parseInt(query.getOrDefault("page", "1"));
                List<Map<String, Object>> found = issues.stream()
                        .filter(i -> project == 0 || projectOf(i) == project || projectOf(i) == project * 10).toList();
                int from = Math.min((page - 1) * 2, found.size());
                send(exchange, 200, Map.of("issues", found.subList(from, Math.min(from + 2, found.size()))));
            } else if (path.matches("/issues/\\d+")) {
                long id = Long.parseLong(path.substring("/issues/".length()));
                List<Map<String, Object>> found = issues.stream().filter(i -> ((Number) i.get("id")).longValue() == id)
                        .toList();
                if (found.isEmpty()) {
                    send(exchange, 404, Map.of("message", "Issue #" + id + " not found"));
                } else {
                    send(exchange, 200, Map.of("issues", found));
                }
            } else if (path.equals("/users/me") && token == null) {
                send(exchange, 401, Map.of("message", "API token required"));
            } else if (json.containsKey(path)) {
                send(exchange, 200, json.get(path));
            } else {
                send(exchange, 404, Map.of("message", "Not found"));
            }
        });
        server.start();
    }

    /** Subprojects of project 1 have the id 10 in this fake. */
    @SuppressWarnings("unchecked")
    private static long projectOf(Map<String, Object> issue) {
        return ((Number) ((Map<String, Object>) issue.get("project")).get("id")).longValue();
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> query = new HashMap<>();
        if (raw != null) {
            for (String pair : raw.split("&")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    query.put(URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                            URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
                }
            }
        }
        return query;
    }

    private static void send(HttpExchange exchange, int status, Object value) throws IOException {
        byte[] body = JSON.writeValueAsBytes(value);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.getResponseHeaders().add("X-Mantis-Version", "2.27.1");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
        exchange.close();
    }

    /** The address of MantisBT, with its path. */
    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + PATH;
    }

    /** A response of the API, by path after /api/rest/index.php. */
    void json(String path, Object value) {
        json.put(path, value);
    }

    void issue(Map<String, Object> issue) {
        issues.add(issue);
    }

    @Override
    public void close() {
        server.stop(0);
    }

    static List<Object> list(Object... items) {
        return new ArrayList<>(List.of(items));
    }
}
