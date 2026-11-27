# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/backup-restore (docs/plan-backup-restore.md), on top of base.sh:
#   project    TRY with three issues, two of them with an attachment (text and SVG image)
#   webhook    "CI" (switched off, to https://ci.example.org/hook) to see what a restore keeps
#   user       uma (role Developers of TRY), to set up a second factor by hand (see docs/checklists/backup-restore.md)

# bw_attach ISSUE_KEY FILE_NAME CONTENT_TYPE CONTENT: one attachment, from stdin.
bw_attach() {
    local out
    if ! out=$(printf '%s' "$4" | curl -sS --fail-with-body -H "Authorization: Bearer $BW_TOKEN" \
            -H "Accept: application/json" -F "file=@-;filename=$2;type=$3" "$BW_URL/api/v1/issues/$1/attachments"); then
        echo "seed: attachment $2 on $1 failed: $out" >&2
        return 1
    fi
}

UMA=$(bw_user uma "Uma de Vries")
bw_role TRY Developers "$UMA"
BR1=$(bw_issue TRY Bug "Restored issues keep their attachments" "$ANNA")
BR2=$(bw_issue TRY Task "Check the second factor after a restore" "$UMA")
bw_issue TRY Task "Made after the backup: gone after the restore" > /dev/null
bw_attach "$BR1" notes.txt text/plain "These notes must come back after a restore."
bw_attach "$BR2" logo.svg image/svg+xml '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64"><circle cx="32" cy="32" r="28" fill="#4c6ef5"/></svg>'
bw_comment "$BR1" "Make a backup, change something, restore it, and see that this comment is still here."
bw_api POST /api/v1/admin/webhooks '{"name": "CI", "url": "https://ci.example.org/hook",
    "events": ["issue.created"], "allProjects": true, "active": false}' > /dev/null

BW_LOGINS+=(
    "uma / $BW_TRY_PASSWORD   set up a second factor for her, then see that a restore keeps it"
)
