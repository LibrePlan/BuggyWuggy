/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A report as a simple document (docs/plan-reports.md): what {@link OdtWriter} and
 * {@link PdfWriter} both understand. Reports build one with the helpers here; Markdown becomes
 * blocks through {@link MarkdownToReport}.
 */
public final class ReportDocument {

    /** A piece of text in a paragraph. */
    public sealed interface Inline permits Text, Box, LineBreak {
    }

    /**
     * Text with its layout. {@code link} is an absolute URL or null.
     */
    public record Text(String text, boolean bold, boolean italic, boolean code, boolean strike, String link)
            implements Inline {

        public static Text plain(String text) {
            return new Text(text, false, false, false, false, null);
        }

        public static Text bold(String text) {
            return new Text(text, true, false, false, false, null);
        }

        public static Text italic(String text) {
            return new Text(text, false, true, false, false, null);
        }
    }

    /** A check box to tick on paper: drawn, so it does not depend on a font. */
    public record Box(boolean checked) implements Inline {
    }

    public record LineBreak() implements Inline {
    }

    public sealed interface Block permits Heading, Paragraph, ListBlock, CodeBlock, Quote, Table, Image, PageBreak,
            Rule {
    }

    /** Level 1 to 3. */
    public record Heading(int level, List<Inline> content) implements Block {
    }

    /** {@code small} for secondary text (dimmed, smaller). */
    public record Paragraph(List<Inline> content, boolean small) implements Block {
    }

    public record ListBlock(boolean ordered, List<List<Block>> items) implements Block {
    }

    public record CodeBlock(String text) implements Block {
    }

    public record Quote(List<Block> content) implements Block {
    }

    /** A cell: its blocks; {@code shade} for header-like cells. */
    public record Cell(List<Block> content, boolean shade) {
    }

    /**
     * A table. {@code widths} are relative column widths; {@code headerRows} repeat on every page;
     * {@code minRowHeightMm} leaves room to write in (0 for none).
     */
    public record Table(List<Integer> widths, int headerRows, List<List<Cell>> rows, int minRowHeightMm)
            implements Block {
    }

    /** An image: PNG or JPEG bytes, with its size in pixels. */
    public record Image(byte[] data, String mediaType, int width, int height, String alt) implements Block {
    }

    public record PageBreak() implements Block {
    }

    /** A horizontal line. */
    public record Rule() implements Block {
    }

    private final String title;
    private final List<String> scope = new ArrayList<>();
    private final List<Block> blocks = new ArrayList<>();
    private boolean landscape;
    private String fileName;

    public ReportDocument(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }

    /** What the report covers (project, filter, period…): lines under the title. */
    public List<String> scope() {
        return scope;
    }

    public List<Block> blocks() {
        return blocks;
    }

    public boolean landscape() {
        return landscape;
    }

    public ReportDocument landscape(boolean value) {
        this.landscape = value;
        return this;
    }

    /** The file name without extension, e.g. {@code SHOP-tests-2026-12-05}. */
    public String fileName() {
        return fileName;
    }

    public ReportDocument fileName(String value) {
        this.fileName = value;
        return this;
    }

    public ReportDocument scope(String line) {
        if (line != null && !line.isBlank()) {
            scope.add(line);
        }
        return this;
    }

    public ReportDocument add(Block block) {
        blocks.add(block);
        return this;
    }

    public ReportDocument addAll(List<Block> more) {
        blocks.addAll(more);
        return this;
    }

    public ReportDocument heading(int level, String text) {
        return add(new Heading(level, List.of(Text.plain(text))));
    }

    public ReportDocument paragraph(Inline... content) {
        return add(new Paragraph(List.of(content), false));
    }

    public ReportDocument small(String text) {
        return add(new Paragraph(List.of(Text.plain(text)), true));
    }

    // Helpers for tables.

    public static Paragraph para(Inline... content) {
        return new Paragraph(List.of(content), false);
    }

    public static Cell cell(String text) {
        return new Cell(text == null || text.isEmpty() ? List.of() : List.of(para(Text.plain(text))), false);
    }

    public static Cell cell(Inline... content) {
        return new Cell(List.of(para(content)), false);
    }

    public static Cell cell(List<Block> content) {
        return new Cell(content, false);
    }

    public static Cell head(String text) {
        return new Cell(List.of(para(Text.bold(text))), true);
    }

    /** A table with one header row of {@code headers}. */
    public static Table table(List<Integer> widths, List<String> headers, List<List<Cell>> rows, int minRowHeightMm) {
        List<List<Cell>> all = new ArrayList<>();
        all.add(headers.stream().map(ReportDocument::head).toList());
        all.addAll(rows);
        return new Table(widths, 1, all, minRowHeightMm);
    }

    public static List<Integer> widths(Integer... values) {
        return Arrays.asList(values);
    }

    /** Label–value rows, the label shaded. */
    public static Table fields(List<String[]> rows, int minRowHeightMm) {
        return new Table(widths(1, 3), 0, rows.stream()
                .map(r -> List.of(head(r[0]), cell(r[1]))).toList(), minRowHeightMm);
    }

    /** Plain text of inline content, e.g. for alt texts and tests. */
    public static String plainText(List<Inline> content) {
        StringBuilder out = new StringBuilder();
        for (Inline inline : content) {
            switch (inline) {
                case Text t -> out.append(t.text());
                case Box b -> out.append(b.checked() ? "[x]" : "[ ]");
                case LineBreak l -> out.append('\n');
            }
        }
        return out.toString();
    }
}
