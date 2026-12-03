/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.setup;

import jakarta.validation.Valid;
import java.util.Locale;
import org.buggywuggy.example.ExampleData;
import org.buggywuggy.user.UserDtos.UserResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/setup")
public class SetupController {

    public record SetupStatus(boolean setupRequired) {
    }

    private static final Logger log = LoggerFactory.getLogger(SetupController.class);

    private final SetupService setupService;
    private final ExampleData examples;

    public SetupController(SetupService setupService, ExampleData examples) {
        this.examples = examples;
        this.setupService = setupService;
    }

    @GetMapping
    public SetupStatus status() {
        return new SetupStatus(setupService.isSetupRequired());
    }

    /** Creates the first system administrator. Only possible while setup is required. */
    @PostMapping("/admin")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createAdministrator(@Valid @RequestBody SetupRequest request, Locale locale) {
        UserResponse admin = setupService.createInitialAdministrator(request);
        if (request.wantsExamples()) {
            // After the administrator is committed: a problem with the examples must not stop the setup.
            try {
                examples.add(admin.id(), locale == null ? null : locale.toLanguageTag());
            } catch (RuntimeException e) {
                log.warn("Example projects not added: {}", e.toString(), e);
            }
        }
        return admin;
    }
}
