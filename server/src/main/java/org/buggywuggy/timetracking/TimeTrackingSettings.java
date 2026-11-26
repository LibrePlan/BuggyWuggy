/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import static org.buggywuggy.common.ApiException.badRequest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The system-wide settings of time tracking, in {@code application_setting}: the currency
 * (display only; amounts are never converted) and the hours per day, which only decide how
 * input such as {@code 4d} is read.
 */
@Service
@Transactional
public class TimeTrackingSettings {

    static final String CURRENCY = "time-tracking.currency";
    static final String HOURS_PER_DAY = "time-tracking.hours-per-day";
    public static final String DEFAULT_CURRENCY = "EUR";
    public static final int DEFAULT_HOURS_PER_DAY = 8;

    public record TimeTrackingSettingsResponse(String currency, int hoursPerDay) {
    }

    public record UpdateTimeTrackingRequest(@NotBlank String currency, @NotNull Integer hoursPerDay) {
    }

    private final NamedParameterJdbcTemplate jdbc;

    public TimeTrackingSettings(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public TimeTrackingSettingsResponse get() {
        Map<String, String> values = Map.copyOf(jdbc.query(
                "select key, value #>> '{}' as value from application_setting where key in (:keys)",
                Map.of("keys", List.of(CURRENCY, HOURS_PER_DAY)),
                rs -> {
                    var map = new java.util.HashMap<String, String>();
                    while (rs.next()) {
                        map.put(rs.getString("key"), rs.getString("value"));
                    }
                    return map;
                }));
        String currency = values.getOrDefault(CURRENCY, DEFAULT_CURRENCY);
        int hours = values.containsKey(HOURS_PER_DAY) ? Integer.parseInt(values.get(HOURS_PER_DAY))
                : DEFAULT_HOURS_PER_DAY;
        return new TimeTrackingSettingsResponse(currency, hours);
    }

    public int hoursPerDay() {
        return get().hoursPerDay();
    }

    public TimeTrackingSettingsResponse update(UpdateTimeTrackingRequest request) {
        String currency = request.currency().strip().toUpperCase(Locale.ROOT);
        try {
            Currency.getInstance(currency);
        } catch (IllegalArgumentException e) {
            throw badRequest("time-tracking.unknown-currency", currency);
        }
        int hours = request.hoursPerDay();
        if (hours < 1 || hours > 24) {
            throw badRequest("time-tracking.hours-per-day-range");
        }
        save(CURRENCY, "\"" + currency + "\"");
        save(HOURS_PER_DAY, Integer.toString(hours));
        return get();
    }

    private void save(String key, String json) {
        jdbc.update("""
                insert into application_setting (key, value) values (:key, cast(:value as jsonb))
                on conflict (key) do update set value = excluded.value""",
                Map.of("key", key, "value", json));
    }
}
