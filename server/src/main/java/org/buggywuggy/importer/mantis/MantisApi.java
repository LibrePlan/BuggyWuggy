/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer.mantis;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * The JSON of the MantisBT REST API (2.x, {@code /api/rest}), as far as the import reads it.
 * Unknown fields are ignored; fields a MantisBT does not send stay null.
 */
final class MantisApi {

    private MantisApi() {
    }

    /** An enumeration value (status, priority, severity, resolution, view state, …). */
    record Value(Long id, String name, String label) {
    }

    /** {@code name} is the login. {@code email} only for those who may see it. */
    record Person(Long id, String name, String realName, String email) {
    }

    record Me(Long id, String name, String realName, String email) {
    }

    record Version(Long id, String name, String description, Boolean released, Boolean obsolete,
            String timestamp) {
    }

    record Category(Long id, String name) {
    }

    record Project(Long id, String name, String description, Boolean enabled, Value viewState,
            List<Version> versions, List<Category> categories,
            @JsonProperty("subProjects") List<Project> subProjects) {
    }

    record Projects(List<Project> projects) {
    }

    record NamedRef(Long id, String name) {
    }

    record Tag(Long id, String name) {
    }

    record CustomField(NamedRef field, String value) {
    }

    /** {@code filename} in the API; {@code content} only when one file is read. */
    record File(Long id, Person reporter, String createdAt, Long size, String contentType, String filename,
            String content) {
    }

    record Files(List<File> files) {
    }

    /**
     * {@code type}: {@code note} or {@code timelog}; {@code timeTracking}: {@code {"duration":
     * "hh:mm"}} in most versions, minutes in some.
     */
    record Note(Long id, Person reporter, String text, Value viewState, List<File> attachments, String type,
            JsonNode timeTracking, String createdAt, String updatedAt) {
    }

    record IssueRef(Long id, String summary, NamedRef project) {
    }

    /** {@code type.name}: duplicate-of, has-duplicate, related-to, parent-of, child-of. */
    record Relationship(Long id, IssueRef issue, Value type) {
    }

    /**
     * An entry of the history. {@code field.name} for a changed field, with old and new value as
     * text or as an object with a name; {@code type.name} for other entries (issue-new,
     * note-added, …).
     */
    record HistoryEntry(String createdAt, Person user, NamedRef field, Value type, JsonNode oldValue,
            JsonNode newValue, String message, String change) {
    }

    record Issue(Long id, String summary, String description, String stepsToReproduce,
            String additionalInformation, NamedRef project, NamedRef category, Person reporter, Person handler,
            Value status, Value resolution, Value viewState, Value priority, Value severity,
            Value reproducibility, NamedRef version, NamedRef targetVersion, NamedRef fixedInVersion,
            String platform, String os, String osBuild, String build, String createdAt, String updatedAt,
            String dueDate, List<CustomField> customFields, List<Tag> tags, List<File> attachments,
            List<Note> notes, List<Relationship> relationships, List<HistoryEntry> history) {
    }

    record Issues(List<Issue> issues) {
    }
}
