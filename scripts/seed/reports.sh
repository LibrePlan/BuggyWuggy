# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/reports (docs/plan-reports.md), on top of base.sh. Loads the test cases
# and runs of tests.sh, and adds in TRY:
#   version     1.0 with RP_DONE (resolved), RP_OPEN, RP_SECRET (restricted) and TRY_BUG
#   RP_OPEN     a description with a task list, a table, code and an attached image; Ukrainian
#               text in its summary
#   RP_SECRET   restricted: piet and jan do not see it
#   time        anna and piet book hours on several days; anna has a cost rate

# shellcheck source=scripts/seed/tests.sh
. scripts/seed/tests.sh

RP_VERSION=$(bw_api POST /api/v1/projects/TRY/versions '{"name": "1.0"}' | jq -r .id)

RP_DONE=$(bw_issue TRY Bug "Footer shows the wrong year" "$PIET" "Fixed in the template.")
RP_OPEN=$(bw_issue TRY Story "Export issues — експорт завдань" "$ANNA" "$(cat <<'MD'
Users want the issues **on paper**.

- [x] PDF
- [x] ODT
- [ ] Scheduled by mail

| Format | Editable |
|---|---|
| PDF | no |
| ODT | yes |

```
GET /api/v1/issues/TRY-1/report?format=PDF
```

![Mock-up](attachment:mockup.png)
MD
)")
RP_SECRET=$(bw_issue TRY Task "Price increase for 2027" "$ANNA" "Not to be shared before January.")
bw_api PUT "/api/v1/issues/$RP_SECRET/restriction" '{"restricted": true}' > /dev/null
for key in "$RP_DONE" "$RP_OPEN" "$RP_SECRET" "$TRY_BUG"; do
    bw_api PATCH "/api/v1/issues/$key" "$(jq -nc --argjson v "$RP_VERSION" '{fixVersionIds: [$v]}')" > /dev/null
done
RP_TRANSITION=$(bw_api GET "/api/v1/issues/$RP_DONE/transitions" | jq -r '[.[] | select(.setsResolution)][0].id')
RP_RESOLUTION=$(bw_api GET /api/v1/resolutions | jq -r '.[] | select(.name == "Done") | .id')
bw_api POST "/api/v1/issues/$RP_DONE/transitions" \
    "$(jq -nc --argjson t "$RP_TRANSITION" --argjson r "$RP_RESOLUTION" '{transitionId: $t, resolutionId: $r}')" > /dev/null

# A 240×120 PNG for the description of RP_OPEN.
MOCKUP=$(mktemp --suffix=.png)
python3 - "$MOCKUP" <<'PY'
import struct, sys, zlib
w, h = 240, 120
raw = b''.join(b'\x00' + b''.join(bytes((40 + x // 2 % 200, 120, 200 - y)) for x in range(w)) for y in range(h))
def chunk(t, d):
    return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0)) \
    + chunk(b'IDAT', zlib.compress(raw)) + chunk(b'IEND', b'')
open(sys.argv[1], 'wb').write(png)
PY
curl -sS --fail-with-body -H "Authorization: Bearer $BW_TOKEN" -H "Accept: application/json" \
    -F "file=@$MOCKUP;filename=mockup.png;type=image/png" "$BW_URL/api/v1/issues/$RP_OPEN/attachments" > /dev/null
rm -f "$MOCKUP"

# Time: anna (with a rate) and piet, on days in this month and the last.
bw_api PUT "/api/v1/projects/TRY/cost-rates/$ANNA" '{"hourlyRate": 85}' > /dev/null
bw_api PUT "/api/v1/projects/TRY/budget" '{"amount": 5000, "timeRequired": false}' > /dev/null
ANNA_TOKEN=$(bw_token anna "$BW_TRY_PASSWORD")
PIET_TOKEN=$(bw_token piet "$BW_TRY_PASSWORD")
bw_as "$ANNA_TOKEN" bw_comment "$RP_OPEN" "Made the first PDF." 150
bw_as "$ANNA_TOKEN" bw_comment "$RP_SECRET" "Worked out the new prices." 240
bw_as "$PIET_TOKEN" bw_comment "$RP_DONE" "Fixed the footer template." 45
bw_as "$PIET_TOKEN" bw_comment "$TRY_BUG" "Looked into the year in the footer." 30
# Spread the entries over the last weeks, so *per day* and *per week* differ.
docker exec "$DB_CONTAINER" psql -q -U buggywuggy -d buggywuggy -v ON_ERROR_STOP=1 -c "
    update time_entry set created_at = created_at - make_interval(days => (id * 7 % 30)::int)
    where project_id = (select id from project where key = 'TRY');"

BW_LOGINS+=(
    "reports  version 1.0: $RP_DONE (done), $RP_OPEN (image, task list), $RP_SECRET (restricted), $TRY_BUG"
    "anna     budget manager of TRY: sees $RP_SECRET and may export costs"
    "piet     developer: does not see $RP_SECRET; costs are disabled with a ?"
)
