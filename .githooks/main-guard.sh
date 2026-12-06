# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Sourced by pre-commit and pre-merge-commit: guards the branch main (CONTRIBUTING.md, "Working on
# a branch"). Does nothing until configured per clone (scripts/setup-git.sh):
#
#   bwflow.mainCheck  command that checks one commit, exit 0 = local CI passed for it,
#                     e.g. "scripts/ci-local.sh check"
#
# Then on main:
# - an ordinary commit is refused: development happens on a branch, which is merged
#   (override once: BW_ALLOW_MAIN_COMMIT=1 git commit ...);
# - a merge is refused when the commit it merges has not passed the check.
# A fast-forward runs no hook; the pre-push hook checks the commit then.

# main_guard: returns 1 (with a message) when this commit may not be made; 0 otherwise. Sets
# main_merge=true for a merge on main.
main_guard() {
    main_merge=false
    local check branch merge_head commit status=0
    check=$(git config --get bwflow.mainCheck || true)
    branch=$(git symbolic-ref --short -q HEAD || true)
    [[ -n $check && $branch == main ]] || return 0
    # The merged commits: in MERGE_HEAD when git commit completes a merge; during
    # pre-merge-commit git has not written it yet and names them in GITHEAD_<commit> instead.
    merge_head=$(git rev-parse --git-path MERGE_HEAD)
    local merged=()
    if [[ -f $merge_head ]]; then
        mapfile -t merged < "$merge_head"
    else
        local name
        for name in $(compgen -v GITHEAD_ || true); do
            merged+=("${name#GITHEAD_}")
        done
    fi
    if [[ ${#merged[@]} -eq 0 ]]; then
        [[ ${BW_ALLOW_MAIN_COMMIT:-} == 1 ]] && return 0
        echo "main: no commits directly on main; work on a branch (plan/<topic>, issue/...) and merge it" >&2
        echo "  after a green scripts/ci-local.sh. Really needed: BW_ALLOW_MAIN_COMMIT=1 git commit ..." >&2
        return 1
    fi
    main_merge=true
    for commit in "${merged[@]}"; do
        [[ -n $commit ]] || continue
        if ! $check "$commit" >&2; then
            echo "main: the merged commit ${commit:0:10} has not passed scripts/ci-local.sh; not merged." >&2
            echo "  Abort with: git merge --abort" >&2
            status=1
        fi
    done
    return $status
}
