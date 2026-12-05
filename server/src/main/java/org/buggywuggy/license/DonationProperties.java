/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.license;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Where donations go (docs/installation.md, "Donation"): the donation site, whose {@code /start}
 * passes the browser on to Open Collective and whose {@code /codes/<reference>} holds the signed
 * codes, and whether BuggyWuggy fetches the codes from it by itself.
 */
@Component
public class DonationProperties {

    private String site;
    private boolean codeFetch;

    public DonationProperties(@Value("${buggywuggy.donation.site:https://donate.buggywuggy.org}") String site,
            @Value("${buggywuggy.donation.code-fetch:true}") boolean codeFetch) {
        this.site = site.strip().replaceAll("/+$", "");
        this.codeFetch = codeFetch;
    }

    /** The address of the donation site, without a slash at the end. */
    public String site() {
        return site;
    }

    /** Whether BuggyWuggy fetches the codes of started donations from the donation site. */
    public boolean codeFetch() {
        return codeFetch;
    }
}
