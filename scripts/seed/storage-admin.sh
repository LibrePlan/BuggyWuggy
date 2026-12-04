# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/storage-admin (docs/plan-storage-admin.md), on top of base.sh: issues in TRY
# with attachments on disk, to move to a bucket under Administration → Storage and back. Start
# Garage without its exports, so the store type stays free (docs/checklists/storage-admin.md):
#   scripts/try-garage.sh && scripts/try-branch.sh --working-tree

S1=$(bw_issue TRY Bug "Storage: move these attachments to S3 and back" "$ANNA")
S2=$(bw_issue TRY Task "Storage: check the attachments after a move")
for i in $(seq 1 20); do
    bw_attach "$S1" "note-$i.txt" text/plain "Note $i: on disk at first, in the bucket after the move."
done
bw_attach "$S1" logo.svg image/svg+xml '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64"><rect x="8" y="8" width="48" height="48" fill="#228be6"/></svg>'
bw_attach "$S2" large.txt text/plain "$(head -c 3000000 /dev/zero | tr '\0' 'x')"
bw_attach "$S2" damage-me.txt text/plain "Damage this file on disk without changing its size, then run the check with checksums."

BW_LOGINS+=(
    "Storage: 23 attachments on disk; Administration → Storage (scripts/try-garage.sh ls shows the bucket)"
)
