/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.importer.mantis;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.buggywuggy.common.ApiException;
import org.buggywuggy.importer.ImportDtos.RepositoryInfo;
import org.buggywuggy.importer.ImportWriter.SourceUser;
import org.buggywuggy.importer.ReadOnlyHttp;
import org.buggywuggy.importer.Source;
import org.buggywuggy.importer.Source.SourceEvent.Kind;
import org.buggywuggy.importer.mantis.MantisApi.CustomField;
import org.buggywuggy.importer.mantis.MantisApi.File;
import org.buggywuggy.importer.mantis.MantisApi.Files;
import org.buggywuggy.importer.mantis.MantisApi.HistoryEntry;
import org.buggywuggy.importer.mantis.MantisApi.Issue;
import org.buggywuggy.importer.mantis.MantisApi.Issues;
import org.buggywuggy.importer.mantis.MantisApi.NamedRef;
import org.buggywuggy.importer.mantis.MantisApi.Note;
import org.buggywuggy.importer.mantis.MantisApi.Person;
import org.buggywuggy.importer.mantis.MantisApi.Project;
import org.buggywuggy.importer.mantis.MantisApi.Relationship;
import org.buggywuggy.importer.mantis.MantisApi.Value;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

/**
 * One MantisBT project (without its subprojects) as a source of issues
 * (docs/plan-mantis-import.md). The category, priority and severity become labels the
 * administrator maps ({@code component/Backend}, {@code priority/high}, {@code severity/major});
 * the severity "feature" becomes the type {@code type:feature}, the others {@code type:bug}.
 * Tags are labels; the version an issue was fixed in (else its target version) becomes the
 * version. Private issues are restricted, private notes are left out, the time of a note is
 * its time spent.
 *
 * <p>Steps to reproduce and additional information go into the description under their own
 * headings; custom fields, platform, OS, product version and build, and reproducibility into a
 * table below it. The history comes from the issue history; "parent of" becomes a dependency
 * (the parent is blocked by the child), "duplicate of" a Duplicate link, "related to" a Relates
 * link. Issue numbers are the same in all projects, so an issue is referred to as #12.
 */
final class MantisSource implements Source {

    static final String TYPE_PREFIX = "type:";
    static final String PRIORITY_PREFIX = "priority/";
    static final String SEVERITY_PREFIX = "severity/";
    static final String COMPONENT_PREFIX = "component/";
    static final String FEATURE = "feature";
    /** The statuses of a default MantisBT from which an issue counts as closed. */
    private static final Set<String> CLOSED = Set.of("resolved", "closed");
    private static final int CLOSED_FROM = 80;
    private static final int PRIVATE = 50;

    private final MantisConnector.Api api;
    private final MantisConnector.Listed listed;
    private final Pattern attachments;
    private final Pattern issueLinks;
    private final Map<String, SourceUser> users = new HashMap<>();
    private final Map<Long, Issue> issues = new HashMap<>();
    /** The issue a file belongs to, by file id: needed to read it. */
    private final Map<String, Long> fileIssues = new HashMap<>();
    private final Map<Long, SourceIssue> completed = new HashMap<>();

    MantisSource(MantisConnector.Api api, MantisConnector.Listed listed) {
        this.api = api;
        this.listed = listed;
        String web = Pattern.quote(api.web.toString());
        this.attachments = Pattern.compile(web + "/file_download\\.php\\?file_id=(\\d+)(?:&[^\\s)\"'<>\\]]*)?");
        this.issueLinks = Pattern.compile("()" + web + "/view\\.php\\?id=(\\d+)");
    }

    static RepositoryInfo info(MantisConnector.Api api, MantisConnector.Listed l) {
        Project p = l.project();
        String description = p.description() == null || p.description().isBlank() ? null : p.description().strip();
        if (l.parents() != null) {
            description = "Subproject of " + l.parents() + (description == null ? "" : ". " + description);
        }
        return new RepositoryInfo(p.name(), description, isPrivate(p.viewState()),
                !Boolean.FALSE.equals(p.enabled()), -1,
                api.webUri("set_project.php", Map.of("project_id", String.valueOf(p.id()))).toString());
    }

    @Override
    public String kind() {
        return MantisConnector.KIND;
    }

    @Override
    public String displayName() {
        return "MantisBT";
    }

    @Override
    public String baseUrl() {
        return api.web.toString();
    }

    @Override
    public String webUrl() {
        return api.web.toString();
    }

    @Override
    public String path() {
        return listed.project().name();
    }

    @Override
    public String host() {
        return api.web.getHost();
    }

    /** Issue numbers are unique in a MantisBT, whatever the project. */
    @Override
    public String reference(String repository, long number) {
        return "#" + number;
    }

    @Override
    public Pattern issueLinks() {
        return issueLinks;
    }

    @Override
    public String issueUrl(String repository, long number) {
        return api.web + "/view.php?id=" + number;
    }

    @Override
    public Pattern attachmentLinks() {
        return attachments;
    }

    @Override
    public String attachmentUrl(String found) {
        return found;
    }

    @Override
    public void watch(BooleanSupplier cancelled, ReadOnlyHttp.Waits waits) {
        api.http.watch(cancelled, waits);
    }

    @Override
    public RepositoryInfo info() {
        return info(api, listed);
    }

    @Override
    public List<SourceLabel> labels() {
        Project p = listed.project();
        return p.categories() == null ? List.of() : p.categories().stream()
                .filter(c -> c.name() != null && !c.name().isBlank())
                .map(c -> new SourceLabel(COMPONENT_PREFIX + c.name(), "", null)).distinct().toList();
    }

    @Override
    public List<SourceMilestone> milestones() {
        Project p = listed.project();
        return p.versions() == null ? List.of() : p.versions().stream()
                .filter(v -> v.name() != null && !v.name().isBlank())
                .map(v -> new SourceMilestone(v.name(), blankToNull(v.description()),
                        Boolean.TRUE.equals(v.released()) ? date(v.timestamp()) : null,
                        Boolean.TRUE.equals(v.released()) || Boolean.TRUE.equals(v.obsolete())))
                .toList();
    }

    @Override
    public List<SourceIssue> issues() {
        issues.clear();
        completed.clear();
        List<SourceIssue> found = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        long projectId = listed.project().id();
        for (int page = 1; page < 1_000_000; page++) {
            Issues result = api.get("/issues", Map.of("project_id", projectId,
                    "page_size", MantisConnector.PAGE_SIZE, "page", page), Issues.class);
            List<Issue> list = result == null || result.issues() == null ? List.of() : result.issues();
            boolean news = false;
            for (Issue i : list) {
                if (i == null || i.id() == null || !seen.add(i.id())) {
                    continue;
                }
                news = true;
                // Only this project: MantisBT also lists the issues of its subprojects.
                if (i.project() == null || i.project().id() == null || i.project().id() == projectId) {
                    issues.put(i.id(), i);
                    found.add(issue(i));
                }
            }
            // Until an empty page (a server may give fewer than asked for). A page without new
            // issues means the page parameter is ignored.
            if (list.isEmpty() || !news) {
                break;
            }
        }
        return found;
    }

    private SourceIssue issue(Issue i) {
        Set<String> labels = new LinkedHashSet<>();
        labels.addAll(severityLabels(name(i.severity())));
        String priority = name(i.priority());
        if (priority != null && !priority.equalsIgnoreCase("none")) {
            labels.add(PRIORITY_PREFIX + priority);
        }
        if (i.category() != null && i.category().name() != null && !i.category().name().isBlank()) {
            labels.add(COMPONENT_PREFIX + i.category().name());
        }
        if (i.tags() != null) {
            i.tags().stream().filter(t -> t != null && t.name() != null && !t.name().isBlank())
                    .map(t -> t.name().strip()).forEach(labels::add);
        }
        boolean closed = isClosed(i.status());
        SourceUser assignee = user(i.handler());
        return new SourceIssue(String.valueOf(i.id()), i.id(), issueUrl(null, i.id()), user(i.reporter()),
                i.summary(), description(i), new ArrayList<>(labels), milestone(i),
                assignee == null ? List.of() : List.of(assignee), closed, closed ? closeReason(name(i.resolution())) : null,
                instant(i.createdAt()), instant(i.updatedAt()), null, date(i.dueDate()), -1, List.of(),
                isPrivate(i.viewState()));
    }

    /** The severity "feature" as the type Feature; the others as Bug, with the severity itself. */
    static List<String> severityLabels(String severity) {
        if (severity == null || severity.isBlank()) {
            return List.of();
        }
        if (severity.strip().equalsIgnoreCase(FEATURE)) {
            return List.of(TYPE_PREFIX + FEATURE);
        }
        return List.of(TYPE_PREFIX + "bug", SEVERITY_PREFIX + severity.strip());
    }

    private static String milestone(Issue i) {
        if (i.fixedInVersion() != null && i.fixedInVersion().name() != null && !i.fixedInVersion().name().isBlank()) {
            return i.fixedInVersion().name();
        }
        return i.targetVersion() == null ? null : blankToNull(i.targetVersion().name());
    }

    /** Description, steps to reproduce, additional information and a table of the other fields. */
    private static String description(Issue i) {
        List<String> parts = new ArrayList<>();
        String description = MantisText.toMarkdown(i.description());
        if (description != null) {
            parts.add(description);
        }
        String steps = MantisText.toMarkdown(i.stepsToReproduce());
        if (steps != null) {
            parts.add("### Steps to reproduce\n\n" + steps);
        }
        String additional = MantisText.toMarkdown(i.additionalInformation());
        if (additional != null) {
            parts.add("### Additional information\n\n" + additional);
        }
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] {"Product version", i.version() == null ? null : i.version().name()});
        rows.add(new String[] {"Product build", i.build()});
        rows.add(new String[] {"Platform", i.platform()});
        rows.add(new String[] {"OS", i.os()});
        rows.add(new String[] {"OS version", i.osBuild()});
        String reproducibility = name(i.reproducibility());
        if (reproducibility != null && !reproducibility.equalsIgnoreCase("have not tried")
                && !reproducibility.equalsIgnoreCase("N/A")) {
            rows.add(new String[] {"Reproducibility", label(i.reproducibility())});
        }
        if (i.customFields() != null) {
            for (CustomField f : i.customFields()) {
                if (f != null && f.field() != null && f.field().name() != null) {
                    rows.add(new String[] {f.field().name(), f.value()});
                }
            }
        }
        String table = MantisText.table(rows);
        if (table != null) {
            parts.add(table);
        }
        return parts.isEmpty() ? null : String.join("\n\n", parts);
    }

    static boolean isClosed(Value status) {
        if (status == null) {
            return false;
        }
        if (status.id() != null) {
            return status.id() >= CLOSED_FROM;
        }
        return isClosed(status.name());
    }

    /** A status as the history gives it: a name, or the number of the status. */
    static boolean isClosed(String status) {
        if (status == null) {
            return false;
        }
        String value = status.strip().toLowerCase(Locale.ROOT);
        if (value.chars().allMatch(Character::isDigit) && !value.isEmpty()) {
            return Integer.parseInt(value) >= CLOSED_FROM;
        }
        return CLOSED.contains(value);
    }

    /** fixed: completed; duplicate; everything else MantisBT closes with: not planned. */
    static CloseReason closeReason(String resolution) {
        if (resolution == null) {
            return CloseReason.COMPLETED;
        }
        String value = resolution.strip().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "fixed", "open", "reopened", "20", "10", "30" -> CloseReason.COMPLETED;
            case "duplicate", "60" -> CloseReason.DUPLICATE;
            default -> CloseReason.NOT_PLANNED;
        };
    }

    private static boolean isPrivate(Value viewState) {
        return viewState != null && (viewState.id() != null ? viewState.id() == PRIVATE
                : "private".equalsIgnoreCase(viewState.name()));
    }

    // --- details -----------------------------------------------------------------------------

    @Override
    public SourceDetails details(SourceIssue issue) {
        long id = issue.number();
        Issue full = optional(() -> {
            Issues found = api.get("/issues/" + id, Map.of(), Issues.class);
            return found == null || found.issues() == null || found.issues().isEmpty() ? null
                    : found.issues().getFirst();
        }, null);
        Issue i = full != null ? full : issues.get(id);
        if (i == null) {
            return new SourceDetails(List.of(), List.of(), List.of(), List.of(), List.of());
        }
        issues.put(id, i);

        List<SourceComment> comments = new ArrayList<>();
        Set<Long> noteFiles = new HashSet<>();
        if (i.notes() != null) {
            for (Note n : i.notes()) {
                if (n == null || n.id() == null) {
                    continue;
                }
                List<SourceAttachment> files = files(id, n.attachments());
                if (n.attachments() != null) {
                    n.attachments().stream().filter(f -> f != null && f.id() != null).forEach(f -> noteFiles.add(f.id()));
                }
                if (isPrivate(n.viewState())) {
                    continue;
                }
                String text = MantisText.toMarkdown(n.text());
                Integer minutes = minutes(n.timeTracking());
                if (text == null && files.isEmpty() && minutes == null) {
                    continue;
                }
                Instant created = instant(n.createdAt());
                comments.add(new SourceComment(String.valueOf(n.id()), user(n.reporter()), text == null ? "" : text,
                        created, instant(n.updatedAt()), files, minutes));
            }
        }
        List<File> own = i.attachments() == null ? List.of() : i.attachments().stream()
                .filter(f -> f != null && f.id() != null && !noteFiles.contains(f.id())).toList();

        List<SourceEvent> events = events(i);
        Instant closedAt = null;
        if (issue.closed()) {
            for (SourceEvent e : events) {
                if (e.kind() == Kind.CLOSED) {
                    closedAt = e.at();
                }
            }
        }
        SourceIssue base = full != null ? issue(full) : issue;
        completed.put(id, new SourceIssue(base.externalId(), base.number(), base.url(), base.author(), base.title(),
                base.body(), base.labels(), base.milestone(), base.assignees(), base.closed(), base.closeReason(),
                base.createdAt(), base.updatedAt(), closedAt, base.due(), comments.size(), files(id, own),
                base.restricted()));

        List<SourceDependency> blockedBy = new ArrayList<>();
        List<SourceLink> links = new ArrayList<>();
        if (i.relationships() != null) {
            for (Relationship r : i.relationships()) {
                if (r == null || r.issue() == null || r.issue().id() == null || r.type() == null) {
                    continue;
                }
                long other = r.issue().id();
                SourceRef ref = ref(r);
                switch (relation(r.type())) {
                    // Each side lists the relationship: added from one side only.
                    case "duplicate of" -> links.add(new SourceLink("Duplicate", ref));
                    case "related to" -> {
                        if (other > id) {
                            links.add(new SourceLink("Relates", ref));
                        }
                    }
                    case "parent of" -> blockedBy.add(new SourceDependency(ref, null, null));
                    default -> {
                        // has duplicate, child of: the other side adds them
                    }
                }
            }
        }
        return new SourceDetails(comments, events, blockedBy, List.of(), links);
    }

    /**
     * The kind of a relationship by its number, which is the same in every MantisBT version
     * (BUG_DUPLICATE … BUG_HAS_DUPLICATE); by its name (duplicate-of, "duplicate of") only
     * without a number.
     */
    static String relation(Value type) {
        if (type.id() != null) {
            return switch (type.id().intValue()) {
                case 0 -> "duplicate of";
                case 1 -> "related to";
                case 2 -> "parent of";
                case 3 -> "child of";
                case 4 -> "has duplicate";
                default -> "";
            };
        }
        String name = type.name() != null ? type.name() : type.label();
        return name == null ? "" : name.toLowerCase(Locale.ROOT).replace('-', ' ').replace('_', ' ').strip();
    }

    /** An issue a relationship points to: in this project, or in the project it is in. */
    private SourceRef ref(Relationship r) {
        long other = r.issue().id();
        if (issues.containsKey(other)) {
            return new SourceRef(null, other);
        }
        NamedRef project = r.issue().project();
        String name = project == null || project.name() == null ? null : project.name();
        return new SourceRef(name == null || name.equalsIgnoreCase(path()) ? null : name, other);
    }

    @Override
    public SourceIssue complete(SourceIssue issue, SourceDetails details) {
        SourceIssue found = completed.remove(issue.number());
        return found == null ? issue : found;
    }

    /** The time of a note: {@code {"duration": "1:30"}}, a duration text, or minutes. */
    static Integer minutes(JsonNode time) {
        if (time == null || time.isNull() || time.isMissingNode()) {
            return null;
        }
        JsonNode value = time.isObject() ? time.get("duration") : time;
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            int minutes = value.asInt();
            return minutes > 0 ? minutes : null;
        }
        String text = value.asString().strip();
        try {
            int colon = text.indexOf(':');
            int minutes = colon < 0 ? Integer.parseInt(text)
                    : Integer.parseInt(text.substring(0, colon)) * 60 + Integer.parseInt(text.substring(colon + 1));
            return minutes > 0 ? minutes : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<SourceAttachment> files(long issueId, List<File> files) {
        if (files == null) {
            return List.of();
        }
        List<SourceAttachment> result = new ArrayList<>();
        for (File f : files) {
            if (f == null || f.id() == null) {
                continue;
            }
            String key = String.valueOf(f.id());
            fileIssues.put(key, issueId);
            result.add(new SourceAttachment(key, f.filename(), f.size() == null ? -1 : f.size(),
                    api.web + "/file_download.php?file_id=" + f.id() + "&type=bug", instant(f.createdAt())));
        }
        return result;
    }

    /** Through the API, which returns the content in base64. */
    @Override
    public ReadOnlyHttp.Download download(SourceAttachment attachment, long maxBytes) throws IOException {
        if (attachment.size() > maxBytes) {
            throw new ReadOnlyHttp.TooLargeException(attachment.size());
        }
        Long issueId = fileIssues.get(attachment.key());
        if (issueId == null) {
            throw new IOException("file of an unknown issue");
        }
        Files found;
        try {
            found = api.get("/issues/" + issueId + "/files/" + attachment.key(), Map.of(), Files.class);
        } catch (ApiException e) {
            throw new IOException(e.getMessage());
        }
        File f = found == null || found.files() == null ? null : found.files().stream()
                .filter(x -> x != null && String.valueOf(x.id()).equals(attachment.key())).findFirst()
                .orElse(found.files().isEmpty() ? null : found.files().getFirst());
        if (f == null || f.content() == null) {
            throw new IOException("no content");
        }
        byte[] content;
        try {
            content = Base64.getMimeDecoder().decode(f.content());
        } catch (IllegalArgumentException e) {
            throw new IOException("invalid content");
        }
        if (content.length > maxBytes) {
            throw new ReadOnlyHttp.TooLargeException(content.length);
        }
        return new ReadOnlyHttp.Download(new ByteArrayInputStream(content), java.net.URI.create(attachment.url()),
                f.contentType(), content.length);
    }

    // --- history -----------------------------------------------------------------------------

    private List<SourceEvent> events(Issue i) {
        List<SourceEvent> events = new ArrayList<>();
        if (i.history() == null) {
            return events;
        }
        // The resolution set at a time says why the issue was closed then.
        Map<String, String> resolutions = new LinkedHashMap<>();
        for (HistoryEntry h : i.history()) {
            if (h != null && h.field() != null && "resolution".equals(h.field().name()) && h.createdAt() != null) {
                resolutions.put(h.createdAt(), text(h.newValue()));
            }
        }
        boolean fixedIn = i.fixedInVersion() != null && i.fixedInVersion().name() != null
                && !i.fixedInVersion().name().isBlank();
        for (HistoryEntry h : i.history()) {
            if (h == null || h.field() == null || h.field().name() == null) {
                continue;
            }
            Instant at = instant(h.createdAt());
            if (at == null) {
                continue;
            }
            SourceUser actor = user(h.user());
            String removed = text(h.oldValue());
            String added = text(h.newValue());
            switch (h.field().name()) {
                case "summary" -> events.add(new SourceEvent(Kind.RENAMED, actor, at, removed, added, null, null));
                case "priority" -> label(PRIORITY_PREFIX, none(removed), none(added), actor, at, events);
                case "category", "category_id" -> label(COMPONENT_PREFIX, removed, added, actor, at, events);
                case "severity" -> {
                    List<String> before = severityLabels(removed);
                    List<String> after = severityLabels(added);
                    before.stream().filter(l -> !after.contains(l)).forEach(l ->
                            events.add(new SourceEvent(Kind.LABEL_REMOVED, actor, at, null, l, null, null)));
                    after.stream().filter(l -> !before.contains(l)).forEach(l ->
                            events.add(new SourceEvent(Kind.LABEL_ADDED, actor, at, null, l, null, null)));
                }
                case "handler", "handler_id" -> {
                    SourceUser before = person(h.oldValue());
                    SourceUser after = person(h.newValue());
                    if (before != null) {
                        events.add(new SourceEvent(Kind.UNASSIGNED, actor, at, null, null, before, null));
                    }
                    if (after != null) {
                        events.add(new SourceEvent(Kind.ASSIGNED, actor, at, null, null, after, null));
                    }
                }
                case "fixed_in_version", "target_version" -> {
                    if (fixedIn == h.field().name().equals("fixed_in_version")) {
                        events.add(new SourceEvent(Kind.MILESTONE, actor, at, removed, added, null, null));
                    }
                }
                case "due_date" -> events.add(new SourceEvent(Kind.DUE_DATE, actor, at, dueText(h.oldValue()),
                        dueText(h.newValue()), null, null));
                case "status" -> {
                    boolean wasClosed = isClosed(removed);
                    boolean nowClosed = isClosed(added);
                    if (!wasClosed && nowClosed) {
                        events.add(new SourceEvent(Kind.CLOSED, actor, at, null, null, null,
                                closeReason(resolutions.getOrDefault(h.createdAt(), name(i.resolution())))));
                    } else if (wasClosed && !nowClosed) {
                        events.add(new SourceEvent(Kind.REOPENED, actor, at, null, null, null, null));
                    }
                }
                default -> {
                    // view state, reproducibility, platform, custom fields, …: not part of the history
                }
            }
        }
        return events;
    }

    private static String none(String priority) {
        return priority == null || priority.equalsIgnoreCase("none") || priority.equals("10") ? null : priority;
    }

    private static void label(String prefix, String removed, String added, SourceUser actor, Instant at,
            List<SourceEvent> events) {
        if (removed != null) {
            events.add(new SourceEvent(Kind.LABEL_REMOVED, actor, at, null, prefix + removed, null, null));
        }
        if (added != null) {
            events.add(new SourceEvent(Kind.LABEL_ADDED, actor, at, null, prefix + added, null, null));
        }
    }

    /** A value of the history: a text, a number, or an object with a name. */
    static String text(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return null;
        }
        if (value.isObject()) {
            JsonNode name = value.has("name") ? value.get("name") : value.get("label");
            return name == null || name.isNull() ? null : blankToNull(name.asString());
        }
        return blankToNull(value.asString());
    }

    /** A due date in the history: a date text, or seconds since 1970 (1 or 0: none). */
    private static String dueText(JsonNode value) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        if (text.chars().allMatch(Character::isDigit)) {
            long seconds = Long.parseLong(text);
            return seconds <= 1 ? null : Instant.ofEpochSecond(seconds).atOffset(ZoneOffset.UTC).toLocalDate().toString();
        }
        LocalDate date = date(text);
        return date == null ? null : date.toString();
    }

    // --- users -------------------------------------------------------------------------------

    private SourceUser person(JsonNode value) {
        if (value == null || !value.isObject() || !value.has("name")) {
            return null;
        }
        return user(new Person(value.has("id") ? value.get("id").asLong() : null, value.get("name").asString(),
                value.has("real_name") ? value.get("real_name").asString() : null,
                value.has("email") ? value.get("email").asString() : null));
    }

    /** A person by login; the real name and e-mail address as far as MantisBT shows them. */
    private SourceUser user(Person p) {
        if (p == null || p.name() == null || p.name().isBlank()) {
            return null;
        }
        String login = p.name().strip();
        SourceUser known = users.get(login.toLowerCase(Locale.ROOT));
        if (known != null && (known.email() != null || p.email() == null)) {
            return known;
        }
        String name = blankToNull(p.realName());
        String email = p.email() != null && p.email().contains("@") ? p.email().strip() : null;
        SourceUser user = new SourceUser(login, login, name == null ? login : name.strip(), email);
        users.put(login.toLowerCase(Locale.ROOT), user);
        return user;
    }

    // --- helpers -----------------------------------------------------------------------------

    private static String name(Value value) {
        return value == null ? null : blankToNull(value.name());
    }

    private static String label(Value value) {
        return value == null ? null : value.label() != null && !value.label().isBlank() ? value.label() : value.name();
    }

    /** What an issue may not show (403, 404): the fallback instead of failing. */
    private static <T> T optional(Supplier<T> get, T fallback) {
        try {
            return get.get();
        } catch (ApiException e) {
            if (e.status() == HttpStatus.NOT_FOUND || e.status() == HttpStatus.BAD_REQUEST) {
                return fallback;
            }
            throw e;
        }
    }

    /** MantisBT writes times with an offset: 2026-01-05T09:00:00+01:00. */
    static Instant instant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.strip()).toInstant();
        } catch (DateTimeParseException e) {
            try {
                return Instant.parse(value.strip());
            } catch (DateTimeParseException f) {
                return null;
            }
        }
    }

    private static LocalDate date(String value) {
        if (value == null || value.length() < 10) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.strip()).toLocalDate();
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(value.substring(0, 10));
            } catch (DateTimeParseException f) {
                return null;
            }
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
