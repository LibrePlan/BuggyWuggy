# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/server-import (docs/plan-server-import.md), on top of base.sh: the user
# alice (alice@example.org), whom the migration matches to alice of the throwaway MantisBT
# (scripts/try-mantis.sh start --projects 55) by e-mail address. The MantisBT is started separately.

bw_user alice "Alice Liddell" > /dev/null

BW_LOGINS+=(
    "alice / $BW_TRY_PASSWORD   matched to alice of the MantisBT by e-mail address"
    "MantisBT: scripts/try-mantis.sh start --projects 55 (then http://127.0.0.1:18095, administrator / root)"
)
