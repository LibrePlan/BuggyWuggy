# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/time-tracking (docs/plan-time-tracking.md), on top of base.sh:
#   BUD  budget 2000, time required; rates for admin, anna and piet; jan has none (blocked)
#   TRY  no budget, time not required; time booked without a rate
# and an issue moved from BUD to TRY, whose cost stays in BUD.

ADMIN_ID=$(bw_api GET /api/v1/myself | jq -r .id)
PIET_TOKEN=$(bw_token piet "$BW_TRY_PASSWORD")

bw_project BUD "Budget project" "$ANNA"
bw_role BUD Administrators "$ANNA"
bw_role BUD Developers "$PIET"
bw_role BUD Users "$JAN"

bw_api PUT /api/v1/projects/BUD/cost-rates/"$ADMIN_ID" '{"hourlyRate": 80}' > /dev/null
bw_api PUT /api/v1/projects/BUD/cost-rates/"$ANNA" '{"hourlyRate": 75}' > /dev/null
bw_api PUT /api/v1/projects/BUD/cost-rates/"$PIET" '{"hourlyRate": 60}' > /dev/null

BUD_SITE=$(bw_issue BUD Task "Build the new web site" "$PIET")
BUD_PAGES=$(bw_api POST /api/v1/issues "$(jq -nc --arg p "$BUD_SITE" \
    --argjson t "$(bw_api GET /api/v1/issue-types | jq '.[] | select(.name == "Sub-task") | .id')" \
    '{project: "BUD", issueTypeId: $t, parent: $p, summary: "Write the pages"}')" | jq -r .key)
bw_comment "$BUD_SITE" "Made the design." 240
# Booked at 60, then the rate goes to 65: the old time keeps 60.
bw_as "$PIET_TOKEN" bw_comment "$BUD_SITE" "Set up the server." 90
bw_api PUT /api/v1/projects/BUD/cost-rates/"$PIET" '{"hourlyRate": 65}' > /dev/null
bw_as "$PIET_TOKEN" bw_comment "$BUD_PAGES" "Wrote the home page." 150
bw_comment "$BUD_PAGES" "Reviewed, only looked." 0

BUD_MOVED=$(bw_issue BUD Bug "Contact form sends no mail" "$PIET")
bw_comment "$BUD_MOVED" "Found the cause in the mail settings." 45

# Until now time was optional; from here every comment in BUD needs one, and jan is blocked.
bw_api PUT /api/v1/projects/BUD/budget '{"amount": 2000, "timeRequired": true}' > /dev/null
bw_api POST /api/v1/issues/"$BUD_MOVED"/move '{"project": "TRY"}' > /dev/null

# TRY: time is optional, and nobody has a rate there.
bw_comment "$TRY_BUG" "Fixed the footer." 30

BW_LOGINS+=(
    "admin  budget manager everywhere; BUD requires time, rate 80"
    "anna   budget manager of BUD (rate 75), also project administrator"
    "piet   developer in BUD (rate 65; booked earlier at 60)"
    "jan    user in BUD without a rate: blocked while time is required"
)
