# Process templates: export and import as YAML

Status: done (2026-11-27), merged into main (466a415, 2.0.23) · Last updated: 2026-11-27 · See also: [plan-processes.md](plan-processes.md), [user-guide.md](user-guide.md) (*Processes*)

A process definition can be **exported** as a YAML file and **imported** again: into the same definition with changes (edited by hand, kept in git, reviewed by colleagues), as a new definition in another project, or on another installation. The file describes the shape of the process only. It holds no record ids, dates or other data that only means something in one database, so it can be read, edited and compared by people.

The same file format feeds a **library of process templates** for the whole installation. BuggyWuggy ships a set of example processes in English and Dutch, available right after the first installation, in the language of the user; administrators add templates of their own. A project starts a new definition from a template with one click.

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
| `steps[].key` | a short name of the step: lower case letters, digits and `-`, at most 50 characters, unique in the definition. Stored with the step (decision 2) and shown on the edit page; it is not an id: two definitions, or two installations, may use the same keys. Optional in a file: without one, the key is made from the summary (`create-the-accounts`) | the step id |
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
- Every step is written with its stored `key`, so export → edit → import → export keeps the keys, also when a summary changes.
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
4. **The changes**, compared with the target definition: steps added, removed and changed (field by field), matched by their stored key, so a step whose summary changed shows as changed. Also shown: how many processes run on this definition (they are not changed).
5. **Confirm.** `POST …/process-definitions/import` (new) or `PUT …/process-definitions/{id}/import` (replace) with the same YAML: the checks run again, then the existing create or update runs, in one transaction. The definition's history (who changed it, when) records the import.

**References that do not exist**, typical when a file comes from another installation: by default the import is refused, with the list. A check box **Ask for missing users and groups at the start** turns those steps into `chosen-at-start` instead, and lists them; a missing test case is then left out of its step (decision 3).

## Security and limits

- Only users with *Manage processes* in the target project export or import; *Browse project* is needed to see the names of users, groups and test cases in an export, which the edit page shows already.
- The YAML is read with Jackson's YAML module into fixed records only: no YAML tags (no objects of arbitrary classes), no anchors and aliases (no "billion laughs"), at most 1 MB, a limited depth, and only the fields above.
- The text fields are Markdown as on the edit page and are shown the same way; an import cannot add HTML that the edit page would not accept.

## Later: assign to a project role

A file with `user: piet` only works in projects where piet works. A new assignee kind **`role`** (`assignee: { role: Developers }`) would make one file work in every project: the step goes to the members of that project role in the project the process runs in. This changes the process engine (when the step is assigned) and needs a migration (`assignee_role_id`), so it is a plan of its own, after this one (decision 5). Options for how a role step is assigned, to decide in that plan:
- like `chosen-at-start`, but the start dialog only offers the members of the role;
- automatically: one user in the role → that user; one group → that group; otherwise asked at the start.

With that plan the shipped templates can use roles instead of `chosen-at-start`.

## The library of process templates

**Shipped templates.** Files in the jar, `server/src/main/resources/process-templates/<language>/<key>.process.yaml`, as the mail templates are in `mail-templates/<language>/`. They are read from the jar every time and never copied into the database, so:
- they are there right after the first installation, before anyone has set anything up;
- a new version of BuggyWuggy brings new and improved examples to existing installations as well;
- they cannot be changed in place; a copy can (below).

Each template exists in English and Dutch with the same file name (`new-employee.process.yaml` in `en/` and `nl/`). The library shows a shipped template in the **language of the user** (profile, otherwise the default language of the installation, otherwise English); a template that is missing in that language is shown in English.

Shipped templates use only `initiator` and `chosen-at-start` as assignee: a new installation has no users, groups or test cases they could name. The first set (decision 7):

| key | English | Dutch | steps (summary) |
|---|---|---|---|
| `new-employee` | New employee | Nieuwe medewerker | accounts, workplace and laptop in parallel; introduction; access check (hidden, by the initiator) |
| `employee-leaving` | Employee leaving | Medewerker uit dienst | hand over work; collect equipment and revoke accounts in parallel; final check |
| `release` | Release | Release | freeze; test and release notes in parallel; approval; deploy; announce |
| `change-request` | Change request | Wijzigingsverzoek | assess impact; approve; carry out; verify; close |
| `purchase-request` | Purchase request | Inkoopaanvraag | quote; budget approval; order; receive and check |

**Own templates.** Stored in the database, installation-wide:
- `process_template`: `id`, `name`, `language` (FK `language`, the language the template is written in), `description`, `content` (the YAML, checked like an import before it is stored), `created_by`, `created_at`, `updated_by`, `updated_at`; unique `(lower(name), language)`.
- **Administration → Process templates** (*Administer BuggyWuggy*): the list of shipped and own templates, with filters for language; **New** (paste or upload YAML), **Edit** (the YAML in an editor with the same check and line numbers as the import), **Delete**, **Copy** (of a shipped template, into an own template that can be changed), **Hide** (a shipped template the installation does not want to offer; stored in `application_setting` `process-templates.hidden`).
- On the page of a definition: **Save as template** (*Manage processes* in that project and *Administer BuggyWuggy*): the export, stored as own template in the language of the user.
- An own template may name users, groups and test cases; using it in a project resolves them as an import does, with the same check box for missing ones.

**Using a template.** On the list of definitions, **New definition** offers **Empty** or **From template**: the library in the user's language, each template with its description and steps; choosing one opens the import dialog with that YAML and *New definition* as target. After the import the definition stands on its own: changing the template later does not change it.

**REST API of the library**
- `GET /api/v1/process-templates?language=` → shipped (not hidden) and own templates: `{id, source: SHIPPED|OWN, key or id, name, language, description, steps}`; needs a login and *Manage processes* in at least one project, or *Administer BuggyWuggy*.
- `GET /api/v1/process-templates/{source}/{id}/content` → the YAML.
- `POST/PUT/DELETE /api/v1/admin/process-templates[/{id}]`, `POST /api/v1/admin/process-templates/shipped/{key}/hide` and `/show`.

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

1. Migration: `process_definition_step.key` (made from the summaries for existing steps, `-2` for duplicates; then not null, unique per definition) and `process_template`. The edit page shows and edits the key (filled in from the summary while typing, until changed by hand); `DefinitionStepRequest` gets `key`, and `waitsFor` stays as it is.
2. `jackson-dataformat-yaml` (Jackson 3, managed by Spring Boot) in `server/pom.xml`; a `ProcessYaml` that reads with the limits above into records (`ProcessFile`, `ProcessFileStep`, `Assignee`) and writes them.
3. `ProcessTemplateService`: export (definition → file, keys from summaries), check (file → `DefinitionRequest` with ids and positions, plus problems with lines), changes (compare by key), import (check, then the existing `create` or `update`).
4. The library: `ProcessTemplateLibrary` (shipped files from the classpath, own templates from the database, hidden ones), the shipped YAML files in `en/` and `nl/`.
5. Controller endpoints; `scripts/ci/check-api-types.sh`.
6. Web: export, import dialog, *New definition → From template*, *Save as template*, *Administration → Process templates*; texts in `en.json`.
7. Documentation: user guide (*Processes → Export and import*, *Process templates*, with the file format), installation guide (*Administration → Process templates*), domain model, release notes.
8. Seed `scripts/seed/process-templates.sh` (two projects, a definition with dependencies, a hidden step and a test case; a group and users that exist in only one project; an own template; one shipped template hidden); checklist `docs/checklists/process-templates.md`.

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
- Stored keys: a changed summary shows as a changed step, not removed + added; the migration makes unique keys for existing steps with equal summaries.
- Every shipped template passes the import check in every language, `en/` and `nl/` have the same files, and each pair has the same keys, assignees and dependencies (only the texts differ).
- The library shows shipped templates in the user's language, in English when missing there, and not when hidden; own templates with their language.
- From template → new definition in a project of a fresh installation (no users or groups): works without the check box.
- Own templates: a YAML with a problem is not stored; only administrators change the library; *Save as template* stores the export.

## Decisions taken (2026-11-27)

1. **Format:** YAML as above.
2. **Step keys are stored** (`process_definition_step.key`, unique per definition, shown and editable on the edit page); a migration makes keys for existing steps from their summaries.
3. **Missing users, groups and test cases:** refused by default; a check box turns those steps into `chosen-at-start` and leaves missing test cases out.
4. **Durations:** `h` and `d`, a day of 24 hours; the export writes `d` for a whole number of days.
5. **Project role as assignee:** a plan of its own, after this one.
6. **Library:** templates for the whole installation; shipped examples in English and Dutch, read from the jar and shown in the user's language, so they are there right after the first installation and new versions bring new examples; administrators add, copy and hide templates.
7. **The first shipped templates:** *New employee*, *Employee leaving*, *Release*, *Change request*, *Purchase request* (above), to be reviewed when written.
8. **Plan branch:** `plan/process-templates`.

## As built (2026-11-27)

Built as above, with these differences:

- **Web UI.** A definition opens in a dialog, not on a page of its own, so **Export as YAML**,
  **Import over this…** and **Save as template** are in the **⋯** menu of each definition;
  **From template…** and **Import…** are buttons next to **New process**. The step key is a
  field next to the summary; empty, the server makes it from the summary (shown as placeholder).
- **The export** always writes `format`, `version`, `name`, `autoResolve` and per step `key`,
  `summary`, `assignee`, `hidden` and `after`; `description`, `duration` and `test` only when
  set, to keep files short. An export → import still shows no changes.
- **Replacing import** keeps the target's name; the file's name is only used for a new
  definition. It records no history entry of its own: the definition's `updated_at` changes, as
  with an edit.
- **Library endpoints:** `GET /api/v1/process-templates` (admins also see hidden shipped ones,
  with `hidden: true`), `GET /api/v1/process-templates/shipped/{id}?language=` and
  `GET /api/v1/process-templates/own/{id}` for the YAML, and
  `POST /api/v1/admin/process-templates/from-definition` for *Save as template*. The DTOs are
  called `Process…` (`ProcessImportCheckResponse`, `ProcessTemplateResponse`, …), as the mail
  templates already have a `TemplateResponse`.
- **`process_template.language`** has no foreign key to `language`: a template stays when a mail
  language is deleted; the language is checked with a pattern.
- **Migration V107** drops accented letters when it makes keys of existing steps (SQL has no
  `unaccent` without an extension); new keys made by the server and the web transliterate them
  (`Één` → `een`).
- **Tests:** `ProcessTemplateIntegrationTest`, `StepKeyMigrationTest` (a database at V106 with
  equal summaries, migrated), `UpgradeFrom1xTest` (now up to V107), web `stepKeys.test.ts`.
