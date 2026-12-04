/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.example;

import java.util.Locale;
import org.buggywuggy.example.ExampleData.ExampleProjectsResponse;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The example projects under Administration → Import (docs/plan-example-data.md). */
@RestController
@RequestMapping("/api/v1/admin/examples")
public class ExampleController {

    private final ExampleData examples;

    public ExampleController(ExampleData examples) {
        this.examples = examples;
    }

    @GetMapping
    public ExampleProjectsResponse exampleProjects() {
        return examples.status();
    }

    /** Adds them in the interface language, with the administrator as project lead. */
    @PostMapping
    public ExampleProjectsResponse addExampleProjects(@AuthenticationPrincipal BuggyWuggyPrincipal user, Locale locale) {
        return examples.add(user.id(), locale == null ? null : locale.toLanguageTag());
    }

    /** Removes the projects with their issues, and the example people that nothing else needs. */
    @DeleteMapping
    public ExampleProjectsResponse removeExampleProjects(@AuthenticationPrincipal BuggyWuggyPrincipal user) {
        examples.remove(user);
        return examples.status();
    }
}
