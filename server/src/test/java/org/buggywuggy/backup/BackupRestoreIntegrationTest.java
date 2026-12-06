package org.buggywuggy.backup;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.buggywuggy.ApiClient;
import org.buggywuggy.ApiClient.FilePart;
import org.buggywuggy.attachment.BlobStore;
import org.buggywuggy.issue.IssueTestSupport;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Backup and restore through the API (docs/plan-backup-restore.md), with attachments on disk;
 * {@code S3BackupRestoreIntegrationTest} runs the same tests with attachments in object storage.
 */
class BackupRestoreIntegrationTest extends IssueTestSupport {

    private static final byte[] FILE = "the contents of an attachment".getBytes(StandardCharsets.UTF_8);

    @Autowired
    Maintenance maintenance;

    @Autowired
    BackupService backups;

    @Autowired
    JdbcConnectionDetails connection;

    @Autowired
    BlobStore blobs;

    @Autowired
    RestoreUploads uploads;

    @Value("${buggywuggy.data-dir}")
    java.nio.file.Path dataDir;

    String otherDatabase;

    @AfterEach
    void cleanUp() {
        if (maintenance.restoring()) {
            maintenance.done(Instant.now());
        }
        if (otherDatabase != null) {
            jdbc.execute("drop database if exists " + otherDatabase + " with (force)");
        }
    }

    @Test
    void aBackupRestoresTheDataAndTheAttachments() throws IOException {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        String key = createIssue(admin, "BUG", "Bug", "Broken layout");
        // A custom status gives BUG a workflow scheme of its own, which points back to the project.
        long open = jdbc.queryForObject("select id from status where name = 'Open' and project_id is null", Long.class);
        var board = admin.put("/api/v1/projects/BUG/board/config", """
                {"swimlanes": "NONE", "resolvedDays": 14, "columns": [{"name": "To Do", "statusIds": [%d]},
                 {"name": "Review", "statusIds": [-1]}], "customStatuses": [{"id": -1, "name": "Review"}]}"""
                .formatted(open));
        assertThat(board.status()).as(board.toString()).isEqualTo(200);
        var uploaded = admin.upload("/api/v1/issues/" + key + "/attachments",
                List.of(new FilePart("notes.txt", "text/plain", FILE),
                        new FilePart("removed.txt", "text/plain", FILE)));
        long attachment = ((Number) uploaded.json("$[0].id")).longValue();
        long removed = ((Number) uploaded.json("$[1].id")).longValue();
        String removedKey = storageKey(removed);
        long uma = createUser(admin, "uma", "uma-password-123");
        jdbc.update("insert into user_two_factor (user_id, secret, enrolled_at, last_step) values (?, ?, now(), 0)",
                uma, new byte[] {1, 2, 3});

        var download = admin.download("/api/v1/admin/backup");
        assertThat(download.status()).isEqualTo(200);
        assertThat(download.header("Content-Type")).isEqualTo("application/zip");
        assertThat(download.header("Content-Disposition")).startsWith("attachment; filename=\"buggywuggy-");
        Map<String, byte[]> entries = unzip(download.body());
        assertThat(entries.keySet()).contains("manifest.json", "database/issue.copy", "database/user_account.copy")
                .doesNotContain("database/spring_session.copy", "database/flyway_schema_history.copy");
        assertThat(List.copyOf(entries.keySet()).getLast()).isEqualTo("manifest.json");

        // Changes after the backup, which the restore takes away.
        createProject(admin, "OPS", "Operations");
        String later = createIssue(admin, "BUG", "Task", "Made after the backup");
        assertThat(admin.delete("/api/v1/issues/" + key + "/attachments/" + removed).status()).isEqualTo(204);
        assertThat(blobs.get(removedKey).exists()).isFalse();
        var laterUpload = admin.upload("/api/v1/issues/" + key + "/attachments",
                List.of(new FilePart("later.txt", "text/plain", FILE)));
        String laterKey = storageKey(((Number) laterUpload.json("$[0].id")).longValue());

        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", download.body());
        assertThat(check.status()).as(check.toString()).isEqualTo(200);
        assertThat((Boolean) check.json("$.restorable")).as(check.toString()).isTrue();
        assertThat((Integer) check.json("$.summary.issues")).isEqualTo(1);
        assertThat((Integer) check.json("$.summary.attachments")).isEqualTo(2);
        assertThat((String) check.json("$.summary.twoFactor")).isEqualTo("KEPT");
        assertThat((String) check.json("$.summary.webhooks")).isEqualTo("KEPT");
        assertThat((Boolean) check.json("$.summary.olderVersion")).isFalse();
        String id = check.json("$.id");

        var unconfirmed = admin.post("/api/v1/admin/restore/" + id + "/start",
                "{\"confirmation\": \"restore\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat((String) unconfirmed.json("$.code")).isEqualTo("backup.confirmation");
        var wrongPassword = admin.post("/api/v1/admin/restore/" + id + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"wrong\"}");
        assertThat((String) wrongPassword.json("$.code")).isEqualTo("backup.password");

        var started = admin.post("/api/v1/admin/restore/" + id + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat(started.status()).as(started.toString()).isEqualTo(202);
        assertThat(awaitRestore(admin)).isEqualTo("DONE");
        // An AI server rebuilds its index: the change feed holds only the reset, and the
        // database has a new identity.
        assertThat(jdbc.queryForList("select kind from ai_read.changes_after(0, 0, 10)", String.class))
                .containsExactly("RESET");
        assertThat(jdbc.queryForObject("select ai_read.instance_id()", String.class)).hasSize(36);

        // Everyone was logged out; the data is that of the backup.
        assertThat(admin.get("/api/v1/projects").status()).isEqualTo(401);
        ApiClient again = loginAs(ADMIN, ADMIN_PASSWORD);
        assertThat((List<String>) again.get("/api/v1/projects").json("$.items[*].key")).containsExactly("BUG");
        assertThat(again.get("/api/v1/issues/" + later).status()).isEqualTo(404);
        assertThat(again.download("/api/v1/attachments/" + attachment + "/content").body()).isEqualTo(FILE);
        // The attachment deleted after the backup is back; the one added after it is gone with its file.
        assertThat(again.download("/api/v1/attachments/" + removed + "/content").body()).isEqualTo(FILE);
        assertThat(blobs.get(laterKey).exists()).isFalse();
        assertThat(jdbc.queryForList("select file_name from attachment order by id", String.class))
                .containsExactly("notes.txt", "removed.txt");
        assertThat(jdbc.queryForObject("select count(*) from user_two_factor where user_id = ?", Integer.class, uma))
                .isEqualTo(1);
        // The sequences continue after the restored rows.
        assertThat(createIssue(again, "BUG", "Task", "After the restore")).isEqualTo("BUG-2");
        // The custom status and the project's own workflow scheme are back.
        assertThat(again.get("/api/v1/issues/" + key + "/transitions").<List<String>>json("$[*].to.name"))
                .contains("Review");
        assertThat(jdbc.queryForObject("""
                select count(*) from project p join workflow_scheme s on s.id = p.workflow_scheme_id
                where p.key = 'BUG' and s.project_id = p.id""", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select value->>'restoredBy' from application_setting"
                + " where key = 'backup.last-restore'", String.class)).isEqualTo(ADMIN);
        assertThat(jdbc.queryForObject("select count(*) from pg_namespace where nspname = 'bw_restore'",
                Integer.class)).isZero();
    }

    @Test
    void anotherKeyResetsSecondFactorAndWebhooks() throws IOException {
        ApiClient admin = setupAndLoginAdmin();
        long uma = createUser(admin, "uma", "uma-password-123");
        jdbc.update("insert into user_two_factor (user_id, secret, enrolled_at, last_step) values (?, ?, now(), 0)",
                uma, new byte[] {1, 2, 3});
        admin.post("/api/v1/admin/webhooks", """
                {"name": "CI", "url": "https://ci.example.org/hook", "events": ["issue.created"],
                 "allProjects": true, "active": true}""");
        jdbc.update("""
                insert into application_setting (key, value) values ('ai-server.api-key', '"x"')
                on conflict (key) do nothing""");
        byte[] backup = admin.download("/api/v1/admin/backup").body();
        jdbc.update("delete from application_setting where key = 'ai-server.api-key'");
        byte[] otherServer = rewrite(backup, "manifest.json", m -> new String(m, StandardCharsets.UTF_8)
                .replaceAll("\"two-factor\" : \"[0-9a-f]+\"", "\"two-factor\" : \"" + "0".repeat(64) + "\"")
                .replaceAll("\"webhook\" : \"[0-9a-f]+\"", "\"webhook\" : \"" + "1".repeat(64) + "\"")
                .replaceAll("\"ai-server\" : \"[0-9a-f]+\"", "\"ai-server\" : \"" + "2".repeat(64) + "\"")
                .getBytes(StandardCharsets.UTF_8));

        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", otherServer);
        assertThat((String) check.json("$.summary.twoFactor")).as(check.toString()).isEqualTo("RESET");
        assertThat((Integer) check.json("$.summary.twoFactorUsers")).isEqualTo(1);
        assertThat((String) check.json("$.summary.webhooks")).isEqualTo("RESET");
        admin.post("/api/v1/admin/restore/" + check.json("$.id") + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat(awaitRestore(admin)).isEqualTo("DONE");

        assertThat(jdbc.queryForObject("select count(*) from user_two_factor", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from webhook where active", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from webhook", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from application_setting where key = 'ai-server.api-key'",
                Integer.class)).isZero();
        // The fingerprints of this installation's keys stay recorded, not those of the backup.
        assertThat(jdbc.queryForObject("select value ->> 'two-factor' from application_setting where key = 'secrets.keys'",
                String.class)).isNotEqualTo("0".repeat(64)).hasSize(64);
    }

    @Test
    void aDamagedOrForeignZipIsRefusedBeforeAnythingChanges() throws IOException {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        byte[] backup = admin.download("/api/v1/admin/backup").body();

        assertThat(problems(admin, rewrite(backup, "database/project.copy",
                b -> new String(b, StandardCharsets.UTF_8).replace("Bug Tracker", "Bug Trackex")
                        .getBytes(StandardCharsets.UTF_8)))).containsExactly("backup.checksum");
        assertThat(problems(admin, withExtraEntry(backup, "../../evil.sh"))).containsExactly("backup.unexpected-entry");
        assertThat(problems(admin, rewrite(backup, "manifest.json", b -> new String(b, StandardCharsets.UTF_8)
                .replaceFirst("\"databaseVersion\" : \"\\d+\"", "\"databaseVersion\" : \"999\"")
                .getBytes(StandardCharsets.UTF_8)))).containsExactly("backup.newer-version");
        assertThat(problems(admin, rewrite(backup, "manifest.json", b -> new String(b, StandardCharsets.UTF_8)
                .replaceFirst("\"demo\" : false", "\"demo\" : true").getBytes(StandardCharsets.UTF_8))))
                .containsExactly("backup.demo-backup");
        assertThat(problems(admin, rewrite(backup, "manifest.json", null))).containsExactly("backup.no-manifest");
        assertThat(problems(admin, "not a zip".getBytes(StandardCharsets.UTF_8))).containsExactly("backup.not-a-zip");

        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", withExtraEntry(backup, "x"));
        var start = admin.post("/api/v1/admin/restore/" + check.json("$.id") + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat((String) start.json("$.code")).isEqualTo("backup.not-restorable");
        assertThat((List<String>) admin.get("/api/v1/projects").json("$.items[*].key")).containsExactly("BUG");
    }

    @Test
    void aRestoreThatFailsLeavesTheDataAsItWas() throws IOException {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        byte[] backup = admin.download("/api/v1/admin/backup").body();
        createProject(admin, "OPS", "Operations");
        // A column that the table does not have: loading fails after the checks passed.
        byte[] broken = rewrite(backup, "manifest.json", b -> new String(b, StandardCharsets.UTF_8)
                .replaceFirst("\"name\" : \"project\",\\s*\"columns\" : \\[ \"id\"",
                        "\"name\" : \"project\", \"columns\" : [ \"no_such_column\"")
                .getBytes(StandardCharsets.UTF_8));
        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", broken);
        assertThat((Boolean) check.json("$.restorable")).as(check.toString()).isTrue();
        admin.post("/api/v1/admin/restore/" + check.json("$.id") + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat(awaitRestore(admin)).isEqualTo("FAILED");
        assertThat((String) admin.get("/api/v1/maintenance").json("$.error")).contains("no_such_column");

        assertThat((List<String>) admin.get("/api/v1/projects").json("$.items[*].key")).containsExactly("BUG", "OPS");
        assertThat(jdbc.queryForObject("select count(*) from pg_namespace where nspname = 'bw_restore'",
                Integer.class)).isZero();
    }

    @Test
    void aRestoreThatFailsWhileStoringAttachmentsRemovesWhatItStored() throws IOException {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        String key = createIssue(admin, "BUG", "Bug", "Broken layout");
        var uploaded = admin.upload("/api/v1/issues/" + key + "/attachments",
                List.of(new FilePart("one.txt", "text/plain", FILE), new FilePart("two.txt", "text/plain", FILE)));
        List<String> backedUp = List.of(storageKey(((Number) uploaded.json("$[0].id")).longValue()),
                storageKey(((Number) uploaded.json("$[1].id")).longValue())).stream().sorted().toList();
        byte[] backup = admin.download("/api/v1/admin/backup").body();
        for (Object id : (List<?>) uploaded.json("$[*].id")) {
            admin.delete("/api/v1/issues/" + key + "/attachments/" + id);
        }
        long kept = ((Number) admin.upload("/api/v1/issues/" + key + "/attachments",
                List.of(new FilePart("kept.txt", "text/plain", FILE))).json("$[0].id")).longValue();

        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", backup);
        assertThat((Boolean) check.json("$.restorable")).as(check.toString()).isTrue();
        // The checked upload changes on disk: the attachment stored last (in key order) no longer
        // matches its checksum, after the first one was stored.
        Files.write(uploads.file(check.json("$.id")),
                rewrite(backup, new BackupManifest.Attachment(backedUp.get(1), 0, "").entry(),
                        b -> "changed".getBytes(StandardCharsets.UTF_8)));
        admin.post("/api/v1/admin/restore/" + check.json("$.id") + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat(awaitRestore(admin)).isEqualTo("FAILED");
        assertThat((String) admin.get("/api/v1/maintenance").json("$.error")).contains("checksum");

        assertThat(blobs.get(backedUp.get(0)).exists()).isFalse();
        assertThat(blobs.get(backedUp.get(1)).exists()).isFalse();
        assertThat(jdbc.queryForList("select file_name from attachment", String.class)).containsExactly("kept.txt");
        try (InputStream in = blobs.get(storageKey(kept)).getInputStream()) {
            assertThat(in.readAllBytes()).isEqualTo(FILE);
        }
    }

    @Test
    void verifyingReplacesAnAttachmentDamagedWithoutChangingItsSize() throws IOException {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        String key = createIssue(admin, "BUG", "Bug", "Broken layout");
        long attachment = ((Number) admin.upload("/api/v1/issues/" + key + "/attachments",
                List.of(new FilePart("notes.txt", "text/plain", FILE))).json("$[0].id")).longValue();
        String storageKey = storageKey(attachment);
        byte[] backup = admin.download("/api/v1/admin/backup").body();
        byte[] damaged = FILE.clone();
        damaged[0] ^= 1;
        blobs.put(storageKey, new ByteArrayInputStream(damaged));

        // Without verifying, a stored file of the right size counts as the backup's.
        restore(admin, backup, false);
        admin = loginAs(ADMIN, ADMIN_PASSWORD);
        assertThat(admin.download("/api/v1/attachments/" + attachment + "/content").body()).isEqualTo(damaged);
        assertThat(jdbc.queryForObject("select value->>'attachmentsRepaired' from application_setting"
                + " where key = 'backup.last-restore'", String.class)).isNull();

        restore(admin, backup, true);
        admin = loginAs(ADMIN, ADMIN_PASSWORD);
        assertThat(admin.download("/api/v1/attachments/" + attachment + "/content").body()).isEqualTo(FILE);
        assertThat(jdbc.queryForObject("select value->>'attachmentsRepaired' from application_setting"
                + " where key = 'backup.last-restore'", String.class)).isEqualTo("1");
    }

    private void restore(ApiClient admin, byte[] backup, boolean verify) {
        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", backup);
        assertThat((Boolean) check.json("$.restorable")).as(check.toString()).isTrue();
        var started = admin.post("/api/v1/admin/restore/" + check.json("$.id") + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD
                        + "\", \"verifyAttachments\": " + verify + "}");
        assertThat(started.status()).as(started.toString()).isEqualTo(202);
        assertThat(awaitRestore(admin)).isEqualTo("DONE");
    }

    @Test
    void aBackupOfAnOlderVersionIsMigrated() throws IOException {
        ApiClient admin = setupAndLoginAdmin();
        otherDatabase = "bw_backup_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("create database " + otherDatabase);
        DriverManagerDataSource old = new DriverManagerDataSource(
                connection.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + otherDatabase + "$1"),
                connection.getUsername(), connection.getPassword());
        Flyway.configure().dataSource(old).locations("classpath:db/migration").target("104").load().migrate();
        new JdbcTemplate(old).update("""
                insert into user_account (username, display_name, email, password_hash, system_admin, created_at)
                values ('oldadmin', 'Old admin', 'old@example.org', ?, true, now())""",
                "{noop}old-password-1234");
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        backups.write(old, blobs, zip, "test");

        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", zip.toByteArray());
        assertThat((Boolean) check.json("$.restorable")).as(check.toString()).isTrue();
        assertThat((Boolean) check.json("$.summary.olderVersion")).isTrue();
        admin.post("/api/v1/admin/restore/" + check.json("$.id") + "/start",
                "{\"confirmation\": \"RESTORE\", \"password\": \"" + ADMIN_PASSWORD + "\"}");
        assertThat(awaitRestore(admin)).isEqualTo("DONE");

        assertThat(jdbc.queryForList("select username from user_account", String.class)).containsExactly("oldadmin");
        // V105 ran on the restored data.
        assertThat(jdbc.queryForList("select name from project_role order by name", String.class))
                .contains("Auditors", "Budget managers", "Process owners", "Testers");
    }

    @Test
    void onlyAdministratorsAndNothingElseDuringARestore() {
        ApiClient admin = setupAndLoginAdmin();
        createUser(admin, "nora", "nora-password-12");
        ApiClient nora = loginAs("nora", "nora-password-12");
        assertThat(nora.download("/api/v1/admin/backup").status()).isEqualTo(403);
        assertThat(nora.postBytes("/api/v1/admin/restore", "application/zip", new byte[] {1}).status())
                .isEqualTo(403);

        assertThat(maintenance.begin()).isTrue();
        var blocked = nora.get("/api/v1/projects");
        assertThat(blocked.status()).isEqualTo(503);
        assertThat((String) blocked.json("$.code")).isEqualTo("maintenance.restoring");
        assertThat((Boolean) client().get("/api/v1/maintenance").json("$.restoring")).isTrue();
        assertThat(client().get("/api/v1/version").status()).isEqualTo(200);
        maintenance.done(Instant.now());
        assertThat(nora.get("/api/v1/projects").status()).isEqualTo(200);
    }

    // --- helpers ---------------------------------------------------------------------

    private String storageKey(long attachmentId) {
        return jdbc.queryForObject("select storage_key from attachment where id = ?", String.class, attachmentId);
    }

    private String awaitRestore(ApiClient client) {
        Instant until = Instant.now().plus(Duration.ofSeconds(120));
        while (Instant.now().isBefore(until)) {
            var state = client().get("/api/v1/maintenance");
            if (!(Boolean) state.json("$.restoring")) {
                return state.json("$.phase");
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        throw new AssertionError("The restore did not finish");
    }

    private List<String> problems(ApiClient admin, byte[] zip) {
        var check = admin.postBytes("/api/v1/admin/restore", "application/zip", zip);
        assertThat(check.status()).as(check.toString()).isEqualTo(200);
        assertThat((Boolean) check.json("$.restorable")).isFalse();
        return check.json("$.problems[*].code");
    }

    private static Map<String, byte[]> unzip(byte[] zip) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                entries.put(e.getName(), in.readAllBytes());
            }
        }
        return entries;
    }

    private static byte[] zip(Map<String, byte[]> entries) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, byte[]> e : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(e.getKey()));
                zip.write(e.getValue());
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    /** The zip with one entry changed, or removed when {@code change} is null. */
    private static byte[] rewrite(byte[] zip, String name, UnaryOperator<byte[]> change) throws IOException {
        Map<String, byte[]> entries = unzip(zip);
        if (change == null) {
            entries.remove(name);
        } else {
            entries.put(name, change.apply(entries.get(name)));
        }
        return zip(entries);
    }

    private static byte[] withExtraEntry(byte[] zip, String name) throws IOException {
        Map<String, byte[]> entries = unzip(zip);
        entries.put(name, new byte[] {1});
        return zip(entries);
    }
}
