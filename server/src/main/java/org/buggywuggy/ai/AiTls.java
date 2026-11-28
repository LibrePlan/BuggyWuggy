/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import static org.buggywuggy.common.ApiException.badRequest;

import java.io.ByteArrayInputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;
import org.buggywuggy.common.ApiNullable;

/**
 * TLS towards the AI server. BuggyWuggy trusts the server's certificate when it is
 * <ul>
 * <li>exactly a certificate the administrator pasted (Administration → AI server), such as the
 * self-signed one the AI server makes: then the host name need not match, the certificate itself is
 * the proof;</li>
 * <li>signed by a CA the administrator pasted, for the host name of the URL;</li>
 * <li>or trusted by Java (the system's CAs), for the host name of the URL.</li>
 * </ul>
 * A {@link Handshake} records which of these it was, and the server's certificate also when it was
 * not trusted, so the administration can show it and offer to trust it.
 */
public final class AiTls {

    public enum TrustedBy { CERTIFICATE, CA, SYSTEM }

    /** What the administration shows of a certificate. {@code pem}: to paste or to trust with one click. */
    public record CertificateInfo(String subject, List<String> names, Instant notBefore, Instant notAfter,
            boolean selfSigned, String sha256, String pem) {
    }

    /** What one connection found: its certificate, and why it was trusted (null: it was not). */
    public static final class Handshake {
        private volatile X509Certificate[] chain;
        private volatile TrustedBy trustedBy;

        public @ApiNullable X509Certificate certificate() {
            X509Certificate[] c = chain;
            return c == null || c.length == 0 ? null : c[0];
        }

        public @ApiNullable TrustedBy trustedBy() {
            return trustedBy;
        }
    }

    private AiTls() {
    }

    /** The certificates in a PEM text (one or more); a 400 when there are none or they are broken. */
    public static List<X509Certificate> parse(String pem) {
        if (pem == null || !pem.contains("-----BEGIN CERTIFICATE-----")) {
            throw badRequest("ai-server.certificate-invalid");
        }
        try {
            Collection<? extends java.security.cert.Certificate> certs = CertificateFactory.getInstance("X.509")
                    .generateCertificates(new ByteArrayInputStream(pem.strip().getBytes(StandardCharsets.US_ASCII)));
            List<X509Certificate> out = new ArrayList<>();
            for (var c : certs) {
                out.add((X509Certificate) c);
            }
            if (out.isEmpty() || out.size() > 10) {
                throw badRequest("ai-server.certificate-invalid");
            }
            return out;
        } catch (CertificateException | ClassCastException e) {
            throw badRequest("ai-server.certificate-invalid");
        }
    }

    /** An SSL context for one connection: trusts as described above and records it in {@code handshake}. */
    public static SSLContext context(List<X509Certificate> pasted, Handshake handshake) {
        try {
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, new TrustManager[] { new Trust(pasted, handshake) }, null);
            return context;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public static CertificateInfo info(X509Certificate cert) {
        List<String> names = new ArrayList<>();
        try {
            if (cert.getSubjectAlternativeNames() != null) {
                for (List<?> san : cert.getSubjectAlternativeNames()) {
                    Object type = san.get(0);
                    if (type instanceof Integer t && (t == 2 || t == 7)) { // DNS name, IP address
                        names.add(san.get(1).toString());
                    }
                }
            }
        } catch (CertificateException e) {
            // no names then
        }
        boolean selfSigned = cert.getSubjectX500Principal().equals(cert.getIssuerX500Principal());
        if (selfSigned) {
            try {
                cert.verify(cert.getPublicKey());
            } catch (GeneralSecurityException e) {
                selfSigned = false;
            }
        }
        return new CertificateInfo(cert.getSubjectX500Principal().getName(), names, cert.getNotBefore().toInstant(),
                cert.getNotAfter().toInstant(), selfSigned, sha256(cert), pem(cert));
    }

    public static String sha256(X509Certificate cert) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
            return HexFormat.ofDelimiter(":").withUpperCase().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String pem(X509Certificate cert) {
        try {
            return "-----BEGIN CERTIFICATE-----\n"
                    + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(cert.getEncoded())
                    + "\n-----END CERTIFICATE-----\n";
        } catch (CertificateEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Thrown (inside the handshake) when no way of trusting applies; the message says why. */
    static final class NotTrusted extends CertificateException {
        NotTrusted(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private static final class Trust extends X509ExtendedTrustManager {
        private final List<X509Certificate> pasted;
        private final Handshake handshake;
        private final X509ExtendedTrustManager system;
        private final X509ExtendedTrustManager pastedCas;

        Trust(List<X509Certificate> pasted, Handshake handshake) throws GeneralSecurityException {
            this.pasted = pasted == null ? List.of() : pasted;
            this.handshake = handshake;
            this.system = manager(null);
            if (this.pasted.isEmpty()) {
                this.pastedCas = null;
            } else {
                KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
                try {
                    store.load(null, null);
                } catch (java.io.IOException e) {
                    throw new GeneralSecurityException(e);
                }
                for (int i = 0; i < this.pasted.size(); i++) {
                    store.setCertificateEntry("pasted-" + i, this.pasted.get(i));
                }
                this.pastedCas = manager(store);
            }
        }

        private static X509ExtendedTrustManager manager(KeyStore store) throws GeneralSecurityException {
            TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            factory.init(store);
            for (TrustManager m : factory.getTrustManagers()) {
                if (m instanceof X509ExtendedTrustManager x) {
                    return x;
                }
            }
            throw new GeneralSecurityException("no X509ExtendedTrustManager");
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            handshake.chain = chain;
            if (chain.length > 0 && isPasted(chain[0])) {
                // Exactly the pasted certificate: only its dates still matter.
                chain[0].checkValidity();
                handshake.trustedBy = TrustedBy.CERTIFICATE;
                return;
            }
            CertificateException first = null;
            if (pastedCas != null) {
                try {
                    pastedCas.checkServerTrusted(chain, authType, engine); // with the host name check
                    handshake.trustedBy = TrustedBy.CA;
                    return;
                } catch (CertificateException e) {
                    first = e;
                }
            }
            try {
                system.checkServerTrusted(chain, authType, engine);
                handshake.trustedBy = TrustedBy.SYSTEM;
            } catch (CertificateException e) {
                // The most telling reason: a wrong name or expiry beats "no path to a trusted CA".
                CertificateException reason = first != null && !isUnknownIssuer(first) ? first : e;
                throw new NotTrusted(reason.getMessage(), reason);
            }
        }

        private boolean isPasted(X509Certificate cert) {
            try {
                byte[] encoded = cert.getEncoded();
                for (X509Certificate p : pasted) {
                    if (Arrays.equals(p.getEncoded(), encoded)) {
                        return true;
                    }
                }
                return false;
            } catch (CertificateEncodingException e) {
                return false;
            }
        }

        private static boolean isUnknownIssuer(CertificateException e) {
            String m = String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT);
            return m.contains("pkix path building failed") || m.contains("unable to find valid certification path");
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            throw new CertificateException("only SSLEngine connections");
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            throw new CertificateException("only SSLEngine connections");
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
            throw new CertificateException("no client certificates");
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
            throw new CertificateException("no client certificates");
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            throw new CertificateException("no client certificates");
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return new X509Certificate[0];
        }
    }
}
