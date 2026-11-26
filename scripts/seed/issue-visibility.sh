# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/issue-visibility (docs/plan-processes.md, "Restricted issues"), on top of
# base.sh. In TRY, besides the issues of base.sh:
#   RV_SECRET   restricted, viewer jan; piet (developer) does not see it
#   RV_GROUP    restricted, viewer group Security (kees)
#   RV_ASSIGNED restricted, assigned to piet: piet sees it while assigned
#   RV_PARENT   restricted task with a visible sub-task RV_CHILD
#   RV_EPICTASK visible task with a restricted sub-task, and a link to RV_SECRET

KEES=$(bw_user kees "Kees Smit")
bw_role TRY Developers "$KEES"
SECURITY=$(bw_api POST /api/v1/admin/groups '{"name": "Security"}' | jq -r .id)
bw_api PUT "/api/v1/admin/groups/$SECURITY/members/$KEES" > /dev/null

# bw_restrict KEY '{"restricted": true, ...}'
bw_restrict() {
    bw_api PUT "/api/v1/issues/$1/restriction" "$2" > /dev/null
}

# bw_subtask KEY PARENT_KEY "Summary": prints the key.
bw_subtask() {
    local type
    type=$(bw_api GET /api/v1/issue-types | jq -r '.[] | select(.name == "Sub-task") | .id')
    bw_api POST /api/v1/issues "$(jq -nc --arg k "$1" --argjson t "$type" --arg p "$2" --arg s "$3" \
        '{project: $k, issueTypeId: $t, summary: $s, parent: $p}')" | jq -r .key
}

RV_SECRET=$(bw_issue TRY Bug "Session tokens are written to the access log" "" \
    "The token of every request ends up in access.log. Rotate the keys after the fix.")
bw_comment "$RV_SECRET" "Confirmed on the test server; log rotation keeps 14 days."
bw_restrict "$RV_SECRET" "$(jq -nc --argjson j "$JAN" '{restricted: true, userIds: [$j]}')"

RV_GROUP=$(bw_issue TRY Bug "Admin page reachable without login after a redirect")
bw_restrict "$RV_GROUP" "$(jq -nc --argjson g "$SECURITY" '{restricted: true, groupIds: [$g]}')"

RV_ASSIGNED=$(bw_issue TRY Task "Review the complaint about a colleague" "$PIET")
bw_restrict "$RV_ASSIGNED" '{"restricted": true}'

RV_PARENT=$(bw_issue TRY Task "Replace the signing certificate")
RV_CHILD=$(bw_subtask TRY "$RV_PARENT" "Announce the maintenance window")
bw_restrict "$RV_PARENT" '{"restricted": true}'

RV_EPICTASK=$(bw_issue TRY Task "Harden the login page")
RV_HIDDENSUB=$(bw_subtask TRY "$RV_EPICTASK" "Fix the user enumeration via the reset form")
bw_restrict "$RV_HIDDENSUB" '{"restricted": true}'
BLOCKS=$(bw_api GET /api/v1/issue-link-types | jq -r '.[] | select(.name == "Blocks") | .id')
bw_api POST "/api/v1/issues/$RV_EPICTASK/links" \
    "$(jq -nc --argjson t "$BLOCKS" --arg i "$RV_SECRET" '{linkTypeId: $t, issue: $i}')" > /dev/null

BW_LOGINS+=(
    "anna   project administrator of TRY: sees all restricted issues and can restrict"
    "piet   developer: does not see $RV_SECRET, $RV_GROUP, $RV_PARENT, $RV_HIDDENSUB; sees $RV_ASSIGNED (assignee)"
    "jan    viewer of $RV_SECRET"
    "kees / $BW_TRY_PASSWORD   developer, group Security: sees $RV_GROUP"
)
