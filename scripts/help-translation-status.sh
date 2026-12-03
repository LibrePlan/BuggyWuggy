#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Shows per language which files of the help guides are translated, outdated or missing
# (docs/plan-help-i18n.md):
#   scripts/help-translation-status.sh        every language in docs/i18n/
#   scripts/help-translation-status.sh nl     one language (also one without translations yet)
# A translation is outdated when the git blob id on its first line,
# <!-- source: <file> <id> [machine] -->, is not that of the English file as it is now; "machine"
# marks a machine translation that no person has read yet. For each outdated
# file it prints the command that shows what changed in English since, and the new
# source line to put in the translation once it is brought up to date.
set -euo pipefail

cd "$(git -C "$(dirname "$(readlink -f "$0")")" rev-parse --show-toplevel)"

# The files of the guides, as listed in HelpDocs.Guide.
mapfile -t files < <(grep -E '^\s+[A-Z_]+\("[a-z-]+", ".*", List\.of\(' \
    server/src/main/java/org/buggywuggy/help/HelpDocs.java | grep -oE '"[a-z0-9-]+\.md"' | tr -d '"')
if [[ ${#files[@]} -eq 0 ]]; then
    echo "error: no guide files found in HelpDocs.java" >&2
    exit 1
fi

if [[ $# -gt 0 ]]; then
    languages=("$@")
else
    mapfile -t languages < <(find docs/i18n -mindepth 1 -maxdepth 1 -type d -printf '%f\n' 2> /dev/null | sort)
fi
if [[ ${#languages[@]} -eq 0 ]]; then
    echo "No translations yet (docs/i18n/<language>/<file>.md)."
    exit 0
fi

for language in "${languages[@]}"; do
    translated=0
    echo "$language:"
    for file in "${files[@]}"; do
        translation=docs/i18n/$language/$file
        current=$(git hash-object "docs/$file")
        if [[ ! -f $translation ]]; then
            echo "  missing    $file"
            continue
        fi
        translated=$((translated + 1))
        first=$(head -n 1 "$translation")
        source=$(sed -nE 's/^<!--[[:space:]]*source:[[:space:]]*([a-z0-9-]+\.md)[[:space:]]+([0-9a-f]{7,40})([[:space:]]+machine)?[[:space:]]*-->.*$/\1 \2/p' <<< "$first")
        name=${source% *}
        id=${source#* }
        machine=""
        if [[ $first =~ [[:space:]]machine[[:space:]]*--\> ]]; then
            machine=" (machine translation, not yet read)"
        fi
        if [[ -z $source || $name != "$file" ]]; then
            echo "  no source  $file: the first line must be <!-- source: $file $current -->"
        elif [[ $current == "$id"* ]]; then
            echo "  up to date $file$machine"
        else
            echo "  outdated   $file$machine"
            echo "             what changed: git cat-file -p $id | diff -u - docs/$file"
            echo "             when done, first line: <!-- source: $file $current -->"
        fi
    done
    echo "  $translated of ${#files[@]} files translated"
done
