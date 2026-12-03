/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.help;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.heading.anchor.IdGenerator;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.Heading;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * The documentation in {@code docs/*.md} as HTML for the Help menu. The Markdown files are
 * copied into the jar at {@code help/} by the build and rendered once per language, at their
 * first request.
 *
 * <p>A guide can consist of several files; the headings of the second and later files get
 * the file name as prefix ({@code single-sign-on--troubleshooting}), so that equal headings in
 * different files stay apart. Links are rewritten to match: {@code #anchor} and
 * {@code other.md#anchor} lead to the right place in the same or the other guide; links to
 * other files of the repository (configuration examples, documentation not shown here) lead to
 * the source code repository.
 *
 * <p>Translations (docs/plan-help-i18n.md) are in {@code docs/i18n/<language>/<file>.md}; a
 * guide takes per file the translation, or the English file when there is none. A translated
 * heading keeps the English anchor with {@code {#anchor}} at its end. The first line of a
 * translation, {@code <!-- source: <file> <git blob id> [machine] -->}, names the English version
 * it was made from; when the English file has changed since, the translation is
 * <em>outdated</em>. {@code machine} marks a machine translation that no person has read yet.
 */
@Component
public class HelpDocs {

    /** The guides of the Help menu, each made of one or more files of {@code docs/}. */
    public enum Guide {
        USER_GUIDE("user-guide", "User guide", List.of("user-guide.md", "taskwarrior.md")),
        ADMIN_GUIDE("admin-guide", "Administrator guide", List.of("installation.md", "single-sign-on.md"));

        private final String id;
        private final String title;
        private final List<String> files;

        Guide(String id, String title, List<String> files) {
            this.id = id;
            this.title = title;
            this.files = files;
        }

        public String id() {
            return id;
        }

        public List<String> files() {
            return files;
        }

        static Optional<Guide> byId(String id) {
            for (Guide g : values()) {
                if (g.id.equals(id)) {
                    return Optional.of(g);
                }
            }
            return Optional.empty();
        }

        static Optional<Guide> containing(String file) {
            for (Guide g : values()) {
                if (g.files.contains(file)) {
                    return Optional.of(g);
                }
            }
            return Optional.empty();
        }
    }

    /** A heading for the table of contents; {@code id} is the anchor in {@code html}. */
    public record HelpHeading(int level, String id, String text) {
    }

    /**
     * One file of a guide: its first heading and that heading's anchor, the language it is shown
     * in, whether that translation was made from an older English version, and whether it was
     * translated by a machine and not yet read by a person.
     */
    public record HelpPart(String file, String title, String anchor, String language, boolean outdated,
            boolean machine) {
    }

    /**
     * A help page: the HTML of the body (no {@code <html>} or {@code <body>}), its headings, the
     * language asked for and, for a guide, its files.
     */
    public record HelpPage(String id, String title, String language, String html, List<HelpHeading> headings,
            List<HelpPart> parts) {
    }

    /** For a language: of the {@code total} guide files, how many are translated and how many of those outdated. */
    public record HelpCoverage(int translated, int outdated, int total) {
    }

    public static final String LICENSE = "license";
    public static final String ENGLISH = "en";

    private static final List<Extension> EXTENSIONS = List.of(TablesExtension.create());
    private static final Pattern DOC_LINK = Pattern.compile("^([a-z0-9-]+\\.md)(?:#(.*))?$");
    private static final Pattern LANGUAGE = Pattern.compile("^[a-z]{2,3}(-[a-z0-9]{2,8})?$");
    /** The first line of a translation. */
    static final Pattern SOURCE_LINE = Pattern.compile(
            "\\A<!--\\s*source:\\s*([a-z0-9-]+\\.md)\\s+([0-9a-f]{7,40})(\\s+machine)?\\s*-->[ \\t]*(\\r?\\n|\\z)");
    /** An explicit anchor at the end of a heading: {@code ## Configuratie {#configuration}}. */
    private static final Pattern HEADING_ANCHOR = Pattern.compile("\\s*\\{#([A-Za-z0-9_-]+)}\\s*$");

    /**
     * A file as it is shown: its Markdown (without the source line), its language, and whether
     * it is outdated or machine-translated (not yet read by a person).
     */
    private record Source(String file, String language, String markdown, boolean outdated, boolean machine) {
    }

    private final String sourceUrl;
    private final Map<String, HelpPage> pages = new ConcurrentHashMap<>();
    private final Map<String, Optional<Source>> translations = new ConcurrentHashMap<>();
    private final Map<String, String> blobIds = new ConcurrentHashMap<>();

    public HelpDocs(@Value("${buggywuggy.source-url}") String sourceUrl) {
        this.sourceUrl = sourceUrl.endsWith("/") ? sourceUrl.substring(0, sourceUrl.length() - 1) : sourceUrl;
    }

    /** The page with this id ({@link Guide#id()} or {@link #LICENSE}) in English; empty if there is none. */
    public Optional<HelpPage> page(String id) {
        return page(id, ENGLISH);
    }

    /**
     * The page with this id in a language such as {@code nl} or {@code nl-be}: per file the
     * translation in that language, else in its base language, else English.
     */
    public Optional<HelpPage> page(String id, String language) {
        String code = normalize(language);
        if (LICENSE.equals(id)) {
            return Optional.of(pages.computeIfAbsent(id, i -> license(code)));
        }
        return Guide.byId(id).map(g -> pages.computeIfAbsent(id + "|" + code, i -> render(g, code)));
    }

    /** How many guide files exist in this language, and how many of those are outdated. */
    public HelpCoverage coverage(String language) {
        String code = normalize(language);
        int total = 0;
        int translated = 0;
        int outdated = 0;
        for (Guide guide : Guide.values()) {
            for (String file : guide.files) {
                total++;
                Source source = source(file, code);
                if (!ENGLISH.equals(source.language())) {
                    translated++;
                    if (source.outdated()) {
                        outdated++;
                    }
                }
            }
        }
        return code.equals(ENGLISH) ? new HelpCoverage(total, 0, total) : new HelpCoverage(translated, outdated, total);
    }

    static String normalize(String language) {
        String code = language == null ? ENGLISH : language.strip().toLowerCase(Locale.ROOT).replace('_', '-');
        return LANGUAGE.matcher(code).matches() ? code : ENGLISH;
    }

    private HelpPage license(String language) {
        String text = read("LICENSE");
        return new HelpPage(LICENSE, "GNU Affero General Public License", language,
                "<pre class=\"help-license\" lang=\"en\">" + HtmlUtils.htmlEscape(text) + "</pre>", List.of(),
                List.of());
    }

    /** The file in this language: the translation (exact language, then base language), else English. */
    private Source source(String file, String language) {
        if (!language.equals(ENGLISH)) {
            String base = language.contains("-") ? language.substring(0, language.indexOf('-')) : language;
            for (String code : base.equals(language) ? List.of(language) : List.of(language, base)) {
                if (code.equals(ENGLISH)) {
                    break;
                }
                Optional<Source> translation = translations.computeIfAbsent(code + "/" + file,
                        k -> translation(file, code));
                if (translation.isPresent()) {
                    return translation.get();
                }
            }
        }
        return new Source(file, ENGLISH, read(file), false, false);
    }

    private Optional<Source> translation(String file, String code) {
        byte[] bytes = bytes("i18n/" + code + "/" + file);
        if (bytes == null) {
            return Optional.empty();
        }
        String text = new String(bytes, StandardCharsets.UTF_8);
        Matcher line = SOURCE_LINE.matcher(text);
        boolean current = false;
        boolean machine = false;
        if (line.find()) {
            current = line.group(1).equals(file) && blobId(file).startsWith(line.group(2));
            machine = line.group(3) != null;
            text = text.substring(line.end());
        }
        return Optional.of(new Source(file, code, text, !current, machine));
    }

    /** The git blob id of an English file ({@code git hash-object docs/<file>}). */
    String blobId(String file) {
        return blobIds.computeIfAbsent(file, f -> {
            byte[] content = bytes(f);
            if (content == null) {
                throw new IllegalStateException("help/" + f + " is missing from the build");
            }
            return gitBlobId(content);
        });
    }

    static String gitBlobId(byte[] content) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            sha1.update(("blob " + content.length + "\0").getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(sha1.digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private HelpPage render(Guide guide, String language) {
        Parser parser = Parser.builder().extensions(EXTENSIONS).build();
        // First all files, so that links between them can point at the first heading of a file.
        Map<String, Source> sources = new LinkedHashMap<>();
        Map<String, Node> documents = new LinkedHashMap<>();
        Map<Node, String> ids = new IdentityHashMap<>();
        Map<String, String> firstIds = new HashMap<>();
        Map<String, String> firstTitles = new HashMap<>();
        List<HelpHeading> headings = new ArrayList<>();
        for (String file : guide.files) {
            Source source = source(file, language);
            sources.put(file, source);
            Node document = parser.parse(source.markdown());
            documents.put(file, document);
            IdGenerator generator = IdGenerator.builder().prefix(prefix(guide, file)).build();
            document.accept(new AbstractVisitor() {
                @Override
                public void visit(Heading heading) {
                    String anchor = explicitAnchor(heading);
                    String text = text(heading);
                    String id = generator.generateId(anchor != null ? anchor : text);
                    ids.put(heading, id);
                    firstIds.putIfAbsent(file, id);
                    firstTitles.putIfAbsent(file, text);
                    headings.add(new HelpHeading(heading.getLevel(), id, text));
                }
            });
        }
        StringBuilder html = new StringBuilder();
        List<HelpPart> parts = new ArrayList<>();
        for (var entry : documents.entrySet()) {
            String file = entry.getKey();
            Source source = sources.get(file);
            String directory = ENGLISH.equals(source.language()) ? null : source.language();
            HtmlRenderer renderer = HtmlRenderer.builder().extensions(EXTENSIONS).escapeHtml(true)
                    .attributeProviderFactory(context -> (node, tagName, attributes) -> {
                        if (node instanceof Heading && ids.containsKey(node)) {
                            attributes.put("id", ids.get(node));
                        } else if (node instanceof Link link) {
                            String href = href(guide, file, link.getDestination(), firstIds, directory);
                            attributes.put("href", href);
                            if (href.startsWith("http")) {
                                attributes.put("target", "_blank");
                                attributes.put("rel", "noopener noreferrer");
                            }
                        }
                    })
                    .build();
            html.append("<section lang=\"").append(source.language()).append("\">")
                    .append(renderer.render(entry.getValue())).append("</section>\n");
            parts.add(new HelpPart(file, firstTitles.getOrDefault(file, file), firstIds.getOrDefault(file, ""),
                    source.language(), source.outdated(), source.machine()));
        }
        return new HelpPage(guide.id, guide.title, language, html.toString(), List.copyOf(headings),
                List.copyOf(parts));
    }

    /** Removes {@code {#anchor}} from the end of a heading and returns the anchor; null if there is none. */
    static String explicitAnchor(Heading heading) {
        if (heading.getLastChild() instanceof Text last) {
            Matcher m = HEADING_ANCHOR.matcher(last.getLiteral());
            if (m.find()) {
                String rest = last.getLiteral().substring(0, m.start());
                if (rest.isEmpty()) {
                    last.unlink();
                } else {
                    last.setLiteral(rest);
                }
                return m.group(1);
            }
        }
        return null;
    }

    String href(Guide guide, String file, String destination, Map<String, String> firstIds) {
        return href(guide, file, destination, firstIds, null);
    }

    /**
     * Where a link in {@code file} leads. {@code translation} is the language directory of a
     * translated file ({@code docs/i18n/<translation>/}), whose relative links to other files
     * of the repository are resolved from there; null for an English file.
     */
    String href(Guide guide, String file, String destination, Map<String, String> firstIds, String translation) {
        if (destination.startsWith("#")) {
            return "#" + prefix(guide, file) + destination.substring(1);
        }
        if (URI.create(destination.replace(" ", "%20")).isAbsolute() || destination.startsWith("/")) {
            return destination;
        }
        String directory = "docs/";
        if (translation != null) {
            if (destination.startsWith("../../")) {
                // From docs/i18n/<language>/ to the English documentation.
                destination = destination.substring("../../".length());
            } else {
                directory = "docs/i18n/" + translation + "/";
            }
        }
        Matcher doc = DOC_LINK.matcher(destination);
        if (doc.matches()) {
            String target = doc.group(1);
            String anchor = doc.group(2);
            Optional<Guide> other = Guide.containing(target);
            if (other.isPresent()) {
                String fragment = anchor != null ? prefix(other.get(), target) + anchor
                        : other.get() == guide ? firstIds.get(target) : "";
                String page = other.get() == guide ? "" : "/help/" + other.get().id;
                return fragment == null || fragment.isEmpty() ? (page.isEmpty() ? "#" : page) : page + "#" + fragment;
            }
        }
        // Another file of the repository: show it in the source code repository.
        return URI.create(sourceUrl + "/blob/main/" + directory).resolve(destination).toString();
    }

    static String prefix(Guide guide, String file) {
        return guide.files.indexOf(file) == 0 ? "" : file.substring(0, file.length() - ".md".length()) + "--";
    }

    private static String text(Node node) {
        StringBuilder text = new StringBuilder();
        node.accept(new AbstractVisitor() {
            @Override
            public void visit(Text t) {
                text.append(t.getLiteral());
            }

            @Override
            public void visit(Code code) {
                text.append(code.getLiteral());
            }
        });
        return text.toString();
    }

    private static String read(String file) {
        byte[] content = bytes(file);
        if (content == null) {
            throw new IllegalStateException("help/" + file + " is missing from the build");
        }
        return new String(content, StandardCharsets.UTF_8);
    }

    /** A file under {@code help/} in the jar; null if there is none. */
    private static byte[] bytes(String path) {
        try (InputStream in = HelpDocs.class.getResourceAsStream("/help/" + path)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
