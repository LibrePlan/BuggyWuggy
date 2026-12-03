# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Helpers for seed scripts (scripts/seed/*.sh), sourced by scripts/try-branch.sh. Everything
# goes through the REST API with an API token, so seed data follows the same rules as data
# entered by hand. Needs curl and jq.
#
#   BW_URL            the server, e.g. http://localhost:18080
#   BW_TOKEN          API token of the administrator (set by bw_admin_token)
#   BW_TRY_PASSWORD   password of every seeded user

BW_TRY_PASSWORD=${BW_TRY_PASSWORD:-buggywuggy-try}

# bw_api METHOD PATH [JSON]: prints the response body; stops the seed on an error.
bw_api() {
    local method=$1 path=$2 body=${3:-}
    local args=(-sS --fail-with-body -X "$method" -H "Authorization: Bearer $BW_TOKEN" -H "Accept: application/json")
    [[ -n $body ]] && args+=(-H "Content-Type: application/json" --data "$body")
    local out
    if ! out=$(curl "${args[@]}" "$BW_URL$path"); then
        echo "seed: $method $path failed: $out" >&2
        return 1
    fi
    echo "$out"
}

# bw_session_post JAR PATH JSON: a POST as the browser does it, with the session cookie and
# the CSRF token of the XSRF-TOKEN cookie (which can change with every response).
bw_session_post() {
    local jar=$1 xsrf
    # A login clears the token; the next request to /auth/csrf hands out a new one.
    xsrf=$(grep XSRF-TOKEN "$jar" | cut -f7 || true)
    if [[ -z $xsrf ]]; then
        curl -sS -c "$jar" -b "$jar" -o /dev/null "$BW_URL/api/v1/auth/csrf"
        xsrf=$(grep XSRF-TOKEN "$jar" | cut -f7 || true)
    fi
    local out
    if ! out=$(curl -sS --fail-with-body -c "$jar" -b "$jar" -H "X-XSRF-TOKEN: $xsrf" \
            -H "Content-Type: application/json" -H "Accept: application/json" --data "$3" "$BW_URL$2"); then
        echo "seed: POST $2 failed: $out" >&2
        return 1
    fi
    echo "$out"
}

# bw_setup SETUP_TOKEN USER PASSWORD: creates the first system administrator, without the example
# projects (scripts/seed/example-data.sh adds them).
bw_setup() {
    local jar
    jar=$(mktemp -p "${BW_TRY_DIR:?}" cookies.XXXXXX)
    bw_session_post "$jar" /api/v1/setup/admin "$(jq -nc --arg t "$1" --arg u "$2" --arg p "$3" \
        '{setupToken: $t, username: $u, displayName: "Administrator", email: ($u + "@example.org"), password: $p, examples: false}')" > /dev/null
    rm -f "$jar"
}

# bw_token USER PASSWORD: logs in once with a session and prints a new API token of that user.
bw_token() {
    local jar
    jar=$(mktemp -p "${BW_TRY_DIR:?}" cookies.XXXXXX)
    bw_session_post "$jar" /api/v1/auth/login "$(jq -nc --arg u "$1" --arg p "$2" '{username: $u, password: $p}')" > /dev/null
    bw_session_post "$jar" /api/v1/myself/tokens '{"name": "try-branch seed", "readOnly": false}' | jq -r .secret
    rm -f "$jar"
}

# bw_admin_token USER PASSWORD: the API token the seed works with (BW_TOKEN).
bw_admin_token() {
    BW_TOKEN=$(bw_token "$1" "$2")
    export BW_TOKEN
}

# bw_as TOKEN COMMAND...: runs a helper as another user, e.g. bw_as "$PIET_TOKEN" bw_comment KEY "Text".
bw_as() {
    local BW_TOKEN=$1
    shift
    "$@"
}

# bw_user USERNAME "Display name" [systemAdmin]: prints the user id.
bw_user() {
    bw_api POST /api/v1/admin/users "$(jq -nc --arg u "$1" --arg d "$2" --arg p "$BW_TRY_PASSWORD" \
        --argjson a "${3:-false}" '{username: $u, displayName: $d, email: ($u + "@example.org"), password: $p, systemAdmin: $a}')" \
        | jq -r .id
}

# bw_project KEY "Name" [leadId]
bw_project() {
    bw_api POST /api/v1/projects "$(jq -nc --arg k "$1" --arg n "$2" --arg l "${3:-}" \
        '{key: $k, name: $n} + (if $l == "" then {} else {leadId: ($l | tonumber)} end)')" > /dev/null
}

# bw_role KEY "Role name" USER_ID: adds a user to a project role (e.g. Developers, Budget managers).
bw_role() {
    local role
    role=$(bw_api GET "/api/v1/projects/$1/roles" | jq -r --arg r "$2" '.[] | select(.name == $r) | .id')
    [[ -n $role ]] || { echo "seed: project $1 has no role '$2'" >&2; return 1; }
    bw_api PUT "/api/v1/projects/$1/roles/$role/users/$3" > /dev/null
}

# bw_issue KEY "Type" "Summary" [assigneeId] [description]: prints the issue key.
bw_issue() {
    local type
    type=$(bw_api GET /api/v1/issue-types | jq -r --arg t "$2" '.[] | select(.name == $t) | .id')
    [[ -n $type ]] || { echo "seed: no issue type '$2'" >&2; return 1; }
    bw_api POST /api/v1/issues "$(jq -nc --arg k "$1" --argjson t "$type" --arg s "$3" --arg a "${4:-}" --arg d "${5:-}" \
        '{project: $k, issueTypeId: $t, summary: $s}
         + (if $a == "" then {} else {assigneeId: ($a | tonumber)} end)
         + (if $d == "" then {} else {description: $d} end)')" | jq -r .key
}

# bw_attach ISSUE_KEY FILE_NAME CONTENT_TYPE CONTENT: one attachment with CONTENT.
bw_attach() {
    local out
    if ! out=$(printf '%s' "$4" | curl -sS --fail-with-body -H "Authorization: Bearer $BW_TOKEN" \
            -H "Accept: application/json" -F "file=@-;filename=$2;type=$3" "$BW_URL/api/v1/issues/$1/attachments"); then
        echo "seed: attachment $2 on $1 failed: $out" >&2
        return 1
    fi
}

# bw_comment ISSUE_KEY "Text" [minutes]: a comment, with a time spent when minutes is given.
bw_comment() {
    bw_api POST "/api/v1/issues/$1/comments" "$(jq -nc --arg b "$2" --arg m "${3:-}" \
        '{body: $b} + (if $m == "" then {} else {timeSpentMinutes: ($m | tonumber)} end)')" > /dev/null
}
