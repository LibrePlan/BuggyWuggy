# Plan: configuration and secrets from the environment

Status: done, released in 3.3.0; decisions of 2026-12-03 below. Branch: `plan/env-config`. Step 1 of 4 towards running
BuggyWuggy on Kubernetes and platforms without a persistent disk; background in GitHub issue #2.

## Why

BuggyWuggy keeps its encryption keys in `data-dir/secrets/` and creates them on first use. On
Kubernetes, and on platforms such as Heroku, the disk of a container is temporary: after a
restart the keys are gone, BuggyWuggy silently makes new ones, and everything they encrypted in
the database (second-factor secrets, webhook secrets, the AI server's API key) can no longer be
read. Configuration and secrets have to come from the environment instead, and a missing key
must stop BuggyWuggy instead of being replaced.

## The four steps (decided 2026-12-03)

1. **This plan:** keys and secret settings from environment variables, `_FILE` variables or the
   secrets directory; stop instead of replacing a key; generate the keys once.
2. **Attachments in S3-compatible storage:** GitHub PR #3 by Erik van Zijst, taken over with
   his commit (he stays its author) and built on. With S3 the upload of a backup to restore goes
   to the bucket too (own prefix), and the restore gets a check box *Verify existing attachments
   with SHA-256* (slower, catches damaged files of the same size).
3. **Storage in the web interface:** Administration → Storage shows where attachments are, tests
   the connection and moves existing attachments between disk and S3 as a background job. The S3
   settings can be set there too, the secret key encrypted in the database with a key of this
   plan; settings from the configuration or environment win and are shown disabled with a "?".
4. **Kubernetes:** documentation with an example Deployment, Secret and ConfigMap. A first
   version is part of this plan (*Running on Kubernetes* in docs/installation.md, with
   `docs/kubernetes/`), still with a volume for the attachments; after step 2 it can do without.

## What is on disk today

| What | Where | After the four steps |
|---|---|---|
| Keys for secrets in the database | `secrets/two-factor.key`, `webhook.key`, `ai-server.key` | environment, `_FILE` or secrets directory (this plan) |
| Attachments | `attachments/` | disk or S3 (step 2) |
| Uploaded backups waiting to be restored | `restore/` | disk, or the bucket with S3 (step 2) |
| Donation comic cache | `cache/xkcd/` | may be lost: unchanged |
| Configuration template, written on first start | `config/application.yml` | off with `BUGGYWUGGY_CONFIG_GENERATE=false` (documented here) |

Everything else is in the database.

## Design

### The keys

Each key (32 random bytes) is read from the first source that has it:

1. `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY`: the key in
   Base64 (44 characters).
2. The same names with `_FILE`: a file with the key, either the 32 bytes themselves or Base64
   text (so both a Kubernetes Secret made from the key files and one made from text work).
3. `data-dir/secrets/<name>.key`, as today.

A wrong length or invalid Base64 stops BuggyWuggy at start-up, naming the variable or file (never
the value).

**Stop instead of replacing.** BuggyWuggy records the fingerprint (SHA-256) of every key in the
database when the key is first used (backups already record those of the two-factor and webhook
keys; the AI server key is added there too). At start-up, and before a key is created, it
compares:

- a recorded key that is now missing or different: BuggyWuggy does not start, and says which key,
  where it looked, and that the secrets encrypted with it would be lost;
- no key and nothing recorded (a new installation): the key is created in the secrets
  directory, as today, unless `BUGGYWUGGY_SECRETS_GENERATE=false`; then BuggyWuggy does not
  start and says how to generate the keys.

So an existing installation whose disk disappears stops with a clear message instead of
quietly losing its second-factor logins.

### Secret settings with `_FILE`

Every setting that is an environment variable `BUGGYWUGGY_<X>` can also be given as
`BUGGYWUGGY_<X>_FILE`: the path of a file holding the value (a trailing newline is dropped).
This covers the database password, the mail password, the setup token, single sign-on client
secrets and later the S3 keys, without a list per setting. Order: `BUGGYWUGGY_<X>` first, then
`_FILE`, then the configuration file. When both `BUGGYWUGGY_<X>` and `BUGGYWUGGY_<X>_FILE` are
set, the plain variable wins and the log warns. A `_FILE` that cannot be read stops start-up.

Spring Boot's own `spring.config.import=configtree:/run/secrets/` keeps working for those who
prefer it; the documentation mentions it.

### Generating the keys once

```
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

writes `two-factor.key`, `webhook.key` and `ai-server.key` (never overwriting a file). The
Secret can be mounted read-only as `data-dir/secrets/`, or each key given as a variable:
`secrets generate --format env` prints `BUGGYWUGGY_TWO_FACTOR_KEY=…` lines instead.

`java -jar buggywuggy.jar secrets export --format env` prints the keys of an existing installation
in the same way, to move it to Kubernetes without losing second-factor logins and webhook
secrets. Both commands run without starting the server or touching the database.

### What the administrator sees

Administration → Backups gets a short list of the keys and where each comes from: *environment
variable*, *file (BUGGYWUGGY_…_FILE)* or *secrets directory*; never the value.

## Documentation

- `docs/installation.md`: a section *Configuration from the environment* with a table of every
  `BUGGYWUGGY_*` variable (a test checks that each one in `application.yml` is in the table), the
  `_FILE` rule, the keys, `secrets generate` / `export`, and moving an installation.
- `docs/systemd/buggywuggy.env` and `config-template.yml`: the new variables.

## Tests

- Key sources in each order, Base64 and raw files, wrong lengths; the start-up stops (missing
  recorded key, changed key, generation switched off) with their messages, without the value.
- `_FILE` for an arbitrary setting, both set, unreadable file.
- `secrets generate` and `export`: files, `--format env`, no overwriting; the server starts with
  the generated keys in each source.
- An installation started with keys in the secrets directory, restarted with the same keys as
  variables: second-factor login and webhook signatures still work.

## Decided (2026-12-03)

1. The variable names `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`,
   `BUGGYWUGGY_AI_SERVER_KEY`.
2. `BUGGYWUGGY_SECRETS_GENERATE` defaults to `true`; documented as `false` for Kubernetes.
3. Existing installations: the first start of this version records the current keys; from then
   on they are compared. Besides, a key that is missing while the database holds secrets it
   encrypted (a user with a second factor, a webhook secret, the AI server's API key) stops
   start-up even when nothing was recorded yet.
4. The installation guide gets a chapter *Running on Kubernetes*.

## As built

- `common/SecretKeys` (sources, without Spring, also for the command), `SecretKeyFile` (no
  longer creates a key on first use), `SecretKeyCheck` (start-up check, fingerprints in
  `application_setting` key `secrets.keys`), `SecretKeyFailureAnalyzer` (readable start-up
  failure), `FileVariables` (`_FILE`, an `EnvironmentPostProcessor`), `SecretsCommand`.
- Backups now record the fingerprint of the AI server key too; a restore of a backup with
  another AI server key removes the stored API key (older backups without it keep it), and a
  restore always records this installation's fingerprints, not those of the backup.
- Administration → Backup lists the keys and their sources (`BackupStatusResponse.keys`).
- `scripts/try-branch.sh restart` (same database and data directory, the caller's variables);
  with `BW_TRY_DUMP` the copy's encrypted secrets and fingerprints are removed before the start.
- Checklist: [checklists/env-config.md](checklists/env-config.md).

## Notes for deployment

- bw-t and bw-p keep their data directory: the first start records their keys; nothing to do.
- A copy of a production database started with another data directory (as `BW_TRY_DUMP` does)
  now stops instead of starting with unreadable secrets: remove the secrets and the
  `secrets.keys` setting first, as the try script does.
