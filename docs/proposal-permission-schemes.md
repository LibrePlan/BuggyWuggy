# Permission scheme editor

Status: proposal (later, not in 2.0); steps 1 and 2 of [plan-permissions.md](plan-permissions.md) cover its common case · Last updated: 2026-11-27 · See also: [domain-model.md](domain-model.md) §7.2, [plan-release-2.0.md](plan-release-2.0.md), [proposal-workflow-editor.md](proposal-workflow-editor.md)

Administrators decide in the web interface which project roles (and groups, users, the reporter, the assignee or the project lead) hold which project permission, instead of the fixed grants of the default permission scheme.

## Why

The data model already stores permissions as data: `permission_scheme` and `permission_grant` (`docs/domain-model.md` §7.2). Only the UI and API to change them are missing: the web interface edits role membership per project (*People and roles*), not what a role may do.

That is enough as long as the three default roles cover what people need. Release 2.0 adds permissions that are often given to people who should not administer the project:

| Permission | Plan | Typical holder without project administration |
|---|---|---|
| `MANAGE_BUDGET` (*Budget manager*) | [plan-time-tracking.md](plan-time-tracking.md) | a controller or account manager |
| `VIEW_RESTRICTED_ISSUES` (*View restricted issues*) | [plan-processes.md](plan-processes.md) | an auditor |
| `MANAGE_TESTS` (*Test creator*) | [plan-test-runs.md](plan-test-runs.md) | a tester |
| `MANAGE_PROCESSES` (*Process creator*) | [plan-processes.md](plan-processes.md) | a process owner |

Until this editor exists, each of them is granted by default to the role *Administrators* only. Giving one of them to someone means making that person a project administrator; taking it away from a project administrator is not possible in the web interface.

## Goal

- **Admin → Permission schemes:** a list of schemes, with the projects that use each one. The default scheme is used for new projects.
- **A scheme's page:** a table of all project permissions (rows, grouped: projects, issues, comments, attachments, time and budget, tests, processes, administration) against their holders. Each permission shows its name and a one-line explanation, also in the help.
- **Holders:** a project role, a group, a user, the reporter, the assignee, the project lead, or anyone logged in, as `permission_grant` already allows. Roles are the normal way; the others are for special cases.
- **Copy, rename, delete** a scheme. A scheme in use cannot be deleted.
- **Project settings → Details:** BuggyWuggy administrators choose the scheme of a project.
- **Project roles:** administrators add, rename and delete roles (not only the three seeded ones), for example a role *Budget managers* with only `BROWSE_PROJECT` and `MANAGE_BUDGET`.
- Changes take effect immediately, as role changes do now (permissions are read per request).

## Rules

- **No lock-out:** a change that leaves a project in use without any holder of `ADMINISTER_PROJECT` is refused, unless the BuggyWuggy administrators keep it through a group. BuggyWuggy administrators can always open Administration and repair a scheme.
- **Global administration stays separate:** `ADMINISTER` does not add project permissions such as `MANAGE_BUDGET`; a BuggyWuggy administrator who should see costs gets the permission through a scheme like anyone else.
- **Shared schemes:** a change applies to every project using the scheme. The page says how many projects that are, and offers *Copy* to change only some.
- **History:** who changed which grant and when (`updated_by`, `updated_at`, or an audit log of settings, see *Later* in [plan-time-tracking.md](plan-time-tracking.md)).

## REST API

- `GET/POST /api/v1/admin/permission-schemes`, `GET/PUT/DELETE /api/v1/admin/permission-schemes/{id}`;
- `PUT/DELETE /api/v1/admin/permission-schemes/{id}/grants` for one grant (permission, holder type, holder);
- `GET/POST/PUT/DELETE /api/v1/admin/project-roles`;
- the scheme of a project in `PATCH /api/v1/projects/{key}` (`permissionSchemeId`, BuggyWuggy administrators only).

## Tests

- A grant to a role, a group and a user each takes effect on the next request, and so does its removal.
- The lock-out rule: removing the last `ADMINISTER_PROJECT` holder is refused.
- A scheme in use cannot be deleted; a copy is independent of the original.
- A budget manager without `ADMINISTER_PROJECT` sees only the tab Budget in Project settings (already supported by the web interface since time tracking; this editor makes it reachable without SQL).

## Open points

- One table per scheme, or a page per permission? A table of about 25 permissions by a handful of roles is readable; many groups and users as holders are not.
- Whether project administrators may change the scheme of their own project, or only BuggyWuggy administrators.
- Built together with the workflow editor (both are "configuration as data" admin screens) or on its own.
