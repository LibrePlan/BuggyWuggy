# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for every manual test (scripts/try-branch.sh): three users with different roles,
# a project and a few issues. A plan adds its own data in scripts/seed/<plan>.sh, which can
# use the variables set here.

ANNA=$(bw_user anna "Anna de Vries")
PIET=$(bw_user piet "Piet Jansen")
JAN=$(bw_user jan "Jan Bakker")

bw_project TRY "Try project" "$ANNA"
bw_role TRY Administrators "$ANNA"
bw_role TRY Developers "$PIET"
bw_role TRY Users "$JAN"

TRY_BUG=$(bw_issue TRY Bug "Login page shows the wrong year" "$PIET" "The footer says 2025.")
TRY_TASK=$(bw_issue TRY Task "Update the installation guide" "$ANNA")
TRY_STORY=$(bw_issue TRY Story "As a user I want to export my issues" "")
bw_comment "$TRY_BUG" "Seen in Firefox and Chrome."

BW_LOGINS+=(
    "anna / $BW_TRY_PASSWORD   project administrator of TRY"
    "piet / $BW_TRY_PASSWORD   developer in TRY"
    "jan  / $BW_TRY_PASSWORD   user in TRY"
)
