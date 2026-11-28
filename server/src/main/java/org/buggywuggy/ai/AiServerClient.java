/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import java.io.IOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Map;
import javax.net.ssl.SSLException;
import org.buggywuggy.ai.AiServerSettings.Connection;
import org.buggywuggy.common.ApiNullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Talks to the AI server. The browser never does: only this server knows the URL and the API key.
 * For now only the status (GET /ai/v1/status), for the connection test of the administration.
 */
@Component
public class AiServerClient {

    /** The version of the AI server API this BuggyWuggy speaks. */
    public static final int API_VERSION = 1;
    private static final Logger log = LoggerFactory.getLogger(AiServerClient.class);
    private static final int MAX_BODY = 256 * 1024;

    public enum State { CONNECTED, NOT_READY, FAILED }

    /**
     * The result of a connection test. {@code code}: a message key, of BuggyWuggy
     * ({@code ai-server.test.*}) when the connection failed, or the AI server's {@code reason} when
     * it is not ready. {@code status}: the AI server's status as it sent it (with hardware, models,
     * license), only when it answered as an AI server.
     */
    public record AiServerTestResult(State state, @ApiNullable String code, @ApiNullable String detail, long responseTimeMs,
            @ApiNullable Map<String, Object> status) {
    }

    private final JsonMapper json;

    public AiServerClient(JsonMapper json) {
        this.json = json;
    }

    public AiServerTestResult test(Connection connection) {
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(connection.timeoutSeconds()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpRequest request = HttpRequest.newBuilder(connection.url().resolve(connection.url().getPath() + "/ai/v1/status"))
                .timeout(Duration.ofSeconds(connection.timeoutSeconds()))
                .header("Authorization", "Bearer " + connection.apiKey())
                .header("Accept", "application/json")
                .GET()
                .build();
        long start = System.nanoTime();
        try {
            // The HTTP client reports an unknown name as a refused connection: look it up first.
            java.net.InetAddress.getAllByName(connection.url().getHost());
        } catch (UnknownHostException e) {
            return failed("ai-server.test.unknown-host", connection.url().getHost(), start);
        }
        try (http) {
            HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            long millis = (System.nanoTime() - start) / 1_000_000;
            return interpret(response.statusCode(), response.body(), millis);
        } catch (HttpConnectTimeoutException e) {
            return failed("ai-server.test.connect-timeout", null, start);
        } catch (HttpTimeoutException e) {
            return failed("ai-server.test.timeout", null, start);
        } catch (ConnectException e) {
            return failed("ai-server.test.refused", null, start);
        } catch (SSLException e) {
            return failed("ai-server.test.tls", e.getMessage(), start);
        } catch (IOException e) {
            if (e.getCause() instanceof SSLException ssl) {
                return failed("ai-server.test.tls", ssl.getMessage(), start);
            }
            log.info("AI server test of {} failed: {}", connection.url(), e.toString());
            return failed("ai-server.test.io", e.getMessage(), start);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failed("ai-server.test.io", "interrupted", start);
        }
    }

    AiServerTestResult interpret(int statusCode, byte[] body, long millis) {
        if (statusCode == 401 || statusCode == 403) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.api-key", null, millis, null);
        }
        if (statusCode != 200) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.http-status", Integer.toString(statusCode), millis, null);
        }
        Map<String, Object> status;
        try {
            if (body.length > MAX_BODY) {
                throw new IllegalArgumentException("too large");
            }
            status = json.readValue(body, new TypeReference<Map<String, Object>>() { });
        } catch (JacksonException | IllegalArgumentException e) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.not-ai-server", null, millis, null);
        }
        if (!(status.get("apiVersion") instanceof Number version) || !(status.get("ready") instanceof Boolean ready)) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.not-ai-server", null, millis, null);
        }
        if (version.intValue() != API_VERSION) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.version", version.toString(), millis, status);
        }
        if (!ready) {
            Object reason = status.get("reason");
            return new AiServerTestResult(State.NOT_READY, reason instanceof String r ? r : null, null, millis, status);
        }
        return new AiServerTestResult(State.CONNECTED, null, null, millis, status);
    }

    private static AiServerTestResult failed(String code, String detail, long start) {
        return new AiServerTestResult(State.FAILED, code, detail, (System.nanoTime() - start) / 1_000_000, null);
    }
}
