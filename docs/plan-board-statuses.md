# Plan: custom statuses per project (GitHub PR #1)

Status: built (2026-12-06) on `plan/board-statuses`, not merged yet.
Branch: `plan/board-statuses`.

## Why

A team wants stages of its own on the board, such as *In review* or *Ready for testing*,
without changing the workflow of every other project. Richard Klein Leugemors built this in
[GitHub PR #1](https://github.com/LibrePlan/BuggyWuggy/pull/1) (one commit, based on 3.1.0)
and reworked it after the review of 2026-11-28.

## What it does

- **Project settings → Board** has **Add status**. A custom status belongs to that project only
  and is always *in progress* (not done). It is placed in a column like any other status.
- The first custom status gives the project **its own copy of the shared workflow scheme**
  (`workflow_scheme.project_id`, `workflow.project_id`). Other projects keep the shared one.
- **Transitions:** a custom status can be reached from every status that is not done, and has
  the same destinations as the other statuses. A done issue is reopened first.
- **Removing** a custom status that issues still use asks for a replacement: an unfinished
  status in a column of the board. The issues move to it, with a history entry; no mail or
  webhook (an administrator's action).
- **Search:** `GET /api/v1/issues/search/statuses` gives the shared statuses plus the custom
  statuses of the projects the user may browse; the filter shows them as *In review (SHOP)*.
  `GET /api/v1/statuses` stays the list of shared statuses.
- **Moving an issue** in a custom status to another project gives it the starting status of the
  target's workflow; the move dialog says so.
- The default board cannot get custom statuses, and a project with custom statuses cannot go
  back to the default board until they are removed.

## Integration (2026-12-06)

The commit of PR #1 was cherry-picked onto `plan/board-statuses` from main 3.9.0 (author kept);
our commit on top:

1. Migration `V110__board_statuses.sql` → `V209__board_statuses.sql`. The review had asked for
   `V110` when main was at V2xx already; to run it late, the PR set
   `spring.flyway.out-of-order: true` and sorted versions numerically in
   `DatabaseSchema.flywayVersion`. Both are global (all future migrations, the restore check)
   and are not needed with the next number, so both are taken out again.
2. `UpgradeFrom1xTest` lists 209; the backup round trip now includes a project with a custom
   status (its own workflow scheme points back to the project: restore drops the foreign keys
   first, so the cycle is no problem).
3. Seed `scripts/seed/board-statuses.sh`, checklist `docs/checklists/board-statuses.md`.
4. The example project EX shows two custom statuses (column *Review*); see
   [plan-example-data.md](plan-example-data.md#custom-statuses-2026-12-06).
5. Version 3.10.0 (database change).

Found in a check of the other places (2026-12-06), fixed on this branch:

- A status filter with a status that is gone (a saved filter after the status was removed) or
  that the user cannot see (a shared filter): the filter showed no chip but still filtered. It now
  shows a chip *Unknown status* that can be removed (`FilterBar.tsx`).
- Renaming a custom status changes no issue, so an AI server kept the old name in its index. The
  rename now puts its issues in the change feed (`integration_change`); no mail or webhook.

Decisions of the user (2026-12-06): no mail or webhooks when a removed status moves issues;
custom statuses are always *in progress* for now.

## Later

- A custom status in the category *done* (with a resolution).
- Choosing per custom status which statuses lead to it.
- Workflow schemes shared by several projects (now one per project).
