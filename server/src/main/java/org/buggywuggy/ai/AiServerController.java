/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import jakarta.validation.Valid;
import org.buggywuggy.ai.AiServerClient.AiServerTestResult;
import org.buggywuggy.ai.AiServerSettings.AiServerSettingsResponse;
import org.buggywuggy.ai.AiServerSettings.UpdateAiServerRequest;
import org.buggywuggy.common.ApiNullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Administration → AI server: the connection settings and the connection test (ADMINISTER only). */
@RestController
@RequestMapping("/api/v1/admin/ai")
public class AiServerController {

    /**
     * The values on the form, saved or not; {@code apiKey} null or blank: the stored one;
     * {@code certificate}: PEM to trust, null or blank: none.
     */
    public record AiServerTestRequest(String url, @ApiNullable String apiKey, @ApiNullable Integer timeoutSeconds,
            @ApiNullable String certificate) {
    }

    private final AiServerSettings settings;
    private final AiServerClient client;

    public AiServerController(AiServerSettings settings, AiServerClient client) {
        this.settings = settings;
        this.client = client;
    }

    @GetMapping
    public AiServerSettingsResponse aiServerSettings() {
        return settings.get();
    }

    @PutMapping
    public AiServerSettingsResponse updateAiServerSettings(@Valid @RequestBody UpdateAiServerRequest request) {
        return settings.update(request);
    }

    @PostMapping("/test")
    public AiServerTestResult testAiServer(@RequestBody AiServerTestRequest request) {
        return client.test(settings.forTest(request.url(), request.apiKey(), request.timeoutSeconds(), request.certificate()));
    }
}
