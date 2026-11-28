/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

/**
 * Self-signed certificates for fake AI servers, made with the JDK's keytool (once per kind), and
 * HTTPS servers that use them.
 */
final class TestCertificates {

    /** {@code san}: keytool's SAN list, such as "ip:127.0.0.1"; {@code startDays}: relative start. */
    record Kind(String san, int startDays, int validDays) {
    }

    static final Kind LOCAL = new Kind("dns:ai-server,ip:127.0.0.1", -1, 3650);
    static final Kind OTHER_NAME = new Kind("dns:elsewhere.example", -1, 3650);
    static final Kind EXPIRED = new Kind("ip:127.0.0.1", -60, 30);

    record Made(SSLContext server, X509Certificate certificate, String pem) {
    }

    private static final char[] PASSWORD = "test-password".toCharArray();
    private static final ConcurrentHashMap<Kind, Made> MADE = new ConcurrentHashMap<>();

    private TestCertificates() {
    }

    static Made of(Kind kind) {
        return MADE.computeIfAbsent(kind, TestCertificates::make);
    }

    /** An HTTPS server on 127.0.0.1 with the certificate of {@code kind}; not started. */
    static HttpsServer server(Kind kind) throws IOException {
        HttpsServer server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(of(kind).server()));
        return server;
    }

    private static Made make(Kind kind) {
        try {
            Path dir = Files.createTempDirectory("bw-ai-tls");
            Path store = dir.resolve("server.p12");
            List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                    "-genkeypair", "-alias", "ai", "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=ai-server",
                    "-ext", "SAN=" + kind.san(), "-validity", Integer.toString(kind.validDays()),
                    "-startdate", (kind.startDays() < 0 ? "" : "+") + kind.startDays() + "d",
                    "-keystore", store.toString(), "-storetype", "PKCS12", "-storepass", new String(PASSWORD)));
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes());
            if (!process.waitFor(60, TimeUnit.SECONDS) || process.exitValue() != 0) {
                throw new IllegalStateException("keytool failed: " + output);
            }
            KeyStore keys = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(store)) {
                keys.load(in, PASSWORD);
            }
            KeyManagerFactory factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            factory.init(keys, PASSWORD);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(factory.getKeyManagers(), null, null);
            X509Certificate certificate = (X509Certificate) keys.getCertificate("ai");
            return new Made(context, certificate, AiTls.pem(certificate));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
