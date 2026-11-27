/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.forbidden;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.process.ProcessDtos.DefinitionRequest;
import org.buggywuggy.process.ProcessDtos.DefinitionResponse;
import org.buggywuggy.process.ProcessDtos.DefinitionStep;
import org.buggywuggy.process.ProcessDtos.DefinitionStepRequest;
import org.buggywuggy.process.ProcessFiles.FileProblem;
import org.buggywuggy.process.ProcessFiles.FileStep;
import org.buggywuggy.process.ProcessFiles.Parsed;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessFileProblemResponse;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessImportChanges;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessImportCheckResponse;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessImportRequest;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessStepChange;
import org.buggywuggy.project.ProjectAccess;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Export of a process definition as YAML, and import of such a file as a new definition or
 * over an existing one (docs/plan-process-templates.md, "Export" and "Import"). A check shows
 * every problem and what would change; the import checks again and then uses the normal
 * create and update of {@link ProcessDefinitionService}.
 */
@Service
@Transactional
public class ProcessTemplateService {

    /** A file resolved in a project: the request for the definition, with what was resolved how. */
    private record Resolved(Parsed parsed, List<ProcessFileProblemResponse> problems, DefinitionRequest request,
            List<String> chosenAtStart, List<String> testsLeftOut) {
    }

    private final ProjectService projects;
    private final ProcessDefinitionService definitions;
    private final NamedParameterJdbcTemplate jdbc;
    private final MessageSource messages;

    public ProcessTemplateService(ProjectService projects, ProcessDefinitionService definitions,
            NamedParameterJdbcTemplate jdbc, MessageSource messages) {
        this.projects = projects;
        this.definitions = definitions;
        this.jdbc = jdbc;
        this.messages = messages;
    }

    /** The definition as YAML; for those who may manage the project's processes. */
    @Transactional(readOnly = true)
    public String export(BuggyWuggyPrincipal user, String projectKey, long id) {
        ProjectAccess access = projects.access(user, projectKey).require(ProjectPermission.BROWSE_PROJECT);
        if (!access.has(ProjectPermission.MANAGE_PROCESSES)) {
            throw forbidden("process-definition.permission");
        }
        return ProcessFiles.write(definitions.load(access.projectId(), id));
    }

    /** Checks a file for a new definition ({@code targetId} null) or to replace one; changes nothing. */
    @Transactional(readOnly = true)
    public ProcessImportCheckResponse check(BuggyWuggyPrincipal user, String projectKey, ProcessImportRequest request) {
        ProjectAccess access = definitions.manageable(user, projectKey);
        DefinitionResponse target = request.targetId() == null ? null
                : definitions.load(access.projectId(), request.targetId());
        Resolved r = resolve(access.projectId(), request.yaml(), target, request.missingAsChosenAtStart());
        ProcessFiles.ProcessFile file = r.parsed().file();
        ProcessImportChanges changes = target == null || !r.problems().isEmpty() ? null : changes(target, r.request());
        return new ProcessImportCheckResponse(r.problems().isEmpty(), r.problems(),
                file == null ? null : target == null ? file.name() : target.name(),
                file == null ? 0 : file.steps().size(), changes, target == null ? 0 : target.activeRuns(),
                r.chosenAtStart(), r.testsLeftOut());
    }

    /** A new definition from a file. */
    public DefinitionResponse importNew(BuggyWuggyPrincipal user, String projectKey, ProcessImportRequest request) {
        ProjectAccess access = definitions.manageable(user, projectKey);
        Resolved r = resolve(access.projectId(), request.yaml(), null, request.missingAsChosenAtStart());
        requireValid(r);
        return definitions.create(user, projectKey, r.request());
    }

    /** Replaces definition {@code id} with a file; its name stays. Running processes keep their steps. */
    public DefinitionResponse importReplace(BuggyWuggyPrincipal user, String projectKey, long id,
            ProcessImportRequest request) {
        ProjectAccess access = definitions.manageable(user, projectKey);
        DefinitionResponse target = definitions.load(access.projectId(), id);
        Resolved r = resolve(access.projectId(), request.yaml(), target, request.missingAsChosenAtStart());
        requireValid(r);
        return definitions.update(user, projectKey, id, r.request());
    }

    private static void requireValid(Resolved r) {
        if (!r.problems().isEmpty()) {
            ProcessFileProblemResponse first = r.problems().getFirst();
            throw badRequest("process-import.invalid", r.problems().size(),
                    (first.line() == null ? "" : first.line() + ": ") + first.message());
        }
    }

    /** Parses and resolves the names of users, groups and test cases of {@code projectId}; collects all problems. */
    private Resolved resolve(long projectId, String yaml, DefinitionResponse target, boolean missingAsChosenAtStart) {
        Parsed parsed = ProcessFiles.parse(yaml);
        List<FileProblem> problems = new ArrayList<>(parsed.problems());
        List<String> chosenAtStart = new ArrayList<>();
        List<String> testsLeftOut = new ArrayList<>();
        ProcessFiles.ProcessFile file = parsed.file();
        if (file == null) {
            return new Resolved(parsed, responses(problems), null, chosenAtStart, testsLeftOut);
        }
        String name = target == null ? file.name() : target.name();
        if (target == null) {
            if (name == null || name.isBlank()) {
                problems.add(FileProblem.of(null, "process-file.name-required"));
            } else if (nameTaken(projectId, name.strip())) {
                problems.add(FileProblem.of(null, "process-definition.name-taken", name.strip()));
            }
        }
        Map<String, Integer> position = new HashMap<>();
        for (int i = 0; i < file.steps().size(); i++) {
            position.put(file.steps().get(i).key(), i);
        }
        List<DefinitionStepRequest> steps = new ArrayList<>();
        for (FileStep s : file.steps()) {
            AssigneeKind kind = s.assignee().kind();
            Long userId = null;
            Long groupId = null;
            Long roleId = null;
            if (kind == AssigneeKind.USER || kind == AssigneeKind.GROUP || kind == AssigneeKind.ROLE) {
                Long found = switch (kind) {
                    case USER -> userId(s.assignee().name());
                    case GROUP -> groupId(s.assignee().name());
                    default -> roleId(s.assignee().name());
                };
                if (found != null) {
                    userId = kind == AssigneeKind.USER ? found : null;
                    groupId = kind == AssigneeKind.GROUP ? found : null;
                    roleId = kind == AssigneeKind.ROLE ? found : null;
                } else if (missingAsChosenAtStart) {
                    kind = AssigneeKind.CHOSEN_AT_START;
                    chosenAtStart.add(s.key());
                } else {
                    problems.add(FileProblem.of(s.line(), switch (kind) {
                        case USER -> "process-file.user-unknown";
                        case GROUP -> "process-file.group-unknown";
                        default -> "process-file.role-unknown";
                    }, s.assignee().name()));
                }
            }
            Long testCaseId = null;
            if (s.test() != null) {
                testCaseId = testCaseId(projectId, s.test());
                if (testCaseId == null) {
                    if (missingAsChosenAtStart) {
                        testsLeftOut.add(s.key());
                    } else {
                        problems.add(FileProblem.of(s.line(), "process-file.test-unknown", s.test()));
                    }
                }
            }
            List<Integer> waitsFor = s.after().stream().map(position::get).filter(Objects::nonNull).toList();
            steps.add(new DefinitionStepRequest(s.key(), s.summary(), s.description(), kind, userId, groupId, roleId,
                    s.hidden(), s.durationHours(), testCaseId, waitsFor));
        }
        DefinitionRequest request = new DefinitionRequest(name == null ? "" : name.strip(), file.description(),
                file.autoResolve(), steps);
        if (problems.isEmpty()) {
            // The checks of the edit page: assignable users and groups, a start, no loops.
            try {
                definitions.validate(projectId, steps);
            } catch (ApiException e) {
                Object[] args = e.args();
                Integer line = args.length > 0 && args[0] instanceof Integer n && n >= 1 && n <= file.steps().size()
                        ? file.steps().get(n - 1).line() : null;
                problems.add(new FileProblem(line, e.messageKey(), List.of(args)));
            }
        }
        return new Resolved(parsed, responses(problems), request, chosenAtStart, testsLeftOut);
    }

    /** The steps added, removed and changed, matched by key. */
    static ProcessImportChanges changes(DefinitionResponse target, DefinitionRequest request) {
        Map<String, DefinitionStep> before = new HashMap<>();
        List<String> beforeKeys = new ArrayList<>();
        for (DefinitionStep s : target.steps()) {
            before.put(s.key(), s);
            beforeKeys.add(s.key());
        }
        List<String> afterKeys = request.steps().stream().map(DefinitionStepRequest::key).toList();
        List<String> added = afterKeys.stream().filter(k -> !before.containsKey(k)).toList();
        List<String> removed = beforeKeys.stream().filter(k -> !afterKeys.contains(k)).toList();
        List<String> commonBefore = beforeKeys.stream().filter(afterKeys::contains).toList();
        List<String> commonAfter = afterKeys.stream().filter(before::containsKey).toList();
        List<ProcessStepChange> changed = new ArrayList<>();
        for (DefinitionStepRequest s : request.steps()) {
            DefinitionStep old = before.get(s.key());
            if (old == null) {
                continue;
            }
            List<String> fields = new ArrayList<>();
            if (!old.summary().equals(s.summary())) {
                fields.add("summary");
            }
            if (!Objects.equals(old.description(), ProcessDefinitionService.blankToNull(s.description()))) {
                fields.add("description");
            }
            Long oldUser = old.user() == null ? null : old.user().id();
            Long oldGroup = old.group() == null ? null : old.group().id();
            Long oldRole = old.role() == null ? null : old.role().id();
            if (old.assigneeKind() != s.assigneeKind()
                    || (s.assigneeKind() == AssigneeKind.USER && !Objects.equals(oldUser, s.userId()))
                    || (s.assigneeKind() == AssigneeKind.GROUP && !Objects.equals(oldGroup, s.groupId()))
                    || (s.assigneeKind() == AssigneeKind.ROLE && !Objects.equals(oldRole, s.roleId()))) {
                fields.add("assignee");
            }
            if (old.hidden() != Boolean.TRUE.equals(s.hidden())) {
                fields.add("hidden");
            }
            if (!Objects.equals(old.durationHours(), s.durationHours())) {
                fields.add("duration");
            }
            if (!Objects.equals(old.testCase() == null ? null : old.testCase().id(), s.testCaseId())) {
                fields.add("test");
            }
            Set<String> oldAfter = new LinkedHashSet<>(old.waitsFor().stream().map(i -> target.steps().get(i).key())
                    .toList());
            Set<String> newAfter = new LinkedHashSet<>(s.waitsFor().stream().map(i -> request.steps().get(i).key())
                    .toList());
            if (!oldAfter.equals(newAfter)) {
                fields.add("after");
            }
            if (commonBefore.indexOf(s.key()) != commonAfter.indexOf(s.key())) {
                fields.add("position");
            }
            if (!fields.isEmpty()) {
                changed.add(new ProcessStepChange(s.key(), s.summary(), fields));
            }
        }
        List<String> definitionFields = new ArrayList<>();
        if (!Objects.equals(target.description(), ProcessDefinitionService.blankToNull(request.description()))) {
            definitionFields.add("description");
        }
        if (target.autoResolve() != Boolean.TRUE.equals(request.autoResolve())) {
            definitionFields.add("autoResolve");
        }
        return new ProcessImportChanges(added, removed, changed, definitionFields);
    }

    private List<ProcessFileProblemResponse> responses(List<FileProblem> problems) {
        return problems.stream().map(p -> new ProcessFileProblemResponse(p.line(), p.code(),
                messages.getMessage(p.code(), p.args().toArray(), p.code(), LocaleContextHolder.getLocale()))).toList();
    }

    private Long userId(String username) {
        return jdbc.query("select id from user_account where lower(username) = lower(:name)",
                new MapSqlParameterSource("name", username), rs -> rs.next() ? rs.getLong(1) : null);
    }

    private Long groupId(String name) {
        return jdbc.query("select id from user_group where lower(name) = lower(:name)",
                new MapSqlParameterSource("name", name), rs -> rs.next() ? rs.getLong(1) : null);
    }

    private Long roleId(String name) {
        return jdbc.query("select id from project_role where lower(name) = lower(:name)",
                new MapSqlParameterSource("name", name), rs -> rs.next() ? rs.getLong(1) : null);
    }

    private Long testCaseId(long projectId, String name) {
        return jdbc.query("""
                select id from test_case where project_id = :project and lower(name) = lower(:name) and not archived""",
                new MapSqlParameterSource("project", projectId).addValue("name", name),
                rs -> rs.next() ? rs.getLong(1) : null);
    }

    private boolean nameTaken(long projectId, String name) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from process_definition where project_id = :project and lower(name) = lower(:name))""",
                new MapSqlParameterSource("project", projectId).addValue("name", name), Boolean.class));
    }
}
