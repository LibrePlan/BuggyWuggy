# Time tracking and project budgets

Status: built (release 2.0, branch plan/time-tracking) · Last updated: 2026-11-26 · See also: [plan-release-2.0.md](plan-release-2.0.md), [domain-model.md](domain-model.md), [plan-test-runs.md](plan-test-runs.md), [plan-processes.md](plan-processes.md)

Time spent, entered with every comment, valued at a cost rate per person per project and set against a project budget.

## Goal

- Below every comment editor there is a field **Time spent**. People enter what the work took: `15h`, `13m`, `4d`, `1d 2h 30m`. A day counts as a set number of hours (default 8, so `4d` = 32 hours).
- Holders of the new project permission **Budget manager** set the **budget** of a project and the **cost rate** (an amount per hour) of each person who works on it.
- A project can make time **required**. Then every comment needs a time (`0` is allowed). A person without a cost rate in that project cannot comment until a budget manager has set one.
- Budget managers see, in the right column of an issue, the time spent on it, what it cost, and the project's budget: total, used and remaining.

## Concepts

| Name | What it is |
|---|---|
| **Time entry** | The time of one comment: minutes, the person, the rate that applied at that moment, and the cost that follows from them. |
| **Cost rate** | An amount per hour for one person in one project. Set by budget managers. |
| **Budget** | An amount of money for a project. Optional: a project can track time without one. |
| **Used** | The sum of the cost of all time entries of the project. |
| **Required time** | A project setting: every comment made in the web UI or through the API needs a time. |

**Frozen at booking.** A time entry keeps the rate of the moment it was made. A new rate applies only to new entries, so the used budget never changes afterwards because a rate changed. Editing the time of an existing comment uses the rate that is in the entry.

**Hours are open, money is not.** Everyone who can see a comment sees its time, like "1h 30m". Rates, costs and budgets are only shown to budget managers, in the UI, the API, mails and webhooks.

## Time input

- **Units:** `d` (days), `h` (hours), `m` (minutes). Several parts are allowed in any order, with or without spaces: `1d 2h 30m`, `2h30m`. Decimals are allowed for `d` and `h`: `1.5h`, `0,5d` (a comma works too). A bare number means hours: `2` = 2h. `0` means no time, on purpose.
- **Stored as whole minutes.** Input is rounded to the nearest minute. At most 999 hours per comment, against typing errors.
- **Day length:** an administrator setting, *hours per day* (default 8). It only affects how input is read. Changing it never changes existing entries, because they are stored in minutes.
- **Shown in hours and minutes,** never in days: `32h`, `1h 30m`, `45m`. A day is not always 8 hours to everyone who reads it.
- The UI parses as you type and shows the result next to the field ("= 32h"), or says what is wrong ("Unknown unit 'u'. Use d, h or m."). The server parses the same way (one shared rule set, with tests against the same table of examples).

## Data model (migration V100)

Release 2.0 numbers its migrations from V100, in the order of [plan-release-2.0.md](plan-release-2.0.md); this plan is the first.

- **Project permission `MANAGE_BUDGET`** (shown as *Budget manager*):
  - added to `ProjectPermission` and to the check constraint `permission_grant_permission_ck`;
  - granted by default to the project role *Administrators* in every permission scheme.
- **`project_budget`:** `project_id` (PK, FK project, on delete cascade), `amount numeric(14,2)` (null = no budget), `time_required boolean not null default false`, `updated_by`, `updated_at`.
- **`project_cost_rate`:** `project_id` (FK project, on delete cascade), `user_id` (FK user_account, on delete cascade), `hourly_rate numeric(12,2) not null check (hourly_rate >= 0)`, `updated_by`, `updated_at`. PK `(project_id, user_id)`.
- **`time_entry`:**
  - `id`;
  - `comment_id` (FK comment, unique, on delete cascade);
  - `issue_id` (FK issue, on delete cascade);
  - `project_id` (FK project): the project where the time was spent. It stays the same when the issue moves to another project;
  - `user_id` (FK user_account, on delete set null);
  - `minutes integer not null check (minutes between 0 and 59940)`;
  - `hourly_rate numeric(12,2)` (null = no rate at the moment of booking);
  - `cost numeric(14,2)` (null when there is no rate), computed as `round(minutes × rate / 60, 2)`;
  - `created_at`, `updated_at`.
  - Indexes on `(project_id)` and `(issue_id)`.
- **Settings** in `application_setting`: `time-tracking.currency` (ISO 4217 code, default `EUR`) and `time-tracking.hours-per-day` (default 8, from 1 to 24).

A comment with no time has no `time_entry`. A comment with `0` has an entry with 0 minutes, which records that it was a deliberate choice.

## Rules

**Entering time**
- Every comment editor (new and edit) has the field *Time spent*. It is optional, unless the project requires time.
- **Required time:** when the project has `time_required`, a comment from the web UI or the API without a time is refused (`time.required`). `0` is accepted.
- **Missing rate:** when the project has `time_required` and the author has no cost rate in that project, the comment is refused (`time.cost-rate-missing`). In the UI the editor and the Comment button are disabled. A circled "?" next to them explains: "Your cost rate for this project has not been set yet. Ask a budget manager: Anna, Piet." (the names of the holders of `MANAGE_BUDGET`).
- **Without required time,** a person without a rate can still enter time. The entry gets no rate and no cost, and the budget overview counts it as "hours without a rate".
- **Exempt:** answers that arrive by mail (external reporters, replies by mail), imported comments, and comments made by the system. Time is never required for them, and they never get a time entry.

**Changing and deleting**
- Whoever may edit a comment (`EDIT_OWN_COMMENTS` / `EDIT_ALL_COMMENTS`) may also change its time, and can add a time to an older comment. The entry keeps its frozen rate. A comment that gets a time for the first time takes the rate that applies at that moment.
- With required time, the time of a comment cannot be cleared, only set to `0`.
- Deleting a comment deletes its time entry. The history keeps a record of it (see below).
- Budget managers may change the time of any comment in their project, also without comment edit rights, to correct mistakes.

**Budgets and rates**
- Only budget managers see and change the budget, the rates and the *Required time* setting of a project.
- Changing a rate affects only new time entries (see *Frozen at booking*).
- Turning on *Required time* while people still have no rate is allowed. The settings screen shows how many of the project's members are then blocked, with their names.
- Removing a rate is allowed. With required time, that person is blocked again.

**Moving issues**
- Time entries keep their `project_id`. The time and the cost stay with the budget of the project where the work was done.
- The issue page shows the time of all its entries, from every project. To budget managers of the new project, the costs of entries from another project are shown as "spent in project ABC".
- **Restricted issues** (from [plan-processes.md](plan-processes.md), built later in 2.0): their time and cost count in the totals, but a budget manager who may not see such an issue gets no details of it.

## The right column of an issue

Shown only to holders of `MANAGE_BUDGET` in the issue's project. It is a panel **Time and budget**:

- **This issue:** time spent (e.g. `12h 30m`) and its cost. "Including sub-tasks" is shown as an extra line when the issue has sub-tasks.
- **Project ABC:** budget, used, remaining, with a bar. The bar turns orange from 90 % and red above 100 % ("€ 1.250,00 over budget"). When there is no budget, the panel shows only the used amount.
- **Warnings:** "4h without a cost rate" (entries without a rate), with a link to the rates.
- A link to the Budget tab of the project settings.

Others see no panel. They see the times on the comments themselves.

## Project settings: tab Budget

A new tab **Budget** in Project settings. Holders of `MANAGE_BUDGET` can open Project settings too, also without `ADMINISTER_PROJECT`. They then see only this tab.

- **Budget:** an amount in the system currency, or empty for no budget.
- **Required time:** a switch, with the warning about blocked people described above.
- **Cost rates:** a table of people with their rate.
  - It lists everyone who may comment in the project (`ADD_COMMENT` through roles, groups or direct grants), plus everyone with time entries in it.
  - Each row shows: name, rate (editable), hours booked in the project, and cost.
  - People without a rate come first, marked "no rate". When time is required, they are also marked "blocked".
- **Overview:** total hours, used, remaining, and hours without a rate.

## Administration

- **Admin → Time tracking:**
  - the currency, as a list of ISO codes, used for display only;
  - the hours per day, with the note that this only affects how input is read.
- Changing the currency does not convert any amounts. The screen says so.

## History, notifications, webhooks

- **History:**
  - new history field `time_spent`, with old and new value in minutes and text such as "1h 30m", when a time is added, changed or removed (also when its comment is deleted);
  - the budget and rates are not issue history. Each row keeps who changed it last and when (`updated_by`, `updated_at`); there is no audit log of project settings yet (see *Later*).
- **Mail notifications:** a comment mail shows "Time spent: 1h 30m" below the comment. Costs never appear in mails.
- **Webhooks:**
  - the comment object gets `timeSpentMinutes` (null when none);
  - there is no event `comment.updated`: a change of the time is an `issue.changed` with the history field `time_spent`;
  - rates and costs are never sent.

## REST API

- **Comments:**
  - `POST /api/v1/issues/{key}/comments` takes `timeSpentMinutes` (integer, optional);
  - `PUT /api/v1/issues/{key}/comments/{id}/time` with `{ timeSpentMinutes }` sets, changes or (with `null`) removes the time of a comment, for whoever may edit the comment and for budget managers. Editing the text (`PATCH`) leaves the time alone;
  - the response always has `timeSpentMinutes` (nullable) and `canEditTime`;
  - errors (the `code` of the error body): `422 time.required`, `422 time.cost-rate-missing`, `422 time.cannot-clear`, `400 time.out-of-range`.
  - Parsing text such as "1d 2h" is done by the client. A helper endpoint, `GET /api/v1/time/parse?value=1d+2h`, returns the minutes or the error message. Scripts can use it, so they do not need to know the day length.
- **Budget** (`MANAGE_BUDGET`):
  - `GET /api/v1/projects/{key}/budget` returns amount, currency, time required, minutes booked, used, remaining, and minutes without a rate;
  - `PUT` the same path changes amount and time required.
- **Rates** (`MANAGE_BUDGET`):
  - `GET /api/v1/projects/{key}/cost-rates` returns the table described above;
  - `PUT /api/v1/projects/{key}/cost-rates/{userId}` sets a rate (`{ hourlyRate }`), `DELETE` removes it.
- **Issue time** (`MANAGE_BUDGET`): `GET /api/v1/issues/{key}/time` returns minutes and cost of this issue, the same including sub-tasks, and the project totals for the panel.
- **What the editor needs:** `GET /api/v1/issues/{key}` gets `timeTracking: { required, canComment, blockedReason, budgetManagers }`, so the editor knows whether it is blocked without an extra call.
- **Settings:** `GET/PUT /api/v1/admin/time-tracking` (`ADMINISTER`). The hours per day (and the currency) are also returned by `GET /api/v1/version`, which every client already reads, because the parser in the UI needs them.
- Regenerate the API types (`web/src/api`); the CI drift check guards it.

## Web UI

- **`TimeSpentInput`:** a text field with live parsing ("= 32h") and the error message. It sits below the Markdown editor of a comment, both new and edit. It is required when the project requires time (a red asterisk, and Comment stays disabled until it is filled in).
- **Comment view:** a small clock with "1h 30m" next to the date of the comment, when it has a time.
- **Blocked editor:** disabled, with a "?" explaining who can set the rate; unavailable actions are disabled, never hidden.
- **Right column:** the panel *Time and budget* (`TimeBudgetPanel`), only for budget managers.
- **Project settings:** tab *Budget* (`BudgetSettings`), and access to Project settings for budget managers.
- **Admin:** page *Time tracking*.
- **Formatting:** amounts with `Intl.NumberFormat` in the user's language and the system currency.
- **Help:** a section "Time tracking and budgets" in the user guide (entering time, the units) and in the admin guide (rates, budget, required time, day length). Texts are in `en.json` and `nl.json`.

## Implementation steps

1. **Migration and permission:** V100, `MANAGE_BUDGET` in the enum, the default grant, and the role/permission screens (label *Budget manager*).
2. **Time parser:** `TimeSpent.parse(text, hoursPerDay)` and `format(minutes)` in Java and in TypeScript, with one shared table of examples (`server/src/test/resources/time-spent-cases.json`, also read by the web tests).
3. **Settings:** currency and hours per day (`TimeTrackingSettings`), the admin endpoint and page, and both values in `GET /api/v1/version`.
4. **Budget and rates:** the package `timetracking` (`BudgetService` for budgets, rates and issue time, `BudgetController`), the tab Budget and access to Project settings for budget managers.
5. **Time entries on comments:**
   - `CommentService` creates, changes and deletes the `time_entry` (through `TimeEntryService`) in the same transaction as the comment, with the checks for required time and missing rate, and the history field `time_spent`;
   - mail and import paths write their comments without `CommentService`, so they are exempt without a flag.
6. **Issue response and editor:** `timeTracking` in the issue response, the `TimeSpentInput` in the editor, the blocked state with "?", and the time in the comment view.
7. **Right column:** `GET /issues/{key}/time` and `TimeBudgetPanel`.
8. **Mails and webhooks:** the time in comment mails and `timeSpentMinutes` in the webhook payload.
9. **Docs and help:** features.md, user-guide.md, help texts, and this plan to "built".

## Tests

- **Parser** (Java and TypeScript, the same cases):
  - `15h`, `13m`, `4d` (32h at 8 hours per day, 24h at 6), `1d 2h 30m`, `2h30m`, `1.5h`, `0,5d`, `2`, `0`;
  - errors: `-1h`, `1u`, `h`, `1000h`, empty.
- **Required time:**
  - a comment without time is refused (web/API), with `0` it is accepted;
  - a mail answer and an import are accepted without time.
- **Missing rate:**
  - with required time and no rate, refused with `COST_RATE_MISSING`, and the issue response says `canComment: false` with the names of the budget managers;
  - after a rate is set, accepted.
- **Frozen rate:** book 2h at €50, change the rate to €60, book 1h. Used is €160. Editing the first comment to 3h makes it €210, because it keeps €50.
- **Without a rate** (time not required): the entry has no cost, and the budget shows "2h without a rate".
- **Permissions:**
  - without `MANAGE_BUDGET`, the budget, rates and issue time endpoints give 403 (or 404 for projects you cannot browse);
  - the comment response never contains rates or costs;
  - a budget manager without `ADMINISTER_PROJECT` sees only the Budget tab (the web interface supports it; such a grant needs the permission scheme editor, or SQL, until then).
- **Editing:**
  - the time follows the comment edit rights;
  - a budget manager may correct any time;
  - with required time, the time cannot be cleared.
- **Deleting a comment** removes the entry and leaves a history item `time_spent`.
- **Moving an issue:** entries keep their project, the old project's budget keeps its cost, and the new project's panel says "spent in project ABC".
- **Budget panel:** remaining, over budget (red), 90 % (orange), no budget.
- **Mail and webhook:** the time is in the comment mail and the payload; costs are in neither.
- **Browser:** enter time with live parsing, the blocked editor with "?", the Budget tab, the panel.

## Decisions

Taken on 2026-11-23:

1. **Cost rate per project:** each person has a rate per project, set in Project settings → Budget.
2. **Frozen at booking:** a time entry keeps the rate of its moment. A new rate applies only to new entries.
3. **Hours are visible to everyone** who sees the comment. Rates, costs and budgets only to budget managers.
4. **Right column:** time and cost of the issue, plus the budget of the project. Budgets exist only at project level.
5. **Required time:** the field must be filled in, and `0` is allowed.
6. **Changing time** follows the comment edit rights, and every change is in the history.
7. **Exempt from required time:** mail answers and imports. The API is not exempt.
8. **Currency and hours per day** are system-wide settings (default EUR and 8).

Proposed in this plan (change them if you want otherwise):

9. **Budget manager** is a new project permission, `MANAGE_BUDGET`, granted by default to the role Administrators. It also decides on *Required time*. Until the permission scheme editor ([proposal-permission-schemes.md](proposal-permission-schemes.md)) exists, it can only be given or taken away in the web interface by adding someone to, or removing them from, the role Administrators (decided 2026-11-26).
10. **Time is spent where it was booked:** moving an issue does not move its cost to the other project's budget.
11. **Deleting a comment** deletes its time, with a history item.
12. **Without required time,** people without a rate may book time, which is then shown as "hours without a rate".
13. **Display** is always in hours and minutes, never in days.

## Later

- Time reports: per person, per period, per project, with a CSV export.
- Time without a comment (a separate "log work" action), and a date for when the work was done (now: the comment date).
- Budgets per issue or epic, and estimates (original/remaining estimate).
- Budget alerts by mail at 80 % and 100 %.
- Importing worklogs from the import wizards (Jira worklogs, Redmine time entries, GitLab time tracking).
- An audit log of project settings, including budgets and rates.
- Giving `MANAGE_BUDGET` to other roles, groups or users than the role Administrators: the permission scheme editor ([proposal-permission-schemes.md](proposal-permission-schemes.md)).
- Showing the time per person in the TaskWarrior urgency or on the board cards.
