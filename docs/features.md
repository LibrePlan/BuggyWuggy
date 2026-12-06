# BuggyWuggy Features

## Issue tracking

- **Projects with their own key** (e.g. `BUG`), and issues numbered per project (`BUG-123`). Old issue keys keep working after a project is re-keyed.
- **Issue types:** Epic, Story, Feature, Task, Bug and Sub-task. Work can be organised three levels deep: epic → issue → sub-task.
- **Fields:** summary, description, priority, status, resolution, assignee, reporter, labels, components, affects/fix versions and due date.
- **Built-in workflow:** Open → In Progress → Resolved → Closed, plus Reopen, with a resolution when work is done.
- **Full change history** for every issue, covering who changed what, when, and from what to what. The history is read-only.
- **Safe concurrent editing:** nobody overwrites someone else's changes by accident.
- **Assigning to a group:** an issue can wait in the queue of a group (such as *Support*) until a member takes it, and can be released back to the queue. Members see *Waiting in my groups* on My issues and get its mails while it waits; the board has a lane per group queue.
- **Tests:** test creators write test cases with steps (action and expected result) per project. A run is an issue of type *Test* with its own copy of the steps; each step is passed, failed or not run, with a note. A complete run is marked passed or failed and can resolve itself when it passes. Lists and the board show the progress; search filters on test case and outcome.
- **Processes:** process creators describe a process per project: steps for users, groups, the initiator or someone chosen at the start, each waiting for other steps (in parallel and coming together), with optional deadlines, test cases and hidden steps. Starting one creates an issue of type *Process* with a sub-task per step; a step becomes someone's turn, with a mail, when the steps it waits for are done. A rejected step, a failed test or a passed deadline escalates to the initiator, who can reopen, reassign, skip, add steps or stop. The flow is shown as a tree.
- **Restricted issues:** an issue can be visible only to its assignee, its assignee group, chosen people and groups, and holders of *View restricted issues*. For everyone else it does not exist: not in search, counts, the board, links, mail or webhooks.
- **Moving issues to another project:** the issue gets a new key and keeps its comments, attachments, history and links; a closed issue with the old key points to it. An issue in a custom status takes the destination workflow's starting status.

## Collaboration

- **Comments**, with editing, deleting and an "edited" marker.
- **Markdown** in descriptions and comments, with a formatting toolbar, keyboard shortcuts and a live side-by-side preview. It supports task lists, tables, code blocks, and automatic links to issue keys.
- **Attachments** by drag and drop, with image thumbnails and a preview. Images can be embedded in issue text, and risky file types are always downloaded rather than opened.
- **Issue links**, also across projects: blocks, relates to, duplicates, clones.
- **Watchers**, so people can follow the issues they care about.
- **E-mail notifications** for watchers, reporters and assignees. Changes made in quick succession are bundled into one mail, and users only get mail about what they are allowed to see.
- **E-mail to issue:** mailboxes (IMAP) per project turn incoming mail into issues, with attachments. Spam, auto-replies and mail loops are filtered out.
- **Replies by e-mail:** comments can be internal or sent to the external reporter by mail; their answer comes back as a threaded comment and reopens a resolved issue.
- **Split an answer** into a new issue (copy or move), linked to where it came from.
- **Editable mail templates** with a preview and test mail. Templates are included in all eight languages, and each user receives mail in their own language.
- **Eight languages** throughout: English, Dutch, German, French, Spanish, Italian, Portuguese and Ukrainian. The web interface, server messages, mails, process templates and help guides follow the user's profile language, else the browser's. New languages are added as translation files.

## Search and planning

- **Fast full-text search** across summaries, descriptions and comments, with structured filters on project, type, status, priority, assignee, assignee group, resolution, labels, reporter and dates.
- **Bookmarkable searches:** every search has its own URL that you can share.
- **Saved filters** that can be private, shared with everyone, or shared with the members of a project. "Current user" filters work for every person who opens them.
- **Kanban boards** for every project, with configurable columns and swimlanes by assignee, epic or priority. Drag and drop moves issues through the workflow, reassigns them or re-ranks them, and cards can also be moved with the keyboard.
- **Custom project statuses** such as *In review* or *Ready for testing*. Adding one gives the project its own workflow scheme. Custom statuses can be mapped to board columns, reached from unfinished statuses, and selected in issue search.
- **TaskWarrior-style urgency score** for every issue. You can sort by it, and click it to see how it was calculated.
- **Time tracking:** enter the time spent with every comment (`1d 2h 30m`, `1.5h`), read as you type. Projects can require a time with every comment.
- **Project budgets and cost rates:** budget managers set a budget per project and a cost rate per person; rates are frozen at booking. The issue page shows them the time, the cost and what is left of the budget. Hours are visible to everyone, money only to budget managers.

## Migration from other trackers

- **Importers for Jira (Cloud and Server/Data Center), GitHub, GitLab, Forgejo/Codeberg, Redmine, Trac, Bugzilla and MantisBT.**
- Original authors, dates, comments and history are kept, and each imported issue links back to where it came from.
- Imports are **strictly read-only** towards the source system, and access tokens are never stored.
- You can import into new or existing projects. Running an import again only adds new issues and comments.
- A live status line, including rate-limit waits, plus a downloadable log.

## Users, security and permissions

- **Users and groups**, with project roles (Users, Developers, Administrators, Budget managers, Testers, Auditors, Process owners, and your own) and global permissions.
- **Permission schemes** edited in the web interface: a matrix of permissions against roles, groups and users; a scheme per project; *Check a person* explains why someone can or cannot do something.
- **Per-project access control:** projects you cannot access look exactly like projects that don't exist.
- **Two-factor login (TOTP)** with a setup wizard, recovery codes and an admin reset.
- **Single sign-on with OpenID Connect** (e.g. Keycloak), with optional automatic account creation and group mapping. Password login can be restricted or switched off.
- **Brute-force protection** on login.

## Administration and operations

- **Self-hosted:** a single executable JAR with PostgreSQL as the only dependency.
- **Attachments on disk or in S3-compatible object storage** (AWS S3, or a self-hosted service).
- **Guided first-time setup**, and a configuration file template generated on first start.
- **Web-based administration** for users, groups, permissions, default board, e-mail and imports, and a **backup and restore** of all data with one button each. Projects can be archived, restored and deleted.
- **Complete REST API** with interactive OpenAPI documentation. The web interface uses the same API.
- **Personal API tokens** for scripts and other programs: read-only or not, with an optional last
  day, stored only as a hash, and removable by the user and by administrators.
- **Webhooks**: issue events (created, changed, commented, deleted) posted as signed JSON to
  other programs, per project or for all, in order, with retries and a delivery log.
- **Built-in help:** searchable user and administrator guides inside the application.
- **Software bill of materials (CycloneDX SBOMs)** for the server and the web UI.
- **Demo mode** for hosting a public try-it-out instance.

## Open source

- **Fully open source** under the AGPL-3.0-or-later license.
- **Optional annual donation**, priced per country (Big Mac index) and number of users. BuggyWuggy works fully without it.
- **Feedback form for supporters:** organisations that donate send compliments, bug reports, feature requests, service requests and training requests straight to the developers, with priority. The mail carries all details as a JSON attachment as well. Everyone else can report issues publicly in the source code repository.
