# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/permissions (docs/plan-permissions.md), on top of base.sh:
#   users      kees (role Budget managers of TRY), lies (member of group Support)
#   groups     Support (lies), in the role Auditors of TRY
#   projects   TRY (Default Permission Scheme), OPS "Operations" (lead anna) with the scheme
#              "Closed projects": a copy of the default in which the role Users may not browse,
#              plus a direct grant of Browse project to lies
#   schemes    Default Permission Scheme, Closed projects

KEES=$(bw_user kees "Kees Smit")
LIES=$(bw_user lies "Lies Peters")
bw_role TRY "Budget managers" "$KEES"
SUPPORT=$(bw_api POST /api/v1/admin/groups '{"name": "Support"}' | jq -r .id)
bw_api PUT "/api/v1/admin/groups/$SUPPORT/members/$LIES" > /dev/null
AUDITORS=$(bw_api GET /api/v1/projects/TRY/roles | jq -r '.[] | select(.name == "Auditors") | .id')
bw_api PUT "/api/v1/projects/TRY/roles/$AUDITORS/groups/$SUPPORT" > /dev/null

DEFAULT_SCHEME=$(bw_api GET /api/v1/admin/permission-schemes | jq -r '.[] | select(.isDefault) | .id')
CLOSED=$(bw_api POST /api/v1/admin/permission-schemes "$(jq -nc --argjson d "$DEFAULT_SCHEME" \
    '{name: "Closed projects", description: "Only the people of the project see it.", copyOfId: $d}')")
CLOSED_ID=$(jq -r .id <<< "$CLOSED")
USERS_BROWSE=$(jq -r '.grants[] | select(.permission == "BROWSE_PROJECT" and .holderName == "Users") | .id' <<< "$CLOSED")
bw_api DELETE "/api/v1/admin/permission-schemes/$CLOSED_ID/grants/$USERS_BROWSE" > /dev/null
bw_api POST "/api/v1/admin/permission-schemes/$CLOSED_ID/grants" "$(jq -nc --argjson u "$LIES" \
    '{permission: "BROWSE_PROJECT", holderType: "USER", holderId: $u}')" > /dev/null

bw_project OPS "Operations" "$ANNA"
bw_role OPS Administrators "$ANNA"
bw_api PATCH /api/v1/projects/OPS "$(jq -nc --argjson s "$CLOSED_ID" '{permissionSchemeId: $s}')" > /dev/null
bw_issue OPS Task "Renew the certificates" "$ANNA" > /dev/null

BW_LOGINS+=(
    "kees / $BW_TRY_PASSWORD   budget manager in TRY (role Budget managers; Users through group users)"
    "lies / $BW_TRY_PASSWORD   in group Support (role Auditors of TRY); sees OPS by a direct grant"
)
