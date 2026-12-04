#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# One line per language with the state of its translations (docs/translating.md):
#   scripts/translation-status.sh          every language that has any translation
#   scripts/translation-status.sh de nl    only these languages
#
#   GUI           the web interface (web/src/locales/<code>.json) and what the server shows in
#                 it: messages (messages_<code>.properties), mail templates and process
#                 templates (mail-templates/<code>/, process-templates/<code>/)
#   HELP          the files of the help guides in docs/i18n/<code>/: translated of total,
#                 how many are outdated, how many are machine translations not yet read
#                 (details: scripts/help-translation-status.sh <code>)
#   EXAMPLE DATA  the example projects (example-data/<code>/examples.yaml)
#
# "outdated" for the GUI and the example data: the English file has a commit later than the
# last commit of the translation, so its texts may have changed since. The checks of
# TranslationsTest and locales.test.ts already make sure no key or structure is missing.
# Help files use the git blob id on their first line instead, as HelpDocs does.
set -euo pipefail

cd "$(git -C "$(dirname "$(readlink -f "$0")")" rev-parse --show-toplevel)"

resources=server/src/main/resources

# The files of the guides, as listed in HelpDocs.Guide.
mapfile -t guide_files < <(grep -E '^\s+[A-Z_]+\("[a-z-]+", ".*", List\.of\(' \
    server/src/main/java/org/buggywuggy/help/HelpDocs.java | grep -oE '"[a-z0-9-]+\.md"' | tr -d '"')

# Seconds since 1970 of the last commit that changed a path; a path without a commit (new,
# not yet committed) counts as changed now.
changed() {
    local time
    time=$(git log -1 --format=%ct -- "$1" 2> /dev/null || true)
    echo "${time:-$(date +%s)}"
}

# "missing", "outdated" or "ok" for a translated path against its English path.
state() {
    local english=$1 translation=$2
    if [[ ! -e $translation ]]; then
        echo missing
    elif (($(changed "$english") > $(changed "$translation"))); then
        echo outdated
    else
        echo ok
    fi
}

# messages_pt_BR.properties for pt-br.
properties() {
    local code=$1 region=""
    if [[ $code == *-* ]]; then
        region=_${code#*-}
        region=${region^^}
    fi
    echo "$resources/i18n/messages_${code%%-*}$region.properties"
}

gui() {
    local code=$1 fine=() missing=() outdated=() part s
    declare -A paths=(
        [web]="web/src/locales/en.json web/src/locales/$code.json"
        [server]="$resources/i18n/messages.properties $(properties "$code")"
        [mail]="$resources/mail-templates/en $resources/mail-templates/$code"
        [processes]="$resources/process-templates/en $resources/process-templates/$code"
    )
    for part in web server mail processes; do
        # shellcheck disable=SC2086
        s=$(state ${paths[$part]})
        [[ $s == missing ]] && missing+=("$part")
        [[ $s == outdated ]] && outdated+=("$part")
        [[ $s == ok ]] && fine+=("$part")
    done
    if [[ ${#missing[@]} -eq 4 ]]; then
        echo "missing"
        return
    fi
    local out=()
    if [[ ${#missing[@]} -eq 0 && ${#outdated[@]} -eq 0 ]]; then
        out+=("complete")
    elif [[ ${#fine[@]} -gt 0 ]]; then
        out+=("ok: $(IFS=,; echo "${fine[*]}" | sed 's/,/, /g')")
    fi
    [[ ${#missing[@]} -gt 0 ]] && out+=("missing: $(IFS=,; echo "${missing[*]}" | sed 's/,/, /g')")
    [[ ${#outdated[@]} -gt 0 ]] && out+=("outdated: $(IFS=,; echo "${outdated[*]}" | sed 's/,/, /g')")
    (IFS=';'; echo "${out[*]}" | sed 's/;/; /g')
}

help() {
    local code=$1 translated=0 outdated=0 machine=0 file translation first id
    for file in "${guide_files[@]}"; do
        translation=docs/i18n/$code/$file
        [[ -f $translation ]] || continue
        translated=$((translated + 1))
        first=$(head -n 1 "$translation")
        id=$(sed -nE 's/^<!--[[:space:]]*source:[[:space:]]*[a-z0-9-]+\.md[[:space:]]+([0-9a-f]{7,40}).*$/\1/p' <<< "$first")
        if [[ -z $id || $(git hash-object "docs/$file") != "$id"* ]]; then
            outdated=$((outdated + 1))
        fi
        if [[ $first =~ [[:space:]]machine[[:space:]]*--\> ]]; then
            machine=$((machine + 1))
        fi
    done
    local out="$translated/${#guide_files[@]}"
    ((outdated > 0)) && out+=", $outdated outdated"
    ((machine > 0)) && out+=", $machine machine"
    echo "$out"
}

examples() {
    case $(state "$resources/example-data/en/examples.yaml" "$resources/example-data/$1/examples.yaml") in
        missing) echo "missing (English examples)" ;;
        outdated) echo "outdated" ;;
        ok) echo "up to date" ;;
    esac
}

if [[ $# -gt 0 ]]; then
    languages=("$@")
else
    mapfile -t languages < <(
        {
            find web/src/locales -maxdepth 1 -name '*.json' -printf '%f\n' | sed 's/\.json$//'
            find "$resources/i18n" -maxdepth 1 -name 'messages_*.properties' -printf '%f\n' \
                | sed -E 's/^messages_(.*)\.properties$/\1/; s/_/-/; s/.*/\L&/'
            for dir in "$resources/mail-templates" "$resources/process-templates" "$resources/example-data" docs/i18n; do
                find "$dir" -mindepth 1 -maxdepth 1 -type d -printf '%f\n' 2> /dev/null
            done
        } | grep -vx en | sort -u
    )
fi

format='%-6s %-46s %-24s %s\n'
# shellcheck disable=SC2059
printf "$format" LANG GUI HELP "EXAMPLE DATA"
# shellcheck disable=SC2059
printf "$format" en "source" "source" "source"
for code in "${languages[@]}"; do
    [[ $code == en ]] && continue
    # shellcheck disable=SC2059
    printf "$format" "$code" "$(gui "$code")" "$(help "$code")" "$(examples "$code")"
done
