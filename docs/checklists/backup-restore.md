# Checklist: backup and restore

Manual test of [plan-backup-restore.md](../plan-backup-restore.md), on the try server of
`plan/backup-restore` (`scripts/try-branch.sh`, seed `scripts/seed/backup-restore.sh`).
Log in as `admin` / `buggywuggy-admin` unless said otherwise.

## Preparation

1. Log in as `uma` / `buggywuggy-try`, set up a second factor under **Profile → Security**
   with an authenticator app, and log out.
2. As admin, open **Administration → Backup**. The page shows both panels and no last restore.

## Backup

3. Click **Backup data**: the browser downloads `buggywuggy-<host>-<date>.zip` at once.
4. Open the zip: `database/` with one `.copy` file per table (no `spring_session`, no
   `flyway_schema_history`), `attachments/` with two files, and `manifest.json` with the
   version, `demo: false`, the database version and two hashes under `secretKeys`.
5. As a user without *Administer BuggyWuggy* (`piet`), `/api/v1/admin/backup` answers 403 and
   the **Administration** menu has no Backup tab.

## Refused before anything changes

6. Restore a zip that is no backup (zip any file): *This is no BuggyWuggy backup*.
7. Change one character in `database/project.copy` inside the backup zip and restore it: a
   checksum problem names that file. Nothing changed.
8. Choose another file / Cancel: the upload is thrown away.

## Restore on the same server

9. After the backup, create a project `NEW` and an issue in TRY, and delete the issue
   *Made after the backup*.
10. **Restore data…** with the backup of step 3: the upload shows its progress, then the
    contents (made by admin, 1 project, the issues, users, 2 attachments) and
    *Second factor: Kept*, *Webhooks: Kept*.
11. **Restore now** stays disabled until you type `RESTORE`; a wrong password gives an error.
12. With the right password: the overlay *Restoring a backup* shows the phases. In a second
    browser (logged in as `anna`) the next click also shows the overlay.
13. When done: *Log in*. Both browsers are logged out.
14. Log in as admin: `NEW` is gone, the deleted issue is back, the new issue is gone, both
    attachments open (the SVG as image), the comment is there. The page says when the last
    restore was, by whom and of which backup.
15. Create an issue in TRY: it gets the next free number.
16. Log in as `uma`: the second factor is asked, and her code works.
17. **Administration → Webhooks**: *CI* is there, with its secret.

## Restore with other keys

18. Edit `manifest.json` in the backup zip: change one character of the hash `two-factor`
    (the manifest has no checksum of itself, so the zip is still accepted). The check shows
    *Second factor: Reset … 1 users*. Restore it.
19. `uma` logs in with only her password and is asked to set up a second factor again.

## A failing restore

20. The automated test `aRestoreThatFailsLeavesTheDataAsItWas` covers a restore that fails
    while loading. Optional by hand: stop the server during the restore of a large backup;
    after the start the data is the old data. A schema `bw_restore` may be left behind; the
    next restore removes it.

## Reverse proxy

21. Behind nginx or Apache with the templates of `docs/reverse-proxy`: restore a backup larger
    than 200 MB (add a large attachment first). The upload goes through; other uploads above
    200 MB are still refused with 413.
