/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import java.util.Locale;

/**
 * What is on every page of a report, around its content: paper, the header (logo, organisation,
 * project) and the footer (who made it when, page x of y).
 *
 * @param pageLabel the text of "page x of y" with {@code {0}} for the page and {@code {1}} for
 *     the number of pages
 * @param supportLine the second line of the footer: made with BuggyWuggy, and whether this
 *     installation supports the project with a donation (null: none)
 */
public record ReportFrame(Paper paper, Locale locale, String organisation, ReportDocument.Image logo,
        String context, String madeBy, String pageLabel, String supportLine) {

    /** Paper sizes in millimetres. */
    public enum Paper {
        A4(210, 297), LETTER(215.9, 279.4);

        private final double width;
        private final double height;

        Paper(double width, double height) {
            this.width = width;
            this.height = height;
        }

        public double width(boolean landscape) {
            return landscape ? height : width;
        }

        public double height(boolean landscape) {
            return landscape ? width : height;
        }
    }

    /** Margins in millimetres: top and bottom leave room for header and footer. */
    public static final double MARGIN_SIDE = 15;
    public static final double MARGIN_TOP = 24;
    public static final double MARGIN_BOTTOM = 18;

    /** The width for content, in millimetres. */
    public double contentWidth(boolean landscape) {
        return paper.width(landscape) - 2 * MARGIN_SIDE;
    }

    /** The parts of {@link #pageLabel} around the page number and the count: three strings. */
    public String[] pageLabelParts() {
        String label = pageLabel == null ? "{0} / {1}" : pageLabel;
        int page = label.indexOf("{0}");
        int count = label.indexOf("{1}");
        if (page < 0 || count < 0 || count < page) {
            return new String[] {"", " / ", ""};
        }
        return new String[] {label.substring(0, page), label.substring(page + 3, count), label.substring(count + 3)};
    }
}
