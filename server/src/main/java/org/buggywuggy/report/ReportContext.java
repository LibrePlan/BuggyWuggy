/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Currency;
import java.util.Locale;
import org.buggywuggy.license.LicenseService.SupportStatus;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.timetracking.TimeSpent;
import org.springframework.context.MessageSource;

/**
 * Everything a report needs to know about who makes it: the user, the language, the time zone,
 * when, the branding and the paper. Texts come from {@code report.*} in the server messages.
 */
public record ReportContext(BuggyWuggyPrincipal user, String userName, Locale locale, ZoneId zone, Instant now,
        ReportBranding.Branding branding, ReportFrame.Paper paper, String baseUrl, MessageSource messages,
        SupportStatus support) {

    public String t(String key, Object... args) {
        return messages.getMessage(key, args, key, locale);
    }

    public String date(LocalDate date) {
        return date == null ? "" : date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale));
    }

    public String date(Instant instant) {
        return instant == null ? "" : date(instant.atZone(zone).toLocalDate());
    }

    public String dateTime(Instant instant) {
        return instant == null ? "" : instant.atZone(zone).format(
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale));
    }

    public String time(Instant instant) {
        return instant == null ? "" : instant.atZone(zone).format(
                DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale));
    }

    /** Today in the user's time zone, for file names. */
    public LocalDate today() {
        return now.atZone(zone).toLocalDate();
    }

    /** Time as entered in BuggyWuggy: {@code 1d 2h 30m}. */
    public String minutes(long minutes) {
        return minutes == 0 ? "0" : TimeSpent.format((int) Math.min(Integer.MAX_VALUE, minutes));
    }

    /** Hours with two decimals in the user's language, e.g. {@code 12,50}. */
    public String hours(long minutes) {
        NumberFormat format = NumberFormat.getNumberInstance(locale);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format.format(minutes / 60.0);
    }

    public String money(BigDecimal amount, String currency) {
        if (amount == null) {
            return "";
        }
        NumberFormat format = NumberFormat.getCurrencyInstance(locale);
        try {
            format.setCurrency(Currency.getInstance(currency));
        } catch (IllegalArgumentException | NullPointerException e) {
            format = NumberFormat.getNumberInstance(locale);
            format.setMinimumFractionDigits(2);
            format.setMaximumFractionDigits(2);
            return format.format(amount) + (currency == null ? "" : " " + currency);
        }
        return format.format(amount);
    }

    /** The frame of a report about {@code context} (e.g. the project), made by this user now. */
    public ReportFrame frame(String context) {
        return new ReportFrame(paper, locale, branding.organisation(), branding.logo(), context,
                t("report.made", dateTime(now), userName), t("report.page"),
                t(support == SupportStatus.ACTIVE ? "report.support.donor" : "report.support.none"));
    }
}
