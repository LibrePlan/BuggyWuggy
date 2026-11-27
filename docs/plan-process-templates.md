# Process templates: export and import as YAML

Status: plan, decisions open · Last updated: 2026-11-27 · See also: [plan-processes.md](plan-processes.md), [user-guide.md](user-guide.md) (*Processes*)

A process definition can be **exported** as a YAML file and **imported** again: into the same definition with changes (edited by hand, kept in git, reviewed by colleagues), as a new definition in another project, or on another installation. The file describes the shape of the process only. It holds no record ids, dates or other data that only means something in one database, so it can be read, edited and compared by people.

## What exists today

- A definition (`process_definition`) belongs to one project and has a name that is unique in that project (case-insensitive), a description, *auto-resolve* and *archived*.
- Its steps (`process_definition_step`) have a position, summary, description, an assignee (`USER` with a user id, `GROUP` with a group id, `INITIATOR` or `CHOSEN_AT_START`), *hidden*, an optional duration in hours (at most 24 × 366) and an optional test case (id). A definition has 1 to 100 steps.
- Dependencies (`process_definition_dependency`) link step to step; the REST API expresses them as `waitsFor`: the **positions** of the steps in the same request.
- **Changing a definition replaces all its steps** (`ProcessDefinitionService.update`: delete, then insert). Steps have no identity that survives a change.
- **Running processes do not depend on the definition.** Starting a process copies every step into `process_step`; `process_step.definition_step_id` is written but never read, and becomes null when the definition step goes. A change to a definition never changes a process that already runs.
- Changing definitions needs the project permission *Manage processes*.

So an import that replaces a definition is exactly what the edit page already does. The only work is to turn readable names into ids, and to give the dependencies a form that does not break when a step is added.

## The file

```yaml
format: buggywuggy-process
version: 1
name: New employee
description: |
  Everything that must be arranged before the first working day.
autoResolve: true
steps:
  - key: account
    summary: Create the accounts
    assignee: { group: Support }
    duration: 8h
  - key: laptop
    summary: Prepare the laptop
    assignee: { user: piet }
    duration: 2d
  - key: intro
    summary: Introduction meeting
    assignee: chosen-at-start
    after: [account, laptop]
  - key: check
    summary: Check the access
    description: Log in with the new account and open every system on the list.
    assignee: initiator
    test: Login of a new employee
    hidden: true
    after: [intro]
```

| field | meaning | replaces |
|---|---|---|
| `format`, `version` | always `buggywuggy-process` and `1`; an import refuses anything else | — |
| `name`, `description`, `autoResolve` | as on the edit page; `name` is used for a new definition only (below) | — |
| `steps[].key` | a short name of the step, **only meaningful inside the file**: lower case letters, digits and `-`, unique in the file. Optional: without one, the key is made from the summary (`create-the-accounts`) | the step id |
| `steps[].after` | the keys of the steps this step waits for | `waitsFor` (positions) |
| `assignee` | `{ user: <username> }`, `{ group: <group name> }`, `initiator` or `chosen-at-start` | `userId`, `groupId` |
| `test` | the name of a test case of the project | `testCaseId` |
| `duration` | `<n>h` or `<n>d`; a day is 24 hours here (a duration is calendar time, not working time) | `durationHours` |
| `hidden` | `true` for a hidden step; default `false` | — |

The order of `steps` is the order of the steps on the page. Usernames, group names and test case names are unique (test cases per project), so each resolves to exactly one record or to none.

Not in the file: ids, `created_by`, dates, `archived`, the project, and anything about running processes.

## Export

- **Process definitions → (a definition) → Export** downloads `<name>.process.yaml`.
- `GET /api/v1/projects/{key}/process-definitions/{id}/export` (`application/yaml`); needs *Browse project* and *Manage processes*, as reading the definition for editing does now.
- Every step gets its `key`: the summary turned into a key, with `-2`, `-3` for duplicates. A key once in a file is kept when that file is imported and exported again only as far as the summary stays the same; the database stores no keys (decision 2).
- Every field is written, defaults included, so a diff between two exports shows every change.

## Import

As with a backup restore: the file is checked and the effect shown first; nothing changes until the user confirms.

1. **Choose the target.** On the page of a definition: **Import → Replace this definition**. On the list of definitions: **Import → New definition**. The target is never taken from the file, so a file cannot overwrite the wrong definition, and one file can be used in several projects.
2. **Upload or paste** the YAML. `POST /api/v1/projects/{key}/process-definitions/import/check` with `{yaml, targetId?}` returns the result of the checks and the changes; it changes nothing.
3. **The checks** (every problem with the line of the file where possible):
   - YAML that can be read, `format` and `version`, no unknown fields (a typo such as `afer` must not be ignored silently);
   - 1 to 100 steps, summary present, the length limits of the edit page, durations within the limit;
   - keys unique and well-formed, every key in `after` exists, no step waits for itself, no cycle;
   - every user, group and test case exists; a user or group may be assigned issues in this project (the same check as the edit page);
   - for a new definition: the name is free in the project.
4. **The changes**, compared with the target definition: steps added, removed and changed (field by field), matched by key; for that comparison the current steps get their keys as an export would. A step whose summary changed shows as removed and added; that is only how it is shown, the result is the same. Also shown: how many processes run on this definition (they are not changed).
5. **Confirm.** `POST …/process-definitions/import` (new) or `PUT …/process-definitions/{id}/import` (replace) with the same YAML: the checks run again, then the existing create or update runs, in one transaction. The definition's history (who changed it, when) records the import.

**References that do not exist**, typical when a file comes from another installation: by default the import is refused, with the list. A check box **Ask for missing users and groups at the start** turns those steps into `chosen-at-start` instead, and lists them; a missing test case is then left out of its step (decision 3).

## Security and limits

- Only users with *Manage processes* in the target project export or import; *Browse project* is needed to see the names of users, groups and test cases in an export, which the edit page shows already.
- The YAML is read with Jackson's YAML module into fixed records only: no YAML tags (no objects of arbitrary classes), no anchors and aliases (no "billion laughs"), at most 1 MB, a limited depth, and only the fields above.
- The text fields are Markdown as on the edit page and are shown the same way; an import cannot add HTML that the edit page would not accept.

## Later: assign to a project role

A file with `user: piet` only works in projects where piet works. A new assignee kind **`role`** (`assignee: { role: Developers }`) would make one file work in every project: the step goes to the members of that project role in the project the process runs in. This changes the process engine (when the step is assigned) and needs a migration (`assignee_role_id`), so it is a plan of its own, after this one. Options for how a role step is assigned (decision 5):
- like `chosen-at-start`, but the start dialog only offers the members of the role;
- automatically: one user in the role → that user; one group → that group; otherwise asked at the start.

Also later, using the same file format: a library of templates for the whole installation (*Administration → Process templates*), and templates shipped with BuggyWuggy (*New employee*, *Release*, *Change request*).

## REST API

- `GET /api/v1/projects/{key}/process-definitions/{id}/export` → `application/yaml`.
- `POST /api/v1/projects/{key}/process-definitions/import/check` with `{yaml, targetId (optional), missingAsChosenAtStart}` → `{valid, problems: [{line, code, message}], changes: {added, removed, changed}, runningProcesses, resolvedAsChosenAtStart}`.
- `POST /api/v1/projects/{key}/process-definitions/import` with `{yaml, missingAsChosenAtStart}` → the new definition (201).
- `PUT /api/v1/projects/{key}/process-definitions/{id}/import` with the same body → the replaced definition.

The YAML goes in a JSON field, so the web can send a pasted text and an uploaded file the same way, and the CSRF and error handling stay as they are.

## Web UI

- Definition page: **Export** and **Import…** next to *Edit*. List of definitions: **Import…** next to *New definition*.
- The import dialog: a file field and a text area; **Check**; the problems (with line numbers) or the changes (green added, red removed, changed fields side by side) and the number of running processes that stay as they are; the check box for missing references; **Import**.
- Disabled, with a "?" explaining why, for users without *Manage processes* and in archived projects (as *Edit* is now).

## Implementation steps

1. `jackson-dataformat-yaml` (Jackson 3, managed by Spring Boot) in `server/pom.xml`; a `ProcessYaml` that reads with the limits above into records (`ProcessFile`, `ProcessFileStep`, `Assignee`) and writes them.
2. `ProcessTemplateService`: export (definition → file, keys from summaries), check (file → `DefinitionRequest` with ids and positions, plus problems with lines), changes (compare by key), import (check, then the existing `create` or `update`).
3. Controller endpoints; `scripts/ci/check-api-types.sh`.
4. Web: the buttons and the import dialog; texts in `en.json`.
5. Documentation: user guide (*Processes → Export and import*, with the file format), release notes.
6. Seed `scripts/seed/process-templates.sh` (two projects, a definition with dependencies, a hidden step and a test case; a group and users that exist in only one project); checklist `docs/checklists/process-templates.md`.

## Tests

- Export then import into the same definition: no changes shown, and the definition is equal afterwards (steps, assignees, dependencies, durations, tests, hidden).
- A step added at the top of the file: the dependencies of the other steps stay right (the reason for keys).
- Keys left out: made from the summaries; duplicate summaries get `-2`.
- Import as new definition in another project with the same users and groups; refused when the name is taken.
- Problems with their line: unknown field, unknown key in `after`, a cycle, a step waiting for itself, duplicate key, too many steps, duration too long, unknown user, group and test case, a user who may not be assigned in this project, wrong `format` or `version`.
- Missing references with the check box: those steps become `chosen-at-start`, missing tests are left out, and the result lists them.
- Running processes keep their steps after a replacing import.
- YAML with a tag (`!!java…`), with aliases, deeper than the limit or larger than 1 MB is refused without trying to build it.
- 403 without *Manage processes*; 409 in an archived project.

## Decisions to take

1. **Format:** YAML as above (readable, comments possible in a file kept elsewhere), or JSON (no extra library, fewer surprises in parsing)? *Proposal: YAML; the export writes plain YAML that is also easy to read back.*
2. **Store step keys in the database?** Without: keys come from the summary on every export, so renaming a step shows as removed + added in the comparison, and the key in an edited file may differ from the next export. With (`process_definition_step.key`, unique per definition, also editable on the edit page): stable keys and a better comparison, at the cost of a migration and one more field on the edit page. *Proposal: store them; a migration of one column, with keys made from the summaries for existing steps.*
3. **Missing users, groups and test cases:** always refuse, or offer the check box that turns them into `chosen-at-start`? *Proposal: refuse by default, with the check box.*
4. **Durations:** `h` and `d` with a day of 24 hours, or hours only as now? *Proposal: `h` and `d`, written by the export as `d` when it is a whole number of days.*
5. **Project role as assignee:** part of this plan, or a plan of its own after it (and which way of assigning)? *Proposal: a plan of its own.*
6. **Plan branch:** `plan/process-templates`.
