/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Time spent as people type it: {@code 15h}, {@code 13m}, {@code 4d}, {@code 1d 2h 30m},
 * {@code 2h30m}, {@code 1.5h}, {@code 0,5d}, a bare number (hours) or {@code 0}. Stored as whole
 * minutes, shown in hours and minutes, never in days.
 *
 * <p>The web UI parses with the same rules ({@code web/src/lib/timeSpent.ts}); both are tested
 * against {@code server/src/test/resources/time-spent-cases.json}.
 */
public final class TimeSpent {

    /** 999 hours: the most one comment can book, against typing errors. */
    public static final int MAX_MINUTES = 999 * 60;

    /** The outcome: minutes, or the message key of what is wrong (with its argument, if any). */
    public record Parsed(Integer minutes, String error, String argument) {
        static Parsed ok(int minutes) {
            return new Parsed(minutes, null, null);
        }

        static Parsed error(String key) {
            return new Parsed(null, key, null);
        }

        static Parsed error(String key, String argument) {
            return new Parsed(null, key, argument);
        }

        public boolean valid() {
            return minutes != null;
        }
    }

    private static final Pattern BARE = Pattern.compile("\\d+(\\.\\d+)?");
    /** One part: a number with a unit, or a unit or number on its own (both wrong in a list). */
    private static final Pattern PART = Pattern.compile("\\s*(?:(\\d+(?:\\.\\d+)?)\\s*([\\p{L}]*)|([\\p{L}]+))\\s*");

    private TimeSpent() {
    }

    public static Parsed parse(String text, int hoursPerDay) {
        String input = text == null ? "" : text.strip().replace(',', '.');
        if (input.isEmpty()) {
            return Parsed.error("time.empty");
        }
        if (input.startsWith("-")) {
            return Parsed.error("time.negative");
        }
        if (BARE.matcher(input).matches()) {
            return toMinutes(new BigDecimal(input).multiply(BigDecimal.valueOf(60)));
        }
        BigDecimal minutes = BigDecimal.ZERO;
        Set<String> units = new HashSet<>();
        Matcher part = PART.matcher(input);
        int at = 0;
        while (at < input.length()) {
            if (!part.find(at) || part.start() != at || part.end() == at) {
                return Parsed.error("time.invalid");
            }
            at = part.end();
            if (part.group(3) != null) {
                return Parsed.error("time.no-number", part.group(3));
            }
            String unit = part.group(2).toLowerCase(Locale.ROOT);
            if (unit.isEmpty()) {
                return Parsed.error("time.missing-unit", part.group(1));
            }
            BigDecimal number = new BigDecimal(part.group(1));
            BigDecimal perUnit = switch (unit) {
                case "d" -> BigDecimal.valueOf(hoursPerDay * 60L);
                case "h" -> BigDecimal.valueOf(60);
                case "m" -> BigDecimal.ONE;
                default -> null;
            };
            if (perUnit == null) {
                return Parsed.error("time.unknown-unit", unit);
            }
            if (unit.equals("m") && number.stripTrailingZeros().scale() > 0) {
                return Parsed.error("time.decimal-minutes");
            }
            if (!units.add(unit)) {
                return Parsed.error("time.duplicate-unit", unit);
            }
            minutes = minutes.add(number.multiply(perUnit));
        }
        return toMinutes(minutes);
    }

    private static Parsed toMinutes(BigDecimal minutes) {
        BigDecimal rounded = minutes.setScale(0, RoundingMode.HALF_UP);
        if (rounded.compareTo(BigDecimal.valueOf(MAX_MINUTES)) > 0) {
            return Parsed.error("time.too-large");
        }
        return Parsed.ok(rounded.intValueExact());
    }

    /** {@code 32h}, {@code 1h 30m}, {@code 45m}, {@code 0m}. */
    public static String format(int minutes) {
        int hours = minutes / 60;
        int rest = minutes % 60;
        if (hours == 0) {
            return rest + "m";
        }
        return rest == 0 ? hours + "h" : hours + "h " + rest + "m";
    }
}
