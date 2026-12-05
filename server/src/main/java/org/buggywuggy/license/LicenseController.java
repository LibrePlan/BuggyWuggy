/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.license;

import jakarta.validation.Valid;
import java.util.List;
import org.buggywuggy.license.LicensePricing.Country;
import org.buggywuggy.license.LicensePricing.Quote;
import org.buggywuggy.license.LicenseService.ActivateRequest;
import org.buggywuggy.license.LicenseService.LicenseStatus;
import org.buggywuggy.license.LicenseService.DonationRequest;
import org.buggywuggy.license.LicenseService.DonationReturn;
import org.buggywuggy.license.LicenseService.DonationStart;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The annual donation of this installation: starting a donation through Open Collective, the
 * return from it, fetching and entering donation codes. Requires the ADMINISTER global
 * permission (see SecurityConfiguration).
 */
@RestController
@RequestMapping("/api/v1/admin/license")
public class LicenseController {

    private final LicenseService licenses;
    private final LicensePricing pricing;
    private final DonationSite site;

    public LicenseController(LicenseService licenses, LicensePricing pricing, DonationSite site) {
        this.licenses = licenses;
        this.pricing = pricing;
        this.site = site;
    }

    @GetMapping
    public LicenseStatus status() {
        return licenses.status();
    }

    @GetMapping("/countries")
    public List<Country> countries() {
        return pricing.countries();
    }

    /** The price for a country; {@code users} defaults to the number of active accounts. */
    @GetMapping("/quote")
    public Quote quote(@RequestParam String country, @RequestParam(required = false) Integer users) {
        return licenses.quote(country, users);
    }

    /**
     * Starts a donation: a new challenge and its public reference, and the address where the
     * browser goes to donate (the donation site, which passes on to Open Collective).
     */
    @PostMapping("/donations")
    public DonationStart start(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody DonationRequest request) {
        return licenses.start(user, request);
    }

    /**
     * The browser came back from Open Collective: logs what it brought and fetches the code at
     * once (it may take a few minutes before the code is there; then it is fetched later).
     */
    @PostMapping("/donations/return")
    public LicenseStatus returned(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody DonationReturn back) {
        licenses.returned(user, back);
        site.fetch(back.reference().strip().toUpperCase(java.util.Locale.ROOT));
        return licenses.status();
    }

    /** Fetches the codes of the donations that wait for one, now. */
    @PostMapping("/donations/fetch")
    public LicenseStatus fetchNow() {
        site.fetchWaiting();
        return licenses.status();
    }

    /** Enters a donation code. */
    @PostMapping
    public LicenseStatus activate(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody ActivateRequest request) {
        return licenses.activate(user, request);
    }
}
