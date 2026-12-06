/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.support;

import jakarta.validation.Valid;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.support.SupportService.SupportRequest;
import org.buggywuggy.support.SupportService.SupportResponse;
import org.buggywuggy.support.SupportService.SupportStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Help → Support and training: requests for paid services and training, for every user. */
@RestController
@RequestMapping("/api/v1/support")
public class SupportController {

    private final SupportService support;

    public SupportController(SupportService support) {
        this.support = support;
    }

    /** Where requests go, and whether BuggyWuggy can send them by mail. */
    @GetMapping
    public SupportStatus supportStatus(@AuthenticationPrincipal BuggyWuggyPrincipal user) {
        return support.status(user);
    }

    /** Mails the request to the support address (Coderial BV); 403 for the demo account. */
    @PostMapping
    public SupportResponse sendSupportRequest(@AuthenticationPrincipal BuggyWuggyPrincipal user,
            @Valid @RequestBody SupportRequest request) {
        return support.send(user, request);
    }
}
