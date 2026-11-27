# Rights management: roles that say what they may do

Status: plan · Last updated: 2026-11-27 · See also: [proposal-permission-schemes.md](proposal-permission-schemes.md), [domain-model.md](domain-model.md) §7.2, [plan-release-2.0.md](plan-release-2.0.md)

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
- **Templates for a new role:** *Budget managers* (see the project, Budget manager), *Testers* (see the project, create issues, Test creator), *Auditors* (see the project, View restricted issues). Offered as a choice in **New role**, editable afterwards; not created by the migration.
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

- **Roles stay the way to give permissions.** People are added to roles per project (as now); what a role may do is set once, for all projects. No direct grants to users in step 1 and 2.
- **Global administration stays separate:** a BuggyWuggy administrator does not get *Budget manager* or *View restricted issues* by being one; they need a role in the project like anyone else (as now).
- **Who changes what:** what roles may do is changed by BuggyWuggy administrators only (it applies to every project). Who is in a role is changed by project administrators (as now).
- **History:** every change of a role or a grant is recorded with who and when, and shown on the Roles tab (*Last changed by … on …*).
- **Existing installations** keep exactly the permissions they have: the migration adds nothing but the history columns.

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

## Decisions to take

1. **Step 1 on the one existing scheme** (recommended) or the full scheme editor of the proposal straight away.
2. **What roles may do: BuggyWuggy administrators only** (recommended), or also project administrators for their own project (that needs a scheme per project, step 3).
3. **Role templates** offered in *New role* (recommended), or created by the migration in every installation.
4. **Steps 1 and 2 together in one plan branch** (`plan/permissions`), or step 1 first as a small release.
