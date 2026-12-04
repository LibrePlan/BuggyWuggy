# Plan: Administration → Storage

Status: done, released in 3.4.0 (2026-12-04). Branch: `plan/storage-admin` (on top of
`plan/container-image`). Step 3 of 4 (see [plan-env-config.md](plan-env-config.md) and
[plan-s3-storage.md](plan-s3-storage.md)).

## Why

Since plan-s3-storage, attachments can live in S3-compatible storage, but only by setting
variables or the configuration file before the start, and an installation that already has
attachments on disk has to copy them by hand (`aws s3 sync`) at the right moment. The aim: an
administrator sees where the attachments are and whether that works, and moves them to S3 (or
back) from the web interface, safely, while BuggyWuggy keeps running.

## What the administrator gets

**Administration → Storage**, a new page next to Backup, with three parts.

1. **Where the attachments are.** The store (*Data directory* with its path, or *S3* with
   bucket, prefix and endpoint), the number of attachments and their total size (from the
   database), the free space on disk (file store only), and per setting where it comes from:
   *environment variable*, *configuration file*, *this page* or *default*.
2. **Test the connection.** A button that writes a small test object, reads it back, compares
   it and deletes it, and shows each step with its time; an error is shown as the store gave it
   (access denied, no such bucket, wrong region, …). Also on the file store (rights, space).
3. **Check the attachments.** A background job that checks every attachment of the database
   against the store: present and of the right size, optionally with SHA-256 (slower). The
   result lists missing and damaged files with their issue and file name. Nothing is changed.

**S3 settings on this page** (decided 2026-12-03): bucket, prefix, endpoint, region, path-style
access, access key and its secret. The secret is write-only: once saved, the page shows only
that one is set, with *Change* and *Remove*. Saving tests first; settings that do not work are
not saved.

**Moving the attachments** between the data directory and S3 (both ways), as a background job
with progress, started from this page:

1. The administrator fills in (or already has) the target, tests it and clicks *Move the
   attachments to S3*. The page says how many files and bytes will be copied.
2. The job copies every attachment, oldest first, and checks each copy (size and SHA-256 from
   the stream it wrote; the database has the expected SHA-256). Uploads during the move keep
   going to the current store; the job copies them too in a final round.
3. When everything is copied, the job switches the active store in one step. From then on new
   uploads go to the target, and reads try the target first and fall back to the old store, so
   nothing is missing during and right after the switch.
4. The old copies stay until the administrator clicks *Remove the old copies* (after a check
   of the new store, which the page offers), so the move can be undone until then: *Move back*
   copies only what was added since.

The job survives a restart: it remembers the last attachment it copied and continues there;
copying again what is already there with the right size and checksum is skipped. It can be
paused and cancelled. A restore cannot start during a move, and a move not during a restore or
an import.

**Settings from the environment win.** A setting given as environment variable or in the
configuration file is shown disabled with a "?" that says where it comes from (as decided for
plan-env-config). When the store type itself is fixed that way (`BUGGYWUGGY_ATTACHMENT_STORAGE`),
the page cannot switch stores: *Move* is disabled with a "?" that explains how to move with
the target in the environment (see open question 3).

## Design

### Settings and the secret

- `application_setting` key `storage.s3`: the settings made on this page (JSON, without the
  secret), and `storage.s3.secret`: the secret, encrypted with a fourth key for secrets,
  **storage** (`BUGGYWUGGY_STORAGE_KEY`, `secrets/storage.key`), in the way of plan-env-config:
  the same sources, the same start-up check, `secrets generate`/`export` include it, the backup
  records its fingerprint, and a restore with another storage key removes the secret.
- `storage.active`: `file` or `s3`, the store that holds the attachments now, and during a
  move `storage.move` (from, to, state, last attachment id copied, counts). Set only by the move
  job; unset means the configured type (as today).
- Per setting the value is taken from: environment variable, configuration file, this page,
  default. `AttachmentStorageProperties` gets the origin of each value from Spring's property
  sources (the built-in `application.yml` in the jar counts as *default*).

### Stores at run time

- `BlobStores`: builds the stores from the settings and replaces them when the settings change,
  without a restart. `BlobStore` users keep injecting `BlobStore`: a `RoutingBlobStore` writes
  to the active store and reads from the active store, then the previous one (while
  `storage.move` says it still has copies).
- With several instances (not supported yet, see plan-s3-storage) the active store is read
  from the database; an instance notices a switch at the next read of the setting (cached for a
  few seconds). Noted here so the design does not get in the way.

### Jobs

- Table `storage_job` (migration V204): kind (`CHECK`, `MOVE`, `REMOVE_OLD`), from, to, status
  (as `import_job`: `RUNNING`, `DONE`, `FAILED`, `CANCELLED`, `INTERRUPTED`), counts (total,
  done, skipped, failed, bytes), last attachment id, started by and when, finished at, message,
  and for `CHECK` a list of problems (`storage_job_problem`: attachment id, kind `MISSING` /
  `SIZE` / `CHECKSUM`).
- One job at a time; at start-up a `RUNNING` move continues by itself, a check becomes
  `INTERRUPTED` (as imports do).
- The jobs read the attachments in pages by id, so memory stays flat for any number.

### Backup and restore

- The settings and the encrypted secret are in `application_setting`, so in a backup. **A
  restore keeps the storage settings of the installation it restores on** (like the key
  fingerprints in plan-env-config): a test copy restored from production must never start
  writing into production's bucket. The restore writes the backup's attachments into the
  current store, as now.

## API

- `GET /api/v1/admin/storage`: the store, its settings with their origin (never the secret,
  only whether one is set), counts, free space, the current or last job.
- `PUT /api/v1/admin/storage/s3`: the settings of this page (tested before saving);
  `DELETE /api/v1/admin/storage/s3/secret`.
- `POST /api/v1/admin/storage/test` (the saved settings, or those in the request).
- `POST /api/v1/admin/storage/jobs` with `{kind, verifyChecksums}`; `GET …/jobs/{id}` with
  progress and problems; `POST …/jobs/{id}/pause|resume|cancel`.

All for administrators (*Administer BuggyWuggy*).

## Documentation, translations, tests

- installation.md: *Attachment storage* gets *From the web interface* (the page, the move, the
  check, removing old copies, precedence of the environment); *Keys for secrets* the fourth key;
  *Running on Kubernetes* the advice to move before scaling the pod down to no volume.
- The page in all eight languages; the help "?" texts.
- Tests: settings origin and precedence; the secret never in a response or the log; test
  button errors from Garage (no bucket, wrong key); move file→S3 and back with uploads and
  deletes during the move; restart in the middle continues; cancel; a damaged copy fails the
  move without switching; reads fall back during the move; remove old copies; check job finds
  missing and damaged files; restore keeps the storage settings; restore and move exclude each
  other.
- Try script: `scripts/seed/storage-admin.sh` (attachments on disk) with `scripts/try-garage.sh`
  for the target; checklist `docs/checklists/storage-admin.md`.

## Decided (2026-12-04)

1. A fourth key for secrets, **storage** (`BUGGYWUGGY_STORAGE_KEY`), for the S3 secret set on
   this page.
2. A restore keeps the storage settings of the installation it restores on, always.
3. When the store type is fixed in the environment, the page does not move attachments: *Move*
   is disabled with a "?", and installation.md documents the move by hand (copy with
   `aws s3 sync` or `rclone` while BuggyWuggy is stopped, the object names are the file names;
   then set `BUGGYWUGGY_ATTACHMENT_STORAGE=s3`, start, and run *Check the attachments*).
4. Old copies are removed only by the administrator (*Remove the old copies*).
5. Moving works both ways from the start: disk → S3 and S3 → disk.

## As built

- Server: package `org.buggywuggy.storage`. `StorageSettings` (where each value comes from, the
  page settings in `application_setting`), `RoutingBlobStore` (the only `BlobStore`: writes to
  the active store, reads fall back to the old copies, deletes reach every store),
  `StorageStores` (opens the stores), `StorageJobs` (check, move, remove old copies, one at a
  time, in `storage_job`; V204), `StorageAdmin` and `StorageController`
  (`/api/v1/admin/storage`).
- A move copies everything while BuggyWuggy runs, then a last round with writes paused, and
  switches only when every copy matches its SHA-256 checksum. Pausing a move is cancelling it
  and starting again: what was copied is skipped.
- The storage key is **optional**: an installation without it (such as a Kubernetes Secret
  with three keys and `BUGGYWUGGY_SECRETS_GENERATE=false`) starts, and only the secret field of
  the page is unavailable. Backup and `secrets export` skip a missing optional key.
- A restore keeps `storage.%` in `application_setting`, marks a running storage job
  interrupted, and is refused while a storage job runs.
- Web: `pages/admin/StoragePage.tsx`, tab *Storage*; texts in all eight languages.
- Documentation: installation.md, *Administration → Storage* and *Moving attachments by hand*.
  Checklist: [checklists/storage-admin.md](checklists/storage-admin.md).
