#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# A throwaway S3-compatible store (Garage in Docker, as in the tests) for a manual test of
# attachments in S3 with scripts/try-branch.sh:
#
#   eval "$(scripts/try-garage.sh)"        starts Garage on 127.0.0.1:53900 with the bucket
#                                          "buggywuggy", and prints the BUGGYWUGGY_S3_* exports
#   scripts/try-branch.sh --working-tree   then starts BuggyWuggy with them
#   scripts/try-garage.sh ls               the number and size of the objects in the bucket
#   scripts/try-garage.sh stop             removes the container and its data
#
# Only the exports go to standard output; messages go to standard error.
set -euo pipefail

# The repository of this script, wherever it is started from.
root=$(readlink -f "$(dirname "$(readlink -f "$0")")/..")

CONTAINER=buggywuggy-try-garage
PORT=53900
IMAGE=dxflrs/garage:v2.6.0
BUCKET=buggywuggy
REGION=garage
KEY_ID=GK0123456789abcdef01234567
SECRET=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef

# A garage command in the container; its log lines on standard error are dropped.
garage() {
    docker exec "$CONTAINER" /garage "$@" 2> /dev/null
}

case ${1:-start} in
stop)
    docker rm -f "$CONTAINER" > /dev/null 2>&1 || true
    echo "Stopped." >&2
    exit 0
    ;;
ls)
    # The number of objects and their size, from Garage itself.
    garage bucket info "$BUCKET"
    exit 0
    ;;
start)
    ;;
*)
    echo "usage: $0 [start|ls|stop]" >&2
    exit 2
    ;;
esac

if ! docker ps --format '{{.Names}}' | grep -qx "$CONTAINER"; then
    echo "Starting Garage on 127.0.0.1:$PORT ..." >&2
    mkdir -p "$root/target/try-garage"
    config=$root/target/try-garage/garage.toml
    cat > "$config" <<CONFIG
metadata_dir = "/var/lib/garage/meta"
data_dir = "/var/lib/garage/data"
db_engine = "sqlite"
replication_factor = 1
rpc_bind_addr = "[::]:3901"
rpc_public_addr = "127.0.0.1:3901"
rpc_secret = "$(printf '0%.0s' {1..64})"

[s3_api]
s3_region = "$REGION"
api_bind_addr = "[::]:3900"
CONFIG
    docker run -d --rm --name "$CONTAINER" -p 127.0.0.1:$PORT:3900 \
        -v "$config:/etc/garage.toml:ro" "$IMAGE" > /dev/null
    for i in $(seq 1 30); do
        docker logs "$CONTAINER" 2>&1 | grep -q "S3 API server listening" && break
        [[ $i == 30 ]] && { docker logs "$CONTAINER" >&2; echo "Garage did not start" >&2; exit 1; }
        sleep 1
    done
    node=$(garage node id -q | cut -d@ -f1)
    garage layout assign -z dc1 -c 1G "$node" > /dev/null
    garage layout apply --version 1 > /dev/null
    garage key import --yes -n buggywuggy "$KEY_ID" "$SECRET" > /dev/null
    garage bucket create "$BUCKET" > /dev/null
    garage bucket allow --read --write --owner "$BUCKET" --key "$KEY_ID" > /dev/null
fi

cat <<EXPORTS
export BUGGYWUGGY_ATTACHMENT_STORAGE=s3
export BUGGYWUGGY_S3_BUCKET=$BUCKET
export BUGGYWUGGY_S3_ENDPOINT=http://127.0.0.1:$PORT
export BUGGYWUGGY_S3_REGION=$REGION
export BUGGYWUGGY_S3_PATH_STYLE_ACCESS=true
export BUGGYWUGGY_S3_ACCESS_KEY_ID=$KEY_ID
export BUGGYWUGGY_S3_SECRET_ACCESS_KEY=$SECRET
EXPORTS
echo "Garage runs; the exports above go to BuggyWuggy. Stop with: scripts/try-garage.sh stop" >&2
