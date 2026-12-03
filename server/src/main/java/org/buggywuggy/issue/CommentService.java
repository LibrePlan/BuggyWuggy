/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.issue;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.forbidden;
import static org.buggywuggy.common.ApiException.notFound;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.buggywuggy.issue.CollaborationDtos.CommentResponse;
import org.buggywuggy.issue.CollaborationDtos.CommentTimeRequest;
import org.buggywuggy.timetracking.TimeEntryService;
import org.buggywuggy.issue.CollaborationDtos.CreateCommentRequest;
import org.buggywuggy.issue.CollaborationDtos.UpdateCommentRequest;
import org.buggywuggy.issue.IssueService.IssueAccess;
import org.buggywuggy.notification.IssueEvents;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.user.UserDtos.UserRef;
import org.buggywuggy.mail.inbound.ExternalReplies;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Comments on issues. Adding a comment makes the author a watcher and counts as an update of
 * the issue ({@code updated_at}), but does not change the issue's version, so nobody's pending
 * edit of the issue fails because of a comment.
 */
@Service
@Transactional
public class CommentService {

    private final IssueEvents events;

    private static final String SELECT = """
            select c.id, c.author_id, c.body, c.created_at, c.updated_at, c.update_author_id, c.version, c.external,
                   c.received, c.reply_to_comment_id, c.quoted, sp.key || '-' || si.number as split_key,
                   a.username as a_username, a.display_name as a_display_name,
                   u.username as u_username, u.display_name as u_display_name, te.minutes as time_spent
            from comment c
            left join user_account a on a.id = c.author_id
            left join user_account u on u.id = c.update_author_id
            left join issue si on si.id = c.split_issue_id
            left join project sp on sp.id = si.project_id
            left join time_entry te on te.comment_id = c.id
            """;

    private final IssueService issues;
    private final IssueFieldStore fields;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;
    private final ExternalReplies replies;
    private final TimeEntryService timeEntries;

    public CommentService(IssueService issues, IssueFieldStore fields, NamedParameterJdbcTemplate jdbc, Clock clock,
            IssueEvents events, ExternalReplies replies, TimeEntryService timeEntries) {
        this.timeEntries = timeEntries;
        this.replies = replies;
        this.events = events;
        this.issues = issues;
        this.fields = fields;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** The comments of an issue, oldest first. */
    @Transactional(readOnly = true)
    public List<CommentResponse> list(BuggyWuggyPrincipal user, String issueIdOrKey) {
        IssueAccess access = issues.access(user, issueIdOrKey);
        return jdbc.query(SELECT + " where c.issue_id = :issue order by c.created_at, c.id",
                Map.of("issue", access.issue().getId()), (rs, n) -> toResponse(rs, access.project()));
    }

    public CommentResponse create(BuggyWuggyPrincipal user, String issueIdOrKey, CreateCommentRequest request) {
        return create(user, issueIdOrKey, request, true);
    }

    /**
     * As {@link #create(BuggyWuggyPrincipal, String, CreateCommentRequest)}; with {@code send}
     * false an external comment gets its Message-ID but is not mailed, and needs no mail
     * settings (the example data, docs/plan-example-data.md).
     */
    public CommentResponse create(BuggyWuggyPrincipal user, String issueIdOrKey, CreateCommentRequest request,
            boolean send) {
        IssueAccess access = issues.access(user, issueIdOrKey);
        access.project().require(ProjectPermission.ADD_COMMENT);
        access.requireWritable();
        long issueId = access.issue().getId();
        Instant now = clock.instant();
        boolean external = Boolean.TRUE.equals(request.external());
        ExternalReplies.Target target = null;
        if (external) {
            target = replies.target(issueId).orElseThrow(() -> badRequest("comment.no-mail-sender"));
            if (send && !replies.canSend()) {
                throw badRequest("comment.mail-not-configured");
            }
        }
        String body = request.body().strip();
        long projectId = access.project().projectId();
        timeEntries.checkNewComment(projectId, user.id(), request.timeSpentMinutes());
        Long id = jdbc.queryForObject("""
                insert into comment (issue_id, author_id, body, created_at, updated_at, external)
                values (:issue, :author, :body, :now, :now, :external) returning id""",
                new MapSqlParameterSource().addValue("issue", issueId).addValue("author", user.id())
                        .addValue("body", body).addValue("now", Timestamp.from(now))
                        .addValue("external", external),
                Long.class);
        timeEntries.book(id, issueId, projectId, user.id(), request.timeSpentMinutes(), now);
        if (target != null && send) {
            replies.send(target, id, access.key(), user.displayName(), body);
        } else if (target != null) {
            replies.messageId(id);
        }
        fields.addWatcher(issueId, user.id(), now);
        fields.touch(issueId, now);
        events.commented(issueId, user.id(), now, id);
        return find(access, id);
    }

    public CommentResponse update(BuggyWuggyPrincipal user, String issueIdOrKey, long commentId,
            UpdateCommentRequest request) {
        IssueAccess access = issues.access(user, issueIdOrKey);
        CommentResponse current = find(access, commentId);
        if (!current.canEdit()) {
            throw forbidden("comment.edit-permission");
        }
        access.requireWritable();
        if (request.version() != null && request.version() != current.version()) {
            throw conflict("error.conflict");
        }
        String body = request.body().strip();
        if (body.equals(current.body())) {
            return current;
        }
        int updated = jdbc.update("""
                update comment set body = :body, updated_at = :now, update_author_id = :user, version = version + 1
                where id = :id and version = :version""",
                new MapSqlParameterSource().addValue("body", body).addValue("now", Timestamp.from(clock.instant()))
                        .addValue("user", user.id()).addValue("id", commentId).addValue("version", current.version()));
        if (updated == 0) {
            throw conflict("error.conflict");
        }
        return find(access, commentId);
    }

    public void delete(BuggyWuggyPrincipal user, String issueIdOrKey, long commentId) {
        IssueAccess access = issues.access(user, issueIdOrKey);
        CommentResponse current = find(access, commentId);
        if (!current.canDelete()) {
            throw forbidden("comment.delete-permission");
        }
        access.requireWritable();
        timeEntries.commentDeleted(commentId, access.issue().getId(), user.id(), clock.instant());
        jdbc.update("delete from comment where id = :id", Map.of("id", commentId));
    }

    /**
     * Sets, changes or removes the time of a comment. Allowed for whoever may edit the comment,
     * and for budget managers of the project (to correct mistakes). The entry keeps its rate.
     */
    public CommentResponse setTime(BuggyWuggyPrincipal user, String issueIdOrKey, long commentId,
            CommentTimeRequest request) {
        IssueAccess access = issues.access(user, issueIdOrKey);
        CommentResponse current = find(access, commentId);
        if (!current.canEditTime()) {
            throw forbidden("comment.edit-permission");
        }
        access.requireWritable();
        Instant now = clock.instant();
        timeEntries.change(commentId, access.issue().getId(), access.project().projectId(),
                current.author() == null ? null : current.author().id(), request.timeSpentMinutes(), user.id(), now);
        fields.touch(access.issue().getId(), now);
        return find(access, commentId);
    }

    private CommentResponse find(IssueAccess access, long commentId) {
        return jdbc.query(SELECT + " where c.id = :id and c.issue_id = :issue",
                        Map.of("id", commentId, "issue", access.issue().getId()),
                        (rs, n) -> toResponse(rs, access.project()))
                .stream().findFirst()
                .orElseThrow(() -> notFound("comment.not-found", commentId));
    }

    private static CommentResponse toResponse(ResultSet rs, ProjectAccess project) throws SQLException {
        UserRef author = user(rs, "author_id", "a_");
        boolean own = author != null && author.id() == project.user().id();
        boolean canEdit = project.has(ProjectPermission.EDIT_ALL_COMMENTS)
                || own && project.has(ProjectPermission.EDIT_OWN_COMMENTS);
        boolean canDelete = project.has(ProjectPermission.DELETE_ALL_COMMENTS)
                || own && project.has(ProjectPermission.DELETE_OWN_COMMENTS);
        // Mail answers have no author here: their time is not tracked, so it cannot be set either.
        boolean received = rs.getBoolean("received");
        boolean canEditTime = !received && author != null
                && (canEdit || project.has(ProjectPermission.MANAGE_BUDGET));
        return new CommentResponse(rs.getLong("id"), author, rs.getString("body"),
                rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant(),
                user(rs, "update_author_id", "u_"), rs.getLong("version"), canEdit, canDelete,
                rs.getBoolean("external"), received, rs.getObject("reply_to_comment_id", Long.class),
                rs.getString("quoted"), rs.getString("split_key"), rs.getObject("time_spent", Integer.class),
                canEditTime);
    }

    private static UserRef user(ResultSet rs, String idColumn, String prefix) throws SQLException {
        long id = rs.getLong(idColumn);
        return rs.wasNull() ? null
                : new UserRef(id, rs.getString(prefix + "username"), rs.getString(prefix + "display_name"));
    }
}
