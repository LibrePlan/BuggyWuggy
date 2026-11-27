/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.process;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.buggywuggy.process.ProcessDtos.DefinitionResponse;
import org.buggywuggy.process.ProcessDtos.DefinitionStep;
import org.buggywuggy.process.ProcessYaml.Node;
import org.buggywuggy.process.ProcessYaml.Scalar;
import org.buggywuggy.process.ProcessYaml.YamlProblem;

/**
 * The process file (docs/plan-process-templates.md, "The file"): reading it from YAML into a
 * {@link ProcessFile} with every problem found and its line, and writing a definition as YAML.
 * Only what the file itself says is checked here; users, groups and test cases are resolved by
 * {@link ProcessTemplateService} in a project.
 */
final class ProcessFiles {

    static final String FORMAT = "buggywuggy-process";
    static final int VERSION = 1;
    static final int MAX_STEPS = 100;
    static final int MAX_SUMMARY = 255;
    static final int MAX_NAME = 255;
    static final int MAX_DESCRIPTION = 100_000;

    private static final Set<String> FILE_FIELDS = Set.of("format", "version", "name", "description", "autoResolve",
            "steps");
    private static final Set<String> STEP_FIELDS = Set.of("key", "summary", "description", "assignee", "hidden",
            "duration", "test", "after");
    private static final Pattern DURATION = Pattern.compile("^(\\d{1,5})\\s*([hd])$");

    /** A problem in a file: the message key with its arguments; {@code line} null when unknown. */
    record FileProblem(Integer line, String code, List<Object> args) {

        static FileProblem of(Integer line, String code, Object... args) {
            return new FileProblem(line, code, List.of(args));
        }
    }

    /** {@code name} null for {@code INITIATOR} and {@code CHOSEN_AT_START}. */
    record Assignee(AssigneeKind kind, String name) {
    }

    /** {@code key}: as given, or made from the summary; {@code line}: where the step starts. */
    record FileStep(int line, String key, boolean keyGiven, String summary, String description, Assignee assignee,
            boolean hidden, Integer durationHours, String test, List<String> after) {
    }

    record ProcessFile(String name, String description, boolean autoResolve, List<FileStep> steps) {
    }

    /** The file, or null with the problems that make it unreadable; other problems are added to {@code problems}. */
    record Parsed(ProcessFile file, List<FileProblem> problems) {

        boolean valid() {
            return file != null && problems.isEmpty();
        }
    }

    private ProcessFiles() {
    }

    static Parsed parse(String yaml) {
        List<FileProblem> problems = new ArrayList<>();
        Node root;
        try {
            root = ProcessYaml.read(yaml);
        } catch (YamlProblem e) {
            problems.add(new FileProblem(e.line, e.code, List.of(e.args)));
            return new Parsed(null, problems);
        }
        if (!root.isMap()) {
            problems.add(FileProblem.of(root.line(), "process-file.not-a-process"));
            return new Parsed(null, problems);
        }
        Map<String, Node> fields = root.map();
        Node format = fields.get("format");
        Node version = fields.get("version");
        if (format == null || !FORMAT.equals(format.text())) {
            problems.add(FileProblem.of(format == null ? root.line() : format.line(), "process-file.format", FORMAT));
            return new Parsed(null, problems);
        }
        if (version == null || version.scalar() != Scalar.NUMBER || !String.valueOf(VERSION).equals(version.text())) {
            problems.add(FileProblem.of(version == null ? root.line() : version.line(), "process-file.version",
                    version == null ? "" : String.valueOf(version.text()), VERSION));
            return new Parsed(null, problems);
        }
        unknownFields(fields, FILE_FIELDS, problems);
        String name = text(fields.get("name"), "name", MAX_NAME, problems);
        String description = text(fields.get("description"), "description", MAX_DESCRIPTION, problems);
        boolean autoResolve = bool(fields.get("autoResolve"), "autoResolve", problems);

        Node stepsNode = fields.get("steps");
        List<FileStep> steps = new ArrayList<>();
        if (stepsNode == null || !stepsNode.isList() || stepsNode.list().isEmpty()) {
            problems.add(FileProblem.of(stepsNode == null ? root.line() : stepsNode.line(), "process-file.no-steps"));
        } else if (stepsNode.list().size() > MAX_STEPS) {
            problems.add(FileProblem.of(stepsNode.line(), "process-file.too-many-steps", MAX_STEPS));
        } else {
            for (Node s : stepsNode.list()) {
                FileStep step = step(s, problems);
                if (step != null) {
                    steps.add(step);
                }
            }
            assignKeys(steps, problems);
        }
        return new Parsed(new ProcessFile(name, description, autoResolve, steps), problems);
    }

    private static FileStep step(Node s, List<FileProblem> problems) {
        if (!s.isMap()) {
            problems.add(FileProblem.of(s.line(), "process-file.step-not-a-map"));
            return null;
        }
        Map<String, Node> f = s.map();
        unknownFields(f, STEP_FIELDS, problems);
        String key = text(f.get("key"), "key", StepKeys.MAX_LENGTH, problems);
        if (key != null && !StepKeys.valid(key)) {
            problems.add(FileProblem.of(f.get("key").line(), "process-file.key-invalid", key));
        }
        String summary = text(f.get("summary"), "summary", MAX_SUMMARY, problems);
        if (summary == null || summary.isBlank()) {
            problems.add(FileProblem.of(s.line(), "process-file.summary-required"));
            summary = "";
        }
        String description = text(f.get("description"), "description", MAX_DESCRIPTION, problems);
        Assignee assignee = assignee(f.get("assignee"), s.line(), problems);
        boolean hidden = bool(f.get("hidden"), "hidden", problems);
        Integer duration = duration(f.get("duration"), problems);
        String test = text(f.get("test"), "test", MAX_NAME, problems);
        List<String> after = after(f.get("after"), problems);
        return new FileStep(s.line(), key, key != null, summary.strip(), description, assignee, hidden, duration,
                test == null || test.isBlank() ? null : test.strip(), after);
    }

    /** Given keys must be unique; steps without one get a key made from the summary. */
    private static void assignKeys(List<FileStep> steps, List<FileProblem> problems) {
        Set<String> taken = new HashSet<>();
        for (FileStep s : steps) {
            if (s.keyGiven() && !taken.add(s.key())) {
                problems.add(FileProblem.of(s.line(), "process-file.key-duplicate", s.key()));
            }
        }
        for (int i = 0; i < steps.size(); i++) {
            FileStep s = steps.get(i);
            if (!s.keyGiven()) {
                String key = StepKeys.free(StepKeys.fromSummary(s.summary()), taken);
                taken.add(key);
                steps.set(i, new FileStep(s.line(), key, false, s.summary(), s.description(), s.assignee(),
                        s.hidden(), s.durationHours(), s.test(), s.after()));
            }
        }
        Set<String> keys = new HashSet<>();
        steps.forEach(s -> keys.add(s.key()));
        for (FileStep s : steps) {
            for (String after : s.after()) {
                if (after.equals(s.key())) {
                    problems.add(FileProblem.of(s.line(), "process-file.after-self", s.key()));
                } else if (!keys.contains(after)) {
                    problems.add(FileProblem.of(s.line(), "process-file.after-unknown", after));
                }
            }
        }
    }

    private static Assignee assignee(Node n, int stepLine, List<FileProblem> problems) {
        if (n == null) {
            problems.add(FileProblem.of(stepLine, "process-file.assignee-required"));
            return new Assignee(AssigneeKind.CHOSEN_AT_START, null);
        }
        if (n.scalar() == Scalar.TEXT) {
            switch (n.text().strip()) {
                case "initiator" -> {
                    return new Assignee(AssigneeKind.INITIATOR, null);
                }
                case "chosen-at-start" -> {
                    return new Assignee(AssigneeKind.CHOSEN_AT_START, null);
                }
                default -> {
                }
            }
        } else if (n.isMap() && n.map().size() == 1) {
            Map.Entry<String, Node> e = n.map().entrySet().iterator().next();
            Node value = e.getValue();
            boolean text = value.scalar() == Scalar.TEXT || value.scalar() == Scalar.NUMBER;
            AssigneeKind kind = switch (e.getKey()) {
                case "user" -> AssigneeKind.USER;
                case "group" -> AssigneeKind.GROUP;
                case "role" -> AssigneeKind.ROLE;
                default -> null;
            };
            if (text && !value.text().isBlank() && kind != null) {
                return new Assignee(kind, value.text().strip());
            }
        }
        problems.add(FileProblem.of(n.line(), "process-file.assignee-invalid"));
        return new Assignee(AssigneeKind.CHOSEN_AT_START, null);
    }

    private static Integer duration(Node n, List<FileProblem> problems) {
        if (n == null || n.scalar() == Scalar.NULL) {
            return null;
        }
        Matcher m = n.scalar() == Scalar.TEXT ? DURATION.matcher(n.text().strip()) : null;
        if (m == null || !m.matches()) {
            problems.add(FileProblem.of(n.line(), "process-file.duration-invalid", String.valueOf(n.text())));
            return null;
        }
        long hours = Long.parseLong(m.group(1)) * ("d".equals(m.group(2)) ? 24 : 1);
        if (hours < 1 || hours > ProcessDtos.MAX_DURATION_HOURS) {
            problems.add(FileProblem.of(n.line(), "process-file.duration-range", n.text().strip(),
                    ProcessDtos.MAX_DURATION_HOURS / 24));
            return null;
        }
        return (int) hours;
    }

    private static List<String> after(Node n, List<FileProblem> problems) {
        if (n == null || n.scalar() == Scalar.NULL) {
            return List.of();
        }
        List<Node> items = n.isList() ? n.list() : List.of(n);
        List<String> keys = new ArrayList<>();
        for (Node item : items) {
            if (item.scalar() == Scalar.TEXT || item.scalar() == Scalar.NUMBER) {
                if (!keys.contains(item.text().strip())) {
                    keys.add(item.text().strip());
                }
            } else {
                problems.add(FileProblem.of(item.line(), "process-file.field-type", "after", "text"));
            }
        }
        return keys;
    }

    private static void unknownFields(Map<String, Node> fields, Set<String> known, List<FileProblem> problems) {
        fields.forEach((name, node) -> {
            if (!known.contains(name)) {
                problems.add(FileProblem.of(node.line(), "process-file.unknown-field", name));
            }
        });
    }

    private static String text(Node n, String field, int max, List<FileProblem> problems) {
        if (n == null || n.scalar() == Scalar.NULL) {
            return null;
        }
        if (n.scalar() != Scalar.TEXT && n.scalar() != Scalar.NUMBER) {
            problems.add(FileProblem.of(n.line(), "process-file.field-type", field, "text"));
            return null;
        }
        if (n.text().length() > max) {
            problems.add(FileProblem.of(n.line(), "process-file.too-long", field, max));
            return null;
        }
        return n.text();
    }

    private static boolean bool(Node n, String field, List<FileProblem> problems) {
        if (n == null || n.scalar() == Scalar.NULL) {
            return false;
        }
        if (n.scalar() != Scalar.BOOLEAN) {
            problems.add(FileProblem.of(n.line(), "process-file.field-type", field, "true/false"));
            return false;
        }
        return Boolean.parseBoolean(n.text());
    }

    // --- writing -------------------------------------------------------------------------

    /** The definition as a process file; usernames, group and test case names instead of ids. */
    static String write(DefinitionResponse d) {
        Map<String, Object> file = new LinkedHashMap<>();
        file.put("format", FORMAT);
        file.put("version", VERSION);
        file.put("name", d.name());
        if (d.description() != null) {
            file.put("description", d.description());
        }
        file.put("autoResolve", d.autoResolve());
        List<Map<String, Object>> steps = new ArrayList<>();
        for (DefinitionStep s : d.steps()) {
            Map<String, Object> step = new LinkedHashMap<>();
            step.put("key", s.key());
            step.put("summary", s.summary());
            if (s.description() != null) {
                step.put("description", s.description());
            }
            step.put("assignee", switch (s.assigneeKind()) {
                case USER -> s.user() == null ? "chosen-at-start" : Map.of("user", s.user().username());
                case GROUP -> s.group() == null ? "chosen-at-start" : Map.of("group", s.group().name());
                case ROLE -> s.role() == null ? "chosen-at-start" : Map.of("role", s.role().name());
                case INITIATOR -> "initiator";
                case CHOSEN_AT_START -> "chosen-at-start";
            });
            step.put("hidden", s.hidden());
            if (s.durationHours() != null) {
                step.put("duration", formatDuration(s.durationHours()));
            }
            if (s.testCase() != null) {
                step.put("test", s.testCase().name());
            }
            step.put("after", s.waitsFor().stream().map(i -> d.steps().get(i).key()).toList());
            steps.add(step);
        }
        file.put("steps", steps);
        return ProcessYaml.write(file);
    }

    static String formatDuration(int hours) {
        return hours % 24 == 0 ? hours / 24 + "d" : hours + "h";
    }
}
