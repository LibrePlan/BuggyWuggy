#!/usr/bin/env bash
# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# A stand-in for the donation site (donate.buggywuggy.org) for a manual test of donations with
# scripts/try-branch.sh: static pages served by Python on 127.0.0.1:18091.
#
#   eval "$(scripts/try-donate.sh)"        starts it and prints the BUGGYWUGGY_DONATION_SITE export
#   scripts/try-branch.sh --working-tree   then starts BuggyWuggy with it
#   scripts/try-donate.sh code R TEXT      serves TEXT (a donation code) at /codes/R
#   scripts/try-donate.sh rm R             no code for R any more (404)
#   scripts/try-donate.sh log              every request the site got, with its query
#   scripts/try-donate.sh stop             stops it and removes its files
#
# /start stands in for Open Collective: it shows the parameters it got and has a button
# "Pretend it is paid", which goes through /done back to BuggyWuggy, as the real site will.
# Only the export goes to standard output; messages go to standard error.
set -euo pipefail

# The repository of this script, wherever it is started from.
root=$(readlink -f "$(dirname "$(readlink -f "$0")")/..")
dir=$root/target/try-donate
PORT=18091
site=http://127.0.0.1:$PORT

running() {
    [[ -f $dir/pid ]] && kill -0 "$(cat "$dir/pid")" 2> /dev/null
}

case ${1:-start} in
stop)
    if running; then kill "$(cat "$dir/pid")"; fi
    rm -rf "$dir"
    echo "Stopped." >&2
    exit 0
    ;;
code)
    [[ $# -eq 3 ]] || { echo "usage: $0 code <reference> <code>" >&2; exit 2; }
    mkdir -p "$dir/www/codes"
    printf '%s\n' "$3" > "$dir/www/codes/$2"
    echo "Serving a code at $site/codes/$2" >&2
    exit 0
    ;;
rm)
    rm -f "$dir/www/codes/${2:?usage: $0 rm <reference>}"
    exit 0
    ;;
log)
    cat "$dir/requests.log"
    exit 0
    ;;
start)
    ;;
*)
    echo "usage: $0 [start|code|rm|log|stop]" >&2
    exit 2
    ;;
esac

if ! running; then
    mkdir -p "$dir/www/start" "$dir/www/done" "$dir/www/codes"
    cat > "$dir/www/start/index.html" <<'HTML'
<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><title>Donation site (test stand-in)</title>
<style>body{font-family:sans-serif;max-width:46em;margin:2em auto}td{padding:2px 8px;font-family:monospace}</style></head>
<body>
<h1>Open Collective (test stand-in)</h1>
<p>This page stands in for donate.buggywuggy.org/start and Open Collective. Parameters it got:</p>
<table id="params"></table>
<p><button id="paid">Pretend it is paid</button> <button id="cancel">Cancel the donation</button></p>
<script>
const q = new URLSearchParams(location.search);
for (const [k, v] of q) {
  const tr = document.createElement('tr');
  tr.innerHTML = '<td></td><td></td>';
  tr.cells[0].textContent = k;
  tr.cells[1].textContent = v;
  document.getElementById('params').append(tr);
}
// As Open Collective will: back to /done, with what it appends to the redirect.
const done = (extra) => '/done/?' + new URLSearchParams({ ref: q.get('ref') ?? '', return: q.get('return') ?? '', ...extra });
document.getElementById('paid').onclick = () => location.assign(done({ orderId: 'TEST-' + Date.now(), status: 'PAID' }));
document.getElementById('cancel').onclick = () => location.assign(done({ status: 'CANCELLED' }));
</script></body></html>
HTML
    cat > "$dir/www/done/index.html" <<'HTML'
<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><title>Thank you (test stand-in)</title></head>
<body><p>Back to BuggyWuggy ...</p>
<script>
// Everything except "return" goes on to BuggyWuggy, which logs it.
const q = new URLSearchParams(location.search);
const back = q.get('return');
q.delete('return');
if (back && /^https?:\/\/.+\/admin\/donation$/.test(back)) location.replace(back + '?' + q);
else document.body.textContent = 'No valid return address: ' + back;
</script></body></html>
HTML
    echo "Starting the donation site stand-in on $site ..." >&2
    (cd "$dir/www" && exec python3 -u -m http.server --bind 127.0.0.1 "$PORT") >> "$dir/requests.log" 2>&1 &
    echo $! > "$dir/pid"
    for _ in $(seq 1 50); do
        curl -fsS -o /dev/null "$site/start/" 2> /dev/null && break
        sleep 0.1
    done
fi
echo "export BUGGYWUGGY_DONATION_SITE=$site"
