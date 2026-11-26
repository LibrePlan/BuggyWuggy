/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.timetracking;

import jakarta.validation.Valid;
import org.buggywuggy.timetracking.TimeTrackingSettings.TimeTrackingSettingsResponse;
import org.buggywuggy.timetracking.TimeTrackingSettings.UpdateTimeTrackingRequest;
import org.buggywuggy.common.ApiNullable;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The settings of time tracking (administrators), and parsing of time input for scripts. */
@RestController
public class TimeTrackingController {

    /** The minutes of the input, or the message of what is wrong with it. */
    public record ParseResponse(@ApiNullable Integer minutes, @ApiNullable String formatted,
            @ApiNullable String error, @ApiNullable String message) {
    }

    private final TimeTrackingSettings settings;
    private final MessageSource messages;

    public TimeTrackingController(TimeTrackingSettings settings, MessageSource messages) {
        this.settings = settings;
        this.messages = messages;
    }

    @GetMapping("/api/v1/admin/time-tracking")
    public TimeTrackingSettingsResponse get() {
        return settings.get();
    }

    @PutMapping("/api/v1/admin/time-tracking")
    public TimeTrackingSettingsResponse update(@Valid @RequestBody UpdateTimeTrackingRequest request) {
        return settings.update(request);
    }

    /** Reads time input such as {@code 1d 2h} with the configured hours per day. */
    @GetMapping("/api/v1/time/parse")
    public ParseResponse parse(@RequestParam String value) {
        TimeSpent.Parsed parsed = TimeSpent.parse(value, settings.hoursPerDay());
        if (parsed.valid()) {
            return new ParseResponse(parsed.minutes(), TimeSpent.format(parsed.minutes()), null, null);
        }
        String message = messages.getMessage(parsed.error(),
                parsed.argument() == null ? new Object[0] : new Object[] {parsed.argument()},
                LocaleContextHolder.getLocale());
        return new ParseResponse(null, null, parsed.error(), message);
    }
}
