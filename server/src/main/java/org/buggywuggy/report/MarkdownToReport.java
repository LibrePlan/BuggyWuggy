/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.buggywuggy.report.ReportDocument.Block;
import org.buggywuggy.report.ReportDocument.Box;
import org.buggywuggy.report.ReportDocument.Cell;
import org.buggywuggy.report.ReportDocument.CodeBlock;
import org.buggywuggy.report.ReportDocument.Heading;
import org.buggywuggy.report.ReportDocument.Inline;
import org.buggywuggy.report.ReportDocument.LineBreak;
import org.buggywuggy.report.ReportDocument.ListBlock;
import org.buggywuggy.report.ReportDocument.Paragraph;
import org.buggywuggy.report.ReportDocument.Quote;
import org.buggywuggy.report.ReportDocument.Rule;
import org.buggywuggy.report.ReportDocument.Table;
import org.buggywuggy.report.ReportDocument.Text;
import org.commonmark.Extension;
import org.commonmark.ext.autolink.AutolinkExtension;
import org.commonmark.ext.gfm.strikethrough.Strikethrough;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemMarker;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;

/**
 * Markdown of issues, steps and comments as report blocks, with the same extensions as the web
 * and the mails (tables, strikethrough, task lists, autolinks). Raw HTML is shown as text, as
 * the web does. Images come from {@code images} (the issue's own attachments); others become
 * their link.
 */
public final class MarkdownToReport {

    private static final List<Extension> EXTENSIONS = List.of(TablesExtension.create(),
            StrikethroughExtension.create(), TaskListItemsExtension.create(), AutolinkExtension.create());
    private static final Parser PARSER = Parser.builder().extensions(EXTENSIONS).build();
    private static final Pattern SAFE = Pattern.compile("^(https?:|mailto:)", Pattern.CASE_INSENSITIVE);

    private final String baseUrl;
    private final Function<String, Optional<ReportDocument.Image>> images;

    /**
     * @param baseUrl the address of BuggyWuggy, for relative links; may be null
     * @param images an image for the {@code src} of a Markdown image, or empty
     */
    public MarkdownToReport(String baseUrl, Function<String, Optional<ReportDocument.Image>> images) {
        this.baseUrl = baseUrl == null ? null : baseUrl.replaceAll("/+$", "");
        this.images = images;
    }

    /** Without images and relative links. */
    public static MarkdownToReport plain() {
        return new MarkdownToReport(null, src -> Optional.empty());
    }

    public List<Block> blocks(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return List.of();
        }
        List<Block> out = new ArrayList<>();
        children(PARSER.parse(markdown), out);
        return out;
    }

    private void children(Node parent, List<Block> out) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNext()) {
            block(node, out);
        }
    }

    private void block(Node node, List<Block> out) {
        switch (node) {
            case org.commonmark.node.Heading h -> out.add(new Heading(Math.min(3, Math.max(1, h.getLevel())), inlines(h)));
            case org.commonmark.node.Paragraph p -> paragraph(p, out);
            case BulletList list -> out.add(list(list, false));
            case OrderedList list -> out.add(list(list, true));
            case FencedCodeBlock code -> out.add(new CodeBlock(trimEnd(code.getLiteral())));
            case IndentedCodeBlock code -> out.add(new CodeBlock(trimEnd(code.getLiteral())));
            case HtmlBlock html -> out.add(new CodeBlock(trimEnd(html.getLiteral())));
            case BlockQuote quote -> {
                List<Block> inner = new ArrayList<>();
                children(quote, inner);
                out.add(new Quote(inner));
            }
            case ThematicBreak t -> out.add(new Rule());
            case TableBlock table -> out.add(table(table));
            default -> children(node, out);
        }
    }

    /** A paragraph; an image in it becomes a block of its own. */
    private void paragraph(org.commonmark.node.Paragraph p, List<Block> out) {
        List<Inline> run = new ArrayList<>();
        for (Node node = p.getFirstChild(); node != null; node = node.getNext()) {
            if (node instanceof Image image) {
                Optional<ReportDocument.Image> found = images.apply(image.getDestination());
                if (found.isPresent()) {
                    if (!run.isEmpty()) {
                        out.add(new Paragraph(List.copyOf(run), false));
                        run.clear();
                    }
                    out.add(found.get());
                    continue;
                }
            }
            inline(node, run, false, false, false, null);
        }
        if (!run.isEmpty()) {
            out.add(new Paragraph(List.copyOf(run), false));
        }
    }

    private ListBlock list(Node list, boolean ordered) {
        List<List<Block>> items = new ArrayList<>();
        for (Node item = list.getFirstChild(); item != null; item = item.getNext()) {
            if (item instanceof ListItem) {
                // A task list item: its marker becomes a box in front of the first paragraph.
                Box box = taskBox(item);
                List<Block> blocks = new ArrayList<>();
                children(item, blocks);
                if (box != null) {
                    if (!blocks.isEmpty() && blocks.getFirst() instanceof Paragraph p) {
                        List<Inline> content = new ArrayList<>();
                        content.add(box);
                        content.addAll(p.content());
                        blocks.set(0, new Paragraph(content, p.small()));
                    } else {
                        blocks.addFirst(new Paragraph(List.of(box), false));
                    }
                }
                items.add(blocks);
            }
        }
        return new ListBlock(ordered, items);
    }

    private static Box taskBox(Node item) {
        for (Node node = item.getFirstChild(); node != null; node = node.getNext()) {
            if (node instanceof TaskListItemMarker marker) {
                marker.unlink();
                return new Box(marker.isChecked());
            }
            if (node.getFirstChild() instanceof TaskListItemMarker marker) {
                marker.unlink();
                return new Box(marker.isChecked());
            }
        }
        return null;
    }

    private Table table(TableBlock table) {
        List<List<Cell>> rows = new ArrayList<>();
        int header = 0;
        int columns = 0;
        for (Node section = table.getFirstChild(); section != null; section = section.getNext()) {
            for (Node row = section.getFirstChild(); row != null; row = row.getNext()) {
                if (!(row instanceof TableRow)) {
                    continue;
                }
                List<Cell> cells = new ArrayList<>();
                boolean headerRow = section instanceof TableHead;
                for (Node c = row.getFirstChild(); c != null; c = c.getNext()) {
                    if (c instanceof TableCell cell) {
                        headerRow |= cell.isHeader();
                        List<Inline> content = inlines(cell);
                        cells.add(new Cell(content.isEmpty() ? List.of() : List.of(new Paragraph(content, false)),
                                cell.isHeader()));
                    }
                }
                columns = Math.max(columns, cells.size());
                rows.add(cells);
                if (headerRow && rows.size() == header + 1) {
                    header++;
                }
            }
        }
        List<Integer> widths = new ArrayList<>();
        for (int i = 0; i < columns; i++) {
            widths.add(1);
        }
        for (List<Cell> row : rows) {
            while (row.size() < columns) {
                row.add(new Cell(List.of(), false));
            }
        }
        return new Table(widths, header, rows, 0);
    }

    private List<Inline> inlines(Node parent) {
        List<Inline> out = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNext()) {
            inline(node, out, false, false, false, null);
        }
        return out;
    }

    private void inline(Node node, List<Inline> out, boolean bold, boolean italic, boolean strike, String link) {
        switch (node) {
            case org.commonmark.node.Text t -> out.add(new Text(t.getLiteral(), bold, italic, false, strike, link));
            case Code c -> out.add(new Text(c.getLiteral(), bold, italic, true, strike, link));
            case StrongEmphasis s -> each(s, out, true, italic, strike, link);
            case Emphasis e -> each(e, out, bold, true, strike, link);
            case Strikethrough s -> each(s, out, bold, italic, true, link);
            case Link l -> {
                String url = absolute(l.getDestination());
                int before = out.size();
                each(l, out, bold, italic, strike, url);
                if (out.size() == before) {
                    out.add(new Text(l.getDestination(), bold, italic, false, strike, url));
                }
            }
            case Image i -> {
                // Not one of the issue's attachments: its text and its address.
                String alt = ReportDocument.plainText(inlines(i));
                String url = absolute(i.getDestination());
                out.add(new Text(alt.isBlank() ? i.getDestination() : alt, bold, italic, false, strike, url));
            }
            case SoftLineBreak b -> out.add(new Text(" ", bold, italic, false, strike, link));
            case HardLineBreak b -> out.add(new LineBreak());
            case HtmlInline h -> out.add(new Text(h.getLiteral(), bold, italic, true, strike, link));
            case TaskListItemMarker m -> out.add(new Box(m.isChecked()));
            default -> each(node, out, bold, italic, strike, link);
        }
    }

    private void each(Node parent, List<Inline> out, boolean bold, boolean italic, boolean strike, String link) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNext()) {
            inline(node, out, bold, italic, strike, link);
        }
    }

    /** An absolute, safe address, or null (then it is shown without a link). */
    private String absolute(String destination) {
        if (destination == null || destination.isBlank()) {
            return null;
        }
        if (SAFE.matcher(destination).find()) {
            return destination;
        }
        if (destination.startsWith("/") && baseUrl != null) {
            return baseUrl + destination;
        }
        return null;
    }

    private static String trimEnd(String text) {
        return text == null ? "" : text.replaceAll("\\s+$", "");
    }
}
