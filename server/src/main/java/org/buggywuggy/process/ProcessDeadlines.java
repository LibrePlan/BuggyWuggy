/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Checks every minute for process steps whose deadline passed (docs/plan-processes.md, "Deadlines"). */
@Component
public class ProcessDeadlines {

    private static final Logger log = LoggerFactory.getLogger(ProcessDeadlines.class);

    private final ProcessEngine engine;

    public ProcessDeadlines(ProcessEngine engine) {
        this.engine = engine;
    }

    @Scheduled(fixedDelayString = "${buggywuggy.processes.deadline-interval:60s}", initialDelayString = "30s")
    public void run() {
        try {
            int escalated = engine.escalateOverdue();
            if (escalated > 0) {
                log.info("Escalated {} overdue process step(s)", escalated);
            }
        } catch (RuntimeException e) {
            log.error("Checking process deadlines failed", e);
        }
    }
}
