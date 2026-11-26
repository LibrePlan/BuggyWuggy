/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The shared examples of time-spent-cases.json; the web UI's tests read the same file. */
class TimeSpentTest {

    private static JsonNode cases() throws Exception {
        try (InputStream in = TimeSpentTest.class.getResourceAsStream("/time-spent-cases.json")) {
            return JsonMapper.builder().build().readTree(in);
        }
    }

    @TestFactory
    Stream<DynamicTest> parses() throws Exception {
        return cases().get("parse").valueStream().map(c -> DynamicTest.dynamicTest(
                "'" + c.get("input").asString() + "' at " + c.get("hoursPerDay").asInt() + "h/day", () -> {
                    TimeSpent.Parsed parsed = TimeSpent.parse(c.get("input").asString(), c.get("hoursPerDay").asInt());
                    if (c.has("minutes")) {
                        assertThat(parsed.error()).isNull();
                        assertThat(parsed.minutes()).isEqualTo(c.get("minutes").asInt());
                    } else {
                        assertThat(parsed.minutes()).isNull();
                        assertThat(parsed.error()).isEqualTo(c.get("error").asString());
                        assertThat(parsed.argument()).isEqualTo(c.has("argument") ? c.get("argument").asString() : null);
                    }
                }));
    }

    @TestFactory
    Stream<DynamicTest> formats() throws Exception {
        return cases().get("format").valueStream().map(c -> DynamicTest.dynamicTest(
                c.get("minutes").asInt() + " minutes",
                () -> assertThat(TimeSpent.format(c.get("minutes").asInt())).isEqualTo(c.get("text").asString())));
    }
}
