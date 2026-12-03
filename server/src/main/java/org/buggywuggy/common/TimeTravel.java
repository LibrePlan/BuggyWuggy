/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.common;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.function.Supplier;

/**
 * The application's clock (bean {@code clock}): the system clock, unless the current thread has
 * set another time with {@link #at}. Only the example data uses that (docs/plan-example-data.md),
 * to give its story dates in the past; every other thread, and that thread outside
 * {@code at}, sees the real time.
 */
public final class TimeTravel extends Clock {

    private static final ThreadLocal<Instant> NOW = new ThreadLocal<>();

    private final Clock system;

    public TimeTravel(Clock system) {
        this.system = system;
    }

    /** Runs {@code work} with "now" at {@code time} on this thread, and returns its result. */
    public static <T> T at(Instant time, Supplier<T> work) {
        Instant before = NOW.get();
        NOW.set(time);
        try {
            return work.get();
        } finally {
            if (before == null) {
                NOW.remove();
            } else {
                NOW.set(before);
            }
        }
    }

    @Override
    public Instant instant() {
        Instant fixed = NOW.get();
        return fixed != null ? fixed : system.instant();
    }

    @Override
    public ZoneId getZone() {
        return system.getZone();
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new TimeTravel(system.withZone(zone));
    }
}
