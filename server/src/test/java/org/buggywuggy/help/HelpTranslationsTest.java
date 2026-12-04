/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.help;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.buggywuggy.help.HelpDocs.Guide;
import org.junit.jupiter.api.Test;

/**
 * The translated guides in docs/i18n/&lt;language&gt;/ (docs/plan-help-i18n.md): each belongs to
 * a file of a guide and starts with its source line; one that is up to date with English has
 * every anchor that the web interface or a guide links to, so that those links keep working.
 * An outdated translation is allowed: it is shown with a note.
 */
class HelpTranslationsTest {

    private static final Path DOCS = Path.of("../docs");
    private static final Path WEB = Path.of("../web/src");
    private static final Pattern ID = Pattern.compile(" id=\"([^\"]+)\"");
    private static final Pattern HREF = Pattern.compile(" href=\"(?:/help/([a-z-]+))?#([^\"]+)\"");
    private static final Pattern WEB_LINK = Pattern.compile("/help/(user-guide|admin-guide)#([a-z0-9-]+)");
    private static final Pattern HELP_HINT = Pattern.compile("<HelpHint[^>]*?\\banchor=\"([a-z0-9-]+)\"");

    private final HelpDocs docs = new HelpDocs("https://example.org/buggywuggy/");

    private static List<Path> translations() throws IOException {
        List<Path> result = new ArrayList<>();
        Path root = DOCS.resolve("i18n");
        if (Files.isDirectory(root)) {
            try (Stream<Path> files = Files.walk(root, 2)) {
                files.filter(f -> f.toString().endsWith(".md")).sorted().forEach(result::add);
            }
        }
        return result;
    }

    @Test
    void thereIsAtLeastTheDutchExample() throws IOException {
        assertThat(translations()).contains(DOCS.resolve("i18n/nl/taskwarrior.md"));
    }

    @Test
    void everyTranslationBelongsToAGuideAndNamesItsSource() throws IOException {
        for (Path file : translations()) {
            String name = file.getFileName().toString();
            String language = file.getParent().getFileName().toString();
            assertThat(DOCS.relativize(file).getNameCount()).as("%s: docs/i18n/<language>/<file>.md", file)
                    .isEqualTo(3);
            assertThat(HelpDocs.normalize(language)).as("language directory of %s", file).isEqualTo(language);
            assertThat(Guide.containing(name)).as("%s is not a file of a guide", file).isPresent();
            Matcher line = HelpDocs.SOURCE_LINE.matcher(Files.readString(file));
            assertThat(line.find()).as("%s starts with <!-- source: %s <git blob id> -->", file, name).isTrue();
            assertThat(line.group(1)).as("source of %s", file).isEqualTo(name);
        }
    }

    @Test
    void anUpToDateTranslationHasEveryAnchorThatIsLinkedTo() throws IOException {
        Map<Guide, Set<String>> linked = linkedAnchors();
        for (Path file : translations()) {
            String name = file.getFileName().toString();
            String language = file.getParent().getFileName().toString();
            Matcher line = HelpDocs.SOURCE_LINE.matcher(Files.readString(file));
            String english = HelpDocs.gitBlobId(Files.readAllBytes(DOCS.resolve(name)));
            if (!line.find() || !english.startsWith(line.group(2))) {
                continue; // outdated: shown with a note, its links may lead to the top of the page
            }
            Guide guide = Guide.containing(name).orElseThrow();
            int index = guide.files().indexOf(name);
            Set<String> wanted = new TreeSet<>(ids(section(docs.page(guide.id()).orElseThrow().html(), index)));
            wanted.retainAll(linked.get(guide));
            Set<String> have = ids(section(docs.page(guide.id(), language).orElseThrow().html(), index));
            assertThat(have).as("anchors in %s (add {#anchor} to the translated headings)", file)
                    .containsAll(wanted);
        }
    }

    /** Per guide the anchors that the English guides and the web interface link to. */
    private Map<Guide, Set<String>> linkedAnchors() throws IOException {
        Map<Guide, Set<String>> result = new HashMap<>();
        for (Guide guide : Guide.values()) {
            result.put(guide, new HashSet<>());
        }
        for (Guide guide : Guide.values()) {
            Matcher m = HREF.matcher(docs.page(guide.id()).orElseThrow().html());
            while (m.find()) {
                Guide target = m.group(1) == null ? guide : Guide.byId(m.group(1)).orElseThrow();
                result.get(target).add(m.group(2));
            }
        }
        try (Stream<Path> files = Files.walk(WEB)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".tsx") || f.toString().endsWith(".ts")).toList()) {
                String source = Files.readString(file, StandardCharsets.UTF_8);
                Matcher link = WEB_LINK.matcher(source);
                while (link.find()) {
                    result.get(Guide.byId(link.group(1)).orElseThrow()).add(link.group(2));
                }
                Matcher hint = HELP_HINT.matcher(source);
                while (hint.find()) {
                    result.get(Guide.USER_GUIDE).add(hint.group(1));
                }
            }
        }
        assertThat(result.get(Guide.USER_GUIDE)).as("anchors found in web/src")
                .contains("formatting-text-with-markdown", "processes");
        return result;
    }

    private static String section(String html, int index) {
        return html.split("</section>")[index];
    }

    private static Set<String> ids(String html) {
        Set<String> ids = new HashSet<>();
        Matcher m = ID.matcher(html);
        while (m.find()) {
            ids.add(m.group(1));
        }
        return ids;
    }
}
