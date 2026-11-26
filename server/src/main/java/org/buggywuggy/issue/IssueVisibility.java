/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.issue;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectPermissionService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Per-issue visibility (docs/plan-processes.md, "Restricted issues"). A restricted issue is
 * visible only to its assignee, the members of its assignee group, its viewers (users and
 * groups) and holders of {@code VIEW_RESTRICTED_ISSUES} in its project. This comes on top of
 * the project check ({@code BROWSE_PROJECT}), never instead of it.
 *
 * <p>Every query that returns issues, or anything of an issue, adds {@link #ISSUE_VISIBLE} for
 * the issue alias {@code i} and binds its parameters with {@link #bind}. The user's groups and
 * the projects where the user sees every restricted issue are looked up once, not per row.
 */
@Service
@Transactional(readOnly = true)
public class IssueVisibility {

    /**
     * SQL condition: issue {@code i} is visible to the user of the parameters of {@link #bind}.
     * Only simple conditions: the restricted issues the user sees as assignee, group member or
     * viewer are looked up once per request ({@link #viewer}). With the viewer check as a
     * subquery in every row, PostgreSQL no longer stops early in a list with {@code limit}
     * (IssueVisibilityPerformanceTest).
     */
    public static final String ISSUE_VISIBLE =
            "(not i.restricted or i.id in (:visIssueIds) or i.project_id in (:visProjectIds))";

    /** {@link #ISSUE_VISIBLE} for another issue alias, e.g. the parent {@code par} of {@code i}. */
    public static String visible(String alias) {
        return ISSUE_VISIBLE.replaceAll("\\bi\\.", alias + ".");
    }

    /** The restricted issues of {@code :user} as assignee, group member ({@code :groups}) or viewer. */
    static final String VIEWER_ISSUES = """
            select i.id from issue i
            where i.restricted and (i.assignee_id = :user or i.assignee_group_id in (:groups))
            union
            select v.issue_id from issue_viewer v
            where v.user_id = :user or v.group_id in (:groups)""";

    /** Never an id: keeps {@code in (...)} valid when a list is empty. */
    private static final List<Long> NONE = List.of(-1L);

    private final NamedParameterJdbcTemplate jdbc;
    private final ProjectPermissionService permissions;

    public IssueVisibility(NamedParameterJdbcTemplate jdbc, ProjectPermissionService permissions) {
        this.jdbc = jdbc;
        this.permissions = permissions;
    }

    /** What {@link #ISSUE_VISIBLE} needs to know about one user. */
    public record Viewer(List<Long> issueIds, List<Long> projectIds) {

        public MapSqlParameterSource bind(MapSqlParameterSource params) {
            return params.addValue("visIssueIds", issueIds.isEmpty() ? NONE : issueIds)
                    .addValue("visProjectIds", projectIds.isEmpty() ? NONE : projectIds);
        }
    }

    /**
     * The restricted issues the user sees as assignee, member of the assignee group or viewer,
     * and the projects where the user sees all of them (View restricted issues).
     */
    public Viewer viewer(BuggyWuggyPrincipal user) {
        List<Long> groups = groupsOf(user.id());
        List<Long> issueIds = jdbc.queryForList(VIEWER_ISSUES, new MapSqlParameterSource("user", user.id()).addValue("groups", groups.isEmpty() ? NONE : groups),
                Long.class);
        return new Viewer(issueIds, permissions.projectsWith(user, ProjectPermission.VIEW_RESTRICTED_ISSUES));
    }

    /** Binds the parameters of {@link #ISSUE_VISIBLE} for the user. */
    public MapSqlParameterSource bind(BuggyWuggyPrincipal user, MapSqlParameterSource params) {
        return viewer(user).bind(params);
    }

    /**
     * Whether the user, who may browse the issue's project, may see this issue. Ordinary issues
     * are answered without a query.
     */
    public boolean canSee(BuggyWuggyPrincipal user, Issue issue, boolean viewRestricted) {
        return !issue.isRestricted() || viewRestricted || canSee(user.id(), issue.getId());
    }

    /**
     * Whether user {@code userId} is the assignee, in the assignee group or a viewer of a
     * restricted issue. Does not look at permissions; see {@link #visibleTo}.
     */
    private boolean canSee(long userId, long issueId) {
        List<Long> groups = groupsOf(userId);
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from issue i where i.id = :issue and (
                    i.assignee_id = :visUserId or i.assignee_group_id in (:visGroupIds)
                    or exists (select 1 from issue_viewer v where v.issue_id = i.id
                               and (v.user_id = :visUserId or v.group_id in (:visGroupIds)))))""",
                new MapSqlParameterSource("issue", issueId).addValue("visUserId", userId)
                        .addValue("visGroupIds", groups.isEmpty() ? NONE : groups), Boolean.class));
    }

    /**
     * Of the given users (who may browse the project), those who may see the issue; for
     * notifications about it.
     */
    public Set<Long> visibleTo(long issueId, Collection<Long> userIds) {
        Map<String, Object> issue = jdbc.queryForMap("select project_id, restricted from issue where id = :id",
                Map.of("id", issueId));
        if (!Boolean.TRUE.equals(issue.get("restricted")) || userIds.isEmpty()) {
            return new HashSet<>(userIds);
        }
        long projectId = ((Number) issue.get("project_id")).longValue();
        Set<Long> result = new HashSet<>();
        for (long userId : userIds) {
            if (canSee(userId, issueId)
                    || permissions.userHas(userId, projectId, ProjectPermission.VIEW_RESTRICTED_ISSUES)) {
                result.add(userId);
            }
        }
        return result;
    }

    /** Of the given issues (in projects the user may browse), the ids of those the user may see. */
    public Set<Long> visibleIds(BuggyWuggyPrincipal user, Collection<Long> issueIds) {
        if (issueIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jdbc.queryForList("select i.id from issue i where i.id in (:ids) and " + ISSUE_VISIBLE,
                bind(user, new MapSqlParameterSource("ids", issueIds)), Long.class));
    }

    private List<Long> groupsOf(long userId) {
        return jdbc.queryForList("select group_id from group_membership where user_id = :u", Map.of("u", userId),
                Long.class);
    }
}
