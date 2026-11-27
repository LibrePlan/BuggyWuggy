# Rights management: roles that say what they may do

Status: built (branch `plan/permissions`) · Last updated: 2026-11-27 · See also: [proposal-permission-schemes.md](proposal-permission-schemes.md), [domain-model.md](domain-model.md) §7.2, [plan-release-2.0.md](plan-release-2.0.md)

Administrators make roles such as *Budget managers* or *Testers* and decide what each role may do; project administrators then put people in those roles, as they do now. Everyone can see what a role allows and why a person may or may not do something.

## The problem

- **"How do I make someone budget manager?"** Today only by adding them to the role *Administrators* of the project, which also lets them delete issues and change every setting. The four permissions of 2.0 (*Budget manager*, *View restricted issues*, *Test creator*, *Process creator*) can only be given that way.
- **Roles are a black box.** *People and roles* shows three roles with one line of text each. What *Developers* may do exactly, or which role gives *Budget manager*, is nowhere in the interface.
- **"Why can't she …?"** cannot be answered without SQL: a permission can come from a role, through a group, in a scheme that the interface does not show.

The data model can already do all of this (`permission_scheme`, `permission_grant`, `project_role`); only the interface and API are missing. Today every installation has one scheme, *Default Permission Scheme*, and every grant in it goes to one of the three roles.

## Goal, in three steps

Each step is useful on its own and can be released separately.

### Step 1 — Roles and their permissions (Administration)

- **Administration → Roles** (new tab, next to *Permissions*): the project roles with what they may do.
  - A table of all project permissions (rows) against the roles (columns), with a checkbox per cell. The permissions are grouped (*Project*, *Issues*, *Comments*, *Attachments*, *Time and budget*, *Tests*, *Processes*, *Administration*) and each has its name and a one-line explanation, as on the global *Permissions* tab.
  - **New role**, **Rename**, **Delete** (only when no project uses it, or after a confirmation that names the projects and people who lose it).
  - Changes take effect at once, for every project (there is one scheme).
- **Templates for a new role:** *Budget managers* (see the project, Budget manager), *Testers* (see the project, create issues, Test creator), *Auditors* (see the project, View restricted issues). (Decided: created by the migration, see *As built*.)
- **No lock-out:** a change that leaves no role with *Administer project* is refused. BuggyWuggy administrators keep Administration whatever happens.

With this step the question above is answered as: *Administration → Roles → New role → Budget managers*, then in the project *People and roles → Budget managers → Add user*.

### Step 2 — People and roles that explain themselves (Project settings)

- Each role card shows **what the role may do** (a short list: *Can: see the project, comment, see costs and set budgets*), with a link to Administration → Roles for BuggyWuggy administrators.
- Roles that are empty in the project are folded away under **More roles**, so the three usual roles stay on top.
- **Check a person** (new, at the top of the tab): choose a user and see every project permission they have, and for each one **why**: *through the role Developers, as member of the group support*. A permission they lack shows which role would give it. This also answers *Permissions: why can't I …?* from the user guide.
- The disabled buttons with a **?** across the interface name the role that gives the permission (*Ask a project administrator to add you to Budget managers*) instead of only the permission.

### Step 3 — Several schemes (only when needed)

What [proposal-permission-schemes.md](proposal-permission-schemes.md) describes beyond step 1: more than one scheme, a scheme per project, copying schemes, and holders other than roles (a group, a user, the reporter, the assignee, the project lead) directly in a scheme. Only built when an installation needs projects with different rules; step 1 covers the common case with roles alone.

## Rules

- **Roles stay the usual way to give permissions.** People are added to roles per project (as now); what a role may do is set in the project's scheme. A scheme can also give a permission directly to a group, a user, the project lead or anyone logged in.
- **Global administration stays separate:** a BuggyWuggy administrator does not get *Budget manager* or *View restricted issues* by being one; they need a role in the project like anyone else (as now).
- **Who changes what:** what roles may do is changed by BuggyWuggy administrators only (it applies to every project). Who is in a role is changed by project administrators (as now).
- **History:** every change of a role or a grant is recorded with who and when, and shown on the Roles tab (*Last changed by … on …*).
- **Existing installations** keep exactly the permissions they have: the migration adds the history columns and four empty roles (see *As built*).

## REST API

- `GET /api/v1/admin/project-roles` (with their permissions and the number of projects and people per role), `POST`, `PUT /{id}` (name, description), `DELETE /{id}`.
- `PUT /api/v1/admin/project-roles/{id}/permissions` with the full list of permissions of the role (one request per change of the matrix, refused when it would leave no *Administer project*).
- `GET /api/v1/projects/{key}/access/{userId}`: the permissions of a user in the project with their source (role, and group if through a group); for project administrators.
- `GET /api/v1/projects/{key}/roles` gains the permissions of each role (for the cards of step 2).

## Implementation steps

1. **Server, step 1:** role CRUD and the permission list per role on the default scheme; the lock-out check; history (`updated_by`, `updated_at` on `project_role` and a small `permission_change` log); the permission names and explanations as one list shared with the web interface. Migration V105.
2. **Web, step 1:** Administration → Roles with the matrix and *New role* with the templates.
3. **Web and server, step 2:** permissions on the role cards, *More roles*, *Check a person*, and the role names in the **?** texts.
4. Seed (`scripts/seed/permissions.sh`: a role *Budget managers* with kees in TRY), checklist, user guide (*Project settings*, *Permissions: why can't I…?*), installation guide (Administration → Roles), domain model.

## Tests

- A new role with *Budget manager* only: a member sees the tab Budget and nothing else of Project settings, and cannot edit issues.
- Removing a permission from a role takes effect on the next request; so does deleting a role.
- The lock-out rule: removing *Administer project* from the last role that has it is refused.
- *Check a person* names the role and the group a permission comes from, and the role that would give a missing one.
- An upgraded database keeps every grant it had (UpgradeFrom1xTest compares the schema; a new assertion compares the grants).

## Decisions taken

1. **The full scheme editor straight away** (step 3 is built together with steps 1 and 2): several schemes, a scheme per project, copy, rename, delete, and holders other than roles.
2. **Only BuggyWuggy administrators** change schemes and roles, and choose the scheme of a project.
3. **The roles are created by the migration** in every installation, with their grants in every scheme.
4. **Steps 1, 2 and 3 in one branch**, `plan/permissions`.

## As built

- **Migration V105** adds `updated_at` and `updated_by` to `permission_scheme` and `project_role` (who changed it last, shown in Administration), and four roles with their grants in every existing scheme. They start empty, so no one's permissions change on upgrade:

  | Role | May do |
  |---|---|
  | *Budget managers* | Browse project, Budget manager |
  | *Testers* | Browse project, Create issues, Add comments, Edit own comments, Add attachments, Test creator |
  | *Auditors* | Browse project, View restricted issues |
  | *Process owners* | Browse project, Create issues, Add comments, Edit own comments, Process creator |

  A role with the same name that already exists is left alone (and gets the grants).
- **Administration → Permission schemes** (new tab; the tab *Permissions* is now called *Global permissions*): the schemes with the projects that use them; **New scheme**, **Copy**, **Delete** (not the default scheme, not a scheme that projects use). One scheme opens as a **matrix**: the permissions (rows, with their explanation) against the holders (columns): every role, *Project lead*, *Anyone logged in*, and the groups and users that have a grant in the scheme; **Show column** adds a group or a user. A tick gives the permission at once. **Rename** and **Make default** (new projects get the default scheme).
- **Administration → Project roles** (new tab): the roles with how many members in how many projects; **New role**, **Edit**, **Delete** (removes its members in every project and its grants in every scheme). *Administrators* cannot be renamed or deleted: new projects give it to their lead.
- **No lock-out:** removing a grant or a role that would leave a scheme without any holder of *Administer project* is refused (409 `permission-scheme.lock-out`). BuggyWuggy administrators can always administer every project.
- **Holders** *Reporter*, *Assignee* and *Anonymous* exist in the data model but are not evaluated by `ProjectPermissionService`; the editor does not offer them, and shows existing ones only to be removed.
- **Project settings → People and roles:** each card says what the role may do; roles nobody has in the project are folded under **More roles**; **Check a person** lists every permission of a user in the project with its source (*role Developers, as member of group support*) or the roles that would give it. BuggyWuggy administrators choose the project's **permission scheme** here.
- **The disabled buttons with a ?** for tests, processes and restricted issues name the roles that give the permission in the project (*Ask a project administrator to add you to one of these roles: Administrators, Testers.*), from `rolesFor` of `GET /api/v1/projects/{key}/my-permissions`.
- **REST API** (`/api/v1/admin/**` for BuggyWuggy administrators):
  - `GET/POST /api/v1/admin/permission-schemes`, `GET/PATCH/DELETE /api/v1/admin/permission-schemes/{id}` (PATCH: `name`, `description`, `makeDefault`; POST: `copyOfId` to copy);
  - `POST /api/v1/admin/permission-schemes/{id}/grants` (`permission`, `holderType`, `holderId`), `DELETE …/grants/{grantId}`;
  - `GET/POST /api/v1/admin/project-roles`, `PUT/DELETE /api/v1/admin/project-roles/{id}`;
  - `PATCH /api/v1/projects/{key}` with `permissionSchemeId` (BuggyWuggy administrators);
  - `GET /api/v1/projects/{key}/access/{userId}` (project administrators);
  - `GET /api/v1/projects/{key}/roles` gains `permissions` per role.
- The REST API changed from the proposal above: grants are added and removed one at a time (a cell of the matrix) instead of `PUT …/permissions` per role, and there is no separate change log: the history is *last changed by … on …* per scheme and role.
- Tests: `PermissionSchemeIntegrationTest`; `IntegrationTest` restores schemes, roles and grants before each test.
- Seed `scripts/seed/permissions.sh`, checklist [checklists/permissions.md](checklists/permissions.md).
