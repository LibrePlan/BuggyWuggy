package org.buggywuggy.language;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.buggywuggy.ApiClient;
import org.buggywuggy.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Server messages are in the user's language: profile, then browser, then default (docs/plan-i18n.md). */
@SuppressWarnings("unchecked")
class UserLocaleIntegrationTest extends IntegrationTest {

    private static final String MISSING_ISSUE = "/api/v1/issues/NOPE-1";
    private static final String ENGLISH = "Issue NOPE-1 does not exist.";
    private static final String DUTCH = "Issue NOPE-1 bestaat niet.";

    private ApiClient admin;

    @BeforeEach
    void users() {
        // IntegrationTest has reset the languages: en (default) and nl, both enabled.
        admin = setupAndLoginAdmin();
        createUser(admin, "otto", "otto-password-12");
    }

    private String detail(ApiClient client) {
        var response = client.get(MISSING_ISSUE);
        assertThat(response.status()).as(response.toString()).isEqualTo(404);
        return response.json("$.detail");
    }

    @Test
    void withoutProfileLanguageTheBrowserDecides() {
        ApiClient otto = loginAs("otto", "otto-password-12");
        assertThat(detail(otto)).isEqualTo(ENGLISH);
        assertThat(detail(otto.withAcceptLanguage("nl-BE,nl;q=0.9,en;q=0.8"))).isEqualTo(DUTCH);
        // The first enabled one counts; unknown languages are skipped.
        assertThat(detail(otto.withAcceptLanguage("fr-FR,fr;q=0.9,nl;q=0.5"))).isEqualTo(DUTCH);
        assertThat(detail(otto.withAcceptLanguage("fr-FR"))).isEqualTo(ENGLISH);
        assertThat(detail(otto.withAcceptLanguage("not a header;;q=x"))).isEqualTo(ENGLISH);
    }

    @Test
    void theProfileLanguageWinsOverTheBrowser() {
        ApiClient otto = loginAs("otto", "otto-password-12").withAcceptLanguage("en-US,en");
        otto.patch("/api/v1/myself", """
                {"locale": "nl-NL"}""");
        assertThat(detail(otto)).isEqualTo(DUTCH);

        // A disabled profile language falls back to the browser, then the default.
        jdbc.update("update language set enabled = false where code = 'nl'");
        assertThat(detail(otto)).isEqualTo(ENGLISH);
        jdbc.update("update language set enabled = true where code = 'nl'");
        jdbc.update("update language set is_default = false");
        jdbc.update("update language set is_default = true where code = 'nl'");
        jdbc.update("update user_account set locale = 'fr' where username = 'otto'");
        assertThat(detail(otto.withAcceptLanguage(null))).isEqualTo(DUTCH);
    }

    @Test
    void anApiTokenUsesItsUsersLanguage() {
        ApiClient session = loginAs("otto", "otto-password-12");
        session.patch("/api/v1/myself", """
                {"locale": "nl"}""");
        var created = session.post("/api/v1/myself/tokens", """
                {"name": "Script", "readOnly": true}""");
        assertThat(created.status()).as(created.toString()).isEqualTo(200);
        ApiClient script = client().withBearer(created.json("$.secret"));
        assertThat(detail(script)).isEqualTo(DUTCH);
    }

    @Test
    void administratorsSeeHowMuchIsTranslated() {
        admin.post("/api/v1/admin/languages", """
                {"code": "nl-be", "name": "Vlaams"}""");
        admin.post("/api/v1/admin/languages", """
                {"code": "fy", "name": "Frysk"}""");
        jdbc.update("""
                insert into mail_template (template_key, language_code, subject, body, updated_at)
                values ('test-mail', 'fy', 'Test', '<p>Test</p>', now())""");
        var list = admin.get("/api/v1/admin/languages");
        assertThat(list.status()).as(list.toString()).isEqualTo(200);
        int total = ((List<Integer>) list.json("$[?(@.code == 'en')].messagesTotal")).getFirst();
        assertThat(total).isGreaterThan(100);
        // Dutch is complete; Flemish uses the Dutch files; Frisian only has the template written here.
        for (String code : List.of("en", "nl", "nl-be")) {
            assertThat((List<Integer>) list.json("$[?(@.code == '" + code + "')].messagesTranslated"))
                    .as(code).containsExactly(total);
            assertThat((List<Integer>) list.json("$[?(@.code == '" + code + "')].mailTemplates"))
                    .as(code).isEqualTo(list.json("$[?(@.code == '" + code + "')].mailTemplatesTotal"));
        }
        assertThat((List<Integer>) list.json("$[?(@.code == 'fy')].messagesTranslated")).containsExactly(0);
        assertThat((List<Integer>) list.json("$[?(@.code == 'fy')].mailTemplates")).containsExactly(1);
        // The help guides: the Dutch taskwarrior.md (docs/plan-help-i18n.md), also for Flemish.
        for (String code : List.of("nl", "nl-be")) {
            assertThat((List<Integer>) list.json("$[?(@.code == '" + code + "')].helpTranslated")).as(code)
                    .containsExactly(1);
            assertThat((List<Integer>) list.json("$[?(@.code == '" + code + "')].helpTotal")).as(code)
                    .containsExactly(4);
        }
        assertThat((List<Integer>) list.json("$[?(@.code == 'en')].helpTranslated")).containsExactly(4);
        assertThat((List<Integer>) list.json("$[?(@.code == 'fy')].helpTranslated")).containsExactly(0);
        // The list for everyone stays short, and can be read before logging in (the login page's menu).
        var open = client().get("/api/v1/languages");
        assertThat(open.status()).isEqualTo(200);
        assertThat(open.body()).doesNotContain("messagesTotal").contains("\"fy\"");
    }

    @Test
    void notLoggedInTheBrowserDecides() {
        var response = client().withAcceptLanguage("nl").login("otto", "wrong-password-1");
        assertThat(response.status()).isEqualTo(401);
        assertThat((String) response.json("$.detail")).isEqualTo("Onjuiste gebruikersnaam of wachtwoord.");
    }
}
