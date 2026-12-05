/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer;

import static org.buggywuggy.common.ApiException.badRequest;
import static org.buggywuggy.common.ApiException.conflict;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.importer.ImportDtos.ConnectionResponse;
import org.buggywuggy.importer.ImportDtos.LabelRule;
import org.buggywuggy.importer.ImportDtos.Options;
import org.buggywuggy.importer.ImportDtos.RepositoryInfo;
import org.buggywuggy.importer.ImportJobs.JobResponse;
import org.buggywuggy.importer.IssueImporter.RelinkSource;
import org.buggywuggy.importer.IssueImporter.Seen;
import org.buggywuggy.importer.MigrationDtos.CreateMigrationRequest;
import org.buggywuggy.importer.MigrationDtos.MigrationMapping;
import org.buggywuggy.importer.MigrationDtos.MigrationLabel;
import org.buggywuggy.importer.MigrationDtos.MigrationUser;
import org.buggywuggy.importer.MigrationDtos.MigrationProject;
import org.buggywuggy.importer.MigrationDtos.MigrationResponse;
import org.buggywuggy.importer.MigrationDtos.MigrationStatus;
import org.buggywuggy.importer.MigrationDtos.MigrationSummary;
import org.buggywuggy.importer.MigrationDtos.MigrationProjectState;
import org.buggywuggy.importer.MigrationDtos.MigrationTotals;
import org.buggywuggy.importer.MigrationDtos.UpdateMigrationMappingRequest;
import org.buggywuggy.importer.MigrationDtos.UpdateMigrationRequest;
import org.buggywuggy.importer.MigrationDtos.UpdateMigrationProjectRequest;
import org.buggywuggy.project.Project;
import org.buggywuggy.project.ProjectDtos.CreateProjectRequest;
import org.buggywuggy.project.ProjectRole;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.security.BuggyWuggyUserDetailsService;
import org.buggywuggy.user.UserDtos.UserRef;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Server migrations (docs/plan-server-import.md): all projects of one source server, imported
 * one at a time with the normal import jobs, in a queue that survives a restart. The token is
 * kept encrypted with the key {@code import} (in memory when there is no key) and removed after
 * 24 hours without use.
 */
@Service
public class ImportMigrations {

    static final Duration TOKEN_LIFETIME = Duration.ofHours(24);
    /** The "project" of the jobs that update references for a whole migration. */
    static final String ALL_PROJECTS = "*";

    private static final String KEY_CONTEXT = "import.migration.token";
    private static final Logger log = LoggerFactory.getLogger(ImportMigrations.class);

    /** The mapping as stored with the migration. */
    record StoredLabel(LabelRule rule, int issues) {
    }

    record StoredUser(String login, String name, Long userId) {
    }

    private record MemoryToken(String token, Instant usedAt) {
    }

    /** A migration as stored, without its token. */
    private record Row(long id, String kind, String url, String baseUrl, String name, String version,
            boolean withToken, boolean tokenStored, Instant tokenUsedAt, boolean createProjects, Long issueTypeId,
            String labels, String users, boolean matchUsernames, MigrationStatus status, String createdBy,
            Instant createdAt, Instant finishedAt, Long relinkJobId) {
    }

    /** A project of a migration as stored. */
    private record ProjectRow(long id, long migrationId, String path, String name, String description, String htmlUrl,
            boolean sourcePrivate, boolean hasIssues, int openIssues, boolean gone, Long targetProjectId,
            String targetKey, String targetName, String newKey, String newName, boolean restricted,
            boolean projectCreated, boolean skipped, Instant queuedAt, Long queuedBy) {
    }

    private final ImportService service;
    private final IssueImporter importer;
    private final ImportJobs jobs;
    private final ImportRunner runner;
    private final ProjectService projects;
    private final BuggyWuggyUserDetailsService principals;
    private final ImportKey key;
    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final JsonMapper json;
    private final Clock clock;
    private final Map<Long, MemoryToken> memory = new ConcurrentHashMap<>();

    public ImportMigrations(ImportService service, IssueImporter importer, ImportJobs jobs, ImportRunner runner,
            ProjectService projects, BuggyWuggyUserDetailsService principals, ImportKey key,
            NamedParameterJdbcTemplate jdbc, TransactionTemplate tx, JsonMapper json, Clock clock) {
        this.service = service;
        this.importer = importer;
        this.jobs = jobs;
        this.runner = runner;
        this.projects = projects;
        this.principals = principals;
        this.key = key;
        this.jdbc = jdbc;
        this.tx = tx;
        this.json = json;
        this.clock = clock;
        runner.onFinished(this::pump);
    }

    // --- migrations ----------------------------------------------------------------------

    public MigrationResponse create(BuggyWuggyPrincipal admin, CreateMigrationRequest request) {
        Connector connector = service.connector(request.kind());
        String token = blankToNull(request.token());
        ConnectionResponse connection = connector.test(request.url(), token);
        List<RepositoryInfo> listed = connector.allRepositories(request.url(), token);
        String baseUrl = connector.baseUrl(request.url());
        String name = blankToNull(request.name()) != null ? request.name().strip() : host(connection.url());
        long id = jdbc.queryForObject("""
                insert into import_migration (kind, url, base_url, name, version, with_token, create_projects,
                                              issue_type_id, created_by, created_at)
                values (:kind, :url, :base, :name, :version, :withToken, :create, :type, :admin, :now) returning id""",
                new MapSqlParameterSource().addValue("kind", connector.kind()).addValue("url", connection.url())
                        .addValue("base", baseUrl).addValue("name", name).addValue("version", connection.version())
                        .addValue("withToken", token != null)
                        .addValue("create", !Boolean.FALSE.equals(request.createProjects()))
                        .addValue("type", defaultIssueType()).addValue("admin", admin.id())
                        .addValue("now", Timestamp.from(clock.instant())), Long.class);
        if (token != null) {
            storeToken(id, token);
        }
        store(id, connector.kind(), listed);
        return get(id);
    }

    public List<MigrationSummary> list() {
        return rows("order by m.created_at desc, m.id desc").stream().map(m -> {
            List<MigrationProject> list = projectsOf(m);
            Instant last = list.stream().map(MigrationProject::lastJob).filter(j -> j != null)
                    .map(j -> j.finishedAt() != null ? j.finishedAt() : j.createdAt()).max(Instant::compareTo)
                    .orElse(null);
            return new MigrationSummary(m.id(), m.kind(), m.name(), m.baseUrl(), m.status(), totals(m, list),
                    m.createdAt(), last);
        }).toList();
    }

    public MigrationResponse get(long id) {
        Row m = row(id);
        List<MigrationProject> list = projectsOf(m);
        Instant expires = tokenExpires(m);
        JobResponse relink = m.relinkJobId() == null ? null : jobs.get(m.relinkJobId(), runner::hasToken).orElse(null);
        int pending = jdbc.queryForObject("""
                select count(*) from import_pending_link l join import_source s on s.id = l.import_source_id
                where s.kind = :kind and lower(s.base_url) = lower(:url)""",
                Map.of("kind", m.kind(), "url", m.baseUrl()), Integer.class);
        return new MigrationResponse(m.id(), m.kind(), m.name(), m.url(), m.baseUrl(), m.version(), m.status(),
                m.withToken(), !m.withToken() || peekToken(m) != null, m.withToken() ? expires : null,
                m.tokenStored(), key.available(), m.createProjects(), m.issueTypeId(), m.matchUsernames(),
                m.createdBy(), m.createdAt(), m.finishedAt(), totals(m, list), list, relink, pending);
    }

    public MigrationResponse update(long id, UpdateMigrationRequest request) {
        Row m = active(id);
        if (request.issueTypeId() != null) {
            Integer level = jdbc.queryForList("select hierarchy_level from issue_type where id = :id",
                    Map.of("id", request.issueTypeId()), Integer.class).stream().findFirst().orElse(null);
            if (level == null || level != 0) {
                throw badRequest("import.issue-type-invalid");
            }
        }
        jdbc.update("""
                update import_migration set name = coalesce(:name, name), create_projects = coalesce(:create, create_projects),
                       issue_type_id = coalesce(:type, issue_type_id), match_usernames = coalesce(:match, match_usernames)
                where id = :id""",
                new MapSqlParameterSource().addValue("id", m.id())
                        .addValue("name", blankToNull(request.name()) == null ? null : request.name().strip())
                        .addValue("create", request.createProjects()).addValue("type", request.issueTypeId())
                        .addValue("match", request.matchUsernames()));
        return get(id);
    }

    /** Lists the projects of the server again: new ones are added, missing ones marked. */
    public MigrationResponse refresh(long id) {
        Row m = active(id);
        Connector connector = service.connector(m.kind());
        store(id, m.kind(), connector.allRepositories(m.url(), requireToken(m)));
        return get(id);
    }

    public MigrationResponse setToken(long id, String token) {
        Row m = active(id);
        ConnectionResponse connection = service.connector(m.kind()).test(m.url(), token);
        jdbc.update("update import_migration set version = :version, with_token = true where id = :id",
                Map.of("id", id, "version", connection.version()));
        storeToken(id, token.strip());
        pump();
        return get(id);
    }

    public MigrationResponse forgetToken(long id) {
        row(id);
        deleteToken(id);
        return get(id);
    }

    /** Read-only from now on; the token is removed and nothing waits any more. */
    public MigrationResponse finish(long id) {
        Row m = active(id);
        requireIdle(m);
        jdbc.update("update import_migration_project set queued_at = null, queued_by = null where migration_id = :id",
                Map.of("id", id));
        jdbc.update("update import_migration set status = 'FINISHED', finished_at = :now where id = :id",
                Map.of("id", id, "now", Timestamp.from(clock.instant())));
        deleteToken(id);
        return get(id);
    }

    /** Deletes the migration, never the projects it imported. */
    public void delete(long id) {
        Row m = row(id);
        requireIdle(m);
        deleteToken(id);
        jdbc.update("delete from import_migration where id = :id", Map.of("id", id));
    }

    // --- projects ------------------------------------------------------------------------

    public MigrationResponse updateProject(long id, long projectId, UpdateMigrationProjectRequest request) {
        Row m = active(id);
        ProjectRow p = project(m, projectId);
        if (p.queuedAt() != null || running(p)) {
            throw conflict("import.migration-project-busy", p.name());
        }
        Long target = request.targetProjectId();
        if (target != null) {
            Boolean archived = jdbc.queryForList("select archived from project where id = :id",
                    Map.of("id", target), Boolean.class).stream().findFirst()
                    .orElseThrow(() -> badRequest("import.project-required"));
            if (archived) {
                throw conflict("project.archived", target);
            }
        }
        String newKey = blankToNull(request.newKey()) == null ? p.newKey()
                : request.newKey().strip().toUpperCase(Locale.ROOT);
        String newName = blankToNull(request.newName()) == null ? p.newName() : request.newName().strip();
        if (target == null && newKey != null && !newKey.matches(Project.KEY_PATTERN)) {
            throw badRequest("validation.project-key.pattern");
        }
        jdbc.update("""
                update import_migration_project set target_project_id = :target,
                       project_created = case when :target is not distinct from target_project_id then project_created
                                              else false end,
                       new_key = :key, new_name = :name, restricted = coalesce(:restricted, restricted),
                       skipped = coalesce(:skipped, skipped)
                where id = :id""",
                new MapSqlParameterSource().addValue("id", p.id()).addValue("target", target)
                        .addValue("key", newKey).addValue("name", newName)
                        .addValue("restricted", request.restricted()).addValue("skipped", request.skipped()));
        return get(id);
    }

    /** Puts projects in the queue, in the order given; each becomes an import job of its own. */
    public MigrationResponse enqueue(BuggyWuggyPrincipal admin, long id, List<Long> projectIds) {
        Row m = active(id);
        if (m.withToken() && peekToken(m) == null) {
            throw conflict("import.migration-token-required");
        }
        List<ProjectRow> chosen = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (long projectId : new java.util.LinkedHashSet<>(projectIds)) {
            ProjectRow p = project(m, projectId);
            if (p.skipped() || p.gone()) {
                throw conflict("import.migration-project-skipped", p.name());
            }
            if (p.queuedAt() != null || running(p)) {
                throw conflict("import.migration-project-busy", p.name());
            }
            if (p.targetProjectId() == null) {
                if (!m.createProjects()) {
                    throw badRequest("import.migration-target-required", p.name());
                }
                checkNewProject(p, keys);
            }
            chosen.add(p);
        }
        Instant now = clock.instant();
        for (int i = 0; i < chosen.size(); i++) {
            jdbc.update("update import_migration_project set queued_at = :at, queued_by = :admin where id = :id",
                    Map.of("id", chosen.get(i).id(), "admin", admin.id(),
                            "at", Timestamp.from(now.plusNanos(1000L * i))));
        }
        pump();
        return get(id);
    }

    public MigrationResponse dequeue(long id, long projectId) {
        Row m = row(id);
        ProjectRow p = project(m, projectId);
        jdbc.update("update import_migration_project set queued_at = null, queued_by = null where id = :id",
                Map.of("id", p.id()));
        return get(id);
    }

    // --- references ----------------------------------------------------------------------

    /** Starts "Update references" over the imported projects of the migration. */
    public MigrationResponse relink(BuggyWuggyPrincipal admin, long id) {
        Row m = active(id);
        String token = requireToken(m);
        if (jobs.anyRunning()) {
            throw conflict("import.running");
        }
        List<ProjectRow> imported = projectRows(m).stream().filter(p -> p.targetProjectId() != null).toList();
        if (imported.isEmpty()) {
            throw conflict("import.migration-nothing-imported");
        }
        Connector connector = service.connector(m.kind());
        long sourceId = jobs.sourceId(m.kind(), m.baseUrl(), ALL_PROJECTS);
        long jobId = jobs.create(sourceId, null, "{}", admin.id(), null);
        jdbc.update("update import_migration set relink_job_id = :job where id = :id", Map.of("id", id, "job", jobId));
        runner.start(jobId, token, context -> {
            List<RelinkSource> sources = new ArrayList<>();
            for (ProjectRow p : imported) {
                String path = connector.path(p.path());
                sources.add(new RelinkSource(connector.open(m.url(), token, path),
                        jobs.sourceId(m.kind(), m.baseUrl(), path)));
            }
            context.info("Updating references in " + sources.size() + " imported projects.");
            importer.relink(context, sources);
        });
        return get(id);
    }

    // --- mapping -------------------------------------------------------------------------

    public MigrationMapping mapping(long id) {
        Row m = row(id);
        Map<String, StoredLabel> labels = labels(m);
        Map<String, StoredUser> users = users(m);
        List<MigrationLabel> labelList = labels.entrySet().stream()
                .map(e -> new MigrationLabel(e.getKey(), e.getValue().issues(), e.getValue().rule()))
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name())).toList();
        List<MigrationUser> userList = users.entrySet().stream()
                .map(e -> new MigrationUser(e.getKey(), e.getValue().login(), e.getValue().name(),
                        e.getValue().userId() == null ? null : userRef(e.getValue().userId())))
                .sorted((a, b) -> a.login().compareToIgnoreCase(b.login())).toList();
        return new MigrationMapping(labelList, userList);
    }

    /** Changes the mapping for the next imports; what was imported stays as it is. */
    public MigrationMapping updateMapping(long id, UpdateMigrationMappingRequest request) {
        active(id);
        tx.executeWithoutResult(status -> {
            Row m = lockedRow(id);
            Map<String, StoredLabel> labels = labels(m);
            Map<String, StoredUser> users = users(m);
            if (request.labels() != null) {
                request.labels().forEach((name, rule) -> {
                    validate(name, rule);
                    StoredLabel old = labels.get(name);
                    labels.put(name, new StoredLabel(rule, old == null ? 0 : old.issues()));
                });
            }
            if (request.users() != null) {
                request.users().forEach((sourceId, userId) -> {
                    StoredUser old = users.get(sourceId);
                    if (old == null) {
                        throw badRequest("import.user-invalid", sourceId);
                    }
                    if (userId != null && userRef(userId) == null) {
                        throw badRequest("import.user-invalid", userId);
                    }
                    users.put(sourceId, new StoredUser(old.login(), old.name(), userId));
                });
            }
            saveMapping(id, labels, users);
        });
        return mapping(id);
    }

    // --- the queue -----------------------------------------------------------------------

    /** Starts the next waiting project when no import runs. */
    @Scheduled(fixedDelayString = "${buggywuggy.import.migration-interval:30s}", initialDelayString = "20s")
    public synchronized void pump() {
        try {
            if (jobs.anyRunning()) {
                return;
            }
            List<ProjectRow> waiting = jdbc.query(PROJECT_SELECT + """
                    join import_migration m on m.id = p.migration_id
                    where p.queued_at is not null and m.status = 'ACTIVE' order by p.queued_at, p.id""",
                    Map.of(), this::projectRow);
            for (ProjectRow p : waiting) {
                Row m = row(p.migrationId());
                String token = m.withToken() ? token(m) : null;
                if (m.withToken() && token == null) {
                    continue; // waits for the token
                }
                start(m, p, token);
                return;
            }
        } catch (RuntimeException e) {
            log.warn("Could not start the next import of a server migration", e);
        }
    }

    private void start(Row m, ProjectRow p, String token) {
        Connector connector = service.connector(m.kind());
        String path = connector.path(p.path());
        Map<String, LabelRule> rules = new HashMap<>();
        labels(m).forEach((name, stored) -> rules.put(name, stored.rule()));
        Map<String, Long> users = new HashMap<>();
        users(m).forEach((sourceId, stored) -> {
            if (stored.userId() != null) {
                users.put(sourceId, stored.userId());
            }
        });
        Long issueType = m.issueTypeId() != null ? m.issueTypeId() : defaultIssueType();
        Options options = new Options(path, issueType, rules, users, m.matchUsernames(), true);
        long adminId = p.queuedBy() != null ? p.queuedBy() : adminOf(m);
        long sourceId = jobs.sourceId(m.kind(), m.baseUrl(), path);
        long jobId = jobs.create(sourceId, p.targetProjectId(), json.writeValueAsString(options), adminId, p.id());
        jdbc.update("update import_migration_project set queued_at = null where id = :id", Map.of("id", p.id()));
        runner.start(jobId, token, context -> {
            long projectId;
            boolean restricted;
            if (p.targetProjectId() != null) {
                projectId = p.targetProjectId();
                restricted = p.projectCreated() && p.restricted();
            } else {
                BuggyWuggyPrincipal admin = principals.loadForSso(adminId);
                projectId = projects.create(admin, new CreateProjectRequest(p.newKey(), p.newName(), null, null, null),
                        p.restricted()).id();
                jdbc.update("""
                        update import_migration_project set target_project_id = :project, project_created = true
                        where id = :id""", Map.of("id", p.id(), "project", projectId));
                restricted = p.restricted();
                context.info("Created the project " + p.newKey() + " (" + p.newName() + ")"
                        + (restricted ? ", only for its own people" : "") + ".");
            }
            jobs.project(context.jobId(), projectId);
            Seen seen = new Seen();
            try {
                Source source = connector.open(m.url(), token, path);
                importer.run(context, source, sourceId, projectId, options, adminId, seen);
            } finally {
                remember(m.id(), seen);
                if (restricted) {
                    int added = givePeopleAccess(projectId);
                    if (added > 0) {
                        context.info(added + " people of the project got the role " + ProjectRole.USERS + ".");
                    }
                }
            }
        });
        touchToken(m);
    }

    /** The people of a project that may log in (reporter, assignee, commenter) get the role Users. */
    private int givePeopleAccess(long projectId) {
        List<Long> people = jdbc.queryForList("""
                select distinct u.id from user_account u
                where u.active and not u.placeholder and u.id in (
                    select i.reporter_id from issue i where i.project_id = :project
                    union select i.assignee_id from issue i where i.project_id = :project
                    union select c.author_id from comment c join issue i on i.id = c.issue_id
                          where i.project_id = :project)""", Map.of("project", projectId), Long.class);
        return projects.addToRole(projectId, ProjectRole.USERS, people);
    }

    /** Adds the labels and people the import met to the mapping of the migration. */
    private void remember(long migrationId, Seen seen) {
        if (seen.labels.isEmpty() && seen.users.isEmpty()) {
            return;
        }
        tx.executeWithoutResult(status -> {
            Row m = lockedRow(migrationId);
            Map<String, StoredLabel> labels = labels(m);
            Map<String, StoredUser> users = users(m);
            seen.labels.forEach((name, rule) -> {
                int use = seen.labelUse.getOrDefault(name, 0);
                StoredLabel old = labels.get(name);
                labels.put(name, old == null ? new StoredLabel(rule, use) : new StoredLabel(old.rule(), old.issues() + use));
            });
            seen.users.forEach((sourceId, user) -> {
                boolean exists = Boolean.TRUE.equals(jdbc.queryForObject(
                        "select exists (select 1 from user_account where id = :id)", Map.of("id", user.userId()),
                        Boolean.class));
                if (exists && !users.containsKey(sourceId)) {
                    users.put(sourceId, new StoredUser(user.login(), user.name(), user.userId()));
                }
            });
            saveMapping(migrationId, labels, users);
        });
    }

    // --- tokens --------------------------------------------------------------------------

    /** Tokens unused for 24 hours are removed. */
    @Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT1M")
    public void forgetUnusedTokens() {
        Instant limit = clock.instant().minus(TOKEN_LIFETIME);
        int removed = jdbc.update("""
                update import_migration set token_encrypted = null, token_used_at = null
                where token_encrypted is not null and token_used_at < :limit""", Map.of("limit", Timestamp.from(limit)));
        memory.entrySet().removeIf(e -> e.getValue().usedAt().isBefore(limit));
        if (removed > 0) {
            log.info("Removed {} token(s) of server migrations unused for 24 hours", removed);
        }
    }

    private void storeToken(long id, String token) {
        Instant now = clock.instant();
        if (key.available()) {
            byte[] sealed = key.encrypt(token.getBytes(StandardCharsets.UTF_8), KEY_CONTEXT);
            jdbc.update("update import_migration set token_encrypted = :token, token_used_at = :now where id = :id",
                    Map.of("id", id, "token", sealed, "now", Timestamp.from(now)));
            memory.remove(id);
        } else {
            memory.put(id, new MemoryToken(token, now));
            jdbc.update("update import_migration set token_encrypted = null, token_used_at = :now where id = :id",
                    Map.of("id", id, "now", Timestamp.from(now)));
        }
    }

    private void deleteToken(long id) {
        memory.remove(id);
        jdbc.update("update import_migration set token_encrypted = null, token_used_at = null where id = :id",
                Map.of("id", id));
    }

    /** The token without counting it as a use; null when there is none (any more). */
    private String peekToken(Row m) {
        Instant limit = clock.instant().minus(TOKEN_LIFETIME);
        MemoryToken mem = memory.get(m.id());
        if (mem != null) {
            return mem.usedAt().isBefore(limit) ? null : mem.token();
        }
        if (!m.tokenStored() || m.tokenUsedAt() == null || m.tokenUsedAt().isBefore(limit)) {
            return null;
        }
        byte[] sealed = jdbc.queryForObject("select token_encrypted from import_migration where id = :id",
                Map.of("id", m.id()), byte[].class);
        try {
            return sealed == null ? null : new String(key.decrypt(sealed, KEY_CONTEXT), StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            log.warn("The stored token of server migration {} cannot be read; it is asked for again", m.id());
            deleteToken(m.id());
            return null;
        }
    }

    /** The token for a use, which keeps it another 24 hours. */
    private String token(Row m) {
        String token = peekToken(m);
        if (token != null) {
            touchToken(m);
        }
        return token;
    }

    private void touchToken(Row m) {
        Instant now = clock.instant();
        memory.computeIfPresent(m.id(), (id, t) -> new MemoryToken(t.token(), now));
        jdbc.update("update import_migration set token_used_at = :now where id = :id and token_used_at is not null",
                Map.of("id", m.id(), "now", Timestamp.from(now)));
    }

    private String requireToken(Row m) {
        if (!m.withToken()) {
            return null;
        }
        String token = token(m);
        if (token == null) {
            throw conflict("import.migration-token-required");
        }
        return token;
    }

    private Instant tokenExpires(Row m) {
        MemoryToken mem = memory.get(m.id());
        Instant used = mem != null ? mem.usedAt() : m.tokenUsedAt();
        return used == null ? null : used.plus(TOKEN_LIFETIME);
    }

    // --- storing the list ----------------------------------------------------------------

    private void store(long id, String kind, List<RepositoryInfo> listed) {
        tx.executeWithoutResult(status -> {
            Row m = lockedRow(id);
            List<ProjectRow> existing = projectRows(m);
            Map<String, ProjectRow> byPath = existing.stream()
                    .collect(Collectors.toMap(p -> p.path().toLowerCase(Locale.ROOT), p -> p, (a, b) -> a));
            Set<String> keys = new HashSet<>(existing.stream().map(ProjectRow::newKey).filter(k -> k != null).toList());
            Set<String> names = new HashSet<>(existing.stream().map(ProjectRow::newName).filter(n -> n != null)
                    .map(n -> n.toLowerCase(Locale.ROOT)).toList());
            Set<String> seen = new HashSet<>();
            Instant now = clock.instant();
            int position = 0;
            for (RepositoryInfo r : listed) {
                String path = r.fullName();
                if (path == null || !seen.add(path.toLowerCase(Locale.ROOT))) {
                    continue;
                }
                String name = displayName(kind, r);
                String description = projectKinds(kind) ? null : blankToNull(r.description());
                ProjectRow old = byPath.get(path.toLowerCase(Locale.ROOT));
                MapSqlParameterSource params = new MapSqlParameterSource().addValue("migration", id)
                        .addValue("path", path).addValue("name", name).addValue("description", description)
                        .addValue("url", r.htmlUrl()).addValue("private", r.isPrivate())
                        .addValue("issues", r.hasIssues()).addValue("open", r.openIssues())
                        .addValue("position", position++).addValue("now", Timestamp.from(now));
                if (old != null) {
                    jdbc.update("""
                            update import_migration_project set name = :name, description = :description,
                                   html_url = :url, source_private = :private, has_issues = :issues,
                                   open_issues = :open, position = :position, listed_at = :now, gone = false
                            where id = :id""", params.addValue("id", old.id()));
                    continue;
                }
                String newKey = uniqueKey(projectKinds(kind) && path.toUpperCase(Locale.ROOT).matches(Project.KEY_PATTERN)
                        ? path.toUpperCase(Locale.ROOT) : suggestKey(name), keys);
                String newName = uniqueName(name, names);
                jdbc.update("""
                        insert into import_migration_project (migration_id, path, name, description, html_url,
                            source_private, has_issues, open_issues, position, listed_at, new_key, new_name, restricted)
                        values (:migration, :path, :name, :description, :url, :private, :issues, :open, :position,
                                :now, :key, :newName, :private)""",
                        params.addValue("key", newKey).addValue("newName", newName));
            }
            for (ProjectRow p : existing) {
                if (!seen.contains(p.path().toLowerCase(Locale.ROOT))) {
                    jdbc.update("update import_migration_project set gone = true where id = :id", Map.of("id", p.id()));
                }
            }
        });
    }

    /** Bugzilla, Jira, Redmine and Trac: the path is a product, key or identifier, the description its name. */
    private static boolean projectKinds(String kind) {
        return List.of("BUGZILLA", "JIRA", "REDMINE", "TRAC").contains(kind);
    }

    /** The name of a new project, as the wizard proposes it. */
    static String displayName(String kind, RepositoryInfo r) {
        if (kind.equals("MANTIS")) {
            return r.fullName();
        }
        if (projectKinds(kind)) {
            return blankToNull(r.description()) != null ? r.description().strip() : r.fullName();
        }
        String[] parts = r.fullName().split("/");
        return parts[parts.length - 1];
    }

    /** As the wizard: the initials of the words, or the first three letters of one word. */
    static String suggestKey(String name) {
        String plain = Normalizer.normalize(name, Normalizer.Form.NFKD).replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT);
        List<String> words = Arrays.stream(plain.split("[^A-Z0-9]+")).filter(w -> !w.isEmpty()).toList();
        int first = 0;
        while (first < words.size() && !Character.isLetter(words.get(first).charAt(0))) {
            first++;
        }
        if (first == words.size()) {
            return "PRJ";
        }
        List<String> rest = words.subList(first, words.size());
        String key = rest.size() == 1 ? rest.getFirst().substring(0, Math.min(3, rest.getFirst().length()))
                : rest.stream().map(w -> Character.isDigit(w.charAt(0)) ? w : w.substring(0, 1))
                        .collect(Collectors.joining());
        if (key.length() > 10) {
            key = key.substring(0, 10);
        }
        if (key.length() < 2) {
            key = rest.getFirst().substring(0, Math.min(3, rest.getFirst().length()));
        }
        return key.matches(Project.KEY_PATTERN) ? key : "PRJ";
    }

    /** Not used by a project nor by another row; a number added when it is. */
    private String uniqueKey(String key, Set<String> taken) {
        String candidate = key;
        for (int i = 2; isKeyTaken(candidate, taken) && i < 10_000; i++) {
            String suffix = String.valueOf(i);
            candidate = key.substring(0, Math.min(key.length(), 10 - suffix.length())) + suffix;
        }
        taken.add(candidate);
        return candidate;
    }

    private boolean isKeyTaken(String key, Set<String> taken) {
        return taken.contains(key) || Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from project where upper(key) = :key)", Map.of("key", key), Boolean.class));
    }

    private String uniqueName(String name, Set<String> taken) {
        String base = name.length() > 240 ? name.substring(0, 240) : name;
        String candidate = base;
        for (int i = 2; isNameTaken(candidate, taken) && i < 10_000; i++) {
            candidate = base + " (" + i + ")";
        }
        taken.add(candidate.toLowerCase(Locale.ROOT));
        return candidate;
    }

    private boolean isNameTaken(String name, Set<String> taken) {
        return taken.contains(name.toLowerCase(Locale.ROOT)) || Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from project where lower(name) = lower(:name))", Map.of("name", name),
                Boolean.class));
    }

    /** Just before queueing: the key and name of a new project are still free. */
    private void checkNewProject(ProjectRow p, Set<String> keys) {
        if (p.newKey() == null || !p.newKey().matches(Project.KEY_PATTERN)) {
            throw badRequest("import.migration-key-invalid", p.name());
        }
        String key = p.newKey().toUpperCase(Locale.ROOT);
        boolean otherRow = Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from import_migration_project
                               where id <> :id and target_project_id is null and queued_at is not null
                                 and upper(new_key) = :key)""", Map.of("id", p.id(), "key", key), Boolean.class));
        if (!keys.add(key) || otherRow || isKeyTaken(key, Set.of())) {
            throw conflict("project.key-taken", key);
        }
        if (p.newName() == null || p.newName().isBlank() || isNameTaken(p.newName(), Set.of())) {
            throw conflict("project.name-taken", p.newName());
        }
    }

    // --- reading -------------------------------------------------------------------------

    private static final String SELECT = """
            select m.*, (m.token_encrypted is not null) as token_stored, u.display_name as created_by_name
            from import_migration m left join user_account u on u.id = m.created_by
            """;

    private static final String PROJECT_SELECT = """
            select p.*, t.key as target_key, t.name as target_name
            from import_migration_project p left join project t on t.id = p.target_project_id
            """;

    private List<Row> rows(String where) {
        return jdbc.query(SELECT + where, Map.of(), this::mapRow);
    }

    private Row row(long id) {
        return jdbc.query(SELECT + " where m.id = :id", Map.of("id", id), this::mapRow).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("import.migration-not-found", id));
    }

    private Row lockedRow(long id) {
        jdbc.queryForList("select id from import_migration where id = :id for update", Map.of("id", id), Long.class);
        return row(id);
    }

    private Row active(long id) {
        Row m = row(id);
        if (m.status() != MigrationStatus.ACTIVE) {
            throw conflict("import.migration-finished");
        }
        return m;
    }

    private Row mapRow(ResultSet rs, int n) throws SQLException {
        Timestamp used = rs.getTimestamp("token_used_at");
        Timestamp finished = rs.getTimestamp("finished_at");
        return new Row(rs.getLong("id"), rs.getString("kind"), rs.getString("url"), rs.getString("base_url"),
                rs.getString("name"), rs.getString("version"), rs.getBoolean("with_token"),
                rs.getBoolean("token_stored"), used == null ? null : used.toInstant(), rs.getBoolean("create_projects"),
                (Long) rs.getObject("issue_type_id"), rs.getString("labels"), rs.getString("users"),
                rs.getBoolean("match_usernames"), MigrationStatus.valueOf(rs.getString("status")),
                rs.getString("created_by_name"), rs.getTimestamp("created_at").toInstant(),
                finished == null ? null : finished.toInstant(), (Long) rs.getObject("relink_job_id"));
    }

    private ProjectRow projectRow(ResultSet rs, int n) throws SQLException {
        Timestamp queued = rs.getTimestamp("queued_at");
        return new ProjectRow(rs.getLong("id"), rs.getLong("migration_id"), rs.getString("path"), rs.getString("name"),
                rs.getString("description"), rs.getString("html_url"), rs.getBoolean("source_private"),
                rs.getBoolean("has_issues"), rs.getInt("open_issues"), rs.getBoolean("gone"),
                (Long) rs.getObject("target_project_id"), rs.getString("target_key"), rs.getString("target_name"),
                rs.getString("new_key"), rs.getString("new_name"), rs.getBoolean("restricted"),
                rs.getBoolean("project_created"), rs.getBoolean("skipped"), queued == null ? null : queued.toInstant(),
                (Long) rs.getObject("queued_by"));
    }

    private List<ProjectRow> projectRows(Row m) {
        return jdbc.query(PROJECT_SELECT + " where p.migration_id = :id order by p.position, p.id",
                Map.of("id", m.id()), this::projectRow);
    }

    private ProjectRow project(Row m, long projectId) {
        return jdbc.query(PROJECT_SELECT + " where p.migration_id = :migration and p.id = :id",
                Map.of("migration", m.id(), "id", projectId), this::projectRow).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("import.migration-project-not-found", projectId));
    }

    private boolean running(ProjectRow p) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from import_job where migration_project_id = :id and status = 'RUNNING')""",
                Map.of("id", p.id()), Boolean.class));
    }

    private void requireIdle(Row m) {
        boolean busy = Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from import_job j join import_migration_project p on p.id = j.migration_project_id
                               where p.migration_id = :id and j.status = 'RUNNING')
                    or exists (select 1 from import_job where id = :relink and status = 'RUNNING')""",
                new MapSqlParameterSource().addValue("id", m.id()).addValue("relink", m.relinkJobId()),
                Boolean.class));
        if (busy) {
            throw conflict("import.running");
        }
    }

    private List<MigrationProject> projectsOf(Row m) {
        List<ProjectRow> rows = projectRows(m);
        Map<Long, Long> lastJob = new HashMap<>();
        Map<Long, Integer> jobCount = new HashMap<>();
        jdbc.query("""
                select j.migration_project_id, max(j.id), count(*) from import_job j
                join import_migration_project p on p.id = j.migration_project_id
                where p.migration_id = :id group by j.migration_project_id""", Map.of("id", m.id()), rs -> {
                    lastJob.put(rs.getLong(1), rs.getLong(2));
                    jobCount.put(rs.getLong(1), rs.getInt(3));
                });
        // The place in the queue over all migrations: one import runs at a time.
        Map<Long, Integer> place = new HashMap<>();
        jdbc.query("""
                select p.id from import_migration_project p join import_migration m on m.id = p.migration_id
                where p.queued_at is not null and m.status = 'ACTIVE' order by p.queued_at, p.id""", Map.of(),
                rs -> {
                    place.put(rs.getLong(1), place.size() + 1);
                });
        List<MigrationProject> result = new ArrayList<>();
        for (ProjectRow p : rows) {
            Long jobId = lastJob.get(p.id());
            JobResponse job = jobId == null ? null : jobs.get(jobId, runner::hasToken).orElse(null);
            result.add(new MigrationProject(p.id(), p.path(), p.name(), p.description(), p.htmlUrl(),
                    p.sourcePrivate(), p.hasIssues(), p.openIssues(), p.gone(), p.targetProjectId(), p.targetKey(),
                    p.targetName(), p.newKey(), p.newName(), p.restricted(), p.skipped(), state(p, job),
                    place.get(p.id()), job, jobCount.getOrDefault(p.id(), 0)));
        }
        return result;
    }

    private static MigrationProjectState state(ProjectRow p, JobResponse job) {
        if (job != null && job.status() == ImportJobs.Status.RUNNING) {
            return MigrationProjectState.RUNNING;
        }
        if (p.queuedAt() != null) {
            return MigrationProjectState.WAITING;
        }
        if (p.skipped()) {
            return MigrationProjectState.SKIPPED;
        }
        if (job == null) {
            return MigrationProjectState.NOT_STARTED;
        }
        return switch (job.status()) {
            case SUCCEEDED -> job.counters().warnings() > 0 ? MigrationProjectState.DONE_WITH_WARNINGS : MigrationProjectState.DONE;
            case RUNNING -> MigrationProjectState.RUNNING;
            default -> MigrationProjectState.FAILED;
        };
    }

    private MigrationTotals totals(Row m, List<MigrationProject> list) {
        Map<MigrationProjectState, Integer> count = new HashMap<>();
        for (MigrationProject p : list) {
            count.merge(p.state(), 1, Integer::sum);
        }
        long issues = jdbc.queryForObject("""
                select count(*) from issue i join import_source s on s.id = i.origin_source_id
                where s.kind = :kind and lower(s.base_url) = lower(:url)""",
                Map.of("kind", m.kind(), "url", m.baseUrl()), Long.class);
        return new MigrationTotals(list.size(), count.getOrDefault(MigrationProjectState.DONE, 0)
                + count.getOrDefault(MigrationProjectState.DONE_WITH_WARNINGS, 0), count.getOrDefault(MigrationProjectState.FAILED, 0),
                count.getOrDefault(MigrationProjectState.WAITING, 0), count.getOrDefault(MigrationProjectState.RUNNING, 0),
                count.getOrDefault(MigrationProjectState.NOT_STARTED, 0), count.getOrDefault(MigrationProjectState.SKIPPED, 0), issues);
    }

    private Map<String, StoredLabel> labels(Row m) {
        return new TreeMap<>(json.readValue(m.labels(), new TypeReference<Map<String, StoredLabel>>() { }));
    }

    private Map<String, StoredUser> users(Row m) {
        return new LinkedHashMap<>(json.readValue(m.users(), new TypeReference<Map<String, StoredUser>>() { }));
    }

    private void saveMapping(long id, Map<String, StoredLabel> labels, Map<String, StoredUser> users) {
        jdbc.update("update import_migration set labels = :labels, users = :users where id = :id",
                Map.of("id", id, "labels", json.writeValueAsString(labels), "users", json.writeValueAsString(users)));
    }

    private void validate(String label, LabelRule rule) {
        if (rule == null || rule.target() == null) {
            throw badRequest("import.label-rule-invalid", label);
        }
        String table = switch (rule.target()) {
            case ISSUE_TYPE -> "issue_type";
            case PRIORITY -> "priority";
            default -> null;
        };
        if (table != null && (rule.id() == null || !Boolean.TRUE.equals(jdbc.queryForObject(
                "select exists (select 1 from " + table + " where id = :id)", Map.of("id", rule.id()),
                Boolean.class)))) {
            throw badRequest("import.label-rule-invalid", label);
        }
    }

    private UserRef userRef(long id) {
        return jdbc.query("select id, username, display_name from user_account where id = :id", Map.of("id", id),
                (rs, n) -> new UserRef(rs.getLong(1), rs.getString(2), rs.getString(3))).stream().findFirst()
                .orElse(null);
    }

    private Long defaultIssueType() {
        return jdbc.queryForList("""
                select id from issue_type where hierarchy_level = 0
                order by (lower(name) = 'task') desc, id limit 1""", Map.of(), Long.class).stream().findFirst()
                .orElse(null);
    }

    private long adminOf(Row m) {
        return jdbc.queryForObject("select created_by from import_migration where id = :id", Map.of("id", m.id()),
                Long.class);
    }

    private static String host(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? url : host;
        } catch (IllegalArgumentException e) {
            return url;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** For tests. */
    Optional<String> tokenFor(long id) {
        return Optional.ofNullable(peekToken(row(id)));
    }
}
