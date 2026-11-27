/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginThrottleTest {

    private Instant now = Instant.parse("2026-11-27T10:00:00Z");

    private final Clock clock = new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    private final LoginThrottle throttle = new LoginThrottle(3, 10, Duration.ofMinutes(15), clock);

    @Test
    void aUsernameIsBlockedFromOneAddressOnly() {
        String key = LoginThrottle.key("Anna", "10.0.0.1");
        for (int i = 0; i < 3; i++) {
            assertThat(throttle.isBlocked(key)).isFalse();
            throttle.recordFailure(key);
        }
        assertThat(throttle.isBlocked(key)).isTrue();
        assertThat(throttle.isBlocked(LoginThrottle.key("anna", "10.0.0.1"))).isTrue();
        assertThat(throttle.isBlocked(LoginThrottle.key("anna", "10.0.0.2"))).isFalse();
        now = now.plus(Duration.ofMinutes(16));
        assertThat(throttle.isBlocked(key)).isFalse();
    }

    @Test
    void anAddressTryingManyUsernamesIsBlocked() {
        // Two guesses per account stay under the limit per username, but not under that per address.
        for (int user = 0; user < 5; user++) {
            for (int i = 0; i < 2; i++) {
                throttle.recordFailure(LoginThrottle.key("user" + user, "10.0.0.1"));
            }
        }
        assertThat(throttle.isBlocked(LoginThrottle.key("someone-else", "10.0.0.1"))).isTrue();
        assertThat(throttle.isBlocked(LoginThrottle.key("someone-else", "10.0.0.2"))).isFalse();
        now = now.plus(Duration.ofMinutes(16));
        assertThat(throttle.isBlocked(LoginThrottle.key("someone-else", "10.0.0.1"))).isFalse();
    }

    @Test
    void aSuccessfulLoginDoesNotResetTheCountOfItsAddress() {
        for (int user = 0; user < 9; user++) {
            throttle.recordFailure(LoginThrottle.key("user" + user, "10.0.0.1"));
        }
        throttle.recordSuccess(LoginThrottle.key("attacker", "10.0.0.1"));
        throttle.recordFailure(LoginThrottle.key("victim", "10.0.0.1"));
        assertThat(throttle.isBlocked(LoginThrottle.key("victim", "10.0.0.1"))).isTrue();
    }
}
