# Processes: steps done by different people

Status: **built** (release 2.0, BW-78, branch `plan/processes`, migration V104; see *As built* before *Decisions*) · Last updated: 2026-11-26 · See also: [plan-release-2.0.md](plan-release-2.0.md), [plan-test-runs.md](plan-test-runs.md), [domain-model.md](domain-model.md)

Reusable process definitions whose steps become sub-tasks for different people or groups, each step starting when the steps it depends on are done.

## Goal

- Users with the permission **Process creator** describe a process for a project: a set of steps, each done by a user or a group, and which steps wait for which other steps.
- A user starts a process by creating an issue of type **Process** and choosing the process definition. Each step becomes a sub-task of that issue.
- A step becomes someone's turn only when the steps it waits for are done. Until then it does not show up in their lists and they get no mail about it.
- Steps can run in parallel and come together again (branches). The flow is shown as a tree with indents and arrows.
- Steps can be hidden from people who have no business seeing them (high security environments).
- When something goes wrong (a step is rejected, a test fails or a deadline passes), the process **escalates** to the person who started it: clearly shown, and mailed.

## Concepts

| Name | What it is |
|---|---|
| **Process definition** | The template: name, description and its steps. Belongs to one project. Managed by process creators. |
| **Definition step** | One step of a definition: summary, description, who does it, which steps it waits for, optional duration, optional test case, hidden or not. |
| **Process run** | An issue of type *Process*, started from a definition. Its **initiator** is the user who started it. |
| **Step** | A sub-task of the process run, made from a definition step. It has a **state**: *waiting*, *active*, *done*, *skipped* or *escalated*. |
| **Assignee group** | New for every issue: a group whose members may take the issue. See *Assigning to a group*. |

A run copies the definition when it starts, like a test run copies its test case. Editing a definition never changes runs that already exist.

Tests and processes stay separate: each has its own definitions, tables and code. The only connection is that a step can *be* a test run (see *Steps that are tests*). The process asks the tests module whether that run has passed; the tests module knows nothing about processes.

## Assigning to a group

This is a general change to issues, also useful outside processes (for example a support desk). It is built first.

Status: **built** (release 2.0, branch `plan/assignee-groups`, migration V101). See *As built* at the end of this section.

Today an issue has at most one assignee, a user. Every issue gets a second, optional field: the **assignee group**.

| Assignee group | Assignee | Meaning |
|---|---|---|
| — | Jan | As now: Jan does it. |
| Finance | — | **In the queue** of Finance: any member may take it. |
| Finance | Piet | Piet, a member of Finance, has **taken** it. The group stays, so it can go back to the queue. |

- **Take:** a member of the group presses **Take** and becomes the assignee. **Release** puts the issue back in the queue. Both are history entries.
- **Who may take:** members of the group who may be assigned in the project (`ASSIGNABLE_USER`). Others see **Take** disabled with a "?".
- **Setting the group:** holders of `ASSIGN_ISSUE`, like the assignee. Only groups with at least one member who may be assigned in the project can be chosen.
- **My issues** gets a second section, *Waiting in my groups*: the queue issues of all your groups.
- **Mail:** when an issue enters a group's queue, every member gets a mail. Once someone has taken it, only the assignee is mailed, as now.
- **Board:** the swimlanes by assignee get a lane per group queue.
- **Search:** a filter *Assignee group*, and *In my groups' queues*.
- **API and webhooks:** `assigneeGroup` next to `assignee` in issue requests, responses and webhook payloads.
- **Deactivated users and deleted groups:** a deleted group clears the assignee group of its issues (history entry); a member leaving the group keeps an issue they already took.

### As built

- **Column:** `issue.assignee_group_id` (FK `user_group`, `on delete set null`, partial index). History field `assigneegroup` (value: group id, text: group name).
- **Requests:** `assigneeGroupId` on create; `assigneeGroupId` / `clearAssigneeGroup` on update (needs `ASSIGN_ISSUE`). A new issue with a group and no assignee goes into the queue, not to the default assignee.
- **Responses:** `assigneeGroup` (`GroupRef`) on issues, search results and board cards; `queue` on the issue: `canTake`, `takeBlocked` (`NOT_MEMBER`, `NOT_ASSIGNABLE`, `ARCHIVED`) and `canRelease`.
- **Take and Release:** `POST /api/v1/issues/{key}/take` and `/release`. Release is allowed to the assignee and to holders of `ASSIGN_ISSUE`. Errors: `issue.no-group` (409), `issue.take-not-member`, `issue.take-not-assignable`, `issue.release-permission` (403), `issue.group-invalid`, `issue.group-not-assignable` (400).
- **Pickers:** `GET /api/v1/projects/{key}/assignable-groups` (groups with an active, assignable member) and `GET /api/v1/myself/groups` (for the search filter).
- **Search:** `assigneeGroups` in `IssueQuery` with group ids, `mine` and `none`; URL parameter `group`. *Waiting in my groups* is `assigneeGroups=[mine]`, `assignees=[none]`, unresolved. It is shown below the results of My issues and in the **Filters** menu.
- **Board:** in `ASSIGNEE` lanes a queued issue is in the lane `g:<group id>`; dropping a card there sets that group and removes the assignee, dropping it on *Unassigned* removes both.
- **Mail:** while queued, the members of the group are recipients (still only those who may browse the project).
- **Moving:** the group goes along when one of its members may be assigned in the new project, otherwise it is removed (shown in the move preview as `removedAssigneeGroup`).
- **Deleting a group:** one history entry per queued or taken issue, by the administrator who deleted it; the assignee stays.

## Hidden steps

A definition step can be marked **hidden**. Its step in a run is then visible only to:

- the **initiator** of the run;
- the step's **assignee** and the members of its **assignee group** (while the step is waiting: its planned user or group);
- holders of the project permission **View restricted issues** (`VIEW_RESTRICTED_ISSUES`), for example auditors.

Nobody else sees it, even when they may browse the project.

### Restricted issues (general)

Hidden steps are built on a general mechanism, built before processes (see [plan-release-2.0.md](plan-release-2.0.md), step 3):

Status: **built** (release 2.0, branch `plan/issue-visibility`, migration V102). See *As built* after *Speed*.

- An issue can be **restricted** (`issue.restricted`). A restricted issue is visible only to its assignee, the members of its assignee group, the users and groups in its list of **viewers** (`issue_viewer`), and holders of `VIEW_RESTRICTED_ISSUES` in its project.
- A hidden process step is a restricted issue. The process puts the initiator and the planned user or group in its viewers.
- Other uses later (for example a confidential security bug) need no new access rules.

This is the first access check in BuggyWuggy **per issue** instead of per project, so it must hold everywhere. One central SQL fragment, `ISSUE_VISIBLE` (next to the existing `ProjectPermissionService.PROJECT_BROWSABLE`), combines both checks, and every query that returns issues or anything of an issue uses it:

- the issue page and every issue list;
- search, filters and saved filters, including the counts ("37 issues");
- the board;
- links between issues, the parent's sub-task list, and the issue picker;
- history, comments and attachments (including the download of an attachment);
- mail: no notification about a hidden step to anyone outside the list above;
- webhooks: events about a hidden step carry only its key and state, no summary, description or comments;
- the REST API, which uses the same services.

Where a hidden step is part of something the user may see, it keeps its place but shows no content: in the process view it is shown as *Step 3: no access rights*, with only its state. A direct link to a hidden step answers *not found*, the same as for an issue that does not exist, so its existence does not leak either.

**Time and budget.** The time and cost of a restricted issue count in the budget totals of its project and in "including sub-tasks" of its parent, so the budget stays complete. To a budget manager who may not see the issue, it shows no details: no key, summary or comment, only *Step n: no access rights* (or *a restricted issue*) with its time and cost.

### Speed

`ISSUE_VISIBLE` is in every issue query, so it must not make them slower:

- **The common case costs nothing extra:** the fragment starts with `not i.restricted`. Almost all issues are not restricted, so the rest is only evaluated for the few that are.
- **The user's groups are looked up once per request,** and passed to the query as an array parameter (`= any(:groupIds)`), instead of a join on the group membership in every row.
- **The checks on viewers are `exists` subqueries** on indexed columns.
- **Indexes:**
  - `issue (project_id) where restricted`, a partial index: small, because only restricted issues are in it;
  - `issue (assignee_group_id)`;
  - `issue_viewer (issue_id)`, `issue_viewer (user_id)` and `issue_viewer (group_id)`.
- **Measured, not assumed:** a test database with 100,000 issues in 50 projects, 1 % restricted. The test runs `explain analyze` of the issue list, search with count, the board and *My issues* with and without the fragment, and fails when a query with the fragment becomes more than 20 % slower (for the count over all issues: 20 % plus a fixed 6 ms) or stops using its index. The same test runs again with processes.


### As built

- **Rule:** `IssueVisibility.ISSUE_VISIBLE` is `(not i.restricted or i.id in (:visIssueIds) or i.project_id in (:visProjectIds))`. Per request, `IssueVisibility.viewer(user)` looks up the restricted issues the user sees as assignee, member of the assignee group or viewer (one indexed query), and the projects where the user holds `VIEW_RESTRICTED_ISSUES`. An `exists` on `issue_viewer` in every row made PostgreSQL hash the viewers up front and give up the early stop of lists with `limit` (the issue list went from 0.3 to 2 ms); with the list of ids the plans stay the same.
- **Single issues:** `IssueService.access` answers *not found* for a restricted issue the user may not see, so the issue page, comments, history, attachments (also the download), links, watchers, urgency, transitions, Take and Release, moving and the restriction itself all follow.
- **Lists:** search with its count (also *My issues* and saved filters), labels, the board (cards, and the parent and epic of a card), the links of an issue, its sub-tasks (`restriction.hiddenChildren`), its parent (`parent` null, `restriction.parentHidden`), and a parent chosen for a new or changed issue.
- **Mail:** recipients who may not see the issue are left out, also for the mail about a deleted issue. **Webhooks:** for a restricted issue only `id`, `key`, `url`, `status`, `project`, `restricted` and the dates; `changes` only the field names; `comment` only its id.
- **Restricting:** `GET` and `PUT /api/v1/issues/{key}/restriction` (`restricted`, `userIds`, `groupIds`); changing needs `VIEW_RESTRICTED_ISSUES`. History fields `restricted` and `viewers`. On the issue page: the field *Visibility* with a dialog; a lock in lists. Errors: `issue.restrict-permission` (403), `issue.viewer-user-invalid`, `issue.viewer-group-invalid` (400).
- **Moving:** the stub with the old key of a restricted issue is restricted too, with the same assignee, group and viewers.
- **Budget:** the totals include restricted issues; no endpoint lists issues by key or summary, so nothing leaks there.
- **Not hidden:** the history of a visible issue keeps link entries such as *blocks RI-7* that were written before the other issue was restricted (key only, no summary).
- **Speed test:** `IssueVisibilityPerformanceTest` (JUnit tag `performance`, run by `./mvnw verify -Pperformance` and so by `scripts/ci-local.sh`). Measured at the time of building, per request, with 333 visible restricted issues: the lookup 0.7 ms; then the issue list and the board about +1 %, *My issues* +6 %, the count over all 100,000 issues +15 %. The test allows 20 % plus 1 ms. The count over all issues gets 20 % plus 6 ms: the check costs it a fixed ~5 ms, while the count itself takes 15 to 65 ms depending on the machine and the plan Postgres picks, and at 15 ms those 5 ms are over 30 % (measured 2026-11-29).
## Data model

**Restricted issues (migration V102)**
- `issue.restricted boolean not null default false`.
- **`issue_viewer`:** `id`, `issue_id` (FK issue, on delete cascade), `user_id` (FK user_account, on delete cascade, nullable), `group_id` (FK user_group, on delete cascade, nullable). Exactly one of `user_id` and `group_id` is set (check constraint); unique per issue and user or group.
- **Project permission** `VIEW_RESTRICTED_ISSUES` (*View restricted issues*), granted by default to the project role *Administrators*. Auditors who are not project administrators get it through the permission scheme editor ([proposal-permission-schemes.md](proposal-permission-schemes.md)), after 2.0.
- The indexes of *Speed*.

**Assignee groups (migration V101)**
- `issue.assignee_group_id` (FK user_group, on delete set null, nullable), with an index.

**Processes (migration V104)**
- **Issue type `Process`:** icon `process`, hierarchy level 0, added like `V19__feature_issue_type.sql`.
- **Project permission** `MANAGE_PROCESSES` (*Process creator*): added to `ProjectPermission` and to the check constraint `permission_grant_permission_ck`, granted by default to the project role *Administrators* (others: see [proposal-permission-schemes.md](proposal-permission-schemes.md)).
- **`resolution.successful boolean not null default false`**, set to true for *Fixed* and *Done*. Administrators can change it per resolution in Administration → Resolutions. It decides whether a resolution counts as done or as a rejection (see *Done, rejected, escalated*).

**Definitions**
- **`process_definition`:** `id`, `project_id` (FK, on delete cascade), `name`, `description` (Markdown), `auto_resolve boolean default false`, `archived boolean`, `created_by`, `created_at`, `updated_at`. Unique `(project_id, lower(name))`.
- **`process_definition_step`:** `id`, `definition_id` (FK, on delete cascade), `position`, `summary`, `description` (Markdown), `assignee_kind`, `assignee_user_id`, `assignee_group_id`, `hidden boolean`, `duration` (optional), `test_case_id` (FK test_case, optional).
  - `assignee_kind` is one of `USER` (a fixed user), `GROUP` (a group queue), `INITIATOR` (whoever starts the process) and `CHOSEN_AT_START` (the start dialog asks for a user or group).
- **`process_definition_dependency`:** `(step_id, depends_on_step_id)`, both FK `process_definition_step`, on delete cascade.

**Runs**
- **`process_run`:** `issue_id` (PK, FK issue, on delete cascade), `definition_id` (FK, on delete set null), `definition_name` (copy), `initiator_id` (FK user_account), `auto_resolve` (copy), `state` (`RUNNING`, `ESCALATED`, `COMPLETED`, `STOPPED`), `completed_at`.
- **`process_step`:** `issue_id` (PK, FK issue: the sub-task, on delete cascade), `run_issue_id` (FK process_run, on delete cascade), `definition_step_id` (on delete set null), `position`, `planned_assignee_user_id`, `planned_assignee_group_id`, `hidden`, `duration`, `test_case_id`, `state`, `activated_at`, `due_at`, `done_at`, `escalation` (`REJECTED`, `TEST_FAILED`, `OVERDUE`; null when not escalated), `escalated_at`.
- **`process_step_dependency`:** `(step_issue_id, depends_on_issue_id)`, both FK `process_step`.

States and escalation reasons are text with a check constraint, mapped to Java enums, as elsewhere.

The dependencies live in these tables, not as *Blocks* links between issues. A link can be removed by anyone who may edit links, which would break the process. The step page shows *Waiting for: …* from the process tables instead.

## Rules

### Process definitions
- Everyone who may browse the project can see its definitions; only `MANAGE_PROCESSES` holders can create, edit, copy, archive or delete them.
- A definition with runs cannot be deleted, only archived (Delete disabled with a "?"). Archived definitions cannot be started; existing runs continue.
- A new step waits for the previous step by default, so a simple list stays simple. The creator can choose other steps, several or none (parallel steps).
- Checks before saving: at least one step; at least one step that waits for nothing; **no loops** (A waits for B waits for A, also through other steps); a `USER` or `GROUP` step has its user or group, and that user or group may be assigned in the project.
- A step with a test case needs the tests feature; only test cases that are not archived can be chosen.

### Starting a run
- In the create dialog, the type *Process* adds a required field **Process**. When the definition has `CHOSEN_AT_START` steps, the dialog asks for their user or group.
- The type *Process* is disabled with a "?" when the project has no definitions.
- In one transaction, the server creates the process issue (reporter and initiator: the user), one sub-task per step, the run and its steps.
- Steps that wait for nothing **activate** right away. All other steps are **waiting**.

### Waiting and activation
- A **waiting** step has its planned assignee or group stored on the step, but not yet on the issue. So it does not appear in anyone's *My issues*, group queue, board or mail.
- The board and the issue lists leave waiting steps out by default; search can show them with the filter *Process step state*.
- A waiting step's workflow buttons are disabled, with a "?" that names the steps it waits for. The server refuses the transition too. Comments are allowed. This applies **only to process steps**: *is blocked by* links elsewhere in BuggyWuggy keep working as now.
- A step **activates** as soon as every step it waits for is *done* or *skipped*:
  - the planned user or group is set as assignee or assignee group (history entry *by the process*);
  - `activated_at` is set, and `due_at` when the step has a duration;
  - the assignee, or every member of the group, gets the mail *It's your turn: <step> in <process>*.

### Done, rejected, escalated
- An ordinary step is **done** when its issue enters a status of category *Done* with a **successful** resolution (`resolution.successful`; by default *Done* and *Fixed*).
- Any other resolution (by default *Won't Fix*, *Duplicate*, *Cannot Reproduce*) is a **rejection**. The step becomes *escalated* with reason `REJECTED`.
- A **deadline** that passes (`due_at`) escalates the step with reason `OVERDUE`. The step stays with its assignee, who can continue, and is escalated only once.
- An escalation:
  - sets the run to `ESCALATED`;
  - shows a **red banner** on the process and on the step, with the reason;
  - colours the step red in the process view;
  - mails the initiator *Process escalated: <step> — <reason>* (or the project administrators, when the initiator is deactivated).

### The initiator
Only the initiator can change a running process:
- **Reopen** an escalated step (back to active; the issue is reopened);
- **Reassign** a step (user or group, also while it is waiting);
- **Skip** a step: it counts as done for the steps that wait for it (history entry with a reason);
- **Change a deadline**;
- **Add a step**, with the steps it waits for (no loops);
- **Stop** the process: open steps are closed with resolution *Won't Fix*, and the run becomes `STOPPED`.

When none of the steps are escalated any more, the run is `RUNNING` again.

**When the initiator is deactivated,** the project administrators (`ADMINISTER_PROJECT`) take over the initiator's role for that run: they can use the actions above, and they get the escalation mails. The process view shows *Initiator deactivated — handled by the project administrators*.

### Completion
- The run is `COMPLETED` when every step is *done* or *skipped*.
- With `auto_resolve`, the process issue then goes through a transition to a Done status with resolution *Done*. This happens when such a transition exists and the user whose action completed the run may transition the issue. Otherwise the run is only marked complete.
- Activation and completion run in the same transaction as the change that causes them, with a row lock on the run. Two steps finishing at the same moment then still activate a shared next step exactly once.

### Steps that are tests
- A definition step can have a **test case**. Its sub-task in a run gets a test run of that test case: the steps of the test appear on the step's issue.
- The step is **done** when its test run completes with outcome `PASSED`. The step's Sub-task is then always resolved with resolution *Done*, also when the test case has no auto-resolve, so the step's state and its issue never disagree. A run that completes as `FAILED` escalates the step with reason `TEST_FAILED`.
- The process uses one call of the tests module: "create a test run on this issue" and "the outcome of this issue's run". It knows nothing else about tests.

### Other actions
- Process runs and their steps cannot be moved to another project, and their issue type cannot be changed (disabled with a "?").
- Deleting the process issue deletes its steps, as for every parent with sub-tasks.

## Deadlines

- A duration is optional per step: a number of hours or days in **calendar time**, counted from activation. Weekends and holidays count too.
- A scheduled job checks for overdue steps every minute. Several BuggyWuggy instances can share one database, so the job claims rows with `for update skip locked`, and every overdue step escalates once.

## History, notifications, webhooks

- History on the steps: activation, assignment by the process, Take and Release, skip, reassign, escalation.
- History on the process issue: start, each step done, escalations, the initiator's actions, completion or stop.
- New mail templates (editable like the others in Administration → E-mail):
  - *It's your turn*;
  - *Process escalated*;
  - *Process completed*.
- Webhooks:
  - `issue.updated` for the changes;
  - new events `process.step_activated`, `process.escalated`, `process.completed`.

  Hidden steps carry only key and state.

## The process view

- On the process issue, a panel **Process** shows the flow as a tree:
  - every step indented by its depth (the longest chain of steps it waits for);
  - arrows from the steps it waits for;
  - parallel steps at the same depth.
- Each step shows its state colour, assignee or group (planned while waiting, visible to everyone who may see the step), due date, and escalation in red. Hidden steps the user may not see are shown as *Step n: no access rights*, with only the state.
- At the top of every step issue: *Part of process <name> — view the flow*, which opens the same view with this step highlighted.
- The initiator sees the actions (reopen, reassign, skip, deadline, add step, stop) in the view. For others they are disabled with a "?".

## REST API

The API follows the existing conventions and is added to `web/src/api/schema.d.ts`. Everything goes through `ISSUE_VISIBLE`.

- `GET/POST /api/v1/projects/{key}/process-definitions`, `GET/PUT/DELETE …/{id}`, `POST …/{id}/archive` and `/unarchive` (changes need `MANAGE_PROCESSES`).
- `POST /api/v1/issues` gets optional `processDefinitionId` and `processAssignees` (for `CHOSEN_AT_START` steps).
- `GET /api/v1/issues/{key}/process` returns the flow of the run, with hidden steps reduced to position and state.
- `POST /api/v1/issues/{key}/process/steps/{stepKey}/reopen`, `/reassign`, `/skip`, `/deadline`, and `POST /api/v1/issues/{key}/process/steps` to add a step, plus `POST /api/v1/issues/{key}/process/stop` (initiator only).
- `POST /api/v1/issues/{key}/take` and `/release` (assignee groups, for every issue).

## Web UI

- **Project page → tab Processes:** the definitions, with the number of steps and running runs. **New process**, Edit, Copy, Archive and Delete, disabled with a "?" for users without *Process creator*.
- **Definition editor:**
  - name, description, *Resolve the process automatically when it completes*;
  - the steps, each with:
    - summary and description;
    - who does it: user, group, the initiator, or chosen at start;
    - *waits for*, a multi-select, defaulting to the previous step;
    - *hidden*;
    - duration;
    - test case.
  - a live preview of the flow as a tree.
- **Create issue dialog:** the field Process, and the assignees for steps chosen at start.
- **Issue page:** the Process panel on the process issue, and the *Part of process* link and the waiting or escalation banner on a step.
- **Take / Release** on every issue with an assignee group. *Waiting in my groups* in *My issues*.

## Implementation steps

This plan is built in three plan branches (see [plan-release-2.0.md](plan-release-2.0.md)): steps 1 and 2 each on their own, before tests; steps 3 to 8 after tests.

1. **Assignee groups** (`plan/assignee-groups`, V101), for all issues: column, Take and Release, *My issues*, board, search, mail, API and webhooks. Useful on its own.
2. **Restricted issues** (`plan/issue-visibility`, V102): `issue.restricted`, `issue_viewer`, `VIEW_RESTRICTED_ISSUES`, the `ISSUE_VISIBLE` fragment in every query that returns issues, and the indexes. Tests that check every list and endpoint against a restricted issue, and the speed test (see *Speed*). This is the security groundwork, done before any step can be hidden.
3. **Migration V104 and definitions** (`plan/processes`): issue type, permission, `resolution.successful` with its admin screen, tables, the definitions API with loop detection.
4. **Run engine:** start, activation, done and rejection, escalation, initiator actions, completion and auto-resolve, the deadline job. Hidden steps as restricted issues with their viewers.
5. **Web, definitions:** the Processes tab and the editor with the flow preview.
6. **Web, runs:** the create dialog, the process view, the step banners, the initiator's actions.
7. **Test steps:** the link to the tests module, which is built by then.
8. **Docs:**
   - user guide: *Processes* and *Assigning to a group*;
   - installation guide: the new permissions and mail templates;
   - `docs/domain-model.md`: the new tables and the per-issue visibility.

## Tests

- **Assignee groups:**
  - Take only by members who may be assigned;
  - Release back to the queue;
  - mail to all members while in the queue, only the assignee after Take;
  - deleting a group clears it on its issues.
- **Visibility:** a hidden step is absent for an outsider from:
  - every list, search result and count;
  - the board, links, the issue picker and sub-task lists;
  - history, comments and attachment downloads;
  - mail and webhooks;
  - the API.

  A direct link gives *not found*. The initiator, the assignee, the group members, the viewers and `VIEW_RESTRICTED_ISSUES` holders see it.
- **Speed:** with 100,000 issues, 1 % restricted, the issue list, search with count, the board and *My issues* are at most 20 % slower with `ISSUE_VISIBLE` than without (search with count: 20 % plus a fixed 6 ms), and use their indexes.
- **Budget:** a restricted step's time and cost count in the project totals; a budget manager who may not see it gets no key, summary or comment of it.
- **Resolutions:** a resolution switched to *not successful* makes a step with that resolution a rejection; a passed test resolves its step with *Done*.
- **Definitions:** a loop is refused, also through three steps; a definition without a starting step is refused; an archived definition cannot be started.
- **Activation:**
  - a linear process activates one step at a time;
  - two parallel steps activate together;
  - a step that waits for both activates only after the second is done, and exactly once when both finish at the same moment.
- **Waiting:** a waiting step is not in *My issues* or a group queue, and its transitions are refused.
- **Rejection and test failure:**
  - *Won't Fix* escalates the step;
  - a failed test escalates it;
  - in both cases the initiator is mailed once and the red banner is shown.
- **Deadlines:** an overdue step escalates exactly once, also with two instances running the job.
- **Initiator:** only the initiator can reopen, reassign, skip, add, change a deadline or stop. A skipped step lets the next ones activate.
- **Completion:** with auto-resolve the process issue is resolved; without it, it is only completed.
- **Snapshot:** editing a definition does not change running processes.

## As built

- **Package** `org.buggywuggy.process`: `ProcessDefinitionService` (definitions, checks, loop detection with Kahn's algorithm), `ProcessEngine` (start, activation, done and rejection, escalation, the initiator's actions, completion, the process view), `ProcessDeadlines` (the job), `ProcessRuns` (what the issue module uses: the rules for new issues, type and parent changes and transitions, and `IssueResponse.process`), `ProcessController`, and the enums `AssigneeKind`, `StepState`, `RunState`, `Escalation`.
- **The type Process** is recognised by its icon `process`. A step's sub-task gets the first sub-task type; it is created without assignee and without a *created* mail. `POST /api/v1/issues` with `processDefinitionId` goes through `ProcessEngine.create`, which creates the issue as usual and then the run, in one transaction.
- **Coupling without cycles:** `IssueWorkflowService` publishes `IssueTransitioned` after every transition and `TestRunService` publishes `TestRunCompleted` (Spring events, in the same transaction); the engine listens. The tests module does not know processes. BuggyWuggy's own transitions (`transitionBySystem`) take the first transition of the workflow to a status of the wanted category, without permission checks.
- **Waiting steps:** search leaves them out unless `processStepStates` is given (URL parameter `stepState`), and so do the board, *My issues* and the queues (they have no assignee yet). Transitions of a waiting step, of a done or skipped step, of a rejected step and of a step of a finished process are refused: `process.step-waiting`, `process.step-finished`, `process.step-rejected` (409). Comments are allowed.
- **Done and rejected:** the listener locks the run (`select … for update of r`) before it reads the step, so two steps finishing together activate a shared next step once (`ProcessIntegrationTest` runs this in parallel). A step resolved with a resolution that is not successful escalates as `REJECTED`; when a test run fails it escalates as `TEST_FAILED`; when it passes, the step is resolved with *Done*.
- **Deadlines:** `durationHours` per step (the editor offers days or hours), `due_at` from activation. The job (`buggywuggy.processes.deadline-interval`, default 60 s) claims steps with `for update skip locked` and escalates each once (`escalated_at`). A later deadline ends an overdue escalation.
- **The initiator's actions** lock the run too. *Skip* closes the step's issue with *Won't Fix* after marking it skipped, so it is no rejection. *Stop* marks the open steps skipped and closes them and the process issue with *Won't Fix*. *Add step* puts the step at the end; it can only wait for existing steps, so it cannot make a loop. When the initiator is deactivated, holders of `ADMINISTER_PROJECT` may act and get the escalation mails.
- **History** field `process` (value: the new state, text: what happened), on the step and on the process issue; entries of the process itself have no author and show as *The process*. Activation writes the assignee change without the usual *assigned* mail: the step's own mail is *Your turn*.
- **Mail:** templates `process-your-turn`, `process-escalated` and `process-completed` (en, nl), with the keywords `process.name`, `process.key`, `process.url` and `process.reason` (in the recipient's language). They are sent right away, not bundled, also when the recipient caused them. **Webhooks:** `process.step_activated`, `process.escalated` and `process.completed`, with `process` (`key`, `name`, `state`, `escalation`; without the name for a hidden step).
- **Endpoints** as in *REST API*; the process view is also available through a step's key. **Errors:** `process-definition.permission` (403), `process-definition.name-taken` and `process-definition.has-runs` (409), `process-definition.no-steps`, `.no-start`, `.loop`, `.dependency-invalid`, `.user-required`, `.user-not-assignable`, `.group-required`, `.group-not-assignable`, `.test-case-invalid`, `issue.process-required`, `issue.process-not-allowed`, `issue.process-invalid`, `issue.type-change-process`, `issue.parent-change-process`, `process.assignee-required` (400), `process.manage-permission` (403), `process.finished`, `process.step-not-escalated`, `process.reopen-impossible` (409).
- **Resolutions:** `PUT /api/v1/admin/resolutions/{id}` with `successful`; `ResolutionResponse.successful`. Web: **Administration → Resolutions**.
- **Web:** tab **Processes** with the editor and its live flow (`ProcessFlow`: indent by depth, an arrow for steps that wait); the create dialog with **Process** and the steps chosen at the start; the panel **Process** with the initiator's actions; on a step the banner *Part of the process … — view the flow* (waiting, escalated, deadline) and the workflow buttons disabled with a **?**; the search filter *Process step state*.
- **Not built:** a run cannot be moved, which the existing move rules already ensure (a sub-task, or an issue with sub-tasks), so there is no separate move blocker.

## Decisions

Taken on 2026-11-20:

1. **Branches:** steps can wait for several steps and run in parallel. The flow is shown as a tree with indents and arrows.
2. **Hidden steps,** per step. Visible only to the initiator, the assignee, the members of the assignee group, and holders of `VIEW_RESTRICTED_ISSUES`. Elsewhere shown as *no access rights*. Every step issue links to the process view.
3. **Assignee group plus Take and Release,** as a general feature for all issues.
4. **Waiting steps** cannot be worked on. A step that waits for nothing may be started right away. This applies only within processes.
5. **Rejection** (and a failed test) is an escalation to the initiator, shown prominently and mailed.
6. **Auto-resolve** is a setting of the process definition (and of the test case, in the tests plan).
7. **Only the initiator** changes a running process.
8. **Process creator** is its own project permission, `MANAGE_PROCESSES`.
9. **Tests and processes stay separate.** A step can be a test run; it is done when that test **passed**.
10. **Deadlines and durations** are optional. An overdue step escalates to the initiator.
11. **Rejection:** every resolution that is not *successful* counts as a rejection (see decision 17).
12. **Deactivated initiator:** the project administrators take over the initiator's role and escalation mails for that run.
13. **Durations** are counted in calendar time.
14. **Planned assignees** of waiting steps are visible to everyone who may see the step.
15. **Test steps** are test runs on a Sub-task; the tests plan allows this as its one exception to "a test run is an issue of type Test".

Taken on 2026-11-26:

16. **A passed test resolves its step** with resolution *Done*, also when the test case has no auto-resolve.
17. **`resolution.successful`** decides between done and rejection, instead of the fixed names *Done* and *Fixed* (which are successful by default).
18. **Hidden steps are restricted issues,** a general mechanism with `issue_viewer` and the permission `VIEW_RESTRICTED_ISSUES` (instead of `VIEW_PROCESS_STEPS`). It is built before processes.
19. **Restricted issues count in budget totals,** without details for people who may not see them.
20. **Speed:** `ISSUE_VISIBLE` gets the indexes of *Speed*, and a test with 100,000 issues guards it.
