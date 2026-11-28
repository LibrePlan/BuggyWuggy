/*
 * BuggyWuggy — open source, self-hosted issue tracker
 * Copyright (C) 2026 The BuggyWuggy contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package org.buggywuggy.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.buggywuggy.ApiClient;
import org.buggywuggy.issue.IssueTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The AI button for users: its status, a suggested comment streamed through BuggyWuggy, and
 * feedback, against a fake AI server that checks the ticket the way the real one does.
 */
class AiSuggestionIntegrationTest extends IssueTestSupport {

    private static final String KEY = "bwai_test-api-key";
    private static final String READY = """
            {"apiVersion": 1, "ready": true, "reason": null, "index": {"issues": 3, "state": "UP_TO_DATE"}}""";
    private static final Pattern TICKET = Pattern.compile("\"ticket\":\"(aiT_[A-Za-z0-9_-]+)\"");

    private HttpServer fake;
    /** The issue id the fake AI server names as source; the ticket rows it found. */
    private final AtomicReference<Long> sourceId = new AtomicReference<>();
    private final List<Map<String, Object>> tickets = new CopyOnWriteArrayList<>();
    private final AtomicReference<String> feedbackPath = new AtomicReference<>();
    private ApiClient admin;

    @BeforeEach
    void start() throws IOException {
        fake = TestCertificates.server(TestCertificates.LOCAL);
        fake.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String response;
            String type = "application/json";
            int status = 200;
            if (path.equals("/ai/v1/status")) {
                response = READY;
            } else {
                Matcher m = TICKET.matcher(request.replace(" ", ""));
                Map<String, Object> ticket = m.find() ? jdbc.queryForList("""
                        select purpose, user_id, encode(subject_hash, 'hex') as subject from ai_ticket
                        where token_hash = sha256(convert_to(?, 'UTF8')) and expires_at > now()""", m.group(1))
                        .stream().findFirst().orElse(null) : null;
                if (ticket != null) {
                    tickets.add(ticket);
                }
                if (path.startsWith("/ai/v1/answers/")) {
                    feedbackPath.set(path);
                    status = 204;
                    response = "";
                } else {
                    type = "text/event-stream";
                    response = """
                            event: sources
                            data: {"sources":[{"issueId":%d,"issueKey":"X","summary":"Earlier","relevance":0.8}]}

                            event: delta
                            data: {"text":"Restart the importer [1]."}

                            event: done
                            data: {"answerId":"a_test1","confidence":{"level":"HIGH"},"citations":[]}

                            """.formatted(sourceId.get());
                }
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", type);
            exchange.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
            if (status != 204) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        fake.start();
        jdbc.update("delete from application_setting where key like 'ai-server.%'");
        admin = setupAndLoginAdmin();
    }

    @AfterEach
    void stop() {
        fake.stop(0);
    }

    private void connect(boolean enabled) {
        var saved = admin.put("/api/v1/admin/ai", """
                {"url": "https://127.0.0.1:%d", "apiKey": "%s", "timeoutSeconds": 5, "enabled": %s, "certificate": "%s"}"""
                .formatted(fake.getAddress().getPort(), KEY, enabled,
                        TestCertificates.of(TestCertificates.LOCAL).pem().replace("\n", "\\n")));
        assertThat(saved.status()).as(saved.toString()).isEqualTo(200);
    }

    private long id(String key) {
        return jdbc.queryForObject("select i.id from issue i join project p on p.id = i.project_id "
                + "where p.key || '-' || i.number = ?", Long.class, key);
    }

    @Test
    void theButtonIsThereOnlyWithAServerAndThePermission() {
        assertThat(admin.get("/api/v1/ai/status").body()).contains("\"enabled\":false");
        connect(true);
        var status = admin.get("/api/v1/ai/status");
        assertThat((Boolean) status.json("$.enabled")).isTrue();
        assertThat((Boolean) status.json("$.available")).isTrue();
        jdbc.update("delete from global_permission_grant where permission = 'USE_AI'");
        createUser(admin, "noai", "noai-password-1234");
        assertThat((Boolean) loginAs("noai", "noai-password-1234").get("/api/v1/ai/status").json("$.enabled"))
                .isFalse();
    }

    @Test
    void aSuggestionIsStreamedWithATicketForTheUserAndTheIssue() {
        connect(true);
        createProject(admin, "AI", "AI");
        String key = createIssue(admin, "AI", "Bug", "Import fails");
        sourceId.set(id(createIssue(admin, "AI", "Bug", "Import failed before")));

        var draft = admin.post("/api/v1/issues/" + key + "/ai/draft-comment", "{\"language\": \"nl\"}");
        assertThat(draft.status()).as(draft.toString()).isEqualTo(200);
        assertThat(draft.body()).contains("event:sources", "event:delta", "Restart the importer [1].",
                "event:done", "a_test1");
        assertThat(tickets).hasSize(1);
        assertThat(tickets.getFirst()).containsEntry("purpose", "DRAFT")
                .containsEntry("subject", sha256Hex("draft:" + id(key)));

        assertThat(admin.post("/api/v1/ai/answers/a_test1/feedback", """
                {"rating": "UP", "remark": "Right"}""").status()).isEqualTo(204);
        assertThat(feedbackPath.get()).isEqualTo("/ai/v1/answers/a_test1/feedback");
        assertThat(tickets.getLast()).containsEntry("purpose", "FEEDBACK")
                .containsEntry("subject", sha256Hex("a_test1"));
        assertThat(admin.post("/api/v1/ai/answers/a_test1/feedback", """
                {"rating": "MAYBE"}""").status()).isEqualTo(400);
    }

    /** The second line: a source the user may not see stops the suggestion before any text. */
    @Test
    void aSourceTheUserMayNotSeeStopsTheSuggestion() {
        connect(true);
        createProject(admin, "AI", "AI");
        String key = createIssue(admin, "AI", "Bug", "Import fails");
        createProject(admin, "SECRET", "Secret");
        sourceId.set(id(createIssue(admin, "SECRET", "Bug", "Hidden")));
        admin.delete("/api/v1/projects/SECRET/roles/" + roleId("Users") + "/groups/" + groupId("users"));
        createUser(admin, "dora", "dora-password-1234");
        ApiClient dora = loginAs("dora", "dora-password-1234");

        var draft = dora.post("/api/v1/issues/" + key + "/ai/draft-comment", "{}");
        assertThat(draft.body()).contains("event:error", "ai.sources.forbidden").doesNotContain("Restart");
    }

    @Test
    void noSuggestionWithoutServerPermissionOrIssue() {
        createProject(admin, "AI", "AI");
        String key = createIssue(admin, "AI", "Bug", "Import fails");
        assertThat((String) admin.post("/api/v1/issues/" + key + "/ai/draft-comment", "{}").json("$.code"))
                .isEqualTo("ai.disabled");
        connect(false);
        assertThat((String) admin.post("/api/v1/issues/" + key + "/ai/draft-comment", "{}").json("$.code"))
                .isEqualTo("ai.disabled");
        connect(true);
        assertThat(admin.post("/api/v1/issues/AI-99/ai/draft-comment", "{}").status()).isEqualTo(404);
        jdbc.update("delete from global_permission_grant where permission = 'USE_AI'");
        createUser(admin, "noai", "noai-password-1234");
        var refused = loginAs("noai", "noai-password-1234").post("/api/v1/issues/" + key + "/ai/draft-comment", "{}");
        assertThat(refused.status()).isEqualTo(403);
        assertThat((String) refused.json("$.code")).isEqualTo("ai.forbidden");
        assertThat(tickets).isEmpty();
    }

    private static String sha256Hex(String text) {
        return java.util.HexFormat.of().formatHex(AiTickets.sha256(text));
    }
}
