/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import static org.assertj.core.api.Assertions.assertThat;

import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.junit.jupiter.api.Test;

/** Currency and hours per day: administrators set them, everyone reads them with the version. */
class TimeTrackingSettingsIntegrationTest extends IntegrationTest {

    @Test
    void defaultsAreEuroAndEightHoursAndAdministratorsChangeThem() {
        ApiClient admin = setupAndLoginAdmin();
        assertThat(client().get("/api/v1/version").<String>json("$.timeTracking.currency")).isEqualTo("EUR");
        assertThat(client().get("/api/v1/version").<Integer>json("$.timeTracking.hoursPerDay")).isEqualTo(8);

        var changed = admin.put("/api/v1/admin/time-tracking", """
                {"currency": "usd", "hoursPerDay": 6}""");
        assertThat(changed.status()).as(changed.toString()).isEqualTo(200);
        assertThat(changed.<String>json("$.currency")).isEqualTo("USD");
        assertThat(admin.get("/api/v1/admin/time-tracking").<Integer>json("$.hoursPerDay")).isEqualTo(6);
        assertThat(client().get("/api/v1/version").<Integer>json("$.timeTracking.hoursPerDay")).isEqualTo(6);

        // The hours per day decide how days are read.
        var parsed = admin.get("/api/v1/time/parse?value=4d");
        assertThat(parsed.<Integer>json("$.minutes")).isEqualTo(24 * 60);
        assertThat(parsed.<String>json("$.formatted")).isEqualTo("24h");
    }

    @Test
    void wrongSettingsAreRefusedAndOnlyAdministratorsMayChangeThem() {
        ApiClient admin = setupAndLoginAdmin();
        createUser(admin, "otto", "otto-password-12");
        var currency = admin.put("/api/v1/admin/time-tracking", """
                {"currency": "XYZ1", "hoursPerDay": 8}""");
        assertThat(currency.status()).isEqualTo(400);
        assertThat(currency.<String>json("$.code")).isEqualTo("time-tracking.unknown-currency");
        assertThat(admin.put("/api/v1/admin/time-tracking", """
                {"currency": "EUR", "hoursPerDay": 25}""").<String>json("$.code"))
                .isEqualTo("time-tracking.hours-per-day-range");
        assertThat(admin.put("/api/v1/admin/time-tracking", """
                {"currency": "EUR"}""").status()).isEqualTo(400);

        ApiClient otto = loginAs("otto", "otto-password-12");
        assertThat(otto.put("/api/v1/admin/time-tracking", """
                {"currency": "USD", "hoursPerDay": 8}""").status()).isEqualTo(403);
        // Parsing is for everyone who is logged in, with the message in their language.
        var wrong = otto.get("/api/v1/time/parse?value=1u");
        assertThat(wrong.status()).isEqualTo(200);
        assertThat(wrong.<String>json("$.error")).isEqualTo("time.unknown-unit");
        assertThat(wrong.<String>json("$.message")).isEqualTo("Unknown unit 'u'. Use d, h or m.");
        assertThat(client().get("/api/v1/time/parse?value=1h").status()).isEqualTo(401);
    }
}
