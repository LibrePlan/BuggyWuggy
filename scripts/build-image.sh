#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Builds the container image (container/Dockerfile) from a jar, as the release workflow does,
# and checks that it starts:
#
#   scripts/build-image.sh [jar] [tag]     default server/target/buggywuggy.jar, buggywuggy:local
set -euo pipefail

# The repository of this script, wherever it is started from.
root=$(readlink -f "$(dirname "$(readlink -f "$0")")/..")
jar=$(readlink -f "${1:-$root/server/target/buggywuggy.jar}")
tag=${2:-buggywuggy:local}
[[ -f $jar ]] || { echo "error: $jar is missing: ./mvnw -B package -DskipTests" >&2; exit 1; }

version=$(unzip -p "$jar" META-INF/build-info.properties | sed -n 's/^build.version=//p')
revision=$(git -C "$root" rev-parse HEAD 2> /dev/null || echo unknown)
context=$(mktemp -d)
trap 'rm -rf "$context"' EXIT
cp "$jar" "$context/buggywuggy.jar"

docker build -f "$root/container/Dockerfile" --build-arg VERSION="$version" --build-arg REVISION="$revision" \
    -t "$tag" "$context"

# The image runs BuggyWuggy: the secrets command needs no database.
docker run --rm "$tag" secrets generate --format env | grep -c '^BUGGYWUGGY_.*_KEY=' | grep -qx 3 \
    || { echo "error: the image does not run BuggyWuggy" >&2; exit 1; }
echo "Built $tag (BuggyWuggy $version)."
