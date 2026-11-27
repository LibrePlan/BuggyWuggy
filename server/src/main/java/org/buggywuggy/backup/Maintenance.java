/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.backup;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import org.buggywuggy.common.ApiNullable;
import org.springframework.boot.task.ThreadPoolTaskSchedulerCustomizer;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Maintenance mode while a backup is restored (docs/plan-backup-restore.md): every API request
 * but the progress gets 503, and the background jobs skip their runs. The state is in memory:
 * a restart ends it (a restore that was running is then rolled back by the database).
 */
@Component
public class Maintenance {

    public enum Phase {
        STAGING, LOADING, MIGRATING, ATTACHMENTS, SWAPPING, DONE, FAILED
    }

    /** The progress of the last restore since the start; {@code phase} null when there was none. */
    public record MaintenanceResponse(boolean restoring, @ApiNullable Phase phase, int current, int total,
            @ApiNullable String item, @ApiNullable Instant finishedAt, @ApiNullable String error) {
    }

    private volatile MaintenanceResponse state = new MaintenanceResponse(false, null, 0, 0, null, null, null);

    public boolean restoring() {
        return state.restoring();
    }

    public MaintenanceResponse state() {
        return state;
    }

    /** Starts maintenance mode; false when a restore is running already. */
    synchronized boolean begin() {
        if (state.restoring()) {
            return false;
        }
        state = new MaintenanceResponse(true, Phase.STAGING, 0, 0, null, null, null);
        return true;
    }

    void progress(Phase phase, int current, int total, String item) {
        state = new MaintenanceResponse(true, phase, current, total, item, null, null);
    }

    void done(Instant at) {
        state = new MaintenanceResponse(false, Phase.DONE, 0, 0, null, at, null);
    }

    void failed(Instant at, String error) {
        state = new MaintenanceResponse(false, Phase.FAILED, 0, 0, null, at, error);
    }

    /** Answers API requests with 503 during a restore; the web UI's files and the progress stay available. */
    @Component
    @Order(Ordered.HIGHEST_PRECEDENCE + 10)
    static class MaintenanceFilter extends OncePerRequestFilter {

        private final Maintenance maintenance;
        private final MessageSource messages;

        MaintenanceFilter(Maintenance maintenance, MessageSource messages) {
            this.maintenance = maintenance;
            this.messages = messages;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            boolean blocked = maintenance.restoring()
                    && (path.startsWith("/api/") || path.equals("/login") || path.equals("/logout"))
                    && !path.equals("/api/v1/maintenance") && !path.equals("/api/v1/version");
            if (!blocked) {
                chain.doFilter(request, response);
                return;
            }
            Locale locale = request.getLocale();
            String detail = messages.getMessage("maintenance.restoring", null, "BuggyWuggy is restoring a backup.",
                    locale);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setHeader("Retry-After", "10");
            response.setContentType("application/problem+json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"status\":503,\"code\":\"maintenance.restoring\",\"title\":\"Service Unavailable\","
                    + "\"detail\":\"" + detail.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}");
        }
    }

    /** Background jobs skip their runs during a restore: they would write into data that is being replaced. */
    @Configuration
    static class PauseScheduledJobs {

        @Bean
        ThreadPoolTaskSchedulerCustomizer pauseDuringRestore(Maintenance maintenance) {
            return scheduler -> scheduler.setTaskDecorator(task -> () -> {
                if (!maintenance.restoring()) {
                    task.run();
                }
            });
        }
    }
}
