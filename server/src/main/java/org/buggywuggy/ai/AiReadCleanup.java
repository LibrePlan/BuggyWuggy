/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Keeps the AI interface small: changes older than 30 days (an AI server that was away longer
 * rebuilds its index) and expired tickets are removed every hour.
 */
@Component
public class AiReadCleanup {

    private static final Logger log = LoggerFactory.getLogger(AiReadCleanup.class);

    private final JdbcTemplate jdbc;

    public AiReadCleanup(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    public void clean() {
        // Remember up to which transaction changes are gone, for the readers (changes_pruned_until).
        int changes = jdbc.queryForObject("""
                with removed as (
                    delete from integration_change where at < now() - interval '30 days' returning xid),
                kept as (
                    insert into integration_change_pruned (id, max_xid)
                    select 1, max(xid) from removed having count(*) > 0
                    on conflict (id) do update
                        set max_xid = greatest(integration_change_pruned.max_xid, excluded.max_xid))
                select count(*) from removed""", Integer.class);
        int tickets = jdbc.update("delete from ai_ticket where expires_at < now() - interval '1 hour'");
        if (changes + tickets > 0) {
            log.debug("Removed {} old changes and {} expired AI tickets", changes, tickets);
        }
    }
}
