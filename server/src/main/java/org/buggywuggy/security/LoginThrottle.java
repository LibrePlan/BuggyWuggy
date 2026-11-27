/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Limits password guessing: after {@code max-failures} failed logins for the same username
 * from the same client address, further attempts are refused until the window has passed.
 * Besides that, an address with {@code max-failures-per-address} failed logins for any
 * usernames is refused too, so one address cannot try a few passwords on many accounts.
 *
 * <p>Keyed on username <em>and</em> address, so an attacker cannot lock a user out from
 * elsewhere. The count per address is not reset by a successful login, otherwise an attacker
 * could reset it with an account of their own. State is kept in memory per node; that is
 * sufficient for brute-force protection.
 */
@Component
public class LoginThrottle {

    private static final int MAX_TRACKED_KEYS = 10_000;

    private record Window(int failures, Instant start) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxFailures;
    private final int maxFailuresPerAddress;
    private final Duration window;
    private final Clock clock;

    public LoginThrottle(
            @Value("${buggywuggy.security.login-throttle.max-failures:5}") int maxFailures,
            @Value("${buggywuggy.security.login-throttle.max-failures-per-address:50}") int maxFailuresPerAddress,
            @Value("${buggywuggy.security.login-throttle.window:15m}") Duration window,
            Clock clock) {
        this.maxFailures = maxFailures;
        this.maxFailuresPerAddress = maxFailuresPerAddress;
        this.window = window;
        this.clock = clock;
    }

    public static String key(String username, String clientAddress) {
        return username.trim().toLowerCase(Locale.ROOT) + '|' + clientAddress;
    }

    public boolean isBlocked(String key) {
        return failures(key) >= maxFailures || failures(addressKey(key)) >= maxFailuresPerAddress;
    }

    /** The failures of a key within its window. */
    private int failures(String key) {
        Window w = windows.get(key);
        if (w == null) {
            return 0;
        }
        if (expired(w)) {
            windows.remove(key, w);
            return 0;
        }
        return w.failures();
    }

    public void recordFailure(String key) {
        if (windows.size() > MAX_TRACKED_KEYS) {
            windows.values().removeIf(this::expired);
        }
        count(key);
        count(addressKey(key));
    }

    private void count(String key) {
        windows.compute(key, (k, w) -> w == null || expired(w)
                ? new Window(1, clock.instant())
                : new Window(w.failures() + 1, w.start()));
    }

    /** The key of all failures of the address of a username key; '|' never ends a username key. */
    private static String addressKey(String key) {
        return "|" + key.substring(key.lastIndexOf('|') + 1);
    }

    public void recordSuccess(String key) {
        windows.remove(key);
    }

    private boolean expired(Window w) {
        return clock.instant().isAfter(w.start().plus(window));
    }
}
