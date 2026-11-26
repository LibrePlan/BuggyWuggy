/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.issue;

import static org.buggywuggy.common.ApiException.notFound;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import org.buggywuggy.issue.IssueDtos.ResolutionResponse;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administration → Resolutions: whether a resolution counts as done for a process step
 * ({@code successful}) or as a rejection (docs/plan-processes.md, "Done, rejected, escalated").
 * Only global administrators (/api/v1/admin/**).
 */
@RestController
@RequestMapping("/api/v1/admin/resolutions")
@Transactional
public class AdminResolutionController {

    public record ResolutionSettingsRequest(@NotNull Boolean successful) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final ResolutionRepository resolutions;

    public AdminResolutionController(NamedParameterJdbcTemplate jdbc, ResolutionRepository resolutions) {
        this.jdbc = jdbc;
        this.resolutions = resolutions;
    }

    @PutMapping("/{id}")
    public List<ResolutionResponse> update(@PathVariable long id, @Valid @RequestBody ResolutionSettingsRequest request) {
        int updated = jdbc.update("update resolution set successful = :successful where id = :id",
                Map.of("id", id, "successful", request.successful()));
        if (updated == 0) {
            throw notFound("resolution.not-found", id);
        }
        return resolutions.findAllOrdered().stream().map(ResolutionResponse::of).toList();
    }
}
