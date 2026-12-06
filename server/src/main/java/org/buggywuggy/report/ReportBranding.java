/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import static org.buggywuggy.common.ApiException.badRequest;

import jakarta.validation.constraints.Size;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.report.ReportFrame.Paper;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What is on every page of every report: the organisation name and logo, and the paper size
 * (Administration → Reports, docs/plan-reports.md).
 */
@Service
@Transactional
public class ReportBranding {

    /** At most 512 KB, PNG or JPEG. */
    public static final int MAX_LOGO_BYTES = 512 * 1024;

    public enum PaperSetting { AUTO, A4, LETTER }

    /**
     * {@code logo}: whether reports have a logo; {@code logoDefault}: the BuggyWuggy logo of the
     * server, not an uploaded one.
     */
    public record BrandingResponse(@ApiNullable String organisation, boolean logo, boolean logoDefault,
            @ApiNullable Integer logoWidth, @ApiNullable Integer logoHeight, PaperSetting paper,
            @ApiNullable Instant updatedAt) {
    }

    public record UpdateBrandingRequest(@ApiNullable @Size(max = 200) String organisation,
            @ApiNullable PaperSetting paper) {
    }

    /** The branding for a report: the logo as an image, or null. */
    public record Branding(String organisation, ReportDocument.Image logo, PaperSetting paper) {

        /** The paper for a request whose browser asks for {@code country} first (may be null). */
        public Paper paperFor(String country) {
            return switch (paper) {
                case A4 -> Paper.A4;
                case LETTER -> Paper.LETTER;
                case AUTO -> "US".equalsIgnoreCase(country) || "CA".equalsIgnoreCase(country) ? Paper.LETTER : Paper.A4;
            };
        }
    }

    /** The BuggyWuggy logo that a new installation starts with. */
    static final ReportDocument.Image DEFAULT_LOGO = loadDefaultLogo();

    private static ReportDocument.Image loadDefaultLogo() {
        try (InputStream in = ReportBranding.class.getResourceAsStream("/report/default-logo.png")) {
            if (in == null) {
                throw new IllegalStateException("report/default-logo.png is missing");
            }
            byte[] data = in.readAllBytes();
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            return new ReportDocument.Image(data, "image/png", image.getWidth(), image.getHeight(), "logo");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private final NamedParameterJdbcTemplate jdbc;

    public ReportBranding(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public BrandingResponse get() {
        return jdbc.queryForObject("""
                select organisation, logo is not null as has_logo, logo_default, logo_width, logo_height, paper, updated_at
                from report_branding where id = 1""", Map.of(), (rs, n) -> {
                    Timestamp updated = rs.getTimestamp("updated_at");
                    boolean byDefault = rs.getBoolean("logo_default");
                    return new BrandingResponse(rs.getString("organisation"), byDefault || rs.getBoolean("has_logo"),
                            byDefault, byDefault ? Integer.valueOf(DEFAULT_LOGO.width()) : (Integer) rs.getObject("logo_width"),
                            byDefault ? Integer.valueOf(DEFAULT_LOGO.height()) : (Integer) rs.getObject("logo_height"),
                            PaperSetting.valueOf(rs.getString("paper")), updated == null ? null : updated.toInstant());
                });
    }

    @Transactional(readOnly = true)
    public Branding branding() {
        return jdbc.queryForObject("select organisation, logo, logo_default, logo_type, logo_width, logo_height, paper"
                + " from report_branding where id = 1", Map.of(), (rs, n) -> {
                    byte[] logo = rs.getBytes("logo");
                    return new Branding(rs.getString("organisation"),
                            rs.getBoolean("logo_default") ? DEFAULT_LOGO : logo == null ? null : new ReportDocument.Image(logo, rs.getString("logo_type"),
                                    rs.getInt("logo_width"), rs.getInt("logo_height"), "logo"),
                            PaperSetting.valueOf(rs.getString("paper")));
                });
    }

    public BrandingResponse update(BuggyWuggyPrincipal user, UpdateBrandingRequest request) {
        MapSqlParameterSource params = new MapSqlParameterSource("user", user.id()).addValue("now", Timestamp.from(Instant.now()));
        if (request.organisation() != null) {
            String name = request.organisation().strip();
            jdbc.update("update report_branding set organisation = :name where id = 1",
                    params.addValue("name", name.isEmpty() ? null : name));
        }
        if (request.paper() != null) {
            jdbc.update("update report_branding set paper = :paper where id = 1",
                    params.addValue("paper", request.paper().name()));
        }
        jdbc.update("update report_branding set updated_by = :user, updated_at = :now where id = 1", params);
        return get();
    }

    public BrandingResponse setLogo(BuggyWuggyPrincipal user, byte[] data) {
        if (data == null || data.length == 0) {
            throw badRequest("report.logo-empty");
        }
        if (data.length > MAX_LOGO_BYTES) {
            throw badRequest("report.logo-too-large", MAX_LOGO_BYTES / 1024);
        }
        String type = typeOf(data).orElseThrow(() -> badRequest("report.logo-type"));
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(data));
        } catch (IOException | RuntimeException e) {
            image = null;
        }
        if (image == null) {
            throw badRequest("report.logo-type");
        }
        jdbc.update("""
                update report_branding set logo = :logo, logo_type = :type, logo_width = :width, logo_height = :height,
                    logo_default = false, updated_by = :user, updated_at = :now
                where id = 1""", new MapSqlParameterSource("logo", data).addValue("type", type)
                .addValue("width", image.getWidth()).addValue("height", image.getHeight()).addValue("user", user.id())
                .addValue("now", Timestamp.from(Instant.now())));
        return get();
    }

    /** No logo at all on reports. */
    public BrandingResponse removeLogo(BuggyWuggyPrincipal user) {
        return clearLogo(user, false);
    }

    /** Back to the BuggyWuggy logo of the server; an uploaded logo is deleted. */
    public BrandingResponse defaultLogo(BuggyWuggyPrincipal user) {
        return clearLogo(user, true);
    }

    private BrandingResponse clearLogo(BuggyWuggyPrincipal user, boolean byDefault) {
        jdbc.update("""
                update report_branding set logo = null, logo_type = null, logo_width = null, logo_height = null,
                    logo_default = :byDefault, updated_by = :user, updated_at = :now
                where id = 1""", new MapSqlParameterSource("user", user.id()).addValue("byDefault", byDefault)
                .addValue("now", Timestamp.from(Instant.now())));
        return get();
    }

    /** PNG or JPEG by its first bytes; not by what the browser says. */
    static Optional<String> typeOf(byte[] data) {
        if (data.length > 8 && (data[0] & 0xff) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
            return Optional.of("image/png");
        }
        if (data.length > 3 && (data[0] & 0xff) == 0xff && (data[1] & 0xff) == 0xd8 && (data[2] & 0xff) == 0xff) {
            return Optional.of("image/jpeg");
        }
        return Optional.empty();
    }
}
