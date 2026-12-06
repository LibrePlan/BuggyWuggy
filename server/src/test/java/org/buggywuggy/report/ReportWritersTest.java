/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.buggywuggy.report.ReportDocument.cell;
import static org.buggywuggy.report.ReportDocument.widths;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.buggywuggy.report.ReportDocument.Box;
import org.buggywuggy.report.ReportDocument.Image;
import org.buggywuggy.report.ReportDocument.Text;
import org.junit.jupiter.api.Test;

/**
 * The PDF and ODT writers on a document with every kind of block. With
 * {@code -Dbuggywuggy.report.out=<dir>} the files are also written there, to look at them.
 */
class ReportWritersTest {

    private static final String MARKDOWN = """
            # Steps to reproduce

            Open the **shop**, then *log in* as `admin` ~~twice~~. See [the docs](https://example.org/docs)
            and [SHOP-1](/browse/SHOP-1).

            1. First
            2. Second
               - nested

            - [x] done
            - [ ] open

            > A quote

            ```
            code   with   spaces
            	and a tab <tag> & more
            ```

            | Name | Value |
            |------|-------|
            | a    | 1     |

            ![shot](attachment:shot.png) and ![elsewhere](https://example.org/x.png)

            ---

            Українською: звіт.
            """;

    static Image png(int width, int height) {
        try {
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    image.setRGB(x, y, (x * 255 / width) << 16 | (y * 255 / height) << 8 | 0x80);
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return new Image(out.toByteArray(), "image/png", width, height, "shot");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static ReportDocument document(boolean landscape) {
        Image shot = png(1200, 300);
        MarkdownToReport markdown = new MarkdownToReport("https://bw.example.org",
                src -> src.equals("attachment:shot.png") ? Optional.of(shot) : Optional.empty());
        ReportDocument document = new ReportDocument("Test script: Log in & check <everything>")
                .fileName("SHOP-test").scope("Project Web Shop (SHOP)").scope("Version 1.0").landscape(landscape);
        document.add(ReportDocument.fields(List.<String[]>of(new String[] {"Tester", ""}, new String[] {"Date", ""}), 8));
        document.heading(2, "Description");
        document.addAll(markdown.blocks(MARKDOWN));
        document.heading(2, "Steps");
        List<List<ReportDocument.Cell>> rows = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            rows.add(List.of(cell(String.valueOf(i)), cell(markdown.blocks("Do **thing " + i + "**")),
                    cell("It works"), cell(new Box(false), Text.plain("Passed "), new Box(i == 3),
                            Text.plain("Failed")), cell("")));
        }
        document.add(ReportDocument.table(widths(1, 6, 5, 4, 5), List.of("#", "Action", "Expected", "Result", "Notes"),
                rows, 12));
        document.small("End of the report.");
        return document;
    }

    static ReportFrame frame(Locale locale) {
        return new ReportFrame(ReportFrame.Paper.A4, locale, "Coderial & Co", png(300, 100), "Web Shop (SHOP)",
                "Made on 5 Dec 2026, 15:00 by Ада Лавлейс", "Page {0} of {1}",
                "Gemaakt met BuggyWuggy, open source software · Deze organisatie steunt het project met een donatie. Dank je wel!");
    }

    @Test
    void pdfHasTheTextsInEmbeddedFontsOnSeveralPages() throws IOException {
        byte[] pdf = PdfWriter.write(document(false), frame(Locale.ENGLISH), false);
        save("report.pdf", pdf);
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertThat(doc.getNumberOfPages()).isGreaterThan(1);
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("Test script: Log in & check <everything>", "Steps to reproduce",
                    "Українською: звіт.", "Coderial & Co", "Page 1 of", "Ада Лавлейс", "thing 40",
                    "code   with   spaces");
            assertThat(doc.getDocumentInformation().getTitle()).isEqualTo("Test script: Log in & check <everything>");
            doc.getPage(0).getResources().getFontNames().forEach(name -> {
                try {
                    assertThat(doc.getPage(0).getResources().getFont(name).isEmbedded()).isTrue();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
    }

    @Test
    void pdfaHasItsMetadataAndOutputIntent() throws IOException {
        byte[] pdf = PdfWriter.write(document(true), frame(Locale.of("uk")), true);
        save("report-a.pdf", pdf);
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertThat(doc.getDocumentCatalog().getOutputIntents()).isNotEmpty();
            assertThat(new String(doc.getDocumentCatalog().getMetadata().toByteArray(), StandardCharsets.UTF_8))
                    .contains("pdfaid:part", "2");
            // Landscape: wider than high.
            assertThat(doc.getPage(0).getMediaBox().getWidth()).isGreaterThan(doc.getPage(0).getMediaBox().getHeight());
        }
    }

    @Test
    void odtIsAValidPackage() throws Exception {
        byte[] odt = OdtWriter.write(document(false), frame(Locale.of("nl", "NL")));
        save("report.odt", odt);
        Map<String, byte[]> entries = new LinkedHashMap<>();
        List<ZipEntry> order = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(odt))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                order.add(entry);
                entries.put(entry.getName(), zip.readAllBytes());
            }
        }
        // mimetype first and stored, as ODF requires.
        assertThat(order.getFirst().getName()).isEqualTo("mimetype");
        assertThat(order.getFirst().getMethod()).isEqualTo(ZipEntry.STORED);
        assertThat(new String(entries.get("mimetype"), StandardCharsets.US_ASCII))
                .isEqualTo("application/vnd.oasis.opendocument.text");
        assertThat(entries).containsKeys("content.xml", "styles.xml", "meta.xml", "META-INF/manifest.xml",
                "Pictures/image1.png", "Pictures/image2.png");
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        for (String name : List.of("content.xml", "styles.xml", "meta.xml", "META-INF/manifest.xml")) {
            factory.newDocumentBuilder().parse(new ByteArrayInputStream(entries.get(name)));
        }
        String manifest = new String(entries.get("META-INF/manifest.xml"), StandardCharsets.UTF_8);
        for (String name : entries.keySet()) {
            if (!name.equals("mimetype") && !name.startsWith("META-INF")) {
                assertThat(manifest).contains("manifest:full-path=\"" + name + "\"");
            }
        }
        String content = new String(entries.get("content.xml"), StandardCharsets.UTF_8);
        assertThat(content).contains("Test script: Log in &amp; check &lt;everything&gt;", "Українською: звіт.",
                "<table:table-header-rows>", "text:outline-level=\"1\"", "draw:rect", "xlink:href=\"https://example.org/docs\"",
                "xlink:href=\"https://bw.example.org/browse/SHOP-1\"", "code <text:s text:c=\"2\"/>with");
        String styles = new String(entries.get("styles.xml"), StandardCharsets.UTF_8);
        assertThat(styles).contains("<text:page-number", "<text:page-count", "Coderial &amp; Co",
                "fo:page-width=\"210.00mm\"", "fo:language=\"nl\" fo:country=\"NL\"");
    }

    @Test
    void odtTextKeepsSpacesAndEscapes() {
        assertThat(OdtWriter.text("a  b")).isEqualTo("a <text:s/>b");
        assertThat(OdtWriter.text("  x")).isEqualTo("<text:s text:c=\"2\"/>x");
        assertThat(OdtWriter.text("a<b&c\td")).isEqualTo("a&lt;b&amp;c<text:tab/>d");
        assertThat(OdtWriter.text("bad\u0001char")).isEqualTo("badchar");
    }

    @Test
    void htmlCannotBeBrokenByNames() {
        ReportFrame frame = new ReportFrame(ReportFrame.Paper.LETTER, Locale.ENGLISH, null, null, "x",
                "Made by </style><script>\"", "Page {0} of {1}", "</style>");
        String html = PdfWriter.html(new ReportDocument("T"), frame);
        assertThat(html).doesNotContain("</style><script>").contains("215.90mm");
    }

    private static void save(String name, byte[] data) throws IOException {
        String dir = System.getProperty("buggywuggy.report.out");
        if (dir != null) {
            Files.createDirectories(Path.of(dir));
            Files.write(Path.of(dir, name), data);
        }
    }
}
