#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Starts a build for a manual test, with seed data, on http://localhost:18080.
#
#   scripts/try-branch.sh [commit]         the jar of a commit that passed scripts/ci-local.sh
#                                          (default HEAD)
#   scripts/try-branch.sh --working-tree   server/target/buggywuggy.jar as built in this
#                                          checkout, for quick rounds while building
#   scripts/try-branch.sh restart          restarts the server, keeping database and data
#                                          directory; passes the caller's BUGGYWUGGY_* variables
#   scripts/try-branch.sh stop             stops the server and the database
#
# Every start begins with an empty database (PostgreSQL in Docker on 127.0.0.1:55433) and
# loads scripts/seed/base.sh plus, on a branch plan/<topic>, scripts/seed/<topic>.sh. It prints
# the logins and the checklist docs/checklists/<topic>.md of the plan (BW_TRY_TOPIC=<topic>
# chooses a plan on any branch). Server log and data are
# in target/try/.
#
# BW_TRY_DUMP=<file>: start from a copy of another installation instead (a pg_dump -Fc, such as
# of bw-t): no seed data; the migrations bring it to this build's version, webhooks are switched
# off, and the extra administrator tryadmin / buggywuggy-admin is added. Its users keep their
# own passwords. The copy stays in the throwaway database of this script.
set -euo pipefail

# The repository of this script, wherever it is started from. From the script's own place: git
# rev-parse would answer the current directory in a hook of a worktree (GIT_DIR set).
root=$(readlink -f "$(dirname "$(readlink -f "$0")")/..")
cd "$root"
PORT=18080
DB_PORT=55433
DB_CONTAINER=buggywuggy-try
export BW_URL=http://localhost:$PORT
export BW_TRY_DIR=$root/target/try
SETUP_TOKEN=try-setup-token
ADMIN_PASSWORD=buggywuggy-admin

stop() {
    if [[ -f $BW_TRY_DIR/server.pid ]]; then
        kill "$(cat "$BW_TRY_DIR/server.pid")" 2> /dev/null || true
        rm -f "$BW_TRY_DIR/server.pid"
    fi
    # A server started by hand on the same port would make the start below fail.
    if pids=$(lsof -ti:$PORT -sTCP:LISTEN 2> /dev/null) && [[ -n $pids ]]; then
        echo "error: port $PORT is in use by another process ($pids); stop it first" >&2
        return 1
    fi
    docker rm -f "$DB_CONTAINER" > /dev/null 2>&1 || true
}

# Starts the jar in $BW_TRY_DIR on the database of this script and waits until it answers.
# Variables of the caller (such as BUGGYWUGGY_TWO_FACTOR_KEY) reach the server, except those
# set here.
start_server() {
    (
        export BUGGYWUGGY_PORT=$PORT BUGGYWUGGY_CONFIG_GENERATE=false BUGGYWUGGY_SETUP_TOKEN=$SETUP_TOKEN
        export BUGGYWUGGY_DATA_DIR=$BW_TRY_DIR/data
        export BUGGYWUGGY_DB_URL=jdbc:postgresql://127.0.0.1:$DB_PORT/buggywuggy
        export BUGGYWUGGY_DB_USER=buggywuggy BUGGYWUGGY_DB_PASSWORD=buggywuggy
        cd "$BW_TRY_DIR"
        nohup java -jar buggywuggy.jar > server.log 2>&1 &
        echo $! > server.pid
    )
    for i in $(seq 1 90); do
        curl -fsS -o /dev/null "$BW_URL/actuator/health" 2> /dev/null && return 0
        if ! kill -0 "$(cat "$BW_TRY_DIR/server.pid")" 2> /dev/null || [[ $i == 90 ]]; then
            tail -n 40 "$BW_TRY_DIR/server.log"
            echo "The server did not start; log: $BW_TRY_DIR/server.log" >&2
            return 1
        fi
        sleep 1
    done
}

if [[ ${1:-} == restart ]]; then
    # The same jar, database and data directory; the caller's variables (see start_server).
    [[ -f $BW_TRY_DIR/buggywuggy.jar ]] || { echo "error: nothing to restart: start the script first" >&2; exit 1; }
    if [[ -f $BW_TRY_DIR/server.pid ]]; then
        kill "$(cat "$BW_TRY_DIR/server.pid")" 2> /dev/null || true
        for i in $(seq 1 30); do kill -0 "$(cat "$BW_TRY_DIR/server.pid")" 2> /dev/null || break; sleep 1; done
    fi
    echo "Restarting BuggyWuggy on $BW_URL ..."
    start_server || exit 1
    echo "Started."
    exit 0
fi

if [[ ${1:-} == stop ]]; then
    stop
    echo "Stopped."
    exit 0
fi

if [[ ${1:-} == --working-tree ]]; then
    jar=$root/server/target/buggywuggy.jar
    what="working tree build (not checked by local CI)"
    [[ -f $jar ]] || { echo "error: $jar is missing: ./mvnw -B package -DskipTests" >&2; exit 1; }
else
    jar=$(scripts/ci-local.sh jar "${1:-HEAD}") || exit 1
    what="commit $(git rev-parse --short "${1:-HEAD}") (passed local CI)"
fi

branch=$(git symbolic-ref --short -q HEAD || echo detached)
topic=""
[[ $branch == plan/* ]] && topic=${branch#plan/}
# BW_TRY_TOPIC=<topic>: the seed and checklist of a plan on another branch (such as after its
# merge, on main).
topic=${BW_TRY_TOPIC:-$topic}

# Stop the server first: it may still use the database container.
[[ -f $BW_TRY_DIR/server.pid ]] && kill "$(cat "$BW_TRY_DIR/server.pid")" 2> /dev/null && sleep 2
stop
rm -rf "$BW_TRY_DIR"
mkdir -p "$BW_TRY_DIR"
cp "$jar" "$BW_TRY_DIR/buggywuggy.jar"

if pids=$(lsof -ti:$DB_PORT -sTCP:LISTEN 2> /dev/null) && [[ -n $pids ]] \
        || docker ps --format '{{.Ports}}' | grep -q "127.0.0.1:$DB_PORT->"; then
    echo "error: port $DB_PORT is in use; stop what uses it first:" >&2
    docker ps --format '  {{.Names}} {{.Ports}}' | grep ":$DB_PORT->" >&2 || true
    exit 1
fi
# A dump of a newer PostgreSQL needs a pg_restore at least as new.
db_image=postgres:16-alpine
[[ -n ${BW_TRY_DUMP:-} ]] && db_image=postgres:18
echo "Starting PostgreSQL on 127.0.0.1:$DB_PORT ..."
docker run -d --rm --name "$DB_CONTAINER" -p 127.0.0.1:$DB_PORT:5432 \
    -e POSTGRES_DB=buggywuggy -e POSTGRES_USER=buggywuggy -e POSTGRES_PASSWORD=buggywuggy \
    ${BW_TRY_DUMP:+-v "$(readlink -f "$BW_TRY_DUMP"):/dump:ro"} "$db_image" > /dev/null
for i in $(seq 1 30); do
    docker exec "$DB_CONTAINER" pg_isready -q -h 127.0.0.1 -U buggywuggy -d buggywuggy && break
    [[ $i == 30 ]] && { docker logs "$DB_CONTAINER"; echo "PostgreSQL did not start" >&2; exit 1; }
    sleep 1
done
if [[ -n ${BW_TRY_DUMP:-} ]]; then
    echo "Restoring $BW_TRY_DUMP ..."
    sleep 2
    docker exec "$DB_CONTAINER" pg_restore --no-owner --no-privileges -U buggywuggy -d buggywuggy /dump
    # The copy's secrets were encrypted with keys this throwaway data directory does not have:
    # remove them and the recorded fingerprints, or BuggyWuggy refuses to start (SecretKeyCheck).
    docker exec "$DB_CONTAINER" psql -q -U buggywuggy -d buggywuggy -v ON_ERROR_STOP=1 -c "
        delete from application_setting where key in ('secrets.keys', 'ai-server.api-key');
        delete from user_recovery_code;
        delete from user_two_factor;
        update webhook set active = false, secret_encrypted = ''::bytea;"
fi

echo "Starting BuggyWuggy on $BW_URL ($what) ..."
start_server || exit 1

if [[ -n ${BW_TRY_DUMP:-} ]]; then
    # Nothing of the copy may reach the outside world; and an administrator to log in with.
    docker exec "$DB_CONTAINER" psql -q -U buggywuggy -d buggywuggy -v ON_ERROR_STOP=1 -c "
        update webhook set active = false;
        create extension if not exists pgcrypto;
        insert into user_account (username, display_name, password_hash, created_at)
            values ('tryadmin', 'Try administrator', '{bcrypt}' || crypt('$ADMIN_PASSWORD', gen_salt('bf', 10)), now());
        insert into group_membership (user_id, group_id)
            select u.id, g.id from user_account u, user_group g
            where u.username = 'tryadmin' and g.name in ('administrators', 'users');"
    BW_LOGINS=("tryadmin / $ADMIN_PASSWORD   system administrator (added to the copy)"
               "the users of the copy, with their own passwords")
    topic=""
else
    echo "Loading seed data ..."
    # shellcheck source=scripts/seed/lib.sh
    . scripts/seed/lib.sh
    bw_setup "$SETUP_TOKEN" admin "$ADMIN_PASSWORD"
    bw_admin_token admin "$ADMIN_PASSWORD"
    BW_LOGINS=("admin / $ADMIN_PASSWORD   system administrator")
    # shellcheck source=scripts/seed/base.sh
    . scripts/seed/base.sh
fi
if [[ -n $topic && -f scripts/seed/$topic.sh ]]; then
    echo "Loading seed data of plan '$topic' ..."
    # shellcheck disable=SC1090
    . "scripts/seed/$topic.sh"
fi

echo
echo "BuggyWuggy is running: $BW_URL"
echo "  build: $what"
echo "  branch: $branch"
echo "Logins:"
printf '  %s\n' "${BW_LOGINS[@]}"
if [[ -n $topic && -f docs/checklists/$topic.md ]]; then
    echo "Checklist: docs/checklists/$topic.md"
fi
echo "Server log: $BW_TRY_DIR/server.log"
echo "Stop: scripts/try-branch.sh stop"
