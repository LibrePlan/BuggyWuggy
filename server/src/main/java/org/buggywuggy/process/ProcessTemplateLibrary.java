/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;
import static org.buggywuggy.common.ApiException.forbidden;
import static org.buggywuggy.common.ApiException.notFound;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.buggywuggy.language.LanguageService;
import org.buggywuggy.process.ProcessFiles.Parsed;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessTemplateContentResponse;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessTemplateRequest;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessTemplateResponse;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessTemplateSource;
import org.buggywuggy.project.ProjectPermission;
import org.buggywuggy.project.ProjectPermissionService;
import org.buggywuggy.security.Authorities;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * The library of process templates (docs/plan-process-templates.md, "The library"): templates
 * shipped in the jar ({@code process-templates/<language>/<id>.process.yaml}, read once at
 * start, never copied into the database) and the installation's own templates
 * ({@code process_template}). Shipped templates are shown in the language of the user.
 */
@Service
@Transactional
public class ProcessTemplateLibrary {

    private static final Logger log = LoggerFactory.getLogger(ProcessTemplateLibrary.class);
    static final String LOCATION = "classpath*:process-templates/*/*.process.yaml";
    static final String HIDDEN_SETTING = "process-templates.hidden";
    private static final String SUFFIX = ".process.yaml";

    /** A shipped template in one language. */
    record Shipped(String id, String language, String yaml, ProcessFiles.ProcessFile file) {
    }

    /** Shipped templates: id → language → template. */
    private final Map<String, Map<String, Shipped>> shipped;
    private final NamedParameterJdbcTemplate jdbc;
    private final ProjectPermissionService permissions;
    private final LanguageService languages;
    private final ProcessTemplateService files;
    private final JsonMapper json;
    private final Clock clock;
    private final org.springframework.context.MessageSource messages;

    public ProcessTemplateLibrary(NamedParameterJdbcTemplate jdbc, ProjectPermissionService permissions,
            LanguageService languages, ProcessTemplateService files, JsonMapper json, Clock clock,
            org.springframework.context.MessageSource messages) throws IOException {
        this.messages = messages;
        this.jdbc = jdbc;
        this.permissions = permissions;
        this.languages = languages;
        this.files = files;
        this.json = json;
        this.clock = clock;
        this.shipped = loadShipped();
    }

    static Map<String, Map<String, Shipped>> loadShipped() throws IOException {
        Map<String, Map<String, Shipped>> result = new TreeMap<>();
        for (Resource r : new PathMatchingResourcePatternResolver().getResources(LOCATION)) {
            String path = r.getURL().getPath();
            String[] parts = path.split("/");
            String language = parts[parts.length - 2];
            String id = parts[parts.length - 1].substring(0, parts[parts.length - 1].length() - SUFFIX.length());
            String yaml;
            try (InputStream in = r.getInputStream()) {
                yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            Parsed parsed = ProcessFiles.parse(yaml);
            if (!parsed.valid() || parsed.file().name() == null) {
                log.error("Shipped process template {}/{} is not valid and is left out: {}", language, id,
                        parsed.problems());
                continue;
            }
            result.computeIfAbsent(id, k -> new TreeMap<>()).put(language, new Shipped(id, language, yaml,
                    parsed.file()));
        }
        return result;
    }

    /** All shipped templates, for tests. */
    Map<String, Map<String, Shipped>> shipped() {
        return shipped;
    }

    // --- reading -------------------------------------------------------------------------

    /**
     * Shipped templates in the user's language (hidden ones only for administrators) and all
     * own templates. For administrators and for users who may manage processes in a project.
     */
    @Transactional(readOnly = true)
    public List<ProcessTemplateResponse> list(BuggyWuggyPrincipal user, String language) {
        boolean admin = requireReader(user);
        String lang = language == null || language.isBlank() ? languageOf(user) : language;
        Set<String> hidden = hidden();
        List<ProcessTemplateResponse> result = new ArrayList<>();
        for (Map.Entry<String, Map<String, Shipped>> e : shipped.entrySet()) {
            boolean isHidden = hidden.contains(e.getKey());
            if (isHidden && !admin) {
                continue;
            }
            Shipped s = pick(e.getValue(), lang);
            result.add(new ProcessTemplateResponse(ProcessTemplateSource.SHIPPED, s.id(), s.file().name(), s.language(),
                    s.file().description(), summaries(s.file()), isHidden, null, null));
        }
        result.sort(Comparator.comparing(t -> t.name().toLowerCase(Locale.ROOT)));
        List<ProcessTemplateResponse> own = jdbc.query("""
                select t.*, u.display_name from process_template t left join user_account u on u.id = t.updated_by
                order by lower(t.name), t.language""", (rs, n) -> {
            ProcessFiles.ProcessFile file = ProcessFiles.parse(rs.getString("content")).file();
            return new ProcessTemplateResponse(ProcessTemplateSource.OWN, String.valueOf(rs.getLong("id")), rs.getString("name"),
                    rs.getString("language"), rs.getString("description"),
                    file == null ? List.of() : summaries(file), false,
                    rs.getTimestamp("updated_at").toInstant(), rs.getString("display_name"));
        });
        result.addAll(own);
        return result;
    }

    @Transactional(readOnly = true)
    public ProcessTemplateContentResponse content(BuggyWuggyPrincipal user, ProcessTemplateSource source, String id,
            String language) {
        boolean admin = requireReader(user);
        if (source == ProcessTemplateSource.SHIPPED) {
            Map<String, Shipped> versions = shipped.get(id);
            if (versions == null || (!admin && hidden().contains(id))) {
                throw notFound("process-template.not-found", id);
            }
            Shipped s = pick(versions, language == null || language.isBlank() ? languageOf(user) : language);
            return new ProcessTemplateContentResponse(s.file().name(), s.language(), s.yaml());
        }
        ProcessTemplateContentResponse own = jdbc.query("select name, language, content from process_template where id = :id",
                new MapSqlParameterSource("id", ownId(id)),
                rs -> rs.next() ? new ProcessTemplateContentResponse(rs.getString(1), rs.getString(2), rs.getString(3)) : null);
        if (own == null) {
            throw notFound("process-template.not-found", id);
        }
        return own;
    }

    /** The version in {@code language}, its base language, the default language, English, or any. */
    private Shipped pick(Map<String, Shipped> versions, String language) {
        String lang = language == null ? "" : language.toLowerCase(Locale.ROOT);
        String base = lang.contains("-") ? lang.substring(0, lang.indexOf('-')) : lang;
        for (String candidate : new String[] {lang, base, languages.defaultCode(), LanguageService.FALLBACK}) {
            if (versions.containsKey(candidate)) {
                return versions.get(candidate);
            }
        }
        return versions.values().iterator().next();
    }

    /** The language of the user: the profile, otherwise the browser's, otherwise the installation's. */
    private String languageOf(BuggyWuggyPrincipal user) {
        String profile = jdbc.query("select locale from user_account where id = :id",
                new MapSqlParameterSource("id", user.id()), rs -> rs.next() ? rs.getString(1) : null);
        if (profile != null && !profile.isBlank()) {
            return profile.strip().toLowerCase(Locale.ROOT).replace('_', '-');
        }
        Locale request = LocaleContextHolder.getLocale();
        return request == null || request.getLanguage().isEmpty() ? languages.defaultCode() : request.getLanguage();
    }

    private static List<String> summaries(ProcessFiles.ProcessFile file) {
        return file.steps().stream().map(ProcessFiles.FileStep::summary).toList();
    }

    /** Administrators, and users who may manage processes in a project; returns whether an administrator. */
    private boolean requireReader(BuggyWuggyPrincipal user) {
        boolean admin = user.isSystemAdmin() || user.hasAuthority(Authorities.ADMINISTER);
        if (!admin && permissions.projectsWith(user, ProjectPermission.MANAGE_PROCESSES).isEmpty()) {
            throw forbidden("process-template.permission");
        }
        return admin;
    }

    // --- own templates (administrators: /api/v1/admin/**) -------------------------------

    public ProcessTemplateResponse create(BuggyWuggyPrincipal user, ProcessTemplateRequest request) {
        ProcessFiles.ProcessFile file = validFile(request.yaml());
        requireFreeName(file.name().strip(), request.language(), null);
        long id = jdbc.queryForObject("""
                insert into process_template (name, language, description, content, created_by, created_at,
                                              updated_by, updated_at)
                values (:name, :language, :description, :content, :user, :now, :user, :now) returning id""",
                params(file, request, user), Long.class);
        return own(id);
    }

    public ProcessTemplateResponse update(BuggyWuggyPrincipal user, String id, ProcessTemplateRequest request) {
        long ownId = ownId(id);
        own(ownId);
        ProcessFiles.ProcessFile file = validFile(request.yaml());
        requireFreeName(file.name().strip(), request.language(), ownId);
        jdbc.update("""
                update process_template set name = :name, language = :language, description = :description,
                       content = :content, updated_by = :user, updated_at = :now
                where id = :id""", params(file, request, user).addValue("id", ownId));
        return own(ownId);
    }

    public void delete(String id) {
        long ownId = ownId(id);
        own(ownId);
        jdbc.update("delete from process_template where id = :id", new MapSqlParameterSource("id", ownId));
    }

    /** "Save as template": the export of a definition, stored as own template. */
    public ProcessTemplateResponse saveDefinition(BuggyWuggyPrincipal user, String projectKey, long definitionId,
            String language) {
        String yaml = files.export(user, projectKey, definitionId);
        return create(user, new ProcessTemplateRequest(yaml, language));
    }

    /** Hides or shows a shipped template. */
    public void setHidden(String id, boolean hide) {
        if (!shipped.containsKey(id)) {
            throw notFound("process-template.not-found", id);
        }
        Set<String> hidden = new LinkedHashSet<>(hidden());
        if (hide ? hidden.add(id) : hidden.remove(id)) {
            jdbc.update("""
                    insert into application_setting (key, value) values (:key, cast(:value as jsonb))
                    on conflict (key) do update set value = excluded.value""",
                    new MapSqlParameterSource("key", HIDDEN_SETTING)
                            .addValue("value", json.writeValueAsString(List.copyOf(hidden))));
        }
    }

    private Set<String> hidden() {
        String value = jdbc.query("select value::text from application_setting where key = :key",
                new MapSqlParameterSource("key", HIDDEN_SETTING), rs -> rs.next() ? rs.getString(1) : null);
        if (value == null) {
            return Set.of();
        }
        return new LinkedHashSet<>(List.of(json.readValue(value, String[].class)));
    }

    private ProcessFiles.ProcessFile validFile(String yaml) {
        Parsed parsed = ProcessFiles.parse(yaml);
        if (!parsed.valid()) {
            ProcessFiles.FileProblem first = parsed.problems().getFirst();
            throw badRequest("process-template.invalid", first.line() == null ? "-" : first.line(),
                    messages.getMessage(first.code(), first.args().toArray(), first.code(),
                            LocaleContextHolder.getLocale()));
        }
        if (parsed.file().name() == null || parsed.file().name().isBlank()) {
            throw badRequest("process-file.name-required");
        }
        return parsed.file();
    }

    private void requireFreeName(String name, String language, Long except) {
        Boolean taken = jdbc.queryForObject("""
                select exists (select 1 from process_template where lower(name) = lower(:name) and language = :language
                               and (cast(:except as bigint) is null or id <> :except))""",
                new MapSqlParameterSource("name", name).addValue("language", language).addValue("except", except),
                Boolean.class);
        if (Boolean.TRUE.equals(taken)) {
            throw conflict("process-template.name-taken", name, language);
        }
    }

    private MapSqlParameterSource params(ProcessFiles.ProcessFile file, ProcessTemplateRequest request,
            BuggyWuggyPrincipal user) {
        return new MapSqlParameterSource("name", file.name().strip())
                .addValue("language", request.language())
                .addValue("description", ProcessDefinitionService.blankToNull(file.description()))
                .addValue("content", request.yaml())
                .addValue("user", user.id())
                .addValue("now", Timestamp.from(clock.instant()));
    }

    private ProcessTemplateResponse own(long id) {
        return jdbc.query("""
                select t.*, u.display_name from process_template t left join user_account u on u.id = t.updated_by
                where t.id = :id""", new MapSqlParameterSource("id", id), (rs, n) -> {
            ProcessFiles.ProcessFile file = ProcessFiles.parse(rs.getString("content")).file();
            return new ProcessTemplateResponse(ProcessTemplateSource.OWN, String.valueOf(id), rs.getString("name"),
                    rs.getString("language"), rs.getString("description"),
                    file == null ? List.of() : summaries(file), false, rs.getTimestamp("updated_at").toInstant(),
                    rs.getString("display_name"));
        }).stream().findFirst().orElseThrow(() -> notFound("process-template.not-found", String.valueOf(id)));
    }

    private static long ownId(String id) {
        try {
            return Long.parseLong(id);
        } catch (NumberFormatException e) {
            throw notFound("process-template.not-found", id);
        }
    }
}
