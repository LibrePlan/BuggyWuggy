# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/board-statuses (docs/plan-board-statuses.md, GitHub PR #1), on top of
# base.sh. In TRY:
#   board       the default columns plus a column "Review" with the custom statuses
#               "In review" and "Ready for testing" (TRY now has its own workflow scheme)
#   BS_REVIEW   TRY_BUG, moved to "In review"
#   BS_TESTING  a task in "Ready for testing"
# And a project OTHER (anna administrator) without custom statuses, as a target for a move.

bw_project OTHER "Other project" "$ANNA"
bw_role OTHER Administrators "$ANNA"
bw_role OTHER Developers "$PIET"

# The current columns of TRY (the default board), plus the column with the new statuses.
BS_CONFIG=$(bw_api GET /api/v1/projects/TRY/board/config | jq -c '{
    swimlanes, resolvedDays,
    columns: ([.columns[] | {name, statusIds}] + [{name: "Review", statusIds: [-1, -2]}]),
    customStatuses: [{id: -1, name: "In review"}, {id: -2, name: "Ready for testing"}]}')
bw_api PUT /api/v1/projects/TRY/board/config "$BS_CONFIG" > /dev/null

# bw_to KEY "Status": takes the issue to that status with the first transition to it.
bw_to() {
    local transition
    transition=$(bw_api GET "/api/v1/issues/$1/transitions" | jq -r --arg s "$2" '[.[] | select(.to.name == $s)][0].id')
    bw_api POST "/api/v1/issues/$1/transitions" "$(jq -nc --argjson t "$transition" '{transitionId: $t}')" > /dev/null
}

BS_REVIEW=$TRY_BUG
bw_to "$BS_REVIEW" "In review"
BS_TESTING=$(bw_issue TRY Task "Check the export with a screen reader" "$PIET")
bw_to "$BS_TESTING" "Ready for testing"

BW_LOGINS+=(
    "anna   administrator of TRY and OTHER: Project settings → Board has the custom statuses"
    "board  $BS_REVIEW in \"In review\", $BS_TESTING in \"Ready for testing\"; OTHER has no custom statuses"
)
