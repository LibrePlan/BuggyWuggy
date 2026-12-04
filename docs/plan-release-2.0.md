# Release 2.0: order of work, branches and local CI

Status: done, released as 2.0.0 (2026-11-27) · Last updated: 2026-11-26 · See also: [plan-time-tracking.md](plan-time-tracking.md), [plan-processes.md](plan-processes.md), [plan-test-runs.md](plan-test-runs.md)

How the plans for 2.0 are built one by one, on a separate development branch, each tested by hand on a local machine before anything is pushed to the server.

## What is in 2.0

In this order, each as its own plan branch:

| # | Plan branch | Contents | Plan |
|---|---|---|---|
| 1 | `plan/time-tracking` | time per comment, cost rates, budgets | [plan-time-tracking.md](plan-time-tracking.md) |
| 2 | `plan/assignee-groups` | assignee group, Take and Release, for all issues | [plan-processes.md](plan-processes.md), *Assigning to a group* |
| 3 | `plan/issue-visibility` | per-issue access check `ISSUE_VISIBLE` everywhere | [plan-processes.md](plan-processes.md), *Hidden steps* |
| 4 | `plan/tests` | test cases and test runs | [plan-test-runs.md](plan-test-runs.md) |
| 5 | `plan/processes` | definitions, run engine, process view, test steps, `resolution.successful` | [plan-processes.md](plan-processes.md) |

The workflow editor ([proposal-workflow-editor.md](proposal-workflow-editor.md)) is not part of 2.0. When it is picked up, it has to keep `resolution.successful` and the auto-resolve rules of tests and processes working.

The permission scheme editor ([proposal-permission-schemes.md](proposal-permission-schemes.md)) is not part of 2.0 either. Until it exists, the new project permissions of 2.0 (`MANAGE_BUDGET`, `VIEW_RESTRICTED_ISSUES`, `MANAGE_TESTS`, `MANAGE_PROCESSES`) are granted to the role *Administrators* only, and the web interface cannot give them to anyone else.

A plan is **delivered** when its branch is merged into the 2.0 branch after a green local CI run and a manual test. The next plan starts only after that.

## Branches

```
main ──●──●──●──●──────●──●── 1.x (1.4.13, 1.4.14, ...)
        \               \  (main is merged into develop/2.0 regularly)
develop/2.0 ──●─────────●───●──────── 2.0.x
               \       /     \
   plan/time-tracking ●       plan/assignee-groups ...
```

- **`develop/2.0`** is made once from `main` and gets version `2.0.0` (`scripts/set-version.sh 2.0.0`). It is pushed to Forgejo only, not to GitHub, until 2.0 is released.
- **Plan branches** are made from `develop/2.0` and merged back into it. One plan branch at a time.
- **`main`** stays the 1.x line: fixes and small features go there as now, and are released as 1.4.x. After every 1.x release, `main` is merged into `develop/2.0`, so the branches do not drift apart.
- **Release of 2.0:** `v1` is moved to the last 1.x commit of `main` and continues as the 1.x maintenance branch; its commits count on with the version hook. `main` is then fast-forwarded to `develop/2.0` (`main` is an ancestor of it, because `main` is merged into `develop/2.0` after every 1.x release), so all 2.0 commits appear on `main` with their own versions. The release is tagged with the version the hook counted (2.0.13 or later), not a version set by hand. See [CONTRIBUTING.md](../CONTRIBUTING.md).

### Version numbers

- The pre-commit hook bumps the patch version on `main`, on `develop/*`, on `plan/*` and on maintenance branches such as `v1`. A plan branch counts on from `develop/2.0`.
- A merge of `main` into `develop/2.0` keeps the 2.0 version: the version lines conflict, and the 2.0 side wins (`scripts/set-version.sh` to the next 2.0.x).

### Database migrations

1.x and 2.0 both add migrations in the same period. With the same numbers they would collide (two different `V29`). Therefore:

- **1.x on `main`** keeps numbering on from V29.
- **2.0 starts at V100:** V100 time tracking, V101 assignee groups, V102 per-issue visibility, V103 tests, V104 processes. The plans reserve these numbers instead of V29 to V31.
- A database upgraded from 1.x runs its own V29+ migrations first and the V100+ ones when it moves to 2.0. Flyway then applies them in order, without `outOfOrder`.
- After a merge of `main` into `develop/2.0` with a new 1.x migration, existing *development* databases of 2.0 are behind on a lower number. The local try script always starts from an empty database, so this only affects long-lived developer databases: recreate them, or run once with `spring.flyway.out-of-order=true`.

## CI: local first, then the server

The goal: what you test by hand is exactly what Forgejo CI builds later, and nothing reaches the server that did not pass locally.

### `scripts/ci-local.sh`

Runs the same checks as `.forgejo/workflows/ci.yml`, on a clean copy of a commit:

1. Takes a commit (default `HEAD`) and refuses when the working tree has uncommitted changes (they would not be in the build).
2. Checks the commit out into a temporary git worktree under `target/ci-local/`, so local changes and old build output cannot influence the result.
3. Runs `./mvnw -B -ntp verify -Pperformance` with `BUGGYWUGGY_TEST_OIDC=mock`: the tests of the server, plus the speed tests (JUnit tag `performance`, e.g. `IssueVisibilityPerformanceTest`), which take minutes and are left out of a plain `verify`.
4. Runs the API types drift check. This step moves from `ci.yml` into `scripts/ci/check-api-types.sh`, which both `ci.yml` and `ci-local.sh` call. The two cannot drift apart.
5. On success: keeps the jar as `target/ci-local/<commit>/buggywuggy.jar`, writes the log next to it, and marks the commit as green in `.git/bw-ci-local/<commit>`. On failure: the log and the failing test reports, and no mark.

`scripts/ci-local.sh check <commit>` exits 0 when that commit is marked green. The pre-push hook uses it (see below).

### `scripts/try-branch.sh`

Starts the jar of a green commit for a manual test:

- PostgreSQL in Docker on port 55433 with an empty database, and the server on <http://localhost:18080>;
- loads the seed data of the current plan from `scripts/seed/<plan>.sql` (users with passwords, projects and issues that show the new feature);
- prints the logins and the path of the checklist `docs/checklists/<plan>.md`;
- `scripts/try-branch.sh stop` stops both.

By default it uses the jar of `HEAD` from `ci-local.sh`; without that jar, it tells you to run `ci-local.sh` first.

### Push gate

The pre-push hook already supports `bwflow.requireCi` and `bwflow.ciCheck`. It gets two small extensions:

- **A check per remote:** `bwflow.ciCheck.<remote>` before `bwflow.ciCheck`. Then `origin` (Forgejo) can use the local check while the fork keeps the check against Forgejo CI (`bw-issue ci-ok`).
- **The ref is passed** to the check command as a second argument, so the local check can apply only to `develop/*` and `plan/*`.

Set up once per clone:

```sh
git config bwflow.requireCi "kwoot origin"
git config bwflow.ciCheck.origin "scripts/ci-local.sh check"
```

A push of `develop/2.0` or a plan branch to Forgejo then only goes through for commits that passed `ci-local.sh`. Forgejo CI runs again on the server as now. `deploy-test` stays limited to `main`, so 2.0 is not installed on bw-t.

### The cycle per plan

1. `git switch -c plan/<topic> origin/develop/2.0`
2. Build, with commits.
3. `scripts/ci-local.sh`: build and all tests on a clean copy.
4. `scripts/try-branch.sh`: test by hand with the seed data and the checklist.
5. `git push origin plan/<topic>`: allowed because step 3 was green; Forgejo CI runs.
6. Merge into `develop/2.0` (locally and on Forgejo).

## Implementation steps

0. **Infrastructure,** on `develop/2.0` before the first plan:
   - the branch with version 2.0.0;
   - `scripts/ci/check-api-types.sh`, used by `ci.yml`;
   - `scripts/ci-local.sh` and `scripts/try-branch.sh`;
   - the pre-push extensions and the version hook for `develop/*`;
   - the development section of `README.md`.
1. to 5. The plans in the order of the table, each with its seed data and checklist.
6. **Release:** upgrade test from a 1.x database with data (all V29+ and V100+ migrations), documentation, release notes, merge into `main`.

## Open points

- **Time tracking in 1.x.** Time tracking touches nothing of the other plans and could also be released earlier as 1.5 from `main`. This plan puts it in 2.0.

## Decisions

Taken on 2026-11-26:

1. **2.0 contains** time tracking, assignee groups, per-issue visibility, tests and processes, in that order. The workflow editor is a later plan.
2. **A separate development branch** `develop/2.0`; plan branches start from it and merge back into it.
3. **Local CI before the server:** pushes of 2.0 branches to Forgejo need a green local run of the same checks.
4. **A passed test resolves its process step** with resolution *Done*, also when the test case has no auto-resolve.
5. **`resolution.successful`** (true for *Fixed* and *Done*) decides whether a resolution counts as done or as a rejection, instead of fixed names.
6. **Hidden steps count in budget totals,** but show no details to people who may not see them.
7. **Per-issue visibility is general:** restricted issues with a list of viewers (users and groups) and the permission `VIEW_RESTRICTED_ISSUES`. Processes use it for hidden steps. See *Restricted issues* in [plan-processes.md](plan-processes.md).
8. **Speed of `ISSUE_VISIBLE`:** a partial index on restricted issues, indexes on viewers and assignee groups, and a test with 100,000 issues that fails when the issue queries get more than 20 % slower.
9. **New permissions only through *Administrators* in 2.0** (2026-11-26): who else holds them is decided later, with a permission scheme editor ([proposal-permission-schemes.md](proposal-permission-schemes.md)), not with an extra project role per permission.
