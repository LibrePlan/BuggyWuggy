# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/open-collective (internal docs/plan-open-collective.md), on top of base.sh:
# nothing beyond base.sh: base.sh has no donation code, so the login page asks for one. Start
# the donation site stand-in first (docs/checklists/open-collective.md):
#   eval "$(scripts/try-donate.sh)" && scripts/try-branch.sh --working-tree

BW_LOGINS+=(
    "Donations: Administration → Donation; the donation site stand-in logs with scripts/try-donate.sh log"
)
