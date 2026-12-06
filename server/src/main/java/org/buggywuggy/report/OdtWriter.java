/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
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

/**
 * A report as ODT (OpenDocument text, ODF 1.3), written by hand: a zip with {@code mimetype}
 * (first, stored), the manifest, {@code content.xml}, {@code styles.xml}, {@code meta.xml} and
 * the images under {@code Pictures/}. Headings use the standard heading styles, so LibreOffice's
 * navigator and table of contents work; header rows of tables repeat on every page.
 */
public final class OdtWriter {

    static final String MEDIA_TYPE = "application/vnd.oasis.opendocument.text";
    private static final String NS = " xmlns:office=\"urn:oasis:names:tc:opendocument:xmlns:office:1.0\""
            + " xmlns:style=\"urn:oasis:names:tc:opendocument:xmlns:style:1.0\""
            + " xmlns:text=\"urn:oasis:names:tc:opendocument:xmlns:text:1.0\""
            + " xmlns:table=\"urn:oasis:names:tc:opendocument:xmlns:table:1.0\""
            + " xmlns:draw=\"urn:oasis:names:tc:opendocument:xmlns:drawing:1.0\""
            + " xmlns:fo=\"urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0\""
            + " xmlns:xlink=\"http://www.w3.org/1999/xlink\""
            + " xmlns:dc=\"http://purl.org/dc/elements/1.1/\""
            + " xmlns:meta=\"urn:oasis:names:tc:opendocument:xmlns:meta:1.0\""
            + " xmlns:svg=\"urn:oasis:names:tc:opendocument:xmlns:svg-compatible:1.0\""
            + " office:version=\"1.3\"";
    private static final double PX_TO_MM = 25.4 / 96;

    /** The parts of one document while it is written. */
    private final ReportDocument document;
    private final ReportFrame frame;
    private final Map<String, byte[]> pictures = new LinkedHashMap<>();
    private final Map<String, String> pictureTypes = new LinkedHashMap<>();
    private final StringBuilder automatic = new StringBuilder();
    private final Map<String, String> textStyles = new LinkedHashMap<>();
    private int tables;

    private OdtWriter(ReportDocument document, ReportFrame frame) {
        this.document = document;
        this.frame = frame;
    }

    public static byte[] write(ReportDocument document, ReportFrame frame) {
        return new OdtWriter(document, frame).zip();
    }

    private byte[] zip() {
        String body = body();
        String content = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><office:document-content" + NS + ">"
                + "<office:font-face-decls>" + FONTS + "</office:font-face-decls>"
                + "<office:automatic-styles>" + CONTENT_STYLES + textStyleXml() + automatic + "</office:automatic-styles>"
                + "<office:body><office:text>" + body + "</office:text></office:body></office:document-content>";
        String styles = styles();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            byte[] mimetype = MEDIA_TYPE.getBytes(StandardCharsets.US_ASCII);
            ZipEntry first = new ZipEntry("mimetype");
            first.setMethod(ZipEntry.STORED);
            first.setSize(mimetype.length);
            CRC32 crc = new CRC32();
            crc.update(mimetype);
            first.setCrc(crc.getValue());
            zip.putNextEntry(first);
            zip.write(mimetype);
            zip.closeEntry();
            entry(zip, "content.xml", content.getBytes(StandardCharsets.UTF_8));
            entry(zip, "styles.xml", styles.getBytes(StandardCharsets.UTF_8));
            entry(zip, "meta.xml", meta().getBytes(StandardCharsets.UTF_8));
            for (Map.Entry<String, byte[]> picture : pictures.entrySet()) {
                entry(zip, picture.getKey(), picture.getValue());
            }
            entry(zip, "META-INF/manifest.xml", manifest().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static void entry(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }

    private String manifest() {
        StringBuilder out = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<manifest:manifest xmlns:manifest=\"urn:oasis:names:tc:opendocument:xmlns:manifest:1.0\""
                + " manifest:version=\"1.3\">"
                + "<manifest:file-entry manifest:full-path=\"/\" manifest:version=\"1.3\" manifest:media-type=\""
                + MEDIA_TYPE + "\"/>"
                + "<manifest:file-entry manifest:full-path=\"content.xml\" manifest:media-type=\"text/xml\"/>"
                + "<manifest:file-entry manifest:full-path=\"styles.xml\" manifest:media-type=\"text/xml\"/>"
                + "<manifest:file-entry manifest:full-path=\"meta.xml\" manifest:media-type=\"text/xml\"/>");
        for (Map.Entry<String, String> picture : pictureTypes.entrySet()) {
            out.append("<manifest:file-entry manifest:full-path=\"").append(picture.getKey())
                    .append("\" manifest:media-type=\"").append(picture.getValue()).append("\"/>");
        }
        return out.append("</manifest:manifest>").toString();
    }

    private String meta() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><office:document-meta" + NS + "><office:meta>"
                + "<meta:generator>BuggyWuggy</meta:generator>"
                + "<dc:title>" + esc(document.title()) + "</dc:title>"
                + "<dc:language>" + esc(frame.locale().toLanguageTag()) + "</dc:language>"
                + "<meta:creation-date>" + Instant.now().truncatedTo(ChronoUnit.SECONDS) + "</meta:creation-date>"
                + "</office:meta></office:document-meta>";
    }

    private static final String FONTS = "<style:font-face style:name=\"Noto Sans\" svg:font-family=\"'Noto Sans'\""
            + " style:font-family-generic=\"swiss\" style:font-pitch=\"variable\"/>"
            + "<style:font-face style:name=\"Noto Sans Mono\" svg:font-family=\"'Noto Sans Mono'\""
            + " style:font-family-generic=\"modern\" style:font-pitch=\"fixed\"/>";

    /** Named styles, the page and the header and footer. */
    private String styles() {
        boolean landscape = document.landscape();
        String[] page = frame.pageLabelParts();
        StringBuilder header = new StringBuilder();
        if (frame.logo() != null) {
            String path = picture(frame.logo());
            double h = 10;
            double w = Math.min(60, h * frame.logo().width() / Math.max(1, frame.logo().height()));
            header.append("<draw:frame draw:style-name=\"fr1\" draw:name=\"logo\" text:anchor-type=\"as-char\"")
                    .append(" svg:width=\"").append(mm(w)).append("\" svg:height=\"").append(mm(h))
                    .append("\" draw:z-index=\"0\"><draw:image xlink:href=\"").append(path)
                    .append("\" xlink:type=\"simple\" xlink:show=\"embed\" xlink:actuate=\"onLoad\"/></draw:frame>")
                    .append("<text:s/>");
        }
        if (frame.organisation() != null && !frame.organisation().isBlank()) {
            header.append("<text:span text:style-name=\"Org\">").append(text(frame.organisation())).append("</text:span>");
        }
        header.append("<text:tab/>").append(text(frame.context() == null ? "" : frame.context()));
        String footer = text(frame.madeBy()) + "<text:tab/>" + text(page[0])
                + "<text:page-number text:select-page=\"current\">1</text:page-number>" + text(page[1])
                + "<text:page-count>1</text:page-count>" + text(page[2]);
        double tab = frame.contentWidth(landscape);
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><office:document-styles" + NS + ">"
                + "<office:font-face-decls>" + FONTS + "</office:font-face-decls>"
                + "<office:styles>"
                + "<style:default-style style:family=\"paragraph\"><style:paragraph-properties fo:orphans=\"2\""
                + " fo:widows=\"2\"/><style:text-properties style:font-name=\"Noto Sans\" fo:font-size=\"9.5pt\""
                + " fo:language=\"" + esc(frame.locale().getLanguage()) + "\""
                + (frame.locale().getCountry().isEmpty() ? "" : " fo:country=\"" + esc(frame.locale().getCountry()) + "\"")
                + "/></style:default-style>"
                + "<style:default-style style:family=\"table\"/>"
                + para("Standard", null, "", "")
                + para("Text_20_body", "Standard", "fo:margin-top=\"0mm\" fo:margin-bottom=\"2mm\"", "")
                + para("Title", "Standard", "fo:margin-bottom=\"1mm\"", "fo:font-size=\"17pt\" fo:font-weight=\"bold\"")
                + para("Subtitle", "Standard", "fo:margin-bottom=\"0mm\"", "fo:font-size=\"9pt\" fo:color=\"#444444\"")
                + heading(1, "15pt", "6mm") + heading(2, "12.5pt", "5mm") + heading(3, "10.5pt", "4mm")
                + para("Small", "Text_20_body", "", "fo:font-size=\"8pt\" fo:color=\"#555555\"")
                + para("Table_20_Contents", "Standard", "fo:margin-bottom=\"0.8mm\"", "")
                + para("Preformatted_20_Text", "Standard",
                        "fo:margin-bottom=\"0mm\" fo:background-color=\"#f4f4f4\" fo:padding-left=\"2mm\""
                                + " fo:padding-right=\"2mm\"",
                        "style:font-name=\"Noto Sans Mono\" fo:font-size=\"8.5pt\"")
                + para("Quotations", "Text_20_body", "fo:margin-left=\"3mm\" fo:padding-left=\"2mm\""
                        + " fo:border-left=\"0.3mm solid #aaaaaa\"", "fo:color=\"#444444\"")
                + "<style:style style:name=\"Header\" style:family=\"paragraph\" style:parent-style-name=\"Standard\">"
                + "<style:paragraph-properties fo:border-bottom=\"0.2mm solid #999999\" fo:padding-bottom=\"1.5mm\">"
                + "<style:tab-stops><style:tab-stop style:position=\"" + mm(tab) + "\" style:type=\"right\"/>"
                + "</style:tab-stops></style:paragraph-properties>"
                + "<style:text-properties fo:font-size=\"8pt\" fo:color=\"#444444\"/></style:style>"
                + "<style:style style:name=\"Footer\" style:family=\"paragraph\" style:parent-style-name=\"Standard\">"
                + "<style:paragraph-properties><style:tab-stops><style:tab-stop style:position=\"" + mm(tab)
                + "\" style:type=\"right\"/></style:tab-stops></style:paragraph-properties>"
                + "<style:text-properties fo:font-size=\"7.5pt\" fo:color=\"#666666\"/></style:style>"
                + "<style:style style:name=\"Org\" style:family=\"text\"><style:text-properties fo:font-size=\"10pt\""
                + " fo:font-weight=\"bold\" fo:color=\"#111111\"/></style:style>"
                + "<style:style style:name=\"Internet_20_link\" style:display-name=\"Internet link\""
                + " style:family=\"text\"><style:text-properties fo:color=\"#1a4f9c\"/></style:style>"
                + "</office:styles>"
                + "<office:automatic-styles>"
                + "<style:style style:name=\"fr1\" style:family=\"graphic\"><style:graphic-properties"
                + " style:vertical-pos=\"middle\" style:vertical-rel=\"text\"/></style:style>"
                + "<style:page-layout style:name=\"pm1\"><style:page-layout-properties fo:page-width=\""
                + mm(frame.paper().width(landscape)) + "\" fo:page-height=\"" + mm(frame.paper().height(landscape))
                + "\" style:print-orientation=\"" + (landscape ? "landscape" : "portrait") + "\" fo:margin-top=\"10mm\""
                + " fo:margin-bottom=\"8mm\" fo:margin-left=\"" + mm(ReportFrame.MARGIN_SIDE) + "\" fo:margin-right=\""
                + mm(ReportFrame.MARGIN_SIDE) + "\"/>"
                + "<style:header-style><style:header-footer-properties fo:min-height=\"10mm\" fo:margin-bottom=\"4mm\"/>"
                + "</style:header-style><style:footer-style><style:header-footer-properties fo:min-height=\"6mm\""
                + " fo:margin-top=\"4mm\"/></style:footer-style></style:page-layout>"
                + "</office:automatic-styles>"
                + "<office:master-styles><style:master-page style:name=\"Standard\" style:page-layout-name=\"pm1\">"
                + "<style:header><text:p text:style-name=\"Header\">" + header + "</text:p></style:header>"
                + "<style:footer><text:p text:style-name=\"Footer\">" + footer + "</text:p>"
                + (frame.supportLine() == null ? ""
                        : "<text:p text:style-name=\"Footer\">" + text(frame.supportLine()) + "</text:p>")
                + "</style:footer>"
                + "</style:master-page></office:master-styles></office:document-styles>";
    }

    private static String para(String name, String parent, String paragraph, String text) {
        return "<style:style style:name=\"" + name + "\" style:display-name=\"" + name.replace("_20_", " ")
                + "\" style:family=\"paragraph\"" + (parent == null ? "" : " style:parent-style-name=\"" + parent + "\"")
                + ">" + (paragraph.isEmpty() ? "" : "<style:paragraph-properties " + paragraph + "/>")
                + (text.isEmpty() ? "" : "<style:text-properties " + text + "/>") + "</style:style>";
    }

    private static String heading(int level, String size, String top) {
        return "<style:style style:name=\"Heading_20_" + level + "\" style:display-name=\"Heading " + level
                + "\" style:family=\"paragraph\" style:parent-style-name=\"Standard\" style:next-style-name="
                + "\"Text_20_body\" style:default-outline-level=\"" + level + "\"><style:paragraph-properties"
                + " fo:margin-top=\"" + top + "\" fo:margin-bottom=\"2mm\" fo:keep-with-next=\"always\"/>"
                + "<style:text-properties fo:font-size=\"" + size + "\" fo:font-weight=\"bold\"/></style:style>";
    }

    /** Automatic styles of content.xml that every document has. */
    private static final String CONTENT_STYLES = """
            <style:style style:name="PB" style:family="paragraph" style:parent-style-name="Standard">\
            <style:paragraph-properties fo:break-after="page"/></style:style>\
            <style:style style:name="HR" style:family="paragraph" style:parent-style-name="Standard">\
            <style:paragraph-properties fo:margin-top="2mm" fo:margin-bottom="3mm" fo:border-bottom="0.2mm solid #999999"\
             fo:padding="0mm"/></style:style>\
            <style:style style:name="C" style:family="table-cell"><style:table-cell-properties\
             fo:border="0.2mm solid #999999" fo:padding="1.2mm"/></style:style>\
            <style:style style:name="CS" style:family="table-cell"><style:table-cell-properties\
             fo:border="0.2mm solid #999999" fo:padding="1.2mm" fo:background-color="#eeeeee"/></style:style>\
            <style:style style:name="gBox" style:family="graphic"><style:graphic-properties draw:stroke="solid"\
             svg:stroke-width="0.25mm" svg:stroke-color="#222222" draw:fill="none" draw:textarea-horizontal-align="center"\
             draw:textarea-vertical-align="middle" fo:padding="0mm" style:vertical-pos="middle"\
             style:vertical-rel="text"/></style:style>\
            <style:style style:name="pBox" style:family="paragraph"><style:paragraph-properties fo:text-align="center"/>\
            <style:text-properties fo:font-size="7pt"/></style:style>\
            <style:style style:name="fImg" style:family="graphic"><style:graphic-properties style:vertical-pos="top"\
             style:vertical-rel="baseline"/></style:style>\
            <text:list-style style:name="LB"><text:list-level-style-bullet text:level="1" text:bullet-char="•">\
            <style:list-level-properties text:list-level-position-and-space-mode="label-alignment">\
            <style:list-level-label-alignment text:label-followed-by="listtab" fo:text-indent="-4mm"\
             fo:margin-left="6mm"/></style:list-level-properties></text:list-level-style-bullet>\
            <text:list-level-style-bullet text:level="2" text:bullet-char="◦">\
            <style:list-level-properties text:list-level-position-and-space-mode="label-alignment">\
            <style:list-level-label-alignment text:label-followed-by="listtab" fo:text-indent="-4mm"\
             fo:margin-left="12mm"/></style:list-level-properties></text:list-level-style-bullet></text:list-style>\
            <text:list-style style:name="LN"><text:list-level-style-number text:level="1" style:num-suffix="."\
             style:num-format="1"><style:list-level-properties text:list-level-position-and-space-mode="label-alignment">\
            <style:list-level-label-alignment text:label-followed-by="listtab" fo:text-indent="-5mm"\
             fo:margin-left="7mm"/></style:list-level-properties></text:list-level-style-number>\
            <text:list-level-style-number text:level="2" style:num-suffix="." style:num-format="a">\
            <style:list-level-properties text:list-level-position-and-space-mode="label-alignment">\
            <style:list-level-label-alignment text:label-followed-by="listtab" fo:text-indent="-5mm"\
             fo:margin-left="14mm"/></style:list-level-properties></text:list-level-style-number></text:list-style>""";

    private String body() {
        StringBuilder out = new StringBuilder(16_384);
        out.append("<text:p text:style-name=\"Title\">").append(text(document.title())).append("</text:p>");
        for (String line : document.scope()) {
            out.append("<text:p text:style-name=\"Subtitle\">").append(text(line)).append("</text:p>");
        }
        out.append("<text:p text:style-name=\"Standard\"/>");
        blocks(document.blocks(), out, frame.contentWidth(document.landscape()), 1);
        return out.toString();
    }

    private void blocks(List<Block> blocks, StringBuilder out, double width, int listLevel) {
        for (Block block : blocks) {
            block(block, out, width, listLevel);
        }
    }

    private void block(Block block, StringBuilder out, double width, int listLevel) {
        switch (block) {
            case Heading h -> out.append("<text:h text:style-name=\"Heading_20_").append(h.level())
                    .append("\" text:outline-level=\"").append(h.level()).append("\">").append(inlines(h.content()))
                    .append("</text:h>");
            case Paragraph p -> out.append("<text:p text:style-name=\"").append(p.small() ? "Small" : "Text_20_body")
                    .append("\">").append(inlines(p.content())).append("</text:p>");
            case ListBlock l -> {
                out.append("<text:list text:style-name=\"").append(l.ordered() ? "LN" : "LB").append("\">");
                for (List<Block> item : l.items()) {
                    out.append("<text:list-item>");
                    if (item.isEmpty()) {
                        out.append("<text:p text:style-name=\"Text_20_body\"/>");
                    }
                    for (Block b : item) {
                        // Only paragraphs, headings and lists belong in a list item; others follow as text.
                        if (b instanceof Paragraph || b instanceof ListBlock) {
                            block(b, out, width, listLevel + 1);
                        } else {
                            out.append("<text:p text:style-name=\"Text_20_body\">")
                                    .append(text(plain(b))).append("</text:p>");
                        }
                    }
                    out.append("</text:list-item>");
                }
                out.append("</text:list>");
            }
            case CodeBlock c -> {
                for (String line : c.text().split("\n", -1)) {
                    out.append("<text:p text:style-name=\"Preformatted_20_Text\">").append(text(line)).append("</text:p>");
                }
                out.append("<text:p text:style-name=\"Small\"/>");
            }
            case Quote q -> {
                for (Block b : q.content()) {
                    if (b instanceof Paragraph p) {
                        out.append("<text:p text:style-name=\"Quotations\">").append(inlines(p.content()))
                                .append("</text:p>");
                    } else {
                        block(b, out, width, listLevel);
                    }
                }
            }
            case Table t -> table(t, out, width);
            case Image i -> out.append("<text:p text:style-name=\"Text_20_body\">").append(image(i, width))
                    .append("</text:p>");
            case PageBreak p -> out.append("<text:p text:style-name=\"PB\"/>");
            case Rule r -> out.append("<text:p text:style-name=\"HR\"/>");
        }
    }

    private void table(Table table, StringBuilder out, double width) {
        String name = "T" + (++tables);
        int total = Math.max(1, table.widths().stream().mapToInt(Integer::intValue).sum());
        automatic.append("<style:style style:name=\"").append(name).append("\" style:family=\"table\">")
                .append("<style:table-properties style:width=\"").append(mm(width))
                .append("\" table:align=\"margins\" fo:margin-top=\"1mm\" fo:margin-bottom=\"3mm\"/></style:style>");
        List<Double> columns = new ArrayList<>();
        for (int c = 0; c < table.widths().size(); c++) {
            double w = width * table.widths().get(c) / total;
            columns.add(w);
            automatic.append("<style:style style:name=\"").append(name).append('.').append(c)
                    .append("\" style:family=\"table-column\"><style:table-column-properties style:column-width=\"")
                    .append(mm(w)).append("\"/></style:style>");
        }
        if (table.minRowHeightMm() > 0) {
            automatic.append("<style:style style:name=\"").append(name).append(".R\" style:family=\"table-row\">")
                    .append("<style:table-row-properties style:min-row-height=\"").append(table.minRowHeightMm())
                    .append("mm\" fo:keep-together=\"always\"/></style:style>");
        }
        out.append("<table:table table:name=\"").append(name).append("\" table:style-name=\"").append(name).append("\">");
        for (int c = 0; c < table.widths().size(); c++) {
            out.append("<table:table-column table:style-name=\"").append(name).append('.').append(c).append("\"/>");
        }
        for (int r = 0; r < table.rows().size(); r++) {
            boolean header = r < table.headerRows();
            if (r == 0 && header) {
                out.append("<table:table-header-rows>");
            }
            out.append("<table:table-row")
                    .append(!header && table.minRowHeightMm() > 0 ? " table:style-name=\"" + name + ".R\"" : "")
                    .append('>');
            List<Cell> cells = table.rows().get(r);
            for (int c = 0; c < table.widths().size(); c++) {
                Cell cell = c < cells.size() ? cells.get(c) : new Cell(List.of(), false);
                out.append("<table:table-cell table:style-name=\"").append(cell.shade() || header ? "CS" : "C")
                        .append("\" office:value-type=\"string\">");
                if (cell.content().isEmpty()) {
                    out.append("<text:p text:style-name=\"Table_20_Contents\"/>");
                }
                for (Block b : cell.content()) {
                    if (b instanceof Paragraph p) {
                        out.append("<text:p text:style-name=\"").append(p.small() ? "Small" : "Table_20_Contents")
                                .append("\">").append(inlines(p.content())).append("</text:p>");
                    } else {
                        block(b, out, columns.get(c) - 3, 1);
                    }
                }
                out.append("</table:table-cell>");
            }
            out.append("</table:table-row>");
            if (header && r == table.headerRows() - 1) {
                out.append("</table:table-header-rows>");
            }
        }
        out.append("</table:table>");
    }

    private String image(Image image, double width) {
        double w = Math.min(width, image.width() * PX_TO_MM);
        double h = w * image.height() / Math.max(1, image.width());
        String path = picture(image);
        return "<draw:frame draw:style-name=\"fImg\" draw:name=\"" + esc(path) + "\" text:anchor-type=\"as-char\" svg:width=\""
                + mm(w) + "\" svg:height=\"" + mm(h) + "\" draw:z-index=\"1\"><draw:image xlink:href=\"" + esc(path)
                + "\" xlink:type=\"simple\" xlink:show=\"embed\" xlink:actuate=\"onLoad\"/>"
                + (image.alt() == null || image.alt().isBlank() ? "" : "<svg:desc>" + esc(image.alt()) + "</svg:desc>")
                + "</draw:frame>";
    }

    private String picture(Image image) {
        String extension = "image/png".equals(image.mediaType()) ? ".png" : ".jpg";
        String path = "Pictures/image" + (pictures.size() + 1) + extension;
        pictures.put(path, image.data());
        pictureTypes.put(path, image.mediaType());
        return path;
    }

    private String inlines(List<Inline> content) {
        StringBuilder out = new StringBuilder();
        for (Inline inline : content) {
            switch (inline) {
                case Text t -> {
                    String style = textStyle(t);
                    String text = text(t.text());
                    if (style != null) {
                        text = "<text:span text:style-name=\"" + style + "\">" + text + "</text:span>";
                    }
                    if (t.link() != null) {
                        text = "<text:a xlink:type=\"simple\" xlink:href=\"" + esc(t.link())
                                + "\" text:style-name=\"Internet_20_link\">" + text + "</text:a>";
                    }
                    out.append(text);
                }
                case Box b -> out.append("<draw:rect draw:style-name=\"gBox\" text:anchor-type=\"as-char\"")
                        .append(" svg:width=\"3.2mm\" svg:height=\"3.2mm\" draw:z-index=\"2\">")
                        .append("<text:p text:style-name=\"pBox\">").append(b.checked() ? "×" : "")
                        .append("</text:p></draw:rect><text:s/>");
                case LineBreak l -> out.append("<text:line-break/>");
            }
        }
        return out.toString();
    }

    /** The automatic text style of bold, italic, code and strikethrough together, or null for plain text. */
    private String textStyle(Text t) {
        if (!t.bold() && !t.italic() && !t.code() && !t.strike()) {
            return null;
        }
        String key = (t.bold() ? "b" : "") + (t.italic() ? "i" : "") + (t.code() ? "c" : "") + (t.strike() ? "s" : "");
        return textStyles.computeIfAbsent(key, k -> "T" + k);
    }

    private String textStyleXml() {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> style : textStyles.entrySet()) {
            String key = style.getKey();
            out.append("<style:style style:name=\"").append(style.getValue())
                    .append("\" style:family=\"text\"><style:text-properties")
                    .append(key.contains("b") ? " fo:font-weight=\"bold\"" : "")
                    .append(key.contains("i") ? " fo:font-style=\"italic\"" : "")
                    .append(key.contains("c") ? " style:font-name=\"Noto Sans Mono\" fo:font-size=\"8.5pt\""
                            + " fo:background-color=\"#f0f0f0\"" : "")
                    .append(key.contains("s") ? " style:text-line-through-style=\"solid\"" : "")
                    .append("/></style:style>");
        }
        return out.toString();
    }

    /** Plain text of a block that has no place where it stands (e.g. a table in a list item). */
    private static String plain(Block block) {
        return switch (block) {
            case Heading h -> ReportDocument.plainText(h.content());
            case Paragraph p -> ReportDocument.plainText(p.content());
            case CodeBlock c -> c.text();
            case Image i -> i.alt() == null ? "" : i.alt();
            default -> "";
        };
    }

    /**
     * Text for ODF: XML-escaped, with runs of spaces as {@code text:s}, tabs as {@code text:tab}
     * and newlines as line breaks (ODF collapses white space otherwise).
     */
    static String text(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length() + 16);
        int i = 0;
        while (i < value.length()) {
            char c = value.charAt(i);
            if (c == ' ') {
                int run = 0;
                while (i + run < value.length() && value.charAt(i + run) == ' ') {
                    run++;
                }
                // The first space stays a space unless it starts the text; the rest become text:s.
                int extra = i == 0 ? run : run - 1;
                if (i > 0) {
                    out.append(' ');
                }
                if (extra > 0) {
                    out.append(extra == 1 ? "<text:s/>" : "<text:s text:c=\"" + extra + "\"/>");
                }
                i += run;
                continue;
            }
            switch (c) {
                case '\t' -> out.append("<text:tab/>");
                case '\n' -> out.append("<text:line-break/>");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                default -> {
                    if (c >= 0x20 || c == '\r') {
                        if (c != '\r') {
                            out.append(c);
                        }
                    }
                }
            }
            i++;
        }
        return out.toString();
    }

    static String esc(String value) {
        return PdfWriter.esc(value).replace("\n", " ");
    }

    private static String mm(double value) {
        return String.format(Locale.ROOT, "%.2fmm", value);
    }
}
