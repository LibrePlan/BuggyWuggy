# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/example-data (docs/plan-example-data.md), on top of base.sh: the example
# projects EX, TEST and PROC in English, added as the setup page adds them, with the
# administrator as project lead. The example people (ex.robin, ex.tess, ...) have no password.

bw_api POST /api/v1/admin/examples > /dev/null

BW_LOGINS+=(
    "Example projects EX, TEST and PROC (English): Administration → Import → Example projects removes them"
)
