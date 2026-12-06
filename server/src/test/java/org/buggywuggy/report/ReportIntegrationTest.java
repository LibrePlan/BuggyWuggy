/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * Reports as PDF and ODT (docs/plan-reports.md) through the API: every report, and that a
 * report holds exactly what its user may see. The admin is administrator of RP (sees restricted
 * issues, budget manager); vic only has the role Users.
 */
@TestPropertySource(properties = "buggywuggy.reports.max-issues=5")
class ReportIntegrationTest extends IssueTestSupport {

    private static final String ODT = "application/vnd.oasis.opendocument.text";

    private ApiClient admin;
    private ApiClient vic;
    private long vicId;
    private long versionId;
    private long testCaseId;
    private String open;
    private String secret;
    private String run;

    private void setUp() {
        admin = setupAndLoginAdmin();
        createProject(admin, "RP", "Report project");
        vicId = createUser(admin, "vic", "vic-password-1234");
        vic = loginAs("vic", "vic-password-1234");

        var version = admin.post("/api/v1/projects/RP/versions", "{\"name\": \"1.0\"}");
        assertThat(version.status()).as(version.toString()).isEqualTo(201);
        versionId = ((Number) version.json("$.id")).longValue();

        open = createIssue(admin, "RP", "Bug", "Звіт: crash on start");
        secret = createIssue(admin, "RP", "Task", "Secret plan");
        for (String key : List.of(open, secret)) {
            assertThat(admin.patch("/api/v1/issues/" + key, "{\"fixVersionIds\": [" + versionId + "]}").status())
                    .isEqualTo(200);
        }
        assertThat(admin.put("/api/v1/issues/" + secret + "/restriction", "{\"restricted\": true}").status())
                .isEqualTo(200);
        assertThat(admin.patch("/api/v1/issues/" + open, """
                {"description": "Steps:\\n\\n- [x] open the **shop**\\n- [ ] see it crash"}""").status()).isEqualTo(200);

        var testCase = admin.post("/api/v1/projects/RP/test-cases", """
                {"name": "Login", "steps": [{"action": "Open the login page", "expectedResult": "The form shows"},
                 {"action": "Log in as **admin**", "expectedResult": "The start page shows"}]}""");
        assertThat(testCase.status()).as(testCase.toString()).isEqualTo(201);
        testCaseId = ((Number) testCase.json("$.id")).longValue();
        var created = admin.post("/api/v1/issues", """
                {"project": "RP", "issueTypeId": %d, "summary": "Test: login", "testCaseId": %d}"""
                .formatted(typeId("Test"), testCaseId));
        assertThat(created.status()).as(created.toString()).isEqualTo(201);
        run = created.json("$.key");
        List<Integer> steps = admin.get("/api/v1/issues/" + run + "/test-steps").json("$.steps[*].id");
        admin.put("/api/v1/issues/" + run + "/test-steps/" + steps.get(0), "{\"result\": \"PASSED\"}");
        admin.put("/api/v1/issues/" + run + "/test-steps/" + steps.get(1),
                "{\"result\": \"FAILED\", \"note\": \"Wrong password message\"}");

        long adminId = jdbc.queryForObject("select id from user_account where username = ?", Long.class, ADMIN);
        assertThat(admin.put("/api/v1/projects/RP/cost-rates/" + adminId, "{\"hourlyRate\": 80}").status()).isEqualTo(204);
        assertThat(admin.post("/api/v1/issues/" + open + "/comments",
                "{\"body\": \"Looked into it\", \"timeSpentMinutes\": 90}").status()).isEqualTo(201);
        assertThat(admin.post("/api/v1/issues/" + secret + "/comments",
                "{\"body\": \"Planned\", \"timeSpentMinutes\": 600}").status()).isEqualTo(201);
    }

    private static String pdfText(ApiClient.Download download) {
        assertThat(download.status()).as(new String(download.body(), StandardCharsets.UTF_8)).isEqualTo(200);
        assertThat(download.header("Content-Type")).isEqualTo("application/pdf");
        try (PDDocument doc = Loader.loadPDF(download.body())) {
            return new PDFTextStripper().getText(doc);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String odtContent(ApiClient.Download download) {
        assertThat(download.status()).as(new String(download.body(), StandardCharsets.UTF_8)).isEqualTo(200);
        assertThat(download.header("Content-Type")).isEqualTo(ODT);
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(download.body()))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                if (entry.getName().equals("content.xml")) {
                    return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        throw new AssertionError("no content.xml");
    }

    @Test
    void testScriptReportAndOverview() {
        setUp();
        var script = admin.download("/api/v1/projects/RP/test-cases/" + testCaseId + "/report?format=PDF");
        assertThat(script.header("Content-Disposition")).contains("attachment", "RP-test-Login-", ".pdf");
        assertThat(pdfText(script)).contains("Test script: Login", "Open the login page", "The form shows",
                "Log in as admin", "Tester", "Signature", "Report project (RP)", "Page 1 of");
        assertThat(odtContent(vic.download("/api/v1/projects/RP/test-cases/" + testCaseId + "/report?format=ODT")))
                .contains("Test script: Login", "draw:rect");

        String report = pdfText(admin.download("/api/v1/issues/" + run + "/report?format=PDF"));
        assertThat(report).contains("Test report: " + run, "Wrong password", "Passed", "Failed",
                "Passed: 1 · failed: 1 · not run: 0");
        // The same issue as an ordinary issue report.
        assertThat(pdfText(admin.download("/api/v1/issues/" + run + "/report?format=PDF&kind=issue")))
                .doesNotContain("Test report");

        String overview = pdfText(admin.download("/api/v1/projects/RP/reports/tests?format=PDF"));
        assertThat(overview).contains("Test overview", "Login", run);
        // Dutch, for whoever asks for it.
        assertThat(pdfText(admin.withAcceptLanguage("nl").download("/api/v1/projects/RP/reports/tests?format=PDF")))
                .contains("Testoverzicht", "Pagina 1 van");
    }

    @Test
    void issueListAndIssueShowOnlyWhatTheUserMaySee() {
        setUp();
        String query = """
                {"query": {"projectIds": [%d]}, "columns": ["KEY", "SUMMARY", "STATUS"], "title": "All of RP",
                 "filterText": "Project: RP"}""".formatted(projectId());
        String forAdmin = pdfText(admin.postDownload("/api/v1/issues/search/report?format=PDF", query));
        assertThat(forAdmin).contains("All of RP", "Filter: Project: RP", "Secret plan", "Звіт: crash on start");
        String forVic = pdfText(vic.postDownload("/api/v1/issues/search/report?format=PDF", query));
        assertThat(forVic).contains("Звіт: crash on start").doesNotContain("Secret plan");

        // The issue report has the description with its task list, and the comment with its time.
        String issue = odtContent(admin.download("/api/v1/issues/" + open + "/report?format=ODT&history=true"));
        assertThat(issue).contains("Звіт: crash on start", "draw:rect", "Looked into it", "1h 30m", "History");
        assertThat(vic.download("/api/v1/issues/" + secret + "/report?format=PDF").status()).isEqualTo(404);

        // More issues than the limit (5): refused, with the numbers.
        for (int i = 0; i < 4; i++) {
            createIssue(admin, "RP", "Task", "More " + i);
        }
        var tooMany = admin.postDownload("/api/v1/issues/search/report?format=PDF", query);
        assertThat(tooMany.status()).isEqualTo(400);
        assertThat(new String(tooMany.body(), StandardCharsets.UTF_8)).contains("7 issues", "at most 5");
        assertThat(admin.get("/api/v1/reports/limits").<Integer>json("$.maxIssues")).isEqualTo(5);
    }

    @Test
    void timeShowsHoursToEveryoneAndCostsToBudgetManagers() {
        setUp();
        String period = "from=2000-01-01&to=2100-01-01";
        String forVic = pdfText(vic.download("/api/v1/projects/RP/reports/time?format=PDF&" + period));
        assertThat(forVic).contains("Time spent", "1.50", open).doesNotContain(secret, "€");
        assertThat(vic.download("/api/v1/projects/RP/reports/time?format=PDF&costs=true&" + period).status())
                .isEqualTo(403);
        String forAdmin = pdfText(admin.download("/api/v1/projects/RP/reports/time?format=PDF&costs=true&per=DAY&"
                + period));
        assertThat(forAdmin).contains("11.50", open, secret, "Cost", "Per day");
        assertThat(admin.download("/api/v1/projects/RP/reports/time?format=PDF&from=2026-02-01&to=2026-01-01")
                .status()).isEqualTo(400);
        assertThat(pdfText(vic.download("/api/v1/projects/RP/reports/time?format=PDF&user=" + vicId + "&" + period)))
                .contains("No time was booked");
    }

    @Test
    void releaseNotesLeaveOutRestrictedIssuesByDefault() {
        setUp();
        String path = "/api/v1/projects/RP/versions/" + versionId + "/release-notes?format=PDF";
        assertThat(pdfText(admin.download(path))).contains("Release notes 1.0", "Звіт: crash on start",
                "Only issues everyone").doesNotContain("Secret plan");
        assertThat(pdfText(admin.download(path + "&public=false&descriptions=true")))
                .contains("Secret plan", "see it crash");
        assertThat(pdfText(vic.download(path + "&public=false"))).doesNotContain("Secret plan");
        assertThat(admin.download("/api/v1/projects/RP/versions/999999/release-notes?format=PDF").status())
                .isEqualTo(404);
    }

    @Test
    void aNewInstallationHasTheBuggyWuggyLogoAndName() {
        setUp();
        var branding = admin.get("/api/v1/admin/reports");
        assertThat(branding.<String>json("$.organisation")).isEqualTo("BuggyWuggy");
        assertThat(branding.<Boolean>json("$.logo")).isTrue();
        assertThat(branding.<Boolean>json("$.logoDefault")).isTrue();
        var sample = admin.download("/api/v1/admin/reports/sample?format=PDF");
        assertThat(pdfText(sample)).contains("BuggyWuggy", "Made with BuggyWuggy, open source software · buggywuggy.org");
        assertThat(images(sample)).isEqualTo(1);
        assertThat(admin.download("/api/v1/admin/reports/logo").header("Content-Type")).isEqualTo("image/png");

        // Removed: no logo; back to the default: the BuggyWuggy logo again.
        assertThat(admin.delete("/api/v1/admin/reports/logo").<Boolean>json("$.logoDefault")).isFalse();
        assertThat(images(admin.download("/api/v1/admin/reports/sample?format=PDF"))).isZero();
        var restored = admin.post("/api/v1/admin/reports/logo/default", null);
        assertThat(restored.<Boolean>json("$.logoDefault")).isTrue();
        assertThat(vic.post("/api/v1/admin/reports/logo/default", null).status()).isEqualTo(403);
    }

    @Test
    void theFooterThanksAnInstallationThatDonates() {
        setUp();
        jdbc.update("""
                insert into license_request (challenge, created_at, country_code, users, currency, yearly_total,
                    company_name, contact_name, contact_email)
                values ('report-test', now(), 'NL', 5, 'EUR', 100, 'Acme', 'Ann', 'ann@example.org')""");
        jdbc.update("insert into license (challenge, valid_until, activated_at) values ('report-test', current_date + 30, now())");
        try {
            assertThat(pdfText(vic.download("/api/v1/projects/RP/reports/tests?format=PDF")))
                    .contains("This organisation supports the project with a donation. Thank you!");
            assertThat(odtStyles(vic.download("/api/v1/projects/RP/reports/tests?format=ODT")))
                    .contains("This organisation supports the project with a donation. Thank you!");
            assertThat(pdfText(vic.withAcceptLanguage("nl").download("/api/v1/projects/RP/reports/tests?format=PDF")))
                    .contains("Deze organisatie steunt het project met een donatie. Dank je wel!");
        } finally {
            jdbc.update("delete from license where challenge = 'report-test'");
            jdbc.update("delete from license_request where challenge = 'report-test'");
        }
    }

    @Test
    void brandingIsForAdministratorsAndOnEveryPage() {
        setUp();
        assertThat(vic.get("/api/v1/admin/reports").status()).isEqualTo(403);
        assertThat(admin.put("/api/v1/admin/reports", "{\"organisation\": \"Acme Testing\", \"paper\": \"LETTER\"}")
                .<String>json("$.organisation")).isEqualTo("Acme Testing");
        byte[] logo = ReportWritersTest.png(200, 80).data();
        var uploaded = admin.upload("/api/v1/admin/reports/logo", List.of(new ApiClient.FilePart("logo.png", "image/png", logo)));
        assertThat(uploaded.status()).as(uploaded.toString()).isEqualTo(200);
        assertThat(uploaded.<Boolean>json("$.logo")).isTrue();
        assertThat(uploaded.<Boolean>json("$.logoDefault")).isFalse();
        var notAnImage = admin.upload("/api/v1/admin/reports/logo",
                List.of(new ApiClient.FilePart("logo.png", "image/png", "<svg/>".getBytes(StandardCharsets.UTF_8))));
        assertThat(notAnImage.status()).isEqualTo(400);

        var sample = admin.download("/api/v1/admin/reports/sample?format=PDF&pdfa=true");
        assertThat(pdfText(sample)).contains("Acme Testing", "Sample report");
        try (PDDocument doc = Loader.loadPDF(sample.body())) {
            // Letter: 8.5 inch wide.
            assertThat(doc.getPage(0).getMediaBox().getWidth()).isBetween(611f, 613f);
            assertThat(doc.getDocumentCatalog().getOutputIntents()).isNotEmpty();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        // Every report has the header.
        assertThat(pdfText(vic.download("/api/v1/projects/RP/reports/tests?format=PDF"))).contains("Acme Testing");
        assertThat(admin.delete("/api/v1/admin/reports/logo").<Boolean>json("$.logo")).isFalse();
    }

    private static int images(ApiClient.Download download) {
        try (PDDocument doc = Loader.loadPDF(download.body())) {
            // The header is repeated on every page; the first page is enough.
            int count = 0;
            for (var ignored : doc.getPage(0).getResources().getXObjectNames()) {
                count++;
            }
            return count;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String odtStyles(ApiClient.Download download) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(download.body()))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                if (entry.getName().equals("styles.xml")) {
                    return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        throw new AssertionError("no styles.xml");
    }

    private long projectId() {
        return jdbc.queryForObject("select id from project where key = 'RP'", Long.class);
    }
}
