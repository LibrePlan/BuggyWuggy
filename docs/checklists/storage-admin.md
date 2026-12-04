# Checklist: Administration → Storage

Manual test of [plan-storage-admin.md](../plan-storage-admin.md) with `scripts/try-branch.sh`
(seed: `scripts/seed/storage-admin.sh`: issues in TRY with 23 attachments on disk) and
`scripts/try-garage.sh` (a throwaway Garage in Docker). Log in as the administrator of the
script's output. Run the commands from the root of the checkout.

Start Garage **without** `eval`, so the store type is not fixed by the environment:
`scripts/try-garage.sh`. It prints the values for the form (bucket `buggywuggy`, endpoint
`http://127.0.0.1:53900`, region `garage`, path-style on, the access key and its secret). Then
`scripts/try-branch.sh --working-tree`.

## The page

- [ ] **Administration** has a tab **Storage** between *AI server* and *Backup*; also in Dutch
      (*Opslag*) and one other language.
- [ ] It shows *Data directory* with the path, 23 attachments with their size, and the free
      space. No old copies.
- [ ] **Test the data directory**: four steps with ✓ and their time.
- [ ] **Test S3** and **Move to S3** are disabled with a "?" (no bucket yet).

## S3 settings

- [ ] Fill in the form with a wrong secret, **Test these settings**: red, *Connect* or *Write*
      fails with the error of Garage. **Save**: refused with the same error, nothing saved
      (reload).
- [ ] The right secret, **Save**: saved; the secret field is empty with *A secret is stored*.
      `psql` on the try database:
      `select key, value from application_setting where key like 'storage.%'` shows the settings
      without the secret in `storage.s3`, and `storage.s3.secret` as Base64 (not the secret).
- [ ] **Test S3** (the saved settings): green.
- [ ] `scripts/try-branch.sh stop`, `export BUGGYWUGGY_S3_REGION=garage`,
      `scripts/try-branch.sh --working-tree`: *Region* is disabled with a "?" naming
      `BUGGYWUGGY_S3_REGION`; the other fields can still be changed. `unset BUGGYWUGGY_S3_REGION`
      and restart.

## Moving to S3 and back

- [ ] **Move to S3**: a progress bar, then *Done*: 23 done. The page shows *S3 object storage*
      `s3://buggywuggy/attachments/`, and a yellow box: old copies remain in the data directory.
      `scripts/try-garage.sh ls` shows 23 objects.
- [ ] The attachments of the TRY issues open; a new attachment is in the bucket (24 objects),
      not under `target/try/data/attachments`.
- [ ] Restart: still S3, the old copies box is still there.
- [ ] **Check** (without checksums): *Done*, no problems.
- [ ] **Move to the data directory**: only the new attachment is copied, the rest is *already
      there*. The page shows the data directory again, old copies in S3.
- [ ] While the old copies are in S3, change the bucket on the form to `other` and save:
      refused (*old copies are still in S3*).
- [ ] **Remove the old copies**: the yellow box is gone, `scripts/try-garage.sh ls` shows 0
      objects.

## Problems

- [ ] Damage a file on disk without changing its size:
      `f=$(grep -rl "Damage this file" target/try/data/attachments); printf X | dd of=$f bs=1 count=1 conv=notrunc`.
      **Check** with *Also compare the SHA-256 checksums*: one problem *Wrong checksum*, with a
      link to its issue. Without the box: no problem.
- [ ] **Move to S3** now: fails before the switch, lists the damaged file; the page still shows
      the data directory. Delete that attachment in the issue, move again: done, the rest was
      already there.
- [ ] Start a check with checksums and click **Cancel**: *Cancelled*. During a move:
      `scripts/try-branch.sh restart` continues the move by itself after the start.
- [ ] While a job runs, **Save**, the other buttons and **Restore** under Backup are refused or
      disabled with a "?".

## The storage key and the environment

- [ ] **Backup → Keys for secrets** lists *Storage (S3 secret)*.
- [ ] Restore a backup made **before** a move, after the move: afterwards the page still shows
      the same storage and settings (a restore keeps them), and the attachments open.
- [ ] `scripts/try-branch.sh stop`, `eval "$(scripts/try-garage.sh)"` (fixes the type),
      start: **Move** is disabled with a "?", the link *Moving attachments by hand* opens the
      installation guide at that section; every S3 field is disabled with its variable.
- [ ] Without a storage key (remove `target/try/data/secrets/storage.key`,
      `export BUGGYWUGGY_SECRETS_GENERATE=false`, restart): it starts, the log says the key is
      missing, the secret field is disabled with a "?" explaining the key. Unset afterwards.

## Documentation

- [ ] **Help → Administrator guide**: *Administration* lists *Storage*; the section *Storage*
      explains the page, the move and the check; *Moving attachments by hand* sits under
      *Attachment storage*; *Keys for secrets* has the storage key and says it is optional.

Afterwards: `scripts/try-branch.sh stop` and `scripts/try-garage.sh stop`.
