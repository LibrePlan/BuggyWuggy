# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/issue-hierarchy-edit (docs/plan-issue-hierarchy-edit.md), on top of
# base.sh. In TRY:
#   HE_PORTAL   epic "Customer portal" with one story in it
#   HE_MOBILE   epic "Mobile app" with the story HE_PUSH in it
#   HE_LOGIN    task "Fix the login page of the portal", at the top level: belongs in HE_PORTAL
#   HE_EXPORT   story "Export issues to CSV" with two sub-tasks (cannot become epic or sub-task)
#   HE_DOCS     task "Write the export documentation": should be a sub-task of HE_EXPORT
#   HE_RUN      a test run (its type cannot change), HE_PROCESS a process with a step (the
#               step stays a sub-task of its process)
# anna and piet may edit issues in TRY; jan (Users) may not.

# bw_child KEY "Type" "Summary" PARENT_KEY: an issue with a parent; prints its key.
bw_child() {
    local type
    type=$(bw_api GET /api/v1/issue-types | jq -r --arg t "$2" '.[] | select(.name == $t) | .id')
    bw_api POST /api/v1/issues "$(jq -nc --arg k "$1" --argjson t "$type" --arg s "$3" --arg p "$4" \
        '{project: $k, issueTypeId: $t, summary: $s, parent: $p}')" | jq -r .key
}

HE_PORTAL=$(bw_issue TRY Epic "Customer portal" "" "Everything customers can do themselves.")
bw_child TRY Story "Customers see their open tickets" "$HE_PORTAL" > /dev/null
HE_MOBILE=$(bw_issue TRY Epic "Mobile app")
HE_PUSH=$(bw_child TRY Story "Push notifications for new comments" "$HE_MOBILE")
HE_LOGIN=$(bw_issue TRY Task "Fix the login page of the portal" "$PIET" "Created without its epic by mistake.")
HE_EXPORT=$(bw_issue TRY Story "Export issues to CSV" "$ANNA")
bw_child TRY Sub-task "Choose the columns" "$HE_EXPORT" > /dev/null
bw_child TRY Sub-task "Write the CSV file" "$HE_EXPORT" > /dev/null
HE_DOCS=$(bw_issue TRY Task "Write the export documentation" "$ANNA" "Should have been a sub-task of the export story.")

# A test run and a process: their types (and a step's parent) cannot change.
HE_CASE=$(bw_api POST /api/v1/projects/TRY/test-cases \
    '{"name": "Export smoke test", "steps": [{"action": "Export the list", "expectedResult": "A CSV file downloads"}]}' | jq -r .id)
HE_RUN=$(bw_api POST /api/v1/issues "$(jq -nc --argjson t "$(bw_api GET /api/v1/issue-types | jq -r '.[] | select(.icon == "test") | .id')" \
    --argjson c "$HE_CASE" '{project: "TRY", issueTypeId: $t, testCaseId: $c, summary: "Export smoke test on 3.4"}')" | jq -r .key)
ANNA_TOKEN=$(bw_token anna "$BW_TRY_PASSWORD")
HE_DEF=$(bw_as "$ANNA_TOKEN" bw_api POST /api/v1/projects/TRY/process-definitions "$(jq -nc \
    '{name: "Approve the export", steps: [{summary: "Approve", assigneeKind: "INITIATOR", waitsFor: []}]}')" | jq -r .id)
HE_PROCESS=$(bw_as "$ANNA_TOKEN" bw_api POST /api/v1/issues "$(jq -nc \
    --argjson t "$(bw_api GET /api/v1/issue-types | jq -r '.[] | select(.icon == "process") | .id')" --argjson d "$HE_DEF" \
    '{project: "TRY", issueTypeId: $t, summary: "Approve the export", processDefinitionId: $d}')" | jq -r .key)
HE_STEP=$(bw_as "$ANNA_TOKEN" bw_api GET "/api/v1/issues/$HE_PROCESS/process" | jq -r '.steps[0].key')

BW_LOGINS+=(
    "issues: $HE_LOGIN belongs in epic $HE_PORTAL; $HE_DOCS should be a sub-task of $HE_EXPORT;"
    "        $HE_PUSH is in epic $HE_MOBILE; test run $HE_RUN; process $HE_PROCESS with step $HE_STEP"
)
