# BuggyWuggy

BuggyWuggy is an open source, self-hosted issue tracker: a single jar with PostgreSQL as its
only dependency, and your project data on your own server.

Projects and issues with a full change history, Markdown, attachments, links and watchers;
kanban boards; full-text search and saved filters; e-mail notifications, mail to issue and
replies by mail; two-factor login and single sign-on (OpenID Connect); a REST API with API
tokens and webhooks; and import wizards for Bugzilla, Forgejo/Codeberg, GitHub, GitLab, Jira,
MantisBT, Redmine and Trac.

## Getting BuggyWuggy

- **Getting started:** [GETTING-STARTED.md](GETTING-STARTED.md) runs BuggyWuggy on your own
  machine in a few steps, with example projects to look around in.
- **Download:** the jar of every release, with its checksum and SBOMs, is on the
  [releases page](https://github.com/LibrePlan/BuggyWuggy/releases); a container image is
  `ghcr.io/libreplan/buggywuggy`. What changed in each release: [CHANGELOG.md](CHANGELOG.md).
- **Try it first:** the demo server at https://demo.buggywuggy.org (log in as demo / demo).
- **Install it:** follow the [installation guide](docs/installation.md).
- **Courses and support:** [Coderial BV](https://coderial.com) offers training and commercial
  support for BuggyWuggy.

## Documentation

- Features: [docs/features.md](docs/features.md)
- Getting started: [GETTING-STARTED.md](GETTING-STARTED.md)
- What changed in each release: [CHANGELOG.md](CHANGELOG.md)
- Installation guide: [docs/installation.md](docs/installation.md)
- User guide: [docs/user-guide.md](docs/user-guide.md)
- Single sign-on (OpenID Connect): [docs/single-sign-on.md](docs/single-sign-on.md)
- TaskWarrior urgency: [docs/taskwarrior.md](docs/taskwarrior.md)
- Scope and decisions: [docs/scope.md](docs/scope.md)
- Domain model: [docs/domain-model.md](docs/domain-model.md)
- Contributing, branches, versions and releases: [CONTRIBUTING.md](CONTRIBUTING.md)

## Requirements

- Java 25
- PostgreSQL 16 or newer
- Docker (optional) — for the development database and for running tests with Testcontainers

Maven and Node.js do not need to be installed: use the included wrapper (`./mvnw`); the
Maven build downloads its own Node.js for the web UI. For working on the UI itself, a local
Node.js 26 (e.g. via nvm) is convenient.

## Development setup

### Version numbers

The version is `x.y.z` (major, minor, patch) and is in the three `pom.xml` files and in
`web/package.json` (with its lock file); the login page
shows it with the commit the build was made from. The patch version goes up by one with every
commit, through a git hook in the repository. Switch the hooks on once per clone; this also
makes every push wait for a green `scripts/ci-local.sh` (see
[CONTRIBUTING.md](CONTRIBUTING.md#before-you-push-scriptsci-localsh-mandatory)):

```sh
scripts/setup-git.sh
```

Major and minor versions are set by hand, e.g. a new minor version for a database change:
`scripts/set-version.sh 0.2.0`, then commit; a version changed by hand is committed as it is.
When a commit adds a database migration without a new minor version, the hook reminds you.
`git commit --amend` keeps the version; `git commit --no-verify` skips the hook. The hook
counts on `main`, on `develop/*` (the development branch of a major release, such as
`develop/2.0`), on `plan/*` and on maintenance branches such as `v1`; other branches keep their
version. Branches, releases and patches for an older release: see
[CONTRIBUTING.md](CONTRIBUTING.md).

### 1. Database

**With Docker:**

```sh
docker compose up -d
```

**With a locally installed PostgreSQL:**

```sh
sudo -u postgres psql -c "create role buggywuggy login password 'buggywuggy'"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
sudo -u postgres psql -c "create database buggywuggy_test owner buggywuggy"
```

### 2. Run

```sh
./mvnw -pl server -am spring-boot:run      # -am also builds the web UI
```

The application, including the web UI, starts on <http://localhost:8080>; health check at
<http://localhost:8080/actuator/health>. The database schema is created automatically
by Flyway on startup.

On the first start without a configuration file, a template with all settings commented out
is written to `config/application.yml` in the working directory (`server/` with
`spring-boot:run`; ignored by git). Print it with `java -jar server/target/buggywuggy.jar
config-template`. See [Configuration file](docs/installation.md#configuration-file).

API documentation (OpenAPI / Swagger UI): <http://localhost:8080/api/docs>

### First-time setup

On a fresh installation the server log shows a **setup token**. Open
<http://localhost:8080>: the web UI asks for the token and creates the first system
administrator. Without a browser, the same works with `curl`:

```sh
# 1. Fetch a CSRF token (stored in cookies.txt)
curl -s -c cookies.txt http://localhost:8080/api/v1/auth/csrf
XSRF=$(awk '$6 == "XSRF-TOKEN" {print $7}' cookies.txt)

# 2. Create the administrator
curl -s -b cookies.txt -H "X-XSRF-TOKEN: $XSRF" -H 'Content-Type: application/json' \
  -d '{"setupToken": "<token from log>", "username": "admin", "displayName": "Administrator",
       "email": "admin@example.org", "password": "<at least 12 characters>"}' \
  http://localhost:8080/api/v1/setup/admin
```

For automated installations, set `BUGGYWUGGY_SETUP_TOKEN` to choose the token yourself.

Configuration via environment variables:

| Variable | Default |
|---|---|
| `BUGGYWUGGY_DB_URL` | `jdbc:postgresql://localhost:5432/buggywuggy` |
| `BUGGYWUGGY_DB_USER` | `buggywuggy` |
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` |
| `BUGGYWUGGY_PORT` | `8080` |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` — set to `true` when served over HTTPS |
| `BUGGYWUGGY_SETUP_TOKEN` | *(generated and logged)* |

### 3. Test

With Docker, tests start their own PostgreSQL 16 container:

```sh
./mvnw test
```

Without Docker, point the tests at a dedicated, disposable test database:

```sh
BUGGYWUGGY_TEST_TESTCONTAINERS=false \
BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy_test \
./mvnw test
```

### Continuous integration

`.forgejo/workflows/ci.yml` runs on every push and pull request in Forgejo Actions. It:

1. builds the server and the web UI and runs all tests (`./mvnw -B verify`), with
   Testcontainers as on a developer machine;
2. starts the built jar and checks that `web/src/api/schema.d.ts` matches its OpenAPI
   document, so a forgotten `npm run api:types` fails the build
   (`scripts/ci/check-api-types.sh`);
3. keeps `buggywuggy.jar` and the SBOMs (see [Building](#building)) as artifacts for 14 days
   (and the test reports when tests fail).

It needs a Forgejo runner with the label `docker` (the default of `forgejo-runner`), with
Actions enabled for the repository, whose jobs can use Docker: the tests and the check of
the API types each start a throwaway PostgreSQL container. The
runner downloads the actions from data.forgejo.org, Java 25 (Temurin), Node.js (through the
Maven build) and the npm and Maven packages, so it needs internet access.

### Local CI and manual tests

The same checks run on your own machine, before a push:

```sh
scripts/ci-local.sh          # build and test HEAD on a clean copy (a separate git worktree)
scripts/try-branch.sh        # start that jar with seed data on http://localhost:18080
scripts/try-branch.sh stop
```

`ci-local.sh` refuses a working tree with changes that are not committed, because they would
not be in the build. A commit that passes is marked in `.git/bw-ci-local/`, and its jar is kept
in `target/ci-local/<commit>/`. `try-branch.sh` always starts from an empty database
(PostgreSQL in Docker on port 55433) and loads `scripts/seed/base.sh`, plus
`scripts/seed/<topic>.sh` on a branch `plan/<topic>`. It prints the logins and the checklist
`docs/checklists/<topic>.md`. While building, `scripts/try-branch.sh --working-tree` starts
the jar of the working tree instead.

Running `ci-local.sh` before every push is mandatory: `scripts/setup-git.sh` (once per clone)
makes the pre-push hook refuse any branch or tag whose commit has not passed. Development
happens on branches; `main` only gets merges of a branch that passed, and refuses ordinary
commits. See [CONTRIBUTING.md](CONTRIBUTING.md#working-on-a-branch).

### Working on the web UI

The UI (`web/`) is React + TypeScript, built with Vite. With the server running on port 8080:

```sh
cd web
npm ci
npm run dev          # http://localhost:5173, with API calls forwarded to :8080
npm test             # unit tests
npm run api:types    # regenerate src/api/schema.d.ts from the running server's OpenAPI document
```

Set `BUGGYWUGGY_API_URL` to use a server on another address. To build only the server,
skipping the UI build: `./mvnw -Dskip.npm ...`.

## Building

```sh
./mvnw package
java -jar server/target/buggywuggy.jar
```

The build also makes a software bill of materials (SBOM) in CycloneDX JSON format, in two parts:

- `server/target/classes/META-INF/sbom/application.cdx.json`: the server and the Java libraries
  in the jar (made by the CycloneDX Maven plugin);
- `web/target/classes/META-INF/sbom/web.cdx.json`: the npm packages in the web UI, without the
  build tools (made by `npm run sbom` with `@cyclonedx/cyclonedx-npm`).

Both are in the jar as well (`META-INF/sbom/application.cdx.json`, and `META-INF/sbom/web.cdx.json`
inside `BOOT-INF/lib/buggywuggy-web-*.jar`), and the CI keeps them as the artifact `sbom`. They
list every component with its version, license and package URL, e.g. for licence checks or
vulnerability scanners such as Dependency-Track or Grype.

## License

BuggyWuggy is open source software, licensed under the
[GNU Affero General Public License v3.0 or later](LICENSE).
