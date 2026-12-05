# Plan: migrating a whole server, project by project

Status: done, released in 3.7.0 (2026-12-05). Browser-tested against a throwaway MantisBT with 58 projects; checklist: [checklists/server-import.md](checklists/server-import.md).
Branch: `plan/server-import`.

## Why

**Administration → Import** moves one project (repository) at a time: test the connection,
choose a project, map labels and people, start. An organisation that leaves Jira, Redmine or
MantisBT often has dozens of projects and hundreds of thousands of issues. Going through the
wizard forty times, with the same token and the same people every time, is tedious and easy
to get wrong; one big import of everything at once fails somewhere and then has to start over.

The aim: one page per source server that lists all its projects, imports them one at a time
with a button per project, and shows after a reload (also to another administrator) where the
migration stands: which projects are done, failed, waiting or not started.

## What exists today

- `Connector` per tracker: `test`, `repositories(url, token, query)` (at most 50 results),
  `open`. Eight kinds; `JIRA_BACKUP` reads an uploaded file and has no server.
- `import_source` (kind, base URL), `external_ref` (what was imported from where),
  `import_job` with its counters, status (`RUNNING`, `SUCCEEDED`, `FAILED`, `CANCELLED`,
  `INTERRUPTED` after a restart) and `import_job_log`.
- `ImportRunner` runs jobs on **one** thread: jobs started together already wait for each
  other. The token is kept in memory for 24 hours for *Retry*, never in the database.
- A re-run (`StartRequest.projectId`) only adds what is not there yet, so trying a project
  again after a failure is safe.
- References to issues of projects that are not imported yet become links to the source.
- A new project gets the default permission and workflow scheme and the default role actors
  (`project_role_default_actor`: the group *users* in Users, *administrators* in
  Administrators).
- `SecretKeys`: keys for secrets in the database (two-factor, webhook, AI server, storage),
  from the environment, a file or `data-dir/secrets`.

## Decisions

1. **The token of a migration is stored, temporarily**, encrypted with a new optional key
   `import` (`BUGGYWUGGY_IMPORT_KEY`, as the storage key). It is deleted from the database
   when it has not been used for 24 hours, and when the migration is finished or deleted. The
   page then asks for it again (the rest of the migration stays). The tokens of the single
   wizard stay as they are: in memory, never stored.
2. **One import at a time**, for the whole server (as now). Imports wait in a queue.
3. **One mapping per migration, filled as you go:** people and labels found by the analyses
   are added to the mapping of the migration with the suggestions of today; the administrator
   can change them at any time, and each next import uses the mapping as it is then. Not
   required up front.
4. Every import is a normal import job; the migration only keeps them together. The single
   wizard stays as it is.
5. Deleting a migration never deletes imported projects or issues.
6. A database change: new minor version 3.7.0.
7. **Projects are created on import.** An empty BuggyWuggy needs no preparation: each source
   project gets, when listed, the target *new project* with a proposed key and name; the
   project is created when its import starts (as the wizard does now). A check box of the
   migration, *Create projects on import* (on by default), switches this off: then every row
   needs an existing project as target, and **Import** is disabled with a "?" until one is
   chosen. Per row the target can always be changed to an existing project, e.g. to merge two
   source projects into one.
8. **Access of a created project follows the source.** A new
   project gets the default roles today: the group *users* in the role Users, so everyone sees
   it. That is right for a public source project. For a private one (`isPrivate` of the
   listing) the created project gets no default groups; instead the people of the migration's
   mapping who appear in that project (reporter, assignee, commenter) get the role Users, and
   the administrator can add more afterwards. The table shows *public* / *private* per row,
   and the choice can be changed per row before importing.

## The page

**Administration → Import** gets a part *Server migrations* under the cards: the list of
migrations (server, kind, progress, last activity) and **New server migration**.

**New server migration:** a drop-down with the kind of server (all but the Jira backup), then
the fields that kind needs, from the same definitions the wizard uses (address, token, user
name for Jira Cloud and Bugzilla), **Test the connection**, a name (proposed: the host), and
**Save**. Then the page of the migration opens.

**The page of a migration:**

- At the top: server, kind, version, connected as; *Token stored, removed after 24 hours
  without use* or, when gone, a field to enter it again. **Refresh the list**, **Update
  references**, **Finish migration**.
- Totals: projects done / failed / waiting / not started, issues imported of the issues found.
- A table of all projects of the server (subprojects indented under their parent), with
  filter on status and search on name. Per project:
  - name and description, issues in the source (from the last listing);
  - target: *new project* with a proposed key and name (editable in the row) or an existing
    project; *public* / *private* for a new project (decision 8);
  - status: *not started*, *waiting* (place in the queue), *running* (progress bar), *done*,
    *done with warnings*, *failed*, *skipped*; with the counters and a link to the log of the
    last job, and earlier jobs under it;
  - **Import** (or **Again** when done, **Retry** when failed), **Options…** and **Skip**.
    Unavailable buttons are disabled with a "?" (no token, already waiting).
- Check boxes with **Import selected**: puts the chosen projects in the queue as separate
  jobs. A failure stops only that project.
- Tabs *People* and *Labels*: the mapping of the migration (decision 3).

**Options…** opens the existing wizard steps for this project, filled in from the migration
(target, issue type, the mapping); changes there apply to this project only. *Not built in
3.7.0:* a row has **Target…** (new project with key, name and access, or an existing project)
instead; issue type and mapping are per migration. Options per project can come later.

**Update references:** goes through the projects of the migration that are imported and turns
links to the source into links to the imported issues where those now exist (in descriptions
and comments, and links between issues across projects). Can be used at any time; the page
suggests it when the last project is done.

**Finish migration:** read-only from then on, the token is deleted; the page stays as a
record.

Everything on the page comes from the database: reloading shows the real state, and running
jobs go on without the page.

## Design

- **Migration `V206__server_import.sql`:**
  - `import_migration`: id, kind, base URL, name, user name (where needed), the encrypted
    token and `token_used_at`, the mapping (people, labels, issue type) as JSON, status
    (`ACTIVE`, `FINISHED`), created by / at.
  - `import_migration_project`: migration id, the source path (as `Connector.path`), name,
    parent, description, issues in the source, listed at, target (`project_id` or proposed
    key and name), `skipped`, `queued_at`.
  - `import_job.migration_project_id` (nullable): the jobs of a project. Its status is that of
    its last job, so no second status to keep in step.
- **Proposed keys:** from the name of the source project (initials of the words, or the first
  letters; Jira keeps its own key), upper case, valid for `Project.KEY_PATTERN`, unique against
  existing projects and the other rows of the migration (a number added when taken). Checked
  again just before the project is created; a clash then fails only that row, with a clear
  message, and the key can be edited.
- **Creating the project:** as `ImportService.project` does for a new project, then for a
  private one the default role actors are left out and the people of the project are added to
  the role Users once the issues are imported.
- **Connectors:** `repositories` without the limit of 50 when called for a migration (a
  `query` of null lists all, with paging); MantisBT, Redmine, Bugzilla, Trac and Jira already
  read all and cut off, Forgejo, GitLab and GitHub page through their API (GitHub: the
  repositories of an organisation or user, not a search).
- **`ImportMigrations` service and `/api/v1/admin/import/migrations` API:** create, list,
  refresh the list, set target / skip, import (one or more), update references, finish,
  delete, token. All for system administrators.
- **Queue:** an import of a migration stores `queued_at` and hands the job to `ImportRunner`
  in that order; at start-up the waiting projects are handed over again (jobs that were
  running become `INTERRUPTED` as now and show as failed with **Retry**).
- **Token:** encrypted with the key `import`; `token_used_at` is set at each use (test,
  listing, start of a job). A scheduled task deletes tokens unused for 24 hours. A job that is
  waiting or running keeps its token in memory as now, so deleting the stored one does not
  stop it.
- **Mapping:** after each analysis, new people and labels are added to the migration's
  mapping with their suggestion; the import of a project uses the mapping with
  `matchUsernames` as the wizard does.
- **Update references:** the link step of `IssueImporter` ("Linking issues and updating
  references") as a job of its own over the projects of the migration, with its log.
- **Web:** `ServerMigrationsPage` (the list and *New*), `ServerMigrationPage` (the table and
  tabs), polling the jobs that run as the import page does now. Locale keys in all eight
  languages.
- **Docs:** `docs/installation.md`, *Importing from other trackers*: a part *A whole server*;
  the key `import` in the part on secret keys.

## Tests

- `ServerMigrationIntegrationTest` against `FakeMantis` and `FakeRedmine`: create with token,
  list all projects (more than 50), import two projects in a row (the second waits), a
  failing project does not stop the next, projects created on import with unique proposed
  keys (two source projects with the same initials), a private source project not visible to
  a user who is not in it, retry adds only what is missing, the mapping grows
  with the second project, update references turns a link to the source into a link to the
  imported issue, finish deletes the token; nothing but GET to the source.
- Token cleanup with a fixed clock: kept after 23 hours, gone after 25, `token_used_at`
  renewed by use; never in an API response or log.
- Restart: waiting projects are handed over again, the running one is `INTERRUPTED`.
- `UpgradeFrom1xTest` and the migration tests with `V206`; `TranslationsTest`,
  `locales.test.ts`.

## Trying it

`scripts/try-branch.sh` with `scripts/seed/server-import.sh`, and `scripts/try-mantis.sh` with
more projects (an option `--projects N` that makes N small projects, some with links to each
other). Checklist: `docs/checklists/server-import.md`: create a migration, import a few, stop
the server halfway, reload, a wrong token, wait-out of the token (with a short lifetime set
for the try), update references, finish.

## Order of building

1. Tables, service and API, queue and token; connectors list all projects.
2. The pages, with the mapping tabs.
3. Update references.
4. Docs, seed, checklist, try against the Docker MantisBT.

## Open points

- Several imports at a time (decision 2) can come later, as a setting.
- The Jira backup (one file with all projects) could get the same page later: the file
  instead of a server.
- Users of the source that never appear in an issue are not imported; as now.

## As built

- Tables `import_migration`, `import_migration_project`, `import_pending_link` (V206); the
  token encrypted with the optional key `import` (`BUGGYWUGGY_IMPORT_KEY`), else in memory only.
- The queue is the column `queued_at`; `ImportMigrations.pump()` starts the next one after each
  job and every 30 seconds (`buggywuggy.import.migration-interval`).
- **Update references** is an import job with source path `*`, shown as *Update references*.
- Proposed keys keep numbers whole (Team 10 → T10), also in the wizard.
- Mantis issue ids are global: references to issues of other projects resolve server-wide.
