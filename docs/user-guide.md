# BuggyWuggy User Guide

BuggyWuggy is an issue tracker: a place where a team records, discusses and follows up bugs,
tasks and other work. If you have used Jira, most of it will feel familiar.

> BuggyWuggy is in early development. This guide describes what works today. Features that
> are not there yet are listed at the end.

## Contents

1. [Concepts](#concepts)
2. [Logging in and out](#logging-in-and-out)
3. [Finding your way around](#finding-your-way-around)
4. [Projects](#projects)
5. [Creating an issue](#creating-an-issue)
6. [The issue page](#the-issue-page)
7. [Working on an issue](#working-on-an-issue)
8. [Sub-tasks and epics](#sub-tasks-and-epics)
9. [Comments](#comments)
10. [Time tracking](#time-tracking)
11. [Formatting text with Markdown](#formatting-text-with-markdown)
12. [Attachments](#attachments)
13. [Linking issues](#linking-issues)
14. [Watching issues](#watching-issues)
15. [Restricted issues](#restricted-issues)
16. [Tests](#tests)
17. [Processes](#processes)
18. [Searching for issues](#searching-for-issues)
19. [The board](#the-board)
20. [Saved filters](#saved-filters)
21. [Exporting and printing](#exporting-and-printing)
22. [Your profile](#your-profile)
23. [E-mail notifications](#e-mail-notifications)
24. [Project settings](#project-settings)
25. [Permissions: why can't I…?](#permissions-why-cant-i)
26. [Sending feedback to the developers](#sending-feedback-to-the-developers)
27. [Not available yet](#not-available-yet)

## Concepts

| Term | Meaning |
|---|---|
| **Project** | A collection of issues, for example one product or team. Every project has a short **key**, such as `BUG`. |
| **Issue** | One piece of work: a bug, a task, a story… Each issue has a **key** made of the project key and a number, for example `BUG-12`. |
| **Issue type** | The kind of issue: **Epic**, **Story**, **Feature** (a new capability or an improvement), **Task**, **Bug** or **Sub-task**. |
| **Status** | Where the issue is in its life: **Open**, **In Progress**, **Reopened**, **Resolved** or **Closed**. |
| **Resolution** | *Why* an issue is done: **Fixed**, **Won't Fix**, **Duplicate**, **Cannot Reproduce** or **Done**. An issue without a resolution is *unresolved*. |
| **Priority** | How important the issue is: **Highest**, **High**, **Medium** (the default), **Low**, **Lowest**. |
| **Assignee** | The person who works on the issue. |
| **Reporter** | The person who reported the issue (normally whoever created it). |
| **Watcher** | Someone who follows an issue. |
| **Project role** | A role such as *Developers* or *Budget managers*. The roles are the same in every project, but who has a role is set per project. |
| **Permission scheme** | Says per permission which roles (or groups, users…) hold it. A scheme belongs to a **project**, not to a person: every project uses one scheme, and several projects can share it. |
| **Labels, components, versions** | Optional ways to group issues. Labels are free words; components (parts of the product) and versions are defined per project by its administrators. |

## Logging in and out

Open BuggyWuggy in your browser and log in with the username and password your administrator
gave you. If you try to open a page while not logged in, you are taken to that page right
after logging in.

To log out, click your name in the top-right corner and choose **Log out**. A login stays
valid for a number of hours of inactivity (8 by default); after that you are asked to log
in again.

After several failed login attempts, logging in is blocked for a while. Wait 15 minutes or
ask your administrator to reset your password.

### Two-factor login

Your administrator can make BuggyWuggy ask for a second factor: after your password, a 6-digit
code from an authenticator app on your phone, such as Aegis, FreeOTP, Google Authenticator or
Microsoft Authenticator.

The first time, BuggyWuggy shows a wizard:

1. **Scan**: scan the QR code with the app. If you cannot, type the key below it into the app.
2. **Verify**: enter the code the app now shows for BuggyWuggy.
3. **Recovery codes**: save the 10 recovery codes (**Copy** or **Download**) somewhere safe,
   not on your phone. Each one logs you in once when you do not have your phone. They are
   shown only this once.

After that, every login asks for the current code from the app. Instead of it you can enter a
recovery code; BuggyWuggy then tells you how many you have left. Lost your phone or used up
your recovery codes? Ask your administrator to reset your two-factor login: you then go
through the wizard again at the next login.

## Finding your way around

The bar at the top of every page contains:

- **BuggyWuggy** (the logo): back to the start page.
- **Projects**: all projects you can see.
- **Issues**: the search page, opened with the issues assigned to you that are not yet resolved.
- **The search box**: type an issue key such as `BUG-12` and press Enter to open that issue
  straight away. Type anything else to search for it.
- **Administration**: only for BuggyWuggy administrators; see the
  [Installation Guide](installation.md#administration).
- **Help**: this user guide, the administrator guide (for administrators), the license of
  BuggyWuggy (the GNU AGPL) and **About BuggyWuggy**: the version, where to get the source
  code, and whether this installation supports the project, and
  [**Send feedback**](#sending-feedback-to-the-developers) and
  [**Support and training**](#support-and-training). Each opens in a new tab. The
  search field at the top (press **/** to jump to it) lists the sections that
  contain all the words you type and marks every occurrence in the text; **Enter**
  and **Shift+Enter** go to the next and previous one.
- **Your name**: the menu with **Profile** and **Log out**.

Every issue and every search has its own address (URL). You can bookmark it or send it to
a colleague.

## Projects

**Projects** lists the projects you have access to. Use the search field to find a project by
name or key, and click a project to open it. **Board**, on the right of each project, opens its
[board](#the-board).

A project page shows the project's name, key, lead and description, and its issues with the
most recently updated first. From here you can:

- **Create issue**: create a new issue in this project.
- **Board**: open the project's [board](#the-board).
- **Search issues**: open the search page for this project, showing its unresolved issues.
- **Project settings**: only for project administrators; see [Project settings](#project-settings).

### Creating a project

If you are allowed to create projects (by default only administrators), the **Projects** page
has a **Create project** button. Enter:

- **Name**: for example *Customer Portal*.
- **Key**: 2–10 characters; a letter first, then letters, digits or `_`. BuggyWuggy suggests a
  key from the name (*Customer Portal* → `CP`), which you can change. The key becomes part
  of every issue key, so keep it short.
- **Description** (optional).

You become the project lead.

## Creating an issue

Choose **Create issue** on a project page. Fill in:

| Field | |
|---|---|
| **Type** | Required. Task is preselected. |
| **Epic** | For a story, feature, task or bug: the epic it belongs to. Optional; it can also be set later ([Changing the type or parent](#changing-the-type-or-parent)). |
| **Summary** | Required. One line that says what the issue is about. |
| **Description** | Details: steps to reproduce, expected and actual behaviour, background. |
| **Priority** | Medium unless you choose otherwise. |
| **Assignee** | Only shown if you may assign issues. Leave empty to leave the issue unassigned. |
| **Labels** | Free words without spaces. Press Enter, space or comma after each label. |
| **Components**, **Fix versions** | Only shown when the project has them. |
| **Due date** | Optional. |

Choose **Create**. The new issue opens, with status **Open**. You and the reporter
automatically watch it.

## The issue page

An issue page shows:

- **Breadcrumbs** at the top: project, the parent issue (for sub-tasks and issues in an epic),
  and the issue key.
- The **summary** as the title.
- **Action buttons**: Edit, workflow steps such as *Start Progress*, Watch, Move, and more.
  Most buttons are only shown when you may use them. **Move** is always shown; when it cannot
  be used it is greyed out, and the **?** next to it says why.
- **Description**.
- **Sub-tasks** or **Issues in this epic**, if there are any.
- **Attachments**.
- **Linked issues**.
- **External links**, such as the pull requests that referred to an imported issue.
- **Comments** and **History** tabs.
- On the right, the **details**: status and resolution, type, priority, assignee, reporter,
  labels, components, versions, due date, the TaskWarrior *urgency* (click it to see how it is
  calculated, see [TaskWarrior urgency](taskwarrior.md)), and when the issue was created, last updated and
  resolved. For an issue that was imported from another tracker, *Imported from* shows where
  it came from, such as `forgejo/website#12`, with a link to the original.

The **History** tab lists every change ever made to the issue: who changed which field, when,
from what and to what (old value → new value). This includes status changes, links and attachments.
For labels, components and versions it shows the values added (**+**, green) and removed
(**−**, red). Linked issues, the parent and links to other trackers can be clicked; long texts
such as descriptions are cut off after a few lines, with **Show more** to read all of it.
History cannot be edited.

Issue keys keep working when a project's key changes: `OLD-12` then takes you to `NEW-12`.

**Imported issues** keep their original authors and dates, and their history from the other
tracker. They get a new number in the project; the original number is shown as *Imported from*
and in the history. People who do not have an account in BuggyWuggy are shown by name, from a
*placeholder* account that cannot log in. Sub-issues from GitHub become sub-tasks (one level
deep) or *relates to* links.

## Working on an issue

### Editing

Choose **Edit** to change the summary, description, priority, labels, components, affects
versions, fix versions and due date. Choose **Save**. Only fields you actually changed are
saved and recorded in the history.

If someone else changed the issue while you were editing, your change is not saved. You see
the message *Changed by someone else*, and the page shows the latest version. Make your change
again. This way nobody overwrites someone else's work by accident.

### Assigning

If you may assign issues, the **Assignee** field on the right is a drop-down. Type part of a
name to search, and choose a person or **Unassigned**. The change is saved immediately. Only
people who may work on issues in the project (by default the *Developers* and *Administrators*
of the project) can be assigned.

### Assigning to a group

An issue can also be assigned to a **group**, such as *Support* or *Second line*, when it does
not matter yet who picks it up. The issue then waits in the group's **queue** until one of its
members takes it. Choose the group in the **Assignee group** field on the right, or when you
create the issue. Only groups with at least one member who may be assigned issues in the project
can be chosen, and you need the same permission as for assigning.

An issue with a group is in one of three states:

| Assignee | Assignee group | Meaning |
|---|---|---|
| a person | — | An ordinary assigned issue. |
| — | a group | In the queue: every member of the group sees it under **Waiting in my groups** and gets the mails about it. |
| a person | a group | Taken: that member works on it; the group stays, so it can go back to the queue. |

- **Take** (under the fields on the right) makes you the assignee. You can take an issue when you
  are a member of the group *and* may be assigned issues in the project. Otherwise the button is
  greyed out, with a **?** that says why.
- **Back to *group*** (Release) removes the assignee, so the issue waits in the queue again. The
  assignee can do this, and anyone who may assign issues.
- Take and Release appear in the issue's **History**, like any change of assignee.
- **My issues** (the **Issues** link at the top) shows the issues *Waiting in my groups* below
  your own issues. **Filters** has the same search as a shortcut.
- When a group is deleted, its issues leave the queue (with an entry in the history); an issue
  that a member had already taken stays with that member. A member who leaves the group keeps
  the issues they took.
- When an issue moves to another project where nobody in the group may be assigned issues, it
  leaves the group's queue; the move dialog tells you beforehand.

### Moving through the workflow

The workflow buttons move the issue to another status:

| Button | From | To |
|---|---|---|
| **Start Progress** | Open, Reopened | In Progress |
| **Stop Progress** | In Progress | Open |
| **Resolve Issue** | Open, In Progress, Reopened | Resolved |
| **Close Issue** | Open, In Progress, Reopened, Resolved | Closed |
| **Reopen Issue** | Resolved, Closed | Reopened |

When you resolve or close an issue, BuggyWuggy asks for the **resolution** (Done is
preselected). When an issue is reopened, its resolution is cleared, so it counts as unresolved
again. Resolved issues are shown with their key struck through in issue lists.

### Moving an issue to another project

Choose **Move** to take an issue to another project, for instance when it was reported in the
wrong place. Choose the project; the dialog shows what changes on the way, and **Move** moves
the issue.

- The issue gets a **new key** in the other project (`BUG-12` becomes, say, `SUP-48`). It keeps
  its comments, attachments, history, links, watchers, reporter and priority. Shared statuses
  stay the same. A [custom status](#custom-statuses) belongs to the source project, so the issue
  takes the destination workflow's starting status (normally *Open*). The move dialog previews
  the change, and the issue's history records it.
- In its old place stays a **closed issue with the old key**, the same summary and resolution
  *Moved*. It has a comment *Moved to SUP-48.*, a *moved to* link, and a notice at the top, so
  old links and bookmarks still lead to the issue. This issue is closed for good: it cannot be
  reopened or moved itself. *Moved* is not offered as a resolution when you resolve an issue
  yourself.
- **Components and versions** are kept when the other project has one with the same name;
  otherwise they are removed. The **assignee** is kept when they can be assigned issues in the
  other project; otherwise the issue becomes unassigned. An issue in an **epic** leaves the epic.
- The issue's watchers get a notification of the move.
- For an issue that came in **by e-mail**, answers by e-mail now go through the mailbox of the
  new project; when that project has no mailbox, they keep going through the old one. Answers to
  older mails, with the old key in their subject, still reach the issue. The dialog says which
  mailbox is used.

Not every issue can be moved. The **Move** button is then greyed out; point at the **?** next to
it to see why, or click it to come here:

- An issue that was **moved** already (the closed issue with the old key) cannot be moved.
- **Epics** cannot be moved, nor **sub-tasks**, nor issues that **have sub-tasks**: a parent and
  its children are always in the same project.
- You need the right to **delete issues** in the project the issue is in (by default
  *Administrators* of the project), and to **create issues** in the project it goes to. Only
  such projects are offered.
- Issues in an **archived** project cannot be moved, and archived projects are not offered.

### Deleting

If you may delete issues, the **⋯** menu next to the action buttons has **Delete**. Deleting
cannot be undone:

- Deleting an issue also deletes its sub-tasks.
- Deleting an epic keeps the issues in it; they just no longer belong to an epic.

## Sub-tasks and epics

Issues can be organised in three levels:

```
Epic                  – a large piece of work
 └── Story, Feature, Task, Bug – a standard issue
      └── Sub-task    – a small step of a standard issue
```

- On a **standard issue**, choose **Create sub-task** to split the work into steps.
- On an **epic**, choose **Add issue to epic** to create a story, feature, task or bug in it.

The children are listed on the parent's page with their status, and the parent is shown in
the breadcrumbs of each child.

When you create a story, feature, task or bug with **Create issue**, you can choose its
**Epic** right away.

### Changing the type or parent

An issue that should have been a sub-task, or should have been in an epic, can be fixed
afterwards. Choose **Type or parent** on the issue (or the pencil next to its type, or the
small tree icon on its card on the board). The dialog has the **Type**, and below it the field
that fits the type:

- **Epic** for a story, feature, task or bug: the epic it belongs to, or empty for none;
- **Parent issue** for a sub-task: the story, feature, task or bug it is a step of;
- nothing for an epic, which has no parent.

Both fields suggest only issues of the same project that fit. A task becomes a sub-task by
choosing *Sub-task* and its parent in one go; a sub-task becomes a task by choosing *Task*
(and an epic, if you like). Below the fields the dialog says what will change. Both changes
appear in the issue's history.

Some types cannot be chosen; they are shown greyed out with the reason:

- an issue with sub-tasks (or an epic with issues) keeps its level while it has them;
- a test run stays a test run, a process stays a process, and no other issue becomes one; a
  step of a process stays a sub-task of its process;
- a type whose workflow does not have the issue's current status.

On an epic, **Add existing issue** puts a story, feature, task or bug of the project into the
epic; if it is in another epic, the dialog says so before it moves. Changing the type or
parent needs the permission *Edit issues*.

## Comments

The **Comments** tab shows the discussion on an issue, oldest first.

- **Add a comment**: type in the box at the bottom and choose **Add comment**, or press
  **Ctrl+Enter** (**⌘+Enter** on a Mac). You then automatically watch the issue.
- **Edit or delete** your own comment with the **⋯** menu on the comment. Edited comments are
  marked *edited*. Project administrators can edit and delete anyone's comments.

Comments, like descriptions, can be formatted with Markdown: see the next section.

Adding a comment updates the issue's *Updated* time, but never interferes with someone who is
editing the issue at the same time.

## Time tracking

Below every comment editor is a field **Time spent**: what the work took. Type it as days,
hours and minutes, in any order, with or without spaces:

| You type | It means |
|---|---|
| `15h`, `13m`, `1h 30m`, `2h30m` | hours and minutes |
| `1.5h`, `0,5d` | decimals for days and hours |
| `4d` | 4 days of 8 hours (the day length is set by your BuggyWuggy administrator) |
| `2` | a bare number is hours |
| `0` | no time, on purpose |

The field shows what it read as you type (*= 32h*), or what is wrong with it. Times are stored
in minutes, at most 999 hours per comment, and always shown in hours and minutes: a clock with
*1h 30m* next to the date of the comment. Everyone who can see the comment sees its time.

- **Changing the time**: edit the comment with the **⋯** menu. You can also add a time to an
  older comment. Every change of a time is in the issue's history.
- **Required time**: a project can require a time with every comment. The field then has a
  red asterisk, and **Add comment** stays disabled until it is filled in (`0` is fine). A time
  that is required can be set to `0`, but not removed.
- **No cost rate yet**: in a project that requires time, you can only comment once a budget
  manager has set your cost rate. Until then the editor is disabled, and the **?** next to it
  names the budget managers of the project.

Answers by mail and imported comments never need a time.

### Budgets and cost rates

Budget managers (by default the project's *Administrators* role, with the permission *Budget
manager*) see what time costs. Nobody else sees rates, costs or budgets: not on the issue page,
in mails, through the API or in webhooks.

- **Project settings → Budget**: the budget of the project (empty for no budget), whether time
  is required, and the **cost rate** (an amount per hour) of each person who may comment in the
  project. People without a rate come first.
- **Who is a budget manager**: members of the project's *Administrators* role. To give someone
  this right, add them to that role under **People and roles**; to take it away, remove them.
  Giving it without project administration is not possible in the web interface yet.
- **Rates are frozen at booking**: a time keeps the rate of the moment it was entered, so a new
  rate applies only to time booked from then on. Time booked without a rate has no cost and is
  shown as *hours without a cost rate*. Once those people have a rate, **Apply current rates
  where needed** (next to that line in the *Overview*) gives that time their current rate and
  its cost, after a confirmation. Time that already had a rate keeps it.
- **Time and budget** in the right column of an issue: the time and cost of the issue (with its
  sub-tasks, if it has them) and the budget of the project: used and remaining, with a bar that
  turns orange from 90 % and red over budget.
- **Moving an issue** to another project leaves its time and cost in the budget of the project
  where the work was done; the panel shows it as *spent in project ABC*.

## Formatting text with Markdown

Descriptions and comments are written in **Markdown**, the format GitHub and GitLab use. Text
without any formatting simply stays as you typed it: every line break is kept.

While you type, a **preview** next to the text shows the result; when there is little room,
switch between **Write** and **Preview** above the text. The toolbar above the text adds the
formatting for you, around the selected text or at the cursor: bold, italic, strikethrough,
code, link, lists, a task list, a quote and a code block. **Ctrl+B**, **Ctrl+I** and **Ctrl+K**
(**⌘** on a Mac) make the selection bold, italic or a link; **Ctrl+Z** undoes it.

| You type | You get |
|---|---|
| `**bold**`, `_italic_`, `~~struck~~` | **bold**, *italic*, struck through |
| `` `code` `` | `code`, for names, commands and short pieces of code |
| A line with three backticks, the code, and again three backticks | A block of code |
| `# Heading`, `## Smaller heading` | Headings |
| `- item` or `1. item` at the start of lines | A bulleted or numbered list |
| `- [ ] to do` and `- [x] done` | A task list with check boxes |
| `> text` | A quote |
| `[text](https://example.org)` | A link; a bare `https://…` address becomes a link by itself |
| `BUG-12` | A link to issue BUG-12, when the project BUG exists |
| `![screenshot](attachment:screen.png)` | The image `screen.png` from the issue's attachments |
| A table with `\|` between the columns and a line `\|---\|---\|` below the header | A table |

**Images** are shown only from the issue's own attachments: attach the image first, then
choose the image button in the toolbar and pick it, or type `![description](attachment:file
name)`. Write a file name with spaces as `<attachment:my screen.png>`. An image from another
website is shown as a link instead, so that reading an issue never tells another server who
you are. `[the log](attachment:server.log)` links to an attachment that is not an image.

HTML in the text is shown as text, not as HTML. E-mail notifications show the same formatting;
images appear there as links.

## Attachments

Attach files, such as screenshots, logs or documents, in the *Attachments* section of an issue:

- Choose **Attach files** and select one or more files, or
- drag files from your computer and drop them on the *Attachments* section.

Images (PNG, JPEG, GIF and WebP) are shown as thumbnails; click one to see it larger. Other
files are listed with their size, who added them and when; click a name to download it.
For safety, files such as HTML pages or SVG drawings are always downloaded, never opened in
BuggyWuggy itself.

There is a maximum size per file (50 MB unless your administrator changed it); the section
shows the limit while it is empty.

To delete an attachment, choose the bin icon next to it, or in the preview of an image.
Adding and deleting attachments is recorded in the issue's history. Attachments cannot be
added to issues of archived projects.

## Linking issues

Links show how issues relate to each other, also across projects. The available relations are:

| Relation | Seen from the other issue |
|---|---|
| blocks | is blocked by |
| relates to | relates to |
| duplicates | is duplicated by |
| clones | is cloned by |

To add a link, choose **Link issue** in the *Linked issues* section:

1. Choose the relation, as seen from this issue. For example: *this issue* **blocks** …
2. In **Issue**, type the other issue's key or some words from its summary, and pick it from
   the suggestions.
3. Choose **Link**.

The link appears on both issues, phrased from each side (*blocks BUG-2* on one, *is blocked by
BUG-1* on the other), and is recorded in the history of both. Remove a link with the **✕**
next to it.

You only see links to issues you have access to.

## Watching issues

Choose **Watch** on an issue to follow it, and **Stop watching** to stop. The number next to
the button shows how many people watch the issue. If you may manage watchers, hovering over
the button shows their names.

You automatically watch issues you create, issues you are the reporter of, and issues you
comment on.

Watchers get [e-mail notifications](#e-mail-notifications) about changes.

## Restricted issues

Most issues can be seen by everyone who may see the project. A **restricted** issue, for example a
security problem or a matter about one person, can only be seen by:

- its **assignee** and the members of its **assignee group** (see
  [Assigning to a group](#assigning-to-a-group));
- its **viewers**: people and groups chosen for this issue;
- people with the project permission *View restricted issues* (by default the project's
  *Administrators*).

For everyone else the issue does not exist: it is not in searches, filters, counts, the board,
*My issues* or the links and sub-tasks of other issues, and a direct link answers *Not found*.
Its comments, attachments and history are hidden in the same way. Mails about it only go to
people who may see it, and webhooks send only its key and status.

The right column of the issue page shows **Visibility**: *Everyone in the project* or
**Restricted** with the viewers. **Change** opens a dialog with a switch **Restricted** and the
viewers, where you add people and groups or remove them. Only holders of *View restricted
issues* can change this; for others the button is greyed out with a **?**. Every change appears
in the issue's history.

Things to know:

- **The reporter is not a viewer by itself.** Add them when they should keep following the issue.
- A restricted issue in a list shows a **lock** before its summary.
- When an issue's **parent** is restricted and you may not see it, the issue shows
  *a restricted issue* in its place. An epic or issue tells how many of its restricted sub-tasks
  it leaves out.
- Time spent on a restricted issue still counts in the project's budget and in *including
  sub-tasks* of its parent, without telling budget managers which issue it is.
- When a restricted issue moves to another project, the closed issue with the old key that stays
  behind is restricted for the same people.

## Tests

A **test case** is a reusable test: a name, a description and a list of steps. Each step has an
**action** (what to do) and, optionally, an **expected result**. A **test run** is an issue of type
**Test** that runs one test case: it gets its own copy of the steps, and each step gets a result.

### Writing test cases

Open a project and choose the tab **Tests**. It lists the test cases with their number of steps
and runs, and the outcome and date of the last complete run. Click a name to read its steps.

People with the project permission *Test creator* (by default the project's *Administrators*)
use **New test case**, and the **⋯** menu of a test case for **Edit**, **Copy**, **Archive** and
**Delete**. For others these are greyed out with a **?**. **Copy** asks for the **project** of the
copy: this project or another one where you are a test creator. In another project the copy
keeps its name; in the same project it starts as *Copy of …*. In the editor:

- the name must be unique in the project; the description, actions and expected results are
  Markdown;
- **Add a step** adds one at the end; the arrows move a step up or down;
- *Resolve the run automatically when it passes*: see below.

Changing a test case never changes runs that already exist: a finished run always shows what was
actually tested. A test case that has runs cannot be deleted; **archive** it instead. An archived
test case can no longer be chosen for a new run (switch on *Show archived test cases* to see and
restore it).

### Running a test

Anyone who may create issues in the project can run a test: **Create issue**, type **Test**, and
choose the **Test case**. The summary becomes *Test: <name>*, which you can change. When the
project has no test cases yet, the type *Test* is greyed out in the list.

The issue page then shows the panel **Test steps**: the test case, a progress bar
(*5 / 7 run, 1 failed*) and per step the action, the expected result and the buttons
**Passed**, **Failed** and **Not run**. When a step fails, a **Note** field opens for what went
wrong. Each step shows who set its result and when. Steps can be done in any order.

Results can be set by the run's **assignee**, its **reporter** and people who may **edit** the
issue. For others the buttons are greyed out with a **?**.

When no step is *not run* any more, the run is **complete**: *Passed* when every step passed,
otherwise *Failed*. Setting a step back to *not run* makes it incomplete again. Completing a run
does not change its status: resolve it as any other issue. Except when the test case has
**Resolve the run automatically when it passes**: a run that passes is then resolved as *Done*,
provided that the person who set the last result may transition the issue. A run that fails is
never resolved automatically.

Every result and the completion appear in the issue's history, and watchers get them in one
*issue updated* mail. The type of a run cannot be changed, and no other issue can become a run.
Moved to another project, a run keeps its steps and results.

### Finding runs

Issue lists and the board show a run's progress as **5/7**: red when a step failed, with a check
mark or a cross when complete. In the search, **More** has the filters **Test case** (choose one
project first) and **Test outcome** (*Not complete*, *Passed*, *Failed*). The number of runs on
the Tests tab links to the runs of that test case.

## Processes

A **process** is work that several people do in a fixed order, such as onboarding a new
colleague: IT creates the account, then Finance orders a laptop while HR does a background
check, and when both are done the manager has a welcome meeting. A **process definition**
describes the steps once; every time you **start** it, BuggyWuggy creates an issue of type
**Process** with one **sub-task per step**. A step becomes someone's work only when the steps it
**waits for** are done.

### Describing a process

Open a project and choose the tab **Processes**. It lists the definitions with their number of
steps, the processes still running and all runs. Click a name to see its flow.

People with the project permission *Process creator* (by default the project's
*Administrators*) use **New process**, and the **⋯** menu for **Edit**, **Copy**, **Archive** and
**Delete**. For others these are greyed out with a **?**. In the editor, per step:

- **Summary** and **Description** (Markdown): they become the step's sub-task;
- **Who does it:** *a user*, *a group* (the step waits in the group's
  [queue](#assigning-to-a-group)), *a project role*, *whoever starts the process*, or *chosen at
  the start* (the person who starts it chooses a user or group). A **project role** (such as
  *Testers*) makes one definition work in every project: when the process starts, the step goes
  to the role's member in that project. A member is a user, or a group as a whole (its queue);
  only members who may be assigned issues count. When nobody counts, the start dialog says
  whether the role is empty in the project, or has members who may not be assigned issues (then
  give the role *Assignable user* in its permission scheme, or choose someone yourself);
- **Waits for:** the steps that must be done first. A new step waits for the previous one, so
  a simple list stays simple; choose several steps to bring parallel steps together, or none for
  a step that starts right away;
- **Duration** (optional), in days or hours of calendar time: the step's deadline, counted from
  when it becomes someone's turn;
- **Test case** (optional): the step is a [test run](#tests) of this test case;
- **Hidden:** only the person who started the process, whoever does the step and people with
  *View restricted issues* can see it (see [Restricted issues](#restricted-issues)).

The **Flow** next to the steps shows the result as a tree: each step indented by how many steps
come before it, with an arrow for the steps it waits for. BuggyWuggy refuses a definition
without a step that starts right away, and a **loop** (a step that waits for itself, also through
other steps). *Resolve the process automatically when it completes* resolves the process issue as
*Done* when the last step is done.

Changing a definition never changes processes that are already running. A definition that has
been started cannot be deleted; **archive** it instead.

### Starting a process

**Create issue**, type **Process**, and choose the **Process**. When steps are *chosen at the
start*, the dialog asks who does each of them. For a step given to a **project role** the
dialog shows the role's only member, or lets you choose one of its members when there are
several; when nobody in the project has the role, you choose anyone, with a note to fill the role
in *Project settings → People and roles*. When the project has no processes, the type *Process*
is greyed out. You are the process's **initiator**.

Who does a step is settled at the start: someone who joins a role later does not take over a
running step. The flow shows the role, as in *Testers: Piet Jansen*, until the step is
reassigned.

Steps that wait for nothing start right away; the others are **waiting**. A waiting step has
nobody assigned yet (the panel shows who is *planned*), is left out of issue lists, *My issues*,
group queues and the board, and cannot be moved through the workflow: its buttons are greyed out
with a **?** that names the steps it waits for. You can comment on it. In the search, **More →
Process step state** finds steps by state, also waiting ones.

When it is a step's turn, its user or group is assigned *by the process* and they get the mail
*Your turn*. The step page says *Part of the process … — view the flow*.

### Done, rejected, escalated

A step is **done** when its issue is resolved with a resolution that **counts as done** (by
default *Done* and *Fixed*; administrators change this in **Administration → Resolutions**). The
steps that wait for it then start. Any other resolution, such as *Won't Fix*, **rejects** the
step. A step with a test case is done when its test passes; its sub-task is then resolved as
*Done*.

A rejected step, a failed test or a passed deadline **escalates** the process to its initiator:
the process and the step show a red banner, the step is red in the flow, and the initiator gets
the mail *Process escalated*. An overdue step stays with its assignee, who can go on.

The **Process** panel on the process issue shows the flow with every step's state, who does it,
its deadline and escalation. Hidden steps you may not see appear as *Step 3: no access rights*.

### Changing a running process

Only the **initiator** can change a running process, from the **⋯** menu of a step or the buttons
below the flow (for others they are greyed out with a **?**):

- **Reopen** an escalated step: a rejected step's issue is reopened;
- **Reassign** a step to another user or group, also while it waits;
- **Skip** a step, with a reason: the steps that wait for it go on as if it were done, and its
  issue is closed;
- **Change deadline**, or remove it; a later deadline ends an overdue escalation;
- **Add step**, waiting for steps of the process, for a user, a group, a project role (resolved
  right away, as at the start) or the initiator;
- **Stop process**: open steps and the process issue are closed with *Won't Fix*.

When the initiator is deactivated, the project administrators take over these actions and the
escalation mails. When every step is done or skipped, the process is **completed** and the
initiator gets the mail *Process completed*. The steps and the process cannot be moved to another
project, change their type, or leave the process.

### Export and import

A process definition can be written to a file and read back, to change it in a text editor, keep
it in version control, or use it in another project or installation. The file is YAML and holds
no record ids: steps refer to each other by their **key**, people and groups by username and
group name, test cases by name.

Every step has a **key**, shown next to its summary in the editor: lower case letters, digits
and `-`, at most 50 characters, unique within the definition. Leave it empty and BuggyWuggy makes
one from the summary (*Prepare the laptop* becomes `prepare-the-laptop`; a second one
`prepare-the-laptop-2`). The key stays when the summary changes, so an import knows that a step
was changed rather than replaced.

In the **⋯** menu of a definition:

- **Export as YAML** downloads `<name>.process.yaml` (people with *Process creator* in the
  project, also in an archived project);
- **Import over this…** replaces the steps, description and auto-resolve of this definition with
  a file; its name stays;
- **Save as template** adds the definition to the [library](#process-templates) (administrators
  only).

**Import…** next to **New process** makes a new definition from a file. In the import dialog,
choose a file or paste the YAML and click **Check**. Nothing changes yet: the dialog lists every
problem with its line in the file, or what the import would do: steps added, removed and changed
(with the fields that change) and how many running processes there are; those keep their own
steps. **Import** (or **Replace**) only becomes available after a successful check.

A file from another installation often names people, groups, roles or test cases that do not
exist here, and then the import is refused. Tick **Ask for missing users, groups and roles at the
start** to
turn those steps into *chosen at the start* instead; a missing test case is then left out of its
step. The check lists which steps this affects.

The file:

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

| Field | |
|---|---|
| `format`, `version` | Always `buggywuggy-process` and `1`. |
| `name`, `description`, `autoResolve` | As in the editor. `name` is only used for a new definition and must not be in use yet in the project. |
| `steps` | 1 to 100 steps, in the order of the editor. |
| `key` | Optional; made from the summary when left out. |
| `summary`, `description` | Required and optional, Markdown. |
| `assignee` | `{ user: <username> }`, `{ group: <group name> }`, `{ role: <role name> }`, `initiator` or `chosen-at-start`. |
| `after` | The keys of the steps it waits for; `[]` or left out: it starts right away. |
| `duration` | Optional: `<n>h` or `<n>d`; a day is 24 hours of calendar time. |
| `test` | Optional: the name of a test case of the project. |
| `hidden` | `true` for a hidden step; default `false`. |

An unknown field (a typo such as `afer`) is a problem, not ignored. For safety BuggyWuggy refuses
files larger than 1 MB, more than one document, YAML anchors and aliases, and tags such as
`!!java…`.

### Process templates

**From template…** next to **New process** opens the **library**: examples that come with
BuggyWuggy (*New employee*, *Employee leaving*, *Release*, *Change request*, *Purchase request*)
in the language of your profile, and the templates your administrators added. Choosing one opens
the import dialog with the template, so you can check it and change it before importing. The
examples give steps to *whoever starts the process*, to a project role (*Release* and *Change
request*: *Developers*, *Testers*, *Process owners*; *Purchase request*: *Budget managers*) or
leave them *chosen at the start*, so they work in every project right away: a role that nobody
has yet is asked at the start. *New employee* and *Employee leaving* ask at the start, as that
work fits no standard role. Roles are found by name: when your installation renamed one, the
check reports it. After the import the definition stands on its own: changing the template
later does not change it.

Administrators manage the library in **Administration → Process templates**; see the
[Installation Guide](installation.md#process-templates).

## Searching for issues

Open **Issues** in the top bar. The page shows a list of issues and, above it, the search
conditions. Each issue shows its TaskWarrior *urgency* (see [TaskWarrior urgency](taskwarrior.md)). Every change is applied immediately.

| Condition | |
|---|---|
| **Text** | Words to search for in the summary, description and comments. Every word must occur; words also match as the start of a longer word (`migr` finds *migration*). An issue key such as `BUG-12` finds that issue. |
| **Project, Type, Status, Priority** | Choose one or more values. The status filter includes custom statuses from the selected projects, or from all projects you can browse if none are selected. A custom status is labeled with its project key. |
| **Assignee** | **Current user** (whoever uses the search), **Unassigned**, or named people. |
| **Resolution** | **Unresolved** (still open work), **Resolved**, or any. |
| **Labels** | One or more labels; issues with any of them match. |
| **More** | **Reporter**, **Assignee group** (**In my groups**, **No group** or one of your groups), and date ranges for **Created** and **Updated**. |

Within one condition, the values are alternatives (status *Open* **or** *Reopened*). Different
conditions must all match (status … **and** assignee …).

**Sort by** chooses the order: relevance (when searching for text), updated, created, key,
priority, status, due date or urgency. The button next to it switches between ascending and descending.
**Clear conditions** removes all conditions.

The search conditions are part of the page address, so you can bookmark a search or send its
link to a colleague. They will see the same search, limited to the projects they have access to.

You only ever find issues in projects you may see, and of the [restricted issues](#restricted-issues)
only those you may see.

## The board

Every project has a kanban **board**: open it with **Board** on the project list or the project
page. The board shows the project's unresolved issues, and the issues resolved in the last
14 days (the administrator can change that number), in **columns**. Each column shows the issues
with one or more statuses, for example *To Do* (Open, Reopened), *In Progress* and *Done*
(Resolved, Closed). The number next to a column's name is how many issues it holds; hover over
the name to see its statuses.

A card shows the issue's type, key, summary, priority, assignee, epic and
[TaskWarrior urgency](taskwarrior.md). Click a card to open the issue.

**Swimlanes** divide the board into horizontal lanes: **None**, or one lane per **Assignee**,
**Epic** or **Priority**. The administrator sets which one a board starts with; the choice you
make above the board is remembered in your browser, per project. Sub-tasks are in the lane of
their parent's epic, and an epic is in its own lane. With **Assignee** lanes, every group queue
with waiting issues has a lane of its own (*Queue Support*); a taken issue is in the lane of the
member who took it.

**Drag a card** to change it:

- **To another column**: the issue goes through the workflow transition to a status of that
  column, as with the transition buttons on the issue page. When several transitions lead to the
  column, or the column means *done*, BuggyWuggy asks which transition and which resolution to
  use. When no transition leads there from the issue's status, the card goes back.
- **To another lane**: the field of the lane changes: the assignee (to *Unassigned* removes
  it and the assignee group; to a group queue puts the issue in that queue, without assignee), the epic (to *No epic* removes it), or the priority. Only standard issues can move to
  another epic; a sub-task follows its parent.
- **Up or down**: the order of the issues on the board. The order is the same in every lane
  and column: an issue you move to the top of *To Do* stays above the others when it moves on.

One drag can do all three at once. Every change appears in the issue's **History**, like the
same change made on the issue page; a new place in the order shows as *Rank: Ranked higher* or
*Ranked lower*. Nobody is notified by e-mail of a new order.

You can also move a card with the keyboard: Tab to it, press Space, move it with the arrow keys
and press Space again (Escape cancels).

You need the same permissions as for the same change on the issue page: *transition* for
another column, *assign* for another assignee, and *edit* for another epic, priority or place.
Without any of them the board is read-only. Issues with a status that is in no column are not
shown; the board then says which statuses those are.

Project administrators set the board's columns under
[Project settings → Board](#project-settings).

### Custom statuses

Under **Project settings → Board**, choose **Add status** to define a stage such as *In review*
or *Ready for testing*. Choose it in a column's **Statuses** field and save. You can put it in
its own column or share a column with other statuses.

The first custom status gives the project its own copy of the shared workflow scheme. Custom
statuses are unfinished and belong only to this project. They appear in its board settings,
issue transitions and the [issue search filter](#searching-for-issues). From a Done status,
reopen the issue before moving it to a custom status.

Removing a column leaves its statuses in the workflow. If you remove a custom status that
issues still use, choose a remaining unfinished status mapped to a column; those issues are
reassigned and the change is recorded in their history. To restore the default board, first
remove the custom statuses and save. The project keeps its own workflow scheme.

When an issue in a custom status [moves to another project](#moving-an-issue-to-another-project),
it takes the destination workflow's starting status.

## Saved filters

A **filter** is a saved search.

- **Save a search**: set up the conditions, choose **Save filter**, enter a name, choose
  who may use it, and choose **Save**:
  - **Only me**
  - **All logged-in users**
  - **Members of a project**: everyone who can see the chosen project.
- **Use a filter**: open the **Filters** menu. It lists *My filters* and the filters others
  shared with you.
- **Change a filter**: open it and change the conditions. The title shows *Modified*.
  - **Save changes** stores the new conditions in your filter.
  - **Discard changes** restores the saved conditions.
  - **Save as…** stores the conditions as a new filter. This also works for filters someone
    else shared with you.
- **Rename, share or delete** your own filter with the **⋯** menu next to its title.

A filter with **Assignee: Current user** shows each person their own issues. One shared filter
such as *My open issues* therefore works for everybody.

## Exporting and printing

BuggyWuggy makes reports as **PDF** or **ODT**. A PDF is for printing and sending; an ODT opens
in LibreOffice, Word and other word processors, so you can change it before you print it.

| Report | Where | What it holds |
|---|---|---|
| **Test script** | *Tests* tab of a project → **⋯** next to a test case → **Print test script** | The steps with empty boxes to tick *Passed* or *Failed*, room for notes, and fields for tester, date, environment and signature. To fill in on paper. |
| **Test report** | A test run → **Export** | The steps of the run with their results, notes, and who set them when. |
| **Test overview** | A project → **Reports** → **Test overview** | All test runs, optionally of one fix version or one process: totals, the last outcome per test case, and every run. |
| **Issue list** | **Issues** → **Export** | The issues of the current search, with the columns you choose. |
| **Issue** | An issue → **Export** | Its fields, description, sub-tasks, links and comments, and if you like its history. |
| **Time report** | A project → **Reports** → **Time report** | Hours booked in a period, per person, per issue and per day or week. |
| **Release notes** | A project → **Reports** → **Release notes** | The issues of a fix version, grouped by type. |

Every export opens a dialog with the options of the report and:

- **Format**: PDF or ODT.
- **PDF/A for archiving**: a PDF that will still show the same in many years' time; only for
  PDF.

A report holds only what you may see in BuggyWuggy:

- Restricted issues you cannot see are left out of every report.
- **Costs** in the time report are only for budget managers of the project; for everybody else
  the option is disabled. Hours are visible to all.
- **Release notes** leave out restricted issues by default (*Only issues everyone may see*), so
  you can share them with customers.

Every page has the organisation's logo and name at the top, and at the bottom who made the
report when, the page number, and that it was made with BuggyWuggy.

Images in descriptions and comments are included when they are attachments of the issue.
Very large issue lists and time reports are refused; narrow the search or the period. The
administrator sets the organisation name, logo and paper size; see *Reports* in the
[Installation Guide](installation.md#reports).

## Your profile

Choose **Profile** in the menu under your name to change:

- your **full name** and **e-mail address**;
- your **language**: the language of the web interface and of the e-mails you get. Leave it
  empty to follow the language of your browser (e-mails then use the default language of the
  installation). The interface switches as soon as you save;
- your **time zone** (stored for later use; the web interface shows times in the time zone
  of your browser);
- your **e-mail notifications**: see below;
- your **password**: enter the current one and the new one (at least 12 characters) twice.
  You stay logged in in this browser; your other sessions are logged out.

Your username cannot be changed.

### API tokens

Scripts and other programs can use BuggyWuggy through its API with a **personal API token**.
On your profile, under **API tokens**, choose **New API token** and give it:

- a **name** that says what it is for, e.g. "Backup script";
- **Read only**: the token can look things up but cannot change anything (on by default);
- optionally a **last day**; without one, the token works until you remove it.

The token (it starts with `bw_`) is shown **once**: copy it right away. BuggyWuggy keeps only a
fingerprint of it, so it cannot show it again; if you lose it, remove it and make a new one. The
program sends it with every request as `Authorization: Bearer <token>`.

A token works with **your** rights and needs no password and no second factor, so keep it as
safe as a password. **Remove** a token you no longer use, or that may have leaked: it stops
working right away. The list shows when each token was last used. The shared demo account
cannot make tokens.

## E-mail notifications

BuggyWuggy mails you when something happens to an issue that you **watch**, **reported** or are
**assigned** to: when it is created, changed, assigned, moves to another status, gets a comment
or an attachment, or is deleted. When an issue is assigned to someone else, the previous
assignee gets a mail too. While an issue waits in the queue of a [group](#assigning-to-a-group),
all members of the group get its mails; once someone has taken it, only the assignee does.
[Processes](#processes) send their own mails: *Your turn* when a step becomes yours, and *Process
escalated* and *Process completed* to the initiator. They are sent right away.

- **One mail per burst of changes.** When someone makes several changes to an issue in a short
  time, for example edits it and then comments, you get one mail with all of them, about a
  minute after the last change.
- **Not about your own changes**, unless you turn on *Also about my own changes* in your
  profile.
- **Only what you may see.** If you lose access to a project, you no longer get mails about
  its issues.
- **Turning mails off:** in your [profile](#your-profile), turn off *Mail me about issues*.
  Every mail has a link to your profile. To stop mails about one issue only, choose **Stop
  watching** on that issue.

Mails are in the language of your profile. Administrators can change the text of the mails;
see the [Installation Guide](installation.md#mail-templates).

## Project settings

Project administrators (by default the project's *Administrators* role) see a **Project
settings** button on the project page. The settings have six tabs; the tab **Budget** is
described under [Budgets and cost rates](#budgets-and-cost-rates).

**Details**: name, description, project lead and **default assignee** (who new issues are
assigned to when the reporter chooses nobody: nobody, or the project lead). BuggyWuggy
administrators can also change the project **key** here (old issue keys keep working), and
**archive**, **restore** or **delete** the project:

- An archived project is hidden from the project list (administrators can show it with
  *Show archived projects*) and is read-only: its issues can be viewed, but not changed or
  commented on.
- Deleting a project deletes all its issues, comments, attachments and history. To confirm,
  you must type the project key.

**Components**: parts of the product, such as *Backend* or *Documentation*. A component can
have a lead and its own default assignee: the project default, the component lead, the project
lead, or nobody. Deleting a component removes it from all issues.

**Versions**: releases of the product. Use the arrows to change their order; that order is
used wherever versions are offered. With the **⋯** menu you can edit a version, mark it as
released, archive it, or delete it (which removes it from all issues).

**People and roles**: who has which role in this project. Add groups (for example `users`)
or individual people to a role, such as *Users*, *Developers*, *Administrators* or
*Budget managers*. Each card says what the role may do in this project. Roles that nobody has in
the project yet are folded away under **More roles**. Changes apply immediately.

To make someone budget manager without giving them the rest of the settings: open
**More roles**, and on the card *Budget managers* choose them under *Add user…*. *Testers*,
*Auditors* and *Process owners* work the same way for test cases, restricted issues and
processes.

**Check a person**, at the bottom of the tab, answers *why can't she…?*: choose a person, and
see every permission they have in the project and where it comes from (*role Developers, as
member of group support*), or which roles would give a permission they lack.

BuggyWuggy administrators also choose the project's **permission scheme** here; see
[Permission schemes](#permission-schemes).

**Board**: the columns of the project's [board](#the-board). A project starts with the
default board of the BuggyWuggy administrator. Give each column a name and the statuses it
shows, and use the arrows to change their order; a status can be in only one column, and
statuses that are in no column are listed below the columns, as their issues are not shown.
Also choose the swimlanes the board starts with and how many days resolved issues stay on it
(0: they leave the board at once). **Save** gives the project these columns as its own: changes
to the default board then no longer apply to it. **Use the default board** undoes that.

## Permissions: why can't I…?

What you can do depends on your role in each project. Most buttons for things you may not do
are not shown; some, such as **Move**, are shown greyed out with a **?** that explains why. With
the default settings:

| You want to… | Who can |
|---|---|
| See a project and its issues, create issues, comment, attach files, delete your own attachments | Everyone in the project's *Users* role (by default all users) |
| Edit, assign, transition and link issues; be assigned issues; manage watchers | *Developers* and *Administrators* of the project |
| Take an issue from a group's queue | Members of that group who may be assigned issues in the project |
| See every restricted issue; restrict issues and choose their viewers | *Administrators* and *Auditors* of the project (permission *View restricted issues*) |
| Create, change, archive and delete test cases | *Administrators* and *Testers* of the project (permission *Test creator*) |
| Run a test | Everyone who may create issues in the project |
| Record test results | The run's assignee and reporter, and those who may edit issues |
| Create, change, archive and delete process definitions | *Administrators* and *Process owners* of the project (permission *Process creator*) |
| Start a process | Everyone who may create issues in the project |
| Reopen, reassign, skip or add steps, change deadlines, stop a process | Its initiator (the project administrators when the initiator is deactivated) |
| Delete issues; move issues to another project (where you may create issues); edit or delete other people's comments and attachments; change the project settings | *Administrators* of the project |
| See and set budgets, cost rates and *Required time*; correct the time of any comment | *Administrators* and *Budget managers* of the project (permission *Budget manager*) |
| Create projects; archive, delete or re-key projects; manage users, groups, project roles and permission schemes | BuggyWuggy administrators |

If you need to do more in a project, ask a project administrator to add you to the role that
gives it; the **?** next to a greyed-out button names those roles. A project administrator can
see exactly what you may do with **Check a person** under *Project settings → People and roles*.

A project or issue you have no access to looks exactly like one that does not exist
(*Not found*). This is deliberate: it does not reveal what exists.

### Permission schemes

The table above describes the default settings. What you may do in a project is decided in
three steps:

1. **The project uses a permission scheme.** Every project has exactly one; new projects get the
   default scheme. A BuggyWuggy administrator chooses it.
2. **The scheme gives each permission to holders**, usually roles: *Budget manager* goes to the
   role *Budget managers*. The scheme is the same for every project that uses it.
3. **The project puts people in roles.** A project administrator adds people or groups to the
   roles of their project under *Project settings → People and roles*.

So a scheme is linked to projects, never to a person or group directly: someone who is a
budget manager in one project is not one in another, unless they have that role there too. A
scheme can give a permission straight to a group or a user, but that then holds in **every**
project with that scheme; roles are the usual way.

The **global permissions** are separate: *Administer BuggyWuggy*, *Create projects* and *Browse
users* go to groups under **Administration → Global permissions**, and hold for all of
BuggyWuggy, not per project.

BuggyWuggy administrators manage the schemes and roles:

- **Administration → Permission schemes** lists the schemes and the projects that use them.
  Open one to see a table of all project permissions against the roles; tick a box to give a
  permission, untick it to take it away. The change applies at once to every project that uses
  the scheme. Besides roles, a permission can go to the *project lead*, to *anyone logged in*,
  or (with **Show column**) to a group or a single user.
- **New scheme** starts empty; **Copy** starts from an existing one, for projects that need
  other rules. Choose a project's scheme under its *Project settings → People and roles*.
  **Make default** gives new projects that scheme. A scheme cannot be deleted while it is the
  default or projects use it.
- At least one holder of *Administer project* must remain in every scheme; BuggyWuggy refuses
  a change that would lock everyone out. BuggyWuggy administrators can always change the
  settings of every project.
- **Administration → Project roles** lists the roles, which exist in every project: create,
  rename, describe and delete them. Deleting a role removes its members in every project and its
  permissions in every scheme. *Administrators* cannot be renamed or deleted, because new
  projects give it to their lead. A role that process definitions give steps to cannot be
  deleted; the message names those definitions.
- Each scheme and role shows who changed it last, and when.

## Sending feedback to the developers

**Help → Send feedback** sends a compliment, a bug report or a feature request straight to the
BuggyWuggy developers (feedback@buggywuggy.org). This is a thank-you to organisations that
support BuggyWuggy with an annual donation: while your installation has a valid donation code,
every user can send feedback. Without one, the form is shown but disabled, with the reason.
Bugs and wishes can always be reported in public in the source code repository (see
**Help → About BuggyWuggy**).

Choose the kind of feedback, write a subject and a message (with
[Markdown](#formatting-text-with-markdown)), and choose **Send feedback**. The mail contains
your name, user name and e-mail address, so that the developers can answer you directly, the
address and version of this BuggyWuggy, and the donation of your organisation.

The developers cannot promise to act within a day, but feedback of donors goes to the top of
their to-do list. When this BuggyWuggy cannot send e-mail yet, the page shows the mail, to send
it with your own mail program.

## Support and training

**Help → Support and training** asks Coderial BV, the commercial party behind BuggyWuggy, for
paid services (installing, upgrading, migrating, configuring BuggyWuggy) or training (for users
or administrators, online or on site). It is open to every user, whether or not your
organisation donates: donations and paid services are separate.

Choose *Service request* or *Training request*, write a subject and a message (with
[Markdown](#formatting-text-with-markdown)); organisation and phone are optional. The mail goes
to sales@coderial.com with your name, user name and e-mail address, so that Coderial can answer
you directly, and the address and version of this BuggyWuggy. When this BuggyWuggy cannot send
e-mail yet, the page shows the mail, to send it with your own mail program.

## Not available yet

These features are planned but not available in the current version:

- Scrum boards with sprints and a backlog, dashboards and reports
- A text query language like Jira's JQL
