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
#   scripts/try-branch.sh stop             stops the server and the database
#
# Every start begins with an empty database (PostgreSQL in Docker on 127.0.0.1:55433) and
# loads scripts/seed/base.sh plus, on a branch plan/<topic>, scripts/seed/<topic>.sh. It prints
# the logins and the checklist docs/checklists/<topic>.md of the plan (BW_TRY_TOPIC=<topic>
# chooses a plan on any branch). Server log and data are
# in target/try/.
set -euo pipefail

# The repository of this script, wherever it is started from.
root=$(git -C "$(dirname "$(readlink -f "$0")")" rev-parse --show-toplevel)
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
echo "Starting PostgreSQL on 127.0.0.1:$DB_PORT ..."
docker run -d --rm --name "$DB_CONTAINER" -p 127.0.0.1:$DB_PORT:5432 \
    -e POSTGRES_DB=buggywuggy -e POSTGRES_USER=buggywuggy -e POSTGRES_PASSWORD=buggywuggy \
    postgres:16-alpine > /dev/null
for i in $(seq 1 30); do
    docker exec "$DB_CONTAINER" pg_isready -q -h 127.0.0.1 -U buggywuggy -d buggywuggy && break
    [[ $i == 30 ]] && { docker logs "$DB_CONTAINER"; echo "PostgreSQL did not start" >&2; exit 1; }
    sleep 1
done

echo "Starting BuggyWuggy on $BW_URL ($what) ..."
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
    curl -fsS -o /dev/null "$BW_URL/actuator/health" 2> /dev/null && break
    if ! kill -0 "$(cat "$BW_TRY_DIR/server.pid")" 2> /dev/null || [[ $i == 90 ]]; then
        tail -n 40 "$BW_TRY_DIR/server.log"
        echo "The server did not start; log: $BW_TRY_DIR/server.log" >&2
        exit 1
    fi
    sleep 1
done

echo "Loading seed data ..."
# shellcheck source=scripts/seed/lib.sh
. scripts/seed/lib.sh
bw_setup "$SETUP_TOKEN" admin "$ADMIN_PASSWORD"
bw_admin_token admin "$ADMIN_PASSWORD"
BW_LOGINS=("admin / $ADMIN_PASSWORD   system administrator")
# shellcheck source=scripts/seed/base.sh
. scripts/seed/base.sh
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
