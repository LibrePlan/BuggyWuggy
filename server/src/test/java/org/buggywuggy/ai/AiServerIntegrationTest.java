/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Administration → AI server: settings and the connection test, against a fake AI server. */
class AiServerIntegrationTest extends IntegrationTest {

    private static final String KEY = "bwai_test-api-key";
    private static final String NOT_READY = """
            {"apiVersion": 1, "product": "BuggyWuggy AI Server", "serverVersion": "1.0.0", "ready": false,
             "reason": "ai.database.unconfigured", "index": {"issues": 0, "state": "EMPTY"},
             "details": {"hardware": {"host": "morvan", "gpus": [{"name": "NVIDIA GeForce RTX 3060",
             "memoryTotalMb": 12288, "memoryUsedMb": 2150, "driver": "590.48.01", "cuda": "13.1"}]}}}""";

    private HttpServer fake;
    private final AtomicInteger code = new AtomicInteger(200);
    private final AtomicReference<String> body = new AtomicReference<>(NOT_READY);
    private final AtomicInteger delayMillis = new AtomicInteger();
    private final List<String> authorizations = new CopyOnWriteArrayList<>();
    private ApiClient admin;

    @BeforeEach
    void start() throws IOException {
        fake = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fake.createContext("/", exchange -> {
            authorizations.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " "
                    + exchange.getRequestHeaders().getFirst("Authorization"));
            try {
                Thread.sleep(delayMillis.get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(code.get(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        fake.start();
        admin = setupAndLoginAdmin();
    }

    @AfterEach
    void stop() {
        fake.stop(0);
    }

    private String url() {
        return "http://127.0.0.1:" + fake.getAddress().getPort();
    }

    private ApiClient.Response test(String url, String apiKey, int timeout) {
        return admin.post("/api/v1/admin/ai/test", """
                {"url": "%s", "apiKey": %s, "timeoutSeconds": %d}"""
                .formatted(url, apiKey == null ? "null" : "\"" + apiKey + "\"", timeout));
    }

    @Test
    void settingsKeepTheApiKeySecret() {
        var empty = admin.get("/api/v1/admin/ai");
        assertThat((Boolean) empty.json("$.apiKeySet")).isFalse();
        assertThat((Boolean) empty.json("$.enabled")).isFalse();

        var saved = admin.put("/api/v1/admin/ai", """
                {"url": "%s/", "apiKey": "%s", "timeoutSeconds": 5, "enabled": true}""".formatted(url(), KEY));
        assertThat(saved.status()).as(saved.toString()).isEqualTo(200);
        assertThat((String) saved.json("$.url")).isEqualTo(url() + "/");
        assertThat((Boolean) saved.json("$.apiKeySet")).isTrue();
        assertThat(saved.toString()).doesNotContain(KEY);
        // Stored encrypted.
        assertThat(jdbc.queryForObject("select value #>> '{}' from application_setting where key = 'ai-server.api-key'",
                String.class)).doesNotContain(KEY).isNotBlank();

        // Saving without a key keeps the stored one.
        admin.put("/api/v1/admin/ai", """
                {"url": "%s", "apiKey": null, "timeoutSeconds": 7, "enabled": true}""".formatted(url()));
        assertThat((Boolean) admin.get("/api/v1/admin/ai").json("$.apiKeySet")).isTrue();
        assertThat(test(url(), null, 5).json("$.state").toString()).isEqualTo("NOT_READY");
        assertThat(authorizations).last().isEqualTo("GET /ai/v1/status Bearer " + KEY);
    }

    @Test
    void invalidSettingsAreRefused() {
        var incomplete = admin.put("/api/v1/admin/ai", """
                {"url": "", "apiKey": null, "timeoutSeconds": 5, "enabled": true}""");
        assertThat(incomplete.status()).isEqualTo(400);
        assertThat((String) incomplete.json("$.code")).isEqualTo("ai-server.incomplete");
        for (String bad : List.of("ftp://host", "http://user:pw@host", "not a url", "http://host?x=1")) {
            var response = admin.put("/api/v1/admin/ai", """
                    {"url": "%s", "apiKey": "k", "timeoutSeconds": 5, "enabled": false}""".formatted(bad));
            assertThat((String) response.json("$.code")).as(bad).isEqualTo("ai-server.url-invalid");
        }
        var timeout = admin.put("/api/v1/admin/ai", """
                {"url": "http://host", "apiKey": "k", "timeoutSeconds": 0, "enabled": false}""");
        assertThat((String) timeout.json("$.code")).isEqualTo("ai-server.timeout-range");
        var noKey = test(url(), null, 5);
        assertThat((String) noKey.json("$.code")).isEqualTo("ai-server.api-key-required");
    }

    @Test
    void onlyAdministrators() {
        createUser(admin, "jan", "jan-password-1234");
        ApiClient jan = loginAs("jan", "jan-password-1234");
        assertThat(jan.get("/api/v1/admin/ai").status()).isEqualTo(403);
        assertThat(jan.post("/api/v1/admin/ai/test", """
                {"url": "%s", "apiKey": "x"}""".formatted(url())).status()).isEqualTo(403);
        assertThat(authorizations).isEmpty();
    }

    @Test
    void aConnectedServerThatIsNotReadyShowsItsDetails() {
        var result = test(url(), KEY, 5);
        assertThat(result.status()).as(result.toString()).isEqualTo(200);
        assertThat((String) result.json("$.state")).isEqualTo("NOT_READY");
        assertThat((String) result.json("$.code")).isEqualTo("ai.database.unconfigured");
        assertThat((String) result.json("$.status.details.hardware.gpus[0].name")).isEqualTo("NVIDIA GeForce RTX 3060");
        assertThat(((Number) result.json("$.responseTimeMs")).longValue()).isGreaterThanOrEqualTo(0);

        body.set(NOT_READY.replace("\"ready\": false", "\"ready\": true").replace("\"ai.database.unconfigured\"", "null"));
        assertThat((String) test(url(), KEY, 5).json("$.state")).isEqualTo("CONNECTED");
    }

    @Test
    void failuresSayWhy() throws IOException {
        code.set(401);
        body.set("{\"code\": \"ai.unauthorized\"}");
        assertThat((String) test(url(), "wrong", 5).json("$.code")).isEqualTo("ai-server.test.api-key");

        code.set(200);
        body.set("<html>Hello</html>");
        var notAi = test(url(), KEY, 5);
        assertThat((String) notAi.json("$.code")).isEqualTo("ai-server.test.not-ai-server");
        assertThat(notAi.toString()).doesNotContain("Hello");

        body.set("{\"apiVersion\": 2, \"ready\": true}");
        assertThat((String) test(url(), KEY, 5).json("$.code")).isEqualTo("ai-server.test.version");

        code.set(500);
        var status = test(url(), KEY, 5);
        assertThat((String) status.json("$.code")).isEqualTo("ai-server.test.http-status");
        assertThat((String) status.json("$.detail")).isEqualTo("500");

        int closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = socket.getLocalPort();
        }
        assertThat((String) test("http://127.0.0.1:" + closed, KEY, 5).json("$.code")).isEqualTo("ai-server.test.refused");
        assertThat((String) test("http://no-such-host.invalid:8090", KEY, 5).json("$.code"))
                .isEqualTo("ai-server.test.unknown-host");

        code.set(200);
        body.set(NOT_READY);
        delayMillis.set(2500);
        var slow = test(url(), KEY, 1);
        assertThat((String) slow.json("$.state")).isEqualTo("FAILED");
        assertThat((String) slow.json("$.code")).isEqualTo("ai-server.test.timeout");
    }
}
