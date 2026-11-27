/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.buggywuggy.common.ApiNullable;

/** Requests and responses of process files and templates (docs/plan-process-templates.md). */
public final class ProcessTemplateDtos {

    /** A little more than the 1 MB of YAML, which is checked on its own with a clear message. */
    static final int MAX_REQUEST_YAML = 2_000_000;

    private ProcessTemplateDtos() {
    }

    /** A problem in a process file: {@code line} in the file when known; {@code code} the message key. */
    public record ProcessFileProblemResponse(@ApiNullable Integer line, String code, String message) {
    }

    /** The fields of one step that an import changes. */
    public record ProcessStepChange(String key, String summary, List<String> fields) {
    }

    /**
     * What an import changes in the target definition: steps by key, and the changed fields of
     * the definition itself ({@code description}, {@code autoResolve}).
     */
    public record ProcessImportChanges(List<String> added, List<String> removed, List<ProcessStepChange> changed,
            List<String> definitionFields) {
    }

    /**
     * The result of checking a file. {@code changes}: only when replacing a definition.
     * {@code chosenAtStart}: steps whose user or group does not exist and that become
     * "chosen at start" ({@code missingAsChosenAtStart}); {@code testsLeftOut}: steps whose test
     * case does not exist and is left out.
     */
    public record ProcessImportCheckResponse(boolean valid, List<ProcessFileProblemResponse> problems, @ApiNullable String name,
            int steps, @ApiNullable ProcessImportChanges changes, int activeRuns, List<String> chosenAtStart,
            List<String> testsLeftOut) {
    }

    /** {@code targetId}: the definition to replace; null for a new definition. */
    public record ProcessImportRequest(@NotNull @Size(max = MAX_REQUEST_YAML) String yaml, Long targetId,
            boolean missingAsChosenAtStart) {
    }

    // --- library -------------------------------------------------------------------------

    public enum ProcessTemplateSource {
        SHIPPED, OWN
    }

    /**
     * A template of the library. {@code id}: the file name for shipped templates
     * ({@code new-employee}), the number for own ones. {@code hidden}: a shipped template the
     * installation does not offer (only listed for administrators).
     */
    public record ProcessTemplateResponse(ProcessTemplateSource source, String id, String name, String language,
            @ApiNullable String description, List<String> steps, boolean hidden, @ApiNullable Instant updatedAt,
            @ApiNullable String updatedBy) {
    }

    /** An own template: the YAML, and the language it is written in. */
    public record ProcessTemplateRequest(@NotNull @Size(max = MAX_REQUEST_YAML) String yaml,
            @NotNull @Pattern(regexp = "^[a-z]{2,3}(-[a-z0-9]{2,8})?$") String language) {
    }

    /** "Save as template": the definition of a project, stored in {@code language}. */
    public record SaveAsProcessTemplateRequest(@NotNull String projectKey, long definitionId,
            @NotNull @Pattern(regexp = "^[a-z]{2,3}(-[a-z0-9]{2,8})?$") String language) {
    }

    /** The YAML of a template. */
    public record ProcessTemplateContentResponse(String name, String language, String yaml) {
    }
}
