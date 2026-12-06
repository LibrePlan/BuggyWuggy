/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.buggywuggy.license.LicenseService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Makes the {@link ReportContext} of a request and turns a {@link ReportDocument} into the file
 * the browser downloads.
 */
@Component
public class ReportRenderer {

    /** PDF or ODT. */
    public enum ReportFormat {
        PDF("application/pdf", ".pdf"), ODT(OdtWriter.MEDIA_TYPE, ".odt");

        private final String mediaType;
        private final String extension;

        ReportFormat(String mediaType, String extension) {
            this.mediaType = mediaType;
            this.extension = extension;
        }

        public String mediaType() {
            return mediaType;
        }

        public String extension() {
            return extension;
        }
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final ReportBranding branding;
    private final MessageSource messages;
    private final String baseUrl;
    private final LicenseService licenses;

    public ReportRenderer(NamedParameterJdbcTemplate jdbc, ReportBranding branding, MessageSource messages,
            LicenseService licenses, @Value("${buggywuggy.base-url}") String baseUrl) {
        this.jdbc = jdbc;
        this.licenses = licenses;
        this.branding = branding;
        this.messages = messages;
        this.baseUrl = baseUrl;
    }

    /** The context of the current request's user. */
    public ReportContext context(BuggyWuggyPrincipal user) {
        Map<String, Object> row = jdbc.queryForMap("select display_name, time_zone from user_account where id = :id",
                Map.of("id", user.id()));
        ZoneId zone = ZoneId.systemDefault();
        Object timeZone = row.get("time_zone");
        if (timeZone instanceof String name && !name.isBlank()) {
            try {
                zone = ZoneId.of(name);
            } catch (DateTimeException e) {
                // keep the server's zone
            }
        }
        ReportBranding.Branding brand = branding.branding();
        return new ReportContext(user, (String) row.get("display_name"), LocaleContextHolder.getLocale(), zone,
                Instant.now(), brand, brand.paperFor(browserCountry()), baseUrl, messages, licenses.supportStatus());
    }

    /** The country of the first language the browser asks for, e.g. US for en-US; null when none. */
    private static String browserCountry() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        String header = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
        if (header == null || header.isBlank()) {
            return null;
        }
        try {
            List<Locale.LanguageRange> ranges = Locale.LanguageRange.parse(header);
            return ranges.isEmpty() ? null : Locale.forLanguageTag(ranges.getFirst().getRange()).getCountry();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public byte[] bytes(ReportDocument document, ReportContext context, String frameContext, ReportFormat format,
            boolean pdfa) {
        ReportFrame frame = context.frame(frameContext);
        return switch (format) {
            case PDF -> PdfWriter.write(document, frame, pdfa);
            case ODT -> OdtWriter.write(document, frame);
        };
    }

    public ResponseEntity<byte[]> response(ReportDocument document, ReportContext context, String frameContext,
            ReportFormat format, boolean pdfa) {
        byte[] body = bytes(document, context, frameContext, format, pdfa);
        String name = (document.fileName() == null ? "report" : document.fileName()) + format.extension();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(format.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }

    /** A safe part of a file name: letters, digits, dash and underscore. */
    public static String filePart(String text) {
        String safe = text == null ? "" : text.replaceAll("[^\\p{L}\\p{N}_-]+", "-").replaceAll("^-+|-+$", "");
        return safe.length() > 60 ? safe.substring(0, 60) : safe;
    }
}
