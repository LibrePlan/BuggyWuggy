/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import static org.buggywuggy.common.ApiException.forbidden;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import org.buggywuggy.ai.AiServerClient.AiServerTestResult;
import org.buggywuggy.ai.AiServerClient.State;
import org.buggywuggy.ai.AiServerSettings.Connection;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.issue.IssueService;
import org.buggywuggy.issue.IssueService.IssueAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.security.Authorities;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Suggestions of the AI server for users: whether the AI button is there and usable, a suggested
 * internal comment (streamed), and feedback on it. BuggyWuggy is the second line of the access
 * checks: it passes a suggestion on only when the user may see every source (contract §2.2, layer 6).
 */
@Service
public class AiSuggestionService {

    private static final Logger log = LoggerFactory.getLogger(AiSuggestionService.class);
    private static final Duration STATUS_CACHE = Duration.ofSeconds(30);
    /** Suggestions per user per hour. */
    static final int RATE_LIMIT = 30;
    /** At most this long for a suggestion, from the request to the last word. */
    private static final Duration DRAFT_TIMEOUT = Duration.ofMinutes(3);

    /** {@code enabled}: there is a button; {@code available}: it can be used, else {@code reason}. */
    public record AiStatusResponse(boolean enabled, boolean available, @ApiNullable String reason) {
    }

    public record DraftCommentRequest(@ApiNullable String language) {
    }

    public record AiFeedbackRequest(String rating, @ApiNullable String remark) {
    }

    private record CachedStatus(AiServerTestResult result, Instant at, Connection connection) {
    }

    private final AiServerSettings settings;
    private final AiServerClient client;
    private final AiTickets tickets;
    private final IssueService issues;
    private final JsonMapper json;
    private final Clock clock;
    private final ExecutorService streams = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<Long, Deque<Instant>> recent = new ConcurrentHashMap<>();
    private volatile CachedStatus cached;

    public AiSuggestionService(AiServerSettings settings, AiServerClient client, AiTickets tickets, IssueService issues,
            JsonMapper json, Clock clock) {
        this.settings = settings;
        this.client = client;
        this.tickets = tickets;
        this.issues = issues;
        this.json = json;
        this.clock = clock;
    }

    public AiStatusResponse status(BuggyWuggyPrincipal user) {
        Optional<Connection> connection = settings.active();
        if (connection.isEmpty() || !user.hasAuthority(Authorities.USE_AI)) {
            return new AiStatusResponse(false, false, null);
        }
        AiServerTestResult result = serverStatus(connection.get());
        return new AiStatusResponse(true, result.state() == State.CONNECTED,
                result.state() == State.CONNECTED ? null : result.code());
    }

    private AiServerTestResult serverStatus(Connection connection) {
        CachedStatus c = cached;
        Instant now = clock.instant();
        if (c == null || !c.connection().equals(connection) || c.at().plus(STATUS_CACHE).isBefore(now)) {
            c = new CachedStatus(client.test(connection), now, connection);
            cached = c;
        }
        return c.result();
    }

    /**
     * Checks everything that can be checked before the stream starts (errors are ordinary
     * problem answers then), and streams the suggestion: the events of the AI server, after
     * checking the sources.
     */
    public SseEmitter draftComment(BuggyWuggyPrincipal user, String issueKey, String language) {
        if (!user.hasAuthority(Authorities.USE_AI)) {
            throw forbidden("ai.forbidden");
        }
        Connection connection = settings.active().orElseThrow(() -> forbidden("ai.disabled"));
        IssueAccess access = issues.access(user, issueKey);
        access.project().require(ProjectPermission.ADD_COMMENT);
        throttle(user.id());
        long issueId = access.issue().getId();
        String ticket = tickets.create(user.id(), AiTickets.Purpose.DRAFT, "draft:" + issueId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ticket", ticket);
        body.put("issueId", issueId);
        body.put("language", language == null || !language.matches("[a-z]{2}") ? "en" : language);
        HttpRequest request = HttpRequest.newBuilder(endpoint(connection, "/ai/v1/draft-comment"))
                .timeout(DRAFT_TIMEOUT)
                .header("Authorization", "Bearer " + connection.apiKey())
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();
        SseEmitter emitter = new SseEmitter(DRAFT_TIMEOUT.toMillis());
        streams.execute(() -> relay(user, connection, request, emitter));
        return emitter;
    }

    // HTTP/1.1 everywhere: for http:// the JDK client otherwise asks for an upgrade to HTTP/2
    // (h2c), which uvicorn does not do, and a POST with that upgrade fails there.
    private void relay(BuggyWuggyPrincipal user, Connection connection, HttpRequest request, SseEmitter emitter) {
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(connection.timeoutSeconds()))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        try (http) {
            HttpResponse<Stream<String>> response = http.send(request, HttpResponse.BodyHandlers.ofLines());
            try (Stream<String> lines = response.body()) {
                if (response.statusCode() != 200) {
                    String text = String.join("\n", lines.limit(50).toList());
                    send(emitter, "error", problem(response.statusCode(), text));
                    emitter.complete();
                    return;
                }
                String event = null;
                for (Iterator<String> it = lines.iterator(); it.hasNext(); ) {
                    String line = it.next();
                    if (line.startsWith("event: ")) {
                        event = line.substring(7).strip();
                    } else if (line.startsWith("data: ") && event != null) {
                        String data = line.substring(6);
                        if (event.equals("sources") && !mayAllBeSeen(user, data)) {
                            log.warn("AI suggestion for user {} stopped: a source the user may not see", user.id());
                            send(emitter, "error", Map.of("status", 403, "code", "ai.sources.forbidden"));
                            emitter.complete();
                            return;
                        }
                        send(emitter, event, data);
                        event = null;
                    }
                }
            }
            emitter.complete();
        } catch (IOException e) {
            log.info("AI suggestion failed: {}", e.toString());
            try {
                send(emitter, "error", Map.of("status", 503, "code", "ai.unavailable"));
                emitter.complete();
            } catch (IOException | IllegalStateException closed) {
                emitter.completeWithError(closed);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            emitter.complete();
        } catch (IllegalStateException e) {
            // The browser went away.
        }
    }

    /** The second line: every source must be an issue the user may open in BuggyWuggy. */
    private boolean mayAllBeSeen(BuggyWuggyPrincipal user, String data) {
        try {
            Map<String, Object> sources = json.readValue(data, new TypeReference<Map<String, Object>>() { });
            if (!(sources.get("sources") instanceof List<?> list)) {
                return false;
            }
            for (Object s : list) {
                if (!(s instanceof Map<?, ?> source) || !(source.get("issueId") instanceof Number id)) {
                    return false;
                }
                try {
                    issues.access(user, Long.toString(id.longValue()));
                } catch (ApiException e) {
                    return false;
                }
            }
            return true;
        } catch (JacksonException e) {
            return false;
        }
    }

    private Map<String, Object> problem(int status, String text) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", status);
        String code = "ai.unavailable";
        try {
            Map<String, Object> body = json.readValue(text, new TypeReference<Map<String, Object>>() { });
            if (body.get("code") instanceof String c && c.matches("ai\\.[a-z.-]{1,60}")) {
                code = c;
            }
        } catch (JacksonException e) {
            // Not a problem object: keep the general code.
        }
        result.put("code", status == 401 ? "ai-server.test.api-key" : code);
        return result;
    }

    private static void send(SseEmitter emitter, String event, Object data) throws IOException {
        if (data instanceof String text) {
            emitter.send(SseEmitter.event().name(event).data(text, MediaType.TEXT_PLAIN));
        } else {
            emitter.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        }
    }

    /** Feedback on a suggestion; the AI server accepts it only from the user who got it. */
    public void feedback(BuggyWuggyPrincipal user, String answerId, AiFeedbackRequest request) {
        if (!user.hasAuthority(Authorities.USE_AI)) {
            throw forbidden("ai.forbidden");
        }
        if (answerId == null || !answerId.matches("a_[A-Za-z0-9_-]{1,64}")
                || request.rating() == null || !request.rating().matches("UP|DOWN")
                || (request.remark() != null && request.remark().length() > 1000)) {
            throw ApiException.badRequest("ai.feedback-invalid");
        }
        Connection connection = settings.active().orElseThrow(() -> forbidden("ai.disabled"));
        String ticket = tickets.create(user.id(), AiTickets.Purpose.FEEDBACK, answerId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ticket", ticket);
        body.put("rating", request.rating());
        body.put("remark", request.remark());
        HttpRequest http = HttpRequest.newBuilder(endpoint(connection, "/ai/v1/answers/" + answerId + "/feedback"))
                .timeout(Duration.ofSeconds(connection.timeoutSeconds()))
                .header("Authorization", "Bearer " + connection.apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();
        try (HttpClient c = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(connection.timeoutSeconds())).build()) {
            int status = c.send(http, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status != 204) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "ai.feedback-failed", status);
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ai.unavailable");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ai.unavailable");
        }
    }

    private static java.net.URI endpoint(Connection connection, String path) {
        return connection.url().resolve(connection.url().getPath() + path);
    }

    /** At most {@link #RATE_LIMIT} suggestions per user per hour. */
    private void throttle(long userId) {
        Instant now = clock.instant();
        Deque<Instant> times = recent.computeIfAbsent(userId, id -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst().isBefore(now.minus(Duration.ofHours(1)))) {
                times.removeFirst();
            }
            if (times.size() >= RATE_LIMIT) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "ai.rate-limited", RATE_LIMIT);
            }
            times.addLast(now);
        }
    }
}
