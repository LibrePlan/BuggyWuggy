# BuggyWuggy Installation Guide

This guide explains how to install, configure, run, back up and upgrade a BuggyWuggy server.

> **Status:** BuggyWuggy is in early development. It is fine for trying out and for small
> internal use. Released versions are on the
> [releases page on GitHub](https://github.com/LibrePlan/BuggyWuggy/releases); you can also
> build it from source. Administration is partly done through the REST API (see
> [Administration](#administration)).

## Contents

1. [Overview](#overview)
2. [Requirements](#requirements)
3. [Preparing the database](#preparing-the-database)
4. [Getting BuggyWuggy](#getting-buggywuggy)
   - [Downloading a release](#downloading-a-release)
   - [Building from source](#building-from-source)
5. [Configuration](#configuration)
   - [Attachment storage](#attachment-storage)
     - [Moving attachments by hand](#moving-attachments-by-hand)
   - [E-mail](#e-mail)
   - [Issues from e-mail](#issues-from-e-mail)
   - [Two-factor login](#two-factor-login)
   - [Keys for secrets](#keys-for-secrets)
   - [Single sign-on](#single-sign-on)
6. [Running BuggyWuggy](#running-buggywuggy)
7. [First-time setup](#first-time-setup)
8. [Running as a service (systemd)](#running-as-a-service-systemd)
9. [HTTPS with a reverse proxy](#https-with-a-reverse-proxy)
10. [Running in a container](#running-in-a-container)
    - [Running on Kubernetes](#running-on-kubernetes)
11. [Administration](#administration)
    - [Storage](#storage)
    - [Languages](#languages)
    - [Importing from other trackers](#importing-from-other-trackers)
    - [Example projects](#example-projects)
    - [Donation](#donation)
12. [Backup and restore](#backup-and-restore)
13. [Upgrading](#upgrading)
    - [Automatic deployment to a test server](#automatic-deployment-to-a-test-server)
14. [Monitoring](#monitoring)
15. [Troubleshooting](#troubleshooting)

## Overview

BuggyWuggy is a single Java application (one `.jar` file) that contains both the server and
the web interface. It stores its data in PostgreSQL, and the files attached to issues in a data
directory on disk. It needs no other services: no search engine, no message queue and no cache.

```
 Browser ──HTTPS──> reverse proxy (nginx, Apache, Caddy …) ──HTTP──> BuggyWuggy (:8080) ──> PostgreSQL
```

- The database schema is created and upgraded automatically when the application starts.
- Search uses PostgreSQL's built-in full-text search. There is no separate index that needs
  rebuilding.
- Login sessions are stored in PostgreSQL. A restart does not log users out, and several
  instances can share one database.

## Requirements

| Component | Version | Notes |
|---|---|---|
| Java | 25 | Only a Java runtime is needed to *run* BuggyWuggy; building also needs the JDK. |
| PostgreSQL | 16 or newer | The `pg_trgm` extension must be available (it is part of the standard PostgreSQL packages). |
| Operating system | Any that runs Java 25 | These instructions use Linux. |
| Memory | 1 GB RAM for the application | More for large installations. |

To **build** from source you also need Git and internet access. Maven and Node.js do not need to
be installed: the included Maven wrapper (`./mvnw`) downloads Maven, and the build downloads its
own copy of Node.js for the web interface.

## Preparing the database

Create a database user and a database owned by that user. Choose your own password:

```sh
sudo -u postgres psql -c "create role buggywuggy login password 'choose-a-strong-password'"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
```

BuggyWuggy creates all tables itself on first start. It also enables the `pg_trgm` extension.
If the database user is not allowed to create extensions, enable it once as a superuser:

```sh
sudo -u postgres psql -d buggywuggy -c "create extension if not exists pg_trgm"
```

### Trying it out with Docker

For a quick test you can start PostgreSQL with Docker instead. The repository contains a
`compose.yaml` that starts PostgreSQL 16 with user, password and database all set to
`buggywuggy`:

```sh
docker compose up -d
```

Do not use these default credentials in production.

## Getting BuggyWuggy

BuggyWuggy is one file, `buggywuggy.jar`. Download it from a release, or build it yourself.

### Downloading a release

Each version is published on the
[releases page on GitHub](https://github.com/LibrePlan/BuggyWuggy/releases). A release has:

| File | Contents |
|---|---|
| `buggywuggy-<version>.jar` | BuggyWuggy itself: server and web interface. |
| `buggywuggy-<version>.jar.sha256` | The SHA-256 checksum of the jar. |
| `buggywuggy-<version>-server.cdx.json`, `buggywuggy-<version>-web.cdx.json` | The SBOMs (CycloneDX): the libraries in the server and the web interface. |

Download the jar and its checksum, check the jar, and install it under its usual name:

```sh
sha256sum -c buggywuggy-<version>.jar.sha256
sudo install -D -m 644 buggywuggy-<version>.jar /opt/buggywuggy/buggywuggy.jar
```

Every release is built and tested from its version tag (`v<version>`) in the repository, so its
source code is that tag.

### Building from source

```sh
git clone <repository-url> buggywuggy
cd buggywuggy
./mvnw package -DskipTests
```

The result is a single file: `server/target/buggywuggy.jar`. Copy it to the server, for
example to `/opt/buggywuggy/buggywuggy.jar`.

Running the tests (`./mvnw package` without `-DskipTests`) also needs Docker, because the tests
start their own PostgreSQL container. See the README for running tests without Docker.

## Configuration

BuggyWuggy is configured with environment variables or a [configuration file](#configuration-file):

| Variable | Default | Description |
|---|---|---|
| `BUGGYWUGGY_DB_URL` | `jdbc:postgresql://localhost:5432/buggywuggy` | JDBC URL of the database. |
| `BUGGYWUGGY_DB_USER` | `buggywuggy` | Database user. |
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` | Database password. **Always set this in production.** |
| `BUGGYWUGGY_PORT` | `8080` | HTTP port the application listens on. |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | How long an idle login stays valid, e.g. `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Set to `true` when users reach BuggyWuggy over HTTPS (recommended). The session cookie is then only sent over HTTPS. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(random, written to the log)* | Fixed token for first-time setup. Useful for automated installations. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relative to the working directory) | Directory for attachment files (unless they are [stored in S3](#attachment-storage)), uploaded backups and, unless they are given otherwise, the [keys for secrets](#keys-for-secrets). It is created if needed and must be writable by BuggyWuggy. Use an absolute path in production, e.g. `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | Where attachment files are stored: `file` (in the data directory) or `s3` (in S3-compatible object storage); see [Attachment storage](#attachment-storage). |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | Largest file that can be attached, e.g. `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Largest total size of the files in one upload. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Where users get the source code, shown under Help → About. The AGPL requires offering the source of the version you run: point it at your own repository if you changed BuggyWuggy. |
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | The most issues an issue list as PDF or ODT may have; see [Reports](#reports). |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | The most time entries a time report may have. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | With single sign-on: who may log in with a password (`all`, `system-admins`, `none`); see [Single sign-on](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: every user logs in with a code from an authenticator app besides the password; see [Two-factor login](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | The name authenticator apps show with the code, e.g. `BuggyWuggy ACME` when users have several installations. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY`, `BUGGYWUGGY_STORAGE_KEY` | *(the files in `<data directory>/secrets/`)* | The keys for secrets in the database, in Base64; see [Keys for secrets](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Create a missing key for secrets when that loses nothing (a new installation). Set to `false` where the disk is not kept, e.g. on [Kubernetes](#running-on-kubernetes); BuggyWuggy then does not start without the keys. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Write a [configuration file template](#configuration-file) on the first start when there is none. Set to `false` in containers. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Download the xkcd comic of the donation text on the login page once from imgs.xkcd.com (see [Donation](#donation)). `false`: BuggyWuggy never contacts xkcd.com, and the login page shows only the comic's attribution. |
| `BUGGYWUGGY_DONATION_SITE` | `https://donate.buggywuggy.org` | The donation site: its `/start` passes the browser on to Open Collective, and `/codes/<reference>` holds the signed donation codes (see [Donation](#donation)). |
| `BUGGYWUGGY_DONATION_CODE_FETCH` | `true` | Fetch the donation code of a donation an administrator started from the donation site by itself. `false`: BuggyWuggy never contacts the donation site; enter the code by hand. |
| `BUGGYWUGGY_SUPPORT_ADDRESS` | `sales@coderial.com` | Where **Help → Support and training** mails requests for paid services and training (Coderial BV). |

**Values from files (`_FILE`).** Every `BUGGYWUGGY_…` variable can also be given as the same
name with `_FILE`: the path of a file that holds the value, such as a mounted Kubernetes or
Docker secret. For example `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. One line
break at the end of the file is ignored. This keeps passwords out of the environment of the
process and out of `docker inspect`. When both `BUGGYWUGGY_X` and `BUGGYWUGGY_X_FILE` are set,
`BUGGYWUGGY_X` is used and the log warns; a `_FILE` that cannot be read stops BuggyWuggy at
start-up. (Spring Boot's own `spring.config.import=configtree:/run/secrets/` works as well.)

Because BuggyWuggy is a Spring Boot application, any standard Spring Boot setting can also be
given as an environment variable. One that is useful behind a reverse proxy:

| Variable | Recommended value | Description |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Trust the `X-Forwarded-*` headers of your reverse proxy, so the application knows the original scheme (HTTPS) and host. Only set this when BuggyWuggy can **only** be reached through the proxy. |

Login protection is built in: after 5 failed login attempts for the same username from the
same address, further attempts are refused for 15 minutes, and so are all logins from an
address with 50 failed attempts for any usernames (settings `buggywuggy.security.login-throttle.*`).
Behind a reverse proxy this depends on the proxy passing the real address of the client; see
[HTTPS with a reverse proxy](#https-with-a-reverse-proxy).

### Configuration file

Instead of environment variables you can use a configuration file in YAML. Every setting has
a name in the file. BuggyWuggy reads the file from one of these places:

- a location you give with `--spring.config.additional-location=file:<path>` or the
  environment variable `SPRING_CONFIG_ADDITIONAL_LOCATION=file:<path>`, for example
  `/etc/buggywuggy/application.yml`;
- otherwise `config/application.yml` or `application.yml` in the working directory (the
  directory BuggyWuggy is started from).

**Template.** When BuggyWuggy starts and finds no configuration file, it writes one with every
setting, its default value and an explanation, all commented out. It goes to the location
given with `--spring.config.additional-location` if there is one (prefix the location with
`optional:`, as in `optional:file:/etc/buggywuggy/application.yml`, so BuggyWuggy may start
while the file does not exist yet), otherwise to `config/application.yml` in the working
directory. The log names the file. It is readable for its owner and group only, and an
existing file is never overwritten. When BuggyWuggy may not write there, for example under
systemd (see below), the log says so and BuggyWuggy starts normally. You can always print the
template yourself, without starting BuggyWuggy:

```sh
java -jar buggywuggy.jar config-template > application.yml
```

To change a setting, remove the `#` in front of it and in front of the keys it belongs to,
keep the indentation, and restart BuggyWuggy. Lines starting with `##` are explanations. Set
`BUGGYWUGGY_CONFIG_GENERATE=false` to stop BuggyWuggy from writing the template.

**Which file is used.** **Administration → E-mail** shows the configuration file BuggyWuggy
actually read, under *Configuration file*.

**File or environment variable.** Set each setting in one place: in the file or as an
environment variable, not both. When a setting is in both places, which one is used differs
per setting.

Example:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/buggywuggy
    username: buggywuggy
    password: choose-a-strong-password
buggywuggy:
  data-dir: /var/lib/buggywuggy
  base-url: https://bugs.example.org
  mail:
    host: smtp.example.org
    port: 587
    username: bugs@example.org
    password: the-mail-password
    security: starttls
    from: "BuggyWuggy <bugs@example.org>"
```

The file contains passwords: make it readable only for root and the `buggywuggy` group
(`chmod 640`, `chown root:buggywuggy`).

**TaskWarrior urgency.** The coefficients of the urgency calculation are set under
`buggywuggy.taskwarrior.urgency`; see [TaskWarrior urgency](taskwarrior.md#configuration).

### Attachment storage

By default, attached files are stored in the data directory, under `attachments/`. They can
be stored in a bucket of an S3-compatible object store instead: AWS S3, or another service
with the S3 API, self-hosted or not (the tests run against
[Garage](https://garagehq.deuxfleurs.fr)). Use object storage when the server has no
persistent disk of its own (a container platform), or to keep large attachments off the
server's disk. The database stays in PostgreSQL either way.

| Setting | Environment variable | Default | Description |
|---|---|---|---|
| `buggywuggy.attachment-storage.type` | `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | `file`: in `<data directory>/attachments/`. `s3`: in the bucket below. |
| `buggywuggy.attachment-storage.s3.bucket` | `BUGGYWUGGY_S3_BUCKET` | *(none)* | The bucket. It must exist; BuggyWuggy does not create it. |
| `buggywuggy.attachment-storage.s3.prefix` | `BUGGYWUGGY_S3_PREFIX` | `attachments/` | Put in front of every object name, so the bucket can hold other things too. May be empty. |
| `buggywuggy.attachment-storage.s3.endpoint` | `BUGGYWUGGY_S3_ENDPOINT` | *(AWS S3)* | The address of an S3-compatible service, e.g. `https://s3.example.org`. |
| `buggywuggy.attachment-storage.s3.region` | `BUGGYWUGGY_S3_REGION` | *(see below)* | The region, e.g. `eu-central-1`. Self-hosted services usually have a fixed name, such as `garage` for Garage. |
| `buggywuggy.attachment-storage.s3.path-style-access` | `BUGGYWUGGY_S3_PATH_STYLE_ACCESS` | `false` | `true`: address the bucket as `<endpoint>/<bucket>` instead of `<bucket>.<endpoint>`. Most self-hosted services need `true`. |
| `buggywuggy.attachment-storage.s3.access-key-id` | `BUGGYWUGGY_S3_ACCESS_KEY_ID` | *(see below)* | The access key. |
| `buggywuggy.attachment-storage.s3.secret-access-key` | `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` | *(see below)* | The secret of the access key. Better given as a file with `BUGGYWUGGY_S3_SECRET_ACCESS_KEY_FILE` (see [Configuration](#configuration)). |
| `buggywuggy.backup.s3-prefix` | `BUGGYWUGGY_S3_RESTORE_PREFIX` | `restore/` | Where an uploaded backup waits until it is restored, in the same bucket; see [From the web interface](#from-the-web-interface). |

Settings that are left empty fall back to the defaults of the AWS SDK, so the standard AWS
environment variables work as well: `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY`,
`AWS_REGION`, and `AWS_ENDPOINT_URL_S3` (or `AWS_ENDPOINT_URL`) for the endpoint. Without
credentials in the settings or the environment, the SDK also tries the AWS profile
(`~/.aws/credentials`) and the role of an EC2 instance, ECS task or EKS pod. Without a region
anywhere, `us-east-1` is used.

For AWS S3, with the credentials of an instance role:

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: acme-buggywuggy
      region: eu-central-1
```

For a self-hosted service:

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: buggywuggy
      endpoint: https://s3.example.org
      region: garage
      path-style-access: true
      access-key-id: the-access-key-id
      secret-access-key: the-secret-access-key
```

BuggyWuggy checks at startup that it can reach the bucket with these settings, and stops with
a message that says what is wrong when it cannot (no such bucket, access denied, wrong region).

**From the web interface.** The S3 settings can also be entered under
**Administration → Storage**, and the attachments moved there from the data directory (and
back) while BuggyWuggy keeps running; see [Storage](#storage). A setting given in the
configuration file or as an environment variable wins over the page, and when
`buggywuggy.attachment-storage.type` (`BUGGYWUGGY_ATTACHMENT_STORAGE`) is set, the page does not
move the attachments: then move them [by hand](#moving-attachments-by-hand).

**The bucket.** Keep it private: BuggyWuggy serves every file itself, after checking that the
user may see the issue. The access key needs these permissions on the bucket (in AWS IAM
terms): `s3:ListBucket` (for the check at startup; without it a missing file reads as "access
denied" rather than "not found"), and `s3:GetObject`, `s3:PutObject`, `s3:DeleteObject` and
`s3:AbortMultipartUpload` on the objects under the prefix. Files larger than 8 MB are uploaded
in parts; when an upload breaks off, BuggyWuggy aborts it, but a lifecycle rule that removes
incomplete multipart uploads after a day or so is a good safeguard against leftovers after a
crash.

**The data directory is still needed** with object storage, for the
[keys for secrets](#keys-for-secrets) in `secrets/` unless they are given as variables, and as
a cache. On a platform without a persistent disk, give the keys as variables (see
[Running on Kubernetes](#running-on-kubernetes)).

#### Moving attachments by hand

When the storage type is set in the configuration file or the environment (as on Kubernetes),
or to move to another bucket: the objects have the same names as the files under
`<data directory>/attachments/` (`<prefix><xx>/<key>`), so a copy is all it takes. Stop
BuggyWuggy, copy the files, switch the setting and start it again, for example:

```sh
sudo systemctl stop buggywuggy
aws s3 sync /var/lib/buggywuggy/attachments/ s3://acme-buggywuggy/attachments/
# set BUGGYWUGGY_ATTACHMENT_STORAGE=s3 and the bucket settings, then:
sudo systemctl start buggywuggy
```

Add `--endpoint-url https://s3.example.org` for a service other than AWS S3 (`rclone sync`
works as well). Moving back works the same way, in the other direction. Then run **Check the
attachments** under **Administration → Storage**: it lists every attachment that is missing in
the new place. Alternatively, make a [backup](#from-the-web-interface) before switching and
restore it afterwards.

### E-mail

BuggyWuggy sends e-mail notifications about issues (see the
[User Guide](user-guide.md#e-mail-notifications)). Without `buggywuggy.mail.host`, no mail is
sent. The settings, in the configuration file or as environment variables:

| Setting | Environment variable | Default | Description |
|---|---|---|---|
| `buggywuggy.base-url` | `BUGGYWUGGY_BASE_URL` | `http://localhost:8080` | The address users open BuggyWuggy at. Links in mails point here. **Set this when you use mail.** |
| `buggywuggy.mail.host` | `BUGGYWUGGY_MAIL_HOST` | *(empty: no mail)* | SMTP server. |
| `buggywuggy.mail.port` | `BUGGYWUGGY_MAIL_PORT` | `587` | SMTP port: usually 587 with `starttls`, 465 with `ssl`, 25 for a local relay. |
| `buggywuggy.mail.security` | `BUGGYWUGGY_MAIL_SECURITY` | `starttls` | `starttls` (required, not optional), `ssl` or `none`. |
| `buggywuggy.mail.username` | `BUGGYWUGGY_MAIL_USERNAME` | *(empty: no login)* | SMTP login. |
| `buggywuggy.mail.password` | `BUGGYWUGGY_MAIL_PASSWORD` | | SMTP password. |
| `buggywuggy.mail.from` | `BUGGYWUGGY_MAIL_FROM` | `BuggyWuggy <buggywuggy@localhost>` | Sender of the mails. Many mail servers only accept their own addresses here. |
| `buggywuggy.mail.quiet-period` | | `60s` | Changes by one person to one issue are combined into one mail once nothing happened for this long… |
| `buggywuggy.mail.max-delay` | | `5m` | …but a mail is never held back longer than this. |
| `buggywuggy.mail.max-attempts` | | `8` | Attempts to send a mail before it counts as failed. The waiting time doubles after each attempt (1, 2, 4 … minutes, at most an hour). |
| `buggywuggy.mail.retention` | | `30d` | Sent and failed mails are kept this long, then removed. |
| `buggywuggy.mail.timeout` | | `30s` | Time-out for connecting to and talking with the mail server. |
| `buggywuggy.mail.poll-interval` | | `10s` | How often waiting notifications and mails are processed. |
| `buggywuggy.mail.cleanup-cron` | | `0 17 3 * * *` | When old mails are removed (cron: second, minute, hour, day, month, weekday). |

Mails are first stored in the database and then sent by a background job, so a mail server
that is down does not slow BuggyWuggy down, and no mail is lost by a restart. Several
BuggyWuggy instances can share one database; each mail is sent once.

After changing the settings, restart BuggyWuggy and use **Send test mail** on the
**Administration → E-mail** page.

### Issues from e-mail

BuggyWuggy can read mailboxes over IMAP and make an **unassigned issue** of every mail, in the
project of that mailbox. There can be several mailboxes, each for one project (e.g.
`support@` into SUP and `feedback@` into FEEDBACK); they are checked one after the other, and a
mailbox that cannot be reached does not hold up the others. They are set in the configuration
file only; **Administration → E-mail** shows them, with the last check, errors and the last 50
mails that were handled.

```yaml
buggywuggy:
  inbound-mail:
    poll-interval: 2m
    mailboxes:
      - name: support
        host: imap.example.org
        username: support@example.org
        password: the-imap-password
        project: SUP
      - name: feedback
        host: imap.example.org
        username: feedback@example.org
        password: the-other-password
        project: FEEDBACK
        accept: donor-proof
```

| Setting (per mailbox) | Default | Description |
|---|---|---|
| `name` | | A name of your own, for the log and the overview. Must be unique. |
| `host`, `port` | `993` | IMAP server. |
| `security` | `ssl` | `ssl` (port 993), `starttls` (port 143, required) or `none`. |
| `username`, `password` | | IMAP login. |
| `folder` | `INBOX` | The folder that is read. |
| `processed-folder` | `Processed` | Where handled mail is moved to. Created when missing. |
| `spam-folder` | `Spam` | Where refused mail is moved to. Created when missing. |
| `project` | | The key of the project the issues go into. |
| `issue-type` | `Task` | The issue type of new issues. |
| `accept` | `anyone` | `anyone`, or `donor-proof`: only mail with a valid donor proof, as **Help → Send feedback** sends it; other mail is spam. |
| `address` | the username, if it is an e-mail address | Where answers come back: the Reply-To of external comments. |
| `max-attachment-size` | `10MB` | Larger files are left out (the description says which). |
| `timeout` | `30s` | Time-out for the IMAP server. |

`buggywuggy.inbound-mail.poll-interval` (default `2m`) sets how often the mailboxes are checked.
Several BuggyWuggy instances that share a database never make two issues of one mail, but let
only one of them read the mailboxes.

**What becomes of a mail.** The subject becomes the summary, and the **whole text** the
description, so that nothing is lost: plain text is kept as it was written (Markdown characters
are escaped), an HTML-only mail is converted to text, and below it is who sent it and when.
Files become attachments. The sender becomes the reporter: an existing account with that e-mail
address, or else an inactive placeholder named after the address, so that you see who it was.
Mails of the feedback form get the issue type of the feedback (*Bug* or *Feature*) and the label
`feedback`. Mail is **never deleted**: after handling it is moved to the processed folder.

**Mail that is not an issue.** Automatic mail (out-of-office replies, mailing lists, mail with
`Auto-Submitted`) and mail from the mailbox's own address are ignored, so that BuggyWuggy cannot
start a mail loop. With `accept: donor-proof`, mail without a valid, unexpired donor proof is
spam: it is moved to the spam folder and logged as `spam from … removed`. Each mail is handled
once (by its Message-ID), also when moving it failed; a mail that cannot be handled stays in the
folder and is tried again at the next check.

**Answering by e-mail.** On an issue that came by mail, a comment is **internal** by default:
only people in BuggyWuggy see it. Choose **Reply to …** above the comment field to make it
**external**: it is then also mailed to the sender, as an answer to the original mail, with the
mailbox's `address` as Reply-To. External comments are marked *Sent by e-mail*; editing one
later does not send it again. Sending needs the mail server of the previous section.

**Answers.** When the sender answers, the answer becomes a comment on the same issue, shown
indented right below the external comment it answers (marked *Reply by e-mail*). An answer is
recognised by the Message-ID of the mail it answers (In-Reply-To / References), or else by the
issue key in the subject (`[SUP-12]`), and only when it comes from the issue's sender; mail from
anyone else becomes a new issue. Answers need no donor proof: they answer a mail of ours. The
text the answer quoted (from "On … wrote:" or the like, or `>` lines at the end) is kept apart,
under **Show quoted text**. Files become attachments of the issue. **An answer to a closed issue
reopens it.**

**New issue from an answer.** When an answer raises something new, **New issue from this
answer** in the comment's menu makes an issue of its own of it, with a summary, project, type and
description to fill in. The sender becomes its reporter and its e-mail contact, it gets the
answer's files, and the two issues are linked (*split to* / *split from*). As a **copy** the
answer stays, marked *Split off into …*; **moved**, the answer and its files leave the original
issue, which takes the permission to delete all comments.

All of this is logged under `org.buggywuggy.inbound-mail`:

```bash
journalctl -u buggywuggy | grep "Inbound mail"
```

### Two-factor login

With `BUGGYWUGGY_TWO_FACTOR=true` (or `buggywuggy.security.two-factor.enabled: true` in the
configuration file) every user logs in with a second factor: after the password, a 6-digit code
from an authenticator app on their phone (TOTP, RFC 6238), such as Aegis, FreeOTP, Google
Authenticator or Microsoft Authenticator. It applies to all users, administrators included.

- **Setting it up.** A user who has no second factor yet goes through a wizard right after the
  password at the next login: scan the QR code with the app, enter the code the app shows to
  check that it works, and save the 10 **recovery codes**. Each recovery code logs in once
  instead of a code from the app, for when the phone is not at hand. They are shown only
  then; BuggyWuggy keeps only their hashes.
- **Switching it on** ends every login made without a second factor: users log in again, and
  go through the wizard. Switching it off again keeps the users' second factors; they are used
  again when it is switched back on.
- **Lost phone.** An administrator opens the user under **Administration → Users** and
  clicks **Reset two-factor login**. This removes the secret and the recovery codes and logs
  the user out everywhere; the next login starts the wizard again. Only system
  administrators can reset it for a system administrator. When the last system administrator
  has lost both phone and recovery codes, remove the second factor in the database:
  `delete from user_two_factor where user_id = (select id from user_account where username = 'admin');`
  (and the same for `user_recovery_code`).
- **Clock.** The codes depend on the time: keep the server's clock synchronised (NTP, e.g.
  `timedatectl set-ntp true`). Codes from 30 seconds before or after are accepted too; every
  code works only once.
- **Wrong codes** count as failed logins (see the login protection above): after 5, the user
  has to wait 15 minutes and start again with the password. A login waits at most 5 minutes
  for the code.
- **The key.** The secrets are stored encrypted in the database (AES-256-GCM), with the
  two-factor key; see [Keys for secrets](#keys-for-secrets). Back it up; without it every user
  has to set up two-factor login again, after an administrator reset theirs.
- **Scripts and the REST API** log in like the web interface (`POST /api/v1/auth/login`, then
  `POST /api/v1/auth/two-factor` with `{"code": "123456"}`), so with two-factor login on,
  unattended scripts cannot log in.
- **Single sign-on** logins do not ask for this second factor; enforce MFA at the identity
  provider instead.

### Keys for secrets

Some secrets are stored encrypted in the database (AES-256-GCM), so that a copy of the database,
such as a backup, does not give them away. Each kind has its own key of 32 random bytes:

| Key | Encrypts | Variable | File in `<data directory>/secrets/` |
|---|---|---|---|
| Two-factor | The secrets of [two-factor login](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | The secrets that sign [webhook](#webhooks) calls | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| AI server | The API key of the AI server | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |
| Storage | The S3 secret set under [Administration → Storage](#storage) | `BUGGYWUGGY_STORAGE_KEY` | `storage.key` |
| Import | The token of a [server migration](#a-whole-server), while it is kept | `BUGGYWUGGY_IMPORT_KEY` | `import.key` |

BuggyWuggy takes each key from the first of these places that has it:

1. the variable, with the key in Base64 (44 characters);
2. the variable with `_FILE`, e.g. `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: the path of a file with
   the key, either the 32 bytes themselves or Base64 text;
3. the file in `<data directory>/secrets/`.

A value that is set but unusable (no Base64, not 32 bytes, an unreadable file) stops
BuggyWuggy at start-up; it never falls back to the next place. **Administration → Backup**
shows where each key comes from, never the key itself.

**A new installation** gets its keys in `<data directory>/secrets/` at the first start,
readable only for the BuggyWuggy user. With `BUGGYWUGGY_SECRETS_GENERATE=false` it does not:
then the keys must be given, and BuggyWuggy does not start without them. The storage and
import keys are the exception: they came later, so without them BuggyWuggy starts anyway (an
installation that upgrades with three keys keeps working). Without the storage key only the S3
secret cannot be set on the **Administration → Storage** page; give the secret as
`BUGGYWUGGY_S3_SECRET_ACCESS_KEY` then, or add the key. Without the import key the token of a
server migration is kept in memory only, so it is asked for again after a restart.

**A missing or changed key stops BuggyWuggy.** BuggyWuggy records a fingerprint (SHA-256) of
each key in the database. When a key is later missing or different, or when the database holds
secrets but the key that encrypted them is gone, BuggyWuggy does not start, and the log says
which key and where it looked. It never makes a new key in that case: the secrets encrypted
with the old one would be lost. Give the original key back (from a backup of the `secrets`
directory or of the Kubernetes Secret). Only when it is truly lost: remove the secrets it
encrypted and the recorded fingerprint, and start again, for example for the two-factor key:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(for the webhook key: `update webhook set active = false, secret_encrypted = ''::bytea;` and
give each webhook a new secret; for the AI server key: `delete from application_setting where
key = 'ai-server.api-key';` and enter the API key again; for the storage key: `delete from
application_setting where key = 'storage.s3.secret';` and enter the S3 secret again; for the
import key: `update import_migration set token_encrypted = null;` and enter the tokens of
running server migrations again).

**Generating the keys** without starting BuggyWuggy, e.g. for Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

The first writes `two-factor.key`, `webhook.key`, `ai-server.key`, `storage.key` and `import.key` into `bw-secrets/`
(never overwriting a file); the second prints `BUGGYWUGGY_TWO_FACTOR_KEY=…` lines instead.

**Moving an installation** to another place, such as Kubernetes, without losing second-factor
logins, webhook secrets and the AI server's API key: on the old server, as the BuggyWuggy user
and with its environment, print the keys it uses now:

```sh
java -jar buggywuggy.jar secrets export --format env --data-dir /var/lib/buggywuggy
java -jar buggywuggy.jar secrets export --out bw-secrets/ --data-dir /var/lib/buggywuggy
```

Keep the keys apart from the database backups, readable only for those who manage
BuggyWuggy.

### Single sign-on

BuggyWuggy can let users log in through an OpenID Connect identity provider, such as
Keycloak, Microsoft Entra ID, Authentik, Google Workspace, GitLab or Forgejo, optionally
creating accounts and synchronising groups. It is configured in the configuration file; see
[docs/single-sign-on.md](single-sign-on.md) for all settings, examples per provider and
troubleshooting.

## Running BuggyWuggy

```sh
export BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy
export BUGGYWUGGY_DB_USER=buggywuggy
export BUGGYWUGGY_DB_PASSWORD=choose-a-strong-password
export BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy
java -jar /opt/buggywuggy/buggywuggy.jar
```

On first start the database schema is created, and a [configuration file](#configuration-file)
template is written to `config/application.yml` in the working directory. When the log shows
`Started BuggyWuggyApplication`, open `http://<server>:8080` in a browser.

## First-time setup

A new installation has no users. The first administrator is created with a one-time
**setup token**, so that nobody else can claim the installation before you do.

1. Find the token in the application log:

   ```
   ==========================================================================
     BuggyWuggy has not been set up yet.
     Create the first administrator using this setup token:

         3f6c…

   ==========================================================================
   ```

   If you set `BUGGYWUGGY_SETUP_TOKEN`, use that value instead.

2. Open BuggyWuggy in the browser. It shows the **Welcome to BuggyWuggy** page.
3. Enter the setup token, a username, your full name, an e-mail address and a password of at
   least 12 characters.
4. Leave **Add example projects** on to get three small example projects (`EX`, `TEST` and
   `PROC`) in the language of the page: a customer's e-mail, tests and processes, dated over
   the last two weeks, with example people who cannot log in. No e-mail is sent for them. You
   can remove them, or add them later, under **Administration → Import → Example projects**.
5. Choose **Create administrator** and log in with the new account.

This first account is a *system administrator* and a member of the groups `administrators` and
`users`. After setup the token can no longer be used.

## Running as a service (systemd)

There are templates for the service and its settings, with instructions at the top:

- the unit: [docs/systemd/buggywuggy.service](systemd/buggywuggy.service), installed as
  `/etc/systemd/system/buggywuggy.service`;
- the settings: [docs/systemd/buggywuggy.env](systemd/buggywuggy.env), installed as
  `/etc/buggywuggy/buggywuggy.env` (only readable for root: it contains the database
  password).

Install them as root, from the directory with the jar and both templates:

```sh
useradd --system --home /opt/buggywuggy --shell /usr/sbin/nologin buggywuggy
install -d -m 755 -o root -g root /opt/buggywuggy
install -m 644 -o root -g root buggywuggy.jar /opt/buggywuggy/buggywuggy.jar
install -d -m 750 -o buggywuggy -g buggywuggy /var/lib/buggywuggy
install -d -m 750 -o root -g buggywuggy /etc/buggywuggy
install -m 600 -o root -g root buggywuggy.env /etc/buggywuggy/buggywuggy.env
```

Edit `/etc/buggywuggy/buggywuggy.env`: at least the database password and
`BUGGYWUGGY_BASE_URL`. Without a reverse proxy, set `BUGGYWUGGY_SECURE_COOKIES=false` and
remove `SERVER_FORWARD_HEADERS_STRATEGY`. For mail settings, also create the
[configuration file](#configuration-file) in the same directory, with all settings commented
out:

```sh
java -jar /opt/buggywuggy/buggywuggy.jar config-template \
  | install -m 640 -o root -g buggywuggy /dev/stdin /etc/buggywuggy/application.yml
```

The service cannot create it on its own first start: the whole file system is read-only for
it, except the data directory `/var/lib/buggywuggy`. The template also keeps BuggyWuggy away
from home directories, devices and kernel settings (`systemd-analyze security buggywuggy`
rates it 3.0, "OK").

Start it and follow the log (this is also where the setup token appears):

```sh
install -m 644 -o root -g root buggywuggy.service /etc/systemd/system/buggywuggy.service
systemctl daemon-reload
systemctl enable --now buggywuggy
journalctl -u buggywuggy -f
```

If you put the jar or the data elsewhere, change the paths in both files. `-Xmx1g` in
`ExecStart` is the most memory Java may use for BuggyWuggy itself.

## HTTPS with a reverse proxy

Run BuggyWuggy behind a reverse proxy that handles TLS, and let it listen only on localhost or
an internal network. There are ready-to-use templates, with instructions at the top:

- nginx: [docs/reverse-proxy/nginx.conf](reverse-proxy/nginx.conf)
- Apache httpd 2.4: [docs/reverse-proxy/apache.conf](reverse-proxy/apache.conf)

Replace `bugs.example.org`, the certificate paths and the port of BuggyWuggy (`8080`). Both
templates redirect HTTP to HTTPS (except for Let's Encrypt's `/.well-known/acme-challenge/`),
pass the original host and scheme in `X-Forwarded-*` headers, allow uploads up to the default
`BUGGYWUGGY_MAX_UPLOAD_SIZE` of 200 MB (change both together) and wait up to 5 minutes for
large attachments. Strict-Transport-Security is in the templates but commented out: enable it
once HTTPS works.

Then set in `/etc/buggywuggy/buggywuggy.env`:

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Only set `SERVER_FORWARD_HEADERS_STRATEGY=framework` when BuggyWuggy can **only** be reached
through the proxy: it makes BuggyWuggy trust the `X-Forwarded-*` headers, and `Forwarded`.

**The proxy must set these headers itself.** BuggyWuggy takes the client's address from the
first value of `X-Forwarded-For`, and uses it to limit failed logins. A proxy that only adds to
a header the client sent (nginx `$proxy_add_x_forwarded_for`, Apache's default) lets a client
choose its own address, and so try passwords without limit. Both templates therefore replace
`X-Forwarded-For` and remove `Forwarded`, `X-Forwarded-Prefix` and `X-Forwarded-Ssl` sent by
clients. If you wrote your own proxy configuration, or used the templates of BuggyWuggy 2.0.14
or older, check that it does the same.

BuggyWuggy must be served at the root of a host name (`https://bugs.example.org/`). Serving
it under a sub-path such as `https://example.org/bugs/` is not supported yet.

## Running in a container

Every release is published as a container image for amd64 and arm64:

```sh
docker pull ghcr.io/libreplan/buggywuggy:3.11
```

| Tag | Points to |
|---|---|
| `3.11.0` | Exactly that release. Use this for production, and change it on purpose to upgrade. |
| `3.11` | The newest release of 3.11: bug fixes only. |
| `3` | The newest release of 3. |
| `latest` | The newest release. |

The image holds the jar of the release (`/opt/buggywuggy/buggywuggy.jar`) on Eclipse Temurin
25 (JRE), runs as an unprivileged user (uid 10001, group 0), listens on port 8080, and keeps its
data in `/var/lib/buggywuggy` (`BUGGYWUGGY_DATA_DIR`, a volume). It writes no configuration
template: configure it with [environment variables](#configuration), and passwords with
`_FILE` from a mounted secret. The Java heap is at most 75% of the container's memory limit.
Its source is [`container/Dockerfile`](../container/Dockerfile); `scripts/build-image.sh`
builds the same image from a jar of your own.

A quick start with Docker, with PostgreSQL in another container:

```sh
docker network create buggywuggy
docker run -d --name buggywuggy-db --network buggywuggy \
    -e POSTGRES_DB=buggywuggy -e POSTGRES_USER=buggywuggy -e POSTGRES_PASSWORD=choose-a-password \
    -v buggywuggy-db:/var/lib/postgresql/data postgres:16
docker run -d --name buggywuggy --network buggywuggy -p 8080:8080 \
    -e BUGGYWUGGY_DB_URL=jdbc:postgresql://buggywuggy-db:5432/buggywuggy \
    -e BUGGYWUGGY_DB_PASSWORD=choose-a-password \
    -v buggywuggy-data:/var/lib/buggywuggy ghcr.io/libreplan/buggywuggy:3.11
docker logs -f buggywuggy
```

The log shows the setup token for the [first-time setup](#first-time-setup) at
`http://localhost:8080`. The volume `buggywuggy-data` holds the attachments and the
[keys for secrets](#keys-for-secrets): keep it, and back it up with the database. Commands of
BuggyWuggy run in the image as well, for example
`docker run --rm ghcr.io/libreplan/buggywuggy:3.11 secrets generate --format env`.

### Running on Kubernetes

BuggyWuggy runs in a container like any Java service. On Kubernetes, and on other platforms
where the disk of a container is lost at a restart, mind where its state is:

| What | Where on Kubernetes |
|---|---|
| The database | A PostgreSQL outside the pod (a managed database or an operator), see [Requirements](#requirements). |
| Settings | Environment variables from a ConfigMap; passwords from a Secret with [`_FILE`](#configuration). |
| [Keys for secrets](#keys-for-secrets) | A Secret, made once with `secrets generate`. **Not** created by BuggyWuggy: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Attachments, uploaded backups to restore | A bucket in [S3-compatible object storage](#attachment-storage) (recommended), or the data directory on a PersistentVolumeClaim. |
| Temporary files | `/tmp`, an `emptyDir`; with S3 it holds the working copy of a backup during a restore. |

The repository has two examples, with ConfigMap, Deployment, Service and Ingress:

- [`docs/kubernetes/buggywuggy-s3.yaml`](kubernetes/buggywuggy-s3.yaml): attachments in a
  bucket, **no volume**: the pod keeps nothing that a restart may not lose;
- [`docs/kubernetes/buggywuggy.yaml`](kubernetes/buggywuggy.yaml): attachments on a
  PersistentVolumeClaim, when there is no object storage.

**1. The image.** The examples use `ghcr.io/libreplan/buggywuggy` (see
[Running in a container](#running-in-a-container)) with a release tag such as `3.11.0`: set the
release you want, and change it to upgrade. With your own registry, build and push the image
with `scripts/build-image.sh <jar> registry.example.org/buggywuggy:3.11.0`.

**2. The database.** Create the database and its user as in
[Preparing the database](#preparing-the-database), including the `pg_trgm` extension, and put
the password in a Secret:

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. The keys.** Generate them once, keep a copy in a safe place, and put them in a Secret:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Moving an existing installation: use `secrets export --out bw-secrets/` on the old server
instead (see [Keys for secrets](#keys-for-secrets)), and move the data with a
[backup and restore from the web interface](#from-the-web-interface).

**4. The bucket** (with `buggywuggy-s3.yaml`). Create a bucket and an access key that may read,
write, delete and list in it, and put the secret of the key in a Secret:

```sh
kubectl create secret generic buggywuggy-s3 --from-literal=secret-access-key='the-secret'
```

Attachments go under `attachments/` and uploaded backups under `restore/` in the bucket; see
[Attachment storage](#attachment-storage) for the settings, also for AWS with a role of the pod
instead of a key.

**5. Apply** the example after changing the image, the host name (`bugs.example.org`), the
address of the database, and the S3 settings or the size of the volume:

```sh
kubectl apply -f buggywuggy-s3.yaml
kubectl logs deployment/buggywuggy -f
```

The pod gets the keys and the passwords as files (`BUGGYWUGGY_…_FILE`), so they are not in its
environment. The startup probe gives the database migrations of an upgrade up to
ten minutes. The log shows the setup token for the [first-time setup](#first-time-setup);
or set `BUGGYWUGGY_SETUP_TOKEN` (from a Secret) for an automated installation.

**Behind the Ingress.** The example sets `SERVER_FORWARD_HEADERS_STRATEGY=framework` and
`BUGGYWUGGY_SECURE_COOKIES=true`; the Ingress terminates HTTPS. Only do this when BuggyWuggy
can be reached through the Ingress alone, and check that the Ingress controller replaces
`X-Forwarded-For` instead of adding to what the client sent (ingress-nginx does so unless
`use-forwarded-headers` is on); see [HTTPS with a reverse proxy](#https-with-a-reverse-proxy).
`proxy-body-size` lets large backups through for a restore; `/tmp` needs room for the largest
backup (`sizeLimit` in the example).

**One replica.** Run one pod, with the `Recreate` strategy. A restore puts only the pod that
runs it into maintenance: a second pod would go on answering, and writing, during the restore.
With a volume, `ReadWriteOnce` allows one pod anyway. Sessions, mails, scheduled jobs and (with
S3) attachments and uploaded backups are outside the pod, so a restarted pod continues where the
previous one stopped.

**Upgrading** is changing the image tag. The new pod migrates the database at start-up; make a
database backup first, as in [Upgrading](#upgrading).

**Changing settings.** BuggyWuggy reads the ConfigMap and the Secrets at start-up only: after
`kubectl apply` of a changed ConfigMap or Secret, start a new pod with
`kubectl rollout restart deployment/buggywuggy`. (A changed image or Deployment starts a new pod
by itself.)

**The bucket at start-up.** With S3, BuggyWuggy checks the bucket when it starts and does not
start without it: object storage that runs in the same cluster on a volume of one node (as
local-path does) keeps BuggyWuggy down while that node is away.

**Backups.** Back up the database with your PostgreSQL tooling, and the bucket (versioning or
replication of the object storage) or the volume (snapshots); or download a complete backup
under **Administration → Backup**. Keep the Secret with the keys apart from them.

## Administration

Users with the global permission *Administer BuggyWuggy* (by default the group
`administrators`) see **Administration** in the top bar. It has these pages:

- **Users**: find, create and edit users. On a user's page you can change the name and
  e-mail, deactivate the account, set a new password and change group memberships. Only
  system administrators can create or manage other system administrators.
  - New users are added to the group `users`.
  - Deactivated users cannot log in, but their name stays on their issues and comments.
    BuggyWuggy does not delete users.
  - Setting a password or deactivating a user logs that user out everywhere.
  - **Reset two-factor login** makes the user set up a new second factor at the next login;
    see [Two-factor login](#two-factor-login).
- **Groups**: create, rename and delete groups and manage their members. The built-in groups
  `administrators` and `users` cannot be renamed or deleted.
- **Global permissions**: which groups may administer BuggyWuggy, create projects and browse
  users.
- **Permission schemes** and **Project roles**: what each role may do in the projects; see
  *Permission schemes* in the [User Guide](user-guide.md#permission-schemes).
- **Board**: the default board: the columns, swimlanes and number of days resolved issues stay,
  for every project that has no columns of its own. A new installation has *To Do*,
  *In Progress* and *Done*, one per status category. Project administrators can give their
  project columns of its own; see *The board* in the [User Guide](user-guide.md#the-board).
- **Time tracking**: the **currency** of budgets, rates and costs (an ISO 4217 code such as
  `EUR`; for display only, changing it converts no amounts) and the **hours per day**, how many
  hours `1d` means when people enter time (default 8; it only affects how input is read, booked
  time is stored in minutes). Budgets and cost rates are set per project by its budget
  managers; see *Time tracking* in the [User Guide](user-guide.md#time-tracking).
- **Reports**: the organisation name, logo and paper size of PDF and ODT reports; see
  [Reports](#reports).
- **E-mail**: the mail server status with **Send test mail** and the configuration file in
  use, the mail templates, the languages mails are available in, and mails that could not be
  sent. A language can be enabled or disabled, made the default, added and deleted; the
  default language cannot be disabled or deleted. Failed mails can be sent again or discarded.
- **Import**: copy the issues of another issue tracker into BuggyWuggy; see
  [Importing from other trackers](#importing-from-other-trackers).
- **Webhooks**: post what happens to issues to another program; see [Webhooks](#webhooks).
- **Process templates**: the library offered under *From template…* in every project; see
  [Process templates](#process-templates).
- **Storage**: where the attachments are; test the connection, the S3 settings, move the
  attachments between the data directory and S3, and check them; see [Storage](#storage).
- **Backup**: download a complete backup, or restore one; see
  [From the web interface](#from-the-web-interface).
- **Donation**: support the project; see [Donation](#donation).

### Storage

**Administration → Storage** shows where the attachments are (the data directory or S3
object storage), how many there are and their size, and the free space on disk.

**Test the connection** writes a small file, reads it back and deletes it, with the saved
settings, and shows each step with its time, or the error as the storage gave it (no such
bucket, access denied, wrong region).

**S3 settings.** Bucket, prefix, endpoint, region, path-style access, access key and its
secret, as in [Attachment storage](#attachment-storage). Saving tests them first: settings that
do not work are not saved. The secret is stored encrypted with the storage
[key for secrets](#keys-for-secrets) and never shown again; without that key the secret cannot
be stored here (give it as `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` then). A setting given in the
configuration file or as an environment variable is shown but cannot be changed, with a "?"
that says where it comes from. While the attachments, or old copies of them, are in S3, the
bucket cannot be changed to one that does not have them.

**Moving the attachments** from the data directory to S3, or back:

1. Fill in and save the S3 settings (for a move to S3), and test them.
2. Click **Move to S3** (or **Move to the data directory**). A background job copies every
   attachment and checks each copy with its SHA-256 checksum; BuggyWuggy keeps running, and
   attachments added or deleted meanwhile are taken along. The page shows the progress; the job
   can be cancelled, and continues by itself after a restart.
3. When everything is copied, BuggyWuggy switches to the other storage in one step: new
   attachments go there, and reading falls back to the old storage for anything not found.
4. The old copies stay. Run **Check the attachments** and then **Remove the old copies**. Until
   you do, **Move** back copies only what was added since.

An attachment that is missing, or whose copy has another checksum (the original is damaged),
stops the move before the switch; the page lists them with their issue. Nothing is switched
then, and you can fix them and move again: what was copied already is skipped.

Not possible during a restore or an import, and a restore waits for a move. When the storage
type is set in the configuration file or the environment (`BUGGYWUGGY_ATTACHMENT_STORAGE`, as on
Kubernetes), the page does not move: see [Moving attachments by hand](#moving-attachments-by-hand).

**Check the attachments** compares every attachment of the database with the storage: present
and of the right size, and with **Also compare the SHA-256 checksums** also the contents (reads
every file, so slower). It changes nothing; the page lists what is wrong.

**A restore keeps the storage settings** of the installation it restores on, never those of
the backup: a test installation restored from a production backup does not start writing into
the production bucket. The attachments of the backup are stored in the current storage.

### Reports

Users can export test scripts, test reports, issue lists, issues, time and release notes as
PDF or ODT; see *Exporting and printing* in the
[User Guide](user-guide.md#exporting-and-printing). **Administration → Reports** sets what
every report has in common:

- **Organisation**: the name at the top of every page, next to the logo. A new installation
  has *BuggyWuggy*; leave it empty to show no name.
- **Logo**: top left on every page. A new installation has the BuggyWuggy logo. **Upload logo**
  replaces it with your own: a PNG or JPEG of at most 512 KB, shown at most 10 mm high and
  60 mm wide. Use an image with a transparent or white background, at least 300 pixels high
  for sharp prints. **Remove logo** leaves the logo out; **Use the BuggyWuggy logo** brings
  back the default (an update of BuggyWuggy may bring a newer version of it).
- **Paper size**: *Automatic* takes Letter for users whose browser language is from the United
  States or Canada (`en-US`, `fr-CA`, …) and A4 for everyone else. Choose *A4* or *Letter* to
  use one size for everybody.
- **Sample**: a one-page PDF or ODT to check the header, footer and paper.

The footer of every page says who made the report when, the page number, and *Made with
BuggyWuggy, open source software*. While the installation supports the project with a donation
(see [Donation](#donation)), it adds *This organisation supports the project with a donation.
Thank you!*; otherwise it adds `buggywuggy.org`.

Every report holds only what its user may see on the screens: restricted issues the user
cannot see are left out, and costs are only shown to the budget managers of the project.

Two limits keep large reports from slowing down the server; a report over a limit is refused
with a message that says how many there are:

| Variable | Default | Meaning |
|---|---|---|
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | The most issues in an issue list. |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | The most time entries in a time report. |

Reports are made with the Noto fonts, which cover Latin, Greek and Cyrillic script. **PDF/A**
(PDF/A-2b, for archiving) can be chosen when exporting a PDF; it embeds the fonts and a colour
profile and is a little larger.

### Languages

BuggyWuggy comes in **English** and **Dutch**: the web interface, the messages of the server,
the mail templates and the process templates. The help guides are written in English; a
chapter that has been translated is shown in the user's language, with a switch to the English
text, and a note when the translation is older than the English chapter (see
*The help guides* in [Translating BuggyWuggy](translating.md)).

Every user reads BuggyWuggy in one language, picked in this order:

1. the language in their [profile](user-guide.md#your-profile), when that language is enabled;
2. otherwise the first enabled language of their browser (`nl-BE` matches `nl`);
3. otherwise the **default language** of the installation.

Before logging in, the login page follows the browser and has a small language menu; the
choice is kept in that browser. Mails have no browser: they are in the profile language, or
in the default language. Scripts with an [API token](#automating-with-the-rest-api) get
messages in the language of the token's user.

On **Administration → E-mail → Languages** you enable and disable languages, choose the
default one and add new ones. The table shows per language what is translated: the web
interface, the server messages, and the mail templates (built in, or written by an
administrator). A language can be enabled before the web interface is translated into it,
for example to write mail templates in it; the interface is then shown in English, with dates
and numbers in that language. Names that administrators type, such as issue types, statuses,
priorities and project roles, are not translated: they are shown as they were typed.

A new translation is added as files, without changing code; see
[Translating BuggyWuggy](translating.md).

### Mail templates

Every mail BuggyWuggy sends has a template per language, which administrators can change on
**Administration → E-mail**: issue created, updated, assigned, status changed, comment added,
attachment added, issue deleted, the test mail, and three for processes: *Your turn*, *Process
escalated* and *Process completed* (with the keywords `{{process.name}}`, `{{process.key}}`,
`{{process.url}}` and `{{process.reason}}`). BuggyWuggy comes with templates in English
and Dutch. Users get mails in the language of their profile; when that language is not
enabled, or has no template, the default language is used.

A template has a subject and a body in HTML. **Keywords** between double braces, such as
`{{issue.key}}` or `{{recipient.name}}`, are replaced by information about the issue and the
recipient. The box next to the editor lists the keywords of the template with an
explanation, in your own language (choose it in your profile); click one to insert it.

- Values of keywords are inserted as text: HTML in an issue summary is shown, never executed.
- *Block* keywords, such as `{{changes}}` (a table of what changed) and `{{comments}}`, insert
  ready-made HTML and can only be used in the body.
- Unknown keywords and unclosed braces are reported with their line number when you save.
- Scripts, forms, event handlers and style sheets are removed from the HTML; use `style`
  attributes for layout. The plain-text part of the mail is made from the HTML automatically.
- **Preview** shows the mail with sample data, **Send test to me** sends it to your own
  address, and **Reset to default** brings back the built-in template.

Several changes by one person to one issue within about a minute are sent as one mail. Its
template is chosen by the most important change: a new issue, then a comment, a status
change, an assignment, and otherwise *issue updated*.

### Process templates

**Administration → Process templates** manages the library that people with *Process creator*
see under **Processes → From template…** (see *Export and import* in the
[User Guide](user-guide.md#export-and-import) for the file format).

- **Templates of BuggyWuggy** come in all eight languages of BuggyWuggy and are read from the program itself, so
  they are there right after the first installation and a new version brings its new examples.
  Users see them in the language of their profile, otherwise the default language, otherwise
  English. They cannot be changed or deleted: **Hide** stops offering one (**Show again** brings
  it back), and **Copy as own template** makes a copy that can be changed.
- **Own templates** are written in one language, chosen when saving, and are offered to everyone.
  **New template** opens a YAML editor; the file is checked as an import is and refused, with
  the line of the first problem, when it is not valid. **Save as template** in the **⋯** menu of
  a process definition stores that definition, in your language. An own template may name users,
  groups and test cases; using it in a project resolves them as an import does.

Project settings (details, components, versions and people in roles) are on each project's
**Project settings** page; see the [User Guide](user-guide.md#project-settings). Archiving,
deleting and changing the key of a project can only be done by BuggyWuggy administrators.

Global permissions are stored in the login session. When a group gains or loses a global
permission, or someone joins or leaves such a group, the affected users are logged out and get
the new permissions when they log in again. This includes you when you change a group you are
a member of. To prevent lock-outs, you cannot take *Administer BuggyWuggy* away from a group
that is your only source of it; system administrators always keep every permission.

### Importing from other trackers

**Administration → Import** copies issues from another tracker into a BuggyWuggy project, with
their comments, attachments and history. Bugzilla (5.0 and newer), Forgejo (it also covers Gitea
and codeberg.org), GitHub (github.com and GitHub Enterprise Server), GitLab (gitlab.com and
self-managed), Jira (Cloud, or Server / Data Center at your own address), MantisBT (2.0 and
newer), Redmine and Trac are available.

**An import only reads.** It never changes anything in the source: the importer can only send
read (GET) requests, so it cannot write, close, comment or label anything there. A token with
read-only permissions is enough. The one exception is Trac, whose XML-RPC interface only takes
POST requests, also for reading: there the importer can only call a fixed list of methods that
read (such as `ticket.get` and `ticket.changeLog`); any other method is refused before anything
is sent.

#### Forgejo

The import reads one Forgejo repository through Forgejo's REST API. A wizard takes you through
four steps:

1. **Connection.** Enter the address of the Forgejo server (e.g. `https://codeberg.org`) and,
   optionally, an access token, and click **Test connection**.
   - Without a token only public repositories can be read.
   - Create a token in Forgejo under *Settings → Applications*, with read access to
     repositories, issues and users.
   - With the token of a Forgejo administrator BuggyWuggy also sees e-mail addresses, so more
     people are matched to their existing BuggyWuggy account.
2. **Repository.** Search for the repository, or type `owner/repository`, and choose the
   project to import into: a new project (key and name are filled in from the repository) or
   an existing one.
3. **Mapping.** BuggyWuggy counts the issues, comments and milestones, and lists the labels and
   the people who reported or are assigned to issues.
   - **Issue type** for issues whose labels do not set one.
   - **Labels**: each label is kept as a label (spaces become hyphens), sets the issue type or
     the priority, or is left out. Common names such as `bug`, `kind/bug` or `priority/high`
     are suggested.
   - **People**: choose the BuggyWuggy account for each person, or leave it on *Automatic*:
     BuggyWuggy then looks for an account with the same e-mail address, then with the same
     username, and otherwise creates a *placeholder*: an inactive account without password or
     e-mail address, named after the Forgejo user. Commenters are always matched automatically.
4. **Start.** The import runs in the background; its page shows the progress and a log, and
   has a **Cancel import** button. Only one import runs at a time.

What is imported:

| Forgejo | BuggyWuggy |
|---|---|
| Issue (not pull requests) | Issue with a **new number** in the project, in the order of the Forgejo numbers. The original (e.g. `forgejo/website#12`) with a link is shown as *Imported from* on the issue and in its history. |
| Title, description, deadline | Summary, description, due date |
| Open / closed | The project's first status, or *Reopened* when it was reopened; *Closed* with the default resolution. |
| Author, assignees | Reporter; the first assignee becomes the assignee, all assignees become watchers. |
| Labels | Labels, issue type or priority, as chosen in the wizard |
| Milestones | Project versions (closed milestones as released), and the fix version of their issues |
| Comments | Comments with their original author and date; commenters become watchers. |
| Attachments of issues and comments | Attachments. Larger files than `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` are not copied; the text keeps a link to the original. |
| Dependencies | *Blocks* links |
| Pull requests that referenced the issue | **External links** on the issue, to the pull request on Forgejo |
| Timeline (title, labels, assignees, milestone, deadline, close, reopen) | History, with the original author and date |
| `#12`, `owner/repo#12` and attachment links in texts | The key of the imported issue and a link to the copied attachment; other references become links to Forgejo. Code blocks are not changed. |

Not imported: pull requests themselves, reactions, time tracking, project boards, and
whether an issue was pinned or locked. Forgejo shows deleted accounts as *Ghost*; they become one
placeholder named `Ghost`.

**Rate limits.** Forgejo servers can limit the number of requests (codeberg.org allows 2000 per
10 minutes). BuggyWuggy reads the limit from the server's answers and waits when it is nearly
used up. An import makes about three requests per issue, plus one per attachment.

#### GitHub

The GitHub import reads one repository through GitHub's REST API, with the same four-step wizard
as Forgejo.

1. **Connection.** The address is `https://github.com`, or the address of your GitHub
   Enterprise Server (BuggyWuggy finds its API under `/api/v3`). **A token is required**:
   without one GitHub allows only 60 requests an hour.
   - Create a *fine-grained personal access token* under *Settings → Developer settings →
     Personal access tokens*, for the repository, with read-only access to **Issues** and
     **Metadata**. A *classic* token needs the `repo` scope for private repositories and no scope
     for public ones.
   - The token never needs write access: the importer only reads.
2. **Repository**, 3. **Mapping** and 4. **Start** work as for Forgejo. GitHub's *issue types*
   (Bug, Feature, Task, …) are listed with the labels as `type:Bug` etc., so you can map them to
   a BuggyWuggy issue type. People are matched by the public e-mail address of their GitHub
   profile, then by username; display names come from their profile.

What is imported, where it differs from Forgejo:

| GitHub | BuggyWuggy |
|---|---|
| Closed as *completed* / *not planned* / *duplicate* | Resolution: the default one / *Won't Fix* / *Duplicate* (the default one if those do not exist) |
| Issue type | The issue type chosen for `type:Name` in the wizard |
| Sub-issues | A sub-issue of a standard issue becomes its **sub-task**; a sub-issue of an issue that became an epic gets it as parent. Deeper levels, and sub-issues in other repositories, become *relates to* links. |
| *Blocked by* | *Blocks* links |
| Images and files in texts (`github.com/user-attachments/…`, `user-images.githubusercontent.com/…`) | Attachments, and the text links to the copy. GitHub has no list of attachments; BuggyWuggy finds them in the texts. |
| Full links to issues of the repository | The key of the imported issue |
| Timeline (comments, title, labels, assignees, milestone, close, reopen, references from pull requests) | Comments and history with the original author and date |

GitHub sends files from temporary addresses elsewhere (a redirect); BuggyWuggy downloads them
**without** the token, which only goes to the API. Files of private repositories can therefore
often not be copied; the text keeps the link to the original and the log has a warning.

**Rate limits.** With a token GitHub allows 5000 requests an hour. An import makes about two
requests per issue (more for issues with sub-issues, dependencies or more than 100 timeline
entries), one per attachment and one per person. When the limit is used up, the import waits
until GitHub resets it, at most an hour; the status line shows until when.

#### GitLab

The GitLab import reads one project through GitLab's REST API (v4), with the same four-step
wizard.

1. **Connection.** The address is `https://gitlab.com`, or the address of your own GitLab
   (including its path, e.g. `https://example.org/gitlab`; BuggyWuggy finds the API under
   `/api/v4`). A token is optional for public projects on a GitLab of your own, but
   gitlab.com and most other large public servers (such as gitlab.gnome.org) show labels,
   comments and history only to logged-in users: there, any free account's token is enough.
   *Test connection* without a token already checks this.
   - Create a personal, project or group access token with the **`read_api`** scope under
     *Preferences → Access tokens*. It never needs more: the importer only reads.
   - With the token of a GitLab administrator, or for people who made their e-mail address
     public, BuggyWuggy can match people to existing accounts by e-mail address.
2. **Repository.** Projects can be in subgroups: search, or type the full path such as
   `group/subgroup/project`.
3. **Mapping** and 4. **Start** work as for Forgejo. GitLab's issue types other than *issue*
   (*incident*, *test case*, *task*) are listed as `type:Incident` etc.; they are left out unless
   you map them to an issue type.

What is imported, where it differs from Forgejo:

| GitLab | BuggyWuggy |
|---|---|
| Notes | Comments. **Internal notes are not imported**: BuggyWuggy has no internal comments, so they would become visible to everyone who can browse the project. |
| System notes and resource events (labels, milestone, close, reopen, title, assignees, due date) | History with the original author and date. Title, assignee and due date changes are read from GitLab's (English) system notes. |
| Confidential issues | **Restricted issues**, with the reporter as viewer; the assignee sees a restricted issue anyway, and so does everyone with *View restricted issues* in the project. Imports before BuggyWuggy 3.6 gave these issues the label `confidential` instead, and left them visible. |
| Linked issues: *is blocked by* / *relates to* | *Blocks* / *Relates* links |
| Merge requests related to the issue | **External links** to the merge request |
| Uploads in texts (`/uploads/…`) | Attachments, and the text links to the copy. BuggyWuggy uses the uploads API (GitLab 17.4 and later) and otherwise the project's web address. |
| `#12`, `group/project#12`, links to `…/-/issues/12` | The key of the imported issue; other references become links to GitLab. `!12` (merge requests) is left as it is. |

Not imported: epics, iterations, weight, time tracking, award emoji and the tasks hierarchy
(child tasks are imported as separate issues, without a parent).

**Rate limits.** gitlab.com allows about 2000 API requests a minute with a token. An import makes
about seven requests per issue, plus one per attachment and one per person.

#### Jira

The Jira import reads one Jira project through REST API v2, which Jira Cloud and Jira Server /
Data Center both have, with the same four-step wizard.

1. **Connection.** The address of your Jira: `https://your-site.atlassian.net` for Jira Cloud,
   or that of your own server, including its path (e.g. `https://example.org/jira`). A link to a
   page of Jira (`…/browse/ABC-1`) works too.
   - **Jira Cloud:** your e-mail address and an **API token** (*Account settings → Security →
     Create and manage API tokens*). Choose a token without write permissions if you can.
   - **Jira Server / Data Center:** a **personal access token** (*Profile → Personal Access
     Tokens*, Jira 8.14 and later) with the username field left empty, or your username and
     password.
   - A public Jira can be read without logging in.
   The account only needs to browse the project; the importer never changes anything in Jira.
2. **Project.** Search for part of the name, or type the project key (`ABC`). For a new
   BuggyWuggy project the Jira key and name are suggested.
3. **Mapping.** Besides Jira's labels, the wizard lists Jira's **issue types** as `type:Bug`,
   its **priorities** as `priority/Major` and its **components** as `component/Backend`. The
   suggestions map issue types and priorities with the same (or a common) name, `type:Epic` to
   the epic type and components to components of the project; change what you like.
4. **Start** works as for Forgejo.

What is imported:

| Jira | BuggyWuggy |
|---|---|
| Summary, description, reporter, assignee, due date, created, updated, resolved | The same fields. Texts are converted from Jira's wiki markup to Markdown. |
| Status | Open or closed (status category *Done*); the resolution sets *Fixed*/*Done*, *Won't Fix* or *Duplicate*. Other statuses, such as *In Progress*, become open. |
| Issue type, priority, components, labels | As mapped in the wizard |
| Fix versions | Versions of the project; an issue gets its **first** fix version. Versions keep their release date and released state. |
| Comments | Comments. **Comments restricted to a role or group, and internal comments of Jira Service Management, are not imported**: they would become visible to everyone who can browse the project. |
| Changelog (summary, labels, type, priority, components, assignee, fix version, due date, status, resolution) | History with the original author and date |
| Sub-tasks, and the issues in an epic | Sub-tasks, and issues in the epic (when `type:Epic` is mapped to the epic type) |
| Issue links | Links of the link type with the same name (*Blocks*, *Duplicate*, *Cloners*, *Relates*), other link types as *Relates*. Links to issues that were not imported are left out. |
| Web links (remote links) | **External links**; links to pull or merge requests are marked as such |
| Attachments | Attachments; `!image.png!` and `[^file.pdf]` in texts point to the copy. |
| Issues with a security level | **Restricted issues**, with the reporter as viewer; the assignee sees a restricted issue anyway, and so does everyone with *View restricted issues* in the project. Imports before BuggyWuggy 3.6 gave these issues the label `restricted` instead, and left them visible. |
| `ABC-12` and links to `…/browse/ABC-12` | The key of the imported issue. Keys of issues that were not imported link to Jira when they are of the same project, and stay as they are otherwise. |
| `[~user]` mentions | `@Display Name` |

Not imported: sprints, story points and other custom fields, work logs and time tracking,
votes, watchers and affects versions.

**Rate limits.** Jira Cloud limits requests per minute and asks clients to wait when they make
too many; the import then waits as long as Jira says. Jira Server and Data Center only limit
requests when an administrator turned that on. An import makes about three requests per issue
(the issue's changelog, comments and web links), plus one per attachment.

#### Redmine

The Redmine import reads one Redmine project (without its subprojects) through Redmine's REST
API, with the same four-step wizard.

1. **Connection.** The address of your Redmine, including its path (e.g.
   `https://example.org/redmine`); a link to a page of Redmine (`…/projects/web/issues`) works too.
   - Your **API key** (*My account → API access key*), with the username field left empty.
   - Or your username and password.
   - Public projects can be read without logging in.
   To log in, an administrator of Redmine must have turned on **Enable REST web service**
   (*Administration → Settings → API*).
   The account only needs to view the project's issues; the importer never changes anything in
   Redmine. With an administrator's key the import also sees logins and e-mail addresses, which
   helps to match people to existing accounts; without it, people are known by name only.
2. **Project.** Search for part of the name, or type the project identifier (`web`). For a new
   BuggyWuggy project the name is suggested, and a key made from it.
3. **Mapping.** Redmine has no labels: the wizard lists its **trackers** as `type:Bug`, its
   **priorities** as `priority/High` and its **categories** as `component/Backend`, with
   suggestions as for Jira.
4. **Start** works as for Forgejo.

What is imported:

| Redmine | BuggyWuggy |
|---|---|
| Subject, description, author, assignee, due date, created, updated, closed | The same fields. Textile is converted to Markdown (see below). |
| Status | Open or closed (statuses marked *Issue closed*); *Rejected* and the like set *Won't Fix*, an issue that duplicates another *Duplicate*. |
| Tracker, priority, category | As mapped in the wizard |
| Target version | The version; versions keep their due date, and *closed* versions are released. Versions shared by other projects are included. |
| Notes | Comments. **Private notes are not imported**: they would become visible to everyone who can browse the project. |
| Journal (subject, tracker, priority, category, assignee, target version, due date, status) | History with the original author and date |
| Subtasks | Sub-tasks, one level deep (deeper levels as *Relates* links) |
| Relations | *Blocks* and *precedes* become dependencies; *is duplicate of* a *Duplicate* link, *copied to* a *Cloners* link, *related to* a *Relates* link. Relations to issues that were not imported are left out; issues of other projects are found when that project was imported before. |
| Files | Attachments; `!image.png!`, `attachment:file.pdf` and Markdown links to a file name point to the copy. |
| Private issues | **Restricted issues**, with the reporter as viewer; the assignee sees a restricted issue anyway, and so does everyone with *View restricted issues* in the project. Imports before BuggyWuggy 3.6 gave these issues the label `restricted` instead, and left them visible. |
| `#12` and links to `…/issues/12` | The key of the imported issue; numbers of issues that were not imported link to Redmine. |
| `[[Wiki page]]` | A link to the page in Redmine's wiki |

**Text formatting.** Redmine formats texts with Textile or Markdown, as its administrator chose,
and the API does not say which. The import guesses it from the descriptions of the project
(`h2.`, `"text":url` and `<pre>` mean Textile; `[text](url)` and code fences mean Markdown).
Textile is converted to Markdown; Markdown is kept.

Not imported: custom fields, start date, % done, estimated and spent time, watchers, the
description's history, and the project's wiki, forums, news, documents and repository.

**Rate limits.** Redmine has none of its own. An import makes one request per issue (with its
journal), one per person and one per attachment, plus a page of 100 issues at a time.

#### Trac

The Trac import reads the tickets of one Trac environment through the XML-RPC interface of the
**TracXMLRPC plugin** (`/rpc`, and `/login/rpc` when logging in), with the same four-step wizard.
Trac itself has no other interface that gives the original texts and the full change history.

1. **Connection.** The address of the environment (e.g. `https://trac.example.org/project`); a
   link to a ticket works too. Enter your Trac **username and password**, or leave both empty
   to read as anonymous. The user (or *anonymous*) needs the permissions **XML_RPC** and
   **TICKET_VIEW** (*Admin → Permissions*). Logging in uses basic authentication on `/login`; a
   Trac that only offers digest authentication or a login form cannot be read this way yet.
2. **Project.** An environment is one project: it is listed with the last part of its address
   as name.
3. **Mapping.** The wizard lists Trac's **ticket types** as `type:defect`, **priorities** as
   `priority/major`, **components** as `component/core` and **severities** as
   `severity/blocker`; **keywords** are labels. `defect` is suggested as *Bug*, `enhancement`
   as *Feature*.
4. **Start** works as for Forgejo.

What is imported:

| Trac | BuggyWuggy |
|---|---|
| Summary, description, reporter, owner, created, changed | The same fields. Texts are converted from WikiFormatting to Markdown. |
| Status | Open, or closed (status *closed*); the resolution sets *Fixed*, *Won't Fix* (*wontfix*, *invalid*, *worksforme*) or *Duplicate*. |
| Type, priority, component, severity, keywords | As mapped in the wizard |
| Milestone | The version; milestones keep their due date, and completed ones are released. |
| Comments | Comments |
| Change log (summary, type, priority, component, severity, keywords, owner, milestone, status) | History with the original author and date |
| Attachments | Attachments; `[[Image(file.png)]]` and `attachment:file.txt` point to the copy. |
| `#12`, `ticket:12` and links to `…/ticket/12` | The key of the imported ticket |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Links to the page in Trac |
| *blocked by* (MasterTickets plugin) | Dependencies |
| *parents* (Subtickets plugin) | Sub-tasks, one level deep |
| *sensitive* (SensitiveTickets plugin) | **Restricted issues**, with the reporter as viewer; the assignee sees a restricted issue anyway, and so does everyone with *View restricted issues* in the project. Imports before BuggyWuggy 3.6 gave these issues the label `restricted` instead, and left them visible. |

People are known in Trac by username only (or by name and e-mail address, for tickets of people
who were not logged in); the import cannot read their names or e-mail addresses. Match them to
existing accounts in the wizard where needed.

Not imported: CC, version, other custom fields, time tracking, edits of comments, the
description's history, and the wiki and repository browser.

**Rate limits.** Trac has none. An import makes three requests per ticket (the ticket, its
attachments and its change log), plus one per attachment.

#### Bugzilla

The Bugzilla import reads the bugs of one Bugzilla **product** through Bugzilla's REST API
(Bugzilla 5.0 and newer), with the same four-step wizard.

1. **Connection.** The address of your Bugzilla, including its path (e.g.
   `https://bugzilla.example.org`); a link to a bug (`…/show_bug.cgi?id=12`) works too. The API is
   found under `/rest` or, where the web server does not rewrite that, `/rest.cgi`.
   - Your **API key** (*Preferences → API Keys*), with the login field left empty.
   - Or your login and password.
   - Public products can be read without logging in.
   Bugzilla takes these in headers of its own (`X-BUGZILLA-API-KEY`, or `X-BUGZILLA-LOGIN` and
   `X-BUGZILLA-PASSWORD`), which BuggyWuggy only sends to the Bugzilla itself. The account only
   needs to see the product's bugs; the importer never changes anything in Bugzilla.
2. **Project.** Search for part of the product name. For a new BuggyWuggy project the name is
   suggested, and a key made from it.
3. **Mapping.** The wizard lists the bug **type** as `type:defect` (before Bugzilla 5.2, which has
   no types: `type:enhancement` for bugs with severity *enhancement*), the **priority** as
   `priority/P1`, the **severity** as `severity/critical` and the **component** as
   `component/Backend`; **keywords** are labels. `defect` is suggested as *Bug*, `enhancement` as
   *Feature*, P1 to P5 as *Highest* to *Lowest*.
4. **Start** works as for Forgejo.

What is imported:

| Bugzilla | BuggyWuggy |
|---|---|
| Summary, reporter, assignee, deadline, opened, changed | The same fields |
| Comment 0 | The description |
| Status, resolution | Open or closed (the statuses Bugzilla marks as open or not); *WONTFIX*, *INVALID*, *WORKSFORME* and the like set *Won't Fix*, a duplicate *Duplicate*. The time it was closed comes from the activity. |
| Type, priority, severity, component, keywords | As mapped in the wizard |
| Target milestone | The version; inactive milestones are released |
| Other comments | Comments. **Private comments are not imported**: they would become visible to everyone who can browse the project. |
| Activity (summary, type, priority, severity, component, keywords, assignee, target milestone, deadline, status) | History with the original author and date |
| Depends on / blocks | Dependencies. Bugs of other products are found when that product was imported before. |
| Duplicate of | A *Duplicate* link |
| See also (bugs of the same Bugzilla) | A *Relates* link |
| Attachments | Attachments, except obsolete and private ones; "attachment 12" in a text points to the copy |
| Bugs in groups | **Restricted issues**, with the reporter as viewer; the assignee sees a restricted issue anyway, and so does everyone with *View restricted issues* in the project. Imports before BuggyWuggy 3.6 gave these issues the label `restricted` instead, and left them visible. |
| `bug 12` and links to `…/show_bug.cgi?id=12` | The key of the imported issue |

**Text.** Bugzilla comments are plain text (Bugzilla 5.2 can also use Markdown, which is kept).
The import escapes what Markdown would read as formatting, so `*`, `_`, `#` and `<b>` stay as
they were typed; quoted lines (`> …`) stay quotes, and indented lines (stack traces) are shown as
code.

**People.** Bugzilla knows people by login, usually their e-mail address. The part before the @
becomes the login of a placeholder, the address its e-mail address, so the wizard matches people
to existing accounts by e-mail address.

Not imported: CC, URL, whiteboard, version, platform, OS, flags, votes, time tracking, custom
fields and comment tags.

**Rate limits.** Bugzilla has none of its own. An import makes three requests per bug (its
comments, activity and attachments), one per person and one per attachment, plus a page of 100
bugs at a time.

#### MantisBT

The MantisBT import reads the issues of one MantisBT **project** through MantisBT's REST API
(MantisBT 2.0 and newer; MantisBT 1.x only has SOAP and cannot be read), with the same four-step
wizard.

1. **Connection.** The address of your MantisBT, including its path (e.g.
   `https://mantis.example.org`); a link to an issue (`…/view.php?id=12`) works too. The API is
   found under `/api/rest` or, where the web server does not rewrite that, `/api/rest/index.php`.
   - An **API token** (*My Account → API Tokens*). The account only needs to see the project's
     issues; the importer never changes anything in MantisBT.
   - Without a token only what anonymous users may see is read, if your MantisBT allows
     anonymous access.
   The token is sent as the `Authorization` header, only to the MantisBT itself.
2. **Project.** Search for part of the project name. Subprojects are listed separately (*Subproject
   of Web Shop*) and imported on their own: the issues of a subproject are not part of the import
   of its parent. For a new BuggyWuggy project the name is suggested, and a key made from it.
3. **Mapping.** MantisBT has no issue types: the severity *feature* is listed as `type:feature`
   (suggested as *Feature*), every other severity as `type:bug` (suggested as *Bug*) plus
   `severity/major` and the like. The **priority** is listed as `priority/high` (*immediate* and
   *urgent* are suggested as *Highest*, *high*, *normal* and *low* as *High*, *Medium* and *Low*),
   the **category** as `component/Backend`; **tags** are labels.
4. **Start** works as for Forgejo.

What is imported:

| MantisBT | BuggyWuggy |
|---|---|
| Summary, reporter, assigned to, due date, submitted, updated | The same fields |
| Description, steps to reproduce, additional information | The description, the last two under their own headings |
| Custom fields, platform, OS, OS version, product version, product build, reproducibility | A table at the end of the description (only the fields that are filled in) |
| Status, resolution | Closed from *resolved*; *duplicate* sets *Duplicate*, *won't fix*, *unable to reproduce*, *not fixable*, *no change required* and *suspended* set *Won't Fix*. The time it was closed comes from the history. |
| Severity, priority, category, tags | As mapped in the wizard |
| Fixed in version, else target version | The version; released and obsolete versions are released |
| Notes | Comments, with the time of the note (time tracking) as its time spent. **Private notes are not imported**: they would become visible to everyone who can see the issue. |
| Private issues | **Restricted issues**, with the reporter as viewer; the assignee sees a restricted issue anyway, and so does everyone with *View restricted issues* in the project |
| History (summary, priority, severity, category, assigned to, version, due date, status) | History with the original author and date |
| Parent of / child of | A dependency: the parent is blocked by the child |
| Duplicate of / has duplicate | A *Duplicate* link |
| Related to | A *Relates* link |
| Files of the issue and of its notes | Attachments of the issue |
| `#12` and links to `…/view.php?id=12` | The key of the imported issue. Issues of other projects are found when that project was imported before. |

**Text.** MantisBT texts are plain text. The import escapes what Markdown would read as
formatting, so `*`, `_`, `#` and `<b>` stay as they were typed; quoted lines (`> …`) stay quotes,
and indented lines (stack traces) are shown as code. A reference to a note (`~45`) stays text.

**People.** MantisBT knows people by username. A placeholder gets that username and the real
name; MantisBT shows e-mail addresses only to those who may see them (usually administrators),
so with the token of an administrator the wizard can match more people to existing accounts by
e-mail address.

Not imported: monitors, sponsorships, the sticky flag, ETA and projection, and the history of tags
and custom fields.

**Rate limits.** MantisBT has none of its own. An import reads the issues 50 at a time, then
each issue once more for its notes, history and relationships, and each attachment.

#### A whole server

To move all projects of a server, use a **server migration** instead of the wizard per project:
one page that lists every project of the server, imports them one at a time, and shows at any
moment (also after a reload, and to other administrators) which projects are done, failed,
waiting or not started yet. A failure stops only that project; try it again when the cause is
solved.

1. **Administration → Import → Server migrations → New server migration.** Choose the kind of
   server (every tracker above), enter its address and token (as in its wizard) and click
   **Test connection**, then **Create**. *Create projects on import* is on by default.
2. **The page of the migration** lists all projects of the server, subprojects included, with
   per project:
   - the **target**: a new project, with a proposed key and name that are not in use yet (edit them in the
     row), or an existing project;
   - **access** of a new project: *Everyone* (the default roles, as for any new project) or
     *Own people only* for a project that was private in the source. Then the project does not
     get the group *users* in the role Users; instead, after each import, the people who appear
     in it (reporter, assignee, commenter) and can log in get the role Users. Add others
     afterwards under the project's roles;
   - the **status**: not started, waiting (with its place in the queue), running, done, done with
     warnings, failed or skipped, with the counters and the log of its last import.
3. **Import** a project, or tick several and **Import selected**. Imports run **one at a time**
   in the order you started them, also when you leave the page; after a restart of BuggyWuggy
   the queue goes on, and an import that was running ends as failed: **Again** runs it once more
   and only adds what is missing. **Skip** marks projects you do not want.
4. **The mapping** (tab *Mapping*) is shared by all projects of the migration and filled as you
   go: the labels an import meets get the suggestion of the wizard (`type:bug` → issue type Bug,
   `priority/high` → priority High, `component/…` → component), and the people of the source
   are matched once (by e-mail address, else as placeholders) and then used for every next
   project, so nobody gets a second placeholder. Changes apply to the next imports; what was
   imported stays as it was.
5. **Update references.** A reference to an issue of a project that was not imported yet
   becomes a link to the source, and a link or dependency to it waits. **Update references**
   turns those links into links to the imported issues and makes the waiting links and
   dependencies, without reading the source again. Use it when the last project is done (the
   page shows how many links wait), or in between.
6. **Finish migration** when you are done: the page stays as a record, read-only.

**The token of a migration** is kept, encrypted with the [import key](#keys-for-secrets), so
that imports can run while you are away. It is removed after 24 hours without use and when the
migration is finished or deleted; the page then asks for it again. Deleting a migration never
deletes the projects it imported.

#### Progress, status line and log

While an import runs, **every administration page shows a status line** with its progress and
what it is doing, e.g. *Issue 12 of 140: #456*, or *Waiting for the rate limit of api.github.com
until 14:05*. The import's own page has the counters, a **Cancel import** button and the log.

The log can be downloaded as a text file with **Download log** on the import's page
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Every log line is also written to the
application log, under the logger `org.buggywuggy.import`, so with systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Nobody gets e-mail about imported issues. Dates are the original ones; the history entry
*Imported from* has the date and author of the import.

**Running again.** **Run again** on an import's page repeats it with the same settings. Issues
that were imported before are not imported again (also not when they changed in the source); only
their new comments are added, and new issues are imported. When some issues failed, the import
ends as *Failed* with a warning per issue; running it again imports just those. Issues of a
deleted project count as not imported.

**The access token of a wizard is never stored**: not in the database and not in the log.
BuggyWuggy keeps it in memory for 24 hours, so **Run again** works without typing it; after a
restart you are asked for it again. A [server migration](#a-whole-server) keeps its token
encrypted, for at most 24 hours without use.

### Example projects

The setup page adds three example projects, unless you switch **Add example projects** off:
*Example project* (`EX`), *Example with tests* (`TEST`) and *Example with processes* (`PROC`).
They tell one story over the last two weeks: a customer mails that the contact form's
confirmation does not arrive, a test reproduces it and holds up a release, and a process
onboards a new employee. The texts are in the language of the setup page (English, Dutch,
German, French, Spanish, Italian, Portuguese or Ukrainian; other languages get English).

The example people (`ex.robin`, `ex.tess`, …, and the customer Sam Peters) cannot log in: they
have no password. No e-mail or webhook was sent for anything in the examples.

Under **Administration → Import → Example projects** you remove them: the three projects with
all their issues, and the example people (a person who is still used elsewhere is deactivated
instead). You can add them again there, as long as no other project uses the keys `EX`, `TEST`
or `PROC`.

### Donation

BuggyWuggy is open source software, but developing and supporting it takes time. Organisations
can support it with an optional annual donation through
[Open Collective](https://opencollective.com/buggywuggy), which keeps a public ledger of what
comes in and what it pays for, and sends the receipts. A donation comes with a *donation code*
for a year. Below the login form, **Support BuggyWuggy's continued development** shows whether
this installation supports the project:

- *Not supporting yet — Become a BuggyWuggy supporter!* when no donation code was ever entered;
- *Active supporter — Thank you for supporting BuggyWuggy!* while a donation code is valid,
  with the company when one was given with the donation (only on this installation's login
  page, never in a public list);
- *Support expired — Renew your annual contribution to continue supporting BuggyWuggy
  development.* when all donation codes have expired.

*Click here for more information* explains why donations matter. The link leads, after logging
in as an administrator, to **Administration → Donation** (the administration pages show the same
request while there is no valid donation code):

1. Choose the country (type to search) and the number of users (by default the number of active
   accounts). The suggested contribution is 7 € per user per month in the Netherlands, and
   elsewhere in proportion to the price of a Big Mac there (The Economist's Big Mac index,
   included with BuggyWuggy, latest survey). The page shows the yearly amount in the local
   currency and in euros, the currency of the collective (converted with the exchange rates of
   the survey). Company, contact, e-mail and phone are optional: a donation may be anonymous.
2. **Donate through Open Collective** gives this donation a new secret *challenge* and a public
   *reference* derived from it (such as `D-4RTA-P0ZC-7K2D-QX9M`), and opens the donation site
   (`BUGGYWUGGY_DONATION_SITE`, `/start`), which passes on to Open Collective with the amount,
   a yearly interval and the reference as a tag. Pay there, as a guest or *incognito* if you
   like; a recurring yearly contribution renews by itself.
3. Open Collective sends the browser back (through the donation site's `/done`) to this page.
   Before that it may show *Please be careful … your request is currently being redirected to
   donate.buggywuggy.org*: Open Collective asks this for every site that is not on its own
   list of trusted sites; if it does, choose **Continue**.
   Once the donation is paid, the project's donation desk signs a code for the reference and
   puts it on the donation site (`/codes/<reference>`). BuggyWuggy fetches it by itself: at
   once when the browser comes back, every few minutes in the hours after, then daily for 30
   days. **Check now** fetches at once. The code is valid for a year.
4. **Renewal**: from a month before the code ends, BuggyWuggy looks daily for a new code of the
   same reference (a recurring contribution). When none has come two weeks before the end, it
   mails the administrators once.

BuggyWuggy contacts the donation site only for a donation an administrator started, and only
while it waits for its code; it sends nothing but the reference. The challenge never leaves the
installation except as proof in feedback mails: the reference is public, but only the
installation that holds the challenge can show that a code is its own.

**The manual route**, when this installation cannot reach the internet or
`BUGGYWUGGY_DONATION_CODE_FETCH` is `false`: the page shows the reference and the Open
Collective link to open on another computer. Once paid, open
`https://donate.buggywuggy.org/codes/<reference>` there (or mail the reference to
sales@buggywuggy.org), and paste the code under **Enter the donation code**. Codes of quotation
requests of before Open Collective (`BWL1-…`) can be entered there as well.

**Logging**: every step of a donation is logged by `org.buggywuggy.license.donation` with its
reference: the start URL, the full address the browser came back with (what Open Collective
appended), and each fetch of the code with its URL, status and outcome. With that logger on
`DEBUG`, the donation site shows each address before it goes on, for testing.

While a donation code is valid, every user can send feedback to feedback@buggywuggy.org with
**Help → Send feedback** (see the user guide). The mail goes through BuggyWuggy's own mail
server, with Reply-To set to the user's e-mail address. It contains the user's name, user name
and e-mail address, the company of the donation (when given), the address and version of this
installation, and the challenge and donation code, in the text and in the headers
`X-BuggyWuggy-Donor-Challenge` and `X-BuggyWuggy-Donor-Code`. Header `X-BuggyWuggy-Feedback`
is `compliment`, `bug` or `feature`. The shared account of a demo build cannot send feedback.

**Support and training** are not tied to donations: they are offered by Coderial BV, the
commercial party behind BuggyWuggy. Every user can ask for them with
**Help → Support and training**, mailed to `BUGGYWUGGY_SUPPORT_ADDRESS`.

The explanation on the login page includes the xkcd comic 2347 "Dependency" by Randall Munroe,
licensed under CC BY-NC 2.5 and shown with that attribution. It is not part of BuggyWuggy:
after its first start, BuggyWuggy downloads it once from imgs.xkcd.com into
`<data directory>/cache/xkcd/` and serves it itself, so visitors never contact xkcd.com. When
the download fails (no internet access), it tries again once a day and the login page shows only
the attribution meanwhile. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` switches the download off.

### Automating with the REST API

Everything in the web interface can also be done through the REST API, for example from
scripts. The interactive API documentation is at `https://<your-server>/api/docs`; when you are
logged in in the same browser, **Try it out** uses your session. The administration operations
are under `/api/v1/admin/` (users, groups, global permissions); project configuration is under
`/api/v1/projects/{key}/` (components, versions, roles).

Scripts and other programs log in with a **personal API token**. Every user makes their own
under **Profile → API tokens** (see the user guide); a token works with the rights of that user,
so for a program give it a user of its own with only the memberships it needs. Send it with
every request:

```
curl -H "Authorization: Bearer bw_..." https://<your-server>/api/v1/myself
```

- A token needs no CSRF token and no session, and no second factor: the user made it after a
  full login. It can be **read only** and can have a **last day**.
- BuggyWuggy keeps only a SHA-256 hash of a token, and shows the token once, when it is made.
- A token stops working when it is removed, after its last day, and while its user is not
  active. Tokens are made and removed only after a login in the browser, never with a token.
- Administrators see the tokens of a user on the user's page under **Administration → Users**,
  with when each was last used, and can remove them.
- A wrong token gets 401, a read-only token that tries to change something 403.

### Webhooks

Under **Administration → Webhooks** administrators make webhooks: BuggyWuggy posts what
happens to issues as JSON to another program, e.g. to keep another system up to date or to
let a program act on new issues. A webhook has a URL (http or https), the events it wants
(`issue.created`, `issue.changed`, `issue.commented`, `issue.deleted`), and all projects or
only some.

- **The post.** `POST` with a JSON body (`"format": "buggywuggy-webhook/1"`): the event, when,
  who did it (`actor`), the issue as it is after the change (key, URL, summary, description,
  type, status, priority, project, reporter, assignee, `assigneeGroup` (`{id, name}` or null),
  dates, `restricted`), and for `issue.changed` the
  changed fields (`changes`, as in the history), for `issue.commented` the comment (with
  `external` for comments that were mailed to an outside sender, and `timeSpentMinutes`, null
  when the comment has no time). A change of the time of a comment is an `issue.changed` with
  the field `time_spent`. Cost rates and costs are never sent. For a **restricted issue** the
  issue has only `id`, `key`, `url`, `status`, `project`, `restricted` and its dates, `changes`
  only the names of the changed fields, and `comment` only its `id`. **Send a test** posts the event
  `ping`.
- **Headers.** `X-BuggyWuggy-Event`, `X-BuggyWuggy-Delivery` (the same for every attempt of a
  post: use it to skip a repeat) and `X-BuggyWuggy-Signature: sha256=<hex>`, the HMAC-SHA256
  of the body with the webhook's secret. The secret is shown once, when the webhook is made or
  with **New secret**; it is stored encrypted with `data-dir/secrets/webhook.key` (keep that
  file with the backups of the data directory).
- **Delivery.** Events are queued in the same transaction as the change, so nothing is lost at
  a restart. The posts of a webhook go one after the other, in order. A post without a 2xx
  answer within 10 seconds is tried again after 1, 2, 4, … minutes (at most an hour between
  tries), 10 times, and then counts as failed; the next one goes on. A failed post can be
  tried again from the webhook's page, which shows the last 50 posts with their answer.
  Redirects are not followed. Sent and failed posts are removed after 30 days.
- **Who.** Only administrators manage webhooks, because a webhook sends the content of issues
  to any address and can reach servers in your own network.

Settings (configuration file or environment):

| Setting | Default | |
|---|---|---|
| `buggywuggy.webhooks.timeout` | `10s` | how long to wait for a connection and an answer |
| `buggywuggy.webhooks.max-attempts` | `10` | attempts before a post counts as failed |
| `buggywuggy.webhooks.poll-interval` | `5s` | how often waiting posts are looked at |

### Default groups, roles and permissions

| Group | Global permissions |
|---|---|
| `administrators` | Administer BuggyWuggy, create projects |
| `users` | Browse users (needed to pick users in search filters) |

Every new project gets seven **project roles**. By default the group `users` is in the role
*Users* and the group `administrators` is in the role *Administrators*:

| Project role | What its members can do |
|---|---|
| Users | See the project, create issues, comment, edit and delete their own comments |
| Developers | Everything Users can do, plus edit, assign and transition issues, be assigned issues, link issues and manage watchers |
| Administrators | Everything, including deleting issues, editing and deleting anyone's comments, configuring the project, managing its budget and cost rates (*Budget manager*), seeing and restricting restricted issues (*View restricted issues*), managing test cases (*Test creator*) and process definitions (*Process creator*) |
| Budget managers | See the project, be assigned issues and transition them (for process steps); *Budget manager* |
| Testers | See the project, create issues, comment, edit their own comments, attach files, be assigned issues and transition them; *Test creator* |
| Auditors | See the project; *View restricted issues* |
| Process owners | See the project, create issues, comment, edit their own comments, be assigned issues and transition them; *Process creator* |

The last four roles start empty in every project: project administrators add people to them
under *Project settings → People and roles → More roles*. BuggyWuggy administrators change what
the roles may do under **Administration → Permission schemes**, and add, rename and delete roles
under **Administration → Project roles** (see the User Guide, *Permission schemes*). A
permission scheme belongs to projects, not to people: the scheme says which role holds which
permission, and each project says who has which role. Projects
can use different schemes: copy a scheme, change the copy, and choose it in the settings of the
projects that need it. A scheme always keeps a holder of *Administer project*.

The project permission *Budget manager* (`MANAGE_BUDGET`) decides who sees and sets the budget,
the cost rates and *Required time* of a project. It is not part of global administration:
a BuggyWuggy administrator who is not in such a role of the project does not see costs. To
give someone only this permission, add them to the role *Budget managers* of the project.

The project permission *View restricted issues* (`VIEW_RESTRICTED_ISSUES`) lets someone see every
restricted issue of the project and restrict issues; see the User Guide, *Restricted issues*.
Like *Budget manager*, it is not part of global administration; give it by adding someone to
the role *Auditors* (or *Administrators*) of the project.

The project permission *Test creator* (`MANAGE_TESTS`) lets someone create, change, archive and
delete the test cases of the project; see the User Guide, *Tests*. Running a test only needs
permission to create issues. It is also given through the role *Administrators*.

The project permission *Process creator* (`MANAGE_PROCESSES`) lets someone create, change,
archive and delete the process definitions of the project; see the User Guide, *Processes*.
Starting a process only needs permission to create issues. It is given through the role
*Administrators*. On **Administration → Resolutions** you choose which resolutions count as done
for a process step (by default *Done* and *Fixed*); any other resolution rejects the step.
Overdue steps are checked every minute (setting `buggywuggy.processes.deadline-interval`); with
several BuggyWuggy instances on one database, each step escalates once.

Note that ordinary users can see every project but cannot work on issues until you add
them (or a group) to the *Developers* role of a project. To hide a project from everyone
except its members, remove the group `users` from the project's *Users* role.

Changes to project roles take effect immediately; users do not need to log in again.

## Backup and restore

BuggyWuggy keeps its data in two places, and a complete backup contains both:

- the **PostgreSQL database**: everything except the contents of attached files;
- the **data directory** (`BUGGYWUGGY_DATA_DIR`): the attached files, and the
  [keys for secrets](#keys-for-secrets) in `secrets/` (unless you give them as variables). Its
  `cache` directory need not be backed up: BuggyWuggy downloads its contents again when they
  are missing. With [attachments in object storage](#attachment-storage), the attached files
  are in the bucket instead.

The keys protect the secrets in the database: keep backups of the `secrets` directory (or of
the variables or Secret that hold the keys) apart from the database backups where you can,
and only readable for root.

### Database

Back up with `pg_dump`. It produces a consistent snapshot while BuggyWuggy keeps running:

```sh
pg_dump --format=custom --file=buggywuggy-$(date +%F).dump \
        --host=localhost --username=buggywuggy buggywuggy
```

Restore into an empty database, with BuggyWuggy stopped:

```sh
sudo systemctl stop buggywuggy
sudo -u postgres psql -c "drop database buggywuggy"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
pg_restore --dbname=buggywuggy --host=localhost --username=buggywuggy --no-owner \
           buggywuggy-2026-11-11.dump
sudo systemctl start buggywuggy
```

### Attachment files

Files are stored under `<data directory>/attachments/` with generated names; the database
knows which file belongs to which attachment. Files are only ever added or deleted, never
changed, so a plain copy is safe while BuggyWuggy runs. Back up the database **first** and the
files right after; then every attachment in the database backup has its file:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Restore the files to the data directory before starting BuggyWuggy, owned by the
`buggywuggy` user. Files that are in the copy but no longer in the database do no harm.

With [attachments in object storage](#attachment-storage), back up the bucket (or the part
under the prefix) the same way, after the database: switch on versioning of the bucket, or
copy it to another bucket or to disk. Objects too are only ever added or deleted:

```sh
aws s3 sync s3://acme-buggywuggy/attachments/ /backup/buggywuggy-files/
```

Test your restore procedure regularly.

### From the web interface

**Administration → Backup** makes and restores a complete backup without shell access: to move
BuggyWuggy to another server, to make a test copy of production, or to go back after a mistake.
For scheduled backups, keep using `pg_dump` and a copy of the data directory as above.

**Backup data** downloads `buggywuggy-<host>-<date>.zip` while BuggyWuggy keeps running. It holds:

- `database/<table>.copy`: every table, read in one consistent snapshot, in PostgreSQL's `COPY`
  format; BuggyWuggy needs no `pg_dump` for it. Login sessions are left out.
- `attachments/`: every attached file of that snapshot.
- `manifest.json`, written last: the version of BuggyWuggy and of the database, whether it is a
  demo installation, who made the backup and when, a SHA-256 checksum of every other file, and a
  SHA-256 hash of each [key for secrets](#keys-for-secrets) (not the keys themselves). A download
  that broke off has no manifest and cannot be restored.

Below the button, *Keys for secrets* lists the keys (second-factor login, webhooks, AI server,
attachment storage and imports) and where each comes from: *Environment variable*, *File (…_FILE)* or *Secrets folder*,
with the variable or file. The keys themselves are never shown and are not in the backup: keep
them safe separately.

The zip holds every password hash, e-mail address and restricted issue: keep it as safe as the
server.

**Restore data** asks for such a zip and checks all of it before anything changes: the format,
every checksum, that the backup is not of a newer BuggyWuggy (a backup of an older version is
upgraded by the normal migrations), that a demo backup goes to a demo installation and a normal
one to a normal installation, and that there is enough disk space. The page then says what the
backup holds and what happens to second-factor login and webhooks:

- **The same keys** (always when you restore on the server that made the backup): everyone
  keeps their second-factor login, webhooks keep their secrets, and the AI server keeps its API
  key. All are as they were at the moment of the backup.
- **Other keys** (another server): second-factor login is reset (users set it up again at their
  next login), webhooks are switched off without a secret, and the AI server's API key is
  removed (enter it again under **Administration → AI server**; backups of BuggyWuggy 3.2.3 and
  older do not record this key, and then the API key is kept). To avoid this, give the new
  server the keys of the old one before restoring, with BuggyWuggy stopped: copy the `secrets`
  directory, or use `secrets export` (see [Keys for secrets](#keys-for-secrets)).

After a restore, BuggyWuggy keeps checking its own keys at start-up, not those of the backup.

To confirm, type `RESTORE` and your password (and the code of your second factor if you have
one; administrators who log in with single sign-on only must have logged in at most 15 minutes
ago). During the restore every page shows its progress and the API answers 503; background jobs
pause. BuggyWuggy loads the backup into a separate schema `bw_restore` first, upgrades it there,
stores the backup's attachments next to the current ones (skipping those it already has), and
then replaces all data in one transaction. Only after that does it delete the attachments that
only the replaced data had. If anything fails, the data and the attachments stay as they were. Mails,
notifications and webhook calls that were still waiting in the backup are not sent. Afterwards
everyone is logged out, and logs in with the accounts of the backup.

**Verify existing attachments with SHA-256.** An attachment that is already stored with the
size of the backup's file counts as that file: its name is a random key that is never used
for other contents. A file that was damaged without changing its size (a failing disk, a
half-overwritten block) would thus stay damaged. Tick *Verify existing attachments with SHA-256*
to read every such file, compare it with the checksum in the backup and replace a damaged one
with the backup's copy. The restore then takes longer: all attachments are read once, from the
bucket with [S3](#attachment-storage). The last restore on the page says how many files were
replaced.

**Where the upload waits.** The uploaded zip is kept in `<data directory>/restore/` until the
restore starts or you choose another file. With [attachments in S3](#attachment-storage) it is
stored in the bucket as well, under `restore/` (`BUGGYWUGGY_S3_RESTORE_PREFIX`), with a working
copy in the temporary directory: on a platform without a persistent disk no volume is needed
for it. A new upload removes the previous one.

Requirements:

- the database user may create a schema in the database (it is the owner, as in
  [Preparing the database](#preparing-the-database)); the check says so when it may not;
- free disk space for the uploaded zip (in the data directory, or with S3 in the temporary
  directory) and, when attachments are stored in the data directory, for the attachments of the
  backup, which are stored next to the current ones;
- a reverse proxy that lets the upload of the zip through: the templates in
  [docs/reverse-proxy](reverse-proxy/) allow any size and an hour for `/api/v1/admin/restore`
  only. Update your own proxy configuration the same way.

Only administrators (*Administer BuggyWuggy*) can make or restore a backup. The last restore is
shown on the page and written to the server log.

## Upgrading

1. Make a backup (see above).
2. Build or download the new `buggywuggy.jar`.
3. Stop BuggyWuggy, replace the jar and start it again.

A new version can have new settings. Your configuration file is never changed; to see all
settings of the new version, print the template with
`java -jar buggywuggy.jar config-template` and compare.

Database changes are applied automatically at startup and are recorded in the table
`flyway_schema_history`. Do not downgrade to an older jar after an upgrade has changed the
database; restore the backup instead.

### From 1.x to 2.0

Release 2.0 adds time tracking, assignee groups, restricted issues, tests and processes (see the
[release notes](release-notes-2.0.md)). The upgrade is the same as any other: make a backup,
replace the jar, start it. A 1.x database first gets the migrations of its own 1.x version, and
then those of 2.0 (V100 to V109), which:

- give the role *Administrators* the new project permissions *Budget manager*, *View restricted
  issues*, *Test creator* and *Process creator*, in every permission scheme;
- add the empty roles *Budget managers*, *Testers*, *Auditors* and *Process owners* with their
  permissions in every scheme (a role with such a name that exists already is kept); in the
  default permission scheme *Budget managers*, *Testers* and *Process owners* may also be
  assigned issues and transition them, so they can do the process steps given to their role;
- add the issue types *Test* and *Process* after *Feature*;
- mark the resolutions *Fixed* and *Done* as *counts as done* (see **Administration →
  Resolutions**);
- leave every existing issue as it was: not restricted, in no group queue, without time.

Nothing else is needed: there are no required new settings, and the web interface and mail
templates of 2.0 come with the jar. Mail templates that you changed yourself are kept; the
three new ones for processes start with the text of the jar. Go back to 1.x only by restoring
the backup.

### Automatic deployment to a test server

The CI workflow (`.forgejo/workflows/ci.yml`) can install every successful build of `main` on
a test server: after the job `build`, the job `deploy-test` copies the jar over SSH and runs
[`deploy/buggywuggy-deploy`](../deploy/buggywuggy-deploy) on the server with sudo. That script:

1. makes a backup of the database with `pg_dump` in `/var/backups/buggywuggy/` (only readable
   for root; the last 10 are kept). If the backup fails, it stops: nothing is installed and the
   running version keeps running;
2. installs the jar as `/opt/buggywuggy/buggywuggy.jar`, keeping the old one as
   `buggywuggy.jar.previous`;
3. restarts the service and waits up to three minutes until `/actuator/health` reports `UP`.
   If it does not, it puts the previous jar back, restarts again, names the backup of step 1
   and the job fails.

The data on the test server is kept: a new version only applies its database migrations, as
with any [upgrade](#upgrading). Those migrations are not undone when the previous jar is put
back. If the previous version does not start any more after a failed deploy, restore the
backup that the job log names (see [Database](#database), with the dump from
`/var/backups/buggywuggy/`).

**The test server.** Install BuggyWuggy as described above (Java 25, PostgreSQL,
[systemd service](#running-as-a-service-systemd), optionally a
[reverse proxy](#https-with-a-reverse-proxy)), `curl` and `pg_dump` (package
`postgresql-client`, at least the version of the database server; it comes with the
`postgresql` package). Then create a user for the deployments that may only run the deploy
script as root:

```sh
sudo useradd --create-home --shell /bin/bash deploy
sudo install -m 755 -o root -g root deploy/buggywuggy-deploy /usr/local/sbin/buggywuggy-deploy
echo 'deploy ALL=(root) NOPASSWD: /usr/local/sbin/buggywuggy-deploy' \
  | sudo install -m 440 -o root -g root /dev/stdin /etc/sudoers.d/buggywuggy-deploy
sudo visudo -cf /etc/sudoers.d/buggywuggy-deploy
```

The script reads the port and the database settings (`BUGGYWUGGY_PORT`, `BUGGYWUGGY_DB_URL`,
`BUGGYWUGGY_DB_USER`, `BUGGYWUGGY_DB_PASSWORD`) from `/etc/buggywuggy/buggywuggy.env`; it reads
that file, it does not execute it. The service, paths and the number of backups to keep are at
the top of the script.

**An SSH key for the workflow.** Make a key pair without a passphrase, only for this, and allow
it for the user `deploy` on the test server:

```sh
ssh-keygen -t ed25519 -N '' -C 'buggywuggy ci deploy' -f deploy_key
sudo install -d -m 700 -o deploy -g deploy ~deploy/.ssh
sudo install -m 600 -o deploy -g deploy deploy_key.pub ~deploy/.ssh/authorized_keys
ssh-keyscan TEST-SERVER > known_hosts    # check the fingerprint with ssh-keygen -lf known_hosts
```

**Forgejo.** In the repository settings, under *Actions*:

| Kind | Name | Value |
|---|---|---|
| Variable | `DEPLOY_HOST` | The host name of the test server. Without it the job `deploy-test` is skipped. |
| Variable | `DEPLOY_USER` | Optional; default `deploy`. |
| Secret | `DEPLOY_SSH_KEY` | The contents of `deploy_key` (the private key). |
| Secret | `DEPLOY_KNOWN_HOSTS` | The contents of `known_hosts`: the job only connects to a server with this host key. |

Then delete the local `deploy_key`. The Forgejo runner must be able to reach the test server
on port 22. The job runs on pushes to `main` only; pull requests and other branches are built
and tested, not deployed.

## Monitoring

| URL | Purpose |
|---|---|
| `/actuator/health` | Returns `{"status":"UP"}` when the application and its database are healthy. Use it for load balancers and monitoring. |
| `/actuator/health/liveness` | `UP` while the application itself runs, also when the database is down: for a liveness probe, so a database outage does not restart it. |
| `/actuator/health/readiness` | `UP` when the application has started and its database answers: for a readiness probe. |
| `/actuator/info` | Basic application information. |
| `/api/docs` | Interactive API documentation. |
| `/api/openapi` | The OpenAPI description of the REST API, for generating API clients. |

The application logs to standard output. With systemd, view it with `journalctl -u buggywuggy`.

## Troubleshooting

**The application does not start: "Connection refused" or "password authentication failed".**
Check `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` and `BUGGYWUGGY_DB_PASSWORD`, and check that
PostgreSQL accepts connections from this host (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Enable the extension once as a superuser (see [Preparing the database](#preparing-the-database))
and start again.

**"BuggyWuggy did not start: a key for secrets in the database is missing or wrong".**
A key that encrypted secrets in the database is gone, or another key is given (for example
after a move to new hardware or to Kubernetes, or a lost data directory). Give the original key
back; the message names the variable and the file it looked for. Do not let BuggyWuggy make a
new one: see [Keys for secrets](#keys-for-secrets), also for what to do when the key is truly
lost.

**"There is no key … BUGGYWUGGY_SECRETS_GENERATE is false".**
A new installation without keys: generate them with `java -jar buggywuggy.jar secrets generate`
and give them as described in [Keys for secrets](#keys-for-secrets).

**On Kubernetes: "Invalid value '${BUGGYWUGGY_PORT:8080}' for configuration property 'server.port'".**
Kubernetes gives every pod variables for each Service in its namespace; for a Service named
`buggywuggy` one of them is `BUGGYWUGGY_PORT=tcp://…`, which BuggyWuggy reads as its port. Set
`enableServiceLinks: false` in the pod spec, as the [examples](#running-on-kubernetes) do.

**No e-mails arrive.**
Open **Administration → E-mail**. If it says that sending mail is not configured, set
`buggywuggy.mail.host` and restart. Otherwise use **Send test mail**: an error message from the
mail server is shown right away. Mails that failed repeatedly are listed with their error and
can be sent again. Also check that users have an e-mail address, did not turn notifications
off in their profile, and remember that mails are combined and sent after a minute of quiet.

**The log says "a template could not be written".**
BuggyWuggy found no configuration file and may not create one at the location in the message.
This is harmless: it starts with the built-in defaults and the environment variables. Create
the file yourself with `java -jar buggywuggy.jar config-template`, see
[Configuration file](#configuration-file).

**My changes in the configuration file have no effect.**
Check on **Administration → E-mail** which configuration file is used, that you removed the `#`
in front of the setting *and* in front of the keys above it, that the indentation is unchanged,
and that you restarted BuggyWuggy. Also check that the setting is not set as an environment
variable as well (for systemd in `/etc/buggywuggy/buggywuggy.env`).

**An import fails with "The server refused the access token" or "may not read".**
The token is wrong, expired, or lacks read access to repositories or issues. Create a new one in
Forgejo under *Settings → Applications*, on GitHub under *Settings → Developer settings*, or in
GitLab under *Preferences → Access tokens* (scope `read_api`). For Jira Cloud, enter the
e-mail address of the account that owns the API token; for a Jira personal access token, leave
the username empty. Redmine ignores API keys, and usernames and passwords, until an administrator turns on
*Enable REST web service* (*Administration → Settings → API*). Trac answers "No XML-RPC
interface" when the TracXMLRPC plugin is missing or turned off, and "may not read" when the
user lacks the XML_RPC permission. For a
private repository the
token's user must be able to see the repository; for a GitHub organisation that requires it, the
token must also be approved for (or authorised with SSO by) the organisation.

**An import seems to stand still.**
Look at the status line: it probably waits for the rate limit of the source, and says until
when. Imports of GitHub wait at most an hour at a time. The log on the import's page, or
`journalctl -u buggywuggy`, shows what it did last.

**Attachments of a GitHub import were not copied.**
GitHub only hands out the files of private repositories to a logged-in browser. The texts keep
the links to the originals; the log lists each file that was not copied.

**An import is "Interrupted".**
BuggyWuggy was stopped while the import ran. Use **Run again**: what was already imported is
skipped.

**I lost the setup token.**
Restart BuggyWuggy. As long as no administrator has been created, a new token is written to the
log at every start. Alternatively set `BUGGYWUGGY_SETUP_TOKEN`.

**Logging in works, but every change fails with "403 Forbidden".**
The browser must send back the `XSRF-TOKEN` cookie as a header. This fails when a proxy strips
cookies or headers, or when BuggyWuggy is reached through different host names. Make sure
users always use one URL, and that the proxy passes cookies unchanged.

**Users are logged out immediately behind HTTPS, or cannot log in over plain HTTP.**
`BUGGYWUGGY_SECURE_COOKIES=true` only works over HTTPS. Use `false` for plain-HTTP test
installations.

**"Too many failed login attempts".**
Wait 15 minutes, or have an administrator reset the password.
