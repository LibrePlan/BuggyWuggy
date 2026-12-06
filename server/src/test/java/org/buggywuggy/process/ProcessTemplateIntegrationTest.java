package org.buggywuggy.process;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.json.JsonMapper;

/** Export and import of process definitions as YAML, and the template library (docs/plan-process-templates.md). */
class ProcessTemplateIntegrationTest extends IssueTestSupport {

    @Autowired
    JsonMapper json;

    @Autowired
    ProcessTemplateLibrary library;

    private ApiClient admin;
    private long devId;
    private long finance;

    @BeforeEach
    void setUp() {
        jdbc.update("delete from process_template");
        jdbc.update("delete from application_setting where key = 'process-templates.hidden'");
        admin = setupAndLoginAdmin();
        createProject(admin, "PR", "Processes");
        createProject(admin, "OT", "Other");
        devId = createUser(admin, "dev", "dev-password-1234");
        long developers = roleId("Developers");
        admin.put("/api/v1/projects/PR/roles/" + developers + "/users/" + devId, null);
        admin.put("/api/v1/projects/OT/roles/" + developers + "/users/" + devId, null);
        finance = ((Number) admin.post("/api/v1/admin/groups", """
                {"name": "Finance"}""").json("$.id")).longValue();
        admin.put("/api/v1/admin/groups/" + finance + "/members/" + devId, null);
        for (String project : List.of("PR", "OT")) {
            jdbc.update("""
                    insert into test_case (project_id, name, created_at, updated_at)
                    select id, 'Login test', now(), now() from project where key = ?""", project);
        }
    }

    private static final String FILE = """
            format: buggywuggy-process
            version: 1
            name: Onboarding
            description: For new colleagues.
            autoResolve: true
            steps:
              - key: account
                summary: Create the account
                assignee: { group: Finance }
                duration: 8h
              - key: laptop
                summary: Prepare the laptop
                assignee: { user: dev }
                duration: 2d
              - summary: Introduction meeting
                assignee: chosen-at-start
                after: [account, laptop]
              - key: check
                summary: Check the access
                description: |
                  Log in and open every system.
                assignee: initiator
                test: Login test
                hidden: true
                after: [introduction-meeting]
            """;

    private String body(String yaml, Long targetId, boolean missingAsChosenAtStart) {
        return json.writeValueAsString(Map.of("yaml", yaml, "missingAsChosenAtStart", missingAsChosenAtStart))
                .replaceFirst("\\{", targetId == null ? "{" : "{\"targetId\": " + targetId + ", ");
    }

    private ApiClient.Response check(String project, String yaml, Long targetId) {
        var response = admin.post("/api/v1/projects/" + project + "/process-definitions/import/check",
                body(yaml, targetId, false));
        assertThat(response.status()).as(response.toString()).isEqualTo(200);
        return response;
    }

    private long importNew(String project, String yaml) {
        var response = admin.post("/api/v1/projects/" + project + "/process-definitions/import", body(yaml, null, false));
        assertThat(response.status()).as(response.toString()).isEqualTo(201);
        return ((Number) response.json("$.id")).longValue();
    }

    private String export(String project, long id) {
        var response = admin.download("/api/v1/projects/" + project + "/process-definitions/" + id + "/export");
        assertThat(response.status()).isEqualTo(200);
        return new String(response.body(), java.nio.charset.StandardCharsets.UTF_8);
    }

    // --- export and import -----------------------------------------------------------------

    @Test
    void anExportImportsAgainWithoutChangesAndHoldsNoIds() {
        long id = importNew("PR", FILE);
        var definition = admin.get("/api/v1/projects/PR/process-definitions/" + id);
        assertThat((List<String>) definition.json("$.steps[*].key"))
                .containsExactly("account", "laptop", "introduction-meeting", "check");
        assertThat((List<Integer>) definition.json("$.steps[2].waitsFor")).containsExactly(0, 1);
        assertThat((Integer) definition.json("$.steps[1].durationHours")).isEqualTo(48);
        assertThat((String) definition.json("$.steps[3].testCase.name")).isEqualTo("Login test");

        var download = admin.download("/api/v1/projects/PR/process-definitions/" + id + "/export");
        assertThat(download.header("Content-Disposition")).contains("onboarding.process.yaml");
        String yaml = export("PR", id);
        assertThat(yaml).contains("user: dev", "group: Finance", "test: Login test", "duration: 2d", "duration: 8h",
                "after:", "- introduction-meeting").doesNotContain("id:", "Id", String.valueOf(devId) + "\n");

        var check = check("PR", yaml, id);
        assertThat((Boolean) check.json("$.valid")).isTrue();
        assertThat((List<?>) check.json("$.changes.added")).isEmpty();
        assertThat((List<?>) check.json("$.changes.removed")).isEmpty();
        assertThat((List<?>) check.json("$.changes.changed")).as(check.toString()).isEmpty();
        assertThat((List<?>) check.json("$.changes.definitionFields")).isEmpty();

        var replaced = admin.put("/api/v1/projects/PR/process-definitions/" + id + "/import", body(yaml, null, false));
        assertThat(replaced.status()).as(replaced.toString()).isEqualTo(200);
        assertThat(export("PR", id)).isEqualTo(yaml);
    }

    @Test
    void aStepAddedAtTheTopKeepsTheDependenciesAndAChangedSummaryIsAChange() {
        long id = importNew("PR", FILE);
        String edited = export("PR", id)
                .replace("steps:\n", "steps:\n  - key: contract\n    summary: Sign the contract\n    assignee: initiator\n")
                .replace("summary: Prepare the laptop", "summary: Prepare laptop and phone");
        var check = check("PR", edited, id);
        assertThat((Boolean) check.json("$.valid")).as(check.toString()).isTrue();
        assertThat((List<String>) check.json("$.changes.added")).containsExactly("contract");
        assertThat((List<String>) check.json("$.changes.removed")).isEmpty();
        assertThat((List<String>) check.json("$.changes.changed[*].key")).containsExactly("laptop");
        assertThat((List<String>) check.json("$.changes.changed[0].fields")).containsExactly("summary");

        admin.put("/api/v1/projects/PR/process-definitions/" + id + "/import", body(edited, null, false));
        var definition = admin.get("/api/v1/projects/PR/process-definitions/" + id);
        assertThat((List<String>) definition.json("$.steps[*].key"))
                .containsExactly("contract", "account", "laptop", "introduction-meeting", "check");
        assertThat((List<Integer>) definition.json("$.steps[3].waitsFor")).containsExactly(1, 2);
        assertThat((List<Integer>) definition.json("$.steps[4].waitsFor")).containsExactly(3);
    }

    @Test
    void keysAreMadeFromSummariesAndAFileGoesToAnotherProject() {
        String yaml = """
                format: buggywuggy-process
                version: 1
                name: Twice
                steps:
                  - summary: Één review
                    assignee: initiator
                  - summary: Één review
                    assignee: initiator
                """;
        long id = importNew("OT", yaml);
        assertThat((List<String>) admin.get("/api/v1/projects/OT/process-definitions/" + id).json("$.steps[*].key"))
                .containsExactly("een-review", "een-review-2");

        importNew("OT", FILE);
        var taken = check("OT", FILE, null);
        assertThat((List<String>) taken.json("$.problems[*].code")).containsExactly("process-definition.name-taken");
    }

    @Test
    void everyProblemIsReportedWithItsLine() {
        String yaml = """
                format: buggywuggy-process
                version: 1
                name: Broken
                colour: red
                steps:
                  - key: a
                    summary: First
                    assignee: { user: nobody }
                    duration: 3 weeks
                  - key: a
                    summary: Second
                    assignee: somebody
                    after: [b, a]
                    hiden: true
                  - key: Bad_Key
                    summary: Third
                    assignee: { group: Nobody }
                    test: No such test
                """;
        var check = check("PR", yaml, null);
        assertThat((Boolean) check.json("$.valid")).isFalse();
        List<Map<String, Object>> problems = check.json("$.problems");
        assertThat(problems).extracting(p -> p.get("line") + " " + p.get("code")).containsExactlyInAnyOrder(
                "4 process-file.unknown-field",
                "9 process-file.duration-invalid",
                "12 process-file.assignee-invalid",
                "14 process-file.unknown-field",
                "15 process-file.key-invalid",
                "10 process-file.key-duplicate",
                "10 process-file.after-unknown",
                "10 process-file.after-self",
                "6 process-file.user-unknown",
                "15 process-file.group-unknown",
                "15 process-file.test-unknown");
        assertThat(problems).allSatisfy(p -> assertThat((String) p.get("message")).isNotBlank());

        // The checks of the edit page, after the file is in order: a loop, on the line of its step.
        var loop = check("PR", """
                format: buggywuggy-process
                version: 1
                name: Loop
                steps:
                  - summary: Start
                    assignee: initiator
                  - key: x
                    summary: X
                    assignee: initiator
                    after: [y]
                  - key: y
                    summary: Y
                    assignee: initiator
                    after: [x]
                """, null);
        assertThat((List<String>) loop.json("$.problems[*].code")).containsExactly("process-definition.loop");
        assertThat((List<Integer>) loop.json("$.problems[*].line")).containsExactly(7);

        var refused = admin.post("/api/v1/projects/PR/process-definitions/import", body(yaml, null, false));
        assertThat(refused.status()).isEqualTo(400);
        assertThat((String) refused.json("$.code")).isEqualTo("process-import.invalid");
    }

    @Test
    void missingReferencesCanBecomeChosenAtStart() {
        String foreign = FILE.replace("user: dev", "user: piet").replace("group: Finance", "group: Inkoop")
                .replace("test: Login test", "test: Andere test");
        var refused = check("PR", foreign, null);
        assertThat((List<String>) refused.json("$.problems[*].code")).containsExactly("process-file.group-unknown",
                "process-file.user-unknown", "process-file.test-unknown");

        var check = admin.post("/api/v1/projects/PR/process-definitions/import/check", body(foreign, null, true));
        assertThat((Boolean) check.json("$.valid")).as(check.toString()).isTrue();
        assertThat((List<String>) check.json("$.chosenAtStart")).containsExactly("account", "laptop");
        assertThat((List<String>) check.json("$.testsLeftOut")).containsExactly("check");
        var imported = admin.post("/api/v1/projects/PR/process-definitions/import", body(foreign, null, true));
        assertThat(imported.status()).as(imported.toString()).isEqualTo(201);
        assertThat((List<String>) imported.json("$.steps[*].assigneeKind"))
                .containsExactly("CHOSEN_AT_START", "CHOSEN_AT_START", "CHOSEN_AT_START", "INITIATOR");
    }

    @Test
    void runningProcessesKeepTheirSteps() {
        long id = importNew("PR", FILE.replace("assignee: { user: dev }", "assignee: initiator")
                .replace("assignee: chosen-at-start", "assignee: initiator"));
        var run = admin.post("/api/v1/issues", """
                {"project": "PR", "issueTypeId": %d, "summary": "Run", "processDefinitionId": %d}"""
                .formatted(typeId("Process"), id));
        assertThat(run.status()).as(run.toString()).isEqualTo(201);
        String key = run.json("$.key");
        var check = check("PR", """
                format: buggywuggy-process
                version: 1
                name: ignored when replacing
                steps:
                  - summary: Only one step now
                    assignee: initiator
                """, id);
        assertThat((Integer) check.json("$.activeRuns")).isEqualTo(1);
        assertThat((String) check.json("$.name")).isEqualTo("Onboarding");
        assertThat((List<String>) check.json("$.changes.removed")).hasSize(4);

        admin.put("/api/v1/projects/PR/process-definitions/" + id + "/import", body("""
                format: buggywuggy-process
                version: 1
                steps:
                  - summary: Only one step now
                    assignee: initiator
                """, null, false));
        assertThat((List<?>) admin.get("/api/v1/issues/" + key + "/process").json("$.steps")).hasSize(4);
        assertThat((String) admin.get("/api/v1/projects/PR/process-definitions/" + id).json("$.name"))
                .isEqualTo("Onboarding");
    }

    @Test
    void dangerousYamlIsRefusedBeforeItIsBuilt() {
        assertThat(codes(check("PR", "format: buggywuggy-process\nversion: 1\nname: !!java.io.File /etc\n", null)))
                .containsExactly("process-file.tag");
        assertThat(codes(check("PR", """
                format: buggywuggy-process
                version: 1
                name: Aliases
                steps:
                  - &s {summary: A, assignee: initiator}
                  - *s
                """, null))).containsExactly("process-file.anchor");
        assertThat(codes(check("PR", "format: buggywuggy-process\nversion: 1\n---\nname: two\n", null)))
                .containsExactly("process-file.more-documents");
        assertThat(codes(check("PR", "format: buggywuggy-process\nversion: 1\nname: x\nname: y\n", null)))
                .containsExactly("process-file.syntax");
        assertThat(codes(check("PR", "format: buggywuggy-process\nversion: 1\ndescription: \""
                + "x".repeat(1_000_001) + "\"\n", null))).containsExactly("process-file.too-large");
        assertThat(codes(check("PR", "a: " + "[".repeat(50) + "]".repeat(50), null)))
                .containsExactly("process-file.syntax");
        assertThat(codes(check("PR", "format: something-else\nversion: 1\n", null))).containsExactly("process-file.format");
        assertThat(codes(check("PR", "format: buggywuggy-process\nversion: 2\n", null)))
                .containsExactly("process-file.version");
    }

    @Test
    void onlyThoseWhoManageProcesses() {
        long id = importNew("PR", FILE);
        ApiClient dev = loginAs("dev", "dev-password-1234");
        assertThat(dev.download("/api/v1/projects/PR/process-definitions/" + id + "/export").status()).isEqualTo(403);
        assertThat(dev.post("/api/v1/projects/PR/process-definitions/import/check", body(FILE, null, false)).status())
                .isEqualTo(403);
        assertThat(dev.get("/api/v1/process-templates").status()).isEqualTo(403);
        assertThat(dev.post("/api/v1/admin/process-templates", "{}").status()).isEqualTo(403);
        jdbc.update("update project set archived = true where key = 'PR'");
        assertThat(admin.post("/api/v1/projects/PR/process-definitions/import", body(FILE.replace("Onboarding", "New"),
                null, false)).status()).isEqualTo(409);
        jdbc.update("update project set archived = false where key = 'PR'");
    }

    // --- library ---------------------------------------------------------------------------

    @Test
    void shippedTemplatesAreValidAndTheSameInEveryLanguage() {
        var shipped = library.shipped();
        assertThat(shipped.keySet()).containsExactly("change-request", "employee-leaving", "new-employee",
                "purchase-request", "release");
        for (var versions : shipped.values()) {
            assertThat(versions.keySet()).containsExactlyInAnyOrder("de", "en", "es", "fr", "it", "nl", "pt", "uk");
            var en = versions.get("en").file();
            for (var language : versions.keySet()) {
                var other = versions.get(language).file();
                assertThat(other.autoResolve()).as(language).isEqualTo(en.autoResolve());
                assertThat(other.steps()).as(language).hasSameSizeAs(en.steps());
                for (int i = 0; i < en.steps().size(); i++) {
                    var a = en.steps().get(i);
                    var b = other.steps().get(i);
                    assertThat(List.of(b.key(), b.assignee(), b.hidden(), String.valueOf(b.durationHours()), b.after()))
                            .as(language + "/" + versions.get("en").id() + " step " + a.key())
                            .isEqualTo(List.of(a.key(), a.assignee(), a.hidden(), String.valueOf(a.durationHours()),
                                    a.after()));
                }
            }
        }
        // Every one of them can be used in a project of a new installation, without anything to resolve.
        for (var versions : shipped.values()) {
            for (var t : versions.values()) {
                var check = check("OT", t.yaml(), null);
                assertThat((Boolean) check.json("$.valid")).as(t.language() + "/" + t.id() + " " + check).isTrue();
            }
        }
    }

    @Test
    void theLibraryShowsTemplatesInTheUsersLanguage() {
        assertThat((List<String>) admin.get("/api/v1/process-templates").json("$[?(@.source == 'SHIPPED')].name"))
                .contains("New employee", "Release");
        jdbc.update("update user_account set locale = 'nl-BE' where username = ?", ADMIN);
        assertThat((List<String>) admin.get("/api/v1/process-templates").json("$[*].name"))
                .contains("Nieuwe medewerker", "Inkoopaanvraag");
        assertThat((String) admin.get("/api/v1/process-templates/shipped/new-employee").json("$.yaml"))
                .contains("name: Nieuwe medewerker");
        jdbc.update("update user_account set locale = 'de' where username = ?", ADMIN);
        assertThat((String) admin.get("/api/v1/process-templates/shipped/new-employee").json("$.name"))
                .isEqualTo("Neuer Mitarbeiter");
        // A language without templates of its own gets the English ones.
        jdbc.update("update user_account set locale = 'sv' where username = ?", ADMIN);
        assertThat((String) admin.get("/api/v1/process-templates/shipped/new-employee").json("$.name"))
                .isEqualTo("New employee");
        jdbc.update("update user_account set locale = null where username = ?", ADMIN);

        // Hidden: still listed for administrators, not for others.
        assertThat(admin.post("/api/v1/admin/process-templates/shipped/release/hide", null).status()).isEqualTo(204);
        assertThat((List<Boolean>) admin.get("/api/v1/process-templates").json("$[?(@.id == 'release')].hidden"))
                .containsExactly(true);
        long processCreators = roleId("Administrators");
        admin.put("/api/v1/projects/OT/roles/" + processCreators + "/users/" + devId, null);
        ApiClient dev = loginAs("dev", "dev-password-1234");
        assertThat((List<String>) dev.get("/api/v1/process-templates").json("$[*].id")).doesNotContain("release");
        assertThat(dev.get("/api/v1/process-templates/shipped/release").status()).isEqualTo(404);
        admin.post("/api/v1/admin/process-templates/shipped/release/show", null);
        assertThat((List<String>) dev.get("/api/v1/process-templates").json("$[*].id")).contains("release");
    }

    @Test
    void ownTemplatesAndSaveAsTemplate() {
        var created = admin.post("/api/v1/admin/process-templates", json.writeValueAsString(Map.of("yaml", FILE,
                "language", "en")));
        assertThat(created.status()).as(created.toString()).isEqualTo(201);
        String id = created.json("$.id");
        assertThat((List<String>) created.json("$.steps")).hasSize(4);
        assertThat(admin.post("/api/v1/admin/process-templates", json.writeValueAsString(Map.of("yaml", FILE,
                "language", "en"))).status()).isEqualTo(409);
        assertThat(admin.post("/api/v1/admin/process-templates", json.writeValueAsString(Map.of("yaml", "steps: 1",
                "language", "en"))).status()).isEqualTo(400);
        var updated = admin.put("/api/v1/admin/process-templates/" + id, json.writeValueAsString(Map.of("yaml",
                FILE.replace("name: Onboarding", "name: Inwerken"), "language", "nl")));
        assertThat((String) updated.json("$.name")).isEqualTo("Inwerken");
        assertThat((String) admin.get("/api/v1/process-templates/own/" + id).json("$.yaml")).contains("Inwerken");

        long definition = importNew("PR", FILE);
        var saved = admin.post("/api/v1/admin/process-templates/from-definition", """
                {"projectKey": "PR", "definitionId": %d, "language": "en"}""".formatted(definition));
        assertThat(saved.status()).as(saved.toString()).isEqualTo(201);
        assertThat((String) saved.json("$.name")).isEqualTo("Onboarding");

        assertThat(admin.delete("/api/v1/admin/process-templates/" + id).status()).isEqualTo(204);
        assertThat(admin.get("/api/v1/process-templates/own/" + id).status()).isEqualTo(404);
    }

    private static List<String> codes(ApiClient.Response check) {
        return check.json("$.problems[*].code");
    }
}
