#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Checks that the generated API types (web/src/api/schema.d.ts) match the server: starts the
# built jar (server/target/buggywuggy.jar) against a throwaway PostgreSQL in Docker, generates
# the types from its OpenAPI document and fails when they differ from the committed file.
# Used by .forgejo/workflows/ci.yml and by scripts/ci-local.sh, so both check the same.
#
# Run from the root of a checkout after the Maven build. Settings (environment, all optional):
#   BUGGYWUGGY_PORT   port of the server (default 18081)
#   DB_CONTAINER      name of the PostgreSQL container (default buggywuggy-api-types-<pid>)
#   RUNNER_TEMP       directory for the server's data and log (default target/ci-tmp)
set -euo pipefail

# The repository of this script, from its own place: not with git rev-parse, which in a hook of
# a worktree (GIT_DIR set) answers the current directory.
cd "$(dirname "$(readlink -f "$0")")/../.."
export BUGGYWUGGY_PORT=${BUGGYWUGGY_PORT:-18081}
export BUGGYWUGGY_DB_USER=${BUGGYWUGGY_DB_USER:-buggywuggy}
export BUGGYWUGGY_DB_PASSWORD=${BUGGYWUGGY_DB_PASSWORD:-buggywuggy}
export BUGGYWUGGY_CONFIG_GENERATE=false
export BUGGYWUGGY_API_URL=http://localhost:$BUGGYWUGGY_PORT
DB_CONTAINER=${DB_CONTAINER:-buggywuggy-api-types-$$}
tmp=${RUNNER_TEMP:-$PWD/target/ci-tmp}
mkdir -p "$tmp"
export BUGGYWUGGY_DATA_DIR=${BUGGYWUGGY_DATA_DIR:-$tmp/buggywuggy-data}

if [[ ! -f server/target/buggywuggy.jar ]]; then
    echo "error: server/target/buggywuggy.jar is missing; build first (./mvnw verify)" >&2
    exit 1
fi

# A throwaway database for the server, on a free port of localhost only.
docker run -d --rm --name "$DB_CONTAINER" -p 127.0.0.1::5432 \
    -e POSTGRES_DB=buggywuggy -e POSTGRES_USER="$BUGGYWUGGY_DB_USER" \
    -e POSTGRES_PASSWORD="$BUGGYWUGGY_DB_PASSWORD" postgres:16-alpine > /dev/null
server=""
trap '[ -n "$server" ] && kill $server 2> /dev/null; docker rm -f "$DB_CONTAINER" > /dev/null' EXIT
# Over TCP: at its first start the image runs a temporary server for the initialisation,
# reachable only through the Unix socket, and restarts after it.
for i in $(seq 1 30); do
    docker exec "$DB_CONTAINER" pg_isready -q -h 127.0.0.1 -U "$BUGGYWUGGY_DB_USER" -d buggywuggy && break
    if [ "$i" = 30 ]; then
        docker logs "$DB_CONTAINER"
        echo "PostgreSQL did not start" >&2
        exit 1
    fi
    sleep 2
done
db_port=$(docker port "$DB_CONTAINER" 5432/tcp | head -n 1 | sed 's/.*://')
export BUGGYWUGGY_DB_URL="jdbc:postgresql://127.0.0.1:$db_port/buggywuggy"

java -jar server/target/buggywuggy.jar > "$tmp/server.log" 2>&1 &
server=$!
for i in $(seq 1 60); do
    # Quiet: "cannot connect" is normal while the server starts.
    curl -fs -o /dev/null "$BUGGYWUGGY_API_URL/api/openapi" && break
    if ! kill -0 $server 2> /dev/null || [ "$i" = 60 ]; then
        cat "$tmp/server.log"
        echo "The server did not start" >&2
        exit 1
    fi
    sleep 2
done

cd web
# The Node.js and npm that the Maven build installed; the machine need not have them.
export PATH="$PWD/node:$PATH"
# Not "npm run -s": that also silences npx, which then fails without a word when it cannot
# fetch openapi-typescript from the npm registry.
if ! npm run api:types; then
    echo "::error::Generating the API types failed (npm run api:types). The server was up; when npm says" \
        "nothing above, npx could not fetch openapi-typescript and typescript from the npm registry." >&2
    exit 1
fi
if ! git diff --exit-code -- src/api/schema.d.ts; then
    echo "::error::web/src/api/schema.d.ts is out of date: run 'npm run api:types' against the server and commit it." >&2
    exit 1
fi
echo "API types are up to date"
