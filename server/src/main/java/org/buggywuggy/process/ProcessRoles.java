/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.notFound;

import java.util.List;
import java.util.Map;
import org.buggywuggy.process.ProcessDtos.ProcessRoleMembers;
import org.buggywuggy.process.ProcessDtos.RoleRef;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectPermissionService;
import org.buggywuggy.user.UserDtos.GroupRef;
import org.buggywuggy.user.UserDtos.UserRef;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * A project role as who does a step (docs/plan-process-roles.md): the members of the role in a
 * project who can get a step, and who gets it. One member: that one. Several: the one chosen,
 * which must be a member. None: the one chosen, anyone who may be assigned issues.
 */
@Component
public class ProcessRoles {

    /** Who gets a step: a user or a group, and the role it came from. */
    record Planned(Long userId, Long groupId, long roleId) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final ProjectPermissionService permissions;

    public ProcessRoles(NamedParameterJdbcTemplate jdbc, ProjectPermissionService permissions) {
        this.jdbc = jdbc;
        this.permissions = permissions;
    }

    public RoleRef role(long roleId) {
        return jdbc.query("select id, name from project_role where id = :id", Map.of("id", roleId),
                (rs, n) -> new RoleRef(rs.getLong("id"), rs.getString("name"))).stream().findFirst()
                .orElseThrow(() -> notFound("project-role.not-found", roleId));
    }

    /**
     * The members of the role in the project that can get a step: active users who may be
     * assigned issues, and groups with at least one such member (a group is offered as a whole,
     * its queue, not its members).
     */
    public ProcessRoleMembers members(long projectId, long roleId) {
        RoleRef role = role(roleId);
        Map<String, Object> params = Map.of("project", projectId, "role", roleId);
        List<UserRef> allUsers = jdbc.query("""
                select u.id, u.username, u.display_name from project_role_actor a
                join user_account u on u.id = a.user_id
                where a.project_id = :project and a.project_role_id = :role and u.active
                order by lower(u.display_name), u.id""", params,
                (rs, n) -> new UserRef(rs.getLong("id"), rs.getString("username"), rs.getString("display_name")));
        List<UserRef> users = allUsers.stream()
                .filter(u -> permissions.userHas(u.id(), projectId, ProjectPermission.ASSIGNABLE_USER)).toList();
        List<GroupRef> allGroups = jdbc.query("""
                select g.id, g.name from project_role_actor a join user_group g on g.id = a.group_id
                where a.project_id = :project and a.project_role_id = :role
                order by lower(g.name), g.id""", params,
                (rs, n) -> new GroupRef(rs.getLong("id"), rs.getString("name")));
        List<GroupRef> groups = allGroups.stream()
                .filter(g -> permissions.groupHasMemberWith(g.id(), projectId, ProjectPermission.ASSIGNABLE_USER))
                .toList();
        int notAssignable = allUsers.size() - users.size() + allGroups.size() - groups.size();
        return new ProcessRoleMembers(role, users, groups, notAssignable);
    }

    /**
     * Who gets a role step: the only member; otherwise the chosen user or group ({@code
     * chosenUser} / {@code chosenGroup}, at most one), which must be a member when the role has
     * several. Whether the chosen one may be assigned issues is checked by the caller.
     */
    Planned resolve(long projectId, long roleId, Long chosenUser, Long chosenGroup, int position) {
        ProcessRoleMembers members = members(projectId, roleId);
        int count = members.users().size() + members.groups().size();
        if (count == 1) {
            return members.users().isEmpty()
                    ? new Planned(null, members.groups().getFirst().id(), roleId)
                    : new Planned(members.users().getFirst().id(), null, roleId);
        }
        if ((chosenUser == null) == (chosenGroup == null)) {
            String code = count > 0 ? "process.role-choice-required"
                    : members.notAssignable() > 0 ? "process.role-not-assignable-choice" : "process.role-empty-choice";
            throw badRequest(code, position, members.role().name());
        }
        if (count > 1 && members.users().stream().noneMatch(u -> u.id() == (chosenUser == null ? -1 : chosenUser))
                && members.groups().stream().noneMatch(g -> g.id() == (chosenGroup == null ? -1 : chosenGroup))) {
            throw badRequest("process.role-not-member", position, members.role().name());
        }
        return new Planned(chosenUser, chosenGroup, roleId);
    }
}
