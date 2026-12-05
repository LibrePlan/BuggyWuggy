#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# A throwaway MantisBT 2.x with data, to try the MantisBT import (docs/plan-mantis-import.md,
# docs/checklists/mantis-import.md). Runs MySQL and MantisBT (image xlrl/mantisbt) in Docker,
# reachable only on 127.0.0.1, installs MantisBT, and fills it through its REST API:
#   projects   "Web Shop" (categories General and Backend, versions 1.0 released and 1.1) with
#              the subproject "Web Shop Mobile", and "Operations"
#   users      alice (with e-mail alice@example.org), bob and dave, each with an API token
#   issues     a resolved crash with steps, notes (one private, one with 1:30 time tracking), a
#              file, tags and a target and fixed-in version; a feature that is its child; a
#              private duplicate; an issue in the subproject; an issue in Operations
#
#   scripts/try-mantis.sh start [port] [--projects N]   (default port 18095)
#   scripts/try-mantis.sh stop
#
# --projects N adds N small projects "Team 1" … "Team N" with two issues each, the second
# mentioning the crash in Web Shop: for a server migration (docs/plan-server-import.md).
set -euo pipefail

NET=bw-mantis-try
DB=bw-mantis-db
APP=bw-mantis
# MantisBT takes API tokens of exactly 32 characters.
ADMIN_TOKEN=bwTryAdminToken0123456789abcdefA
ALICE_TOKEN=bwTryAliceToken0123456789abcdefA
BOB_TOKEN=bwTryBobToken00123456789abcdefAB

stop() {
    docker rm -f "$APP" "$DB" > /dev/null 2>&1 || true
    docker network rm "$NET" > /dev/null 2>&1 || true
}

sql() {
    docker exec "$DB" mysql -umantis -pmantis bugtracker -N -e "$1" 2> /dev/null
}

# api METHOD PATH [JSON] [TOKEN]: a request to the REST API; prints the response.
api() {
    local args=(-sS --fail-with-body -X "$1" -H "Authorization: ${4:-$ADMIN_TOKEN}" -H "Content-Type: application/json")
    [[ -n ${3:-} ]] && args+=(--data "$3")
    if ! curl "${args[@]}" "$URL/api/rest$2"; then
        echo "try-mantis: $1 $2 failed" >&2
        return 1
    fi
}

token() {
    local hash
    hash=$(printf %s "$2" | sha256sum | cut -d' ' -f1)
    sql "insert into mantis_api_token_table (user_id, name, hash, date_created, date_used)
         values ($1, 'try-mantis', '$hash', unix_timestamp(), 1)"
}

start() {
    local port=18095 extra=0
    while [[ $# -gt 0 ]]; do
        case $1 in
            --projects) extra=$2; shift 2 ;;
            *) port=$1; shift ;;
        esac
    done
    URL="http://127.0.0.1:$port"
    stop
    docker network create "$NET" > /dev/null
    docker run -d --rm --name "$DB" --network "$NET" -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=bugtracker \
        -e MYSQL_USER=mantis -e MYSQL_PASSWORD=mantis mysql:8.0 > /dev/null
    docker run -d --rm --name "$APP" --network "$NET" -e MANTIS_ENABLE_ADMIN=1 -p "127.0.0.1:$port:80" \
        xlrl/mantisbt:latest > /dev/null
    echo "Waiting for MySQL…"
    until docker exec "$DB" mysql -umantis -pmantis -e 'select 1' bugtracker > /dev/null 2>&1; do sleep 2; done
    until curl -fsS -o /dev/null "$URL/admin/install.php"; do sleep 1; done
    echo "Installing MantisBT…"
    curl -fsS -o /dev/null -X POST "$URL/admin/install.php" --data "install=2&db_type=mysqli&hostname=$DB\
&db_username=mantis&db_password=mantis&database_name=bugtracker&admin_username=root&admin_password=root\
&db_table_prefix=mantis&db_table_plugin_prefix=plugin&db_table_suffix=_table&timezone=Europe/Amsterdam\
&path=$URL/&go=Install"
    # Time tracking, due dates and anonymous access are off by default.
    docker exec -i "$APP" sh -c "cat >> /var/www/html/config/config_inc.php" <<'EOF'
$g_time_tracking_enabled = ON;
$g_time_tracking_with_billing = OFF;
$g_due_date_update_threshold = DEVELOPER;
$g_due_date_view_threshold = REPORTER;
$g_allow_anonymous_login = ON;
$g_anonymous_account = 'anonymous';
$g_enable_profiles = OFF;
EOF
    docker exec "$APP" sh -c 'cd /var/www/html && mv admin .admin'
    token 1 "$ADMIN_TOKEN"

    echo "Filling it…"
    local shop mobile ops alice bob dave
    shop=$(api POST /projects '{"name": "Web Shop", "description": "The shop", "view_state": {"name": "public"},
        "enabled": true}' | jq -r '.project.id // .id')
    mobile=$(api POST /projects '{"name": "Web Shop Mobile", "description": "The app",
        "view_state": {"name": "private"}, "enabled": true}' | jq -r '.project.id // .id')
    ops=$(api POST /projects '{"name": "Operations", "view_state": {"name": "public"}, "enabled": true}' \
        | jq -r '.project.id // .id')
    api POST "/projects/$shop/subprojects" "{\"project\": {\"id\": $mobile}}" > /dev/null
    sql "insert into mantis_category_table (project_id, user_id, name, status) values ($shop, 0, 'Backend', 0)"
    api POST "/projects/$shop/versions" '{"name": "1.0", "released": true, "obsolete": false,
        "timestamp": "2026-01-20T00:00:00+00:00"}' > /dev/null
    api POST "/projects/$shop/versions" '{"name": "1.1", "released": false, "obsolete": false}' > /dev/null

    alice=$(api POST /users '{"username": "alice", "password": "alice-try", "real_name": "Alice Liddell",
        "email": "alice@example.org", "access_level": {"name": "developer"}, "enabled": true}' | jq -r '.user.id')
    bob=$(api POST /users '{"username": "bob", "password": "bob-try", "real_name": "Bob Builder",
        "email": "bob@example.org", "access_level": {"name": "developer"}, "enabled": true}' | jq -r '.user.id')
    dave=$(api POST /users '{"username": "dave", "password": "dave-try", "real_name": "Dave Example",
        "email": "dave@example.org", "access_level": {"name": "developer"}, "enabled": true}' | jq -r '.user.id')
    api POST /users '{"username": "anonymous", "password": "anonymous-try", "access_level": {"name": "viewer"},
        "enabled": true}' > /dev/null
    token "$alice" "$ALICE_TOKEN"
    token "$bob" "$BOB_TOKEN"

    local crash feature dup sub
    crash=$(api POST /issues "{\"project\": {\"id\": $shop}, \"category\": {\"name\": \"Backend\"},
        \"summary\": \"Crash on start\", \"description\": \"Starting crashes, see the basket issue and *not bold*.\",
        \"steps_to_reproduce\": \"1. Open the shop\\n2. It crashes\", \"additional_information\": \"Seen on Firefox.\",
        \"priority\": {\"name\": \"immediate\"}, \"severity\": {\"name\": \"crash\"},
        \"reproducibility\": {\"name\": \"always\"}, \"platform\": \"PC\", \"os\": \"Linux\",
        \"target_version\": {\"name\": \"1.1\"}, \"handler\": {\"name\": \"bob\"},
        \"tags\": [{\"name\": \"regression\"}]}" "$ALICE_TOKEN" | jq -r '.issue.id')
    feature=$(api POST /issues "{\"project\": {\"id\": $shop}, \"category\": {\"name\": \"General\"},
        \"summary\": \"Show the basket\", \"description\": \"Please show it.\", \"severity\": {\"name\": \"feature\"}}" \
        "$BOB_TOKEN" | jq -r '.issue.id')
    dup=$(api POST /issues "{\"project\": {\"id\": $shop}, \"category\": {\"name\": \"General\"},
        \"summary\": \"Crashes too\", \"description\": \"Same crash.\", \"view_state\": {\"name\": \"private\"},
        \"handler\": {\"name\": \"dave\"}}" "$BOB_TOKEN" | jq -r '.issue.id')
    sub=$(api POST /issues "{\"project\": {\"id\": $mobile}, \"category\": {\"name\": \"General\"},
        \"summary\": \"In the app\", \"description\": \"Only in the subproject.\"}" | jq -r '.issue.id')
    api POST /issues "{\"project\": {\"id\": $ops}, \"category\": {\"name\": \"General\"},
        \"summary\": \"In operations\", \"description\": \"Another project.\"}" "$BOB_TOKEN" > /dev/null

    # Mentions #<basket> in a note; one private note; time tracking on a note.
    api POST "/issues/$crash/notes" "{\"text\": \"Same here, see #$feature.\", \"view_state\": {\"name\": \"public\"},
        \"time_tracking\": {\"duration\": \"01:30\"}}" "$BOB_TOKEN" > /dev/null
    api POST "/issues/$crash/notes" '{"text": "Only for insiders", "view_state": {"name": "private"}}' \
        "$BOB_TOKEN" > /dev/null
    api POST "/issues/$crash/files" "{\"files\": [{\"name\": \"log.txt\",
        \"content\": \"$(printf 'log' | base64)\"}]}" "$ALICE_TOKEN" > /dev/null
    api POST "/issues/$dup/relationships" "{\"issue\": {\"id\": $crash}, \"type\": {\"name\": \"duplicate-of\"}}" \
        > /dev/null
    # Reassigned, then resolved as fixed in 1.0.
    api PATCH "/issues/$crash" '{"handler": {"name": "dave"}, "summary": "Crash on start of the shop"}' > /dev/null
    api PATCH "/issues/$crash" '{"status": {"name": "resolved"}, "resolution": {"name": "fixed"},
        "fixed_in_version": {"name": "1.0"}}' > /dev/null
    api PATCH "/issues/$dup" '{"status": {"name": "closed"}, "resolution": {"name": "duplicate"}}' > /dev/null
    # After resolving: MantisBT does not resolve a parent with open children.
    api POST "/issues/$crash/relationships" "{\"issue\": {\"id\": $feature}, \"type\": {\"name\": \"parent-of\"}}" \
        > /dev/null

    local i team
    for ((i = 1; i <= extra; i++)); do
        team=$(api POST /projects "{\"name\": \"Team $i\", \"view_state\": {\"name\": \"$([[ $((i % 3)) == 0 ]] \
            && echo private || echo public)\"}, \"enabled\": true}" | jq -r '.project.id // .id')
        api POST /issues "{\"project\": {\"id\": $team}, \"category\": {\"name\": \"General\"},
            \"summary\": \"Set up team $i\", \"description\": \"First task of team $i.\"}" > /dev/null
        api POST /issues "{\"project\": {\"id\": $team}, \"category\": {\"name\": \"General\"},
            \"summary\": \"Check the crash\", \"description\": \"Does #$crash affect us?\"}" > /dev/null
    done

    # Submitted five days ago: changes within seconds of the creation are no history in an import.
    sql "update mantis_bug_table set date_submitted = date_submitted - 432000"
    sql "update mantis_bug_history_table set date_modified = date_modified - 432000
         where type = 1 or (field_name = 'status' and new_value = '50')"
    echo
    echo "MantisBT 2.x at $URL (login administrator / root)"
    echo "  API token of the administrator: $ADMIN_TOKEN"
    echo "  issues: crash #$crash, feature #$feature (child of #$crash), private duplicate #$dup,"
    echo "          #$sub in the subproject Web Shop Mobile"
    echo "Stop it with: scripts/try-mantis.sh stop"
}

case ${1:-} in
    start) shift; start "$@" ;;
    stop) stop ;;
    *) echo "usage: $0 start [port] [--projects N] | stop" >&2; exit 2 ;;
esac
