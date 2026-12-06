/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.license;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Donations through Open Collective: starting one, the return, fetching the code from a donation
 * site (a small HTTP server of the test), renewal, the reminder to the administrators, and
 * entering codes by hand, with a key pair of the test.
 */
class LicenseIntegrationTest extends IntegrationTest {

    @Autowired
    private LicenseService licenses;

    @Autowired
    private DonationSite site;

    @Autowired
    private DonationProperties donation;

    @Autowired
    private LicenseCode realCodes;

    /** What the donation site serves under /codes/, and the paths it was asked for. */
    private final Map<String, String> served = new ConcurrentHashMap<>();
    private final List<String> asked = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private String realSite;

    @BeforeEach
    void useTestKeyAndSite() throws IOException {
        removeLicenses();
        ReflectionTestUtils.setField(licenses, "codes", new LicenseCode(LicenseKeys.PUBLIC));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/codes/", exchange -> {
            String reference = exchange.getRequestURI().getPath().substring("/codes/".length());
            asked.add(exchange.getRequestURI().getPath());
            String code = served.get(reference);
            byte[] body = (code == null ? "Not found" : code + "\n").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(code == null ? 404 : 200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        realSite = donation.site();
        ReflectionTestUtils.setField(donation, "site", "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void restore() {
        server.stop(0);
        ReflectionTestUtils.setField(donation, "site", realSite);
        ReflectionTestUtils.setField(licenses, "codes", realCodes);
        removeLicenses();
    }

    private void removeLicenses() {
        jdbc.update("delete from license");
        jdbc.update("delete from license_request");
        jdbc.update("delete from mail_message");
    }

    private String challengeOf(String reference) {
        return jdbc.queryForObject("select challenge from license_request where reference = ?", String.class,
                reference);
    }

    @Test
    void aDonationThroughOpenCollectiveFetchesItsCodeAndRenews() {
        assertThat((String) client().get("/api/v1/donation").json("$.status")).isEqualTo("NONE");
        ApiClient admin = setupAndLoginAdmin();

        var quote = admin.get("/api/v1/admin/license/quote?country=NL&users=2");
        assertThat(((Number) quote.json("$.donationAmount")).doubleValue()).isEqualTo(168.0);
        assertThat((String) quote.json("$.donationCurrency")).isEqualTo("EUR");

        // Anonymous: no company, contact or e-mail.
        var start = admin.post("/api/v1/admin/license/donations", """
                {"country": "NL", "users": 2}""");
        assertThat(start.status()).as(start.toString()).isEqualTo(200);
        String reference = start.json("$.reference");
        assertThat(reference).matches(LicenseCode.REFERENCE);
        assertThat(LicenseCode.reference(challengeOf(reference))).isEqualTo(reference);
        assertThat((String) start.json("$.startUrl")).isEqualTo(donation.site() + "/start?ref=" + reference
                + "&amount=168.00&currency=EUR&interval=year&return=http%3A%2F%2Fbugs.test%2Fadmin%2Fdonation");

        // The page shows the reference, never the challenge (it proves the donation).
        var status = admin.get("/api/v1/admin/license");
        assertThat((String) status.json("$.requests[0].reference")).isEqualTo(reference);
        assertThat((Object) status.json("$.requests[0].challenge")).isNull();
        assertThat((Boolean) status.json("$.requests[0].fetching")).isTrue();
        assertThat(status.body()).doesNotContain(challengeOf(reference));

        // Back from Open Collective before the desk signed: nothing yet.
        var back = admin.post("/api/v1/admin/license/donations/return", """
                {"reference": "%s", "query": "ref=%s&transactionid=123&status=PAID"}""".formatted(reference, reference));
        assertThat(back.status()).as(back.toString()).isEqualTo(200);
        assertThat((Boolean) back.json("$.licensed")).isFalse();
        assertThat((String) back.json("$.requests[0].lastFetchResult")).isEqualTo("404 no code yet");
        assertThat(asked).containsExactly("/codes/" + reference);
        assertThat(admin.post("/api/v1/admin/license/donations/return", """
                {"reference": "D-0000-0000-0000-0000"}""").status()).isEqualTo(404);

        // The desk signed: "Check now" fetches it.
        LocalDate until = LocalDate.now().plusYears(1).plusMonths(1);
        served.put(reference, LicenseKeys.signV2(reference, until));
        var fetched = admin.post("/api/v1/admin/license/donations/fetch", "{}");
        assertThat(fetched.status()).as(fetched.toString()).isEqualTo(200);
        assertThat((Boolean) fetched.json("$.licensed")).isTrue();
        assertThat((String) fetched.json("$.validUntil")).isEqualTo(until.toString());
        assertThat((String) client().get("/api/v1/donation").json("$.status")).isEqualTo("ACTIVE");
        assertThat((Object) client().get("/api/v1/donation").json("$.supporter")).isNull();
        assertThat(jdbc.queryForObject("select fetch_until from license_request", Object.class)).isNull();
        // Nothing to fetch any more until the renewal is near.
        asked.clear();
        site.fetchDue();
        assertThat(asked).isEmpty();

        // A second donation, with a company; a code of another reference at its address is refused.
        var second = admin.post("/api/v1/admin/license/donations", """
                {"country": "NL", "users": 2, "companyName": "Acme & Co"}""");
        String other = second.json("$.reference");
        assertThat((String) second.json("$.startUrl")).endsWith("&name=Acme+%26+Co");
        served.put(other, served.get(reference));
        assertThat(site.fetch(other)).isEqualTo(LicenseService.CodeOutcome.NOT_FOR_US);
        assertThat(jdbc.queryForObject("select last_fetch_result from license_request where reference = ?",
                String.class, other)).isEqualTo("200 refused: not signed for this installation");
        jdbc.update("delete from license_request where reference = ?", other);

        // Renewal: a month before the end, the new code (same reference, later date) is fetched daily.
        jdbc.update("update license set valid_until = current_date + 20");
        jdbc.update("update license_request set last_fetch_at = null");
        LocalDate renewed = LocalDate.now().plusYears(1).plusDays(20);
        served.put(reference, LicenseKeys.signV2(reference, renewed));
        site.fetchDue();
        assertThat(jdbc.queryForObject("select valid_until from license", LocalDate.class)).isEqualTo(renewed);
        assertThat(jdbc.queryForObject("select count(*) from license", Integer.class)).isEqualTo(1);

        // No new code two weeks before the end: the administrators are told, once.
        jdbc.update("update license set valid_until = current_date + 10");
        licenses.remindBeforeExpiry();
        licenses.remindBeforeExpiry();
        List<Map<String, Object>> reminders = jdbc.queryForList(
                "select to_address, subject, text_body from mail_message where subject like 'Your BuggyWuggy donation%'");
        assertThat(reminders).hasSize(1);
        assertThat((String) reminders.getFirst().get("subject"))
                .isEqualTo("Your BuggyWuggy donation ends on " + LocalDate.now().plusDays(10));
        assertThat((String) reminders.getFirst().get("text_body")).contains("http://bugs.test/admin/donation",
                "Open Collective");

        // After the last day, the support has expired.
        jdbc.update("update license set valid_until = current_date - 1");
        assertThat((String) client().get("/api/v1/donation").json("$.status")).isEqualTo("EXPIRED");

        // Only for administrators.
        createUser(admin, "otto", "otto-password-12");
        ApiClient otto = loginAs("otto", "otto-password-12");
        assertThat(otto.get("/api/v1/admin/license").status()).isEqualTo(403);
        assertThat(otto.post("/api/v1/admin/license/donations", "{\"country\": \"NL\", \"users\": 1}").status())
                .isEqualTo(403);
    }

    @Test
    void codesCanBeEnteredByHandAlsoForAQuotationOfBefore() {
        ApiClient admin = setupAndLoginAdmin();
        // The manual route: a v2 code for a started donation.
        assertThat(admin.post("/api/v1/admin/license/donations", """
                {"country": "NL", "users": 3, "contactEmail": "not an address"}""").status()).isEqualTo(400);
        var start = admin.post("/api/v1/admin/license/donations", """
                {"country": "NL", "users": 3, "companyName": "Acme BV", "contactName": "Ada",
                 "contactEmail": "ada@acme.example", "contactPhone": "+31 20 123 4567"}""");
        String reference = start.json("$.reference");
        LocalDate until = LocalDate.now().plusYears(1);
        assertThat(admin.post("/api/v1/admin/license", """
                {"code": "%s"}""".formatted(LicenseKeys.signV2(reference, LocalDate.now().minusDays(1)))).status())
                .isEqualTo(400);
        var entered = admin.post("/api/v1/admin/license", """
                {"code": "%s"}""".formatted(LicenseKeys.signV2(reference, until)));
        assertThat(entered.status()).as(entered.toString()).isEqualTo(200);
        assertThat((String) entered.json("$.companyName")).isEqualTo("Acme BV");
        assertThat((String) client().get("/api/v1/donation").json("$.supporter")).isEqualTo("Acme BV");

        // A quotation request of before Open Collective still takes its v1 code.
        jdbc.update("""
                insert into license_request (challenge, created_at, country_code, users, currency, yearly_total,
                                             company_name, contact_name, contact_email)
                values ('BW-1111-2222-3333-4444', now(), 'NL', 5, 'EUR', 420, 'Old BV', 'Bo', 'bo@old.example')""");
        assertThat((String) admin.get("/api/v1/admin/license").json("$.requests[0].challenge"))
                .isEqualTo("BW-1111-2222-3333-4444");
        var old = admin.post("/api/v1/admin/license", """
                {"code": "%s"}""".formatted(LicenseKeys.sign("BW-1111-2222-3333-4444", until.plusDays(1))));
        assertThat(old.status()).as(old.toString()).isEqualTo(200);
        assertThat((String) old.json("$.validUntil")).isEqualTo(until.plusDays(1).toString());

        // A code of another installation.
        assertThat(admin.post("/api/v1/admin/license", """
                {"code": "%s"}""".formatted(LicenseKeys.signV2("D-0000-0000-0000-0000", until))).status())
                .isEqualTo(400);
    }
}
