/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import org.buggywuggy.report.ReportDocument.Block;
import org.buggywuggy.report.ReportDocument.Box;
import org.buggywuggy.report.ReportDocument.CodeBlock;
import org.buggywuggy.report.ReportDocument.Image;
import org.buggywuggy.report.ReportDocument.ListBlock;
import org.buggywuggy.report.ReportDocument.Paragraph;
import org.buggywuggy.report.ReportDocument.Table;
import org.buggywuggy.report.ReportDocument.Text;
import org.junit.jupiter.api.Test;

class MarkdownToReportTest {

    private final Image shot = ReportWritersTest.png(10, 10);
    private final MarkdownToReport markdown = new MarkdownToReport("https://bw.example.org/",
            src -> src.equals("attachment:a.png") ? Optional.of(shot) : Optional.empty());

    @Test
    void taskListItemsGetABoxInFrontOfTheirText() {
        ListBlock list = (ListBlock) markdown.blocks("- [x] done\n- [ ] open\n- plain").getFirst();
        Paragraph done = (Paragraph) list.items().get(0).getFirst();
        assertThat(done.content().getFirst()).isEqualTo(new Box(true));
        assertThat(ReportDocument.plainText(done.content())).isEqualTo("[x]done");
        assertThat(((Paragraph) list.items().get(1).getFirst()).content().getFirst()).isEqualTo(new Box(false));
        assertThat(((Paragraph) list.items().get(2).getFirst()).content()).noneMatch(i -> i instanceof Box);
    }

    @Test
    void tablesKnowTheirHeaderRow() {
        Table table = (Table) markdown.blocks("| N | V |\n|---|---|\n| a | 1 |").getFirst();
        assertThat(table.headerRows()).isEqualTo(1);
        assertThat(table.rows()).hasSize(2);
        assertThat(table.rows().getFirst().getFirst().shade()).isTrue();
        assertThat(table.widths()).hasSize(2);
    }

    @Test
    void imagesOnlyFromTheIssueAndSafeLinks() {
        List<Block> blocks = markdown.blocks("Before ![a](attachment:a.png) after ![b](attachment:b.png)"
                + " [x](javascript:alert(1)) [y](/browse/A-1) <b>raw</b>");
        assertThat(blocks.get(1)).isSameAs(shot);
        Paragraph after = (Paragraph) blocks.get(2);
        List<Text> texts = after.content().stream().map(Text.class::cast).toList();
        assertThat(texts).anyMatch(t -> t.text().equals("b") && t.link() == null);
        assertThat(texts).anyMatch(t -> t.text().equals("x") && t.link() == null);
        assertThat(texts).anyMatch(t -> t.text().equals("y") && "https://bw.example.org/browse/A-1".equals(t.link()));
        assertThat(texts).anyMatch(t -> t.text().equals("<b>") && t.code());
    }

    @Test
    void codeBlocksKeepTheirText() {
        assertThat(markdown.blocks("```\n a  b\n```").getFirst()).isEqualTo(new CodeBlock(" a  b"));
        assertThat(markdown.blocks("  ")).isEmpty();
        assertThat(markdown.blocks(null)).isEmpty();
    }
}
