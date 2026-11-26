/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.testcase;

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
import org.buggywuggy.issue.IssueDtos.ProjectRef;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermissionService;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.testcase.TestCaseDtos.Outcome;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseRequest;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseResponse;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseStep;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseStepRequest;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseSummary;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Test cases of a project (docs/plan-test-runs.md): everyone who may browse the project sees
 * them; holders of {@code MANAGE_TESTS} (Test creator) create, edit, archive and delete them.
 */
@Service
@Transactional
public class TestCaseService {

    private final ProjectService projects;
    private final ProjectPermissionService permissions;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    public TestCaseService(ProjectService projects, ProjectPermissionService permissions,
            NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.projects = projects;
        this.permissions = permissions;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<TestCaseSummary> list(BuggyWuggyPrincipal user, String projectKey, boolean includeArchived) {
        ProjectAccess access = projects.access(user, projectKey);
        return jdbc.query("""
                select tc.id, tc.name, tc.auto_resolve, tc.archived,
                       (select count(*) from test_case_step s where s.test_case_id = tc.id) as steps,
                       (select count(*) from issue_test_run r where r.test_case_id = tc.id) as runs,
                       last.outcome as last_outcome, last.completed_at as last_run_at
                from test_case tc
                left join lateral (select r.outcome, r.completed_at from issue_test_run r
                                   where r.test_case_id = tc.id and r.completed_at is not null
                                   order by r.completed_at desc limit 1) last on true
                where tc.project_id = :project and (:archived or not tc.archived)
                order by lower(tc.name)""",
                new MapSqlParameterSource("project", access.projectId()).addValue("archived", includeArchived),
                (rs, n) -> new TestCaseSummary(rs.getLong("id"), rs.getString("name"),
                        rs.getBoolean("auto_resolve"), rs.getBoolean("archived"), rs.getInt("steps"),
                        rs.getInt("runs"), outcome(rs.getString("last_outcome")), instant(rs, "last_run_at")));
    }

    /**
     * The projects where the user may add test cases (Test creator, not archived): where a copy
     * of a test case can go.
     */
    @Transactional(readOnly = true)
    public List<ProjectRef> targetProjects(BuggyWuggyPrincipal user) {
        List<Long> ids = permissions.projectsWith(user, ProjectPermission.MANAGE_TESTS);
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query("select id, key, name from project where id in (:ids) and not archived order by lower(name)",
                new MapSqlParameterSource("ids", ids),
                (rs, n) -> new ProjectRef(rs.getLong("id"), rs.getString("key"), rs.getString("name")));
    }

    @Transactional(readOnly = true)
    public TestCaseResponse get(BuggyWuggyPrincipal user, String projectKey, long id) {
        ProjectAccess access = projects.access(user, projectKey);
        return load(access.projectId(), id);
    }

    public TestCaseResponse create(BuggyWuggyPrincipal user, String projectKey, TestCaseRequest request) {
        ProjectAccess access = manageable(user, projectKey);
        String name = request.name().trim();
        requireFreeName(access.projectId(), name, null);
        Instant now = clock.instant();
        long id = jdbc.queryForObject("""
                insert into test_case (project_id, name, description, auto_resolve, created_by, created_at, updated_at)
                values (:project, :name, :description, :autoResolve, :user, :now, :now)
                returning id""", new MapSqlParameterSource("project", access.projectId())
                .addValue("name", name)
                .addValue("description", blankToNull(request.description()))
                .addValue("autoResolve", Boolean.TRUE.equals(request.autoResolve()))
                .addValue("user", user.id())
                .addValue("now", Timestamp.from(now)), Long.class);
        insertSteps(id, request.steps());
        return load(access.projectId(), id);
    }

    public TestCaseResponse update(BuggyWuggyPrincipal user, String projectKey, long id, TestCaseRequest request) {
        ProjectAccess access = manageable(user, projectKey);
        load(access.projectId(), id);
        String name = request.name().trim();
        requireFreeName(access.projectId(), name, id);
        jdbc.update("""
                update test_case set name = :name, description = :description,
                       auto_resolve = :autoResolve, updated_at = :now
                where id = :id""", new MapSqlParameterSource("id", id)
                .addValue("name", name)
                .addValue("description", blankToNull(request.description()))
                .addValue("autoResolve", Boolean.TRUE.equals(request.autoResolve()))
                .addValue("now", Timestamp.from(clock.instant())));
        jdbc.update("delete from test_case_step where test_case_id = :id", new MapSqlParameterSource("id", id));
        insertSteps(id, request.steps());
        return load(access.projectId(), id);
    }

    public TestCaseResponse setArchived(BuggyWuggyPrincipal user, String projectKey, long id, boolean archived) {
        ProjectAccess access = manageable(user, projectKey);
        load(access.projectId(), id);
        jdbc.update("update test_case set archived = :archived, updated_at = :now where id = :id",
                new MapSqlParameterSource("id", id).addValue("archived", archived)
                        .addValue("now", Timestamp.from(clock.instant())));
        return load(access.projectId(), id);
    }

    public void delete(BuggyWuggyPrincipal user, String projectKey, long id) {
        ProjectAccess access = manageable(user, projectKey);
        TestCaseResponse testCase = load(access.projectId(), id);
        if (testCase.runs() > 0) {
            throw conflict("test-case.has-runs", testCase.runs());
        }
        jdbc.update("delete from test_case where id = :id", new MapSqlParameterSource("id", id));
    }

    /** A test case of the project, with its steps; 404 when it is not in the project. */
    TestCaseResponse load(long projectId, long id) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", id).addValue("project", projectId);
        List<TestCaseStep> steps = jdbc.query("""
                select id, action, expected_result from test_case_step
                where test_case_id = :id order by position""", params,
                (rs, n) -> new TestCaseStep(rs.getLong("id"), rs.getString("action"), rs.getString("expected_result")));
        return jdbc.query("""
                select tc.*, u.username, u.display_name,
                       (select count(*) from issue_test_run r where r.test_case_id = tc.id) as runs
                from test_case tc left join user_account u on u.id = tc.created_by
                where tc.id = :id and tc.project_id = :project""", params,
                (rs, n) -> new TestCaseResponse(rs.getLong("id"), rs.getString("name"), rs.getString("description"),
                        rs.getBoolean("auto_resolve"), rs.getBoolean("archived"), rs.getInt("runs"), steps,
                        rs.getObject("created_by") == null ? null : new UserRef(rs.getLong("created_by"),
                                rs.getString("username"), rs.getString("display_name")),
                        instant(rs, "created_at"), instant(rs, "updated_at")))
                .stream().findFirst().orElseThrow(() -> notFound("test-case.not-found", id));
    }

    private ProjectAccess manageable(BuggyWuggyPrincipal user, String projectKey) {
        ProjectAccess access = projects.access(user, projectKey);
        if (!access.has(ProjectPermission.MANAGE_TESTS)) {
            throw forbidden("test-case.permission");
        }
        if (access.project().isArchived()) {
            throw conflict("project.archived", access.project().getProjectKey());
        }
        return access;
    }

    private void requireFreeName(long projectId, String name, Long except) {
        Boolean taken = jdbc.queryForObject("""
                select exists (select 1 from test_case where project_id = :project and lower(name) = lower(:name)
                               and (cast(:except as bigint) is null or id <> :except))""",
                new MapSqlParameterSource("project", projectId).addValue("name", name).addValue("except", except),
                Boolean.class);
        if (Boolean.TRUE.equals(taken)) {
            throw conflict("test-case.name-taken", name);
        }
    }

    private void insertSteps(long testCaseId, List<TestCaseStepRequest> steps) {
        if (steps.isEmpty()) {
            throw badRequest("test-case.no-steps");
        }
        MapSqlParameterSource[] rows = new MapSqlParameterSource[steps.size()];
        for (int i = 0; i < steps.size(); i++) {
            rows[i] = new MapSqlParameterSource("testCase", testCaseId).addValue("position", i + 1)
                    .addValue("action", steps.get(i).action().strip())
                    .addValue("expected", blankToNull(steps.get(i).expectedResult()));
        }
        jdbc.batchUpdate("""
                insert into test_case_step (test_case_id, position, action, expected_result)
                values (:testCase, :position, :action, :expected)""", rows);
    }

    static Outcome outcome(String value) {
        return value == null ? null : Outcome.valueOf(value);
    }

    static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp t = rs.getTimestamp(column);
        return t == null ? null : t.toInstant();
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
