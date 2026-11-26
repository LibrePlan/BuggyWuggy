/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import static org.buggywuggy.common.ApiException.badRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.common.ApiNullable;
import org.buggywuggy.issue.IssueHistory;
import org.buggywuggy.issue.IssueHistory.Changes;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectPermissionService;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The time of comments ({@code time_entry}), written in the same transaction as the comment.
 *
 * <p>Frozen at booking: an entry keeps the cost rate of the moment it was made, so a new rate
 * only applies to new entries. Changing the time of an entry recomputes its cost with its own
 * rate. A comment that gets a time for the first time takes the rate of that moment.
 *
 * <p>Only comments made in the web UI and through the API come here. Answers by mail, imported
 * comments and comments of the system are written elsewhere and never get a time entry.
 */
@Service
@Transactional
public class TimeEntryService {

    /** History field of a change in the time of a comment (old and new value in minutes). */
    public static final String HISTORY_FIELD = "time_spent";

    /** Why someone cannot comment in a project; null when they can. */
    public enum Blocked { COST_RATE_MISSING }

    /**
     * What the comment editor needs: whether a time is required, and whether the user is blocked
     * (time required, no cost rate), with the budget managers who can set the rate.
     */
    public record CommentTimeInfo(boolean required, boolean canComment, @ApiNullable Blocked blockedReason,
            List<UserRef> budgetManagers) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final IssueHistory history;
    private final ProjectPermissionService permissions;

    public TimeEntryService(NamedParameterJdbcTemplate jdbc, IssueHistory history,
            ProjectPermissionService permissions) {
        this.jdbc = jdbc;
        this.history = history;
        this.permissions = permissions;
    }

    @Transactional(readOnly = true)
    public CommentTimeInfo editorInfo(long projectId, long userId) {
        boolean required = timeRequired(projectId);
        if (!required || rate(projectId, userId).isPresent()) {
            return new CommentTimeInfo(required, true, null, List.of());
        }
        List<Long> managers = permissions.usersWith(projectId, ProjectPermission.MANAGE_BUDGET);
        List<UserRef> names = managers.isEmpty() ? List.of() : jdbc.query("""
                select id, username, display_name from user_account where id in (:ids)
                order by lower(display_name), id""", Map.of("ids", managers),
                (rs, n) -> new UserRef(rs.getLong(1), rs.getString(2), rs.getString(3)));
        return new CommentTimeInfo(true, false, Blocked.COST_RATE_MISSING, names);
    }

    /** Whether the project requires a time with every comment. */
    @Transactional(readOnly = true)
    public boolean timeRequired(long projectId) {
        return Boolean.TRUE.equals(jdbc.query(
                "select time_required from project_budget where project_id = :p", Map.of("p", projectId),
                rs -> rs.next() ? rs.getBoolean(1) : false));
    }

    /** The cost rate of a user in a project, if set. */
    @Transactional(readOnly = true)
    public Optional<BigDecimal> rate(long projectId, long userId) {
        return jdbc.queryForList("select hourly_rate from project_cost_rate where project_id = :p and user_id = :u",
                Map.of("p", projectId, "u", userId), BigDecimal.class).stream().findFirst();
    }

    /**
     * The checks before a new comment is written: a time when the project requires one, and a
     * cost rate for the author then.
     */
    @Transactional(readOnly = true)
    public void checkNewComment(long projectId, long authorId, Integer minutes) {
        checkRange(minutes);
        if (!timeRequired(projectId)) {
            return;
        }
        if (rate(projectId, authorId).isEmpty()) {
            throw unprocessable("time.cost-rate-missing");
        }
        if (minutes == null) {
            throw unprocessable("time.required");
        }
    }

    /** Books the time of a new comment; nothing when {@code minutes} is null. */
    public void book(long commentId, long issueId, long projectId, long authorId, Integer minutes, Instant now) {
        if (minutes == null) {
            return;
        }
        insert(commentId, issueId, projectId, authorId, minutes, now);
    }

    /**
     * Sets, changes or removes ({@code minutes} null) the time of an existing comment, with a
     * history entry on its issue by {@code actorId}.
     */
    public void change(long commentId, long issueId, long projectId, Long authorId, Integer minutes, long actorId,
            Instant now) {
        checkRange(minutes);
        Integer before = minutesOf(commentId);
        if (minutes == null && before != null && timeRequired(projectId)) {
            throw unprocessable("time.cannot-clear");
        }
        if (java.util.Objects.equals(before, minutes)) {
            return;
        }
        if (minutes == null) {
            jdbc.update("delete from time_entry where comment_id = :c", Map.of("c", commentId));
        } else if (before == null) {
            insert(commentId, issueId, projectId, authorId, minutes, now);
        } else {
            jdbc.update("""
                    update time_entry set minutes = :m, updated_at = :now,
                        cost = case when hourly_rate is null then null else round(:m * hourly_rate / 60, 2) end
                    where comment_id = :c""",
                    new MapSqlParameterSource().addValue("m", minutes).addValue("c", commentId)
                            .addValue("now", Timestamp.from(now)));
        }
        recordHistory(issueId, actorId, now, before, minutes);
    }

    /** Before a comment is deleted: its time disappears with it, and the history says so. */
    public void commentDeleted(long commentId, long issueId, long actorId, Instant now) {
        Integer before = minutesOf(commentId);
        if (before != null) {
            recordHistory(issueId, actorId, now, before, null);
        }
    }

    @Transactional(readOnly = true)
    public Integer minutesOf(long commentId) {
        List<Integer> found = jdbc.queryForList("select minutes from time_entry where comment_id = :c",
                Map.of("c", commentId), Integer.class);
        return found.isEmpty() ? null : found.getFirst();
    }

    private void insert(long commentId, long issueId, long projectId, Long authorId, int minutes, Instant now) {
        BigDecimal rate = authorId == null ? null : rate(projectId, authorId).orElse(null);
        BigDecimal cost = rate == null ? null
                : rate.multiply(BigDecimal.valueOf(minutes)).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        jdbc.update("""
                insert into time_entry (comment_id, issue_id, project_id, user_id, minutes, hourly_rate, cost,
                                        created_at, updated_at)
                values (:c, :i, :p, :u, :m, :rate, :cost, :now, :now)""",
                new MapSqlParameterSource().addValue("c", commentId).addValue("i", issueId).addValue("p", projectId)
                        .addValue("u", authorId).addValue("m", minutes).addValue("rate", rate)
                        .addValue("cost", cost).addValue("now", Timestamp.from(now)));
    }

    private void recordHistory(long issueId, long actorId, Instant now, Integer before, Integer after) {
        Changes changes = new Changes();
        changes.record(HISTORY_FIELD, before, before == null ? null : TimeSpent.format(before),
                after, after == null ? null : TimeSpent.format(after));
        history.save(issueId, actorId, now, changes);
    }

    private static void checkRange(Integer minutes) {
        if (minutes != null && (minutes < 0 || minutes > TimeSpent.MAX_MINUTES)) {
            throw badRequest("time.out-of-range");
        }
    }

    private static ApiException unprocessable(String key) {
        return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, key);
    }
}
