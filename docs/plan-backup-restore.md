# Backup and restore from the web interface

Status: built (branch `plan/backup-restore`) · Last updated: 2026-11-30 · See also: [installation.md](installation.md) (*Backup and restore → From the web interface*), [plan-release-2.0.md](plan-release-2.0.md)

An administrator makes a complete backup of a BuggyWuggy installation with one button, **Backup data**: a zip file with the database and the attachment files, downloaded by the browser. **Restore data** takes such a zip file, checks it, empties the database and the attachment store, and loads the backup. Useful to move an installation to another server, to make a test copy of production, or to go back after a mistake, without `pg_dump`, shell access or knowledge of PostgreSQL.

## What exists today

- The database is PostgreSQL; the schema is made by Flyway (`flyway_schema_history`, now V105). There are 77 tables, two of them for login sessions (`spring_session`, `spring_session_attributes`).
- Attachments are files under `<data dir>/attachments/<xx>/<uuid>`, only ever added or deleted, never changed. The database knows which key belongs to which attachment.
- `<data dir>/secrets/` holds two keys (`TwoFactorKey`, `WebhookKey`) that encrypt the second-factor secrets and the webhook secrets in the database. `<data dir>/cache/` holds nothing that needs a backup.
- The configuration (database, mail, single sign-on, …) is in the configuration file and environment, not in the database.
- Background jobs write to the database on their own: the mail outbox, notifications, webhooks, inbound mail, process deadlines.
- [installation.md](installation.md) describes a backup with `pg_dump` and `rsync`; that stays the advice for scheduled backups.
- Demo mode is chosen at build time (`build.demo=true`), not in the database.

## Goal

### Backup data

- **Administration → Backup** (new tab), button **Backup data**. The browser downloads `buggywuggy-<host>-<yyyy-MM-dd-HHmm>.zip`, streamed: no copy on the server, no size limit other than the disk of the person who downloads it.
- The zip contains:

  | Entry | Content |
  |---|---|
  | `manifest.json` | what the backup is (below); the **last** entry, as the checksums are only known once the rest is written (a restore reads it first; a zip with random access needs no unpacking for that) |
  | `database/<table>.copy` | every table except the sessions, in PostgreSQL's `COPY … TO STDOUT` text format |
  | `attachments/<xx>/<uuid>` | every attachment file the database refers to |

- `manifest.json`:

  ```json
  {
    "format": "buggywuggy-backup",
    "formatVersion": 1,
    "applicationVersion": "2.0.14",
    "commit": "9d7214f",
    "demo": false,
    "databaseVersion": "105",
    "createdAt": "2026-11-27T14:03:00Z",
    "createdBy": "admin",
    "postgresVersion": "16.4",
    "tables": [{ "name": "issue", "rows": 2283, "sha256": "…" }],
    "attachments": { "files": 412, "bytes": 183500211 },
    "secretKeys": { "two-factor": "sha256 of the key", "webhook": "sha256 of the key" }
  }
  ```

  The checksums cover every entry, so a damaged or edited zip is noticed before anything is deleted. `secretKeys` holds a SHA-256 hash of each key file in `<data dir>/secrets/`, never the keys themselves (see *The keys of the second factor and the webhooks*).
- **A consistent snapshot**: all tables are read in one `REPEATABLE READ, READ ONLY` transaction, so the backup is a single moment while BuggyWuggy keeps running. Attachments are read after that, by the keys in the snapshot; a file that has been deleted in the meantime is the only possible gap, and is reported in the manifest (`missingFiles`), not an error.

### Restore data

- Same tab, button **Restore data**: choose a zip file. Uploading shows a progress bar; the file goes to `<data dir>/restore/` (a separate limit, not the 50 MB of attachments).
- **Check, without changing anything**, and show the result:
  - `manifest.json` exists, `format` and `formatVersion` are known;
  - `databaseVersion` is not newer than this installation (an older backup is fine, see below);
  - `demo` is the same as this installation;
  - every entry has the checksum and the row count of the manifest; no other entries, no paths outside the zip (`../`), no symbolic links;
  - the free disk space is enough for the attachments.

  The page shows the manifest in words: *Backup of BuggyWuggy 2.0.14 made on 27 November 2026 at 15:03 by admin: 2283 issues, 666 users, 412 attachments (175 MB). Restoring deletes all current data.*
- **Confirm**: type `RESTORE` and enter your password again (and the second factor when you have one).
- **Restore**, while BuggyWuggy is in **maintenance mode**: every other request gets *503 BuggyWuggy is restoring a backup* (the web interface shows a page that says so and reloads itself), and the background jobs pause.
  1. In one database transaction: drop the schema and let Flyway recreate it up to the backup's `databaseVersion`; load every table with `COPY … FROM STDIN` (constraints deferred, triggers off); set every identity sequence to the highest id; then let Flyway migrate to the current version. An error anywhere rolls the whole transaction back: the old data is untouched.
  2. Only after the commit: unpack the attachments into `attachments.new/`, swap it with `attachments/` and delete the old directory.
  3. Empty the sessions: everyone, including the person who restored, logs in again (with the users and passwords of the backup).
- Progress is shown on the page (*Checking*, *Loading database: issue (12 of 75)*, *Attachments 210 of 412*, *Done*) and written to the server log.

## The keys of the second factor and the webhooks

The keys in `<data dir>/secrets/` are not in the backup: a backup that holds both the database and its keys would hand over every second-factor secret to whoever gets the zip. Instead the manifest holds a SHA-256 hash of each key file, and the restore compares it with the hash of the key file of this installation, per key:

| Key | Hash identical (same installation, or keys copied) | Hash different or key missing |
|---|---|---|
| `two-factor` | everyone keeps their second-factor configuration and recovery codes | second-factor login is reset for every user: `user_two_factor` and `user_recovery_code` are emptied; users who had it set it up again at their next login (the setting that requires it stays) |
| `webhook` | the webhook secrets keep working | all webhooks are switched off and their secret emptied; an administrator gives each a new secret (*New secret*) under **Administration → Webhooks** and switches it on |

**A restore on the same server never disturbs second-factor login or webhooks:** its key files are the ones the backup was made with, so both hashes are identical and nothing is reset. Users have the second-factor configuration of the moment of the backup (someone who set it up later sets it up again; someone who switched it off later has it again), and webhooks the secrets of that moment, which still decrypt.

The check result says beforehand which of the two happens (*Second-factor login: kept* or *Second-factor login: reset for 12 users*), so the administrator can first copy the `secrets` directory of the old server when they want to keep it. The reset happens in the same transaction as the restore.

## Rules

- **Administrators only:** everyone with the global permission *Administer BuggyWuggy* (by default the group `administrators`) and system administrators, as for the rest of Administration. A backup contains every password hash, e-mail address and restricted issue, and a restore replaces everything, so the restore asks for the password (and second factor) again.
- **Restore never starts on a backup it has not checked completely.** Everything that can be checked is checked before the first delete.
- **Old backups can be restored**: the backup's schema version is recreated first, and the normal migrations bring the data to the current version, as an upgrade would. A backup of a newer BuggyWuggy is refused: *upgrade first*.
- **Not in a backup:** login sessions, the configuration file and environment, `secrets/` (only a hash of each key, see above), `cache/`.
- **After a restore nothing is sent twice by accident:** the mail outbox, notifications and webhook deliveries that were waiting in the backup are marked as cancelled, not sent; inbound mail continues from what the mail server still has.
- **Logged:** every backup and restore is written to the server log with who, when and the manifest; the restore also keeps its manifest in `application_setting` (*Last restored on … from a backup of …*, shown on the tab).
- **Demo installations** cannot restore a backup of a normal installation, and the other way round.
- The advice for **scheduled** backups stays `pg_dump` and `rsync` (installation guide); the buttons are for moving, copying and going back by hand.

## REST API

- `GET /api/v1/admin/backup`: the zip, streamed (`Content-Disposition: attachment`). Administrators (`/api/v1/admin/**`).
- `POST /api/v1/admin/restore` (multipart, the zip): stores and checks it; answers the manifest and the checks with an id. Nothing is changed.
- `POST /api/v1/admin/restore/{id}/start` with `{"confirmation": "RESTORE", "password": "…", "code": "…"}`: starts the restore; `202`.
- `GET /api/v1/admin/restore/{id}`: the check result again; `DELETE /api/v1/admin/restore/{id}`: throws a checked, not started upload away.
- `GET /api/v1/maintenance` (no login needed): whether a restore is running and how far it is, for the page that waits.
- `GET /api/v1/admin/backup/status`: the last restore, and what the current user must enter to confirm one.

## Implementation steps

1. **Server, backup:** `BackupService` writing the zip to a `StreamingResponseBody` with PostgreSQL's `CopyManager` per table (no `pg_dump` needed on the server, no matching PostgreSQL version), manifest with checksums, attachments by key. The list of tables comes from the database (`information_schema`), minus the excluded ones, so new tables are backed up without changing this code.
2. **Server, restore:** upload to `<data dir>/restore/`, the checks, maintenance mode (a filter and a flag the schedulers look at), the transaction with Flyway `clean` + `migrate(target)` + `COPY FROM` + sequences + `migrate`, the attachment swap, sessions emptied, pending mail and webhooks cancelled.
3. **Web:** Administration → Backup with both buttons, the check result, the confirmation, the progress, and the maintenance page.
4. Seed (`scripts/seed/backup-restore.sh`: attachments and a second-factor user in TRY), checklist, installation guide (*Backups*: the buttons, what is and is not in them, the keys), user guide (none: administrators only), domain model (`application_setting` key).

## Tests

- Backup then restore on the same installation: every table has the same rows (compared per table), every attachment the same bytes, the sequences continue after the highest id.
- A backup made at V104 (with UpgradeFrom1xTest's data) restores into V105 and gets the new roles.
- Backup and restore on the same installation (same `secrets/`): every user keeps second-factor login and recovery codes, webhooks keep their secrets. A different two-factor key: `user_two_factor` and `user_recovery_code` are empty, users log in with password only and set it up again; a different webhook key: the webhook secrets are empty. The check result announced exactly this.
- Refused before anything is deleted: a changed byte in a table, an extra entry, `../` in a name, a newer `databaseVersion`, a demo backup on a normal installation, a wrong password, a missing `RESTORE`.
- A failure halfway through loading (a broken last table) leaves the old data and attachments as they were.
- During the restore other requests get 503 and no scheduled job writes; afterwards all sessions are gone.
- Administrators only: 403 for a user without *Administer BuggyWuggy*; a member of the group `administrators` who is not a system administrator may back up and restore.
- A large backup (performance profile: 50 000 issues, 1 GB of attachments) streams with a fixed amount of memory.

## Decisions taken (2026-11-27)

1. **The keys of `secrets/`** are not in the backup; a hash of each key file in the manifest decides whether second-factor login and the webhook secrets are kept (always on the same server) or reset (see *The keys of the second factor and the webhooks*).
2. **Who:** administrators: everyone with *Administer BuggyWuggy*, and system administrators.
3. **Database format:** BuggyWuggy's own export, `COPY` per table; no `pg_dump` on the server.
4. **The download:** streamed straight to the browser; nothing is kept on the server.
5. **Plan branch:** `plan/backup-restore`.

## As built

- **Package `org.buggywuggy.backup`:** `BackupService` (the zip), `RestoreService` (upload, check, start, the restore in a thread of its own), `Maintenance` (the state, the 503 filter and a decorator that makes every scheduled job skip its run during a restore), `DatabaseSchema` (tables, generated columns left out, foreign keys, identity columns, from the catalog), `BackupController`.
- **The manifest is the last entry** of the zip, not the first: the checksums of the tables and files are only known once they are written. A zip that broke off while downloading therefore has no manifest and is refused.
- **Per table the column list** is in the manifest; generated columns (the search vectors) are left out and computed again.
- **The restore**: `bw_restore` is made by Flyway at the backup's version, with own connections (search path `bw_restore, public`, so `pg_trgm` in `public` is found); foreign keys are dropped, the tables emptied (the migrations' seed rows) and loaded with `COPY … FROM STDIN`, the row counts compared, the foreign keys added again (which checks the backup), then Flyway migrates `bw_restore` to the current version. The attachments are then stored through the `BlobStore` under their own keys, with their checksums checked, except those the current data already has with the same size: a key is a random UUID that is never reused for other contents. Files the current data refers to are thus never changed before the swap, and the ones the restore stored are deleted again when it fails. One transaction then drops the foreign keys of the real schema, truncates every table (the sessions too), inserts every table from `bw_restore` (`overriding system value` for identity columns), sets every identity sequence after the highest id, adds the foreign keys again, cancels waiting mails, notifications and webhook calls, resets second-factor login and webhooks when the keys differ, and records the restore in `application_setting` (`backup.last-restore`). After the commit the attachments that only the replaced data referred to are deleted, and `bw_restore` is dropped.
- **Attachments in object storage** (2026-11-30): backup and restore only use the `BlobStore` interface, so they work the same with attachments on disk and in an S3 bucket (`S3BlobStore`). Until then the restore unpacked the attachments into `attachments.new` and swapped the directories, which needs a file system. The disk space check applies only to attachments on disk.
- **Confirmation:** `RESTORE`, the password, and the second-factor code when the user has one. Users without a password (single sign-on only) must have logged in at most 15 minutes ago.
- **The upload** is the request body (`application/zip`), not multipart, so the 200 MB limit of attachments does not apply; it is stored in `<data dir>/restore/` (one upload at a time) and deleted after the restore. The reverse proxy templates allow any size and an hour for `/api/v1/admin/restore` only.
- **A restore is refused** while an import is running.
- **Web:** *Administration → Backup* (both buttons, the check result with what happens to second-factor login and webhooks, the confirmation); `MaintenanceOverlay` covers every page with the progress once the API answers 503, and shows *Log in* when the restore is done, or the error when it failed.
- **Tests** (`BackupRestoreIntegrationTest`, and `S3BackupRestoreIntegrationTest`: the same with attachments in a bucket of Garage): backup and restore with attachments (one deleted after the backup comes back, one added after it is deleted with its file), a second-factor user and sequences; other keys reset second-factor login and webhooks; a changed byte, an extra entry (`../../evil.sh`), a newer version, a demo backup, no manifest and no zip are refused before anything changes; a restore that fails while loading leaves the data as it was; a restore that fails while storing attachments deletes those it stored; a backup of a V104 database is migrated (V105 adds its roles); only administrators; 503 during a restore while `/api/v1/maintenance` and `/api/v1/version` answer.
- **Performance test** (`BackupRestorePerformanceTest`, only with `-Pperformance`): 50,000 issues, 200,000 comments and 1 GB of attachments in 256 random files, downloaded to a file and restored from it through the API. A sampler forces a garbage collection every second, so only heap that is kept counts; at most 256 MB is allowed. Measured on a 12-core development machine (2026-11-27): backup 21.7 s (zip 1,026 MB, 8 MB heap kept), upload and check 2.7 s, restore 28.1 s (no heap kept). Since the restore keeps attachments that are still there, the test deletes their files after the backup, so the restore still stores all of them.
- **Found by that test, V106:** `comment.reply_to_comment_id`, `comment.split_issue_id`, `attachment.comment_id` and `inbound_mail.comment_id` had no index, so every deleted comment or issue scanned those tables for the foreign key: deleting 100,000 of 200,000 comments took more than ten minutes. V106 adds partial indexes; `DatabaseMigrationTest` checks that every foreign key to `issue` and `comment` has an index.
- Seed `scripts/seed/backup-restore.sh`, checklist [checklists/backup-restore.md](checklists/backup-restore.md).

