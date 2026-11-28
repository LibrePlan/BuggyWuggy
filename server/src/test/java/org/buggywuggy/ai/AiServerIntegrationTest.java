/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsServer;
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

/** Administration → AI server: settings and the connection test, against a fake AI server over HTTPS. */
class AiServerIntegrationTest extends IntegrationTest {

    private static final String KEY = "bwai_test-api-key";
    private static final String NOT_READY = """
            {"apiVersion": 1, "product": "BuggyWuggy AI Server", "serverVersion": "1.0.0", "ready": false,
             "reason": "ai.database.unconfigured", "index": {"issues": 0, "state": "EMPTY"},
             "details": {"hardware": {"host": "morvan", "gpus": [{"name": "NVIDIA GeForce RTX 3060",
             "memoryTotalMb": 12288, "memoryUsedMb": 2150, "driver": "590.48.01", "cuda": "13.1"}]}}}""";

    private static final String PEM = TestCertificates.of(TestCertificates.LOCAL).pem();

    private HttpsServer fake;
    private final AtomicInteger code = new AtomicInteger(200);
    private final AtomicReference<String> body = new AtomicReference<>(NOT_READY);
    private final AtomicInteger delayMillis = new AtomicInteger();
    private final List<String> authorizations = new CopyOnWriteArrayList<>();
    private ApiClient admin;

    @BeforeEach
    void start() throws IOException {
        fake = TestCertificates.server(TestCertificates.LOCAL);
        serve(fake);
        fake.start();
        jdbc.update("delete from application_setting where key like 'ai-server.%'");
        admin = setupAndLoginAdmin();
    }

    private void serve(HttpServer server) {
        server.createContext("/", exchange -> {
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
    }

    @AfterEach
    void stop() {
        fake.stop(0);
    }

    private String url() {
        return "https://127.0.0.1:" + fake.getAddress().getPort();
    }

    private static String quoted(String text) {
        return text == null ? "null" : "\"" + text.replace("\n", "\\n") + "\"";
    }

    private ApiClient.Response test(String url, String apiKey, int timeout) {
        return test(url, apiKey, timeout, PEM);
    }

    private ApiClient.Response test(String url, String apiKey, int timeout, String certificate) {
        return admin.post("/api/v1/admin/ai/test", """
                {"url": "%s", "apiKey": %s, "timeoutSeconds": %d, "certificate": %s}"""
                .formatted(url, quoted(apiKey), timeout, quoted(certificate)));
    }

    @Test
    void settingsKeepTheApiKeySecret() {
        var empty = admin.get("/api/v1/admin/ai");
        assertThat((Boolean) empty.json("$.apiKeySet")).isFalse();
        assertThat((Boolean) empty.json("$.enabled")).isFalse();

        var saved = admin.put("/api/v1/admin/ai", """
                {"url": "%s/", "apiKey": "%s", "timeoutSeconds": 5, "enabled": true, "certificate": %s}"""
                .formatted(url(), KEY, quoted(PEM)));
        assertThat(saved.status()).as(saved.toString()).isEqualTo(200);
        assertThat((String) saved.json("$.url")).isEqualTo(url() + "/");
        assertThat((Boolean) saved.json("$.apiKeySet")).isTrue();
        assertThat((String) saved.json("$.certificate")).isEqualTo(PEM);
        assertThat(saved.toString()).doesNotContain(KEY);
        // Stored encrypted.
        assertThat(jdbc.queryForObject("select value #>> '{}' from application_setting where key = 'ai-server.api-key'",
                String.class)).doesNotContain(KEY).isNotBlank();

        // Saving without a key keeps the stored one.
        admin.put("/api/v1/admin/ai", """
                {"url": "%s", "apiKey": null, "timeoutSeconds": 7, "enabled": true, "certificate": %s}"""
                .formatted(url(), quoted(PEM)));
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
        for (String bad : List.of("ftp://host", "https://user:pw@host", "not a url", "https://host?x=1")) {
            var response = admin.put("/api/v1/admin/ai", """
                    {"url": "%s", "apiKey": "k", "timeoutSeconds": 5, "enabled": false}""".formatted(bad));
            assertThat((String) response.json("$.code")).as(bad).isEqualTo("ai-server.url-invalid");
        }
        var plain = admin.put("/api/v1/admin/ai", """
                {"url": "http://host:8090", "apiKey": "k", "timeoutSeconds": 5, "enabled": false}""");
        assertThat((String) plain.json("$.code")).isEqualTo("ai-server.url-https");
        assertThat((String) test("http://127.0.0.1:8090", KEY, 5).json("$.code")).isEqualTo("ai-server.url-https");
        var notPem = admin.put("/api/v1/admin/ai", """
                {"url": "https://host", "apiKey": "k", "timeoutSeconds": 5, "enabled": false, "certificate": "hello"}""");
        assertThat((String) notPem.json("$.code")).isEqualTo("ai-server.certificate-invalid");
        var timeout = admin.put("/api/v1/admin/ai", """
                {"url": "https://host", "apiKey": "k", "timeoutSeconds": 0, "enabled": false}""");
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
    void theConnectionIsEncryptedAndSaysHowItIsTrusted() {
        var result = test(url(), KEY, 5);
        assertThat((String) result.json("$.state")).as(result.toString()).isEqualTo("NOT_READY");
        assertThat((String) result.json("$.tls.protocol")).startsWith("TLSv1.");
        assertThat((String) result.json("$.tls.trustedBy")).isEqualTo("CERTIFICATE");
        assertThat((Boolean) result.json("$.tls.certificate.selfSigned")).isTrue();
        assertThat((String) result.json("$.tls.certificate.sha256"))
                .isEqualTo(AiTls.sha256(TestCertificates.of(TestCertificates.LOCAL).certificate()));
    }

    @Test
    void anUntrustedCertificateIsShownSoItCanBeTrusted() {
        var result = test(url(), KEY, 5, null);
        assertThat((String) result.json("$.state")).isEqualTo("FAILED");
        assertThat((String) result.json("$.code")).isEqualTo("ai-server.test.cert-untrusted");
        assertThat((Object) result.json("$.tls.trustedBy")).isNull();
        assertThat((String) result.json("$.tls.certificate.pem")).isEqualTo(PEM);
        assertThat((java.util.List<?>) result.json("$.tls.certificate.names")).asList().contains("ai-server", "127.0.0.1");
        assertThat(authorizations).as("the API key is not sent to an untrusted server").isEmpty();
        // Trusting it: pasting exactly that certificate.
        assertThat((String) test(url(), KEY, 5, result.json("$.tls.certificate.pem")).json("$.tls.trustedBy"))
                .isEqualTo("CERTIFICATE");
    }

    @Test
    void aPastedCertificateNeedsNoMatchingNameButMustBeValid() throws IOException {
        for (var kind : List.of(TestCertificates.OTHER_NAME, TestCertificates.EXPIRED)) {
            HttpsServer other = TestCertificates.server(kind);
            serve(other);
            other.start();
            try {
                String otherUrl = "https://127.0.0.1:" + other.getAddress().getPort();
                var result = test(otherUrl, KEY, 5, TestCertificates.of(kind).pem());
                if (kind == TestCertificates.OTHER_NAME) {
                    assertThat((String) result.json("$.tls.trustedBy")).as(result.toString()).isEqualTo("CERTIFICATE");
                } else {
                    assertThat((String) result.json("$.code")).as(result.toString()).isEqualTo("ai-server.test.cert-expired");
                }
                // Another server's certificate pasted: not trusted (an expired one is called expired anyway).
                assertThat((String) test(otherUrl, KEY, 5, PEM).json("$.code")).isEqualTo(
                        kind == TestCertificates.EXPIRED ? "ai-server.test.cert-expired" : "ai-server.test.cert-untrusted");
            } finally {
                other.stop(0);
            }
        }
    }

    @Test
    void aServerWithoutTlsIsRecognised() throws IOException {
        HttpServer plain = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serve(plain);
        plain.start();
        try {
            var result = test("https://127.0.0.1:" + plain.getAddress().getPort(), KEY, 5);
            assertThat((String) result.json("$.code")).as(result.toString()).isEqualTo("ai-server.test.not-tls");
        } finally {
            plain.stop(0);
        }
    }

    @Test
    void aStoredHttpUrlTurnsTheAiOffWithAReason() {
        admin.put("/api/v1/admin/ai", """
                {"url": "%s", "apiKey": "%s", "timeoutSeconds": 5, "enabled": true, "certificate": %s}"""
                .formatted(url(), KEY, quoted(PEM)));
        // As stored before HTTPS was required.
        jdbc.update("update application_setting set value = to_jsonb('http://127.0.0.1:8090'::text) where key = 'ai-server.url'");
        var status = admin.get("/api/v1/ai/status");
        assertThat((Boolean) status.json("$.enabled")).isTrue();
        assertThat((Boolean) status.json("$.available")).isFalse();
        assertThat((String) status.json("$.reason")).isEqualTo("ai-server.test.not-https");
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
        assertThat((String) test("https://127.0.0.1:" + closed, KEY, 5).json("$.code")).isEqualTo("ai-server.test.refused");
        assertThat((String) test("https://no-such-host.invalid:8090", KEY, 5).json("$.code"))
                .isEqualTo("ai-server.test.unknown-host");

        code.set(200);
        body.set(NOT_READY);
        delayMillis.set(2500);
        var slow = test(url(), KEY, 1);
        assertThat((String) slow.json("$.state")).isEqualTo("FAILED");
        assertThat((String) slow.json("$.code")).isEqualTo("ai-server.test.timeout");
    }
}
