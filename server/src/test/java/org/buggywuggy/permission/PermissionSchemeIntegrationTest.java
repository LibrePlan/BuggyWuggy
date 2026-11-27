package org.buggywuggy.permission;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.junit.jupiter.api.Test;

/** Permission schemes, project roles and the access check (docs/plan-permissions.md). */
class PermissionSchemeIntegrationTest extends IntegrationTest {

    private long defaultSchemeId() {
        return jdbc.queryForObject("select id from permission_scheme where is_default", Long.class);
    }

    @Test
    void migrationAddsRolesForTheNewPermissions() {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        var roles = admin.get("/api/v1/projects/BUG/roles");
        assertThat((List<String>) roles.json("$[*].name"))
                .contains("Auditors", "Budget managers", "Process owners", "Testers");
        assertThat((List<String>) roles.json("$[?(@.name == 'Budget managers')].permissions[*]"))
                .containsExactlyInAnyOrder("BROWSE_PROJECT", "MANAGE_BUDGET", "ASSIGNABLE_USER", "TRANSITION_ISSUE");
        // V109: the roles that do steps of the shipped process templates may be assigned issues
        // and transition them (in the default scheme).
        for (String role : List.of("Testers", "Process owners")) {
            assertThat((List<String>) roles.json("$[?(@.name == '" + role + "')].permissions[*]"))
                    .contains("ASSIGNABLE_USER", "TRANSITION_ISSUE");
        }
        assertThat((List<String>) roles.json("$[?(@.name == 'Auditors')].permissions[*]"))
                .doesNotContain("ASSIGNABLE_USER", "TRANSITION_ISSUE");
        assertThat((List<String>) roles.json("$[?(@.name == 'Auditors')].permissions[*]"))
                .contains("VIEW_RESTRICTED_ISSUES");
        // New roles start empty.
        assertThat((List<Object>) roles.json("$[?(@.name == 'Testers')].users[*]")).isEmpty();
    }

    @Test
    void budgetManagersRoleGivesBudgetPermission() {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        long kees = createUser(admin, "kees", "kees-password-12");
        ApiClient keesClient = loginAs("kees", "kees-password-12");
        assertThat((List<String>) keesClient.get("/api/v1/projects/BUG/my-permissions").json("$.permissions"))
                .doesNotContain("MANAGE_BUDGET");
        // The roles that would give it, for the text of a disabled button.
        assertThat((List<String>) keesClient.get("/api/v1/projects/BUG/my-permissions")
                .json("$.rolesFor.MANAGE_BUDGET")).containsExactly("Administrators", "Budget managers");

        assertThat(admin.put("/api/v1/projects/BUG/roles/" + roleId("Budget managers") + "/users/" + kees, "")
                .status()).isEqualTo(204);
        assertThat((List<String>) keesClient.get("/api/v1/projects/BUG/my-permissions").json("$.permissions"))
                .contains("MANAGE_BUDGET");
    }

    @Test
    void schemesAreCreatedCopiedAssignedAndDeleted() {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        long otto = createUser(admin, "otto", "otto-password-12");
        ApiClient ottoClient = loginAs("otto", "otto-password-12");

        var copy = admin.post("/api/v1/admin/permission-schemes",
                "{\"name\": \"Closed projects\", \"copyOfId\": " + defaultSchemeId() + "}");
        assertThat(copy.status()).as(copy.toString()).isEqualTo(201);
        long copyId = ((Number) copy.json("$.id")).longValue();
        assertThat((String) copy.json("$.updatedBy.username")).isEqualTo(ADMIN);
        List<Integer> usersBrowse = copy.json(
                "$.grants[?(@.permission == 'BROWSE_PROJECT' && @.holderName == 'Users')].id");
        assertThat(usersBrowse).hasSize(1);

        var duplicate = admin.post("/api/v1/admin/permission-schemes", "{\"name\": \"closed projects\"}");
        assertThat(duplicate.status()).isEqualTo(409);
        assertThat((String) duplicate.json("$.code")).isEqualTo("permission-scheme.name-taken");

        // In the copy, the Users role cannot browse; give BUG the copy and otto loses access.
        assertThat(admin.delete("/api/v1/admin/permission-schemes/" + copyId + "/grants/" + usersBrowse.get(0))
                .status()).isEqualTo(200);
        assertThat(admin.patch("/api/v1/projects/BUG", "{\"permissionSchemeId\": " + copyId + "}").status())
                .isEqualTo(200);
        assertThat(ottoClient.get("/api/v1/projects/BUG").status()).isEqualTo(404);

        // A direct grant to a user.
        var grant = admin.post("/api/v1/admin/permission-schemes/" + copyId + "/grants",
                "{\"permission\": \"BROWSE_PROJECT\", \"holderType\": \"USER\", \"holderId\": " + otto + "}");
        assertThat(grant.status()).as(grant.toString()).isEqualTo(200);
        assertThat(ottoClient.get("/api/v1/projects/BUG").status()).isEqualTo(200);
        var unsupported = admin.post("/api/v1/admin/permission-schemes/" + copyId + "/grants",
                "{\"permission\": \"BROWSE_PROJECT\", \"holderType\": \"REPORTER\"}");
        assertThat(unsupported.status()).isEqualTo(400);

        var inUse = admin.delete("/api/v1/admin/permission-schemes/" + copyId);
        assertThat(inUse.status()).isEqualTo(409);
        assertThat((String) inUse.json("$.code")).isEqualTo("permission-scheme.in-use");
        var isDefault = admin.delete("/api/v1/admin/permission-schemes/" + defaultSchemeId());
        assertThat((String) isDefault.json("$.code")).isEqualTo("permission-scheme.default");

        // Making the copy the default: new projects get it.
        admin.patch("/api/v1/admin/permission-schemes/" + copyId, "{\"makeDefault\": true}");
        assertThat(defaultSchemeId()).isEqualTo(copyId);
        assertThat((List<Boolean>) admin.get("/api/v1/admin/permission-schemes").json("$[*].isDefault"))
                .containsExactly(true, false);
    }

    @Test
    void theLastProjectAdministratorGrantCannotBeRemoved() {
        ApiClient admin = setupAndLoginAdmin();
        var scheme = admin.post("/api/v1/admin/permission-schemes", "{\"name\": \"Small\"}");
        long id = ((Number) scheme.json("$.id")).longValue();
        var grant = admin.post("/api/v1/admin/permission-schemes/" + id + "/grants",
                "{\"permission\": \"ADMINISTER_PROJECT\", \"holderType\": \"PROJECT_LEAD\"}");
        Integer grantId = ((List<Integer>) grant.json("$.grants[*].id")).get(0);
        var removed = admin.delete("/api/v1/admin/permission-schemes/" + id + "/grants/" + grantId);
        assertThat(removed.status()).isEqualTo(409);
        assertThat((String) removed.json("$.code")).isEqualTo("permission-scheme.lock-out");
        assertThat((List<Integer>) admin.get("/api/v1/admin/permission-schemes/" + id).json("$.grants[*].id"))
                .containsExactly(grantId);
    }

    @Test
    void rolesAreCreatedRenamedAndDeleted() {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        var created = admin.post("/api/v1/admin/project-roles",
                "{\"name\": \"Reviewers\", \"description\": \"Reviews changes.\"}");
        assertThat(created.status()).as(created.toString()).isEqualTo(201);
        long id = ((Number) created.json("$.id")).longValue();
        assertThat((List<String>) admin.get("/api/v1/projects/BUG/roles").json("$[*].name")).contains("Reviewers");

        assertThat(admin.put("/api/v1/admin/project-roles/" + id, "{\"name\": \"Code reviewers\"}").status())
                .isEqualTo(200);
        admin.post("/api/v1/admin/permission-schemes/" + defaultSchemeId() + "/grants",
                "{\"permission\": \"EDIT_ISSUE\", \"holderType\": \"PROJECT_ROLE\", \"holderId\": " + id + "}");
        var builtIn = admin.delete("/api/v1/admin/project-roles/" + roleId("Administrators"));
        assertThat((String) builtIn.json("$.code")).isEqualTo("project-role.built-in");
        var rename = admin.put("/api/v1/admin/project-roles/" + roleId("Administrators"), "{\"name\": \"Bosses\"}");
        assertThat((String) rename.json("$.code")).isEqualTo("project-role.built-in");

        assertThat(admin.delete("/api/v1/admin/project-roles/" + id).status()).isEqualTo(204);
        assertThat(jdbc.queryForObject("select count(*) from permission_grant where holder_type = 'PROJECT_ROLE'"
                + " and holder_ref = ?", Integer.class, id)).isZero();
    }

    @Test
    void onlyAdministratorsManageSchemes() {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        long lead = createUser(admin, "lena", "lena-password-12");
        admin.patch("/api/v1/projects/BUG", "{\"leadId\": " + lead + "}");
        admin.put("/api/v1/projects/BUG/roles/" + roleId("Administrators") + "/users/" + lead, "");
        ApiClient lena = loginAs("lena", "lena-password-12");

        assertThat(lena.get("/api/v1/admin/permission-schemes").status()).isEqualTo(403);
        assertThat(lena.post("/api/v1/admin/project-roles", "{\"name\": \"Mine\"}").status()).isEqualTo(403);
        var other = admin.post("/api/v1/admin/permission-schemes", "{\"name\": \"Other\"}");
        var change = lena.patch("/api/v1/projects/BUG", "{\"permissionSchemeId\": " + other.json("$.id") + "}");
        assertThat(change.status()).isEqualTo(403);
        assertThat((String) change.json("$.code")).isEqualTo("project.global-admin-required");
    }

    @Test
    void accessCheckExplainsWhereAPermissionComesFrom() {
        ApiClient admin = setupAndLoginAdmin();
        createProject(admin, "BUG", "Bug Tracker");
        long otto = createUser(admin, "otto", "otto-password-12");
        var access = admin.get("/api/v1/projects/BUG/access/" + otto);
        assertThat(access.status()).as(access.toString()).isEqualTo(200);
        assertThat((String) access.json("$.schemeName")).isEqualTo("Default Permission Scheme");
        // Through the group users in the role Users.
        assertThat((List<String>) access.json("$.permissions[?(@.permission == 'BROWSE_PROJECT')].sources[0].role"))
                .containsExactly("Users");
        assertThat((List<String>) access.json("$.permissions[?(@.permission == 'BROWSE_PROJECT')].sources[0].group"))
                .containsExactly("users");
        assertThat((List<Boolean>) access.json("$.permissions[?(@.permission == 'MANAGE_BUDGET')].granted"))
                .containsExactly(false);
        assertThat((List<String>) access.json("$.permissions[?(@.permission == 'MANAGE_BUDGET')].rolesThatGive[*]"))
                .containsExactly("Administrators", "Budget managers");

        // Not for people who cannot administer the project.
        assertThat(loginAs("otto", "otto-password-12").get("/api/v1/projects/BUG/access/" + otto).status())
                .isEqualTo(403);
    }
}
