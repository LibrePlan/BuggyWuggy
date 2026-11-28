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
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSession;
import org.buggywuggy.ai.AiServerSettings.Connection;
import org.buggywuggy.ai.AiTls.CertificateInfo;
import org.buggywuggy.ai.AiTls.Handshake;
import org.buggywuggy.ai.AiTls.TrustedBy;
import org.buggywuggy.common.ApiNullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Talks to the AI server, always over HTTPS. The browser never does: only this server knows the URL
 * and the API key. Here the status (GET /ai/v1/status), for the connection test of the
 * administration; {@link #http} makes the connection for every call.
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
            @ApiNullable Map<String, Object> status, @ApiNullable TlsResult tls) {
    }

    /**
     * The encryption as BuggyWuggy found it itself. {@code protocol}: such as TLSv1.3, when the
     * connection was made; {@code trustedBy}: null when the certificate was not trusted (then
     * {@code certificate} is the one to check and, if it is the right one, to trust).
     */
    public record TlsResult(@ApiNullable String protocol, @ApiNullable TrustedBy trustedBy,
            @ApiNullable CertificateInfo certificate) {
    }

    private final JsonMapper json;

    public AiServerClient(JsonMapper json) {
        this.json = json;
    }

    /**
     * The HTTP client for one call: HTTPS with the trust of {@link AiTls}, HTTP/1.1 (uvicorn speaks
     * no HTTP/2), no redirects.
     */
    public static HttpClient http(Connection connection, Handshake handshake) {
        List<X509Certificate> pasted = connection.certificate() == null ? List.of() : AiTls.parse(connection.certificate());
        return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(connection.timeoutSeconds()))
                .followRedirects(HttpClient.Redirect.NEVER)
                .sslContext(AiTls.context(pasted, handshake))
                .build();
    }

    public AiServerTestResult test(Connection connection) {
        long start = System.nanoTime();
        if (!connection.https()) {
            return failed("ai-server.test.not-https", null, start);
        }
        Handshake handshake = new Handshake();
        HttpClient http = http(connection, handshake);
        HttpRequest request = HttpRequest.newBuilder(connection.url().resolve(connection.url().getPath() + "/ai/v1/status"))
                .timeout(Duration.ofSeconds(connection.timeoutSeconds()))
                .header("Authorization", "Bearer " + connection.apiKey())
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            // The HTTP client reports an unknown name as a refused connection: look it up first.
            java.net.InetAddress.getAllByName(connection.url().getHost());
        } catch (UnknownHostException e) {
            return failed("ai-server.test.unknown-host", connection.url().getHost(), start);
        }
        try (http) {
            HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            long millis = (System.nanoTime() - start) / 1_000_000;
            AiServerTestResult result = interpret(response.statusCode(), response.body(), millis);
            TlsResult tls = new TlsResult(response.sslSession().map(SSLSession::getProtocol).orElse(null),
                    handshake.trustedBy(), certificate(handshake));
            return new AiServerTestResult(result.state(), result.code(), result.detail(), result.responseTimeMs(),
                    result.status(), tls);
        } catch (HttpConnectTimeoutException e) {
            return failed("ai-server.test.connect-timeout", null, start);
        } catch (HttpTimeoutException e) {
            return failed("ai-server.test.timeout", null, start);
        } catch (ConnectException e) {
            return failed("ai-server.test.refused", null, start);
        } catch (IOException e) {
            if (tlsProblem(e)) {
                return tlsFailed(e, handshake, start);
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
            return new AiServerTestResult(State.FAILED, "ai-server.test.api-key", null, millis, null, null);
        }
        if (statusCode != 200) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.http-status", Integer.toString(statusCode), millis, null, null);
        }
        Map<String, Object> status;
        try {
            if (body.length > MAX_BODY) {
                throw new IllegalArgumentException("too large");
            }
            status = json.readValue(body, new TypeReference<Map<String, Object>>() { });
        } catch (JacksonException | IllegalArgumentException e) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.not-ai-server", null, millis, null, null);
        }
        if (!(status.get("apiVersion") instanceof Number version) || !(status.get("ready") instanceof Boolean ready)) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.not-ai-server", null, millis, null, null);
        }
        if (version.intValue() != API_VERSION) {
            return new AiServerTestResult(State.FAILED, "ai-server.test.version", version.toString(), millis, status, null);
        }
        if (!ready) {
            Object reason = status.get("reason");
            return new AiServerTestResult(State.NOT_READY, reason instanceof String r ? r : null, null, millis, status, null);
        }
        return new AiServerTestResult(State.CONNECTED, null, null, millis, status, null);
    }

    private static boolean tlsProblem(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SSLException || t instanceof java.security.cert.CertificateException) {
                return true;
            }
        }
        return false;
    }

    /** Why TLS failed, said plainly, with the server's certificate when there was one. */
    private static AiServerTestResult tlsFailed(IOException e, Handshake handshake, long start) {
        String code = "ai-server.test.tls";
        String detail = e.getMessage();
        for (Throwable t = e; t != null; t = t.getCause()) {
            String m = String.valueOf(t.getMessage()).toLowerCase(Locale.ROOT);
            if (t instanceof CertificateExpiredException || t instanceof CertificateNotYetValidException
                    || m.contains("validity check failed") || m.contains("certificate expired")) {
                code = "ai-server.test.cert-expired";
                break;
            }
            if (m.contains("subject alternative") || m.contains("no name matching")) {
                code = "ai-server.test.cert-name";
                detail = t.getMessage();
                break;
            }
            if (t instanceof AiTls.NotTrusted) {
                code = "ai-server.test.cert-untrusted";
                detail = t.getMessage();
            }
            if (m.contains("unsupported or unrecognized ssl message") || m.contains("plaintext connection")) {
                code = "ai-server.test.not-tls";
                break;
            }
        }
        log.info("AI server TLS test failed ({}): {}", code, e.toString());
        CertificateInfo certificate = certificate(handshake);
        return new AiServerTestResult(State.FAILED, code, detail, (System.nanoTime() - start) / 1_000_000, null,
                certificate == null ? null : new TlsResult(null, null, certificate));
    }

    private static CertificateInfo certificate(Handshake handshake) {
        X509Certificate cert = handshake.certificate();
        return cert == null ? null : AiTls.info(cert);
    }

    private static AiServerTestResult failed(String code, String detail, long start) {
        return new AiServerTestResult(State.FAILED, code, detail, (System.nanoTime() - start) / 1_000_000, null, null);
    }
}
