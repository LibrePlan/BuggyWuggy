/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer.mantis;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.importer.Connector;
import org.buggywuggy.importer.ImportDtos.ConnectionResponse;
import org.buggywuggy.importer.ImportDtos.RepositoryInfo;
import org.buggywuggy.importer.ReadOnlyHttp;
import org.buggywuggy.importer.Source;
import org.buggywuggy.importer.mantis.MantisApi.Me;
import org.buggywuggy.importer.mantis.MantisApi.Project;
import org.buggywuggy.importer.mantis.MantisApi.Projects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * MantisBT 2.x, through its REST API (JSON) under /api/rest, or /api/rest/index.php where the
 * web server does not rewrite. A project (or subproject) is chosen by its name, which is
 * unique in a MantisBT. The token is an API token (My Account → API Tokens), sent as the
 * Authorization header without a scheme; none for what anonymous users may see. MantisBT 1.x
 * has no REST API (only SOAP): the connection test says so.
 */
@Component
public class MantisConnector implements Connector {

    public static final String KIND = "MANTIS";

    static final int PAGE_SIZE = 50;

    /** MantisBT has no rate limit of its own; a proxy in front of it may. */
    static final ReadOnlyHttp.RateLimits LIMITS = new ReadOnlyHttp.RateLimits() {
        @Override
        public Optional<Instant> retryAt(HttpResponse<?> response, Instant now) {
            int status = response.statusCode();
            if (status != 429 && status != 503) {
                return Optional.empty();
            }
            Optional<Instant> after = response.headers().firstValue("Retry-After").flatMap(v -> {
                try {
                    return Optional.of(now.plusSeconds(Long.parseLong(v.strip())));
                } catch (NumberFormatException e) {
                    return Optional.empty();
                }
            });
            return status == 429 ? Optional.of(after.orElse(now.plusSeconds(60))) : after;
        }

        @Override
        public Optional<Instant> pauseUntil(HttpResponse<?> response, Instant now) {
            return Optional.empty();
        }
    };

    private final Clock clock;

    public MantisConnector(Clock clock) {
        this.clock = clock;
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    public String baseUrl(String url) {
        return web(url).toString();
    }

    /** The name of a project, as MantisBT shows it (it may contain spaces). */
    @Override
    public String path(String repository) {
        String name = repository == null ? "" : repository.strip();
        if (name.isEmpty() || name.length() > 255 || name.chars().anyMatch(Character::isISOControl)) {
            throw ApiException.badRequest("import.repository-invalid", repository);
        }
        return name;
    }

    /** The address of MantisBT itself, also when a page (view.php?id=12) or the API was typed. */
    static URI web(String url) {
        URI uri = ReadOnlyHttp.server(url);
        String path = uri.getPath() == null ? "" : uri.getPath();
        int api = path.indexOf("/api/rest");
        if (api >= 0) {
            path = path.substring(0, api);
        } else {
            int slash = path.lastIndexOf('/');
            if (path.substring(slash + 1).endsWith(".php")) {
                path = path.substring(0, Math.max(slash, 0));
            }
        }
        while (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return URI.create(uri.getScheme() + "://" + uri.getRawAuthority() + path);
    }

    /** The API of one server, for one token. */
    final class Api {
        final URI web;
        final ReadOnlyHttp http;
        /** /api/rest or /api/rest/index.php, found at the first request. */
        private String rest;
        /** The version MantisBT names in its X-Mantis-Version header, if any. */
        private String version;

        Api(String url, String token) {
            this.web = web(url);
            String host = web.getHost().toLowerCase(Locale.ROOT);
            this.http = new ReadOnlyHttp(host, Set.of(host), token == null || token.isBlank() ? null : token.strip(),
                    Map.of("Accept", "application/json", "User-Agent", "BuggyWuggy-importer"), LIMITS, clock);
        }

        String rest() {
            if (rest == null) {
                for (String candidate : List.of("/api/rest", "/api/rest/index.php")) {
                    try {
                        ReadOnlyHttp.Response response = http.get(uri(candidate, "/projects", Map.of()));
                        version = response.headers().firstValue("X-Mantis-Version").orElse(null);
                        rest = candidate;
                        break;
                    } catch (ApiException e) {
                        if (e.status() != HttpStatus.NOT_FOUND) {
                            throw e;
                        }
                    }
                }
                if (rest == null) {
                    throw ApiException.badRequest("import.mantis-no-rest", web + "/api/rest");
                }
            }
            return rest;
        }

        String version() {
            rest();
            return version;
        }

        private URI uri(String rest, String path, Map<String, ?> query) {
            List<String> pairs = new ArrayList<>();
            query.forEach((name, value) -> pairs.add(encode(name) + "=" + encode(String.valueOf(value))));
            return URI.create(web + rest + path + (pairs.isEmpty() ? "" : "?" + String.join("&", pairs)));
        }

        <T> T get(String path, Map<String, ?> query, Class<T> type) {
            return http.get(uri(rest(), path, query), type);
        }

        URI webUri(String page, Map<String, String> query) {
            return URI.create(web + "/" + page + (query.isEmpty() ? "" : "?" + query.entrySet().stream()
                    .map(e -> encode(e.getKey()) + "=" + encode(e.getValue())).collect(Collectors.joining("&"))));
        }

        /** All projects the token (or an anonymous user) may see, subprojects after their parent. */
        List<Listed> projects() {
            Projects found = get("/projects", Map.of(), Projects.class);
            List<Listed> all = new ArrayList<>();
            add(found == null ? null : found.projects(), null, all);
            return all;
        }

        private static void add(List<Project> projects, String parent, List<Listed> all) {
            if (projects == null) {
                return;
            }
            for (Project p : projects) {
                if (p == null || p.id() == null || p.name() == null
                        || all.stream().anyMatch(l -> l.project().id().equals(p.id()))) {
                    continue;
                }
                all.add(new Listed(p, parent));
                add(p.subProjects(), parent == null ? p.name() : parent + " » " + p.name(), all);
            }
        }
    }

    /** A project with the path of its parents (Parent » Child), null at the top. */
    record Listed(Project project, String parents) {
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    Api api(String url, String token) {
        return new Api(url, token);
    }

    @Override
    public ConnectionResponse test(String url, String token) {
        Api api = api(url, token);
        String version = api.version();
        String name = version == null || version.isBlank() ? "MantisBT" : "MantisBT " + version.strip();
        if (!api.http.hasToken()) {
            return new ConnectionResponse(api.web.toString(), name, null, false);
        }
        Me me = api.get("/users/me", Map.of(), Me.class);
        return new ConnectionResponse(api.web.toString(), name, me == null || me.name() == null ? "API token" : me.name(),
                false);
    }

    @Override
    public List<RepositoryInfo> repositories(String url, String token, String query) {
        return repositories(url, token, query, 50);
    }

    @Override
    public List<RepositoryInfo> allRepositories(String url, String token) {
        return repositories(url, token, null, Long.MAX_VALUE);
    }

    private List<RepositoryInfo> repositories(String url, String token, String query, long limit) {
        Api api = api(url, token);
        String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return api.projects().stream()
                .filter(l -> q.isEmpty() || l.project().name().toLowerCase(Locale.ROOT).contains(q)
                        || (l.parents() != null && l.parents().toLowerCase(Locale.ROOT).contains(q)))
                .sorted((a, b) -> Boolean.compare(!a.project().name().equalsIgnoreCase(q),
                        !b.project().name().equalsIgnoreCase(q)))
                .limit(limit).map(l -> MantisSource.info(api, l)).toList();
    }

    @Override
    public Source open(String url, String token, String repository) {
        Api api = api(url, token);
        Listed found = api.projects().stream().filter(l -> l.project().name().equalsIgnoreCase(repository))
                .findFirst().orElse(null);
        if (found == null) {
            throw ApiException.badRequest("import.repository-invalid", repository);
        }
        return new MantisSource(api, found);
    }
}
