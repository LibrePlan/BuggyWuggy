#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Prints the section of one version from CHANGELOG.md, without its heading: the text of the
# GitHub release of that version (.github/workflows/release.yml, CONTRIBUTING.md "Releasing").
#
#   scripts/changelog-section.sh 3.11.0
#
# Exit status 1 when CHANGELOG.md has no section for that version, or it is empty.
set -euo pipefail

root=$(readlink -f "$(dirname "$(readlink -f "$0")")/..")
version=${1:?usage: scripts/changelog-section.sh <version>}
section=$(awk -v v="$version" '
    /^## / { if (found) exit; found = ($0 ~ "^## \\[" v "\\]" || $0 ~ "^## " v "( |$)"); next }
    found' "$root/CHANGELOG.md" | sed -e '/./,$!d' | sed -e ':a' -e '/^\n*$/{$d;N;ba' -e '}')
if [[ -z ${section//[[:space:]]/} ]]; then
    echo "error: CHANGELOG.md has no section for $version" >&2
    exit 1
fi
printf '%s\n' "$section"
