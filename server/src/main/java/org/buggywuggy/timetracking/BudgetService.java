/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.notFound;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.issue.IssueService;
import org.buggywuggy.issue.IssueService.IssueAccess;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectPermissionService;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Budgets and cost rates of projects, and what time costs. Everything here is for budget
 * managers ({@link ProjectPermission#MANAGE_BUDGET}) only: hours are open, money is not.
 */
@Service
@Transactional
public class BudgetService {

    /** Booked minutes and cost of a set of time entries; {@code minutesWithoutRate} have no cost. */
    public record Totals(long minutes, BigDecimal cost, long minutesWithoutRate) {
    }

    public record BudgetResponse(String projectKey, String currency, @ApiNullable BigDecimal amount,
            boolean timeRequired, long minutesBooked, BigDecimal used, @ApiNullable BigDecimal remaining,
            long minutesWithoutRate, List<UserRef> blockedUsers) {
    }

    /** {@code amount} null: no budget. */
    public record UpdateBudgetRequest(@ApiNullable BigDecimal amount, @NotNull Boolean timeRequired) {
    }

    /** {@code minutesWithoutRate}: booked while the user had no rate, so without cost. */
    public record CostRateResponse(UserRef user, @ApiNullable BigDecimal hourlyRate, long minutes, BigDecimal cost,
            long minutesWithoutRate, boolean blocked) {
    }

    /** What {@code applyRates} did: time that got a rate and its cost, and time still without one. */
    public record ApplyRatesResponse(long minutesApplied, BigDecimal cost, long minutesWithoutRate) {
    }

    public record SetCostRateRequest(@NotNull BigDecimal hourlyRate) {
    }

    /** Time spent in another project than the issue's current one (before it was moved). */
    public record OtherProjectTime(String projectKey, long minutes, BigDecimal cost) {
    }

    public record IssueTimeResponse(long minutes, BigDecimal cost, boolean hasSubTasks, long minutesWithSubTasks,
            BigDecimal costWithSubTasks, long minutesWithoutRate, List<OtherProjectTime> otherProjects,
            BudgetResponse project) {
    }

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final BigDecimal MAX_RATE = new BigDecimal("9999999999.99");

    private final NamedParameterJdbcTemplate jdbc;
    private final ProjectService projects;
    private final IssueService issues;
    private final ProjectPermissionService permissions;
    private final TimeTrackingSettings settings;
    private final Clock clock;

    public BudgetService(NamedParameterJdbcTemplate jdbc, ProjectService projects, IssueService issues,
            ProjectPermissionService permissions, TimeTrackingSettings settings, Clock clock) {
        this.jdbc = jdbc;
        this.projects = projects;
        this.issues = issues;
        this.permissions = permissions;
        this.settings = settings;
        this.clock = clock;
    }

    // --- budget ------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public BudgetResponse budget(BuggyWuggyPrincipal user, String projectIdOrKey) {
        ProjectAccess access = projects.access(user, projectIdOrKey).require(ProjectPermission.MANAGE_BUDGET);
        return budget(access.projectId(), access.project().getProjectKey());
    }

    public BudgetResponse updateBudget(BuggyWuggyPrincipal user, String projectIdOrKey, UpdateBudgetRequest request) {
        ProjectAccess access = writable(user, projectIdOrKey);
        BigDecimal amount = request.amount();
        if (amount != null && (amount.signum() < 0 || amount.compareTo(MAX_AMOUNT) > 0 || amount.scale() > 2)) {
            throw badRequest("budget.bad-amount");
        }
        jdbc.update("""
                insert into project_budget (project_id, amount, time_required, updated_by, updated_at)
                values (:p, :amount, :required, :user, :now)
                on conflict (project_id) do update set amount = excluded.amount,
                    time_required = excluded.time_required, updated_by = excluded.updated_by,
                    updated_at = excluded.updated_at""",
                new MapSqlParameterSource().addValue("p", access.projectId()).addValue("amount", amount)
                        .addValue("required", request.timeRequired()).addValue("user", user.id())
                        .addValue("now", Timestamp.from(clock.instant())));
        return budget(access.projectId(), access.project().getProjectKey());
    }

    BudgetResponse budget(long projectId, String projectKey) {
        record Row(BigDecimal amount, boolean timeRequired) {
        }
        Row row = jdbc.query("select amount, time_required from project_budget where project_id = :p",
                Map.of("p", projectId), rs -> rs.next() ? new Row(rs.getBigDecimal(1), rs.getBoolean(2))
                        : new Row(null, false));
        Totals totals = totals("project_id = :p", Map.of("p", projectId));
        List<UserRef> blocked = row.timeRequired() ? users(withoutRate(projectId)) : List.of();
        return new BudgetResponse(projectKey, settings.get().currency(), row.amount(), row.timeRequired(),
                totals.minutes(), totals.cost(), row.amount() == null ? null : row.amount().subtract(totals.cost()),
                totals.minutesWithoutRate(), blocked);
    }

    // --- cost rates ----------------------------------------------------------------------

    /**
     * Everyone who may comment in the project, plus everyone who has a rate or booked time in it:
     * those without a rate first.
     */
    @Transactional(readOnly = true)
    public List<CostRateResponse> costRates(BuggyWuggyPrincipal user, String projectIdOrKey) {
        ProjectAccess access = projects.access(user, projectIdOrKey).require(ProjectPermission.MANAGE_BUDGET);
        long projectId = access.projectId();
        boolean required = timeRequired(projectId);
        Set<Long> people = new LinkedHashSet<>(permissions.usersWith(projectId, ProjectPermission.ADD_COMMENT));
        people.addAll(jdbc.queryForList("""
                select user_id from project_cost_rate where project_id = :p
                union select user_id from time_entry where project_id = :p and user_id is not null""",
                Map.of("p", projectId), Long.class));
        Map<Long, BigDecimal> rates = new java.util.HashMap<>();
        jdbc.query("select user_id, hourly_rate from project_cost_rate where project_id = :p", Map.of("p", projectId),
                rs -> {
                    rates.put(rs.getLong(1), rs.getBigDecimal(2));
                });
        Map<Long, Totals> booked = new java.util.HashMap<>();
        jdbc.query("""
                select user_id, sum(minutes), coalesce(sum(cost), 0),
                       coalesce(sum(minutes) filter (where hourly_rate is null), 0)
                from time_entry where project_id = :p and user_id is not null group by user_id""",
                Map.of("p", projectId), rs -> {
                    booked.put(rs.getLong(1), new Totals(rs.getLong(2), rs.getBigDecimal(3), rs.getLong(4)));
                });
        List<CostRateResponse> result = new ArrayList<>();
        for (UserRef person : users(new ArrayList<>(people))) {
            Totals totals = booked.getOrDefault(person.id(), new Totals(0, BigDecimal.ZERO, 0));
            BigDecimal rate = rates.get(person.id());
            result.add(new CostRateResponse(person, rate, totals.minutes(), totals.cost(),
                    totals.minutesWithoutRate(), required && rate == null));
        }
        result.sort(java.util.Comparator.comparing((CostRateResponse r) -> r.hourlyRate() != null)
                .thenComparing(r -> r.user().displayName().toLowerCase(java.util.Locale.ROOT)));
        return result;
    }

    public void setRate(BuggyWuggyPrincipal user, String projectIdOrKey, long userId, SetCostRateRequest request) {
        ProjectAccess access = writable(user, projectIdOrKey);
        BigDecimal rate = request.hourlyRate();
        if (rate.signum() < 0 || rate.compareTo(MAX_RATE) > 0 || rate.scale() > 2) {
            throw badRequest("budget.bad-rate");
        }
        if (users(List.of(userId)).isEmpty()) {
            throw notFound("user.not-found", userId);
        }
        jdbc.update("""
                insert into project_cost_rate (project_id, user_id, hourly_rate, updated_by, updated_at)
                values (:p, :u, :rate, :by, :now)
                on conflict (project_id, user_id) do update set hourly_rate = excluded.hourly_rate,
                    updated_by = excluded.updated_by, updated_at = excluded.updated_at""",
                new MapSqlParameterSource().addValue("p", access.projectId()).addValue("u", userId)
                        .addValue("rate", rate).addValue("by", user.id())
                        .addValue("now", Timestamp.from(clock.instant())));
    }

    public void removeRate(BuggyWuggyPrincipal user, String projectIdOrKey, long userId) {
        ProjectAccess access = writable(user, projectIdOrKey);
        jdbc.update("delete from project_cost_rate where project_id = :p and user_id = :u",
                Map.of("p", access.projectId(), "u", userId));
    }

    /**
     * Gives every time entry of the project that was booked without a cost rate the current rate
     * of its author, with its cost. Entries that have a rate keep it (it was frozen at booking),
     * and entries of people who still have no rate stay without.
     */
    @Transactional
    public ApplyRatesResponse applyRates(BuggyWuggyPrincipal user, String projectIdOrKey) {
        ProjectAccess access = writable(user, projectIdOrKey);
        Map<String, Object> params = Map.of("p", access.projectId(), "now", Timestamp.from(clock.instant()));
        ApplyRatesResponse applied = jdbc.queryForObject("""
                with updated as (
                    update time_entry t set hourly_rate = r.hourly_rate,
                        cost = round(t.minutes * r.hourly_rate / 60, 2), updated_at = :now
                    from project_cost_rate r
                    where t.project_id = :p and t.hourly_rate is null
                      and r.project_id = t.project_id and r.user_id = t.user_id
                    returning t.minutes, t.cost)
                select coalesce(sum(minutes), 0), coalesce(sum(cost), 0) from updated""",
                params, (rs, n) -> new ApplyRatesResponse(rs.getLong(1), rs.getBigDecimal(2), 0));
        long left = totals("project_id = :p", Map.of("p", access.projectId())).minutesWithoutRate();
        return new ApplyRatesResponse(applied.minutesApplied(), applied.cost(), left);
    }

    // --- time of an issue --------------------------------------------------------------

    /** The panel "Time and budget" of an issue: its time and cost, and the budget of its project. */
    @Transactional(readOnly = true)
    public IssueTimeResponse issueTime(BuggyWuggyPrincipal user, String issueIdOrKey) {
        IssueAccess access = issues.access(user, issueIdOrKey);
        access.project().require(ProjectPermission.MANAGE_BUDGET);
        long issueId = access.issue().getId();
        long projectId = access.project().projectId();
        Totals own = totals("issue_id = :i", Map.of("i", issueId));
        boolean hasSubTasks = Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from issue where parent_id = :i)", Map.of("i", issueId), Boolean.class));
        Totals withSubTasks = hasSubTasks
                ? totals("issue_id in (select :i union all select id from issue where parent_id = :i)",
                        Map.of("i", issueId))
                : own;
        List<OtherProjectTime> other = jdbc.query("""
                select p.key, sum(t.minutes), coalesce(sum(t.cost), 0)
                from time_entry t join project p on p.id = t.project_id
                where t.issue_id = :i and t.project_id <> :p
                group by p.key order by p.key""",
                Map.of("i", issueId, "p", projectId),
                (rs, n) -> new OtherProjectTime(rs.getString(1), rs.getLong(2), rs.getBigDecimal(3)));
        return new IssueTimeResponse(own.minutes(), own.cost(), hasSubTasks, withSubTasks.minutes(),
                withSubTasks.cost(), withSubTasks.minutesWithoutRate(), other,
                budget(projectId, access.project().project().getProjectKey()));
    }

    // --- for the comment editor --------------------------------------------------------

    /** The budget managers of a project, for the message of someone who cannot comment yet. */
    @Transactional(readOnly = true)
    public List<UserRef> budgetManagers(long projectId) {
        return users(permissions.usersWith(projectId, ProjectPermission.MANAGE_BUDGET));
    }

    // --- helpers -----------------------------------------------------------------------

    private ProjectAccess writable(BuggyWuggyPrincipal user, String projectIdOrKey) {
        ProjectAccess access = projects.access(user, projectIdOrKey).require(ProjectPermission.MANAGE_BUDGET);
        if (access.project().isArchived()) {
            throw conflict("project.archived", access.project().getProjectKey());
        }
        return access;
    }

    private boolean timeRequired(long projectId) {
        return Boolean.TRUE.equals(jdbc.query("select time_required from project_budget where project_id = :p",
                Map.of("p", projectId), rs -> rs.next() && rs.getBoolean(1)));
    }

    /** Members who may comment but have no rate: blocked while time is required. */
    private List<Long> withoutRate(long projectId) {
        List<Long> blocked = new ArrayList<>(permissions.usersWith(projectId, ProjectPermission.ADD_COMMENT));
        blocked.removeAll(jdbc.queryForList("select user_id from project_cost_rate where project_id = :p",
                Map.of("p", projectId), Long.class));
        return blocked;
    }

    private Totals totals(String where, Map<String, ?> params) {
        return jdbc.queryForObject("""
                select coalesce(sum(minutes), 0), coalesce(sum(cost), 0),
                       coalesce(sum(minutes) filter (where hourly_rate is null), 0)
                from time_entry where""" + " " + where,
                params, (rs, n) -> new Totals(rs.getLong(1), rs.getBigDecimal(2), rs.getLong(3)));
    }

    private List<UserRef> users(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                select id, username, display_name from user_account where id in (:ids)
                order by lower(display_name), id""",
                Map.of("ids", ids), (rs, n) -> new UserRef(rs.getLong(1), rs.getString(2), rs.getString(3)));
    }
}
