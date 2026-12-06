#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Local CI: the checks of .forgejo/workflows/ci.yml, on this machine, before a push.
#
#   scripts/ci-local.sh [commit]           build and test a commit (default HEAD)
#   scripts/ci-local.sh check <commit> [ref]
#                                          exit 0 when that commit passed (for the pre-push hook)
#   scripts/ci-local.sh jar [commit]       print the path of the jar of a commit that passed
#
# The commit is checked out into a separate worktree (target/ci-local/work), so changes that
# are not committed and old build output cannot influence the result: what passes here is
# exactly what Forgejo CI builds. A commit that passes is marked in .git/bw-ci-local/<commit>,
# and its jar and SBOMs are kept in target/ci-local/<commit>/; a failure keeps the log and the
# test reports there.
#
# The pre-push hook uses "check" for the remotes in git config bwflow.ciCheck.<remote>, e.g.
#   git config bwflow.requireCi "origin"
#   git config bwflow.ciCheck.origin "scripts/ci-local.sh check"
# Every branch and tag is checked (main and merge commits too); other refs pass. A commit also
# counts as passed when it has exactly the content (tree) of a parent that passed: a merge into
# main that adds nothing to the branch it merges. The hooks also use "check" for a merge into
# main (git config bwflow.mainCheck). Set it all up with scripts/setup-git.sh (CONTRIBUTING.md).
set -euo pipefail

# The repository of this script, wherever it is started from. From the script's own place: git
# rev-parse would answer the current directory in a hook of a worktree (GIT_DIR set).
root=$(readlink -f "$(dirname "$(readlink -f "$0")")/..")
marks=$(cd "$root" && cd "$(git rev-parse --git-common-dir)" && pwd)/bw-ci-local

commit_of() {
    git -C "$root" rev-parse --verify --quiet "${1:-HEAD}^{commit}" \
        || { echo "error: '${1:-HEAD}' is not a commit" >&2; exit 2; }
}

# True when the commit passed, or has exactly the content of a parent that passed (the same
# tree builds the same application).
passed() {
    local sha=$1 tree parent
    [[ -f $marks/$sha ]] && return 0
    tree=$(git -C "$root" rev-parse "$sha^{tree}")
    for parent in $(git -C "$root" rev-parse "$sha^@"); do
        if [[ -f $marks/$parent && $(git -C "$root" rev-parse "$parent^{tree}") == "$tree" ]]; then
            return 0
        fi
    done
    return 1
}

cmd_check() {
    local sha ref=${2:-}
    sha=$(commit_of "${1:?usage: scripts/ci-local.sh check <commit> [ref]}")
    case $ref in
        "" | refs/heads/* | refs/tags/*) ;;
        *) return 0 ;; # e.g. refs/notes: no build to check
    esac
    passed "$sha" && return 0
    echo "Local CI has not passed for ${sha:0:10}: run scripts/ci-local.sh ${sha:0:10}" >&2
    if [[ -n $(git -C "$root" rev-parse --verify --quiet "$sha^2") ]]; then
        echo "  It is a merge with other content than the branch it merges: merge main into that branch" >&2
        echo "  first, run scripts/ci-local.sh there, then merge the branch (CONTRIBUTING.md, Releasing)." >&2
    fi
    return 1
}

cmd_jar() {
    local sha
    sha=$(commit_of "${1:-HEAD}")
    [[ -f $marks/$sha && -f $root/target/ci-local/$sha/buggywuggy.jar ]] \
        || { echo "No jar for ${sha:0:10}: run scripts/ci-local.sh ${sha:0:10}" >&2; return 1; }
    echo "$root/target/ci-local/$sha/buggywuggy.jar"
}

# Reads the build output and prints a line with the time when a phase starts; everything else
# goes only to the log.
phases() {
    local line
    while IFS= read -r line; do
        case $line in
            *"npm (npm-ci) @ buggywuggy-web"*) step "web UI: installing the npm packages" ;;
            *"npm (npm-build) @ buggywuggy-web"*) step "web UI: building" ;;
            *"npm (npm-test) @ buggywuggy-web"*) step "web UI: tests" ;;
            *"compiler:"*":compile (default-compile) @ buggywuggy-server"*) step "server: compiling" ;;
            *"surefire:"*":test (default-test) @ buggywuggy-server"*) step "server: tests (the longest phase)" ;;
            *"Tests run: "*", Skipped: "[0-9]*) [[ $line == *" -- in "* ]] || step "  ${line#\[*\] }" ;;
            *"repackage (repackage) @ buggywuggy-server"*) step "server: the jar" ;;
            "== scripts/ci/check-api-types.sh") step "API types: starting the jar and comparing" ;;
            *"BUILD FAILURE"*) step "build failed" ;;
        esac
    done
}

# Warns about translations that are outdated against the English files in a checkout
# (scripts/translation-status.sh): the languages with "outdated" in a column, or nothing.
# A warning only; the build does not fail on it.
translation_warnings() {
    local dir=$1 lines
    [[ -x $dir/scripts/translation-status.sh ]] || return 0
    lines=$("$dir/scripts/translation-status.sh" 2> /dev/null | awk 'NR == 1 || /outdated/') || return 0
    [[ $(wc -l <<< "$lines") -gt 1 ]] || return 0
    echo "WARNING: outdated translations in this commit:"
    sed 's/^/  /' <<< "$lines"
    echo "  Details: scripts/translation-status.sh, scripts/help-translation-status.sh <language>"
}

step() {
    echo "[$(date +%T)] $*"
}

cmd_run() {
    local sha out work status=0 started
    sha=$(commit_of "${1:-HEAD}")
    if [[ $sha == $(git -C "$root" rev-parse HEAD) && -n $(git -C "$root" status --porcelain --untracked-files=no) ]]; then
        echo "error: the working tree has changes that are not committed; they would not be in this build." >&2
        echo "  Commit them (or put them aside with git stash) and run again." >&2
        exit 1
    fi
    out=$root/target/ci-local/$sha
    work=$root/target/ci-local/work
    rm -rf "$out"
    mkdir -p "$out" "$marks"
    rm -f "$marks/$sha"

    git -C "$root" worktree remove --force "$work" 2> /dev/null || rm -rf "$work"
    git -C "$root" worktree prune
    git -C "$root" worktree add --detach --quiet "$work" "$sha"
    # Expanded now: $work is local to this function and gone when the EXIT trap runs.
    # shellcheck disable=SC2064
    trap "git -C '$root' worktree remove --force '$work' 2> /dev/null || true" EXIT
    # The Node.js that an earlier build downloaded: saves a download, does not change the build.
    [[ -d $root/web/node ]] && cp -a "$root/web/node" "$work/web/"

    local translations
    translations=$(translation_warnings "$work")

    started=$(date +%s)
    echo "Local CI for ${sha:0:10} ($(git -C "$root" log -1 --format=%s "$sha"))"
    echo "Log: $out/build.log"
    (
        cd "$work"
        echo "== ./mvnw -B -ntp verify -Pperformance"
        # As on the server: the single sign-on tests use the built-in OpenID Connect provider.
        # Locally also the speed tests (@Tag("performance"), e.g. IssueVisibilityPerformanceTest).
        BUGGYWUGGY_TEST_OIDC=mock ./mvnw -B -ntp verify -Pperformance
        echo "== scripts/ci/check-api-types.sh"
        DB_CONTAINER=buggywuggy-ci-local-$$ RUNNER_TEMP="$out/tmp" scripts/ci/check-api-types.sh
    ) 2>&1 | tee "$out/build.log" | phases || status=$?

    if [[ $status -ne 0 ]]; then
        mkdir -p "$out/reports"
        for dir in server/target/surefire-reports server/target/failsafe-reports web/target/vitest-reports; do
            [[ -d $work/$dir ]] && cp -a "$work/$dir" "$out/reports/"
        done
        grep -E "Tests run:.*(Failures: [1-9]|Errors: [1-9])|\[ERROR\]|::error::|FAIL" "$out/build.log" | head -n 30 >&2 || true
        echo >&2
        [[ -n $translations ]] && echo "$translations" >&2 && echo >&2
        echo "FAILED after $(( $(date +%s) - started ))s: ${sha:0:10}. Log: $out/build.log, reports: $out/reports/" >&2
        exit 1
    fi

    cp "$work/server/target/buggywuggy.jar" "$out/"
    mkdir -p "$out/sbom"
    cp "$work/server/target/classes/META-INF/sbom/application.cdx.json" \
       "$work/web/target/classes/META-INF/sbom/web.cdx.json" "$out/sbom/" 2> /dev/null || true
    date -Iseconds > "$marks/$sha"
    [[ -n $translations ]] && echo "$translations" && echo
    echo "PASSED after $(( $(date +%s) - started ))s: ${sha:0:10}. Jar: $out/buggywuggy.jar"
    echo "Try it: scripts/try-branch.sh"
}

case ${1:-} in
    check) shift; cmd_check "$@" ;;
    jar) shift; cmd_jar "$@" ;;
    -h | --help) grep -E '^#( |$)' "$0" | head -n 22 | cut -c3- ;;
    *) cmd_run "$@" ;;
esac
