/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.help;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.buggywuggy.help.HelpDocs.Guide;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The documentation as rendered for the Help menu, from the real docs/*.md. */
class HelpDocsTest {

    private static final Pattern ID = Pattern.compile(" id=\"([^\"]+)\"");
    private static final Pattern HREF = Pattern.compile(" href=\"([^\"]+)\"");

    private final HelpDocs docs = new HelpDocs("https://example.org/buggywuggy/");

    private Set<String> ids(Guide guide, String language) {
        Set<String> ids = new HashSet<>();
        Matcher m = ID.matcher(docs.page(guide.id(), language).orElseThrow().html());
        while (m.find()) {
            ids.add(m.group(1));
        }
        return ids;
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "nl"})
    void everyLinkWithinTheHelpLeadsToAnExistingHeading(String language) {
        for (Guide guide : Guide.values()) {
            var page = docs.page(guide.id(), language).orElseThrow();
            assertThat(page.headings()).isNotEmpty();
            Matcher m = HREF.matcher(page.html());
            int checked = 0;
            while (m.find()) {
                String href = m.group(1).replace("&amp;", "&");
                if (href.startsWith("#")) {
                    assertThat(ids(guide, language)).as("%s in %s", href, guide).contains(href.substring(1));
                    checked++;
                } else if (href.startsWith("/help/")) {
                    String[] parts = href.substring("/help/".length()).split("#", 2);
                    Guide other = Guide.byId(parts[0]).orElseThrow();
                    if (parts.length == 2) {
                        assertThat(ids(other, language)).as("%s in %s", href, guide).contains(parts[1]);
                    }
                    checked++;
                } else {
                    assertThat(href).as("%s in %s", href, guide).startsWith("http").doesNotContain(".md#");
                }
            }
            assertThat(checked).as(guide.name()).isPositive();
        }
    }

    @Test
    void headingsOfLaterFilesGetTheFileNameAsPrefix() {
        var admin = docs.page("admin-guide").orElseThrow();
        assertThat(admin.headings()).extracting(HelpDocs.HelpHeading::id)
                .contains("two-factor-login", "single-sign-on--troubleshooting", "troubleshooting");
        assertThat(admin.html()).contains("<table>");
    }

    @Test
    void rewritesLinks() {
        Map<String, String> first = Map.of("single-sign-on.md", "single-sign-on--single-sign-on-openid-connect");
        Guide admin = Guide.ADMIN_GUIDE;
        assertThat(docs.href(admin, "single-sign-on.md", "#settings", first)).isEqualTo("#single-sign-on--settings");
        assertThat(docs.href(admin, "installation.md", "#e-mail", first)).isEqualTo("#e-mail");
        assertThat(docs.href(admin, "installation.md", "single-sign-on.md", first))
                .isEqualTo("#single-sign-on--single-sign-on-openid-connect");
        assertThat(docs.href(admin, "installation.md", "taskwarrior.md#configuration", first))
                .isEqualTo("/help/user-guide#taskwarrior--configuration");
        assertThat(docs.href(admin, "installation.md", "user-guide.md#the-board", first))
                .isEqualTo("/help/user-guide#the-board");
        assertThat(docs.href(admin, "single-sign-on.md", "domain-model.md", first))
                .isEqualTo("https://example.org/buggywuggy/blob/main/docs/domain-model.md");
        assertThat(docs.href(admin, "installation.md", "../deploy/buggywuggy-deploy", first))
                .isEqualTo("https://example.org/buggywuggy/blob/main/deploy/buggywuggy-deploy");
        assertThat(docs.href(admin, "installation.md", "https://xkcd.com/", first)).isEqualTo("https://xkcd.com/");
    }

    @Test
    void escapesHtmlInTheDocumentation() {
        assertThat(docs.page("admin-guide").orElseThrow().html()).contains("&lt;tenant-id&gt;")
                .doesNotContain("<tenant-id>");
    }

    @Test
    void aGuideTakesTheTranslationPerFileAndEnglishForTheRest() {
        var page = docs.page("user-guide", "nl").orElseThrow();
        assertThat(page.language()).isEqualTo("nl");
        // Whether the real translations are outdated depends on the last change of the English
        // guide (allowed, shown with a note); the qx fixtures below test that.
        assertThat(page.parts()).extracting(HelpDocs.HelpPart::file, HelpDocs.HelpPart::language,
                HelpDocs.HelpPart::machine)
                .containsExactly(tuple("user-guide.md", "nl", true), tuple("taskwarrior.md", "nl", false));
        assertThat(page.parts().get(1).title()).isEqualTo("TaskWarrior-urgentie");
        assertThat(page.parts().get(1).anchor()).isEqualTo("taskwarrior--taskwarrior-urgency");
        // The explicit anchors keep the English ids; the source line and {#…} are not shown.
        assertThat(page.html()).contains("<section lang=\"nl\">",
                "id=\"taskwarrior--configuration\">Configuratie</h2>", "href=\"#taskwarrior--the-terms\"")
                .doesNotContain("{#", "source:");
        assertThat(docs.page("admin-guide", "qx").orElseThrow().html()).doesNotContain("source:", "machine");
        assertThat(page.headings()).extracting(HelpDocs.HelpHeading::text).contains("Configuratie");

        // A regional variant uses its base language; a language without translations is English.
        assertThat(docs.page("user-guide", "nl-BE").orElseThrow().parts().get(1).language()).isEqualTo("nl");
        assertThat(docs.page("user-guide", "fy").orElseThrow().parts())
                .allSatisfy(p -> assertThat(p.language()).isEqualTo("en"));
        assertThat(docs.page("user-guide").orElseThrow().html()).doesNotContain("Configuratie");
        assertThat(docs.page("user-guide", "<script>").orElseThrow().language()).isEqualTo("en");
    }

    @Test
    void aTranslationMadeFromAnotherEnglishVersionIsOutdated() {
        // Test fixtures in src/test/resources/help/i18n/qx: no source line, and a wrong blob id
        // with "machine" (a machine translation nobody has read yet).
        var page = docs.page("admin-guide", "qx").orElseThrow();
        assertThat(page.parts()).extracting(HelpDocs.HelpPart::language, HelpDocs.HelpPart::outdated,
                HelpDocs.HelpPart::machine)
                .containsExactly(tuple("qx", true, false), tuple("qx", true, true));
        assertThat(page.html()).contains("id=\"single-sign-on--settings\">Settings (qx)</h2>",
                "href=\"#languages\"",
                "href=\"https://example.org/buggywuggy/blob/main/docs/domain-model.md\"",
                "href=\"https://example.org/buggywuggy/blob/main/docs/i18n/qx/notes.md\"");
        assertThat(docs.coverage("qx")).isEqualTo(new HelpDocs.HelpCoverage(2, 2, 4));
        // The real translations: all translated; whether they are outdated depends on the English
        // guides of the moment (scripts/translation-status.sh), so not tested here.
        assertThat(docs.coverage("nl")).extracting(HelpDocs.HelpCoverage::translated, HelpDocs.HelpCoverage::total)
                .containsExactly(4, 4);
        assertThat(docs.coverage("en")).isEqualTo(new HelpDocs.HelpCoverage(4, 0, 4));
    }

    @Test
    void theBlobIdIsGits() {
        // git hash-object of "hello\n"
        assertThat(HelpDocs.gitBlobId("hello\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .isEqualTo("ce013625030ba8dba906f756967f9e9ca394464a");
    }

    @Test
    void theLicenseIsPlainText() {
        var license = docs.page("license").orElseThrow();
        assertThat(license.html()).startsWith("<pre").contains("GNU AFFERO GENERAL PUBLIC LICENSE");
        assertThat(docs.page("nope")).isEmpty();
    }
}
