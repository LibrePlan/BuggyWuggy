/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.forbidden;
import static org.buggywuggy.common.ApiException.notFound;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.buggywuggy.process.ProcessDtos.DefinitionRequest;
import org.buggywuggy.process.ProcessDtos.DefinitionResponse;
import org.buggywuggy.process.ProcessDtos.DefinitionStep;
import org.buggywuggy.process.ProcessDtos.DefinitionStepRequest;
import org.buggywuggy.process.ProcessDtos.DefinitionSummary;
import org.buggywuggy.process.ProcessDtos.RoleRef;
import org.buggywuggy.process.ProcessDtos.TestCaseRef;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectPermissionService;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.user.UserDtos.GroupRef;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Process definitions of a project (docs/plan-processes.md, "Process definitions"): everyone
 * who may browse the project sees them; holders of {@code MANAGE_PROCESSES} (Process creator)
 * create, edit, archive and delete them. A definition with runs can only be archived.
 */
@Service
@Transactional
public class ProcessDefinitionService {

    private final ProjectService projects;
    private final ProjectPermissionService permissions;
    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    public ProcessDefinitionService(ProjectService projects, ProjectPermissionService permissions,
            NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.projects = projects;
        this.permissions = permissions;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<DefinitionSummary> list(BuggyWuggyPrincipal user, String projectKey, boolean includeArchived) {
        ProjectAccess access = projects.access(user, projectKey).require(ProjectPermission.BROWSE_PROJECT);
        return jdbc.query("""
                select d.id, d.name, d.description, d.auto_resolve, d.archived,
                       (select count(*) from process_definition_step s where s.definition_id = d.id) as steps,
                       (select count(*) from process_run r where r.definition_id = d.id) as runs,
                       (select count(*) from process_run r where r.definition_id = d.id
                                                            and r.state in ('RUNNING', 'ESCALATED')) as active_runs
                from process_definition d
                where d.project_id = :project and (:archived or not d.archived)
                order by lower(d.name)""",
                new MapSqlParameterSource("project", access.projectId()).addValue("archived", includeArchived),
                (rs, n) -> new DefinitionSummary(rs.getLong("id"), rs.getString("name"), rs.getString("description"),
                        rs.getBoolean("auto_resolve"), rs.getBoolean("archived"), rs.getInt("steps"),
                        rs.getInt("runs"), rs.getInt("active_runs")));
    }

    @Transactional(readOnly = true)
    public DefinitionResponse get(BuggyWuggyPrincipal user, String projectKey, long id) {
        ProjectAccess access = projects.access(user, projectKey).require(ProjectPermission.BROWSE_PROJECT);
        return load(access.projectId(), id);
    }

    public DefinitionResponse create(BuggyWuggyPrincipal user, String projectKey, DefinitionRequest request) {
        ProjectAccess access = manageable(user, projectKey);
        String name = request.name().trim();
        requireFreeName(access.projectId(), name, null);
        validate(access.projectId(), request.steps());
        Instant now = clock.instant();
        long id = jdbc.queryForObject("""
                insert into process_definition (project_id, name, description, auto_resolve, created_by,
                                                created_at, updated_at)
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

    /** Replaces the definition and its steps; runs that already exist keep their own copy. */
    public DefinitionResponse update(BuggyWuggyPrincipal user, String projectKey, long id,
            DefinitionRequest request) {
        ProjectAccess access = manageable(user, projectKey);
        load(access.projectId(), id);
        String name = request.name().trim();
        requireFreeName(access.projectId(), name, id);
        validate(access.projectId(), request.steps());
        jdbc.update("""
                update process_definition set name = :name, description = :description,
                       auto_resolve = :autoResolve, updated_at = :now
                where id = :id""", new MapSqlParameterSource("id", id)
                .addValue("name", name)
                .addValue("description", blankToNull(request.description()))
                .addValue("autoResolve", Boolean.TRUE.equals(request.autoResolve()))
                .addValue("now", Timestamp.from(clock.instant())));
        jdbc.update("delete from process_definition_step where definition_id = :id", new MapSqlParameterSource("id", id));
        insertSteps(id, request.steps());
        return load(access.projectId(), id);
    }

    public DefinitionResponse setArchived(BuggyWuggyPrincipal user, String projectKey, long id, boolean archived) {
        ProjectAccess access = manageable(user, projectKey);
        load(access.projectId(), id);
        jdbc.update("update process_definition set archived = :archived, updated_at = :now where id = :id",
                new MapSqlParameterSource("id", id).addValue("archived", archived)
                        .addValue("now", Timestamp.from(clock.instant())));
        return load(access.projectId(), id);
    }

    public void delete(BuggyWuggyPrincipal user, String projectKey, long id) {
        ProjectAccess access = manageable(user, projectKey);
        DefinitionResponse definition = load(access.projectId(), id);
        if (definition.runs() > 0) {
            throw conflict("process-definition.has-runs", definition.runs());
        }
        jdbc.update("delete from process_definition where id = :id", new MapSqlParameterSource("id", id));
    }

    /** A definition of the project, with its steps; 404 when it is not in the project. */
    DefinitionResponse load(long projectId, long id) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", id).addValue("project", projectId);
        Map<Long, List<Long>> dependsOn = new LinkedHashMap<>();
        jdbc.query("""
                select d.step_id, d.depends_on_step_id from process_definition_dependency d
                join process_definition_step s on s.id = d.step_id where s.definition_id = :id""", params,
                rs -> {
                    dependsOn.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getLong(2));
                });
        List<Long> order = new ArrayList<>();
        List<DefinitionStep> raw = jdbc.query("""
                select s.*, u.username, u.display_name, g.name as group_name, r.name as role_name,
                       tc.name as test_case_name
                from process_definition_step s
                left join user_account u on u.id = s.assignee_user_id
                left join user_group g on g.id = s.assignee_group_id
                left join project_role r on r.id = s.assignee_role_id
                left join test_case tc on tc.id = s.test_case_id
                where s.definition_id = :id order by s.position""", params, (rs, n) -> {
            order.add(rs.getLong("id"));
            return step(rs, List.of());
        });
        List<DefinitionStep> steps = raw.stream().map(s -> new DefinitionStep(s.id(), s.key(), s.summary(), s.description(),
                s.assigneeKind(), s.user(), s.group(), s.role(), s.hidden(), s.durationHours(), s.testCase(),
                dependsOn.getOrDefault(s.id(), List.of()).stream().map(order::indexOf).filter(i -> i >= 0).sorted()
                        .toList())).toList();
        return jdbc.query("""
                select d.*, u.username, u.display_name,
                       (select count(*) from process_run r where r.definition_id = d.id) as runs,
                       (select count(*) from process_run r where r.definition_id = d.id
                                                            and r.state in ('RUNNING', 'ESCALATED')) as active_runs
                from process_definition d left join user_account u on u.id = d.created_by
                where d.id = :id and d.project_id = :project""", params,
                (rs, n) -> new DefinitionResponse(rs.getLong("id"), rs.getString("name"), rs.getString("description"),
                        rs.getBoolean("auto_resolve"), rs.getBoolean("archived"), rs.getInt("runs"),
                        rs.getInt("active_runs"), steps,
                        rs.getObject("created_by") == null ? null : new UserRef(rs.getLong("created_by"),
                                rs.getString("username"), rs.getString("display_name")),
                        instant(rs, "created_at"), instant(rs, "updated_at")))
                .stream().findFirst().orElseThrow(() -> notFound("process-definition.not-found", id));
    }

    private static DefinitionStep step(ResultSet rs, List<Integer> waitsFor) throws SQLException {
        Long userId = rs.getObject("assignee_user_id", Long.class);
        Long groupId = rs.getObject("assignee_group_id", Long.class);
        Long roleId = rs.getObject("assignee_role_id", Long.class);
        Long testCaseId = rs.getObject("test_case_id", Long.class);
        return new DefinitionStep(rs.getLong("id"), rs.getString("key"), rs.getString("summary"), rs.getString("description"),
                AssigneeKind.valueOf(rs.getString("assignee_kind")),
                userId == null ? null : new UserRef(userId, rs.getString("username"), rs.getString("display_name")),
                groupId == null ? null : new GroupRef(groupId, rs.getString("group_name")),
                roleId == null ? null : new RoleRef(roleId, rs.getString("role_name")),
                rs.getBoolean("hidden"), rs.getObject("duration_hours", Integer.class),
                testCaseId == null ? null : new TestCaseRef(testCaseId, rs.getString("test_case_name")), waitsFor);
    }

    /**
     * The checks before saving: at least one step, one that waits for nothing, no loops, valid
     * references to other steps, assignable users and groups, and usable test cases. Changes
     * nothing, so a refusal does not roll back the caller (the import check reports it as a problem).
     */
    @Transactional(readOnly = true, noRollbackFor = org.buggywuggy.common.ApiException.class)
    void validate(long projectId, List<DefinitionStepRequest> steps) {
        if (steps.isEmpty()) {
            throw badRequest("process-definition.no-steps");
        }
        int count = steps.size();
        List<List<Integer>> waits = new ArrayList<>();
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (int i = 0; i < count; i++) {
            DefinitionStepRequest step = steps.get(i);
            if (step.key() != null && !step.key().isBlank()) {
                if (!StepKeys.valid(step.key().strip())) {
                    throw badRequest("process-definition.key-invalid", i + 1, step.key().strip());
                }
                if (!keys.add(step.key().strip())) {
                    throw badRequest("process-definition.key-duplicate", i + 1, step.key().strip());
                }
            }
            List<Integer> deps = step.waitsFor() == null ? List.of() : step.waitsFor().stream().distinct().toList();
            for (int dep : deps) {
                if (dep < 0 || dep >= count || dep == i) {
                    throw badRequest("process-definition.dependency-invalid", i + 1);
                }
            }
            waits.add(deps);
            switch (step.assigneeKind()) {
                case USER -> {
                    if (step.userId() == null) {
                        throw badRequest("process-definition.user-required", i + 1);
                    }
                    if (!permissions.userHas(step.userId(), projectId, ProjectPermission.ASSIGNABLE_USER)) {
                        throw badRequest("process-definition.user-not-assignable", i + 1);
                    }
                }
                case GROUP -> {
                    if (step.groupId() == null) {
                        throw badRequest("process-definition.group-required", i + 1);
                    }
                    if (!permissions.groupHasMemberWith(step.groupId(), projectId, ProjectPermission.ASSIGNABLE_USER)) {
                        throw badRequest("process-definition.group-not-assignable", i + 1);
                    }
                }
                case ROLE -> {
                    if (step.roleId() == null) {
                        throw badRequest("process-definition.role-required", i + 1);
                    }
                    if (!Boolean.TRUE.equals(jdbc.queryForObject(
                            "select exists (select 1 from project_role where id = :id)",
                            Map.of("id", step.roleId()), Boolean.class))) {
                        throw badRequest("process-definition.role-invalid", i + 1);
                    }
                }
                default -> {
                }
            }
            if (step.testCaseId() != null && !Boolean.TRUE.equals(jdbc.queryForObject("""
                    select exists (select 1 from test_case where id = :id and project_id = :project and not archived)""",
                    new MapSqlParameterSource("id", step.testCaseId()).addValue("project", projectId), Boolean.class))) {
                throw badRequest("process-definition.test-case-invalid", i + 1);
            }
        }
        if (waits.stream().noneMatch(List::isEmpty)) {
            throw badRequest("process-definition.no-start");
        }
        Integer inLoop = loop(waits);
        if (inLoop != null) {
            throw badRequest("process-definition.loop", inLoop + 1);
        }
    }

    /**
     * A step that is part of a loop, or null when there is none (Kahn's algorithm: what remains
     * after removing every step whose dependencies are removed is in or behind a loop).
     */
    static Integer loop(List<List<Integer>> waits) {
        int count = waits.size();
        int[] open = new int[count];
        List<List<Integer>> waitedBy = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            waitedBy.add(new ArrayList<>());
        }
        Deque<Integer> ready = new ArrayDeque<>();
        for (int i = 0; i < count; i++) {
            open[i] = waits.get(i).size();
            for (int dep : waits.get(i)) {
                waitedBy.get(dep).add(i);
            }
            if (open[i] == 0) {
                ready.add(i);
            }
        }
        int done = 0;
        while (!ready.isEmpty()) {
            int step = ready.poll();
            done++;
            for (int next : waitedBy.get(step)) {
                if (--open[next] == 0) {
                    ready.add(next);
                }
            }
        }
        if (done == count) {
            return null;
        }
        for (int i = 0; i < count; i++) {
            if (open[i] > 0) {
                return i;
            }
        }
        return null;
    }

    private void insertSteps(long definitionId, List<DefinitionStepRequest> steps) {
        List<String> keys = keys(steps);
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            DefinitionStepRequest s = steps.get(i);
            ids.add(jdbc.queryForObject("""
                    insert into process_definition_step (definition_id, position, key, summary, description,
                        assignee_kind, assignee_user_id, assignee_group_id, assignee_role_id, hidden,
                        duration_hours, test_case_id)
                    values (:definition, :position, :key, :summary, :description, :kind, :user, :group, :role,
                            :hidden, :duration, :testCase)
                    returning id""", new MapSqlParameterSource("definition", definitionId)
                    .addValue("position", i + 1)
                    .addValue("key", keys.get(i))
                    .addValue("summary", s.summary().strip())
                    .addValue("description", blankToNull(s.description()))
                    .addValue("kind", s.assigneeKind().name())
                    .addValue("user", s.assigneeKind() == AssigneeKind.USER ? s.userId() : null)
                    .addValue("group", s.assigneeKind() == AssigneeKind.GROUP ? s.groupId() : null)
                    .addValue("role", s.assigneeKind() == AssigneeKind.ROLE ? s.roleId() : null)
                    .addValue("hidden", Boolean.TRUE.equals(s.hidden()))
                    .addValue("duration", s.durationHours())
                    .addValue("testCase", s.testCaseId()), Long.class));
        }
        for (int i = 0; i < steps.size(); i++) {
            List<Integer> deps = steps.get(i).waitsFor() == null ? List.of() : steps.get(i).waitsFor();
            for (int dep : deps.stream().distinct().toList()) {
                jdbc.update("""
                        insert into process_definition_dependency (step_id, depends_on_step_id)
                        values (:step, :dep)""", new MapSqlParameterSource("step", ids.get(i)).addValue("dep", ids.get(dep)));
            }
        }
    }

    /**
     * The key of every step: the given ones first (validated: valid and unique), then keys made
     * from the summaries of the others, with "-2" etc. when taken.
     */
    static List<String> keys(List<DefinitionStepRequest> steps) {
        java.util.Set<String> taken = new java.util.HashSet<>();
        for (DefinitionStepRequest s : steps) {
            if (s.key() != null && !s.key().isBlank()) {
                taken.add(s.key().strip());
            }
        }
        List<String> keys = new ArrayList<>();
        for (DefinitionStepRequest s : steps) {
            if (s.key() != null && !s.key().isBlank()) {
                keys.add(s.key().strip());
            } else {
                String key = StepKeys.free(StepKeys.fromSummary(s.summary()), taken);
                taken.add(key);
                keys.add(key);
            }
        }
        return keys;
    }

    ProjectAccess manageable(BuggyWuggyPrincipal user, String projectKey) {
        ProjectAccess access = projects.access(user, projectKey).require(ProjectPermission.BROWSE_PROJECT);
        if (!access.has(ProjectPermission.MANAGE_PROCESSES)) {
            throw forbidden("process-definition.permission");
        }
        if (access.project().isArchived()) {
            throw conflict("project.archived", access.project().getProjectKey());
        }
        return access;
    }

    private void requireFreeName(long projectId, String name, Long except) {
        Boolean taken = jdbc.queryForObject("""
                select exists (select 1 from process_definition where project_id = :project
                               and lower(name) = lower(:name) and (cast(:except as bigint) is null or id <> :except))""",
                new MapSqlParameterSource("project", projectId).addValue("name", name).addValue("except", except),
                Boolean.class);
        if (Boolean.TRUE.equals(taken)) {
            throw conflict("process-definition.name-taken", name);
        }
    }

    static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp t = rs.getTimestamp(column);
        return t == null ? null : t.toInstant();
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
