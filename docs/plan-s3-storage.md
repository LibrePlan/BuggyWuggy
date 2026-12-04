# Plan: attachments in S3-compatible storage

Status: done, released in 3.4.0 (2026-12-04). Branch: `plan/s3-storage`. Step 2 of 4 towards running BuggyWuggy on
Kubernetes and platforms without a persistent disk (see [plan-env-config.md](plan-env-config.md));
background in GitHub issue #2.

## Starting point: GitHub PR #3

Erik van Zijst's pull request *Store attachments in S3-compatible object storage (opt-in)* is
taken over as his own commit (6bbd31a on this branch, cherry-picked onto main after
plan/env-config). What it brings:

- `BlobStore` with `FileSystemBlobStore` (the default, `data-dir/attachments/`) and
  `S3BlobStore` (AWS SDK v2, streamed uploads with bounded memory: one PutObject below 8 MiB,
  otherwise a multipart upload that is aborted on failure; the same object names as the files
  on disk, `<prefix><xx>/<key>`, so moving between the stores is a plain copy).
- Settings `buggywuggy.attachment-storage.*` (`BUGGYWUGGY_ATTACHMENT_STORAGE`,
  `BUGGYWUGGY_S3_*`); empty settings fall back to the AWS SDK defaults. The bucket is checked at
  start-up; `AttachmentStorageFailureAnalyzer` explains wrong settings.
- Backup and restore through `BlobStore` only. The restore no longer swaps directories: it
  stores the attachments the current data does not have, swaps the database, and then deletes
  the blobs only the replaced data referred to; a failed restore deletes what it stored.
- The attachment and backup/restore suites run a second time against Garage in Testcontainers.

**Review (2026-12-03).** No signs of a supply-chain attack: only the official AWS SDK (BOM
2.59.13), no build or CI changes, the Garage image only in tests. The restore order is sound:
nothing of the current data changes before the database swap, and the blob deletes after it
never fail the restore (both stores log and go on).

## Decisions (2026-12-03)

1. S3 settings in the configuration file or documented environment variables. Settable in the
   web interface as well later (step 3), the secret encrypted in the database with a key of
   plan-env-config; configuration and environment then win.
2. PR #3 taken over with Erik as author of his commit; the rest built on top.
3. A restore skips an attachment that is already stored with the backup's size. A check box
   *Verify existing attachments with SHA-256* also compares the checksum and replaces a damaged
   file; slower, so off by default.
4. With S3, the upload of a backup to restore goes to the bucket first, under its own prefix.

## As built on top of PR #3

- **Verify.** `StartRestoreRequest.verifyAttachments`; the restore reads every stored
  attachment of the right size and replaces one with another SHA-256. The number replaced is
  recorded in `backup.last-restore` (`attachmentsRepaired`) and shown on the page.
- **Uploads in the bucket.** `RestoreUploads`: with `S3BlobStore` the zip is stored under
  `buggywuggy.backup.s3-prefix` (`BUGGYWUGGY_S3_RESTORE_PREFIX`, default `restore/`) as
  `<uuid>.zip`, with a working copy in `java.io.tmpdir/buggywuggy-restore/` (a zip needs random
  access). An instance without the working copy fetches it again and checks it again. Cleaning
  only removes `<uuid>.zip` objects, so the prefix may be shared. On disk nothing changes
  (`data-dir/restore/`).
- **`_FILE`** works for `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` through plan-env-config; documented.
- **Kubernetes.** `docs/kubernetes/buggywuggy-s3.yaml`: no volume, the data directory an
  `emptyDir`, `/tmp` with room for a backup. Still one replica: maintenance during a restore is
  per instance.
- **Manual test.** `scripts/try-garage.sh` (Garage in Docker, prints the exports),
  `scripts/seed/s3-storage.sh`, [checklists/s3-storage.md](checklists/s3-storage.md).

## Later

- Step 3: Administration → Storage: where the attachments are, test the connection, move
  existing attachments between disk and S3 as a background job, S3 settings in the GUI.
- Step 4 is mostly done here; the official container image on GHCR is a small plan of its own.
- Several replicas would need the maintenance state of a restore in the database.
