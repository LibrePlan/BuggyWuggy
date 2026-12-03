/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.help;

import java.util.List;
import java.util.Locale;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.language.LanguageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The pages of the Help menu: {@code user-guide} (logged-in users), {@code admin-guide}
 * (administrators) and {@code license} (everyone). See SecurityConfiguration.
 *
 * <p>The guides are in the language of {@code lang} when that language is enabled (English
 * always is), otherwise in the user's language (docs/plan-help-i18n.md).
 */
@RestController
public class HelpController {

    private final HelpDocs docs;
    private final LanguageService languages;

    public HelpController(HelpDocs docs, LanguageService languages) {
        this.docs = docs;
        this.languages = languages;
    }

    @GetMapping("/api/v1/help/{page}")
    public HelpDocs.HelpPage page(@PathVariable String page, @RequestParam(required = false) String lang,
            Locale locale) {
        String language = HelpDocs.normalize(locale.toLanguageTag());
        if (lang != null && !lang.isBlank()) {
            String asked = HelpDocs.normalize(lang);
            language = asked.equals(HelpDocs.ENGLISH) || asked.startsWith(HelpDocs.ENGLISH + "-")
                    ? HelpDocs.ENGLISH
                    : languages.match(List.of(asked)).orElse(language);
        }
        return docs.page(page, language).orElseThrow(() -> ApiException.notFound("help.not-found"));
    }
}
