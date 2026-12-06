# Getting started with BuggyWuggy

BuggyWuggy running on your own machine, with three example projects to look around in. For a
real installation (a service, HTTPS, mail, backups), follow the
[installation guide](docs/installation.md) afterwards.

## What you need

- **Java 25** (a JDK when you build from source; `java -version` shows it).
- **Docker**, for PostgreSQL. Or a PostgreSQL 16 or newer of your own, with an empty database
  and a user that owns it.
- A web browser.

## 1. Start PostgreSQL

```sh
docker run -d --name buggywuggy-db -p 5432:5432 \
    -e POSTGRES_DB=buggywuggy -e POSTGRES_USER=buggywuggy -e POSTGRES_PASSWORD=buggywuggy \
    postgres:16
```

This database is for trying BuggyWuggy out: its password is not a secret, and its data is gone
when you remove the container (`docker rm -f buggywuggy-db`).

## 2. Get BuggyWuggy

BuggyWuggy is one file, `buggywuggy.jar`. Either:

- **download** `buggywuggy-<version>.jar` from the
  [releases page](https://github.com/LibrePlan/BuggyWuggy/releases) (the example projects are in
  releases from 3.10 on), or
- **build** it from the source, with the newest features:

  ```sh
  git clone https://github.com/LibrePlan/BuggyWuggy.git buggywuggy
  cd buggywuggy
  ./mvnw package -DskipTests
  ```

  The jar is then `server/target/buggywuggy.jar`. Maven and Node.js need not be installed: the
  build downloads what it needs.

## 3. Start it

```sh
export BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy
export BUGGYWUGGY_DB_USER=buggywuggy
export BUGGYWUGGY_DB_PASSWORD=buggywuggy
java -jar buggywuggy.jar
```

(Use the path of your jar, such as `server/target/buggywuggy.jar`.) The first start creates the
database tables. BuggyWuggy keeps its files in `data/` and writes a configuration template to
`config/`, both in the current directory. It is ready when the log shows
`Started BuggyWuggyApplication`.

## 4. Create the first administrator

Further up, the log shows a one-time **setup token**:

```
  BuggyWuggy has not been set up yet.
  Create the first administrator using this setup token:

      3f6c…
```

Open http://localhost:8080. On the **Welcome to BuggyWuggy** page, enter the token, a
username, your name, an e-mail address and a password of at least 12 characters. Leave
**Add example projects** on, choose **Create administrator**, and log in.

## 5. Look around in the example projects

The examples tell one story over the last two weeks, in the language of the welcome page:

- **Example project (`EX`)**: a customer mails that the confirmation of the contact form does
  not arrive. `EX-1` was made from that mail: open it for the answers to the customer and the
  customer's replies, the comments, and the time spent against the project's budget. The
  project's **Board** has a column *Review* with two statuses of this project's own.
- **Example with tests (`TEST`)**: test cases for the contact form and their runs on a release
  candidate. One run failed: it is the problem of `EX-1`.
- **Example with processes (`PROC`)**: work in steps that run side by side, such as the
  onboarding of a new employee and the purchase of a laptop that the budget manager rejected.
  Open the **Processes** tab of the project.

Also try **Issues** in the top bar (search and filters) and **Reports** on a project page. The
example people (Robin, Tess, Daan, …) cannot log in, and no e-mail is sent for anything in the
examples. When you are done, remove them under **Administration → Import → Example projects**;
you can add them again there.

## Next

- [User guide](docs/user-guide.md): working with projects, issues, boards, tests and processes.
  It is also in BuggyWuggy itself, under **Help**.
- [Installation guide](docs/installation.md): running BuggyWuggy for real, with configuration,
  e-mail, single sign-on, backups and upgrades.
- [Features](docs/features.md): everything BuggyWuggy can do.

## Supporting BuggyWuggy

The website of BuggyWuggy is [buggywuggy.org](https://buggywuggy.org).

BuggyWuggy is open source software, and developing and supporting it takes time. If you find it
useful, and certainly when you use it in production, please support the project with a donation
through [Open Collective](https://opencollective.com/buggywuggy). Thank you!
