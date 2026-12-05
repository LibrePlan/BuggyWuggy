/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import static org.buggywuggy.report.ReportDocument.cell;
import static org.buggywuggy.report.ReportDocument.widths;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.issue.IssueVisibility;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.report.ReportDocument.Cell;
import org.buggywuggy.report.ReportDocument.Text;
import org.buggywuggy.timetracking.BudgetService;
import org.buggywuggy.timetracking.BudgetService.BudgetResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reports about a project as a whole (docs/plan-reports.md): the time booked in a period, and
 * the release notes of a version. Hours are open to everyone who sees the issue, money only to
 * budget managers (docs/plan-time-tracking.md).
 */
@Service
@Transactional(readOnly = true)
public class ProjectReports {

    public enum Per { DAY, WEEK }

    /** One time entry: when (in the user's zone), who, which issue, how long, what it cost. */
    record Entry(LocalDate date, String person, String issueKey, String summary, long issueNumber, int minutes,
            BigDecimal cost) {
    }

    private final ProjectService projects;
    private final IssueVisibility visibility;
    private final BudgetService budgets;
    private final NamedParameterJdbcTemplate jdbc;
    private final IssueImages images;
    private final int maxTimeEntries;

    public ProjectReports(ProjectService projects, IssueVisibility visibility, BudgetService budgets,
            NamedParameterJdbcTemplate jdbc, IssueImages images,
            @Value("${buggywuggy.reports.max-time-entries:20000}") int maxTimeEntries) {
        this.projects = projects;
        this.visibility = visibility;
        this.budgets = budgets;
        this.jdbc = jdbc;
        this.images = images;
        this.maxTimeEntries = maxTimeEntries;
    }

    /**
     * 6. The time booked in a project from {@code from} to {@code to} (both included, in the
     * user's time zone), optionally of one person: per person, per issue and per day or week.
     */
    public ReportDocument time(ReportContext c, String projectKey, LocalDate from, LocalDate to, Long userId, Per per,
            boolean costs) {
        ProjectAccess access = projects.access(c.user(), projectKey);
        if (costs && !access.has(ProjectPermission.MANAGE_BUDGET)) {
            throw ApiException.forbidden("report.costs-forbidden");
        }
        if (from == null || to == null || to.isBefore(from)) {
            throw ApiException.badRequest("report.period-invalid");
        }
        MapSqlParameterSource params = new MapSqlParameterSource("project", access.projectId())
                .addValue("from", Timestamp.from(from.atStartOfDay(c.zone()).toInstant()))
                .addValue("to", Timestamp.from(to.plusDays(1).atStartOfDay(c.zone()).toInstant()))
                .addValue("user", userId);
        visibility.bind(c.user(), params);
        String where = """
                t.project_id = :project and t.created_at >= :from and t.created_at < :to
                  and (cast(:user as bigint) is null or t.user_id = :user)
                  and %s""".formatted(IssueVisibility.ISSUE_VISIBLE);
        Long count = jdbc.queryForObject("select count(*) from time_entry t join issue i on i.id = t.issue_id where "
                + where, params, Long.class);
        if (count != null && count > maxTimeEntries) {
            throw ApiException.badRequest("report.too-many-entries", count, maxTimeEntries);
        }
        List<Entry> entries = jdbc.query("""
                select t.created_at, coalesce(u.display_name, '') as person, p.key || '-' || i.number as key,
                       i.summary, i.number, t.minutes, t.cost
                from time_entry t
                join issue i on i.id = t.issue_id
                join project p on p.id = i.project_id
                left join user_account u on u.id = t.user_id
                where %s
                order by t.created_at""".formatted(where), params, (rs, n) -> new Entry(
                        rs.getTimestamp("created_at").toInstant().atZone(c.zone()).toLocalDate(),
                        rs.getString("person"), rs.getString("key"), rs.getString("summary"), rs.getLong("number"),
                        rs.getInt("minutes"), rs.getBigDecimal("cost")));
        String person = userId == null ? null : jdbc.query("select display_name from user_account where id = :user",
                params, rs -> rs.next() ? rs.getString(1) : null);
        BudgetResponse budget = costs ? budgets.budget(c.user(), projectKey) : null;
        String currency = budget == null ? null : budget.currency();
        ReportDocument document = new ReportDocument(c.t("report.time.title"))
                .fileName(access.project().getProjectKey() + "-time-" + from + "-" + to)
                .scope(TestReports.project(access))
                .scope(c.t("report.time.period", c.date(from), c.date(to)))
                .scope(person == null ? null : c.t("report.time.person", person));
        long total = entries.stream().mapToLong(Entry::minutes).sum();
        List<String[]> summary = new ArrayList<>();
        summary.add(new String[] {c.t("report.time.total"), c.hours(total) + " " + c.t("report.time.hoursUnit")});
        if (costs) {
            summary.add(new String[] {c.t("report.time.cost"), c.money(sum(entries), currency)});
            if (budget.amount() != null) {
                summary.add(new String[] {c.t("report.time.budget"), c.money(budget.amount(), currency)});
                summary.add(new String[] {c.t("report.time.used"), c.money(budget.used(), currency)});
                summary.add(new String[] {c.t("report.time.remaining"), c.money(budget.remaining(), currency)});
            }
        }
        document.add(ReportDocument.fields(summary, 0));
        if (entries.isEmpty()) {
            document.paragraph(Text.italic(c.t("report.time.none")));
            return document;
        }
        List<String> headers = new ArrayList<>(List.of(c.t("report.time.personColumn"), c.t("report.time.hours")));
        if (costs) {
            headers.add(c.t("report.time.cost"));
        }
        document.heading(2, c.t("report.time.perPerson"));
        document.add(ReportDocument.table(costs ? widths(8, 3, 4) : widths(8, 3), headers,
                rows(c, group(entries, Entry::person), costs, currency), 0));
        document.heading(2, c.t("report.time.perIssue"));
        Map<String, List<Entry>> byIssue = new LinkedHashMap<>();
        for (Entry e : entries) {
            byIssue.computeIfAbsent(e.issueKey(), k -> new ArrayList<>()).add(e);
        }
        List<List<Cell>> issueRows = new ArrayList<>();
        byIssue.values().stream()
                .sorted((a, b) -> Long.compare(a.getFirst().issueNumber(), b.getFirst().issueNumber()))
                .forEach(list -> {
                    List<Cell> row = new ArrayList<>(List.of(cell(list.getFirst().issueKey()),
                            cell(list.getFirst().summary()), cell(c.hours(minutes(list)))));
                    if (costs) {
                        row.add(cell(c.money(sum(list), currency)));
                    }
                    issueRows.add(row);
                });
        List<String> issueHeaders = new ArrayList<>(List.of(c.t("report.issue"), c.t("report.summary"),
                c.t("report.time.hours")));
        if (costs) {
            issueHeaders.add(c.t("report.time.cost"));
        }
        document.add(ReportDocument.table(costs ? widths(3, 12, 3, 4) : widths(3, 12, 3), issueHeaders, issueRows, 0));
        document.heading(2, c.t(per == Per.WEEK ? "report.time.perWeek" : "report.time.perDay"));
        Map<String, List<Entry>> byPeriod = new LinkedHashMap<>();
        for (Entry e : entries) {
            String period = per == Per.WEEK
                    ? c.t("report.time.week", e.date().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR),
                            c.date(e.date().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))))
                    : c.date(e.date());
            byPeriod.computeIfAbsent(period + "\u0000" + e.person(), k -> new ArrayList<>()).add(e);
        }
        List<List<Cell>> periodRows = new ArrayList<>();
        for (Map.Entry<String, List<Entry>> group : byPeriod.entrySet()) {
            String[] parts = group.getKey().split("\u0000", 2);
            List<Cell> row = new ArrayList<>(List.of(cell(parts[0]), cell(parts[1]), cell(c.hours(minutes(group.getValue())))));
            if (costs) {
                row.add(cell(c.money(sum(group.getValue()), currency)));
            }
            periodRows.add(row);
        }
        List<String> periodHeaders = new ArrayList<>(List.of(c.t(per == Per.WEEK ? "report.time.weekColumn"
                : "report.date"), c.t("report.time.personColumn"), c.t("report.time.hours")));
        if (costs) {
            periodHeaders.add(c.t("report.time.cost"));
        }
        document.add(ReportDocument.table(costs ? widths(6, 8, 3, 4) : widths(6, 8, 3), periodHeaders, periodRows, 0));
        return document;
    }

    private static Map<String, List<Entry>> group(List<Entry> entries, java.util.function.Function<Entry, String> key) {
        Map<String, List<Entry>> out = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Entry e : entries) {
            out.computeIfAbsent(key.apply(e), k -> new ArrayList<>()).add(e);
        }
        return out;
    }

    private static List<List<Cell>> rows(ReportContext c, Map<String, List<Entry>> groups, boolean costs, String currency) {
        List<List<Cell>> rows = new ArrayList<>();
        for (Map.Entry<String, List<Entry>> group : groups.entrySet()) {
            List<Cell> row = new ArrayList<>(List.of(cell(group.getKey().isBlank() ? c.t("report.unknown") : group.getKey()),
                    cell(c.hours(minutes(group.getValue())))));
            if (costs) {
                row.add(cell(c.money(sum(group.getValue()), currency)));
            }
            rows.add(row);
        }
        return rows;
    }

    private static long minutes(List<Entry> entries) {
        return entries.stream().mapToLong(Entry::minutes).sum();
    }

    private static BigDecimal sum(List<Entry> entries) {
        return entries.stream().map(Entry::cost).filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** One issue in the release notes. */
    record NoteRow(String key, String summary, String type, int typeOrder, String description, boolean resolved) {
    }

    /**
     * 7. The release notes of a version: the issues with it as fix version, per issue type.
     * {@code onlyPublic}: only issues every member of the project may see, for readers outside.
     */
    public ReportDocument releaseNotes(ReportContext c, String projectKey, long versionId, boolean onlyPublic,
            boolean descriptions) {
        ProjectAccess access = projects.access(c.user(), projectKey);
        MapSqlParameterSource params = new MapSqlParameterSource("project", access.projectId())
                .addValue("version", versionId);
        Map<String, Object> version = jdbc.query("""
                select name, description, release_date, released from project_version
                where id = :version and project_id = :project""", params, rs -> rs.next() ? Map.<String, Object>of(
                        "name", rs.getString("name"),
                        "description", rs.getString("description") == null ? "" : rs.getString("description"),
                        "date", rs.getObject("release_date", LocalDate.class) == null ? ""
                                : rs.getObject("release_date", LocalDate.class),
                        "released", rs.getBoolean("released")) : null);
        if (version == null) {
            throw ApiException.notFound("report.version-not-found", versionId);
        }
        visibility.bind(c.user(), params);
        List<NoteRow> rows = jdbc.query("""
                select p.key || '-' || i.number as key, i.summary, t.name as type, t.id as type_id, i.description,
                       s.category = 'DONE' as resolved
                from issue i
                join project p on p.id = i.project_id
                join issue_type t on t.id = i.issue_type_id
                join status s on s.id = i.status_id
                join issue_version v on v.issue_id = i.id and v.kind = 'FIX' and v.version_id = :version
                where i.project_id = :project and %s %s
                order by t.id, i.number""".formatted(IssueVisibility.ISSUE_VISIBLE,
                        onlyPublic ? "and not i.restricted" : ""), params, (rs, n) -> new NoteRow(rs.getString("key"),
                                rs.getString("summary"), rs.getString("type"), (int) rs.getLong("type_id"),
                                rs.getString("description"), rs.getBoolean("resolved")));
        String name = (String) version.get("name");
        ReportDocument document = new ReportDocument(c.t("report.notes.title", name))
                .fileName(access.project().getProjectKey() + "-release-notes-" + ReportRenderer.filePart(name))
                .scope(TestReports.project(access))
                .scope(version.get("date") instanceof LocalDate date ? c.t("report.notes.date", c.date(date)) : null)
                .scope(onlyPublic ? c.t("report.notes.onlyPublic") : null);
        MarkdownToReport markdown = MarkdownToReport.plain();
        String about = (String) version.get("description");
        if (!about.isBlank()) {
            document.addAll(markdown.blocks(about));
        }
        if (rows.isEmpty()) {
            document.paragraph(Text.italic(c.t("report.notes.none")));
            return document;
        }
        Map<String, List<NoteRow>> byType = new LinkedHashMap<>();
        rows.forEach(r -> byType.computeIfAbsent(r.type(), k -> new ArrayList<>()).add(r));
        for (Map.Entry<String, List<NoteRow>> type : byType.entrySet()) {
            document.heading(2, type.getKey());
            if (descriptions) {
                for (NoteRow r : type.getValue()) {
                    document.heading(3, r.key() + " " + r.summary() + (r.resolved() ? "" : " (" + c.t("report.notes.open") + ")"));
                    // Images of the issue are not included here: release notes are about what changed.
                    document.addAll(markdown.blocks(r.description()));
                }
            } else {
                document.add(new ReportDocument.ListBlock(false, type.getValue().stream()
                        .map(r -> List.<ReportDocument.Block>of(ReportDocument.para(Text.bold(r.key()),
                                Text.plain(" " + r.summary() + (r.resolved() ? "" : " (" + c.t("report.notes.open") + ")")))))
                        .toList()));
            }
        }
        return document;
    }
}
