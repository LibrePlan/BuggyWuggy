# BuggyWuggy

Guidance for coding assistants, and a short version for people. The full rules are in
[CONTRIBUTING.md](CONTRIBUTING.md); where this file and CONTRIBUTING.md differ, CONTRIBUTING.md
is right.

## Before anything else

- Once per clone: `scripts/setup-git.sh` (git hooks, and the checks below).
- Work on a branch (`plan/<topic>`, `issue/...`), never directly on `main`; the hooks refuse an
  ordinary commit on `main`, and a merge into `main` of a commit that has not passed.
- Every commit you push must have passed `scripts/ci-local.sh`: it builds and tests exactly that
  commit in a clean worktree, as CI does. The pre-push hook refuses a commit without a green
  run. Never use `--no-verify`.
- Never create or push a tag unless a maintainer asks for it: a version tag publishes a release
  (CONTRIBUTING.md, *Releasing*).

## Build and verify

- Run `./mvnw` from the root with Java 25. `server` depends on the `web` Maven module, so use `-pl server -am` when targeting it. Maven installs Node 26 under `web/node`; Vite writes `web/target/classes/static`, which ships inside `server/target/buggywuggy.jar`.
- For a local full-stack run: `docker compose up -d` starts only PostgreSQL; build with `./mvnw -DskipTests package`, then run `java -jar server/target/buggywuggy.jar`. Flyway migrates on startup; the first admin setup token is logged. Local config and data default to `config/` and `data/` relative to the process working directory.
- From `web/` with Node 26: `npm ci`, then `npm run dev` (port 5173, proxies `/api` to `BUGGYWUGGY_API_URL` or localhost:8080). Focus checks with `npm run typecheck` or `npm test -- src/lib/history.test.ts`; Vitest only discovers `src/**/*.test.ts` and runs in Node.
- Focus a Java test with `./mvnw -pl server -am -Dskip.npm -Dtest=ConfigTemplateTest -Dsurefire.failIfNoSpecifiedTests=false test`. `-Dskip.npm` skips the UI build and tests, so omit it for tests that need fresh bundled assets (`WebAppIntegrationTest`).
- CI (`.forgejo/workflows/ci.yml`) runs `BUGGYWUGGY_TEST_OIDC=mock ./mvnw -B -ntp verify` and `scripts/ci/check-api-types.sh`; `scripts/ci-local.sh` runs the same checks locally. Integration tests use real PostgreSQL 16 via Testcontainers; HTTP tests reuse `IntegrationTest` and `ApiClient`. Without Docker, set `BUGGYWUGGY_TEST_TESTCONTAINERS=false` and `BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy_test` (plus credentials if needed); use a disposable database because tests delete rows. Keep `BUGGYWUGGY_TEST_OIDC=mock` for SSO tests without Docker; the default is Keycloak in a container.

## Changes that span files

- Backend entrypoint: `org.buggywuggy.BuggyWuggyApplication`; frontend providers and routing start in `web/src/main.tsx` and `web/src/App.tsx`. Use `web/src/api/client.ts` for API calls (it handles session cookies and CSRF); `web/src/api/types.ts` aliases generated schema types.
- After changing the API contract, run the updated backend and run `npm run api:types` from `web/` (`BUGGYWUGGY_API_URL` defaults to localhost:8080). Commit the regenerated `web/src/api/schema.d.ts`, not hand edits: CI regenerates it from `/api/openapi` and checks the diff. `OpenApiConfiguration` makes response fields required; use `@ApiNullable` for fields present with a null value. Request schemas ending in `Request` and `IssueQuery` are exempt from the required-field rule.
- Add schema changes as new Flyway migrations in `server/src/main/resources/db/migration`; Hibernate validates rather than creating the schema. Take the next number after the highest one on `main` (3.x uses V200 and up), and renumber when `main` gets that number first. Never use Flyway's `out-of-order`, and never change a migration that is on `main`. Add the new version to the list in `UpgradeFrom1xTest`. `deploy/buggywuggy-deploy` can roll back the jar, not applied migrations.
- For new administrator settings, update `server/src/main/resources/config-template.yml` alongside the built-in defaults; `ConfigTemplateTest` checks coverage. The user and install guides in `docs/` also ship in the in-app Help menu; `HelpDocs.Guide` controls which files are shown.
- UI texts go in all eight files `web/src/locales/<language>.json` (i18next), server messages, mail templates and process templates in every language that has a `server/src/main/resources/i18n/messages_<language>.properties`, and the example projects in all `server/src/main/resources/example-data/<language>/examples.yaml`; `TranslationsTest` fails when a key or an example is missing in one language. The help guides in `docs/` are written in English; their translations are updated before a release ([docs/translating.md](docs/translating.md)).
- The git hook `.githooks/pre-commit` raises the patch version (all three POMs plus `web/package*.json`) only on `main`, `plan/*`, `develop/*` and `v<major>`; on any other branch, such as the branch of a pull request, it leaves the version alone. Unstaged edits in those files block the auto-bump. Use `scripts/set-version.sh <x.y.z>` for an intentional version change. New migrations trigger a minor-version reminder, not a requirement.

## Conventions

- New source files in this repository (Java, TypeScript, shell scripts) start with the AGPL header used by the files next to them.
- An action that is not available is shown disabled, with a circled "?" (`HelpHint`) that explains why; it is never hidden.
- Call BuggyWuggy "open source software", not "free software".
- A feature or a change that users notice adds a line under *Unreleased* in `CHANGELOG.md`, in the same branch. In a release's *Contributors*, every contributor gets what they contributed, not only a name (CONTRIBUTING.md, *Releasing*).
- A feature or a change in behaviour comes with: a plan in `docs/plan-<topic>.md`, a checklist for manual testing in `docs/checklists/<topic>.md`, seed data in `scripts/seed/<topic>.sh` (used by `scripts/try-branch.sh`), and, where it fits, a place in the story of the example projects.
