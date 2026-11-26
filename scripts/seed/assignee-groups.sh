# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/assignee-groups (docs/plan-processes.md, "Assigning to a group"), on top
# of base.sh:
#   Support      piet (developer, may take) and jan (user: member, but may not be assigned)
#   Second line  anna and kees (kees: developer in TRY, not in Support)
#   Newsletter   only jan: nobody can be assigned, so it cannot be chosen
# Issues in TRY: two waiting in Support, one taken by piet, one taken by anna in Second line.

KEES=$(bw_user kees "Kees Smit")
bw_role TRY Developers "$KEES"

# bw_group "Name" MEMBER_ID...: prints the group id.
bw_group() {
    local id member
    id=$(bw_api POST /api/v1/admin/groups "$(jq -nc --arg n "$1" '{name: $n}')" | jq -r .id)
    shift
    for member in "$@"; do
        bw_api PUT "/api/v1/admin/groups/$id/members/$member" > /dev/null
    done
    echo "$id"
}

# bw_queued KEY "Type" "Summary" GROUP_ID: an issue waiting in the group's queue; prints its key.
bw_queued() {
    local type
    type=$(bw_api GET /api/v1/issue-types | jq -r --arg t "$2" '.[] | select(.name == $t) | .id')
    bw_api POST /api/v1/issues "$(jq -nc --arg k "$1" --argjson t "$type" --arg s "$3" --argjson g "$4" \
        '{project: $k, issueTypeId: $t, summary: $s, assigneeGroupId: $g}')" | jq -r .key
}

SUPPORT=$(bw_group Support "$PIET" "$JAN")
SECOND_LINE=$(bw_group "Second line" "$ANNA" "$KEES")
bw_group Newsletter "$JAN" > /dev/null

PIET_TOKEN=$(bw_token piet "$BW_TRY_PASSWORD")
ANNA_TOKEN=$(bw_token anna "$BW_TRY_PASSWORD")

bw_queued TRY Bug "Printer on the second floor is offline" "$SUPPORT" > /dev/null
bw_queued TRY Task "Customer cannot reset their password" "$SUPPORT" > /dev/null
AG_TAKEN=$(bw_queued TRY Bug "VPN drops every hour" "$SUPPORT")
bw_as "$PIET_TOKEN" bw_api POST "/api/v1/issues/$AG_TAKEN/take" > /dev/null
AG_SECOND=$(bw_queued TRY Bug "Invoice PDF shows the wrong VAT rate" "$SECOND_LINE")
bw_as "$ANNA_TOKEN" bw_api POST "/api/v1/issues/$AG_SECOND/take" > /dev/null

BW_LOGINS+=(
    "kees / $BW_TRY_PASSWORD   developer in TRY, member of Second line (not of Support)"
    "piet   member of Support, may take; has taken $AG_TAKEN"
    "jan    member of Support and Newsletter, but may not be assigned: Take is disabled"
    "anna   member of Second line; has taken $AG_SECOND"
)
