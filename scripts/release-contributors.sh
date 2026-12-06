#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# The contributors to a release, for CHANGELOG.md (CONTRIBUTING.md, "Releasing"):
#
#   scripts/release-contributors.sh <previous tag> [<tag or branch>]     default: HEAD
#
# Prints, sorted by name, everyone who authored a commit in previous..tag, or is named in a
# Co-authored-by line of one. Names only, without e-mail addresses; a .mailmap is respected.
# Example: scripts/release-contributors.sh v3.1.0 main
set -euo pipefail

root=$(readlink -f "$(dirname "$(readlink -f "$0")")/..")
from=${1:?usage: scripts/release-contributors.sh <previous tag> [<tag or branch>]}
to=${2:-HEAD}
for ref in "$from" "$to"; do
    git -C "$root" rev-parse --verify --quiet "$ref^{commit}" > /dev/null \
        || { echo "error: '$ref' is not a commit" >&2; exit 2; }
done

git -C "$root" log --use-mailmap --format='%aN%n%(trailers:key=Co-authored-by,valueonly,separator=%x0A)' \
        "$from..$to" \
    | sed -e 's/[[:space:]]*<[^>]*>[[:space:]]*$//' -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' \
    | grep -v '^$' | LC_ALL=C sort -u
