# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/process-templates (docs/plan-process-templates.md), on top of base.sh. In TRY:
#   users        kees (developer in TRY only, member of Support)
#   group        Support (kees), only assignable in TRY
#   test case    "Login of a new employee"
#   process      "New employee" (auto-resolve; account by Support and laptop by piet in parallel,
#                introduction chosen at the start, a hidden access check with the test case by the
#                initiator), with one running process PT_RUN
# In OPS (anna administrator, jan developer; piet, kees and Support do not work there): no processes.
# Library: own template "Server maintenance" (en, names kees), shipped "purchase-request" hidden.

KEES=$(bw_user kees "Kees Smit")
bw_role TRY Developers "$KEES"
SUPPORT=$(bw_api POST /api/v1/admin/groups '{"name": "Support"}' | jq -r .id)
bw_api PUT "/api/v1/admin/groups/$SUPPORT/members/$KEES" > /dev/null

bw_project OPS "Operations" "$ANNA"
bw_role OPS Administrators "$ANNA"
bw_role OPS Developers "$JAN"

ANNA_TOKEN=$(bw_token anna "$BW_TRY_PASSWORD")

PT_TEST=$(bw_as "$ANNA_TOKEN" bw_api POST /api/v1/projects/TRY/test-cases \
    '{"name": "Login of a new employee", "steps": [{"action": "Log in with the new account", "expectedResult": "The dashboard is shown"}]}' \
    | jq -r .id)

PT_DEF=$(bw_as "$ANNA_TOKEN" bw_api POST /api/v1/projects/TRY/process-definitions \
    "$(jq -nc --argjson piet "$PIET" --argjson support "$SUPPORT" --argjson test "$PT_TEST" '{
    name: "New employee", autoResolve: true,
    description: "Everything that must be arranged before the **first working day**.",
    steps: [
      {key: "account", summary: "Create the accounts", assigneeKind: "GROUP", groupId: $support, durationHours: 8, waitsFor: []},
      {summary: "Prepare the laptop", assigneeKind: "USER", userId: $piet, durationHours: 48, waitsFor: []},
      {key: "intro", summary: "Introduction meeting", assigneeKind: "CHOSEN_AT_START", waitsFor: [0, 1]},
      {key: "check", summary: "Check the access", description: "Open every system on the list.",
       assigneeKind: "INITIATOR", hidden: true, testCaseId: $test, waitsFor: [2]}
    ]}')" | jq -r .id)

PROCESS_TYPE=$(bw_api GET /api/v1/issue-types | jq -r '.[] | select(.icon == "process") | .id')
PT_INTRO=$(bw_as "$ANNA_TOKEN" bw_api GET "/api/v1/projects/TRY/process-definitions/$PT_DEF" \
    | jq -r '.steps[] | select(.key == "intro") | .id')
PT_RUN=$(bw_as "$ANNA_TOKEN" bw_api POST /api/v1/issues "$(jq -nc --argjson t "$PROCESS_TYPE" --argjson d "$PT_DEF" \
    --argjson s "$PT_INTRO" --argjson u "$ANNA" \
    '{project: "TRY", issueTypeId: $t, summary: "New employee: Eva", processDefinitionId: $d,
      processAssignees: [{definitionStepId: $s, userId: $u}]}')" | jq -r .key)

bw_api POST /api/v1/admin/process-templates "$(jq -nc --arg yaml 'format: buggywuggy-process
version: 1
name: Server maintenance
description: Monthly maintenance of a server.
autoResolve: false
steps:
  - key: announce
    summary: Announce the maintenance window
    assignee: initiator
  - key: patch
    summary: Install the updates
    assignee: { user: kees }
    duration: 4h
    after: [announce]
  - key: verify
    summary: Verify the services
    assignee: chosen-at-start
    after: [patch]
' '{yaml: $yaml, language: "en"}')" > /dev/null
bw_api POST /api/v1/admin/process-templates/shipped/purchase-request/hide > /dev/null

BW_LOGINS+=(
    "kees / $BW_TRY_PASSWORD   developer in TRY only, member of Support"
    "anna: process creator in TRY and OPS; jan: developer in OPS"
    "TRY: process 'New employee' with running $PT_RUN; OPS: no processes"
)
