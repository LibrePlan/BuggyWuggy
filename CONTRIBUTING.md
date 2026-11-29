# Contributing to BuggyWuggy

How the BuggyWuggy repository is organised: its branches, version numbers and releases, and how a
patch reaches an older release. Setting up a development machine, building and testing are in the
[README](README.md#development-setup); adding or changing a translation is in
[Translating BuggyWuggy](docs/translating.md).

## Branches

| Branch | What it is | Version |
|---|---|---|
| `main` | The current release line (now 2.x). Releases are tagged here. | counts on with every commit |
| `v1`, `v2`, ... | Maintenance of an older major release: only fixes. | counts on from its last release |
| `develop/<major>` | Development of the next major release, e.g. `develop/2.0`, while `main` still holds the previous one. | counts on |
| `plan/<topic>` | One plan of a major release, made from `develop/<major>` and merged back into it. One at a time. | counts on from where it was made |
| `issue/...` and other branches | Issue branches and pull requests to the official repository. | keeps its version |

Pull requests from outside go to `main`. A fix that is also needed on an older release is
ported to its maintenance branch (see *Patches for an older release*).

## Version numbers

The version is `x.y.z` (major, minor, patch), in the three `pom.xml` files and in
`web/package.json` with its lock file. The git hook `.githooks/pre-commit` raises the patch
version with every commit on the branches above; switch it on once per clone with
`git config core.hooksPath .githooks`.

- **A new minor or major version** is set by hand with `scripts/set-version.sh x.y.0` and
  committed; a version changed by hand is committed as it is. A commit that adds a database
  migration gets a reminder to raise the minor version.
- **A release** has the version that the hook counted for its commit: no separate release
  number is chosen by hand. The tag is `v<version>` with the version from `pom.xml`.
- **Database migrations** of a major release have their own range: 1.x numbers from V1 up to
  V99, 2.0 from V100. A maintenance branch never takes a number from the range of a newer
  release (see [plan-release-2.0.md](docs/plan-release-2.0.md), *Database migrations*).

## Releasing

A release is a commit on `main` (or on a maintenance branch) that passed `scripts/ci-local.sh`,
with an annotated tag:

```sh
V=$(sed -n '/<artifactId>buggywuggy-parent<\/artifactId>/{n;s#.*<version>\([^<]*\)</version>.*#\1#p;q;}' pom.xml)
git tag -a "v$V" -m "BuggyWuggy $V"
git push origin main "v$V"
```

A push of `main` to Forgejo also installs the build on the test server (job `deploy-test` in
`.forgejo/workflows/ci.yml`).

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
4. Tag and push as above. `develop/<major>` is then no longer used.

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
