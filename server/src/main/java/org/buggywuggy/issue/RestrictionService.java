/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.issue;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.forbidden;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.buggywuggy.issue.IssueHistory.Changes;
import org.buggywuggy.issue.IssueHistory.Fields;
import org.buggywuggy.issue.IssueService.IssueAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.user.UserDtos.GroupRef;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Restricting an issue and choosing its viewers (docs/plan-processes.md, "Restricted issues").
 * Holders of {@code VIEW_RESTRICTED_ISSUES} in the project may change both; everyone who may
 * see the issue may see who else does.
 */
@Service
@Transactional
public class RestrictionService {

    /** The viewers of an issue, by name. */
    public record RestrictionResponse(boolean restricted, List<UserRef> users, List<GroupRef> groups) {
    }

    /** Replaces the restriction and the viewers. */
    public record RestrictionRequest(@NotNull Boolean restricted, @Size(max = 200) List<Long> userIds,
            @Size(max = 200) List<Long> groupIds) {
    }

    private final IssueService issues;
    private final IssueHistory history;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    public RestrictionService(IssueService issues, IssueHistory history, NamedParameterJdbcTemplate jdbc,
            Clock clock) {
        this.issues = issues;
        this.history = history;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RestrictionResponse get(BuggyWuggyPrincipal user, String idOrKey) {
        IssueAccess access = issues.access(user, idOrKey);
        return response(access.issue());
    }

    public RestrictionResponse set(BuggyWuggyPrincipal user, String idOrKey, RestrictionRequest request) {
        IssueAccess access = issues.access(user, idOrKey);
        access.requireWritable();
        if (!access.project().has(ProjectPermission.VIEW_RESTRICTED_ISSUES)) {
            throw forbidden("issue.restrict-permission");
        }
        Issue issue = access.issue();
        long id = issue.getId();
        Set<Long> userIds = new LinkedHashSet<>(request.userIds() == null ? List.of() : request.userIds());
        Set<Long> groupIds = new LinkedHashSet<>(request.groupIds() == null ? List.of() : request.groupIds());
        requireExisting("user_account", "active and not placeholder", userIds, "issue.viewer-user-invalid");
        requireExisting("user_group", "true", groupIds, "issue.viewer-group-invalid");

        RestrictionResponse before = response(issue);
        Changes changes = new Changes();
        if (issue.isRestricted() != request.restricted()) {
            changes.record(Fields.RESTRICTED, issue.isRestricted(), String.valueOf(issue.isRestricted()),
                    request.restricted(), String.valueOf(request.restricted()));
            issue.setRestricted(request.restricted());
        }
        jdbc.update("delete from issue_viewer where issue_id = :id", Map.of("id", id));
        for (long userId : userIds) {
            jdbc.update("insert into issue_viewer (issue_id, user_id) values (:id, :u)", Map.of("id", id, "u", userId));
        }
        for (long groupId : groupIds) {
            jdbc.update("insert into issue_viewer (issue_id, group_id) values (:id, :g)", Map.of("id", id, "g", groupId));
        }
        RestrictionResponse after = response(issue);
        changes.record(Fields.VIEWERS, null, names(before), null, names(after));
        if (!changes.isEmpty()) {
            Instant now = clock.instant();
            issue.setUpdatedAt(now);
            history.save(id, user.id(), now, changes);
        }
        return after;
    }

    private RestrictionResponse response(Issue issue) {
        Map<String, Long> params = Map.of("id", issue.getId());
        List<UserRef> users = jdbc.query("""
                select u.id, u.username, u.display_name from issue_viewer v join user_account u on u.id = v.user_id
                where v.issue_id = :id order by lower(u.display_name), u.id""", params,
                (rs, n) -> new UserRef(rs.getLong(1), rs.getString(2), rs.getString(3)));
        List<GroupRef> groups = jdbc.query("""
                select g.id, g.name from issue_viewer v join user_group g on g.id = v.group_id
                where v.issue_id = :id order by lower(g.name), g.id""", params,
                (rs, n) -> new GroupRef(rs.getLong(1), rs.getString(2)));
        return new RestrictionResponse(issue.isRestricted(), users, groups);
    }

    /** The viewers as one text for the history, e.g. "Anna de Vries, Support". */
    private static String names(RestrictionResponse r) {
        List<String> names = new java.util.ArrayList<>(r.users().stream().map(UserRef::displayName).toList());
        names.addAll(r.groups().stream().map(GroupRef::name).toList());
        return names.isEmpty() ? null : String.join(", ", names);
    }

    private void requireExisting(String table, String condition, Set<Long> ids, String messageKey) {
        if (ids.isEmpty()) {
            return;
        }
        Long found = jdbc.queryForObject("select count(*) from " + table + " where id in (:ids) and " + condition,
                new MapSqlParameterSource("ids", ids), Long.class);
        if (found == null || found != ids.size()) {
            throw badRequest(messageKey);
        }
    }
}
