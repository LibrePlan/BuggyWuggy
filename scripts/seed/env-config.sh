# BuggyWuggy — open source, self-hosted issue tracker
# Copyright (C) 2026 The BuggyWuggy contributors
# SPDX-License-Identifier: AGPL-3.0-or-later
#
# Seed data for plan/env-config (docs/plan-env-config.md), on top of base.sh: secrets encrypted
# with the keys, so that a missing or other key has something to lose: a webhook (switched
# off, its secret encrypted with the webhook key) and an AI server API key (encrypted with the
# AI server key; the server itself does not exist and is switched off).

bw_api POST /api/v1/admin/webhooks '{"name": "CI", "url": "https://ci.example.org/hook",
    "events": ["issue.created"], "allProjects": true, "active": false}' > /dev/null
bw_api PUT /api/v1/admin/ai '{"url": "https://ai.example.org", "apiKey": "try-api-key",
    "timeoutSeconds": 30, "enabled": false}' > /dev/null

BW_LOGINS+=(
    "Keys: Administration → Backup shows where each key comes from; the checklist stops and starts the server with other keys"
)
