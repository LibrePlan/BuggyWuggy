# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/tests (docs/plan-test-runs.md), on top of base.sh. In TRY:
#   project     SHOP: anna is an administrator there, so copies of test cases can go to it
#   test cases  "Log in and out" (3 steps), "Checkout with a voucher" (auto-resolve, 2 steps),
#               "Old smoke test" (archived)
#   runs        TS_PASSED complete and passed, TS_FAILED complete with a failed step,
#               TS_OPEN not started (reporter jan: jan may record, piet may record as developer)

# bw_test_case "Name" AUTO_RESOLVE "action|expected" ...: prints the id.
bw_test_case() {
    local name=$1 auto=$2 steps='[]' step
    shift 2
    for step in "$@"; do
        steps=$(jq -c --arg a "${step%%|*}" --arg e "${step#*|}" '. + [{action: $a, expectedResult: $e}]' <<< "$steps")
    done
    bw_api POST /api/v1/projects/TRY/test-cases "$(jq -nc --arg n "$name" --argjson a "$auto" --argjson s "$steps" \
        '{name: $n, autoResolve: $a, steps: $s}')" | jq -r .id
}

# bw_run TEST_CASE_ID "Summary": prints the key of the new run.
bw_run() {
    local type
    type=$(bw_api GET /api/v1/issue-types | jq -r '.[] | select(.icon == "test") | .id')
    bw_api POST /api/v1/issues "$(jq -nc --argjson t "$type" --argjson c "$1" --arg s "$2" \
        '{project: "TRY", issueTypeId: $t, testCaseId: $c, summary: $s}')" | jq -r .key
}

# bw_results KEY RESULT...: sets the results of the steps in order (e.g. PASSED FAILED).
bw_results() {
    local key=$1 ids i=0 result
    shift
    mapfile -t ids < <(bw_api GET "/api/v1/issues/$key/test-steps" | jq -r '.steps[].id')
    for result in "$@"; do
        bw_api PUT "/api/v1/issues/$key/test-steps/${ids[$i]}" \
            "$(jq -nc --arg r "$result" '{result: $r} + (if $r == "FAILED" then {note: "The page stays white after the redirect."} else {} end)')" > /dev/null
        i=$((i + 1))
    done
}

# A second project where anna is a test creator: the target of a copy.
bw_project SHOP "Shop"
bw_role SHOP Administrators "$ANNA"

TS_LOGIN=$(bw_test_case "Log in and out" false \
    "Open the login page|The form shows username and password" \
    "Log in as **anna**|The dashboard shows *Anna de Vries* at the top" \
    "Choose **Log out** in the user menu|The login page is shown again")
TS_VOUCHER=$(bw_test_case "Checkout with a voucher" true \
    "Put a product in the cart and enter voucher \`WELCOME10\`|The total drops by 10 %" \
    "Pay with the test card|An order confirmation is shown")
TS_OLD=$(bw_test_case "Old smoke test" false "Start the application|It starts")
bw_api POST "/api/v1/projects/TRY/test-cases/$TS_OLD/archive" > /dev/null

TS_PASSED=$(bw_run "$TS_LOGIN" "Test: Log in and out (release 2.0)")
bw_results "$TS_PASSED" PASSED PASSED PASSED
TS_FAILED=$(bw_run "$TS_LOGIN" "Test: Log in and out (Firefox)")
bw_results "$TS_FAILED" PASSED FAILED PASSED
JAN_TOKEN=$(bw_token jan "$BW_TRY_PASSWORD")
TS_OPEN=$(bw_as "$JAN_TOKEN" bw_run "$TS_VOUCHER" "Test: Checkout with a voucher")

BW_LOGINS+=(
    "anna   project administrator of TRY: Test creator (Tests tab: new, edit, copy, archive, delete)"
    "piet   developer: sees the test cases, may record results (edit permission), not create test cases"
    "jan    reporter of $TS_OPEN: may record its results, but not transition (no auto-resolve for jan)"
    "runs   $TS_PASSED passed, $TS_FAILED failed, $TS_OPEN not started (auto-resolve)"
)
