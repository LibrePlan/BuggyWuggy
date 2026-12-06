#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Sets up a clone for working on BuggyWuggy (CONTRIBUTING.md, "Before you push"), once per clone:
#
#   scripts/setup-git.sh [remote...]     default: origin
#
# - switches on the git hooks in .githooks (version numbers, and the checks below);
# - main: no commits directly on it, and a merge only of a commit that passed
#   scripts/ci-local.sh (bwflow.mainCheck);
# - makes every push of a branch or tag to these remotes wait for a green scripts/ci-local.sh
#   of exactly that commit.
#
# Running it again changes nothing; remotes that already require CI keep their own check.
# Show the result: git config --get-regexp '^(core\.hookspath|bwflow\.)'
set -euo pipefail

root=$(readlink -f "$(dirname "$(readlink -f "$0")")/..")
git() { command git -C "$root" "$@"; }

remotes=("$@")
[[ ${#remotes[@]} -gt 0 ]] || remotes=(origin)
for remote in "${remotes[@]}"; do
    if ! git remote get-url "$remote" > /dev/null 2>&1; then
        echo "error: no remote '$remote' in this clone (git remote -v)" >&2
        exit 1
    fi
done

git config core.hooksPath .githooks
echo "Git hooks: .githooks"
if git config --get bwflow.mainCheck > /dev/null; then
    echo "main: keeps its check ($(git config --get bwflow.mainCheck))"
else
    git config bwflow.mainCheck "scripts/ci-local.sh check"
    echo "main: only merges of a commit with a green scripts/ci-local.sh"
fi

required=" $(git config --get bwflow.requireCi || true) "
for remote in "${remotes[@]}"; do
    [[ $required == *" $remote "* ]] || required+="$remote "
    if git config --get "bwflow.ciCheck.$remote" > /dev/null; then
        echo "$remote: keeps its check ($(git config --get "bwflow.ciCheck.$remote"))"
    else
        git config "bwflow.ciCheck.$remote" "scripts/ci-local.sh check"
        echo "$remote: a push needs a green scripts/ci-local.sh"
    fi
done
required=$(xargs <<< "$required")
git config bwflow.requireCi "$required"
echo "Remotes that require CI: $required"
