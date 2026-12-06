/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.example;

import static org.buggywuggy.common.ApiException.conflict;

import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.buggywuggy.board.BoardDtos.BoardConfigRequest;
import org.buggywuggy.board.BoardDtos.BoardConfigResponse;
import org.buggywuggy.board.BoardDtos.ColumnRequest;
import org.buggywuggy.board.BoardDtos.CustomStatusRequest;
import org.buggywuggy.board.BoardService;
import org.buggywuggy.common.TimeTravel;
import org.buggywuggy.issue.CollaborationDtos.CreateCommentRequest;
import org.buggywuggy.issue.CollaborationDtos.CreateLinkRequest;
import org.buggywuggy.issue.CollaborationDtos.LinkDirection;
import org.buggywuggy.issue.CommentService;
import org.buggywuggy.issue.IssueDtos.CreateIssueRequest;
import org.buggywuggy.issue.IssueDtos.IssueResponse;
import org.buggywuggy.issue.IssueDtos.TransitionRequest;
import org.buggywuggy.issue.IssueDtos.TransitionResponse;
import org.buggywuggy.issue.IssueDtos.UpdateIssueRequest;
import org.buggywuggy.issue.IssueLinkService;
import org.buggywuggy.issue.IssueService;
import org.buggywuggy.issue.IssueWorkflowService;
import org.buggywuggy.issue.Status;
import org.buggywuggy.mail.inbound.InboundMailService;
import org.buggywuggy.process.ProcessDtos.SkipRequest;
import org.buggywuggy.process.ProcessEngine;
import org.buggywuggy.process.ProcessTemplateDtos.ProcessImportRequest;
import org.buggywuggy.process.ProcessTemplateService;
import org.buggywuggy.project.ProjectDtos.CreateProjectRequest;
import org.buggywuggy.project.ProjectRoleService;
import org.buggywuggy.project.ProjectService;
import org.buggywuggy.security.BuggyWuggyPrincipal;
import org.buggywuggy.security.BuggyWuggyUserDetailsService;
import org.buggywuggy.testcase.TestCaseDtos.SetStepResultRequest;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseRequest;
import org.buggywuggy.testcase.TestCaseDtos.TestCaseStepRequest;
import org.buggywuggy.testcase.TestCaseService;
import org.buggywuggy.testcase.TestRunService;
import org.buggywuggy.timetracking.BudgetService;
import org.buggywuggy.timetracking.BudgetService.SetCostRateRequest;
import org.buggywuggy.timetracking.BudgetService.UpdateBudgetRequest;
import org.buggywuggy.user.UserAccount;
import org.buggywuggy.user.UserAccountRepository;
import org.buggywuggy.user.UserGroup;
import org.buggywuggy.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * The example projects of a new installation (docs/plan-example-data.md), from
 * {@code example-data/<language>/examples.yaml}. The story is played through the services a user
 * would use, as the example people, each action at its own time in the past
 * ({@link TimeTravel}); no mail or webhook goes out.
 */
@Service
public class ExampleData {

    private static final Logger log = LoggerFactory.getLogger(ExampleData.class);
    private static final Pattern TIME = Pattern.compile("^(?:(\\d+)h)?(?:(\\d+)m)?$");
    private static final Pattern AT = Pattern.compile("^-(\\d+)d\\s+(\\d{1,2}):(\\d{2})$");
    static final String ENGLISH = "en";

    /** What exists of the examples: their projects, and whether they can be added now. */
    public record ExampleProjectsResponse(boolean present, List<String> projects, List<String> keysTaken) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock;
    private final UserService userService;
    private final UserAccountRepository users;
    private final BuggyWuggyUserDetailsService principals;
    private final ProjectService projects;
    private final ProjectRoleService roles;
    private final IssueService issues;
    private final IssueWorkflowService workflow;
    private final CommentService comments;
    private final IssueLinkService links;
    private final TestCaseService testCases;
    private final TestRunService testRuns;
    private final ProcessTemplateService processFiles;
    private final ProcessEngine processes;
    private final InboundMailService inbound;
    private final BudgetService budgets;
    private final BoardService boards;
    private final EntityManager entities;
    private final YAMLMapper yaml = YAMLMapper.builder().build();
    private final TransactionTemplate transactions;

    public ExampleData(NamedParameterJdbcTemplate jdbc, Clock clock, UserService userService,
            UserAccountRepository users, BuggyWuggyUserDetailsService principals, ProjectService projects,
            ProjectRoleService roles, IssueService issues, IssueWorkflowService workflow, CommentService comments,
            IssueLinkService links, TestCaseService testCases, TestRunService testRuns,
            ProcessTemplateService processFiles, ProcessEngine processes, InboundMailService inbound, BudgetService budgets,
            BoardService boards, EntityManager entities, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.userService = userService;
        this.users = users;
        this.principals = principals;
        this.projects = projects;
        this.roles = roles;
        this.issues = issues;
        this.workflow = workflow;
        this.comments = comments;
        this.links = links;
        this.testCases = testCases;
        this.testRuns = testRuns;
        this.processFiles = processFiles;
        this.processes = processes;
        this.inbound = inbound;
        this.budgets = budgets;
        this.boards = boards;
        this.entities = entities;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    // --- status, add, remove ------------------------------------------------------------

    @Transactional(readOnly = true)
    public ExampleProjectsResponse status() {
        List<String> present = jdbc.queryForList("""
                select p.key from example_data e join project p on p.id = e.ref_id
                where e.kind = 'PROJECT' order by p.key""", Map.of(), String.class);
        List<String> taken = present.isEmpty() ? takenKeys(load(ENGLISH)) : List.of();
        return new ExampleProjectsResponse(!present.isEmpty(), present, taken);
    }

    private List<String> takenKeys(JsonNode examples) {
        List<String> keys = new ArrayList<>();
        for (JsonNode p : examples.get("projects")) {
            keys.add(p.get("key").asString());
        }
        return jdbc.queryForList("""
                select key from project where key in (:keys)
                union select old_key from project_key_history where old_key in (:keys)""",
                Map.of("keys", keys), String.class).stream().sorted().toList();
    }

    /**
     * Adds the examples in {@code language} (or its base language, or English), with the user
     * {@code adminId} as project lead. Fails with 409 when they exist or their keys are taken.
     */
    @Transactional
    public ExampleProjectsResponse add(long adminId, String language) {
        String code = fileLanguage(language);
        JsonNode examples = load(code);
        jdbc.update("delete from example_data where kind = 'PROJECT' and ref_id not in (select id from project)",
                Map.of());
        if (!jdbc.queryForList("select 1 from example_data where kind = 'PROJECT'", Map.of(), Integer.class)
                .isEmpty()) {
            throw conflict("examples.present");
        }
        List<String> taken = takenKeys(examples);
        if (!taken.isEmpty()) {
            throw conflict("examples.keys-taken", String.join(", ", taken));
        }
        new Story(examples, adminId, code).play();
        log.info("Example projects added ({})", code);
        return status();
    }

    /**
     * Demo mode: adds the examples when they are not there and their keys are free, with the
     * first system administrator as lead, in the installation's default language. False when
     * nothing was added (no administrator yet: the setup adds them).
     */
    public boolean addForDemo() {
        Optional<Long> admin = jdbc.queryForList("""
                select id from user_account where system_admin and active order by id limit 1""", Map.of(),
                Long.class).stream().findFirst();
        ExampleProjectsResponse now = status();
        if (admin.isEmpty() || now.present() || !now.keysTaken().isEmpty()) {
            return false;
        }
        String language = jdbc.queryForList("select code from language where is_default", Map.of(), String.class)
                .stream().findFirst().orElse(ENGLISH);
        transactions.executeWithoutResult(t -> add(admin.get(), language));
        return true;
    }

    /**
     * Removes the example projects with their issues, then the example people: deleted, or
     * deactivated when something outside the examples still refers to them. Each person in a
     * transaction of its own, so one that cannot be deleted does not undo the rest.
     */
    public void remove(BuggyWuggyPrincipal admin) {
        transactions.executeWithoutResult(t -> {
            for (String key : jdbc.queryForList("""
                    select p.key from example_data e join project p on p.id = e.ref_id where e.kind = 'PROJECT'""",
                    Map.of(), String.class)) {
                projects.delete(admin, key);
            }
            jdbc.update("delete from example_data where kind = 'PROJECT'", Map.of());
            jdbc.update("delete from inbound_mail where mailbox = :box",
                    Map.of("box", InboundMailService.EXAMPLE_MAILBOX));
        });
        try {
            transactions.executeWithoutResult(t -> jdbc.update(
                    "delete from import_source where kind = 'MAIL' and base_url = :url",
                    Map.of("url", "imap://" + InboundMailService.EXAMPLE_HOST)));
        } catch (DataIntegrityViolationException e) {
            log.debug("Import source of the example mails still in use", e);
        }
        List<Long> people = jdbc.queryForList("select ref_id from example_data where kind = 'USER'", Map.of(),
                Long.class);
        for (long id : people) {
            Map<String, Object> params = Map.of("id", id);
            try {
                transactions.executeWithoutResult(t -> {
                    jdbc.update("delete from example_data where kind = 'USER' and ref_id = :id", params);
                    jdbc.update("delete from user_account where id = :id", params);
                });
            } catch (DataIntegrityViolationException e) {
                transactions.executeWithoutResult(t -> {
                    jdbc.update("delete from example_data where kind = 'USER' and ref_id = :id", params);
                    jdbc.update("update user_account set active = false where id = :id", params);
                });
            }
        }
        log.info("Example projects removed");
    }

    // --- the file ---------------------------------------------------------------------

    /** The language whose file is used: {@code nl-be} → {@code nl} → {@code en}. */
    static String fileLanguage(String language) {
        String code = language == null ? ENGLISH : language.strip().toLowerCase(Locale.ROOT).replace('_', '-');
        String base = code.contains("-") ? code.substring(0, code.indexOf('-')) : code;
        for (String c : List.of(code, base)) {
            if (c.matches("[a-z]{2,3}(-[a-z0-9]{2,8})?")
                    && ExampleData.class.getResource("/example-data/" + c + "/examples.yaml") != null) {
                return c;
            }
        }
        return ENGLISH;
    }

    JsonNode load(String language) {
        try (InputStream in = ExampleData.class.getResourceAsStream("/example-data/" + language + "/examples.yaml")) {
            if (in == null) {
                throw new IllegalStateException("example-data/" + language + "/examples.yaml is missing");
            }
            return yaml.readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The time of an action: {@code -10d 09:20} is ten days ago at 9:20 (server time zone). */
    static Instant at(String text, Instant now, ZoneId zone) {
        Matcher m = AT.matcher(text == null ? "" : text.strip());
        if (!m.matches()) {
            throw new IllegalArgumentException("Example time must look like -10d 09:20: " + text);
        }
        LocalDate day = now.atZone(zone).toLocalDate().minusDays(Integer.parseInt(m.group(1)));
        return day.atTime(LocalTime.of(Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))))
                .atZone(zone).toInstant();
    }

    // --- playing the story ----------------------------------------------------------------

    /** One run of the story; keeps what it made by reference. */
    private final class Story {

        private final JsonNode examples;
        private final long adminId;
        private final String language;
        private final Map<String, Long> people = new HashMap<>();
        private final Map<String, BuggyWuggyPrincipal> principalsByName = new HashMap<>();
        private final Map<String, String> issueKeys = new HashMap<>();
        private final Map<String, Long> testCaseIds = new HashMap<>();
        private final Map<String, String> testCaseNames = new HashMap<>();
        private final Map<String, Long> definitionIds = new HashMap<>();
        private final Map<String, Long> runIds = new HashMap<>();
        private final Map<String, Long> statusIds = new HashMap<>();
        private final List<String[]> defaultedColumns = new ArrayList<>();
        private Timestamp start;
        private long outboxBefore;
        private long mailBefore;
        private long webhookBefore;

        Story(JsonNode examples, long adminId, String language) {
            this.examples = examples;
            this.adminId = adminId;
            this.language = language;
        }

        void play() {
            start = jdbc.queryForObject("select now()", Map.of(), Timestamp.class);
            outboxBefore = maxId("outbox_event");
            mailBefore = maxId("mail_message");
            webhookBefore = maxId("webhook_delivery");
            defaultedColumns.addAll(jdbc.query("""
                    select table_name, column_name from information_schema.columns
                    where table_schema = current_schema() and data_type like 'timestamp%'
                      and (column_default ilike '%now()%' or column_default ilike '%current_timestamp%')""",
                    Map.of(), (rs, n) -> new String[] {rs.getString(1), rs.getString(2)}));

            Instant now = clock.instant();
            ZoneId zone = ZoneId.systemDefault();
            List<JsonNode> story = new ArrayList<>();
            examples.get("story").forEach(story::add);
            Instant first = story.stream().map(a -> ExampleData.at(body(a).get("at").asString(), now, zone))
                    .min(Comparator.naturalOrder()).orElse(now).minusSeconds(3600);

            people.put("admin", adminId);
            principalsByName.put("admin", principals.loadForSso(adminId));
            playAt(first, () -> {
                createPeople();
                createProjects();
            });
            // In time order; equal times keep the order of the file.
            story.sort(Comparator.comparing(a -> ExampleData.at(body(a).get("at").asString(), now, zone)));
            for (JsonNode action : story) {
                String name = action.propertyNames().iterator().next();
                JsonNode a = action.get(name);
                playAt(ExampleData.at(a.get("at").asString(), now, zone), () -> perform(name, a));
            }
            silence();
        }

        private void playAt(Instant time, Runnable work) {
            TimeTravel.at(time, () -> {
                work.run();
                return null;
            });
            // Columns the database fills with now(): the time of this action.
            for (String[] column : defaultedColumns) {
                jdbc.update("update \"" + column[0] + "\" set \"" + column[1] + "\" = :at where \"" + column[1]
                        + "\" >= :start", new MapSqlParameterSource("at", Timestamp.from(time))
                        .addValue("start", start));
            }
        }

        private long maxId(String table) {
            Long id = jdbc.queryForObject("select max(id) from " + table, Map.of(), Long.class);
            return id == null ? 0 : id;
        }

        /** No mail and no webhook for what the story did. */
        private void silence() {
            Map<String, Object> now = Map.of("now", Timestamp.from(Instant.now()), "outbox", outboxBefore);
            jdbc.update("update outbox_event set processed_at = :now where id > :outbox and processed_at is null", now);
            jdbc.update("delete from mail_message where id > :id", Map.of("id", mailBefore));
            jdbc.update("delete from webhook_delivery where id > :id", Map.of("id", webhookBefore));
        }

        private JsonNode body(JsonNode action) {
            return action.get(action.propertyNames().iterator().next());
        }

        private void record(String kind, long id) {
            jdbc.update("""
                    insert into example_data (kind, ref_id, language, created_at)
                    values (:kind, :id, :language, :now) on conflict do nothing""",
                    new MapSqlParameterSource("kind", kind).addValue("id", id).addValue("language", language)
                            .addValue("now", Timestamp.from(clock.instant())));
        }

        private void createPeople() {
            for (JsonNode p : examples.get("people")) {
                String username = p.get("username").asString();
                Optional<UserAccount> existing = users.findByUsername(username);
                UserAccount user;
                if (existing.isPresent()) {
                    user = existing.get();
                    jdbc.update("update user_account set active = true where id = :id", Map.of("id", user.getId()));
                } else {
                    user = userService.createUser(username, p.get("name").asString(), p.get("email").asString(), null,
                            false, List.of(UserGroup.USERS));
                }
                record("USER", user.getId());
                people.put(username, user.getId());
            }
        }

        private void createProjects() {
            BuggyWuggyPrincipal admin = person("admin");
            for (JsonNode p : examples.get("projects")) {
                String key = p.get("key").asString();
                long id = projects.create(admin, new CreateProjectRequest(key, p.get("name").asString(),
                        text(p, "description"), adminId, null)).id();
                record("PROJECT", id);
                for (JsonNode person : examples.get("people")) {
                    for (JsonNode role : person.get("roles")) {
                        roleId(role.asString()).ifPresent(r -> roles.addUser(admin, key, r,
                                people.get(person.get("username").asString())));
                    }
                }
            }
        }

        private void perform(String name, JsonNode a) {
            switch (name) {
                case "mail" -> mail(a);
                case "reply" -> reply(a);
                case "issue" -> issue(a);
                case "update" -> update(a);
                case "comment" -> comment(a);
                case "transition" -> transition(issueKey(a, "issue"), person(a.get("by").asString()),
                        a.get("to").asString(), text(a, "resolution"));
                case "board" -> board(a);
                case "link" -> link(a);
                case "test-case" -> testCase(a);
                case "test-run" -> testRun(a);
                case "result" -> result(a);
                case "process" -> process(a);
                case "start" -> start(a);
                case "step" -> step(a);
                case "budget" -> budgets.updateBudget(person(a.get("by").asString()), a.get("project").asString(),
                        new UpdateBudgetRequest(a.get("amount").decimalValue(),
                                a.has("time-required") && a.get("time-required").asBoolean()));
                case "rate" -> budgets.setRate(person(a.get("by").asString()), a.get("project").asString(),
                        people.get(a.get("user").asString()), new SetCostRateRequest(a.get("rate").decimalValue()));
                case "reopen" -> processes.reopen(person(a.get("by").asString()), issueKey(a, "run"), stepKey(a));
                case "skip" -> processes.skip(person(a.get("by").asString()), issueKey(a, "run"), stepKey(a),
                        new SkipRequest(text(a, "reason")));
                default -> throw new IllegalStateException("Unknown example action: " + name);
            }
        }

        private void mail(JsonNode a) {
            JsonNode from = a.get("from");
            String messageId = "<example-" + a.get("ref").asString() + "." + System.nanoTime() + "@example.invalid>";
            var outcome = inbound.example(a.get("project").asString(), null, from.get("email").asString(),
                    from.get("name").asString(), a.get("subject").asString(), a.get("text").asString(), messageId,
                    null);
            if (outcome.issueKey() == null) {
                throw new IllegalStateException("Example mail was not taken: " + outcome.reason());
            }
            issueKeys.put(a.get("ref").asString(), outcome.issueKey());
            // The sender's account (a placeholder made by the mail import) goes with the examples.
            Long reporter = issues.get(person("admin"), outcome.issueKey()).reporter().id();
            record("USER", reporter);
        }

        private void reply(JsonNode a) {
            JsonNode from = a.get("from");
            String key = issueKey(a, "issue");
            long issueId = issues.get(person("admin"), key).id();
            String inReplyTo = jdbc.queryForList("""
                    select mail_message_id from comment where issue_id = :id and external
                    order by id desc limit 1""", Map.of("id", issueId), String.class).stream().findFirst()
                    .orElseThrow(() -> new IllegalStateException("Example reply without an external comment on " + key));
            inbound.example(null, null, from.get("email").asString(), from.get("name").asString(), "Re: " + key,
                    a.get("text").asString(), "<example-reply." + System.nanoTime() + "@example.invalid>", inReplyTo);
        }

        private void issue(JsonNode a) {
            BuggyWuggyPrincipal by = person(a.get("by").asString());
            IssueResponse created = issues.create(by, new CreateIssueRequest(a.get("project").asString(),
                    typeId(a.get("type").asString()), a.has("parent") ? issueKey(a, "parent") : null,
                    a.get("summary").asString(), text(a, "description"),
                    a.has("priority") ? lookup("priority", a.get("priority").asString()) : null,
                    a.has("assignee") ? people.get(a.get("assignee").asString()) : null, null, null, null, null,
                    null, null, null, null, null, null));
            issueKeys.put(a.get("ref").asString(), created.key());
        }

        private void update(JsonNode a) {
            BuggyWuggyPrincipal by = person(a.get("by").asString());
            issues.update(by, issueKey(a, "issue"), new UpdateIssueRequest(null, null, null,
                    a.has("type") ? typeId(a.get("type").asString()) : null, null, null,
                    a.has("priority") ? lookup("priority", a.get("priority").asString()) : null,
                    a.has("assignee") ? people.get(a.get("assignee").asString()) : null, null, null, null, null,
                    null, null, null, null, null, null));
        }

        private void comment(JsonNode a) {
            boolean external = a.has("external") && a.get("external").asBoolean();
            comments.create(person(a.get("by").asString()), issueKey(a, "issue"),
                    new CreateCommentRequest(a.get("text").asString(), external, minutes(a)), false);
        }

        /**
         * A column of custom statuses (docs/plan-board-statuses.md) on the project's board, before
         * the first column with a done status; {@code statuses} are referred to by {@code ref}.
         */
        private void board(JsonNode a) {
            String project = a.get("project").asString();
            BuggyWuggyPrincipal by = person(a.get("by").asString());
            BoardConfigResponse current = boards.projectConfig(by, project);
            List<String> refs = new ArrayList<>();
            List<CustomStatusRequest> custom = new ArrayList<>();
            for (JsonNode s : a.get("statuses")) {
                refs.add(s.get("ref").asString());
                custom.add(new CustomStatusRequest((long) -refs.size(), s.get("name").asString()));
            }
            List<Long> done = current.availableStatuses().stream()
                    .filter(s -> s.category() == Status.Category.DONE).map(s -> s.id()).toList();
            List<ColumnRequest> columns = new ArrayList<>();
            for (var c : current.columns()) {
                columns.add(new ColumnRequest(c.name(), c.statusIds()));
            }
            int at = 0;
            while (at < columns.size() && columns.get(at).statusIds().stream().noneMatch(done::contains)) {
                at++;
            }
            columns.add(at, new ColumnRequest(a.get("column").asString(),
                    custom.stream().map(CustomStatusRequest::id).toList()));
            List<Long> created = boards.saveProject(by, project, new BoardConfigRequest(current.swimlanes(),
                    current.resolvedDays(), columns, custom, null, null)).customStatusIds();
            for (int i = 0; i < refs.size(); i++) {
                statusIds.put(refs.get(i), created.get(i));
            }
            // The project got its own workflow scheme in SQL; the story is one transaction, so the
            // project loaded before must not be used with the shared scheme any more.
            entities.flush();
            entities.clear();
        }

        /** To the first status of a category ({@code DONE}), or to a custom status by its ref. */
        private void transition(String key, BuggyWuggyPrincipal by, String to, String resolution) {
            Long status = statusIds.get(to);
            Status.Category category = status == null ? Status.Category.valueOf(to) : null;
            TransitionResponse t = workflow.available(by, key).stream()
                    .filter(x -> status == null ? x.to().category() == category : x.to().id() == status)
                    .findFirst().orElseThrow(() -> new IllegalStateException("No transition of " + key + " to " + to));
            Long resolutionId = !t.setsResolution() ? null
                    : resolution != null ? lookup("resolution", resolution)
                    : jdbc.queryForList("select id from resolution order by is_default desc, position limit 1",
                            Map.of(), Long.class).getFirst();
            workflow.transition(by, key, new TransitionRequest(t.id(), resolutionId, null));
        }

        private void link(JsonNode a) {
            long type = links.linkTypes().stream().filter(t -> t.name().equalsIgnoreCase(a.get("type").asString()))
                    .findFirst().orElseThrow().id();
            links.create(person(a.get("by").asString()), issueKey(a, "issue"),
                    new CreateLinkRequest(type, issueKey(a, "to"), LinkDirection.OUTWARD));
        }

        private void testCase(JsonNode a) {
            List<TestCaseStepRequest> steps = new ArrayList<>();
            for (JsonNode s : a.get("steps")) {
                steps.add(new TestCaseStepRequest(s.get("action").asString(), text(s, "expected")));
            }
            var created = testCases.create(person(a.get("by").asString()), a.get("project").asString(),
                    new TestCaseRequest(a.get("name").asString(), text(a, "description"), true, steps));
            testCaseIds.put(a.get("ref").asString(), created.id());
            testCaseNames.put(a.get("ref").asString(), created.name());
        }

        private void testRun(JsonNode a) {
            BuggyWuggyPrincipal by = person(a.get("by").asString());
            IssueResponse created = issues.create(by, new CreateIssueRequest(a.get("project").asString(),
                    typeId("Test"), null, a.get("summary").asString(), null, null,
                    a.has("assignee") ? people.get(a.get("assignee").asString()) : null, null, null, null, null,
                    null, null, null, testCaseIds.get(a.get("case").asString()), null, null));
            issueKeys.put(a.get("ref").asString(), created.key());
        }

        private void result(JsonNode a) {
            BuggyWuggyPrincipal by = person(a.get("by").asString());
            String key = issueKey(a, "run");
            int position = a.get("step").asInt();
            long stepId = testRuns.get(by, key).steps().stream().filter(s -> s.position() == position).findFirst()
                    .orElseThrow(() -> new IllegalStateException("No step " + position + " in " + key)).id();
            testRuns.setResult(by, key, stepId, new SetStepResultRequest(a.get("result").asString(), text(a, "note")));
        }

        private void process(JsonNode a) {
            Map<String, Object> file = new LinkedHashMap<>();
            file.put("format", "buggywuggy-process");
            file.put("version", 1);
            file.put("name", a.get("name").asString());
            if (a.has("description")) {
                file.put("description", a.get("description").asString());
            }
            file.put("autoResolve", true);
            List<Map<String, Object>> steps = new ArrayList<>();
            for (JsonNode s : a.get("steps")) {
                Map<String, Object> step = new LinkedHashMap<>();
                step.put("key", s.get("key").asString());
                step.put("summary", s.get("summary").asString());
                if (s.has("description")) {
                    step.put("description", s.get("description").asString());
                }
                JsonNode assignee = s.get("assignee");
                if (assignee.isObject()) {
                    // { role: Testers }, as in a process file
                    step.put("assignee", yaml.convertValue(assignee, Map.class));
                } else {
                    String who = assignee.asString();
                    step.put("assignee", who.equals("initiator") ? "initiator" : Map.of("user", who));
                }
                if (s.has("duration")) {
                    step.put("duration", s.get("duration").asString());
                }
                if (s.has("test")) {
                    step.put("test", testCaseNames.get(s.get("test").asString()));
                }
                List<String> after = new ArrayList<>();
                if (s.has("after")) {
                    s.get("after").forEach(x -> after.add(x.asString()));
                }
                step.put("after", after);
                steps.add(step);
            }
            file.put("steps", steps);
            var created = processFiles.importNew(person(a.get("by").asString()), a.get("project").asString(),
                    new ProcessImportRequest(yaml.writeValueAsString(file), null, false));
            definitionIds.put(a.get("ref").asString(), created.id());
        }

        private void start(JsonNode a) {
            BuggyWuggyPrincipal by = person(a.get("by").asString());
            IssueResponse created = processes.create(by, new CreateIssueRequest(a.get("project").asString(),
                    typeId("Process"), null, a.get("summary").asString(), null, null, null, null, null, null, null,
                    null, null, null, null, definitionIds.get(a.get("process").asString()), null));
            issueKeys.put(a.get("ref").asString(), created.key());
            runIds.put(a.get("ref").asString(), created.id());
        }

        /** The issue key of the step {@code key} of the process run {@code run}. */
        private String stepKey(JsonNode a) {
            long run = runIds.get(a.get("run").asString());
            long stepIssue = jdbc.queryForObject("""
                    select s.issue_id from process_step s join process_definition_step d on d.id = s.definition_step_id
                    where s.run_issue_id = :run and d.key = :key""",
                    new MapSqlParameterSource("run", run).addValue("key", a.get("key").asString()), Long.class);
            return issues.get(person("admin"), String.valueOf(stepIssue)).key();
        }

        private void step(JsonNode a) {
            BuggyWuggyPrincipal by = person(a.get("by").asString());
            String key = stepKey(a);
            if (a.has("text")) {
                comments.create(by, key, new CreateCommentRequest(a.get("text").asString(), false, minutes(a)), false);
            }
            // With an unsuccessful resolution (Won't Fix) the step is rejected: the process escalates.
            transition(key, by, "DONE", text(a, "resolution"));
        }

        // --- lookups ------------------------------------------------------------------

        private BuggyWuggyPrincipal person(String username) {
            return principalsByName.computeIfAbsent(username, u -> {
                Long id = people.get(u);
                if (id == null) {
                    throw new IllegalStateException("Unknown example person: " + u);
                }
                return principals.loadForSso(id);
            });
        }

        private String issueKey(JsonNode a, String field) {
            String ref = a.get(field).asString();
            String key = issueKeys.get(ref);
            if (key == null) {
                throw new IllegalStateException("Unknown example issue: " + ref);
            }
            return key;
        }

        private long typeId(String name) {
            return lookup("issue_type", name);
        }

        private long lookup(String table, String name) {
            return jdbc.queryForList("select id from " + table + " where lower(name) = lower(:name)",
                    Map.of("name", name), Long.class).stream().findFirst()
                    .orElseThrow(() -> new IllegalStateException("No " + table + " named " + name));
        }

        private Optional<Long> roleId(String name) {
            return jdbc.queryForList("select id from project_role where lower(name) = lower(:name)",
                    Map.of("name", name), Long.class).stream().findFirst();
        }

        /** {@code time: 1h30m} (or {@code 45m}, {@code 3h}) in minutes; null without a time. */
        private Integer minutes(JsonNode node) {
            if (!node.has("time")) {
                return null;
            }
            Matcher m = TIME.matcher(node.get("time").asString().strip());
            if (!m.matches() || (m.group(1) == null && m.group(2) == null)) {
                throw new IllegalArgumentException("Example time must look like 1h30m: " + node.get("time"));
            }
            return (m.group(1) == null ? 0 : Integer.parseInt(m.group(1)) * 60)
                    + (m.group(2) == null ? 0 : Integer.parseInt(m.group(2)));
        }

        private String text(JsonNode node, String field) {
            return node.has(field) && !node.get(field).isNull() ? node.get(field).asString() : null;
        }
    }
}
