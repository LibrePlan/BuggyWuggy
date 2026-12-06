# Changelog

The releases of BuggyWuggy as published in the
[official repository](https://github.com/LibrePlan/BuggyWuggy): every version tag, newest first.
Versions with a jar to download are marked *GitHub release*; the others are the source code of
their tag. How this file is kept up to date: [CONTRIBUTING.md](CONTRIBUTING.md#releasing).

## Unreleased

## [3.11.2](https://github.com/LibrePlan/BuggyWuggy/releases/tag/v3.11.2) — 2026-12-06 (GitHub release)

### Changed

- The container image of the release is published again: the release of 3.11.1 stopped at its
  check of the image, which expected a fixed number of keys for secrets.

### Contributors

- Jeroen Baten (maintainer)

## [3.11.1](https://github.com/LibrePlan/BuggyWuggy/releases/tag/v3.11.1) — 2026-12-06 (GitHub release)

### Added

- **Reports** as PDF and ODT: test script, test report, test overview, issue list, a single
  issue, time spent and release notes, with the organisation's logo and name (Administration →
  Reports).
- **Custom statuses per project** on the project board, with a workflow of the project's own;
  removing one moves its issues to a replacement status.
- **Attachments in S3-compatible object storage**, opt-in; Administration → Storage to set it
  up and to move attachments between disk and S3, with a check job.
- **Container image**, published with each release on GitHub Container Registry, with liveness
  and readiness probes, and a guide for Kubernetes.
- **Configuration and secrets from environment variables**, also from files (`_FILE`), with a
  check of the keys at start-up and a `secrets` command.
- **Example projects** for a new installation (EX, TEST, PROC) in eight languages: a customer's
  e-mail, tests, processes, budgets and custom statuses, to remove with one button.
- **MantisBT import wizard**.
- **Server migrations**: import all projects of another tracker, one project at a time.
- **Change an issue's type and parent**, add existing issues to an epic, and choose the epic
  when creating an issue.
- **Help guides in the user's language**: all four guides in eight languages, machine
  translations marked as such until a person has checked them.
- **Server messages, e-mails and process templates** in German, French, Spanish, Italian,
  Portuguese and Ukrainian (machine translations; corrections by native speakers are welcome),
  so these six languages are complete.
- **Donations through Open Collective**; support and training are offered apart from donations.
- `GETTING-STARTED.md`, `CHANGELOG.md`, and `AGENTS.md` for coding assistants.

### Changed

- Private issues of all importers become restricted issues.
- A restore can verify existing attachments with SHA-256.
- Development: `scripts/setup-git.sh`; a green `scripts/ci-local.sh` is required before every
  push, and `main` only takes merges of a branch that passed.
- The text of a GitHub release is its section of this changelog.
- Where a donation is registered, the request to donate disappears from Help → About too, as on
  the login page; without one, the request says that it disappears.
- BuggyWuggy calls itself "open source software" in every language, never a word that can be
  read as "free of charge".

### Contributors

- Jeroen Baten (maintainer): everything not credited below, among which reports, the
  container image, the example projects, server migrations, the MantisBT import and all
  translations
- Richard Klein Leugemors: custom statuses ([#1](https://github.com/LibrePlan/BuggyWuggy/pull/1)),
  `AGENTS.md` ([#4](https://github.com/LibrePlan/BuggyWuggy/pull/4))
- Erik van Zijst: attachments in S3-compatible object storage
  ([#3](https://github.com/LibrePlan/BuggyWuggy/pull/3))

## [3.1.0](https://github.com/LibrePlan/BuggyWuggy/releases/tag/v3.1.0) — 2026-11-29 (GitHub release)

### Added

- **The web interface and the e-mails in the user's language**: English and Dutch, and the web
  interface also in German, French, Spanish, Italian, Portuguese and Ukrainian.

### Contributors

- Jeroen Baten (maintainer)

## [3.0.8](https://github.com/LibrePlan/BuggyWuggy/tree/v3.0.8) — 2026-11-29

### Changed

- The AI server page shows the challenge of the AI server's installation, for its license.

### Contributors

- Jeroen Baten (maintainer)

## [3.0.7](https://github.com/LibrePlan/BuggyWuggy/tree/v3.0.7) — 2026-11-28

### Added

- **AI suggested replies** with the optional BuggyWuggy AI Server: connection settings and a
  connection test (HTTPS only), an AI button that suggests an internal comment, and per project
  whether its issues may be used.
- **Rights management**: an editor for permission schemes, project roles, and a check of who may
  do what.
- **Backup and restore** of all data from Administration.
- **Process templates**: export, import and templates for processes.
- A project role can do a process step; Testers, Process owners and Budget managers may do
  process steps.

### Changed

- Security: the reverse proxy templates set the forwarding headers themselves, and the login
  limit counts per address.

### Contributors

- Jeroen Baten (maintainer)

## [2.0.14](https://github.com/LibrePlan/BuggyWuggy/tree/v2.0.14) — 2026-11-27

The 2.0 release, built on its own branch next to 1.4.x. Upgrade guide and details:
[docs/release-notes-2.0.md](docs/release-notes-2.0.md).

### Added

- **Time tracking**: time spent with comments, cost rates per project and project budgets.
- **Assignee groups** with Take and Release.
- **Restricted issues**, visible only to chosen people.
- **Test cases and test runs**, also copied to another project.
- **Processes**: definitions with steps, a run engine, a process view, deadlines, and
  resolutions that count as done.

### Contributors

- Jeroen Baten (maintainer)

## [1.4.18](https://github.com/LibrePlan/BuggyWuggy/tree/v1.4.18) — 2026-11-27

A maintenance release of 1.4; these changes are also in 3.0.7.

### Changed

- Security: the reverse proxy templates set the forwarding headers themselves, and the login
  limit counts per address.
- Optional boolean fields of API requests may be left out.

### Contributors

- Jeroen Baten (maintainer)

## [1.4.9](https://github.com/LibrePlan/BuggyWuggy/releases/tag/v1.4.9) — 2026-11-21 (GitHub release)

The first public stable release.

### Changed

- OpenAPI: nullable fields no longer depend on the order of the tests.

### Contributors

- Jeroen Baten (maintainer)

## [1.4.7](https://github.com/LibrePlan/BuggyWuggy/tree/v1.4.7) — 2026-11-21

### Added

- **Personal API tokens** for scripts, read-only if wanted, with an expiry date.
- **Webhooks**: signed JSON posts of issue events, in order, with retries and a delivery log.
- Import: a clear message when a server needs a login; GitLab checks it at *Test connection*.

### Contributors

- Jeroen Baten (maintainer)

## [1.3.24](https://github.com/LibrePlan/BuggyWuggy/tree/v1.3.24) — 2026-11-19

The first tagged version: everything BuggyWuggy started with.

### Added

- Projects with components, versions, roles and permissions; users and groups.
- Issues with a full change history, workflow transitions, epics and sub-tasks, Markdown,
  attachments, comments, links and watchers; the issue type Feature.
- Moving an issue to another project, with a stub under the old key.
- Kanban boards per project, with swimlanes and drag and drop.
- Full-text search and saved filters; the TaskWarrior urgency per issue.
- E-mail notifications with templates per language; IMAP mailboxes that turn mail into issues,
  and replies by mail that come back as comments.
- Importers for Jira, GitHub, GitLab, Forgejo/Codeberg, Redmine, Trac and Bugzilla, read-only
  towards the source.
- Two-factor login (TOTP) and single sign-on with OpenID Connect.
- A REST API with OpenAPI documentation; a Help menu with the guides and a search.
- Demo mode, CycloneDX SBOMs, and a feedback form for supporting installations.

### Contributors

- Jeroen Baten (maintainer)
