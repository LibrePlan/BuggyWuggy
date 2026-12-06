# Contributing to BuggyWuggy

How to work on BuggyWuggy: setting up a clone, the check before every push, pull requests and
the conventions of the code, and how the repository is organised: its branches, version numbers
and releases, and how a patch reaches an older release. Setting up a development machine,
building and testing are in the [README](README.md#development-setup); adding or changing a
translation is in [Translating BuggyWuggy](docs/translating.md). [AGENTS.md](AGENTS.md) is a short
version for coding assistants; where it differs from this file, this file is right.

## Setting up a clone

Once per clone, after `git clone`:

```sh
scripts/setup-git.sh                 # or with your remotes: scripts/setup-git.sh origin fork
```

It switches on the git hooks in `.githooks` (version numbers, see below), guards `main` (see
*Working on a branch*) and makes every push to the given remotes (default `origin`) wait for a
green local CI run. Running it again changes nothing. To see the result:

```sh
git config --get-regexp '^(core\.hookspath|bwflow\.)'
```

The same by hand: `git config core.hooksPath .githooks` and
`git config bwflow.mainCheck "scripts/ci-local.sh check"`, then for each remote
`git config bwflow.ciCheck.<remote> "scripts/ci-local.sh check"`, and the remotes separated by
spaces in `git config bwflow.requireCi "<remote> ..."`.

## Working on a branch

All development happens on a branch: `plan/<topic>` for the maintainers' plans, `issue/...`
for pull requests. `main` only gets merges, and only of a branch whose last commit passed
`scripts/ci-local.sh` (next chapter). After `scripts/setup-git.sh` the hooks enforce it:

- An ordinary commit on `main` is refused:

  ```
  main: no commits directly on main; work on a branch (plan/<topic>, issue/...) and merge it
  ```

  Only when it is really needed: `BW_ALLOW_MAIN_COMMIT=1 git commit ...`.
- A merge into `main` of a commit that has not passed `scripts/ci-local.sh` is refused (the
  hooks `pre-merge-commit` and `pre-commit`); `git merge --abort` undoes it. A merge keeps the
  version of the branch it merges, so set the release version on the branch first (see
  *Releasing*).

## Before you push: scripts/ci-local.sh (mandatory)

Every commit that you push, on any branch, and every tag, must have passed the local CI:

```sh
scripts/ci-local.sh                  # builds and tests HEAD; or: scripts/ci-local.sh <commit>
```

It checks out the commit into a separate worktree, so changes that are not committed and old
build output cannot influence the result, and runs the checks of the CI on Forgejo: the build
with all tests (`./mvnw -B verify`, with PostgreSQL in Docker through Testcontainers) and the
check that `web/src/api/schema.d.ts` matches the API. A commit that passes gets a mark in
`.git/bw-ci-local/<commit>`; its jar is kept in `target/ci-local/<commit>/` (and used by
`scripts/try-branch.sh`). A failure keeps the log and the test reports there.

The pre-push hook (`.githooks/pre-push`, after `scripts/setup-git.sh`) refuses a push of a
commit without that mark:

```
pre-push: CI has not succeeded for 1a2b3c4d5e (refs/heads/main); not pushed to 'origin'.
```

Then run `scripts/ci-local.sh 1a2b3c4d5e` (or fix what fails) and push again.

- **Every new commit needs its own run**, also one that only changes documentation. A merge
  commit counts as passed when it has exactly the content of a parent that passed: a merge of a
  branch into `main` that adds nothing to the branch, which is the case when `main` has not
  moved since the branch's last run. Otherwise (for instance after merging `main` into a plan
  branch) run `scripts/ci-local.sh` on the merge. A fast-forward makes no new commit, so the
  run of the branch counts.
- **Never push with `git push --no-verify`.** It skips the check, and a broken `main` is then
  installed on the test server by the next CI run.
- **A pull request** is only reviewed when `scripts/ci-local.sh` passed on its last commit; say
  so in the description. Push your branch to your own fork with the check switched on for it
  (`scripts/setup-git.sh fork`).

## Pull requests

1. Open an issue first for anything bigger than a small fix, so the approach can be agreed on
   before you build it.
2. Make a branch from the current `main` (`issue/<number>-<topic>`; its version stays as it is),
   and keep it to one subject.
3. Follow the conventions below; add or adjust tests for what you change.
4. Run `scripts/ci-local.sh` on the last commit, push to your fork and open the pull request
   against `main`.

The maintainers take a pull request in by cherry-picking its commits onto a plan branch, with
you as author, and add their own commit on top when it needs adapting to the current `main`
(for example a migration number). The pull request is then closed with a note where the work
went.

## Conventions

- **Database migrations** are new files in `server/src/main/resources/db/migration`, with the
  next number after the highest one on `main` (3.x uses V200 and up; see *Version numbers*).
  When `main` gets that number first, renumber yours. Never use Flyway's `out-of-order`, and
  never change a migration that is on `main`. Add the new number to the list in
  `UpgradeFrom1xTest`. A database change is a reason for a new minor version.
- **Translations:** a new or changed text of the interface goes into every language in the
  same change: all files `web/src/locales/<language>.json`, the server's
  `messages_<language>.properties`, the mail and process templates, and the example projects
  in `example-data/<language>/examples.yaml`. `TranslationsTest` and `npx vitest run
  src/locales` fail otherwise. The help guides in `docs/` need not be translated in the same
  change; their translations are updated before a release ([docs/translating.md](docs/translating.md)).
- **API types:** after changing the API, regenerate `web/src/api/schema.d.ts` with
  `npm run api:types` in `web/` against the running server, and commit it; never edit it by hand.
- **The user interface:** an action that is not available is shown disabled with a circled "?"
  (`HelpHint`) that explains why; it is never hidden.
- **Licence:** new Java, TypeScript and shell files start with the AGPL header of the files next
  to them.
- **Wording:** BuggyWuggy is "open source software", not "free software".
- **The changelog:** a feature or a change that users notice adds a line under *Unreleased* in
  [CHANGELOG.md](CHANGELOG.md), in the same branch: what it does for the user, not how it is
  built.
- **A feature or a change in behaviour** comes with a plan (`docs/plan-<topic>.md`: why, what,
  decisions), a checklist for manual testing (`docs/checklists/<topic>.md`), seed data for
  `scripts/try-branch.sh` (`scripts/seed/<topic>.sh`) and, before it goes to `main`, a check
  whether the example projects of a new installation can show it.

## Branches

| Branch | What it is | Version |
|---|---|---|
| `main` | The current release line (now 3.x). Releases are tagged here. | counts on with every commit |
| `v1`, `v2`, ... | Maintenance of an older major release: only fixes. | counts on from its last release |
| `develop/<major>` | Development of the next major release, e.g. `develop/2.0`, while `main` still holds the previous one. | counts on |
| `plan/<topic>` | One plan of a major release, made from `develop/<major>` and merged back into it. One at a time. | counts on from where it was made |
| `issue/...` and other branches | Issue branches and pull requests to the official repository. | keeps its version |

Pull requests from outside go to `main`. A fix that is also needed on an older release is
ported to its maintenance branch (see *Patches for an older release*).

## Version numbers

The version is `x.y.z` (major, minor, patch), in the three `pom.xml` files and in
`web/package.json` with its lock file. The git hook `.githooks/pre-commit` raises the patch
version with every commit on the branches above; `scripts/setup-git.sh` switches it on (see
*Setting up a clone*).

- **A new minor or major version** is set by hand with `scripts/set-version.sh x.y.0` and
  committed; a version changed by hand is committed as it is. A commit that adds a database
  migration gets a reminder to raise the minor version.
- **A release** has the version that the hook counted for its commit: no separate release
  number is chosen by hand. The tag is `v<version>` with the version from `pom.xml`.
- **Database migrations** of a major release have their own range: 1.x numbers from V1 up to
  V99, 2.x from V100, 3.x from V200. A maintenance branch never takes a number from the range of a newer
  release (see [plan-release-2.0.md](docs/plan-release-2.0.md), *Database migrations*).

## Releasing

A release is a commit on `main` (or on a maintenance branch) that passed `scripts/ci-local.sh`,
with an annotated tag. Not every merge is a release: the maintainers decide which commit gets a
tag. A plan reaches `main` like this:

1. When `main` has moved on since the plan branch was made, merge it into the plan branch
   first (`git switch plan/<topic>`, `git merge main`) and solve the conflicts there; the
   version lines take the plan branch's side.
2. On the plan branch, set the version of the release as its last commit, e.g.
   `scripts/set-version.sh 3.10.0`, then `git add` the version files and commit (the hook keeps
   a version set by hand). For a release that is published (tagged), the same commit turns
   *Unreleased* in [CHANGELOG.md](CHANGELOG.md) into the version with its date, with the
   contributors from `scripts/release-contributors.sh <previous tag>`, and starts a new, empty
   *Unreleased*. Each contributor gets a line with what they contributed: an outside
   contributor with the pull requests, the maintainer with "everything not credited below" and
   the main items. The text of the GitHub release is that section.
3. Run `scripts/ci-local.sh` on that commit.
4. Merge into `main` without further changes: `git switch main`, then
   `git merge --no-ff plan/<topic>`. The merge has exactly the content that passed, so it needs
   no run of its own, and it keeps the version of step 2.
5. Push: `git push origin main`. A push of `main` to Forgejo also installs the build on the
   test server (job `deploy-test` in `.forgejo/workflows/ci.yml`).
6. Tag only when the maintainers decide that this commit is a release, usually after testing it
   on the test server. A version tag publishes a GitHub release and a container image
   (`.github/workflows/release.yml`). Nothing makes a tag automatically, and a plain `git push`
   takes no tags along. The pre-push hook checks the tag too:

```sh
V=$(sed -n '/<artifactId>buggywuggy-parent<\/artifactId>/{n;s#.*<version>\([^<]*\)</version>.*#\1#p;q;}' pom.xml)
git tag -a "v$V" -m "BuggyWuggy $V"
git push origin "v$V"
```

### A new major release

A major release is built on `develop/<major>` (see [plan-release-2.0.md](docs/plan-release-2.0.md)).
`main` is merged into it after every release of the old line, so `main` is always an ancestor
of `develop/<major>`. To release it:

1. Merge the last plan into `develop/<major>` and run `scripts/ci-local.sh` on the result.
2. Keep the old line: move its maintenance branch to the last commit of `main`
   (`git branch -f v1 main`) and push it.
3. Fast-forward `main` to `develop/<major>` (`git merge --ff-only develop/<major>`). All commits
   of the major release then appear on `main` as they were made, with their own versions, and
   no version conflict needs to be solved.
4. Push and tag as above. `develop/<major>` is then no longer used.

## Patches for an older release

Fixes for an older major release go to its maintenance branch, for example `v1` for 1.x:

1. `git switch v1`. Make the fix there, or cherry-pick it from `main` with `git cherry-pick -x
   <commit>` (`-x` notes where it came from). When the version lines conflict in a cherry-pick,
   keep the side of `v1`; the hook raises the version when you commit.
2. Avoid database changes on a maintenance branch. A new 1.x migration (say V29) would be
   missing from databases that already run 2.x, and Flyway only applies a lower number to
   them with `out-of-order`. When one cannot be avoided, decide first how the newer release
   handles it, for example with its own migration that does the same and checks whether the
   change is already there.
3. Run `scripts/ci-local.sh`, tag with the version from `pom.xml` and push the branch and the
   tag: `git push origin v1 "v$V"`.

A fix made on the maintenance branch first is cherry-picked to `main` in the same way, when it
applies there too. Builds of maintenance branches are not installed on the test server
automatically.
