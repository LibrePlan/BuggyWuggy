/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder.PdfAConformance;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import org.buggywuggy.report.ReportDocument.Block;
import org.buggywuggy.report.ReportDocument.Box;
import org.buggywuggy.report.ReportDocument.Cell;
import org.buggywuggy.report.ReportDocument.CodeBlock;
import org.buggywuggy.report.ReportDocument.Heading;
import org.buggywuggy.report.ReportDocument.Image;
import org.buggywuggy.report.ReportDocument.Inline;
import org.buggywuggy.report.ReportDocument.LineBreak;
import org.buggywuggy.report.ReportDocument.ListBlock;
import org.buggywuggy.report.ReportDocument.PageBreak;
import org.buggywuggy.report.ReportDocument.Paragraph;
import org.buggywuggy.report.ReportDocument.Quote;
import org.buggywuggy.report.ReportDocument.Rule;
import org.buggywuggy.report.ReportDocument.Table;
import org.buggywuggy.report.ReportDocument.Text;
import org.jsoup.Jsoup;
import org.jsoup.helper.W3CDom;

/**
 * A report as PDF: the document becomes XHTML with a print stylesheet, and openhtmltopdf turns
 * that into PDF. The Noto fonts in the jar are embedded, so every text looks the same
 * everywhere; with {@code pdfa} the file is PDF/A-2b, for archiving.
 */
public final class PdfWriter {

    private static final String SANS = "Noto Sans";
    private static final String MONO = "Noto Sans Mono";
    private static final byte[][] FONTS = {
        font("NotoSans-Regular"), font("NotoSans-Bold"), font("NotoSans-Italic"), font("NotoSans-BoldItalic"),
        font("NotoSansMono-Regular"), font("NotoSansMono-Bold"),
    };
    private static final double PX_TO_MM = 25.4 / 96;

    private PdfWriter() {
    }

    public static byte[] write(ReportDocument document, ReportFrame frame, boolean pdfa) {
        String html = html(document, frame);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withProducer("BuggyWuggy");
            builder.useFont(() -> stream(0), SANS, 400, FontStyle.NORMAL, true);
            builder.useFont(() -> stream(1), SANS, 700, FontStyle.NORMAL, true);
            builder.useFont(() -> stream(2), SANS, 400, FontStyle.ITALIC, true);
            builder.useFont(() -> stream(3), SANS, 700, FontStyle.ITALIC, true);
            builder.useFont(() -> stream(4), MONO, 400, FontStyle.NORMAL, true);
            builder.useFont(() -> stream(5), MONO, 700, FontStyle.NORMAL, true);
            if (pdfa) {
                builder.usePdfAConformance(PdfAConformance.PDFA_2_B);
                builder.useColorProfile(ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData());
            }
            builder.withW3cDocument(new W3CDom().fromJsoup(Jsoup.parse(html)), null);
            builder.toStream(out);
            builder.run();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private static InputStream stream(int index) {
        return new ByteArrayInputStream(FONTS[index]);
    }

    private static byte[] font(String name) {
        try (InputStream in = PdfWriter.class.getResourceAsStream("/report/fonts/" + name + ".ttf")) {
            if (in == null) {
                throw new IllegalStateException("Font missing: " + name);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The XHTML of the document, with its stylesheet (package-private for tests). */
    static String html(ReportDocument document, ReportFrame frame) {
        boolean landscape = document.landscape();
        double contentWidth = frame.contentWidth(landscape);
        String[] page = frame.pageLabelParts();
        StringBuilder out = new StringBuilder(16_384);
        out.append("<!DOCTYPE html><html lang=\"").append(attr(frame.locale().toLanguageTag())).append("\"><head>")
                .append("<meta charset=\"UTF-8\"/><title>").append(esc(document.title())).append("</title>")
                .append("<meta name=\"author\" content=\"").append(attr(frame.madeBy())).append("\"/>")
                .append("<meta name=\"generator\" content=\"BuggyWuggy\"/><style>")
                .append("@page { size: ").append(num(frame.paper().width(landscape))).append("mm ")
                .append(num(frame.paper().height(landscape))).append("mm; margin: ")
                .append(num(ReportFrame.MARGIN_TOP)).append("mm ").append(num(ReportFrame.MARGIN_SIDE)).append("mm ")
                .append(num(ReportFrame.MARGIN_BOTTOM)).append("mm ").append(num(ReportFrame.MARGIN_SIDE)).append("mm;")
                .append(" @top-left { content: element(header); vertical-align: bottom; padding-bottom: 3mm; }")
                .append(" @bottom-left { content: \"").append(css(frame.madeBy()))
                .append(frame.supportLine() == null ? "" : "\\A " + css(frame.supportLine()))
                .append("\"; white-space: pre; vertical-align: top; padding-top: 3mm; font-family: '").append(SANS)
                .append("'; font-size: 7.5pt; color: #666; }")
                .append(" @bottom-right { vertical-align: top; padding-top: 3mm; content: \"").append(css(page[0])).append("\" counter(page) \"")
                .append(css(page[1])).append("\" counter(pages) \"").append(css(page[2]))
                .append("\"; font-family: '").append(SANS).append("'; font-size: 7.5pt; color: #666; } }")
                .append(STYLE)
                .append("</style></head><body>");
        // The running header: logo, organisation, context.
        out.append("<div id=\"header\"><table class=\"header\"><tr><td class=\"hl\">");
        if (frame.logo() != null) {
            double h = 10;
            double w = Math.min(60, h * frame.logo().width() / Math.max(1, frame.logo().height()));
            out.append("<img src=\"").append(dataUri(frame.logo())).append("\" style=\"height: ").append(num(h))
                    .append("mm; width: ").append(num(w)).append("mm;\"/> ");
        }
        if (frame.organisation() != null && !frame.organisation().isBlank()) {
            out.append("<span class=\"org\">").append(esc(frame.organisation())).append("</span>");
        }
        out.append("</td><td class=\"hr\">").append(esc(frame.context() == null ? "" : frame.context()))
                .append("</td></tr></table></div>");
        out.append("<h1 class=\"title\">").append(esc(document.title())).append("</h1>");
        for (String line : document.scope()) {
            out.append("<p class=\"scope\">").append(esc(line)).append("</p>");
        }
        blocks(document.blocks(), out, contentWidth);
        out.append("</body></html>");
        return out.toString();
    }

    private static final String STYLE = """
             #header { position: running(header); }
             body { font-family: 'Noto Sans'; font-size: 9.5pt; line-height: 1.35; color: #111; }
             table.header { width: 100%; border-collapse: collapse; border-bottom: 0.6pt solid #999; }
             table.header td { border: none; padding: 0 0 1.5mm 0; vertical-align: bottom; }
             td.hr { text-align: right; font-size: 8pt; color: #444; }
             span.org { font-weight: bold; font-size: 10pt; vertical-align: bottom; }
             h1.title { font-size: 17pt; margin: 0 0 1mm 0; }
             p.scope { margin: 0; color: #444; font-size: 9pt; }
             h1 { font-size: 15pt; margin: 6mm 0 2mm 0; }
             h2 { font-size: 12.5pt; margin: 5mm 0 2mm 0; }
             h3 { font-size: 10.5pt; margin: 4mm 0 1.5mm 0; }
             h1, h2, h3 { page-break-after: avoid; }
             p { margin: 0 0 2mm 0; }
             p.small { font-size: 8pt; color: #555; }
             code, pre { font-family: 'Noto Sans Mono'; font-size: 8.5pt; }
             code { background: #f0f0f0; }
             pre { background: #f4f4f4; padding: 2mm; white-space: pre-wrap; margin: 0 0 2mm 0; }
             blockquote { margin: 0 0 2mm 0; padding-left: 3mm; border-left: 0.8pt solid #aaa; color: #444; }
             ul, ol { margin: 0 0 2mm 0; padding-left: 6mm; }
             hr { border: none; border-top: 0.5pt solid #999; margin: 3mm 0; }
             table.t { width: 100%; border-collapse: collapse; margin: 1mm 0 3mm 0; -fs-table-paginate: paginate; }
             table.t td, table.t th { border: 0.5pt solid #999; padding: 1.2mm 1.6mm; vertical-align: top;
                 text-align: left; font-weight: normal; }
             table.t td p, table.t th p { margin: 0 0 1mm 0; }
             table.t .shade { background: #eeeeee; }
             tr { page-break-inside: avoid; }
             span.box { display: inline-block; width: 3.2mm; height: 3.2mm; border: 0.7pt solid #222;
                 vertical-align: -0.5mm; text-align: center; line-height: 3.2mm; font-size: 8pt; margin-right: 1mm; }
             a { color: #1a4f9c; text-decoration: none; }
             .pb { page-break-after: always; }
             img.block { display: block; margin: 1mm 0 3mm 0; }
            """;

    private static void blocks(List<Block> blocks, StringBuilder out, double width) {
        for (Block block : blocks) {
            block(block, out, width);
        }
    }

    private static void block(Block block, StringBuilder out, double width) {
        switch (block) {
            case Heading h -> {
                out.append("<h").append(h.level()).append('>');
                inlines(h.content(), out);
                out.append("</h").append(h.level()).append('>');
            }
            case Paragraph p -> {
                out.append(p.small() ? "<p class=\"small\">" : "<p>");
                inlines(p.content(), out);
                out.append("</p>");
            }
            case ListBlock l -> {
                out.append(l.ordered() ? "<ol>" : "<ul>");
                for (List<Block> item : l.items()) {
                    out.append("<li>");
                    blocks(item, out, width);
                    out.append("</li>");
                }
                out.append(l.ordered() ? "</ol>" : "</ul>");
            }
            case CodeBlock c -> out.append("<pre>").append(esc(c.text())).append("</pre>");
            case Quote q -> {
                out.append("<blockquote>");
                blocks(q.content(), out, width);
                out.append("</blockquote>");
            }
            case Table t -> table(t, out, width);
            case Image i -> {
                double w = Math.min(width, i.width() * PX_TO_MM);
                double h = w * i.height() / Math.max(1, i.width());
                out.append("<img class=\"block\" src=\"").append(dataUri(i)).append("\" alt=\"").append(attr(i.alt()))
                        .append("\" style=\"width: ").append(num(w)).append("mm; height: ").append(num(h))
                        .append("mm;\"/>");
            }
            case PageBreak p -> out.append("<div class=\"pb\"></div>");
            case Rule r -> out.append("<hr/>");
        }
    }

    private static void table(Table table, StringBuilder out, double width) {
        int total = table.widths().stream().mapToInt(Integer::intValue).sum();
        out.append("<table class=\"t\"><colgroup>");
        for (int w : table.widths()) {
            out.append("<col style=\"width: ").append(num(100.0 * w / Math.max(1, total))).append("%;\"/>");
        }
        out.append("</colgroup>");
        String height = table.minRowHeightMm() > 0 ? " style=\"height: " + table.minRowHeightMm() + "mm;\"" : "";
        for (int r = 0; r < table.rows().size(); r++) {
            if (r == 0 && table.headerRows() > 0) {
                out.append("<thead>");
            }
            if (r == table.headerRows()) {
                out.append("<tbody>");
            }
            boolean header = r < table.headerRows();
            out.append("<tr").append(header ? "" : height).append('>');
            int c = 0;
            for (Cell cell : table.rows().get(r)) {
                double cellWidth = width * table.widths().get(Math.min(c++, table.widths().size() - 1)) / Math.max(1, total);
                String tag = header ? "th" : "td";
                out.append('<').append(tag).append(cell.shade() || header ? " class=\"shade\">" : ">");
                blocks(cell.content(), out, cellWidth - 4);
                out.append("</").append(tag).append('>');
            }
            out.append("</tr>");
            if (r == table.headerRows() - 1) {
                out.append("</thead>");
            }
        }
        if (table.rows().size() > table.headerRows()) {
            out.append("</tbody>");
        }
        out.append("</table>");
    }

    private static void inlines(List<Inline> content, StringBuilder out) {
        for (Inline inline : content) {
            switch (inline) {
                case Text t -> {
                    StringBuilder text = new StringBuilder(esc(t.text()));
                    if (t.code()) {
                        text.insert(0, "<code>").append("</code>");
                    }
                    if (t.bold()) {
                        text.insert(0, "<b>").append("</b>");
                    }
                    if (t.italic()) {
                        text.insert(0, "<i>").append("</i>");
                    }
                    if (t.strike()) {
                        text.insert(0, "<s>").append("</s>");
                    }
                    if (t.link() != null) {
                        text.insert(0, "<a href=\"" + attr(t.link()) + "\">").append("</a>");
                    }
                    out.append(text);
                }
                case Box b -> out.append("<span class=\"box\">").append(b.checked() ? "×" : "").append("</span>");
                case LineBreak l -> out.append("<br/>");
            }
        }
    }

    private static String dataUri(Image image) {
        return "data:" + image.mediaType() + ";base64," + Base64.getEncoder().encodeToString(image.data());
    }

    static String esc(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                case '"' -> out.append("&quot;");
                default -> {
                    // Control characters are not allowed in XML.
                    if (c >= 0x20 || c == '\n' || c == '\t') {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }

    private static String attr(String text) {
        return esc(text).replace("\n", " ");
    }

    /** A string for CSS {@code content}. */
    private static String css(String text) {
        // "<" as a CSS escape, so a name can never close the style element.
        return text == null ? "" : text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
                .replace("<", "\\3C ").replace("&", "\\26 ");
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
