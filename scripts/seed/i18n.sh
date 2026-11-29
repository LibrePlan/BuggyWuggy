# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/i18n (docs/plan-i18n.md), on top of base.sh:
#   anna   profile language Dutch: the interface and her mails are in Dutch, whatever the browser
#   piet   no profile language: the interface follows the browser (mails: the default, English)
#   jan    profile language English, also with a Dutch browser
#   Deutsch (de) enabled, without any translation: Administration → E-mail shows what is missing,
#          and a German browser gets an English interface with German dates
#   issues with several comments and watchers, so plural forms and dates show

bw_api PATCH "/api/v1/admin/users/$ANNA" '{"locale": "nl"}' > /dev/null
bw_api PATCH "/api/v1/admin/users/$JAN" '{"locale": "en"}' > /dev/null
bw_api POST /api/v1/admin/languages '{"code": "de", "name": "Deutsch"}' > /dev/null

bw_comment "$TRY_BUG" "Also on the about page."
bw_comment "$TRY_BUG" "Fixed in the footer template; please check." 30
bw_comment "$TRY_TASK" "The chapter on languages is new."
for user in "$ANNA" "$JAN"; do
    bw_api PUT "/api/v1/issues/$TRY_BUG/watchers/$user" > /dev/null
done

BW_LOGINS+=(
    "anna: profile language Dutch; piet: no language (browser); jan: profile language English"
    "Deutsch (de) is enabled without translation: see Administration → E-mail → Languages"
)
