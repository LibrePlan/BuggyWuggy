/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.permission;

import static org.buggywuggy.common.ApiException.notFound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.buggywuggy.permission.PermissionDtos.AccessResponse;
import org.buggywuggy.permission.PermissionDtos.AccessSource;
import org.buggywuggy.permission.PermissionDtos.Grant;
import org.buggywuggy.permission.PermissionDtos.PermissionAccess;
import org.buggywuggy.permission.PermissionDtos.SourceKind;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.security.Authorities;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Check a person" (docs/plan-permissions.md, step 2): every project permission of a user in a
 * project, with the role, group or other holder it comes from, and the roles that would give a
 * missing one. The same rules as ProjectPermissionService, spelled out per source.
 */
@Service
@Transactional(readOnly = true)
public class AccessCheckService {

    private final NamedParameterJdbcTemplate jdbc;
    private final ProjectService projects;
    private final PermissionSchemeService schemes;

    public AccessCheckService(NamedParameterJdbcTemplate jdbc, ProjectService projects,
            PermissionSchemeService schemes) {
        this.jdbc = jdbc;
        this.projects = projects;
        this.schemes = schemes;
    }

    /** For project administrators of the project. */
    public AccessResponse check(BuggyWuggyPrincipal viewer, String projectIdOrKey, long userId) {
        ProjectAccess access = projects.access(viewer, projectIdOrKey).require(ProjectPermission.ADMINISTER_PROJECT);
        long projectId = access.projectId();
        record Person(UserRef ref, boolean active, boolean systemAdmin) {
        }
        Person person = jdbc.query("select id, username, display_name, active, system_admin from user_account where id = :id",
                Map.of("id", userId), rs -> rs.next()
                        ? new Person(new UserRef(rs.getLong(1), rs.getString(2), rs.getString(3)), rs.getBoolean(4),
                                rs.getBoolean(5))
                        : null);
        if (person == null) {
            throw notFound("user.not-found", userId);
        }
        long schemeId = access.project().getPermissionSchemeId();
        String schemeName = jdbc.queryForObject("select name from permission_scheme where id = :id",
                Map.of("id", schemeId), String.class);
        Map<Long, String> groups = new HashMap<>();
        jdbc.query("""
                select g.id, g.name from group_membership m join user_group g on g.id = m.group_id
                where m.user_id = :user""", Map.of("user", userId), rs -> {
            groups.put(rs.getLong(1), rs.getString(2));
        });
        // The user's places in the project's roles: directly (group null) or through a group.
        record Place(long roleId, String role, Long groupId) {
        }
        List<Place> places = jdbc.query("""
                select a.project_role_id, r.name, a.group_id
                from project_role_actor a join project_role r on r.id = a.project_role_id
                where a.project_id = :project
                  and (a.user_id = :user
                       or a.group_id in (select m.group_id from group_membership m where m.user_id = :user))""",
                Map.of("project", projectId, "user", userId), (rs, n) -> {
                    long group = rs.getLong(3);
                    return new Place(rs.getLong(1), rs.getString(2), rs.wasNull() ? null : group);
                });
        boolean globalAdmin = person.systemAdmin() || Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from global_permission_grant gp
                               join group_membership m on m.group_id = gp.group_id
                               where gp.permission = :p and m.user_id = :user)""",
                Map.of("p", Authorities.ADMINISTER, "user", userId), Boolean.class));
        Long leadId = access.project().getLead() == null ? null : access.project().getLead().getId();

        List<Grant> grants = schemes.grants(schemeId);
        List<PermissionAccess> result = new ArrayList<>();
        for (ProjectPermission permission : ProjectPermission.values()) {
            Set<AccessSource> sources = new LinkedHashSet<>();
            Set<String> rolesThatGive = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Grant g : grants) {
                if (g.permission() != permission) {
                    continue;
                }
                switch (g.holderType()) {
                    case PROJECT_ROLE -> {
                        rolesThatGive.add(g.holderName());
                        for (Place place : places) {
                            if (place.roleId() == g.holderId()) {
                                sources.add(new AccessSource(SourceKind.ROLE, place.role(),
                                        place.groupId() == null ? null : groups.get(place.groupId())));
                            }
                        }
                    }
                    case GROUP -> {
                        if (groups.containsKey(g.holderId())) {
                            sources.add(new AccessSource(SourceKind.GROUP, null, groups.get(g.holderId())));
                        }
                    }
                    case USER -> {
                        if (g.holderId() == userId) {
                            sources.add(new AccessSource(SourceKind.USER, null, null));
                        }
                    }
                    case PROJECT_LEAD -> {
                        if (leadId != null && leadId == userId) {
                            sources.add(new AccessSource(SourceKind.PROJECT_LEAD, null, null));
                        }
                    }
                    case ANYONE_LOGGED_IN, ANONYMOUS -> sources.add(new AccessSource(SourceKind.ANYONE_LOGGED_IN, null, null));
                    default -> {
                        // REPORTER and ASSIGNEE are not evaluated.
                    }
                }
            }
            if (permission == ProjectPermission.ADMINISTER_PROJECT && globalAdmin) {
                sources.add(new AccessSource(SourceKind.GLOBAL_ADMINISTRATOR, null, null));
            }
            boolean granted = person.active() && !sources.isEmpty();
            result.add(new PermissionAccess(permission, granted, List.copyOf(sources), List.copyOf(rolesThatGive)));
        }
        return new AccessResponse(person.ref(), person.active(), schemeName, result);
    }
}
