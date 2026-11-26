# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/processes (docs/plan-processes.md), on top of base.sh. In TRY:
#   users        kees (developer, member of Finance), lies (developer, member of Finance)
#   processes    "Onboarding a new employee" (auto-resolve, 4 steps: a hidden step for kees,
#                parallel steps that come together), "Release check" (a test step, then a step
#                chosen at the start), "Old approval" (archived)
#   runs         PR_ONBOARD (step 1 done: steps 2 and 3 active, 4 waits), PR_REJECTED (step 1
#                rejected: escalated), PR_RELEASE (deadline of step 1 in the past: escalates
#                within a minute). anna started all three.

KEES=$(bw_user kees "Kees Smit")
LIES=$(bw_user lies "Lies Peters")
bw_role TRY Developers "$KEES"
bw_role TRY Developers "$LIES"
FINANCE=$(bw_api POST /api/v1/admin/groups '{"name": "Finance"}' | jq -r .id)
bw_api PUT "/api/v1/admin/groups/$FINANCE/members/$KEES" > /dev/null
bw_api PUT "/api/v1/admin/groups/$FINANCE/members/$LIES" > /dev/null

ANNA_TOKEN=$(bw_token anna "$BW_TRY_PASSWORD")
PIET_TOKEN=$(bw_token piet "$BW_TRY_PASSWORD")

PR_SMOKE=$(bw_as "$ANNA_TOKEN" bw_api POST /api/v1/projects/TRY/test-cases \
    '{"name": "Release smoke test", "steps": [{"action": "Open the start page", "expectedResult": "It loads"}, {"action": "Log in", "expectedResult": "The dashboard is shown"}]}' \
    | jq -r .id)

# bw_definition JSON: prints the id of the new process definition (as anna).
bw_definition() {
    bw_as "$ANNA_TOKEN" bw_api POST /api/v1/projects/TRY/process-definitions "$1" | jq -r .id
}

PR_ONBOARDING=$(bw_definition "$(jq -nc --argjson piet "$PIET" --argjson kees "$KEES" --argjson finance "$FINANCE" '{
    name: "Onboarding a new employee", autoResolve: true,
    description: "Everything a new colleague needs on the **first day**.",
    steps: [
      {summary: "Create the account", assigneeKind: "USER", userId: $piet, waitsFor: []},
      {summary: "Order a laptop", assigneeKind: "GROUP", groupId: $finance, waitsFor: [0], durationHours: 72},
      {summary: "Background check", assigneeKind: "USER", userId: $kees, hidden: true, waitsFor: [0], durationHours: 48},
      {summary: "Welcome meeting", assigneeKind: "INITIATOR", waitsFor: [1, 2]}
    ]}')")
PR_RELEASE_DEF=$(bw_definition "$(jq -nc --argjson piet "$PIET" --argjson smoke "$PR_SMOKE" '{
    name: "Release check",
    steps: [
      {summary: "Run the smoke test", assigneeKind: "USER", userId: $piet, testCaseId: $smoke, waitsFor: []},
      {summary: "Publish the release", assigneeKind: "CHOSEN_AT_START", waitsFor: [0]}
    ]}')")
PR_OLD=$(bw_definition "$(jq -nc '{name: "Old approval", steps: [{summary: "Approve", assigneeKind: "INITIATOR", waitsFor: []}]}')")
bw_as "$ANNA_TOKEN" bw_api POST "/api/v1/projects/TRY/process-definitions/$PR_OLD/archive" > /dev/null

PROCESS_TYPE=$(bw_api GET /api/v1/issue-types | jq -r '.[] | select(.icon == "process") | .id')

# bw_start DEFINITION_ID "Summary" [ASSIGNEES_JSON]: starts a process as anna; prints its key.
bw_start() {
    bw_as "$ANNA_TOKEN" bw_api POST /api/v1/issues "$(jq -nc --argjson t "$PROCESS_TYPE" --argjson d "$1" \
        --arg s "$2" --argjson a "${3:-[]}" \
        '{project: "TRY", issueTypeId: $t, summary: $s, processDefinitionId: $d, processAssignees: $a}')" | jq -r .key
}

# bw_step RUN POSITION: prints the key of a step (as anna, who sees every step of her runs).
bw_step() {
    bw_as "$ANNA_TOKEN" bw_api GET "/api/v1/issues/$1/process" | jq -r --argjson p "$2" '.steps[] | select(.position == $p) | .key'
}

# bw_resolve KEY RESOLUTION: resolves the issue as piet with the resolution.
bw_resolve() {
    local transition resolution
    transition=$(bw_as "$PIET_TOKEN" bw_api GET "/api/v1/issues/$1/transitions" | jq -r '[.[] | select(.setsResolution)][0].id')
    resolution=$(bw_api GET /api/v1/resolutions | jq -r --arg r "$2" '.[] | select(.name == $r) | .id')
    bw_as "$PIET_TOKEN" bw_api POST "/api/v1/issues/$1/transitions" \
        "$(jq -nc --argjson t "$transition" --argjson r "$resolution" '{transitionId: $t, resolutionId: $r}')" > /dev/null
}

PR_ONBOARD=$(bw_start "$PR_ONBOARDING" "Onboarding of Eva")
bw_resolve "$(bw_step "$PR_ONBOARD" 1)" Done
PR_REJECTED=$(bw_start "$PR_ONBOARDING" "Onboarding of Tom")
bw_resolve "$(bw_step "$PR_REJECTED" 1)" "Won't Fix"
PR_RELEASE=$(bw_start "$PR_RELEASE_DEF" "Release check 2.0" \
    "$(bw_as "$ANNA_TOKEN" bw_api GET "/api/v1/projects/TRY/process-definitions/$PR_RELEASE_DEF" \
        | jq -c --argjson f "$FINANCE" '[.steps[] | select(.assigneeKind == "CHOSEN_AT_START") | {definitionStepId: .id, groupId: $f}]')")
bw_as "$ANNA_TOKEN" bw_api POST "/api/v1/issues/$PR_RELEASE/process/steps/$(bw_step "$PR_RELEASE" 1)/deadline" \
    "$(jq -nc --arg d "$(date -u -d '-1 hour' +%Y-%m-%dT%H:%M:%SZ)" '{dueAt: $d}')" > /dev/null

BW_LOGINS+=(
    "anna   initiator of every run, process creator (Processes tab), sees hidden steps"
    "piet   step 1 of the onboarding runs and of $PR_RELEASE; no access to the hidden step 3"
    "kees / $BW_TRY_PASSWORD   member of Finance; does the hidden Background check"
    "lies / $BW_TRY_PASSWORD   member of Finance (step 2 of the onboarding)"
    "runs   $PR_ONBOARD (steps 2 and 3 active), $PR_REJECTED (escalated: rejected), $PR_RELEASE (overdue within a minute)"
)
