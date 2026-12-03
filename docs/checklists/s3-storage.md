# Checklist: attachments in S3-compatible storage

Manual test of [plan-s3-storage.md](../plan-s3-storage.md) with `scripts/try-branch.sh` (seed:
`scripts/seed/s3-storage.sh`: issues in TRY with three attachments) and `scripts/try-garage.sh`
(a throwaway Garage in Docker). Log in as the administrator of the script's output. Run the
commands from the root of the checkout.

## On disk (the default)

- [ ] `scripts/try-branch.sh --working-tree` without S3 variables: the log says nothing about a
      bucket; `find target/try/data/attachments -type f | wc -l` is 3.
- [ ] Download a backup under **Administration → Backup**.
- [ ] Damage a file without changing its size:
      `f=$(find target/try/data/attachments -type f -size -100c | head -1); printf X | dd of=$f bs=1 count=1 conv=notrunc`
      (`cat $f` starts with an X now).
- [ ] Restore the backup **without** *Verify existing attachments with SHA-256*: afterwards the
      file still starts with an X (same size: counted as the backup's file). The last restore
      line says nothing about verifying.
- [ ] Restore it again **with** the check box (its help says the restore takes longer): the
      file is right again, and the last restore line says *1 damaged file was replaced*. Also in
      Dutch. `grep "damaged ones replaced" target/try/server.log`.

## In the bucket

- [ ] `scripts/try-branch.sh stop`, then `eval "$(scripts/try-garage.sh)"` and
      `scripts/try-branch.sh --working-tree`. The log says
      *Attachments are stored in s3://buggywuggy/attachments/*; `target/try/data` has no
      `attachments` directory; `scripts/try-garage.sh ls` shows 3 objects.
- [ ] The attachments of the TRY issues open and download; a new one adds an object, deleting
      it removes it again (`scripts/try-garage.sh ls`).
- [ ] Download a backup: it holds the three files. Upload it under **Restore**: the bucket has
      one object more (`restore/<id>.zip`), and `ls /tmp/buggywuggy-restore` shows the working
      copy. *Choose another file* removes both.
- [ ] Upload it again and restore, with the check box: done, the attachments open, and
      afterwards the bucket holds only the attachments again (the upload is gone), and so does
      `/tmp/buggywuggy-restore`.
- [ ] **The secret as a file:** `echo -n "$BUGGYWUGGY_S3_SECRET_ACCESS_KEY" > /tmp/s3-secret`,
      `unset BUGGYWUGGY_S3_SECRET_ACCESS_KEY`, `export BUGGYWUGGY_S3_SECRET_ACCESS_KEY_FILE=/tmp/s3-secret`,
      `scripts/try-branch.sh restart`: it starts and the attachments open.
- [ ] **Wrong settings:** `export BUGGYWUGGY_S3_BUCKET=nope`, restart: it does not start, and
      the log explains the bucket problem without a stack trace and without the secret. Then
      `export BUGGYWUGGY_S3_BUCKET=buggywuggy`.

## Documentation

- [ ] **Help → Installation guide**: *Attachment storage* lists `BUGGYWUGGY_S3_RESTORE_PREFIX`
      and the `_FILE` advice for the secret; *From the web interface* explains the check box and
      where the upload waits; *Running on Kubernetes* offers the example without a volume
      (`docs/kubernetes/buggywuggy-s3.yaml`) first.
- [ ] Optional, with a local cluster: apply `docs/kubernetes/buggywuggy-s3.yaml` against a
      bucket, add an attachment, delete the pod: the new pod shows the attachment.

Afterwards: `scripts/try-branch.sh stop` and `scripts/try-garage.sh stop`.
