# Plan: example projects for a new installation

Status: done (2026-12-03), released in 3.3.0. Branch: `plan/example-data`. Ideas and the story:
[initial-demo-data.md](initial-demo-data.md) (Dutch).

## Why

A new installation is empty: a new administrator sees no issue, no test run and no process,
and has to imagine what BuggyWuggy does. Three small example projects tell one story instead:
a customer mails that the confirmation of the contact form does not arrive; the team reproduces
it with a test, and the result holds up the release of a version. A process project adds the
onboarding of an employee (with the rejected purchase of their laptop) and a finished website
update. The processes show steps side by side, roles as assignee, a rejection with reopen, an
escalation and a skipped step (follow-up, 2026-12-03: the first version was only straight lines).

## Decisions (2026-12-03)

1. **When:** a checkbox *Add example projects* on the setup page, on by default. Under
   **Administration → Import** an administrator can add them later (when they are not there)
   and remove them again (projects, their issues, and the example people).
2. **Language:** the language of the setup page (the interface language, sent as
   `Accept-Language`). Example texts exist in all eight interface languages (en, nl
   written by hand, de, fr, es, it, pt, uk translated from English on 2026-12-03); another language
   uses English until a translation is added.
3. **Dates:** the story is spread over the last two weeks: the customer mailed ten days ago,
   the test failed a week ago, the website update was finished last week.
4. **Keys:** `EX` (Example project), `TEST` (Example with tests), `PROC` (Example with
   processes).
5. **Demo mode** also adds them at start-up, next to the `DEMO` project, when they are not
   there.

## Design

- **Through the real services.** `ExampleData` creates everything with the services a user
  would use (`ProjectService`, `IssueService`, `IssueWorkflowService`, `CommentService`,
  `IssueLinkService`, `TestCaseService`, `TestRunService`, `ProcessTemplateService`,
  `ProcessEngine`), acting as the example people. So history, states and the process engine
  behave as in real use, also after later schema changes.
- **One file per language:** `server/src/main/resources/example-data/<language>/examples.yaml`:
  the people, the projects and a *story*: a list of actions in time order (`mail`, `issue`,
  `comment`, `reply`, `transition`, `link`, `test-case`, `test-run`, `result`, `process`,
  `start`, `step`), each with `at: -10d 09:15` (days before today, time of day). A
  translation has the same actions and keys; only texts differ (`TranslationsTest`).
- **The customer's mails** go through `InboundMailService` (a mailbox `example`), so `EX-1`
  is an issue made from a mail with Sam as reporter, and Sam's answers are threaded comments;
  the support answers are external comments that get a Message-ID but are never sent.
- **Time:** the application's `Clock` bean can be set per thread (`TimeTravel`); the story
  sets it before each action. Columns that the database fills with `now()` are set to the
  action's time afterwards (every timestamp at or after the start of the transaction is one
  the action just wrote).
- **No mail, no webhooks:** the rows that the story wrote to `outbox_event` are marked
  processed and its `mail_outbox` and `webhook_delivery` rows removed, in the same
  transaction.
- **The example people** are regular accounts without a password (`example.org` addresses),
  so they cannot log in until an administrator gives them one; they get project roles in the
  example projects. The administrator who sets up is project lead of the three projects.
- **Bookkeeping:** table `example_data (kind, ref_id)` records the projects and people made,
  for *Remove*. Removing deletes the projects (with their issues) and the people who have
  nothing left elsewhere; others are deactivated.
- **A process step uses a test case of its own project**, so `PROC` has its own copy of the
  retest *Confirmation mail after the fix*, used by the step *Check installation and customer
  dialogue on demo*.

## API and UI

- `POST /api/v1/setup/admin`: `examples` (default true).
- `GET /api/v1/admin/examples` (present, which projects), `POST` (add), `DELETE` (remove).
- Setup page: checkbox. Administration → Import: a card *Example projects* with *Add* or
  *Remove* (disabled with a hint when the keys are taken by other projects).

## Tests

- `ExampleDataIntegrationTest`: setup with examples: projects, issue states, threaded mail
  comments, test run outcome, process step states, dates in the past, no pending outbox event,
  mail or webhook delivery; remove; add again; setup without examples; Dutch texts.
- `TranslationsTest`: every `example-data/<language>/examples.yaml` has the same structure as
  English.
- Try: `scripts/seed/example-data.sh` (none needed beyond setup), checklist
  `docs/checklists/example-data.md`.

## Processes: what they show

- **Steps side by side:** every process forks and joins (`after` with two steps).
- **Roles:** *Testers* (only Tess) and *Budget managers* (only Lotte) in the example projects, so
  a role step needs no question at the start.
- **Rejection:** a step resolved with an unsuccessful resolution (*Won't Fix*) escalates; the
  release's acceptance is reopened by the initiator (story action `reopen`), the purchase stays
  escalated.
- **Skipped:** the website update skips the flyer (story action `skip`).
- **Deadlines** only on steps that are done or whose deadline lies in the future when the
  examples are added: an overdue step escalates through the scheduler, with mail. The laptop
  step's deadline passes a few days after the examples are added; from then on it is overdue.

## Budgets and time

- Lotte, the only *Budget manager*, sets the budgets and cost rates (story actions `budget` and
  `rate`); `time: 1h30m` on a `comment` or `step` books time.
- EX: budget 2,500, time optional, rates for the people who work there. TEST: budget 1,200 with
  *time required*, rates only for Tess, Daan and the administrator, so the budget page lists the
  other example people as blocked. PROC: no budget and no rates; the steps book time without
  cost.

## Custom statuses (2026-12-06)

- EX shows the custom statuses of [plan-board-statuses.md](plan-board-statuses.md): the story
  action `board` (by the administrator, before Robin's task) adds a column *Review* before *Done*
  with two statuses of EX's own, `in-review` and `ready-for-testing` (refs; their names and the
  column name are texts). `transition` takes such a ref as `to`, besides a category.
- Robin's draft text for the confirmation e-mail goes to *In review*; Daan's fix goes to *Ready
  for testing* with his comment "ready for the retest", and stays there: the retest has not
  happened yet. The description of EX says so.
- The story is one transaction: after `board` the persistence context is flushed and cleared,
  because the project got its own workflow scheme in SQL.
- Removing the examples deletes the projects, and with them the custom statuses and EX's own
  workflow scheme (`ExampleDataIntegrationTest`).
