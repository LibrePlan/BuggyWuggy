# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/process-roles (docs/plan-process-roles.md), on top of base.sh. In TRY:
#   Developers      piet and kees (several members: asked at the start)
#   Testers         lies, only a tester (V109 lets testers be assigned issues and finish them)
#   Process owners  the group Support (kees)
#   Budget managers nobody (asked among everyone at the start)
#   Reviewers       a new role, used by "Release with roles" (cannot be deleted), with jan, who
#                   may not be assigned issues (only Users): the note says so at the start
#   process         "Release with roles": Test (Testers) → Approve (Process owners) → Build
#                   (Developers) and Budget (Budget managers) → Review (Reviewers)
# OPS: a fresh project (anna administrator, jan developer) to try the shipped templates.

KEES=$(bw_user kees "Kees Smit")
LIES=$(bw_user lies "Lies Peters")
bw_role TRY Developers "$KEES"
bw_role TRY Testers "$LIES"
SUPPORT=$(bw_api POST /api/v1/admin/groups '{"name": "Support"}' | jq -r .id)
bw_api PUT "/api/v1/admin/groups/$SUPPORT/members/$KEES" > /dev/null
OWNERS_ROLE=$(bw_api GET /api/v1/projects/TRY/roles | jq -r '.[] | select(.name == "Process owners") | .id')
bw_api PUT "/api/v1/projects/TRY/roles/$OWNERS_ROLE/groups/$SUPPORT" > /dev/null
REVIEWERS=$(bw_api POST /api/v1/admin/project-roles '{"name": "Reviewers", "description": "Reviews before a release."}' | jq -r .id)
bw_api PUT "/api/v1/projects/TRY/roles/$REVIEWERS/users/$JAN" > /dev/null

bw_project OPS "Operations" "$ANNA"
bw_role OPS Administrators "$ANNA"
bw_role OPS Developers "$JAN"

# bw_role_id NAME: the id of a project role.
bw_role_id() {
    bw_api GET /api/v1/project-roles | jq -r --arg n "$1" '.[] | select(.name == $n) | .id'
}

ANNA_TOKEN=$(bw_token anna "$BW_TRY_PASSWORD")
bw_as "$ANNA_TOKEN" bw_api POST /api/v1/projects/TRY/process-definitions "$(jq -nc \
    --argjson testers "$(bw_role_id Testers)" --argjson owners "$OWNERS_ROLE" \
    --argjson developers "$(bw_role_id Developers)" --argjson budget "$(bw_role_id 'Budget managers')" \
    --argjson reviewers "$REVIEWERS" '{
    name: "Release with roles",
    steps: [
      {key: "test", summary: "Test the release", assigneeKind: "ROLE", roleId: $testers, waitsFor: []},
      {key: "approve", summary: "Approve the release", assigneeKind: "ROLE", roleId: $owners, waitsFor: [0]},
      {key: "build", summary: "Build the packages", assigneeKind: "ROLE", roleId: $developers, waitsFor: [1]},
      {key: "budget", summary: "Approve the costs", assigneeKind: "ROLE", roleId: $budget, waitsFor: [1]},
      {key: "review", summary: "Review", assigneeKind: "ROLE", roleId: $reviewers, waitsFor: [2, 3]}
    ]}')" > /dev/null

BW_LOGINS+=(
    "kees / $BW_TRY_PASSWORD   developer in TRY, member of Support (Process owners)"
    "lies / $BW_TRY_PASSWORD   only tester in TRY: gets and finishes the test step"
    "TRY: process 'Release with roles'; OPS: fresh project for the shipped templates"
)
