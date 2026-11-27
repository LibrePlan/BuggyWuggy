/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.permission;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.notFound;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.buggywuggy.issue.IssueDtos.ProjectRef;
import org.buggywuggy.permission.PermissionDtos.CreateSchemeRequest;
import org.buggywuggy.permission.PermissionDtos.Grant;
import org.buggywuggy.permission.PermissionDtos.GrantRequest;
import org.buggywuggy.permission.PermissionDtos.RoleRequest;
import org.buggywuggy.permission.PermissionDtos.RoleResponse;
import org.buggywuggy.permission.PermissionDtos.SchemeResponse;
import org.buggywuggy.permission.PermissionDtos.SchemeSummary;
import org.buggywuggy.permission.PermissionDtos.UpdateSchemeRequest;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectRole;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Permission schemes and project roles, for BuggyWuggy administrators (docs/plan-permissions.md).
 * A scheme says which roles, groups and users hold which project permission; every project uses
 * one scheme. Changes take effect on the next request, as permissions are evaluated per request.
 *
 * <p>No lock-out: a scheme always keeps at least one holder of {@code ADMINISTER_PROJECT}.
 */
@Service
@Transactional
public class PermissionSchemeService {

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;

    public PermissionSchemeService(NamedParameterJdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    // --- schemes ---------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<SchemeSummary> list() {
        Map<Long, List<ProjectRef>> projects = projectsBySchema();
        return jdbc.query("""
                select s.id, s.name, s.description, s.is_default, s.updated_at,
                       u.id as u_id, u.username, u.display_name
                from permission_scheme s left join user_account u on u.id = s.updated_by
                order by s.is_default desc, lower(s.name)""", Map.of(), (rs, n) -> new SchemeSummary(
                rs.getLong("id"), rs.getString("name"), rs.getString("description"), rs.getBoolean("is_default"),
                projects.getOrDefault(rs.getLong("id"), List.of()), instant(rs, "updated_at"), updatedBy(rs)));
    }

    @Transactional(readOnly = true)
    public SchemeResponse get(long id) {
        SchemeSummary s = list().stream().filter(x -> x.id() == id).findFirst()
                .orElseThrow(() -> notFound("permission-scheme.not-found", id));
        return new SchemeResponse(s.id(), s.name(), s.description(), s.isDefault(), s.projects(), grants(id),
                s.updatedAt(), s.updatedBy());
    }

    public SchemeResponse create(BuggyWuggyPrincipal user, CreateSchemeRequest request) {
        if (request.copyOfId() != null) {
            requireScheme(request.copyOfId());
        }
        long id;
        try {
            id = jdbc.queryForObject("""
                    insert into permission_scheme (name, description, updated_at, updated_by)
                    values (:name, :description, :now, :user) returning id""",
                    params(user).addValue("name", request.name().trim())
                            .addValue("description", blankToNull(request.description())), Long.class);
        } catch (DuplicateKeyException e) {
            throw conflict("permission-scheme.name-taken", request.name().trim());
        }
        if (request.copyOfId() != null) {
            jdbc.update("""
                    insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
                    select :id, permission, holder_type, holder_ref from permission_grant
                    where permission_scheme_id = :from""", Map.of("id", id, "from", request.copyOfId()));
        }
        return get(id);
    }

    public SchemeResponse update(BuggyWuggyPrincipal user, long id, UpdateSchemeRequest request) {
        requireScheme(id);
        if (request.name() != null) {
            try {
                jdbc.update("update permission_scheme set name = :name where id = :id",
                        Map.of("name", request.name().trim(), "id", id));
            } catch (DuplicateKeyException e) {
                throw conflict("permission-scheme.name-taken", request.name().trim());
            }
        }
        if (request.description() != null) {
            jdbc.update("update permission_scheme set description = :d where id = :id",
                    new MapSqlParameterSource("id", id).addValue("d", blankToNull(request.description())));
        }
        if (Boolean.TRUE.equals(request.makeDefault())) {
            // Two steps: at most one default (partial unique index).
            jdbc.update("update permission_scheme set is_default = false where is_default and id <> :id",
                    Map.of("id", id));
            jdbc.update("update permission_scheme set is_default = true where id = :id", Map.of("id", id));
        }
        touchScheme(user, id);
        return get(id);
    }

    /** Only a scheme that is not the default and that no project uses. */
    public void delete(long id) {
        SchemeResponse scheme = get(id);
        if (scheme.isDefault()) {
            throw conflict("permission-scheme.default");
        }
        if (!scheme.projects().isEmpty()) {
            throw conflict("permission-scheme.in-use", scheme.projects().size());
        }
        jdbc.update("delete from permission_scheme where id = :id", Map.of("id", id));
    }

    public SchemeResponse addGrant(BuggyWuggyPrincipal user, long schemeId, GrantRequest request) {
        requireScheme(schemeId);
        HolderType type = request.holderType();
        if (!type.editable()) {
            throw badRequest("permission-scheme.holder-not-supported", type.name());
        }
        Long ref = type.hasRef() ? request.holderId() : null;
        if (type.hasRef() && (ref == null || !holderExists(type, ref))) {
            throw badRequest("permission-scheme.holder-invalid");
        }
        jdbc.update("""
                insert into permission_grant (permission_scheme_id, permission, holder_type, holder_ref)
                values (:scheme, :permission, :type, :ref) on conflict do nothing""",
                new MapSqlParameterSource("scheme", schemeId).addValue("permission", request.permission().name())
                        .addValue("type", type.name()).addValue("ref", ref));
        touchScheme(user, schemeId);
        return get(schemeId);
    }

    public SchemeResponse removeGrant(BuggyWuggyPrincipal user, long schemeId, long grantId) {
        requireScheme(schemeId);
        int removed = jdbc.update("delete from permission_grant where id = :id and permission_scheme_id = :scheme",
                Map.of("id", grantId, "scheme", schemeId));
        if (removed == 0) {
            throw notFound("permission-scheme.grant-not-found", grantId);
        }
        requireAdministrator(schemeId);
        touchScheme(user, schemeId);
        return get(schemeId);
    }

    // --- project roles ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<RoleResponse> roles() {
        return jdbc.query("""
                select r.id, r.name, r.description, r.updated_at, u.id as u_id, u.username, u.display_name,
                       (select count(distinct a.project_id) from project_role_actor a where a.project_role_id = r.id)
                           as projects,
                       (select count(*) from project_role_actor a where a.project_role_id = r.id) as members
                from project_role r left join user_account u on u.id = r.updated_by
                order by lower(r.name)""", Map.of(), (rs, n) -> new RoleResponse(rs.getLong("id"),
                rs.getString("name"), rs.getString("description"), builtIn(rs.getString("name")),
                rs.getInt("projects"), rs.getInt("members"), instant(rs, "updated_at"), updatedBy(rs)));
    }

    public RoleResponse createRole(BuggyWuggyPrincipal user, RoleRequest request) {
        long id;
        try {
            id = jdbc.queryForObject("""
                    insert into project_role (name, description, updated_at, updated_by)
                    values (:name, :description, :now, :user) returning id""",
                    params(user).addValue("name", request.name().trim())
                            .addValue("description", blankToNull(request.description())), Long.class);
        } catch (DuplicateKeyException e) {
            throw conflict("project-role.name-taken", request.name().trim());
        }
        return role(id);
    }

    public RoleResponse updateRole(BuggyWuggyPrincipal user, long id, RoleRequest request) {
        RoleResponse role = role(id);
        String name = request.name().trim();
        if (role.builtIn() && !role.name().equals(name)) {
            throw conflict("project-role.built-in", role.name());
        }
        try {
            jdbc.update("""
                    update project_role set name = :name, description = :description, updated_at = :now,
                        updated_by = :user where id = :id""",
                    params(user).addValue("id", id).addValue("name", name)
                            .addValue("description", blankToNull(request.description())));
        } catch (DuplicateKeyException e) {
            throw conflict("project-role.name-taken", name);
        }
        return role(id);
    }

    /**
     * Deletes a role with its members in every project and its grants in every scheme; refused
     * for the built-in role, when a scheme would be left without a project administrator, and
     * while a process definition gives steps to the role (docs/plan-process-roles.md).
     */
    public void deleteRole(long id) {
        RoleResponse role = role(id);
        if (role.builtIn()) {
            throw conflict("project-role.built-in", role.name());
        }
        List<String> definitions = jdbc.queryForList("""
                select distinct p.key || ': ' || d.name from process_definition_step s
                join process_definition d on d.id = s.definition_id join project p on p.id = d.project_id
                where s.assignee_role_id = :id order by 1""", Map.of("id", id), String.class);
        if (!definitions.isEmpty()) {
            throw conflict("project-role.in-process", role.name(), String.join(", ", definitions));
        }
        List<Long> schemes = jdbc.queryForList("""
                select distinct permission_scheme_id from permission_grant
                where holder_type = 'PROJECT_ROLE' and holder_ref = :id""", Map.of("id", id), Long.class);
        jdbc.update("delete from permission_grant where holder_type = 'PROJECT_ROLE' and holder_ref = :id",
                Map.of("id", id));
        schemes.forEach(this::requireAdministrator);
        jdbc.update("delete from project_role where id = :id", Map.of("id", id));
    }

    // --- helpers ---------------------------------------------------------------------

    /** The grants of a scheme, by permission and then holder. */
    List<Grant> grants(long schemeId) {
        List<Grant> grants = jdbc.query("""
                select g.id, g.permission, g.holder_type, g.holder_ref,
                       coalesce(r.name, ug.name, u.display_name) as holder_name
                from permission_grant g
                left join project_role r on g.holder_type = 'PROJECT_ROLE' and r.id = g.holder_ref
                left join user_group ug on g.holder_type = 'GROUP' and ug.id = g.holder_ref
                left join user_account u on g.holder_type = 'USER' and u.id = g.holder_ref
                where g.permission_scheme_id = :scheme""", Map.of("scheme", schemeId), (rs, n) -> {
            long ref = rs.getLong("holder_ref");
            return new Grant(rs.getLong("id"), ProjectPermission.valueOf(rs.getString("permission")),
                    HolderType.valueOf(rs.getString("holder_type")), rs.wasNull() ? null : ref,
                    rs.getString("holder_name"));
        });
        List<Grant> sorted = new ArrayList<>(grants);
        sorted.sort(java.util.Comparator.comparing(Grant::permission).thenComparing(Grant::holderType)
                .thenComparing(g -> g.holderName() == null ? "" : g.holderName().toLowerCase(java.util.Locale.ROOT)));
        return sorted;
    }

    private void requireAdministrator(long schemeId) {
        Boolean any = jdbc.queryForObject("""
                select exists (select 1 from permission_grant
                               where permission_scheme_id = :scheme and permission = 'ADMINISTER_PROJECT')""",
                Map.of("scheme", schemeId), Boolean.class);
        if (!Boolean.TRUE.equals(any)) {
            String name = jdbc.queryForObject("select name from permission_scheme where id = :id",
                    Map.of("id", schemeId), String.class);
            throw conflict("permission-scheme.lock-out", name);
        }
    }

    /** Refuses an id that is no permission scheme (404). */
    public void requireScheme(long id) {
        Boolean exists = jdbc.queryForObject("select exists (select 1 from permission_scheme where id = :id)",
                Map.of("id", id), Boolean.class);
        if (!Boolean.TRUE.equals(exists)) {
            throw notFound("permission-scheme.not-found", id);
        }
    }

    private RoleResponse role(long id) {
        return roles().stream().filter(r -> r.id() == id).findFirst()
                .orElseThrow(() -> notFound("project-role.not-found", id));
    }

    private boolean holderExists(HolderType type, long ref) {
        String table = switch (type) {
            case PROJECT_ROLE -> "project_role";
            case GROUP -> "user_group";
            case USER -> "user_account";
            default -> throw new IllegalArgumentException(type.name());
        };
        return Boolean.TRUE.equals(jdbc.queryForObject("select exists (select 1 from " + table + " where id = :id)",
                Map.of("id", ref), Boolean.class));
    }

    private void touchScheme(BuggyWuggyPrincipal user, long id) {
        jdbc.update("update permission_scheme set updated_at = :now, updated_by = :user where id = :id",
                params(user).addValue("id", id));
    }

    private Map<Long, List<ProjectRef>> projectsBySchema() {
        Map<Long, List<ProjectRef>> result = new HashMap<>();
        jdbc.query("select id, key, name, permission_scheme_id from project order by key", Map.of(), rs -> {
            result.computeIfAbsent(rs.getLong("permission_scheme_id"), k -> new ArrayList<>())
                    .add(new ProjectRef(rs.getLong("id"), rs.getString("key"), rs.getString("name")));
        });
        return result;
    }

    private MapSqlParameterSource params(BuggyWuggyPrincipal user) {
        return new MapSqlParameterSource("now", Timestamp.from(clock.instant())).addValue("user", user.id());
    }

    /** The role that new projects give their lead: it cannot be renamed or deleted. */
    static boolean builtIn(String roleName) {
        return ProjectRole.ADMINISTRATORS.equals(roleName);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp t = rs.getTimestamp(column);
        return t == null ? null : t.toInstant();
    }

    private static UserRef updatedBy(ResultSet rs) throws SQLException {
        long id = rs.getLong("u_id");
        return rs.wasNull() ? null : new UserRef(id, rs.getString("username"), rs.getString("display_name"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
