/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.license;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.buggywuggy.common.BuildVersionController;
import org.buggywuggy.license.LicenseService.CodeOutcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Fetches the donation codes of started donations from the donation site
 * ({@code <site>/codes/<reference>}, a plain text file the donation desk of the project puts
 * there once the donation is paid; 404 until then). BuggyWuggy contacts the site only for
 * donations an administrator started, and only while it waits for their code:
 * <ul>
 * <li>for {@link LicenseService#FETCH_WINDOW} after the start or the return from Open Collective:
 * every {@link #SOON} in the first hours after the return, then once a day;
 * <li>for a renewal, from a month before the code ends until two weeks after: once a day.
 * </ul>
 * Every attempt is logged with its reference, URL, status and outcome, and its outcome is kept
 * on the request for the Donation page.
 */
@Component
public class DonationSite {

    /** How often to look in the first hours after the return: the desk signs within minutes. */
    static final Duration SOON = Duration.ofMinutes(10);
    static final Duration FIRST_HOURS = Duration.ofHours(3);

    private static final Logger log = LoggerFactory.getLogger(LicenseService.LOG);
    private static final int MAX_CODE_LENGTH = 1000;

    private final NamedParameterJdbcTemplate jdbc;
    private final LicenseService licenses;
    private final DonationProperties donation;
    private final Clock clock;
    private final String userAgent;
    private final HttpClient http;

    public DonationSite(NamedParameterJdbcTemplate jdbc, LicenseService licenses, DonationProperties donation,
            Clock clock, BuildVersionController version) {
        this.jdbc = jdbc;
        this.licenses = licenses;
        this.donation = donation;
        this.clock = clock;
        this.userAgent = "BuggyWuggy/" + version.version().version();
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
    }

    /** Every few minutes: fetches the codes that are due. */
    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT2M")
    public void fetchDue() {
        if (!donation.codeFetch()) {
            return;
        }
        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, ZoneId.systemDefault());
        List<String> due = jdbc.queryForList("""
                select r.reference
                from license_request r
                left join license l on l.challenge = r.challenge
                where r.reference is not null
                  and (r.fetch_until > :now
                       or l.valid_until between :renewFrom and :renewUntil)
                  and (r.last_fetch_at is null
                       or (r.returned_at > :firstHours and r.last_fetch_at < :soon)
                       or r.last_fetch_at < :daily)
                order by r.created_at""",
                new MapSqlParameterSource().addValue("now", Timestamp.from(now))
                        .addValue("renewFrom", today.minusDays(14)).addValue("renewUntil", today.plusMonths(1))
                        .addValue("firstHours", Timestamp.from(now.minus(FIRST_HOURS)))
                        .addValue("soon", Timestamp.from(now.minus(SOON).plusSeconds(30)))
                        .addValue("daily", Timestamp.from(now.minus(Duration.ofDays(1)).plusSeconds(30))),
                String.class);
        due.forEach(this::fetch);
    }

    /** Fetches the codes of every donation that waits for one, now (the button "Check now"). */
    public void fetchWaiting() {
        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, ZoneId.systemDefault());
        jdbc.queryForList("""
                select r.reference
                from license_request r
                left join license l on l.challenge = r.challenge
                where r.reference is not null
                  and (r.fetch_until > :now or l.valid_until between :renewFrom and :renewUntil)""",
                new MapSqlParameterSource().addValue("now", Timestamp.from(now))
                        .addValue("renewFrom", today.minusDays(14)).addValue("renewUntil", today.plusMonths(1)),
                String.class).forEach(this::fetch);
    }

    /** Fetches the code of one reference and stores it when it is this installation's own. */
    public CodeOutcome fetch(String reference) {
        URI uri = URI.create(donation.site() + "/codes/" + reference);
        long started = System.nanoTime();
        String result;
        CodeOutcome outcome = null;
        try {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                    .header("User-Agent", userAgent).header("Accept", "text/plain").GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            long ms = (System.nanoTime() - started) / 1_000_000;
            String body = response.body() == null ? "" : response.body().strip();
            if (response.statusCode() == 404) {
                result = "404 no code yet";
            } else if (response.statusCode() != 200) {
                result = "HTTP " + response.statusCode();
            } else if (body.isEmpty() || body.length() > MAX_CODE_LENGTH) {
                result = "200 refused: not a code (" + body.length() + " characters)";
            } else {
                outcome = licenses.fetched(reference, body);
                result = "200 " + switch (outcome) {
                    case ACCEPTED -> "accepted";
                    case UNCHANGED -> "already known";
                    case NOT_FOR_US -> "refused: not signed for this installation";
                    case EXPIRED -> "refused: expired";
                };
            }
            log.info("Donation {}: GET {} -> {} in {} ms", reference, uri, result, ms);
            if (log.isDebugEnabled() && response.statusCode() == 200) {
                log.debug("Donation {}: body of {}: {}", reference, uri, body);
            }
        } catch (IOException | IllegalArgumentException e) {
            result = "error: " + e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " " + e.getMessage());
            log.warn("Donation {}: GET {} failed: {}", reference, uri, result);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            result = "interrupted";
        }
        jdbc.update("""
                update license_request set last_fetch_at = :at, last_fetch_result = :result
                where reference = :reference""",
                Map.of("at", Timestamp.from(clock.instant()), "result", result, "reference", reference));
        return outcome;
    }
}
