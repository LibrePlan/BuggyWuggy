# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/s3-storage (docs/plan-s3-storage.md), on top of base.sh: issues in TRY with
# attachments, to see where they are stored and what a backup and restore do with them. Start
# Garage first for attachments in S3 (docs/checklists/s3-storage.md):
#   eval "$(scripts/try-garage.sh)" && scripts/try-branch.sh --working-tree

S1=$(bw_issue TRY Bug "Attachments in S3: the files of this issue are in the bucket" "$ANNA")
S2=$(bw_issue TRY Task "Restore with and without verifying attachments")
bw_attach "$S1" notes.txt text/plain "These notes are stored in the bucket, under attachments/."
bw_attach "$S1" logo.svg image/svg+xml '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64"><rect x="8" y="8" width="48" height="48" fill="#12b886"/></svg>'
bw_attach "$S2" checklist.txt text/plain "Damage this file in the bucket without changing its size, then restore with verifying."

BW_LOGINS+=(
    "Attachments: ${BUGGYWUGGY_ATTACHMENT_STORAGE:-file} storage (scripts/try-garage.sh ls shows the bucket)"
)
