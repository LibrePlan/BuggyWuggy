# Plan: a project role as who does a process step

Status: done (2026-11-27), merged into main (7af381c, 2.0.28). Follows [plan-process-templates.md](plan-process-templates.md),
decision 5. Branch: `plan/process-roles`.

## Why

A step is done by a user, a group, whoever starts the process, or someone chosen at the start.
A user or group only exists in some projects and installations, so a process file that names
them only works there; the shipped templates therefore use only *initiator* and
*chosen-at-start*, and ask a lot at every start. A **project role** (*Developers*, *Testers*,
*Budget managers*, …) exists in every project and every installation; who is in it differs per
project. With a role as assignee one definition, file or template works everywhere and still
sends each step to the right people.

## What exists today

- `process_definition_step.assignee_kind` ∈ `USER`, `GROUP`, `INITIATOR`, `CHOSEN_AT_START`.
- Starting a process (`ProcessEngine.start`) fixes the **planned** user or group of every step
  right away, in `process_step.planned_assignee_user_id` / `planned_assignee_group_id`; a step
  gets it when it becomes its turn. Changing the definition afterwards changes no run.
- `project_role` is installation-wide (seeded: Administrators, Developers, Users, Budget managers,
  Testers, Auditors, Process owners); `project_role_actor(project_id, project_role_id, user_id |
  group_id)` says who is in a role in a project.
- `requireAssignable` checks at the start that a planned user or group may be assigned issues in
  the project.

## Proposal

A fifth kind, **`ROLE`**: *a project role*, with the role chosen on the edit page.

**At the start** the role is resolved in the project the process runs in, to the role's members
there that may be assigned issues (users, and groups whose queue can hold issues):

| members of the role in the project | the step goes to |
|---|---|
| exactly one (a user or a group) | that user or group, without asking |
| more than one | the start dialog asks, offering only those members |
| none | the start dialog asks, offering everyone who may be assigned issues in the project, with the note *Nobody is in the role Testers in this project* and a link to *Project settings → People and roles* |

So a role step behaves like *chosen at the start* limited to the role, needs no question when the
answer is obvious, and never blocks a start: an empty role (common in a new project) falls back
to *chosen at the start* (decision 1, changed with decision 3). As today, the result is fixed at the start: someone who joins the role
later does not take over a running step; the initiator can still **Reassign** it. The flow of a
running process shows *Testers: Piet Jansen*.

**Process file:** `assignee: { role: Testers }`, the role by name (case-insensitive), like users
and groups. An import into an installation without that role refuses it, or with the check box
*Ask for missing users and groups at the start* turns it into `chosen-at-start`, as for a missing
group.

**Deleting a role** that a process definition uses is refused, naming the definitions (archived
ones included): otherwise a definition would silently lose who does a step. Running processes are
not affected, as their steps were resolved at the start. Renaming a role changes nothing: steps
refer to it by id; the export writes the new name.

**Shipped templates** switch to roles where a step clearly belongs to one (decision 3), with the
same roles in English and Dutch (role names are installation data and are not translated):

| template | step | now | becomes |
|---|---|---|---|
| Release | Code freeze and release branch | chosen at start | Developers |
| Release | Test the release candidate | chosen at start | Testers |
| Release | Write the release notes | chosen at start | Developers |
| Release | Approve the release | initiator | initiator |
| Release | Deploy to production | chosen at start | Developers |
| Release | Announce the release | chosen at start | chosen at start |
| Change request | Assess the impact | chosen at start | Developers |
| Change request | Approve the change | chosen at start | Process owners |
| Change request | Carry out the change | chosen at start | Developers |
| Change request | Verify the result | initiator | initiator |
| Purchase request | Approve the budget | chosen at start | Budget managers |
| Purchase request | Place the order | chosen at start | chosen at start |
| New employee, Employee leaving | every step | as now | unchanged: IT, HR and facility work fits no standard role |

A role is found by name. When an installation renamed a role (*Developers* → *Ontwikkelaars*),
using the template refuses it, or with the check box turns it into `chosen-at-start`.

## Changes

1. **Migration V108:** `process_definition_step.assignee_role_id` (FK `project_role`, `on delete
   restrict`), a check that it is set exactly for `ROLE`; `assignee_kind` gets `ROLE`. Optional:
   `process_step.planned_role_id`, only for showing *Testers: Piet* in the flow (decision 4).
2. **Server:** `AssigneeKind.ROLE`, `roleId` in `DefinitionStepRequest` / `DefinitionStep`
   (with the role's name); `validate` checks the role exists; `ProcessEngine.start` resolves the
   role (table above) and accepts a chosen member only when it is one of them;
   `GET /api/v1/projects/{key}/process-definitions/{id}/start-options` (or an extension of the
   definition response) gives the members per role step for the start dialog;
   `PermissionSchemeService.deleteRole` refuses a role in use (`project-role.in-process`).
3. **Process files:** `ProcessFiles` reads and writes `{ role: <name> }`; `ProcessTemplateService`
   resolves it, with *missing as chosen-at-start*; the changes compare it as assignee.
4. **Web:** *Who does it → A project role* with a role picker on the edit page; the start dialog
   shows the role steps with only their members (or the single member, greyed out, *from the
   role Testers*); the flow shows the role.
5. **Shipped templates** (table above) in `en/` and `nl/`.
6. **Docs:** user guide (*Describing a process*, *Starting a process*, the file format), the
   domain model, release notes; seed `scripts/seed/process-roles.sh` (TRY with one tester, two
   developers and an empty *Budget managers*; OPS with a group in *Developers*) and
   `docs/checklists/process-roles.md`.

## Tests

- One member (a user; a group) → assigned without asking; several → the start requires a choice
  among them and refuses someone outside the role; none → the start asks among everyone who may
  be assigned, and the start options name the empty role.
- A role member who may not be assigned issues does not count.
- Joining the role after the start changes no running step.
- Export/import round trip with `role`; import into a project with other members works without
  questions; an unknown role is refused, or becomes `chosen-at-start` with the check box.
- Deleting a role used by a definition (also an archived one) is refused; renaming it is shown
  in the next export.
- Every shipped template still passes the import check in both languages; it starts in a fresh
  project (empty roles: asked), and in a project where every role has one member it asks only the
  remaining *chosen-at-start* steps.
- Migration: existing steps keep their kind; `UpgradeFrom1xTest` up to V108.

## Decisions taken (2026-11-27)

1. **Resolving a role:** at the start: one member automatically, several asked among the members.
   An empty role is **asked** among everyone who may be assigned, with a note (changed from
   *refused* together with decision 3, so templates work in a fresh project).
2. **Groups in a role:** the group is offered (its queue), not its members.
3. **Shipped templates:** switched to roles as in the table above (option B); *New employee* and
   *Employee leaving* stay as they are.
4. **Show the role in a running process** (*Testers: Piet Jansen*): yes, with
   `process_step.planned_role_id`.
5. **Add step with a role:** yes, as it stays simple: *Add step* already chooses a kind of
   assignee; with *A project role* the role is resolved at once by the same rule (one member:
   assigned; several: the dialog asks among them; none: the dialog asks among everyone).
6. **Rights of the roles in the templates** (2.0, V109): in the default permission scheme
   *Testers*, *Process owners* and *Budget managers* may be assigned issues and transition them,
   so a step given to such a role goes to its members, who can finish it. Other schemes are left
   as they are. (Only *Assignable user* would give them the step without letting them finish it.)

## As built (2026-11-27)

Built as above, with these details:

- **Start options:** `GET /api/v1/projects/{key}/process-roles/{roleId}/members` (needs *Browse
  project*) gives the members that count; the start dialog and *Add step* ask it per role. The
  definition response gives each step its `role` (`{id, name}`); the process view gives each
  step the `role` it was resolved from (`process_step.planned_role_id`), cleared on reassign.
- **Who counts as a member:** active users in the role who may be assigned issues
  (*Assignable user*), and groups in the role with at least one such member. V109 gives
  *Testers*, *Process owners* and *Budget managers* that permission (and *Transition issues*) in
  the default scheme (decision 6); in other schemes a role whose members may not be assigned
  issues is asked at the start. The members response counts them (`notAssignable`: active
  users and groups in the role that do not count), so the note and the error
  (`process.role-not-assignable-choice`) say "has members who may not be assigned issues"
  instead of "nobody has the role".
- **Errors:** `process.role-choice-required`, `process.role-empty-choice`,
  `process.role-not-member`, `process.add-role-required`, `process-definition.role-required` /
  `role-invalid`, `process-file.role-unknown`, `project-role.in-process`.
- **Tests:** `ProcessRoleIntegrationTest` (12, including a tester who finishes a step and a
  role whose members may not be assigned issues),
  `UpgradeFrom1xTest` up to V109; the shipped
  templates are checked by `ProcessTemplateIntegrationTest` as before.
