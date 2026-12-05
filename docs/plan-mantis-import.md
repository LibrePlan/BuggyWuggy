# Plan: importing from MantisBT

Status: built (2026-12-05) on the branch; to be tried with the checklist. Tried against a real
MantisBT 2.29 (`scripts/try-mantis.sh`).
Branch: `plan/mantis-import`.

## Why

MantisBT is a widely used, long-lived open source bug tracker, often self-hosted next to the
kind of teams BuggyWuggy is for. **Administration → Import** reads Bugzilla, Forgejo, GitHub,
GitLab, Jira, Redmine and Trac; MantisBT is missing.

## What exists today

The import engine (`IssueImporter`, `ImportWriter`, `ImportHistory`, `ImportText`) does
everything that is the same for all trackers: users and placeholders, the mapping of labels to
issue types, priorities and components, versions, comments, attachments, history, links,
dependencies, re-runs that only add, the job with its status line and log. A new tracker needs
a `Connector` (test the connection, list projects, open one) and a `Source` (issues, details,
downloads), read-only through `ReadOnlyHttp` (GET only). Bugzilla (`importer/bugzilla`, commit
09108cf) is the closest example: plain-text descriptions, private comments, a REST API with a
key.

Private issues: Redmine, Bugzilla, Trac and Jira give them the label `restricted`, GitLab the
label `confidential`. None of the importers uses the restricted issues of 2.0
(`issue.restricted`, `issue_viewer`, `RestrictionService`): an imported private issue is
visible to everyone who may browse the project.

## Decisions

1. **MantisBT 2.x only**, through its REST API (`/api/rest/`, since 2.0 in 2017). MantisBT 1.x
   only has SOAP; it is left out. The connection test says so when the server has no REST API.
2. **Private issues become restricted issues** (`view_state` *private*). The engine gets a
   `restricted` flag on `SourceIssue`; the writer sets `issue.restricted` and adds the
   reporter as viewer; the assignee sees a restricted issue anyway. So the people who saw the
   issue in MantisBT still see it. No `restricted` label any more for Mantis.
3. **At the end of this plan, the other importers too:** Redmine (private issues), Bugzilla
   (bugs in groups), Trac (SensitiveTickets), Jira (security level) and GitLab (confidential)
   set the same flag instead of the label. GitHub and Forgejo have no private issues. Issues
   imported earlier keep their label; a re-run only adds and does not change them.
4. **Private notes are left out**, as with Redmine and Bugzilla.
5. **Time tracking on notes** (`time_tracking` in minutes) becomes the time spent of the
   comment (time tracking of 2.0). The engine gets `timeSpentMinutes` on `SourceComment`; the
   other sources pass null.
6. **Subprojects** are separate projects in the project list (*Parent » Child*), chosen one
   at a time; the issues of subprojects are not merged into the parent.
7. **A token is optional:** without one only what anonymous users may see is read (if the
   MantisBT allows anonymous access). As everywhere, the token is never stored.
8. **A database change** (the kind `MANTIS` in `import_source_kind_ck`, `V205`): new minor
   version 3.6.0.

## How MantisBT maps onto BuggyWuggy

| MantisBT | BuggyWuggy |
|---|---|
| project (one, without subprojects) | the project chosen in the wizard |
| summary, description | summary, description |
| steps to reproduce, additional information | in the description, under their own headings |
| custom fields, platform, OS, OS version, product version, product build, reproducibility | a small table at the end of the description (only filled-in values) |
| category | label `component/<name>` (mapped to a component by default) |
| priority: immediate, urgent / high / normal / low / none | label `priority/<name>`, default Highest / High / Medium / Low / the default priority |
| severity: feature / trivial, text, tweak, minor, major, crash, block | label `severity/<name>`; *feature* suggests type Feature, the others Bug |
| status *resolved* or *closed* | closed; other statuses open |
| resolution: fixed / duplicate / won't fix, unable to reproduce, not fixable, no change required, suspended | close reason completed / duplicate / not planned |
| reporter, handler | reporter, assignee (unknown people as placeholders `name@host`) |
| fixed in version, else target version | version (milestone) |
| tags | labels |
| due date | due date |
| view state *private* | restricted issue, reporter as viewer |
| notes (public) | comments, with their time spent |
| files of the issue and of notes | attachments |
| relationship *duplicate of* / *has duplicate* | link Duplicate (both ways) |
| relationship *related to* | link Relates |
| relationship *parent of* / *child of* | dependency: the parent is blocked by the child |
| history (status, handler, summary, priority, severity, category, target version, tags, due date) | history of the issue (closed / reopened, assigned, renamed, labels, version, due date) |
| `#123` and `bug 123` in texts | link to the imported issue, else to the MantisBT page |
| `~45` (a note) in texts | stays text: the API does not say which issue the note is in |

Texts in MantisBT are plain text (a Markdown plugin is rare): they are escaped as with Bugzilla
(`BugzillaText` becomes shared, or `MantisText` uses the same rules).

## Design

- **Server, `importer/mantis`:**
  - `MantisApi`: records for the JSON of `/api/rest/users/me`, `/api/rest/projects`,
    `/api/rest/issues?project_id=…&page_size=…&page=…` and `/api/rest/issues/{id}` (notes,
    attachments, relationships, history, tags, custom fields), and the download
    `/api/rest/issues/{id}/files/{file_id}` (the content comes base64 in JSON; the size
    limit of `ReadOnlyHttp.download` applies before decoding).
  - `MantisConnector`: kind `MANTIS`, slug `mantis`; header `Authorization: <token>` (no
    *Bearer*), nothing without a token; `test` reads `/users/me` (or, anonymous,
    `/projects`) and the MantisBT version; `repositories` lists projects and subprojects;
    `path` is the project id, shown with its name.
  - `MantisSource`: as `BugzillaSource`; history entries to `SourceEvent`s; `reference` is
    `#<id>`, `issueUrl` is `view.php?id=<id>`.
- **Engine:** `SourceIssue.restricted`, `SourceComment.timeSpentMinutes`; `ImportWriter.restrict`
  sets `issue.restricted` and the reporter as viewer, `ImportWriter.timeSpent` books the time
  of a comment in `time_entry` (with the author's cost rate, as time tracking does).
- **Migration** `V205__mantis_import.sql`: the kind `MANTIS`.
- **Web:** a card *MantisBT* on **Administration → Import** (`ImportPage`), the wizard
  `RepositoryImportPage` with the Mantis texts (address, token help: *My Account → API
  Tokens*, project instead of repository); locale keys in all eight languages.
- **Docs:** `docs/installation.md`, *Importing from other trackers*: MantisBT in the list and
  a part *MantisBT*; restricted issues for the other trackers in their parts; `README.md`.
  The translations of the guides then show as outdated until the release
  (`translate.py --outdated`).

## Tests

- `FakeMantis` (as `FakeBugzilla`): a small HTTP server with the JSON of two projects (one a
  subproject), issues with notes, a private note, time tracking, files, relationships,
  history, a private issue and custom fields.
- `MantisImportIntegrationTest`: the connection test with and without token and against a
  server without REST API; the project list with *Parent » Child*; a full import (texts,
  table, labels and their default mapping, closed with reason, versions, comments with time
  spent, private note left out, attachments, links and dependency, history); the private
  issue is restricted with the reporter as viewer; a re-run only adds; nothing but
  GET is sent.
- The other importers' tests: the private issue (Redmine, Bugzilla, Trac, Jira, GitLab) is
  restricted and has no `restricted` / `confidential` label.
- `UpgradeFrom1xTest` and the migration tests still pass with `V205`; `TranslationsTest` and
  `locales.test.ts` for the new texts.

## Trying it

`scripts/try-branch.sh` with `scripts/seed/mantis-import.sh`, and `scripts/try-mantis.sh start`:
a throwaway MantisBT 2.x (image `xlrl/mantisbt`) with MySQL in Docker on 127.0.0.1:18095,
installed and filled through its REST API: a project with a subproject, a resolved crash with
steps, notes (one private, one with time tracking), a file and tags, a feature that is its
child, a private duplicate. Checklist: `docs/checklists/mantis-import.md`. A MantisBT of your
own can be used instead.

## Order of building

1. Engine: `restricted` and `timeSpentMinutes`, with tests on an existing source.
2. `importer/mantis` against `FakeMantis`, migration, wizard, texts.
3. Docs, seed, checklist; try against the Docker MantisBT.
4. The other importers: restricted instead of the label (decision 3), with their tests and
   docs.

## Open points

- MantisBT plugins that change texts (Markdown) or add fields are not looked at.
- Monitors (the watchers of MantisBT) are not imported: as for the other trackers, the engine
  makes the reporter, the assignee and the people who commented watchers. Taking the monitors
  over needs a list of watchers in `SourceDetails`; possible later, for all sources.
