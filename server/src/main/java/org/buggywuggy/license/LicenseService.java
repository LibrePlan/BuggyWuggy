/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.license;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.notFound;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.language.LanguageService;
import org.buggywuggy.license.LicensePricing.Quote;
import org.buggywuggy.mail.HtmlMail;
import org.buggywuggy.mail.MailOutbox;
import org.buggywuggy.mail.MailTransport;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

/**
 * Annual donations that support the project (called licenses in the code and the database),
 * through Open Collective (docs/installation.md, "Donation"). An administrator starts a donation:
 * BuggyWuggy stores a new secret challenge with its public reference ({@link LicenseCode#reference})
 * and sends the browser to the donation site, which passes on to Open Collective with the
 * reference as a tag. The signed answer (a donation code, see {@link LicenseCode}) is fetched from
 * the donation site ({@link DonationSite}) or entered by hand; it is valid until the date in the
 * code, and while one is valid, the login page shows the installation as an active supporter.
 * Two weeks before it ends without a new code, the administrators are told so.
 *
 * <p>Everything about one donation is logged by {@value #LOG} with its reference, so that one
 * search in the log tells the whole story.
 */
@Service
@Transactional
public class LicenseService {

    /** Where to mail the reference when the code does not arrive by itself (the manual route). */
    public static final String DONATION_ADDRESS = "sales@buggywuggy.org";

    /** The logger of the donation flow: INFO every step, DEBUG also the debug pages of the site. */
    public static final String LOG = "org.buggywuggy.license.donation";

    /** How long BuggyWuggy keeps fetching the code of a donation that was started. */
    static final Duration FETCH_WINDOW = Duration.ofDays(30);

    private static final Logger log = LoggerFactory.getLogger(LOG);

    /** Whether this installation supports the project, as the login page shows it. */
    public enum SupportStatus {
        /** No donation code was ever entered. */
        NONE,
        /** A donation code is valid today. */
        ACTIVE,
        /** Donation codes were entered, but all have expired. */
        EXPIRED
    }

    /**
     * A donation that was started, newest first. {@code reference} is null for a quotation
     * request of before Open Collective; then {@code challenge} identifies it (it was mailed).
     * {@code lastFetchResult}: what the last attempt to fetch the code gave.
     */
    public record DonationRequestSummary(@ApiNullable String reference, @ApiNullable String challenge,
            Instant createdAt, @ApiNullable String companyName, int users, @ApiNullable String donationCurrency,
            @ApiNullable BigDecimal donationAmount, @ApiNullable Instant returnedAt, @ApiNullable Instant lastFetchAt,
            @ApiNullable String lastFetchResult, boolean fetching, @ApiNullable String startUrl) {
    }

    /**
     * {@code validUntil}: the last day of the current donation (null without one);
     * {@code companyName}: as given with that donation. {@code userCount}: active accounts, the
     * default number of users. {@code codeFetch}: whether BuggyWuggy fetches codes from
     * {@code donationSite} itself.
     */
    public record LicenseStatus(boolean licensed, @ApiNullable LocalDate validUntil, @ApiNullable String companyName,
            int userCount, boolean mailConfigured, String donationAddress, String donationSite, boolean codeFetch,
            List<DonationRequestSummary> requests) {
    }

    /** Company, contact, e-mail and phone are optional: a donation may be anonymous. */
    public record DonationRequest(
            @NotBlank @Size(max = 2) String country,
            @NotNull @Min(1) @Max(1_000_000) Integer users,
            @ApiNullable @Size(max = 200) String companyName,
            @ApiNullable @Size(max = 200) String contactName,
            @ApiNullable @Email @Size(max = 254) String contactEmail,
            @ApiNullable @Size(max = 50) String contactPhone) {
    }

    /** {@code startUrl}: where the browser goes to donate (the donation site, then Open Collective). */
    public record DonationStart(String reference, String startUrl, Quote quote) {
    }

    /** The return from Open Collective: the reference and the query string as the browser got it. */
    public record DonationReturn(@NotBlank @Size(max = 40) String reference, @ApiNullable @Size(max = 8000) String query) {
    }

    public record ActivateRequest(@NotBlank @Size(max = 200) String code) {
    }

    /**
     * The donation that is valid today, as proof in a feedback mail: the challenge and the
     * signed donation code (verifiable with the public key), and who donated (may be null).
     */
    public record Donor(String challenge, String code, LocalDate validUntil, @ApiNullable String companyName) {
    }

    /** What happened to a code: stored (new or longer valid), already known, or refused and why. */
    public enum CodeOutcome { ACCEPTED, UNCHANGED, NOT_FOR_US, EXPIRED }

    private final NamedParameterJdbcTemplate jdbc;
    private final LicensePricing pricing;
    private final LicenseCode codes;
    private final MailOutbox outbox;
    private final MailTransport transport;
    private final Clock clock;
    private final String baseUrl;
    private final DonationProperties donation;
    private final LanguageService languages;
    private final MessageSource messages;

    public LicenseService(NamedParameterJdbcTemplate jdbc, LicensePricing pricing, LicenseCode codes,
            MailOutbox outbox, MailTransport transport, Clock clock, @Value("${buggywuggy.base-url}") String baseUrl,
            DonationProperties donation, LanguageService languages, MessageSource messages) {
        this.jdbc = jdbc;
        this.pricing = pricing;
        this.codes = codes;
        this.outbox = outbox;
        this.transport = transport;
        this.clock = clock;
        this.baseUrl = baseUrl;
        this.donation = donation;
        this.languages = languages;
        this.messages = messages;
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneId.systemDefault());
    }

    /** The last day of the license that is valid today, if any. */
    @Transactional(readOnly = true)
    public Optional<LocalDate> validUntil() {
        return Optional.ofNullable(jdbc.queryForObject(
                "select max(valid_until) from license where valid_until >= :today",
                Map.of("today", today()), LocalDate.class));
    }

    /**
     * The donation that is valid today, with its code; empty without one, or when its code was
     * entered before codes were kept (entering it again fixes that).
     */
    @Transactional(readOnly = true)
    public Optional<Donor> donor() {
        return jdbc.query("""
                select l.challenge, l.code, l.valid_until, r.company_name
                from license l join license_request r on r.challenge = l.challenge
                where l.valid_until >= :today and l.code is not null
                order by l.valid_until desc, l.id desc
                limit 1""", Map.of("today", today()), (rs, n) -> new Donor(rs.getString("challenge"),
                rs.getString("code"), rs.getObject("valid_until", LocalDate.class), rs.getString("company_name")))
                .stream().findFirst();
    }

    /** The company of the donation that is valid today, when one was given (for the login page). */
    @Transactional(readOnly = true)
    public Optional<String> supporter() {
        return jdbc.queryForList("""
                select r.company_name
                from license l join license_request r on r.challenge = l.challenge
                where l.valid_until >= :today and r.company_name is not null
                order by l.valid_until desc, l.id desc
                limit 1""", Map.of("today", today()), String.class).stream().findFirst();
    }

    @Transactional(readOnly = true)
    public SupportStatus supportStatus() {
        if (validUntil().isPresent()) {
            return SupportStatus.ACTIVE;
        }
        boolean ever = jdbc.queryForObject("select exists (select 1 from license)", Map.of(), Boolean.class);
        return ever ? SupportStatus.EXPIRED : SupportStatus.NONE;
    }

    @Transactional(readOnly = true)
    public int userCount() {
        return jdbc.queryForObject("select count(*) from user_account where active and not placeholder", Map.of(),
                Integer.class);
    }

    @Transactional(readOnly = true)
    public LicenseStatus status() {
        Optional<LocalDate> until = validUntil();
        Instant now = clock.instant();
        List<DonationRequestSummary> requests = jdbc.query("""
                select challenge, reference, created_at, company_name, users, donation_currency, donation_amount,
                       returned_at, last_fetch_at, last_fetch_result, fetch_until
                from license_request r
                where not exists (select 1 from license l where l.challenge = r.challenge and l.code is not null)
                order by created_at desc
                limit 5""", Map.of(), (rs, n) -> {
                    String reference = rs.getString("reference");
                    Timestamp fetchUntil = rs.getTimestamp("fetch_until");
                    BigDecimal amount = rs.getBigDecimal("donation_amount");
                    return new DonationRequestSummary(reference, reference == null ? rs.getString("challenge") : null,
                            rs.getTimestamp("created_at").toInstant(), rs.getString("company_name"), rs.getInt("users"),
                            rs.getString("donation_currency"), amount, instant(rs.getTimestamp("returned_at")),
                            instant(rs.getTimestamp("last_fetch_at")), rs.getString("last_fetch_result"),
                            donation.codeFetch() && fetchUntil != null && fetchUntil.toInstant().isAfter(now),
                            reference == null || amount == null ? null
                                    : startUrl(reference, amount, rs.getString("donation_currency"),
                                            rs.getString("company_name")));
                });
        return new LicenseStatus(until.isPresent(), until.orElse(null), until.isPresent() ? supporter().orElse(null)
                : null, userCount(), transport.configured(), DONATION_ADDRESS, donation.site(), donation.codeFetch(),
                requests);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    @Transactional(readOnly = true)
    public Quote quote(String country, Integer users) {
        int count = users == null ? Math.max(userCount(), 1) : users;
        if (count < 1 || count > 1_000_000) {
            throw badRequest("license.users-invalid");
        }
        return pricing.quote(country, count);
    }

    /**
     * Starts a donation: a new challenge with its reference, and the address of the donation site
     * that passes the browser on to Open Collective.
     */
    public DonationStart start(BuggyWuggyPrincipal user, DonationRequest request) {
        Quote quote = pricing.quote(request.country(), request.users());
        String challenge = codes.newChallenge();
        String reference = LicenseCode.reference(challenge);
        Instant now = clock.instant();
        String company = blank(request.companyName());
        jdbc.update("""
                insert into license_request (challenge, reference, created_at, created_by, country_code, users,
                                             currency, yearly_total, donation_currency, donation_amount,
                                             company_name, contact_name, contact_email, contact_phone, fetch_until)
                values (:challenge, :reference, :at, :by, :country, :users, :currency, :total, :donationCurrency,
                        :donationAmount, :company, :contact, :email, :phone, :fetchUntil)""",
                new MapSqlParameterSource().addValue("challenge", challenge).addValue("reference", reference)
                        .addValue("at", Timestamp.from(now)).addValue("by", user.id())
                        .addValue("country", quote.countryCode()).addValue("users", quote.users())
                        .addValue("currency", quote.currency()).addValue("total", quote.yearlyTotal())
                        .addValue("donationCurrency", quote.donationCurrency())
                        .addValue("donationAmount", quote.donationAmount()).addValue("company", company)
                        .addValue("contact", blank(request.contactName()))
                        .addValue("email", blank(request.contactEmail()))
                        .addValue("phone", blank(request.contactPhone()))
                        .addValue("fetchUntil", Timestamp.from(now.plus(FETCH_WINDOW))));
        String url = startUrl(reference, quote.donationAmount(), quote.donationCurrency(), company);
        // Only the first group of the challenge: enough to recognise it, useless to anyone else.
        log.info("Donation {}: started by {}, challenge {}-…, {} users in {}, {} {} a year ({} {} local), company {}",
                reference, user.getUsername(), challenge.substring(0, 7), quote.users(), quote.countryCode(),
                quote.donationAmount().toPlainString(), quote.donationCurrency(), quote.yearlyTotal().toPlainString(),
                quote.currency(), company == null ? "not given" : "given");
        log.info("Donation {}: start URL {}", reference, url);
        return new DonationStart(reference, url, quote);
    }

    /** The start page of the donation site for a reference, with what it passes to Open Collective. */
    String startUrl(String reference, BigDecimal amount, String currency, String company) {
        StringBuilder url = new StringBuilder(donation.site()).append("/start?ref=").append(encode(reference))
                .append("&amount=").append(amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                .append("&currency=").append(encode(currency)).append("&interval=year")
                .append("&return=").append(encode(baseUrl + "/admin/donation"));
        if (company != null) {
            url.append("&name=").append(encode(company));
        }
        if (log.isDebugEnabled()) {
            url.append("&debug=1");
        }
        return url.toString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /**
     * The browser came back from Open Collective (through the donation site): logs everything it
     * brought, so that what Open Collective appends is known. The caller fetches the code next.
     */
    public void returned(BuggyWuggyPrincipal user, DonationReturn back) {
        String reference = back.reference().strip().toUpperCase(Locale.ROOT);
        int updated = jdbc.update("""
                update license_request set returned_at = :at,
                       fetch_until = greatest(coalesce(fetch_until, :at), :until)
                where reference = :reference""",
                new MapSqlParameterSource().addValue("at", Timestamp.from(clock.instant()))
                        .addValue("until", Timestamp.from(clock.instant().plus(FETCH_WINDOW)))
                        .addValue("reference", reference));
        log.info("Donation {}: back from Open Collective ({}), seen by {}; query: {}", reference,
                updated == 0 ? "UNKNOWN reference" : "known reference", user.getUsername(),
                back.query() == null || back.query().isBlank() ? "(none)" : back.query());
        if (updated == 0) {
            throw notFound("license.reference-unknown", reference);
        }
    }

    /** Enters a donation code by hand; it must answer one of the challenges of this installation. */
    public LicenseStatus activate(BuggyWuggyPrincipal user, ActivateRequest request) {
        String code = request.code().replaceAll("\\s", "");
        List<String> challenges = jdbc.queryForList(
                "select challenge from license_request order by created_at desc", Map.of(), String.class);
        for (String challenge : challenges) {
            Optional<LocalDate> until = codes.verify(challenge, code);
            if (until.isPresent()) {
                if (until.get().isBefore(today())) {
                    throw badRequest("license.code-expired", until.get());
                }
                store(challenge, code, until.get(), user.id(), false);
                log.info("Donation {}: code entered by {}, valid until {}", label(challenge), user.getUsername(),
                        until.get());
                return status();
            }
        }
        log.info("Donation: a code entered by {} answers none of the requests of this installation",
                user.getUsername());
        throw badRequest("license.code-invalid");
    }

    /**
     * A code fetched from the donation site for {@code reference}: stored when it is the
     * installation's own and later than the one it has.
     */
    public CodeOutcome fetched(String reference, String code) {
        String challenge = jdbc.queryForList("select challenge from license_request where reference = :reference",
                Map.of("reference", reference), String.class).stream().findFirst().orElse(null);
        Optional<LocalDate> until = challenge == null ? Optional.empty() : codes.verify(challenge, code);
        if (until.isEmpty()) {
            return CodeOutcome.NOT_FOR_US;
        }
        if (until.get().isBefore(today())) {
            return CodeOutcome.EXPIRED;
        }
        return store(challenge, code, until.get(), null, true) ? CodeOutcome.ACCEPTED : CodeOutcome.UNCHANGED;
    }

    /**
     * Stores a code for a challenge: new, or replacing an older code of the same challenge (a
     * renewal: same reference, later date). Returns whether anything changed.
     */
    private boolean store(String challenge, String code, LocalDate until, Long userId, boolean fetched) {
        List<Map<String, Object>> existing = jdbc.queryForList(
                "select code, valid_until from license where challenge = :challenge", Map.of("challenge", challenge));
        Timestamp now = Timestamp.from(clock.instant());
        if (existing.isEmpty()) {
            jdbc.update("""
                    insert into license (challenge, valid_until, activated_at, activated_by, code, fetched_at)
                    values (:challenge, :until, :at, :by, :code, :fetched)""",
                    new MapSqlParameterSource().addValue("challenge", challenge).addValue("until", until)
                            .addValue("at", now).addValue("by", userId).addValue("code", code)
                            .addValue("fetched", fetched ? now : null));
        } else {
            LocalDate known = ((java.sql.Date) existing.getFirst().get("valid_until")).toLocalDate();
            if (code.equals(existing.getFirst().get("code")) && !until.isAfter(known)) {
                return false;
            }
            if (until.isBefore(known)) {
                // An older code of the same donation: keep the later one, only fill a missing code.
                jdbc.update("update license set code = coalesce(code, :code) where challenge = :challenge",
                        Map.of("code", code, "challenge", challenge));
                return existing.getFirst().get("code") == null;
            }
            jdbc.update("""
                    update license set code = :code, valid_until = :until, fetched_at = :fetched,
                           reminder_sent_at = null, admin_reminder_sent_at = null
                    where challenge = :challenge""",
                    new MapSqlParameterSource().addValue("challenge", challenge).addValue("until", until)
                            .addValue("code", code).addValue("fetched", fetched ? now : null));
        }
        // Got it: stop fetching until the renewal window (see DonationSite).
        jdbc.update("update license_request set fetch_until = null where challenge = :challenge",
                Map.of("challenge", challenge));
        return true;
    }

    /** The reference of a challenge for the log, or the start of a challenge of before references. */
    private String label(String challenge) {
        return jdbc.queryForList("select reference from license_request where challenge = :challenge",
                Map.of("challenge", challenge), String.class).stream().filter(java.util.Objects::nonNull).findFirst()
                .orElse("(quotation " + challenge.substring(0, 7) + "-…)");
    }

    /**
     * Once a day: when the donation that is valid ends within two weeks and no later code came,
     * tells the administrators once (in their language), with a link to renew.
     */
    @Scheduled(cron = "0 23 9 * * *")
    public void remindBeforeExpiry() {
        LocalDate today = today();
        List<Map<String, Object>> ending = jdbc.queryForList("""
                select l.id, l.valid_until, r.reference
                from license l join license_request r on r.challenge = l.challenge
                where l.admin_reminder_sent_at is null
                  and l.valid_until between :today and :soon
                  and l.valid_until = (select max(valid_until) from license)""",
                Map.of("today", today, "soon", today.plusDays(14)));
        for (Map<String, Object> license : ending) {
            LocalDate until = ((java.sql.Date) license.get("valid_until")).toLocalDate();
            String link = baseUrl + "/admin/donation";
            List<Map<String, Object>> admins = jdbc.queryForList("""
                    select u.email, u.display_name, u.locale
                    from user_account u
                    where u.active and not u.placeholder and u.email is not null and u.email <> ''
                      and (u.system_admin or exists (
                          select 1 from global_permission_grant g
                          join group_membership m on m.group_id = g.group_id
                          where m.user_id = u.id and g.permission = 'ADMINISTER'))""", Map.of());
            for (Map<String, Object> admin : admins) {
                Locale locale = Locale.forLanguageTag(languages.resolve((String) admin.get("locale")));
                String subject = messages.getMessage("donation.reminder.subject", new Object[] {until}, locale);
                String text = messages.getMessage("donation.reminder.text",
                        new Object[] {admin.get("display_name"), until, link}, locale);
                StringBuilder html = new StringBuilder();
                for (String paragraph : text.split("\n\n")) {
                    html.append("<p>").append(HtmlUtils.htmlEscape(paragraph).replace(HtmlUtils.htmlEscape(link),
                            "<a href=\"" + HtmlUtils.htmlEscape(link) + "\">" + HtmlUtils.htmlEscape(link) + "</a>"))
                            .append("</p>");
                }
                outbox.enqueue(null, (String) admin.get("email"), null, Map.of(), subject,
                        HtmlMail.document(html.toString()), text);
            }
            jdbc.update("update license set admin_reminder_sent_at = :at where id = :id",
                    new MapSqlParameterSource().addValue("at", Timestamp.from(clock.instant()))
                            .addValue("id", license.get("id")));
            log.info("Donation {}: ends on {}, reminder mailed to {} administrator(s)",
                    license.get("reference") == null ? "(quotation)" : license.get("reference"), until, admins.size());
        }
    }
}
