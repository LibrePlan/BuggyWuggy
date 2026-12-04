# Checklist: configuration and secrets from the environment

Manual test of [plan-env-config.md](../plan-env-config.md) with `scripts/try-branch.sh` (seed:
`scripts/seed/env-config.sh`: a webhook and an AI server API key, both encrypted). Log in as
the administrator of the script's output. Run the commands from the root of the checkout;
`scripts/try-branch.sh restart` restarts the server on the same database and data directory
with the variables of your shell.

```sh
jar=target/try/buggywuggy.jar
data=target/try/data
```

## Where the keys come from

- [ ] **Administration → Backup** lists *Keys for secrets*: second-factor login, webhooks and AI
      server, each *Secrets folder* with its file under `target/try/data/secrets/`. Also in
      Dutch (profile language).
- [ ] `ls -l $data/secrets` shows three files of 32 bytes, `-rw-------`, in a `drwx------`
      directory.
- [ ] `java -jar $jar secrets export --format env --data-dir $data` prints three lines
      `BUGGYWUGGY_…_KEY=…` (44 characters after `=`).
- [ ] **As variables:** `eval "$(java -jar $jar secrets export --format env --data-dir $data | sed 's/^/export /')"`,
      then `mv $data/secrets $data/secrets.away` and `scripts/try-branch.sh restart`. It starts;
      the backup page says *Environment variable* with the variable names. The webhook and
      **Administration → AI server** (API key set) are unchanged.
- [ ] **As files:** `mkdir -p /tmp/bw-keys && cp $data/secrets.away/*.key /tmp/bw-keys/`, then
      `unset BUGGYWUGGY_TWO_FACTOR_KEY` and
      `export BUGGYWUGGY_TWO_FACTOR_KEY_FILE=/tmp/bw-keys/two-factor.key`, restart: *File
      (…_FILE)* for second-factor login, the other two still *Environment variable*.

## Stopping instead of replacing

- [ ] **Missing key:** `unset BUGGYWUGGY_WEBHOOK_KEY`, restart. The server does not start; the
      log starts with *BuggyWuggy did not start: a key for secrets in the database is missing or
      wrong*, names the webhook key, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_WEBHOOK_KEY_FILE`
      and the file, and shows no stack trace above the explanation. `ls $data/secrets` does not
      exist: no new key was made.
- [ ] **Another key:** `export BUGGYWUGGY_WEBHOOK_KEY=$(head -c 32 /dev/urandom | base64)`,
      restart. It does not start: *is not the key this installation used*. The log does not
      contain the key itself (`grep -c "$BUGGYWUGGY_WEBHOOK_KEY" target/try/server.log` is 0).
- [ ] **A bad value:** `export BUGGYWUGGY_WEBHOOK_KEY=nonsense`, restart: it does not start and
      the message says the variable holds no key of 32 bytes, without the value.
- [ ] **Back to normal:** `unset BUGGYWUGGY_TWO_FACTOR_KEY_FILE BUGGYWUGGY_WEBHOOK_KEY BUGGYWUGGY_AI_SERVER_KEY`,
      `mv $data/secrets.away $data/secrets`, restart: it starts, all three *Secrets folder*.
- [ ] **No generation:** `BUGGYWUGGY_SECRETS_GENERATE=false scripts/try-branch.sh --working-tree`
      (a new installation): it does not start, and the message tells to run
      `secrets generate --out`. Start again without the variable for the rest.

## Generating

- [ ] `java -jar $jar secrets generate --out /tmp/bw-new` writes three files (`-rw-------`);
      running it again refuses: *exists already; it is never overwritten*.
- [ ] `java -jar $jar secrets generate --format env` prints three new lines; `java -jar $jar
      secrets` prints the usage.

## `_FILE` for every setting

- [ ] `echo https://example.org/my-fork > /tmp/source-url`,
      `export BUGGYWUGGY_SOURCE_URL_FILE=/tmp/source-url`, restart: **Help → About** links to
      `https://example.org/my-fork`.
- [ ] `export BUGGYWUGGY_PORT_FILE=/tmp/source-url` (the script sets `BUGGYWUGGY_PORT` too),
      restart: it starts on port 18080 and the log warns that both are set.
- [ ] `export BUGGYWUGGY_SOURCE_URL_FILE=/tmp/nothing-here`, restart: it does not start; the
      message names `BUGGYWUGGY_SOURCE_URL_FILE`. Then `unset BUGGYWUGGY_SOURCE_URL_FILE BUGGYWUGGY_PORT_FILE`.

## Restore

- [ ] Download a backup (**Administration → Backup**) and restore it. Afterwards a restart
      starts normally (the restore keeps this installation's fingerprints).

## Documentation

- [ ] **Help → Installation guide** has *Keys for secrets* (under Configuration), *Running on
      Kubernetes*, `BUGGYWUGGY_SECRETS_GENERATE` and `_FILE` in the configuration table, and the
      two troubleshooting entries. The links to `docs/kubernetes/…` open the repository.
- [ ] Optional, with a local cluster (kind, minikube, k3d): build the image from
      `container/Dockerfile` (`scripts/build-image.sh`), follow *Running on Kubernetes* with a PostgreSQL in the
      cluster, log in, add an attachment, delete the pod: the new pod starts with the same keys
      and the attachment is still there.
