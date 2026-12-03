# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/help-i18n (docs/plan-help-i18n.md), on top of base.sh:
#   anna   profile language Dutch: the user guide has the Dutch TaskWarrior chapter
#   piet   profile language German: no guide is translated, so "The guides are in English"
#   jan    profile language English: no switch and no notes
#   admin  English; Administration → E-mail → Languages shows "Help 1 of 4" for Dutch

bw_api PATCH "/api/v1/admin/users/$ANNA" '{"locale": "nl"}' > /dev/null
bw_api PATCH "/api/v1/admin/users/$PIET" '{"locale": "de"}' > /dev/null
bw_api PATCH "/api/v1/admin/users/$JAN" '{"locale": "en"}' > /dev/null

BW_LOGINS+=(
    "anna: Dutch (TaskWarrior chapter translated); piet: German (nothing translated); jan: English"
)
