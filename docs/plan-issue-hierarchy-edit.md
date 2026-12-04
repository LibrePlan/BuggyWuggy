# Plan: changing an issue's type and parent

Status: built (2026-12-04) on the branch; to be tried with the checklist.
Branch: `plan/issue-hierarchy-edit`.

## Why

An issue that should have been a sub-task, or should have been in an epic, is easily created
at the top level. Today that can only be fixed on the board (an issue to another epic lane)
or through the REST API. The web interface cannot change an issue's type or its parent, and
cannot make an issue a sub-task of another one.

## What exists today

- **Server:** `PATCH /api/v1/issues/{key}` takes `issueTypeId`, `parent` and `clearParent`, and
  changes type and parent together (`IssueService.changeTypeAndParent`), with these rules:
  - an epic has no parent; a story, feature, task or bug has no parent or an epic; a sub-task
    always has a story, feature, task or bug as parent; parent and child are in the same
    project, and an issue is not its own parent (`validateParent`);
  - the level of the type (epic, standard, sub-task) cannot change while the issue has
    children;
  - test runs and processes keep their type, no other issue becomes one, and a step of a
    process stays a sub-task of its process;
  - the new type's workflow must contain the issue's current status.

  Both changes go into the history (`Fields.ISSUE_TYPE`, `Fields.PARENT`) and the mails.
- **Web:** the issue page shows the type read-only and the parent as a breadcrumb.
  **Edit** (`EditIssueModal`) has neither. The board moves a standard issue to another epic
  lane (`BoardMoveService`); sub-tasks follow their parent.
- **Create:** *Create sub-task* on a standard issue and *Add issue to epic* on an epic set the
  parent. **Create issue** at the top of a project has no epic field.

## Decisions

1. **One dialog for type and parent.** **Type or parent** on the issue page (a button next to
   **Move**, and a pencil at **Type** in the side panel; the **⋯** menu exists only with
   *Delete issues*, so not there), because the two often change together: a
   task becomes a sub-task only with a parent, a sub-task becomes a task only without one or
   with an epic. The dialog has the type, and below it the field that fits the chosen type:
   **Epic** (with *No epic*) for a story, feature, task or bug, **Parent issue** for a
   sub-task, nothing for an epic.
2. **The server says what is allowed.** A new `GET /api/v1/issues/{key}/hierarchy` gives
   per issue type whether it may be chosen and, if not, why (the messages above), and whether
   the parent may change. It uses the same checks as `changeTypeAndParent`, moved into one
   place, so the dialog and the update cannot disagree. A type that is not allowed stays in
   the list, disabled, with the reason on a circled **?** (as everywhere: disabled, not
   hidden). Only the workflow check also stays in the update itself (it is in the list too).
3. **The parent field only offers what fits:** issues of the right level in the same project
   that the user can see, through the issue search (`IssuePicker` gets a project and a list
   of issue types). A key typed by hand is still checked by the server.
4. **From the epic:** *Add existing issue* next to *Add issue to epic*: pick a story,
   feature, task or bug of the project that is not yet in this epic (or is in another one; the
   dialog says so). Not for sub-tasks from a standard issue: that changes the other issue's
   type, which belongs in its own dialog.
5. **When creating:** **Create issue** gets an optional **Epic** field for a story, feature,
   task or bug, so the mistake this plan is about is less likely in the first place.
6. **The board:** a card gets a small tree icon that opens the same dialog (the card has no
   menu; the icon stops the pointer event, so it does not start a drag). Dragging
   between epic lanes stays as it is.
7. **Permissions:** the dialog needs *Edit issues* on the issue, as **Edit** does. Without it
   the button is disabled with the reason. Putting an issue in an epic needs no permission on
   the epic beyond seeing it (as today on the board).
8. **No database change**, so no new minor version for the migration rule; the version hook
   counts on the branch as usual.

## Design

- **Server:** in `IssueService`: `hierarchy(user, key)` →
  `HierarchyOptions(List<TypeOption> types, boolean parentChangeable, @ApiNullable String
  parentReason)` with `TypeOption(IssueTypeRef type, boolean allowed, @ApiNullable String
  reason)`. The checks are `typeChangeProblem` and `parentChangeProblem`, which return the
  `ApiException` that `changeTypeAndParent` throws; the options give its localized text.
  Endpoint in `IssueController`, *Browse* to read; `allowed` is false for every type without
  *Edit issues* (or in an archived project), with that as the reason.
- **Web:** `components/ChangeHierarchyModal.tsx` (type select with disabled options and
  `HelpHint`, epic or parent `IssuePicker`, a line with the effect: *EX-12 becomes a sub-task
  of EX-3*), used by `IssuePage` and `BoardPage`; `lib/issueTypes.ts` gets `parentLevel(type)`.
  `CreateIssueModal` gets the epic field; `IssuePage` gets *Add existing issue* on epics
  (`components/AddToEpicModal.tsx`).
- **Texts:** web keys in all eight locale files (the test requires them); server messages
  stay English and Dutch, as now.
- **Help:** *Sub-tasks and epics* in `docs/user-guide.md` gets a part *Changing the type or
  parent*; the translations then show as outdated until `translate.py --outdated` has run
  (outside this plan).

## Tests

- `IssueHierarchyIntegrationTest`: the options for an epic with issues, a standard issue with
  sub-tasks, a sub-task, a test run, a process step and a user without *Edit issues*; every
  type marked allowed can really be chosen and every one marked not allowed is refused by
  `PATCH` with the same reason; task → sub-task with a parent, sub-task → task without one,
  issue into and out of an epic, all in the history.
- Existing `IssueServiceTest`/hierarchy tests keep passing unchanged (same messages).
- Web: `lib/issueTypes.test.ts` for `parentLevel`; the modal's request for each case.
- `locales.test.ts` and `TranslationsTest` for the new texts.

## Trying it

`scripts/try-branch.sh` with `scripts/seed/issue-hierarchy-edit.sh`, in project TRY: two
epics with a story each, a task *Fix the login page of the portal* at the top level that
belongs in an epic, a story with two sub-tasks, a stray task that should be a sub-task, a test
run and a process with a step (their types cannot change); *anna* and *piet* may edit, *jan*
not. Checklist:
`docs/checklists/issue-hierarchy-edit.md`.

## Open points

- Moving an issue with its sub-tasks into another project stays with **Move** (unchanged:
  epics, sub-tasks and parents cannot be moved).
- A bulk change (several issues into one epic at once) is not part of this plan.
