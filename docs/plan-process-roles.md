# Plan: a project role as who does a process step

Status: proposal (2026-11-27). Follows [plan-process-templates.md](plan-process-templates.md),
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
| none | the start is refused: *Nobody is in the role Testers in this project*, with a link to *Project settings → People and roles* |

So a role step behaves like *chosen at the start* limited to the role, and needs no question when
the answer is obvious. As today, the result is fixed at the start: someone who joins the role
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

**Shipped templates** switch to roles where the step clearly belongs to one (decision 3), in
English and Dutch:

| template | step | role |
|---|---|---|
| Release | test | Testers |
| Release | approve | Process owners |
| Release | deploy | Developers |
| Change request | assess impact, carry out | Developers |
| Change request | approve | Process owners |
| Purchase request | budget approval | Budget managers |
| New employee, Employee leaving | accounts, laptop, revoke | Administrators |

The steps of the initiator stay *initiator*; steps for a role that is often empty in a fresh
project stay *chosen-at-start*.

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
  among them and refuses someone outside the role; none → refused with the role's name.
- A role member who may not be assigned issues does not count.
- Joining the role after the start changes no running step.
- Export/import round trip with `role`; import into a project with other members works without
  questions; an unknown role is refused, or becomes `chosen-at-start` with the check box.
- Deleting a role used by a definition (also an archived one) is refused; renaming it is shown
  in the next export.
- Every shipped template still passes the import check in both languages and starts in a
  project where every role has one member without asking anything.
- Migration: existing steps keep their kind; `UpgradeFrom1xTest` up to V108.

## Decisions to take

1. **Resolving a role:** at the start as above (one member automatic, several asked, none
   refused)? Alternative: always ask, like *chosen at the start*, only limited to the role.
   Recommended: as above.
2. **Members of groups:** when the role contains a group, offer the **group** (its queue), not
   its individual members. Recommended: the group, as elsewhere.
3. **Shipped templates:** switch to roles as in the table? Recommended: yes.
4. **Show the role in a running process** (*Testers: Piet Jansen*), which needs
   `process_step.planned_role_id`? Recommended: yes, it explains why Piet got the step.
5. **Add step** to a running process (initiator): also offer a role there? Recommended: no, it
   picks a person or group directly, as now.

## Decisions taken (2026-11-27)

1. **Resolving a role:** at the start as proposed: one member automatically, several asked among
   the members, none refused.
2. **Groups in a role:** the group is offered (its queue), not its members.
3. *Open: shipped templates; see below.*
4. **Show the role in a running process** (*Testers: Piet Jansen*): yes, with
   `process_step.planned_role_id`.
5. **Add step with a role:** yes, as it stays simple: *Add step* already chooses a kind of
   assignee; with *A project role* the role is resolved at once by the same rule (one member:
   assigned; several: the dialog asks among them; none: refused).
