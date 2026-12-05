/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import static org.buggywuggy.report.ReportDocument.cell;
import static org.buggywuggy.report.ReportDocument.widths;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.common.PageResponse;
import org.buggywuggy.issue.CollaborationDtos.CommentResponse;
import org.buggywuggy.issue.CollaborationDtos.IssueLinkResponse;
import org.buggywuggy.issue.CollaborationDtos.LinkDirection;
import org.buggywuggy.issue.CommentService;
import org.buggywuggy.issue.IssueDtos.ChildIssueRef;
import org.buggywuggy.issue.IssueDtos.IssueResponse;
import org.buggywuggy.issue.IssueDtos.IssueSummaryResponse;
import org.buggywuggy.issue.IssueDtos.RemoteLink;
import org.buggywuggy.issue.IssueHistory;
import org.buggywuggy.issue.IssueLinkService;
import org.buggywuggy.issue.IssueService;
import org.buggywuggy.report.ReportDocument.Cell;
import org.buggywuggy.report.ReportDocument.Text;
import org.buggywuggy.search.IssueQuery;
import org.buggywuggy.search.IssueSearchService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The issue list of a search (with its filter) and the report of one issue
 * (docs/plan-reports.md), read through the services of the screens.
 */
@Service
@Transactional(readOnly = true)
public class IssueReports {

    /** The columns an issue list can have, in this order. */
    public enum Column { KEY, TYPE, SUMMARY, PROJECT, STATUS, PRIORITY, RESOLUTION, ASSIGNEE, CREATED, UPDATED, URGENCY }

    /** The default columns: those of the list on the screen. */
    public static final List<Column> DEFAULT_COLUMNS = List.of(Column.KEY, Column.SUMMARY, Column.PROJECT,
            Column.STATUS, Column.PRIORITY, Column.ASSIGNEE, Column.UPDATED);

    /**
     * An issue list: the query of {@code /issues/search}, the columns (default those of the
     * screen) and an optional title (e.g. the name of a saved filter).
     */
    public record IssueListReportRequest(@NotNull @Valid IssueQuery query, @ApiNullable @Size(max = 11) List<Column> columns,
            @ApiNullable @Size(max = 200) String title, @ApiNullable @Size(max = 2000) String filterText) {
    }

    private static final int PAGE = 500;

    private final IssueSearchService search;
    private final IssueService issues;
    private final CommentService comments;
    private final IssueLinkService links;
    private final IssueImages images;
    private final int maxIssues;

    public IssueReports(IssueSearchService search, IssueService issues, CommentService comments,
            IssueLinkService links, IssueImages images,
            @Value("${buggywuggy.reports.max-issues:2000}") int maxIssues) {
        this.search = search;
        this.issues = issues;
        this.comments = comments;
        this.links = links;
        this.images = images;
        this.maxIssues = maxIssues;
    }

    public int maxIssues() {
        return maxIssues;
    }

    /** 4. The issues of a search, with the chosen columns; landscape. */
    public ReportDocument list(ReportContext c, IssueListReportRequest request) {
        List<Column> columns = request.columns() == null || request.columns().isEmpty() ? DEFAULT_COLUMNS
                : List.of(Column.values()).stream().filter(request.columns()::contains).toList();
        PageResponse<IssueSummaryResponse> first = search.search(c.user(), request.query(), 0, PAGE);
        if (first.total() > maxIssues) {
            throw ApiException.badRequest("report.too-large", first.total(), maxIssues);
        }
        List<IssueSummaryResponse> all = new ArrayList<>(first.items());
        for (int page = 1; all.size() < first.total() && page * PAGE < maxIssues + PAGE; page++) {
            List<IssueSummaryResponse> more = search.search(c.user(), request.query(), page, PAGE).items();
            if (more.isEmpty()) {
                break;
            }
            all.addAll(more);
        }
        String title = request.title() == null || request.title().isBlank() ? c.t("report.list.title") : request.title();
        ReportDocument document = new ReportDocument(title).landscape(true)
                .fileName("issues-" + (request.title() == null ? "" : ReportRenderer.filePart(request.title()) + "-")
                        + c.today());
        if (request.filterText() != null && !request.filterText().isBlank()) {
            document.scope(c.t("report.list.filter", request.filterText().strip()));
        }
        document.scope(c.t("report.list.count", all.size()));
        List<List<Cell>> rows = all.stream().map(i -> columns.stream().map(col -> cell(value(c, i, col))).toList())
                .toList();
        document.add(ReportDocument.table(columns.stream().map(IssueReports::width).toList(),
                columns.stream().map(col -> c.t("report.column." + col.name().toLowerCase(Locale.ROOT))).toList(),
                rows, 0));
        return document;
    }

    private static int width(Column column) {
        return switch (column) {
            case KEY -> 3;
            case SUMMARY -> 12;
            case PROJECT, ASSIGNEE -> 5;
            case STATUS, TYPE, RESOLUTION -> 4;
            case PRIORITY -> 3;
            case CREATED, UPDATED -> 5;
            case URGENCY -> 2;
        };
    }

    private static String value(ReportContext c, IssueSummaryResponse i, Column column) {
        return switch (column) {
            case KEY -> i.key();
            case TYPE -> i.issueType().name();
            case SUMMARY -> i.summary();
            case PROJECT -> i.project().name();
            case STATUS -> i.status().name();
            case PRIORITY -> i.priority() == null ? "" : i.priority().name();
            case RESOLUTION -> i.resolution() == null ? "" : i.resolution().name();
            case ASSIGNEE -> i.assignee() != null ? i.assignee().displayName()
                    : i.assigneeGroup() != null ? i.assigneeGroup().name() : "";
            case CREATED -> c.dateTime(i.createdAt());
            case UPDATED -> c.dateTime(i.updatedAt());
            case URGENCY -> i.urgency() == null ? "" : String.format(c.locale(), "%.1f", i.urgency());
        };
    }

    /** 5. One issue: fields, description, sub-tasks, links, comments and optionally its history. */
    public ReportDocument issue(ReportContext c, String issueKey, boolean history) {
        IssueResponse issue = issues.get(c.user(), issueKey);
        MarkdownToReport markdown = images.markdown(c, issue.key());
        ReportDocument document = new ReportDocument(issue.key() + " " + issue.summary())
                .fileName(issue.key() + "-" + c.today())
                .scope(issue.project().name() + " (" + issue.project().key() + ")");
        List<String[]> fields = new ArrayList<>();
        fields.add(new String[] {c.t("report.column.type"), issue.issueType().name()});
        fields.add(new String[] {c.t("report.column.status"), issue.status().name()
                + (issue.resolution() == null ? "" : " · " + issue.resolution().name())});
        add(fields, c.t("report.column.priority"), issue.priority() == null ? null : issue.priority().name());
        add(fields, c.t("report.assignee"), issue.assignee() != null ? issue.assignee().displayName()
                : issue.assigneeGroup() != null ? issue.assigneeGroup().name() : null);
        add(fields, c.t("report.reporter"), issue.reporter() == null ? null : issue.reporter().displayName());
        add(fields, c.t("report.parent"), issue.parent() == null ? null
                : issue.parent().key() + " " + issue.parent().summary());
        add(fields, c.t("report.components"), names(issue.components()));
        add(fields, c.t("report.labels"), String.join(", ", issue.labels()));
        add(fields, c.t("report.affectsVersions"), names(issue.affectsVersions()));
        add(fields, c.t("report.fixVersions"), names(issue.fixVersions()));
        add(fields, c.t("report.dueDate"), issue.dueDate() == null ? null : c.date(issue.dueDate()));
        fields.add(new String[] {c.t("report.created"), c.dateTime(issue.createdAt())});
        fields.add(new String[] {c.t("report.column.updated"), c.dateTime(issue.updatedAt())});
        add(fields, c.t("report.resolved"), issue.resolvedAt() == null ? null : c.dateTime(issue.resolvedAt()));
        if (issue.origin() != null) {
            add(fields, c.t("report.origin"), issue.origin().key()
                    + (issue.origin().url() == null ? "" : " · " + issue.origin().url()));
        }
        if (issue.restriction() != null && issue.restriction().restricted()) {
            fields.add(new String[] {c.t("report.restricted"), c.t("report.restrictedText")});
        }
        document.add(ReportDocument.fields(fields, 0));
        if (issue.description() != null && !issue.description().isBlank()) {
            document.heading(2, c.t("report.description"));
            document.addAll(markdown.blocks(issue.description()));
        }
        if (!issue.children().isEmpty()) {
            document.heading(2, c.t("report.children"));
            document.add(ReportDocument.table(widths(3, 12, 4, 4), List.of(c.t("report.issue"), c.t("report.summary"),
                    c.t("report.column.type"), c.t("report.column.status")), issue.children().stream()
                            .map((ChildIssueRef ch) -> List.of(cell(ch.key()), cell(ch.summary()),
                                    cell(ch.issueType().name()), cell(ch.status().name()))).toList(), 0));
        }
        List<IssueLinkResponse> linked = links.list(c.user(), issue.key());
        if (!linked.isEmpty() || !issue.remoteLinks().isEmpty()) {
            document.heading(2, c.t("report.links"));
            List<List<Cell>> rows = new ArrayList<>();
            for (IssueLinkResponse link : linked) {
                rows.add(List.of(cell(link.direction() == LinkDirection.OUTWARD ? link.type().outward() : link.type().inward()),
                        cell(link.issue().key() + " " + link.issue().summary()), cell(link.issue().status().name())));
            }
            for (RemoteLink link : issue.remoteLinks()) {
                rows.add(List.of(cell(c.t("report.remoteLink")),
                        cell(new Text(link.title() == null || link.title().isBlank() ? link.url() : link.title(),
                                false, false, false, false, safe(link.url()))), cell("")));
            }
            document.add(ReportDocument.table(widths(4, 12, 4), List.of(c.t("report.linkType"), c.t("report.issue"),
                    c.t("report.column.status")), rows, 0));
        }
        List<CommentResponse> list = comments.list(c.user(), issue.key());
        if (!list.isEmpty()) {
            document.heading(2, c.t("report.comments"));
            for (CommentResponse comment : list) {
                String head = (comment.author() == null ? c.t("report.unknown") : comment.author().displayName())
                        + " · " + c.dateTime(comment.createdAt())
                        + (comment.timeSpentMinutes() == null ? "" : " · " + c.t("report.timeSpent",
                                c.minutes(comment.timeSpentMinutes())));
                document.paragraph(Text.bold(head));
                document.addAll(markdown.blocks(comment.body()));
            }
        }
        if (history) {
            List<IssueHistory.Entry> entries = issues.history(c.user(), issue.key());
            document.heading(2, c.t("report.history"));
            List<List<Cell>> rows = new ArrayList<>();
            for (IssueHistory.Entry entry : entries) {
                for (IssueHistory.Item item : entry.items()) {
                    rows.add(List.of(cell(c.dateTime(entry.createdAt())),
                            cell(entry.author() == null ? "" : entry.author().displayName()),
                            cell(c.t("report.field." + item.field())),
                            cell(shorten(text(item.fromText(), item.from()))),
                            cell(shorten(text(item.toText(), item.to())))));
                }
            }
            document.add(ReportDocument.table(widths(5, 5, 4, 8, 8), List.of(c.t("report.when"), c.t("report.by"),
                    c.t("report.field"), c.t("report.from"), c.t("report.to")), rows, 0));
        }
        return document;
    }

    private static void add(List<String[]> fields, String label, String value) {
        if (value != null && !value.isBlank()) {
            fields.add(new String[] {label, value});
        }
    }

    private static String names(List<org.buggywuggy.issue.IssueFieldStore.Named> list) {
        return list.stream().map(org.buggywuggy.issue.IssueFieldStore.Named::name).collect(Collectors.joining(", "));
    }

    private static String text(String text, String value) {
        return text != null ? text : value == null ? "" : value;
    }

    /** History of long texts (descriptions) is shortened; the report is about what changed when. */
    private static String shorten(String text) {
        return text.length() > 300 ? text.substring(0, 300) + "…" : text;
    }

    private static String safe(String url) {
        return url != null && url.matches("(?i)^https?://.*") ? url : null;
    }
}
