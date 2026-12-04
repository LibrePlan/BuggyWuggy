<!-- source: single-sign-on.md 9385749d924ee9338975c17ebd442d325d78f62a machine -->
# Single Sign-on (OpenID Connect) {#single-sign-on-openid-connect}

Technische Dokumentation für Administrator:innen, die BuggyWuggy mit einem Identitätsanbieter
(IdP) wie Keycloak, Microsoft Entra ID oder Authentik verbinden. Single Sign-on ist optional: ohne
Anbieter in der Konfiguration hat BuggyWuggy nur seine eigene Passwortanmeldung.

## Inhaltsverzeichnis {#contents}

1. [Wie es funktioniert](#how-it-works)
2. [Entscheidungen](#decisions)
3. [Einstellungen](#settings)
4. [Konten: Verknüpfen, Erstellen, Platzhalter](#accounts-linking-creating-placeholders)
5. [Gruppensynchronisation](#group-synchronisation)
6. [Passwortanmeldung und Notfallzugriff](#password-login-and-emergency-access)
7. [Ausloggen](#logging-out)
8. [Beispiele pro Identitätsanbieter](#examples-per-identity-provider)
   - [Keycloak](#keycloak)
   - [Microsoft Entra ID](#microsoft-entra-id)
   - [Authentik](#authentik)
   - [Google Workspace](#google-workspace)
   - [GitLab](#gitlab)
   - [Forgejo](#forgejo)
9. [Reverse-Proxy und Zertifikate](#reverse-proxy-and-certificates)
10. [Verwaltung](#administration)
11. [Fehlerbehebung](#troubleshooting)
12. [Testen](#testing)

## Wie es funktioniert {#how-it-works}

BuggyWuggy ist ein OpenID Connect *Vertrauenspartner*, der den **Authorization Code Flow mit
PKCE** (S256) verwendet, als vertraulicher Client (mit einem Client-Secret) oder als öffentlicher Client (ohne).

1. Die Anmeldeseite zeigt einen Button **Anmeldung mit *name*** pro Anbieter an. Dieser verlinkt zu
   `/oauth2/authorization/<id>?next=<page>`.
2. BuggyWuggy leitet den Browser an den IdP mit `state`, `nonce` und einem PKCE Challenge.
3. Nach der Anmeldung am IdP kehrt der Browser zu
   `<BuggyWuggy>/login/oauth2/code/<id>` zurück. BuggyWuggy tauscht den Code gegen Token über eine
   direkte Verbindung zum IdP, prüft das ID Token (Signatur aus dem JWKS des IdP, Aussteller,
   Zielgruppe, Ablaufdatum, nonce) und liest das userinfo-Endpunkt.
4. Der Anspruch `sub` des IdP wird in der Tabelle `user_identity` gesucht. Wenn er noch nicht bekannt ist,
   verknüpft BuggyWuggy ein bestehendes Konto, erstellt eines oder lehnt ab: siehe
   [Konten](#accounts-linking-creating-placeholders).
5. Der Benutzer erhält eine normale BuggyWuggy-Sitzung (Spring Session in der Datenbank), mit den
   Berechtigungen seines BuggyWuggy-Kontos, und landet auf `next`.

Wichtige Fakten:

- **Entdeckung.** Nur der `issuer-uri` ist konfiguriert; die Endpunkte stammen aus
  `<issuer-uri>/.well-known/openid-configuration`. Die Entdeckung erfolgt beim ersten Login, nicht bei
  Start: BuggyWuggy startet auch, wenn der IdP nicht erreichbar ist. Wenn der IdP nicht erreichbar ist,
  wird dies auf der Anmeldeseite angezeigt, und die Entdeckung wird nach einer Minute erneut versucht.
- **Keine Tokens werden gespeichert.** Zugriffs- und Refresh-Tokens werden nach der Anmeldung entsorgt. Nur
  das ID-Token bleibt in der Sitzung des Benutzers, als `id_token_hint` für die Abmeldung am IdP.
  BuggyWuggy ruft keine APIs des IdP im Namen der Benutzer ab.
- **Die Sitzung ist BuggyWuggys.** Ihre Lebensdauer ist die Sitzungstimeout-Dauer von BuggyWuggy, nicht die
  Lebensdauer der Tokens des IdP. Ein Benutzer, der am IdP deaktiviert ist, behält eine BuggyWuggy-Sitzung, die
  bereits geöffnet ist, bis sie abläuft oder er sich abmeldet; deaktivieren Sie das Konto in BuggyWuggy, um es sofort zu beenden (siehe [Verwaltung](#administration)).
- **Mehrere Anbieter** können gleichzeitig konfiguriert werden, jeder mit eigenen Einstellungen.
- **Die Callback-URL** ist `<scheme>://<host>/login/oauth2/code/<id>`, entnommen aus der Anfrage.
  Hinter einem Reverse-Proxy, siehe [Reverse-Proxy](#reverse-proxy-and-certificates).

## Entscheidungen {#decisions}

| Thema | Entscheidung |
|---|---|
| Protokoll | Nur OpenID Connect. SAML und LDAP werden nicht unterstützt; die meisten IdPs, die SAML sprechen, sprechen auch OIDC. |
| Konten bei der ersten Anmeldung | Pro Anbieter: `create-users` (Standard **false**: ein Administrator erstellt das Konto zuerst, für Umgebungen mit hoher Sicherheit). |
| Bestehende Konten | Bei der ersten Anmeldung über ein verifiziertes E-Mail-Adresse (Standard), über einen Benutzernamen oder gar nicht verknüpft. |
| Platzhalter aus Imports | Werden zum Benutzerkonto, sobald sie verknüpft sind, sodass importierte Vorgänge und Anmerkungen ihrem gehören. |
| Gruppen | Optional: die Mitgliedschaft in den gemappten BuggyWuggy-Gruppen folgt dem IdP. |
| Passwortanmeldung | `all`, `system-admins` oder `none`. |
| Zwei-Faktor-Anmeldung | Eine Single-Sign-on-Anmeldung fragt nicht nach dem eigenen zweiten Faktor von BuggyWuggy; MFA muss am IdP erzwungen werden. |
| Ausloggen | Auch am IdP (RP-initiiertes Ausloggen), wenn der IdP dies unterstützt. |
| Tokens | Nie im Datenbank gespeichert. |

## Einstellungen {#settings}

Single Sign-on wird in der Konfigurationsdatei (siehe
[Konfigurationsdatei](installation.md#configuration-file)) unter `buggywuggy.security.sso` konfiguriert.
Listen und Maps können nicht gut als Umgebungsvariablen angegeben werden, also verwenden Sie die Datei für Anbieter;
der Client-Secret kann dennoch aus der Umgebung kommen (siehe unten).

```yaml
buggywuggy:
  security:
    sso:
      password-login: all               # all | system-admins | none
      providers:
        keycloak:                       # the id: lower-case letters, digits and -, at most 40
          display-name: Company login   # on the button "Log in with Company login"
          issuer-uri: https://sso.example.org/realms/example
          client-id: buggywuggy
          client-secret: change-me      # empty: public client (PKCE only)
          scopes: [openid, profile, email]
          username-claim: preferred_username
          create-users: false
          link-users-by: email          # email | username | none
          groups-claim: groups          # empty: no group synchronisation
          group-mapping:
            - idp-group: buggywuggy-admins
              group: administrators
          logout-at-provider: true
```

| Einstellung | Standard | Bedeutung |
|---|---|---|
| `password-login` | `all` | Wer sich mit einem BuggyWuggy-Passwort anmelden darf: alle, nur Systemadministratoren oder niemand. Umgebungsvariable `BUGGYWUGGY_SSO_PASSWORD_LOGIN`. Siehe [Passwort-Login](#password-login-and-emergency-access). |
| `providers.<id>` | — | Ein Eintrag pro IdP. Die ID ist Teil der URLs (`/oauth2/authorization/<id>`, die Rückruf-URL) und wird mit jeder verknüpften Identität gespeichert: ändern Sie sie später nicht, sonst werden alle Benutzer neu verknüpft. |
| `display-name` | die ID | Name auf der Anmelde-Schaltfläche und in der Verwaltung. |
| `issuer-uri` | — (erforderlich) | Der Aussteller genau wie der IdP ihn in seinem Entdeckungs-Dokument schreibt, einschließlich eines abschließenden `/`, wenn vorhanden. |
| `client-id` | — (erforderlich) | Die Client-ID (Anwendung) bei der IdP registriert. |
| `client-secret` | leer | Der Client-Secret. Leer: ein öffentlicher Client, authentifiziert durch PKCE allein. |
| `scopes` | `openid, profile, email` | Muss `openid` enthalten. Fügen Sie den Bereich hinzu, der die Gruppenanspruch gibt, wenn der IdP einen benötigt (z. B. `groups`). |
| `username-claim` | `preferred_username` | Anspruch mit dem Benutzernamen für neue Konten und für `link-users-by: username`. Muss mit den Benutzernamen-Regeln von BuggyWuggy übereinstimmen: 2–100 Buchstaben, Ziffern und `. _ @ + -`. |
| `create-users` | `false` | `true`: jemand, den der IdP kennt, aber BuggyWuggy nicht erhält, bei der ersten Anmeldung in der Gruppe `users`. `false`: sie werden abgelehnt, bis ein Administrator das Konto erstellt. |
| `link-users-by` | `email` | Wie eine erste Anmeldung ein bestehendes Konto findet: `email` (nur wenn der IdP angibt, dass die Adresse verifiziert ist, `email_verified`), `username` (die `username-claim`) oder `none`. |
| `groups-claim` | leer | Anspruch mit den Gruppen des Benutzers bei der IdP (eine Liste von Namen oder ein Name). Leer: Gruppen werden nicht synchronisiert. |
| `group-mapping` | leer | Liste von `idp-group` → `group` (eine BuggyWuggy-Gruppe). Benötigt `groups-claim`. |
| `logout-at-provider` | `true` | Ausloggen von BuggyWuggy beendet auch die Sitzung bei der IdP. |

Der Client-Secret als Umgebungsvariable, z. B. in `/etc/buggywuggy/buggywuggy.env`
(Großschreibung, `.` und `-` werden zu `_`):

```sh
BUGGYWUGGY_SECURITY_SSO_PROVIDERS_KEYCLOAK_CLIENT_SECRET=...
```

BuggyWuggy weigert sich, zu starten, wenn ein Anbieter `issuer-uri` oder `client-id` fehlt, wenn die
Bereiche `openid` fehlen, wenn `group-mapping` ohne `groups-claim` gesetzt ist und wenn
`password-login` nicht `all` ist, während kein Anbieter konfiguriert ist (niemand könnte sich anmelden).

### Was Sie beim IdP registrieren müssen {#what-to-register-at-the-idp}

| Element | Wert |
|---|---|
| Client-Typ | OpenID Connect, vertraulich (mit Geheimnis) — oder öffentlich mit PKCE |
| Grant / Flow | Authorization Code (Standardflow). Kein impliziter Flow, kein Password Grant. |
| Redirect-URI (Zurückruf-URI) | `https://bugs.example.org/login/oauth2/code/<id>` |
| Post-Logout-Redirect-URI | `https://bugs.example.org/login` |
| PKCE | S256 (kann verpflichtend sein) |
| Scopes | `openid profile email` (+ der Gruppen-Scope, falls vorhanden) |

## Konten: Verknüpfen, Erstellen, Platzhalter {#accounts-linking-creating-placeholders}

Bei jedem Login identifiziert der IdP's `sub` (Subjekt) den Benutzer: Es ist bei dem IdP stabil, im Gegensatz zu
einem Benutzernamen oder einer E-Mail-Adresse. Ein bekannter `(provider, sub)` führt immer zum selben Konto, selbst
wenn der Name oder die Adresse des Benutzers am IdP sich ändert.

Bei der **ersten** Anmeldung mit einem Anbieter (einem unbekannten `sub`):

1. **Verknüpfen** Sie ein bestehendes Konto, wie `link-users-by` sagt:
   - `email` — das Konto mit der gleichen E-Mail-Adresse (fallunterscheidend). Nur wenn der
     IdP `email_verified: true` setzt; andernfalls wird die Anmeldung mit *"Ihre E-Mail-
     Adresse ist nicht verifiziert am Identitätsanbieter"* abgelehnt, weil sonst jeder
     durch Eingabe der Adresse bei einem IdP, der Adressen nicht prüft, ein Konto beanspruchen könnte.
   - `username` — das Konto, dessen Benutzername dem `username-claim` entspricht. Nur verwenden Sie dies
     wenn Benutzernamen am IdP von Administratoren vergeben werden (keine Selbstregistrierung),
     weil es das BuggyWuggy-Konto an jeden überträgt, der diesen Namen am IdP hat.
   - `none` — keine Verknüpfung; mit `create-users: true` wird ein neues Konto erstellt, andernfalls wird
     die Anmeldung abgelehnt.
2. Andernfalls mit `create-users: true` **erstellen** Sie ein Konto: Benutzername aus
   `username-claim`, Anzeigename aus `name`, E-Mail-Adresse aus `email`, Mitglied der Gruppe `users`,
   ohne Passwort. Abgelehnt, wenn der Benutzername oder die E-Mail-Adresse bereits von einem anderen Konto genutzt wird
   (verknüpfen Sie dieses, oder fragen Sie den Administrator).
3. Andernfalls **ablehnen**: *"Sie haben noch kein BuggyWuggy-Konto. Fragen Sie Ihren Administrator, um
   eines zu erstellen."*

Ein Konto kann pro Anbieter mit einer Identität verknüpft werden. Ein inaktives Konto kann sich nicht anmelden,
auch nicht über Single Sign-on.

**Nur SSO-Konten.** Wenn ein Anbieter konfiguriert ist, kann ein Administrator einen Benutzer
mit **Single Sign-on nur (kein Passwort)** erstellen (Verwaltung → Benutzer → Benutzer erstellen). Solch ein
Benutzer kann sich nur über einen IdP anmelden; sein Profil hat keinen Passwortbereich, und die Benutzerliste zeigt ihn mit dem Abzeichen *Nur SSO*. Ein Administrator kann ihm immer noch ein Passwort geben
mit **Passwort festlegen**.

**Platzhalter aus Importen.** Importer erstellen *Platzhalter*-Konten für Autoren, die kein BuggyWuggy-Konto haben (inaktiv, kein Passwort, keine E-Mail-Adresse). Wenn eine erste Anmeldung einen Platzhalter verknüpft, wird er zu einem normalen aktiven Konto: Vorgänge, Anmerkungen und Geschichte, die unter diesem Namen importiert wurden, gehören dann dem Benutzer. Da Platzhalter **keine E-Mail-Adresse** haben, werden sie mit `link-users-by: username` gefunden — der Platzhalter-Name ist der Name des Autors im alten Tracker, also dies funktioniert nur, wenn dieser dem Benutzernamen am IdP entspricht. Andernfalls kann ein Administrator der Platzhalter die E-Mail-Adresse des Benutzers zuerst geben, damit `link-users-by: email` sie findet.

**Hochsicherheitskonfiguration.** Behalten Sie `create-users: false` (den Standard) und `link-users-by:
email` oder `username` bei: nur Konten, die ein Administrator erstellt hat, können sich anmelden. Machen Sie sie zu SSO-only
und setzen Sie `password-login: system-admins` oder `none`.

## Gruppen-Synchronisation {#group-synchronisation}

Mit `groups-claim` und `group-mapping` folgt die Mitgliedschaft jeder **zugeordneten** BuggyWuggy-Gruppe der IdP bei jedem Login: ein Nutzer in `idp-group` wird zur `group` hinzugefügt, ein Nutzer, der nicht darin ist, wird entfernt. Gruppen, die nicht in der Zuordnung vorkommen, bleiben unverändert, sodass sie weiterhin manuell in BuggyWuggy verwaltet werden können. Mehrere IdP-Gruppen können auf dieselbe BuggyWuggy-Gruppe abgebildet werden; dann reicht die Mitgliedschaft in einer von ihnen aus.

- Die BuggyWuggy-Gruppen müssen vorhanden sein (Verwaltung → Gruppen). Eine Zuordnung zu einer fehlenden Gruppe wird mit einer Warnung im Log übersprungen.
- Änderungen bei der IdP werden beim nächsten Login wirksam, nicht während einer offenen Sitzung.
- Die Zuordnung zu `administrators` überträgt die BuggyWuggy-Verwaltung an die Person, die diese Gruppe bei der IdP verwaltet. Das Flag *Systemadministrator* wird nie über Single Sign-on gesetzt.
- Einige IdPs senden Gruppen-IDs oder vollständige Pfade anstelle von Namen (siehe Beispiele); schreiben Sie sie in `idp-group` genau so, wie sie im Token erscheinen.

## Passwortanmeldung und Notfallzugriff {#password-login-and-emergency-access}

| `password-login` | Anmeldeseite | Passwortanmeldung |
|---|---|---|
| `all` | IdP-Buttons und das Passwortformular darunter | alle mit einem Passwort |
| `system-admins` | IdP-Buttons; das Passwortformular hinter dem Link *Administratoranmeldung mit Passwort* | nur Systemadministratoren |
| `none` | Nur IdP-Buttons | niemand (`POST /api/v1/auth/login` antwortet mit 403) |

Mit `system-admins` erhält ein Benutzer, der kein Systemadministrator ist, dieselbe Antwort wie bei
einem falschen Passwort, sodass das Anmeldeformular nicht verrät, welche Passwörter richtig sind.

**Notfallzugriff.** Mit `system-admins` kann ein Systemadministrator mit einem Passwort immer
einloggen, auch wenn der IdP ausfällt — empfohlen für Produktionsumgebungen. Mit `none` sperrt ein Ausfall des
IdP alle Benutzer aus; um Zugriff zu erhalten, setzen Sie `BUGGYWUGGY_SSO_PASSWORD_LOGIN=all` (oder
`system-admins`) in der Umgebung und starten Sie BuggyWuggy neu.

**Zwei-Faktor-Anmeldung.** Die eigene Zwei-Faktor-Anmeldung von BuggyWuggy (`BUGGYWUGGY_TWO_FACTOR=true`)
gilt nur für Passwortanmeldungen. Eine Single Sign-on-Anmeldung wird als vertrauenswürdig angesehen, da sie vom IdP kommt:
konfigurieren Sie MFA dort (in Keycloak: *Authentication → Required actions → Configure OTP*, oder
einen bedingten OTP-Fluss; in Entra ID: Conditional Access).

## Abmeldung {#logging-out}

Mit `logout-at-provider: true` (der Standardwert), beendet **Abmelden** in BuggyWuggy die
BuggyWuggy-Sitzung und sendet den Browser anschließend an den `end_session_endpoint` des IdP mit
`id_token_hint`, `client_id` und `post_logout_redirect_uri=<BuggyWuggy>/login`. Der IdP beendet
seine eigene Sitzung (so fragt der nächste **Anmeldung mit …** erneut nach dem Passwort) und kehrt zurück
zur Login-Seite von BuggyWuggy. Registrieren Sie diese URL als erlaubte Weiterleitungs-URI nach der Abmeldung beim IdP;
ansonsten zeigt der IdP seine eigene „abgemeldete“ Seite an.

Wenn der IdP keinen `end_session_endpoint` in seinem Entdeckungs-Dokument hat (Google, GitLab,
Forgejo), oder mit `logout-at-provider: false`, endet nur die BuggyWuggy-Sitzung; der Benutzer bleibt
bei der IdP angemeldet. Die Rückkanal-Abmeldung (der IdP beendet BuggyWuggy-Sitzungen) wird nicht
unterstützt.

Für die REST API: `POST /api/v1/auth/logout` antwortet `204` nach einer Passwort-Anmeldung und `200`
mit `{"redirectUrl": "..."}` nach einer Single-Sign-On-Anmeldung.

## Beispiele pro Identitätsanbieter {#examples-per-identity-provider}

In allen Beispielen läuft BuggyWuggy unter `https://bugs.example.org`. Ersetzen Sie Hostnamen, IDs und
Geheimnisse.

### Keycloak {#keycloak}

In der Admin-Konsole von Keycloak (Version 26):

1. Wählen Sie einen bestehenden Realm aus oder erstellen Sie einen neuen (hier `example`).
2. **Clients → Client erstellen**: geben Sie *OpenID Connect* ein, Client ID `buggywuggy`, Name
   `BuggyWuggy`. Als nächstes: *Client-Authentifizierung* **aktiviert**, *Standard-Flow* aktiviert, *Direkter Zugriff
   über Gewährung* deaktiviert. Als nächstes:
   - *Gültige Umleitungs-URIs*: `https://bugs.example.org/login/oauth2/code/keycloak`
   - *Gültige URIs nach Logout*: `https://bugs.example.org/login`
   - *Web-Origins*: `+`
3. Reiter **Anmeldeinformationen**: kopieren Sie den *Client-Secret*.
4. Reiter **Erweitert → Erweiterte Einstellungen**: *Proof Key for Code Exchange Code Challenge Method*
   `S256` (optional, erzwingt PKCE).
5. Gruppen: **Client-Scope → buggywuggy-dedicated → Neuen Mapper konfigurieren → Gruppenmitgliedschaft**: Name `groups`, *Token-Claim-Name* `groups`, *Vollständiger Gruppenpfad* **aus**, *In ID-Token*, *Zugriffstoken* und *userinfo* aktiviert.
6. Stellen Sie sicher, dass die Benutzer eine E-Mail-Adresse haben mit *E-Mail bestätigt* aktiviert (oder lassen Sie Keycloak die Adressen bestätigen: *Realm-Einstellungen → Anmeldung → E-Mail bestätigen*).

```yaml
buggywuggy:
  security:
    sso:
      password-login: system-admins
      providers:
        keycloak:
          display-name: Keycloak
          issuer-uri: https://sso.example.org/realms/example
          client-id: buggywuggy
          client-secret: ${KEYCLOAK_SECRET}
          create-users: true
          link-users-by: email
          groups-claim: groups
          group-mapping:
            - idp-group: buggywuggy-admins
              group: administrators
            - idp-group: developers
              group: developers
```

(`${KEYCLOAK_SECRET}` wird aus der Umgebungsvariable mit dem gleichen Namen ausgefüllt.)

Der gleiche Client als **Realm-Import** (Teilimport über *Realm-Einstellungen → Aktion → Teilimport*, oder `kc.sh import`), wie von BuggyWuggys eigenen Tests verwendet
(`server/src/test/resources/sso/keycloak-realm.json`):

```json
{
  "clientId": "buggywuggy",
  "name": "BuggyWuggy",
  "protocol": "openid-connect",
  "publicClient": false,
  "secret": "change-me",
  "standardFlowEnabled": true,
  "directAccessGrantsEnabled": false,
  "redirectUris": ["https://bugs.example.org/login/oauth2/code/keycloak"],
  "webOrigins": ["+"],
  "attributes": {
    "post.logout.redirect.uris": "https://bugs.example.org/login",
    "pkce.code.challenge.method": "S256"
  },
  "protocolMappers": [{
    "name": "groups",
    "protocol": "openid-connect",
    "protocolMapper": "oidc-group-membership-mapper",
    "config": {
      "full.path": "false", "claim.name": "groups",
      "id.token.claim": "true", "access.token.claim": "true", "userinfo.token.claim": "true"
    }
  }]
}
```

Mit *Vollständiger Gruppenpfad* aktiviert, hat der Anspruch `/parent/child` Pfade; schreiben Sie `idp-group` auf die gleiche Weise.

### Microsoft Entra ID {#microsoft-entra-id}

Im Entra Admin-Zentrum: **App-Registrierungen → Neue Registrierung**:

1. Name `BuggyWuggy`, *Konten in dieser organisatorischen Verzeichnis nur*, Umleitungs-URI
   Plattform **Web**: `https://bugs.example.org/login/oauth2/code/entra`.
2. **Authentifizierung → Web → Umleitungs-URIs**: fügen Sie `https://bugs.example.org/login` hinzu;
   Entra ID kehrt nur zu einem post-Logout-URI um, der als Umleitungs-URI registriert ist.
3. **Zertifikate & Geheimnisse → Neues Clientgeheimnis**: kopieren Sie den *Wert* (nicht die ID). Notieren Sie den
   Ablaufdatum: BuggyWuggy-Logins scheitern, sobald es abgelaufen ist.
4. **Tokenkonfiguration → Optionalen Anspruch hinzufügen → ID**: `email`, `preferred_username`.
   Für Gruppen: **Gruppenanspruch hinzufügen → Sicherheitsgruppen**, ID-Token *Gruppen-ID*.
5. Kopieren Sie die *Verzeichnis (Mandant) ID* und *Anwendungs-ID (Client)* aus **Übersicht**.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        entra:
          display-name: Microsoft
          issuer-uri: https://login.microsoftonline.com/<tenant-id>/v2.0
          client-id: <application-id>
          client-secret: ${ENTRA_SECRET}
          username-claim: preferred_username   # the UPN, e.g. alice@example.org
          create-users: true
          link-users-by: username
          groups-claim: groups
          group-mapping:
            - idp-group: 3f2504e0-4f89-11d3-9a0c-0305e82c3301   # object id of the Entra group
              group: administrators
```

Hinweise:

- Verwenden Sie die Mandanten-ID im Aussteller, nicht `common` oder `organizations`: der Aussteller in den
  Token muss gleich `issuer-uri` sein.
- Entra ID sendet **nicht** `email_verified`, also weigert sich `link-users-by: email`, bestehende Konten zu verknüpfen.
  Verwenden Sie `username` (BuggyWuggy-Benutzernamen entsprechen dem UPN) oder `none`, oder
  lassen Sie Administratoren die Konten mit übereinstimmenden Benutzernamen erstellen.
- Der Gruppenanspruch enthält die Gruppen **Objekt-IDs**, nicht die Namen. Benutzer in mehr als 200 Gruppen
  erhalten überhaupt keinen Gruppenanspruch (*Gruppen-Überladung*); weisen Sie die relevanten Gruppen der
  Anwendung zu (*Enterprise-Anwendungen → BuggyWuggy → Eigenschaften → Zuordnung erforderlich*,
  und *Tokenkonfiguration → Gruppen, die der Anwendung zugewiesen sind*) um unter diesem Wert zu bleiben.

### Authentik {#authentik}

In Authentik: **Anwendungen → Anbieter → Erstellen → OAuth2/OpenID-Anbieter**:

- *Client-Typ* Vertraulich; *Umbiege-URIs*: `https://bugs.example.org/login/oauth2/code/authentik`
  (streng); Signatur-Schlüssel: der Standardzertifikat.
- *Erweiterte Protokoll-Einstellungen → Scopes*: `openid`, `email`, `profile` (die Standard-
  `profile` Scope-Zuordnung enthält den Anspruch `groups` mit Gruppennamen).
- Danach **Anwendungen → Erstellen** mit Slug `buggywuggy` und diesem Anbieter.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        authentik:
          display-name: Authentik
          issuer-uri: https://auth.example.org/application/o/buggywuggy/
          client-id: <client id>
          client-secret: ${AUTHENTIK_SECRET}
          create-users: true
          groups-claim: groups
          group-mapping:
            - idp-group: BuggyWuggy Admins
              group: administrators
```

Der Aussteller endet mit `/`. Authentik sendet `email_verified: false`, es sei denn, es ist anders konfiguriert: für `link-users-by: email`, erstellen Sie eine Scope-Zuordnung, die `"email_verified": True` für Adressen zurückgibt, die Sie vertrauen, oder verwenden Sie `username`.

### Google Workspace {#google-workspace}

Im Google Cloud Console der Organisation: **APIs & Services → OAuth Einwilligungsbildschirm**
mit *User type* **Internal** (nur Konten der Workspace-Organisation), dann
**Credentials → Create credentials → OAuth client ID**, Typ *Web application*, autorisierte
Umschleifendatei `https://bugs.example.org/login/oauth2/code/google`.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        google:
          display-name: Google
          issuer-uri: https://accounts.google.com
          client-id: <id>.apps.googleusercontent.com
          client-secret: ${GOOGLE_SECRET}
          username-claim: email        # Google sends no preferred_username
          create-users: false
          link-users-by: email
```

Google sendet keine Gruppen und hat keinen Logout-Endpunkt. **Wichtig:** mit einem *External* Einwilligungsbildschirm kann jedes Google-Konto weltweit anmelden; dann behalten Sie `create-users: false`, damit nur
Konten, die ein Administrator erstellt hat, Zugang erhalten.

### GitLab {#gitlab}

In GitLab: **Admin-Bereich → Anwendungen → Neue Anwendung** (oder unter einer Gruppe: *Einstellungen →
Anwendungen*): Umleitungs-URI `https://bugs.example.org/login/oauth2/code/gitlab`,
*Vertraulich* aktiviert, Bereiche `openid`, `profile`, `email`.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        gitlab:
          display-name: GitLab
          issuer-uri: https://gitlab.example.org
          client-id: <application id>
          client-secret: ${GITLAB_SECRET}
          create-users: true
          link-users-by: username
          groups-claim: groups
          group-mapping:
            - idp-group: acme/buggywuggy-admins     # full path of the GitLab group
              group: administrators
```

GitLab's `groups` Anspruch (vom userinfo-Endpunkt) enthält vollständige Gruppenpfade. GitLab verfügt über
keinen Logout-Endpunkt für Anwendungen.

### Forgejo {#forgejo}

In Forgejo: **Site administration → Integrations → Applications** (oder *Settings →
Applications* eines Benutzers oder einer Organisation): Name `BuggyWuggy`, Umleitungs-URI
`https://bugs.example.org/login/oauth2/code/forgejo`, *Confidential client* aktiviert.

```yaml
buggywuggy:
  security:
    sso:
      providers:
        forgejo:
          display-name: Forgejo
          issuer-uri: https://git.example.org/
          client-id: <client id>
          client-secret: ${FORGEJO_SECRET}
          scopes: [openid, profile, email, groups]
          create-users: true
          link-users-by: username
          groups-claim: groups
          group-mapping:
            - idp-group: acme:owners       # organisation:team
              group: administrators
```

Der Aussteller ist Forgejos `ROOT_URL`, mit dem nachgestellten `/`. Mit dem Umfang `groups` enthält der
`groups`-Anspruch Namen von Organisationen und `organisation:team`-Einträge. Forgejo verfügt über keinen
Logout-Endpunkt.

## Reverse Proxy und Zertifikate {#reverse-proxy-and-certificates}

**Hinter einem Reverse-Proxy** muss BuggyWuggy seinen öffentlichen Schema- und Hostnamen kennen, sowohl für die
Callback-URL, die es an den IdP sendet, als auch die, die es überprüft, wenn der Browser zurückkehrt. Stellen Sie dies wie
beschrieben in [HTTPS mit einem Reverse-Proxy](installation.md#https-with-a-reverse-proxy) ein:

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Ohne `SERVER_FORWARD_HEADERS_STRATEGY=framework` sendet BuggyWuggy
`http://localhost:8080/login/oauth2/code/<id>` als Callback, was der IdP ablehnt (*ungültiger
redirect_uri*).

**Das Zertifikat des IdP** muss von Java als vertrauenswürdig erachtet werden. Ein Zertifikat von einem öffentlichen CA funktioniert so wie es ist.
Für einen internen CA fügen Sie es einem Truststore hinzu und weisen Sie Java darauf hin, z. B. in
`/etc/buggywuggy/buggywuggy.env`:

```sh
# keytool -importcert -alias company-ca -file company-ca.pem \
#         -keystore /etc/buggywuggy/truststore.p12 -storetype PKCS12 -storepass changeit -noprompt
# (also import the default CAs if other HTTPS connections, e.g. to the mail server, need them:
#  keytool -importkeystore -srckeystore $JAVA_HOME/lib/security/cacerts -srcstorepass changeit
#          -destkeystore /etc/buggywuggy/truststore.p12 -deststorepass changeit)
JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/etc/buggywuggy/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit
```

BuggyWuggy verbindet sich direkt mit dem IdP (Entdeckung, Token, userinfo und JWKS-Endpunkte): der
IdP muss vom Server aus erreichbar sein, nicht nur von den Browsern der Benutzer, und unter demselben
Hostnamen wie in `issuer-uri`.

**Uhr.** ID-Tokens werden auf Ablauf überprüft; stellen Sie die Uhren von BuggyWuggy und dem IdP
synchron (NTP).

## Administration {#administration}

- **Administration → Benutzer → *Benutzer*** hat einen Abschnitt **Single Sign-on** mit den Anbietern, die
  der Benutzer verknüpft ist, die E-Mail-Adresse, die der IdP gegeben hat, und das erste und letzte Login. **Verknüpfung entfernen**
  entfernt die Verknüpfung und loggt den Benutzer überall aus; ihr nächstes Login mit diesem Anbieter ist ein
  erster Login wieder (verknüpft, erstellt oder abgelehnt gemäß den Einstellungen des Anbieters). Nutzen Sie es, wenn ein
  Konto falsch verknüpft wurde, oder der IdP ersetzt wurde.
- **Deaktivieren** eines Benutzers beendet ihre Sitzungen und blockiert auch Single Sign-on-Logins.
- Benutzer, die sich nur über einen IdP anmelden, haben kein Passwort: das Badge *Nur SSO*. *Passwort setzen*
  gibt ihnen eines (nützlich für einen Systemadministrator mit `password-login: system-admins`).
- Der Log (`journalctl -u buggywuggy`) zeigt jedes SSO-Login, die Verknüpfung, die Kontenerstellung und Gruppenänderung auf Ebene INFO an, und abgelehnte oder fehlgeschlagene Logins mit ihrem Grund.

Die Datenbanktabelle ist `user_identity` (siehe [Domain model](../../domain-model.md)):

```sql
select u.username, i.provider, i.subject, i.email, i.created_at, i.last_login_at
from user_identity i join user_account u on u.id = i.user_id order by u.username;
```

## Problembehandlung {#troubleshooting}

Die Anmeldeseite zeigt eine Nachricht an; der Log von BuggyWuggy enthält die Details.

| Nachricht auf der Anmeldeseite | Ursache und Lösung |
|---|---|
| *Der Identitätsanbieter kann derzeit nicht erreicht werden* | Die Entdeckung bei `<issuer-uri>/.well-known/openid-configuration` ist fehlgeschlagen (falsche URI, DNS, Firewall, Zertifikat). Der Log enthält die Ausnahme. BuggyWuggy versucht nach einer Minute erneut. |
| *Dieser Single-Sign-On-Anbieter ist nicht konfiguriert* | Die ID in der URL ist nicht in der Konfiguration enthalten (ein altes Lesezeichen oder die ID wurde umbenannt). |
| *Sie haben noch kein BuggyWuggy-Konto* | `create-users: false` und kein bestehendes Konto wurde von `link-users-by` gefunden. Erstellen Sie das Konto (nur SSO) mit der gleichen E-Mail-Adresse oder Benutzername. |
| *Ihre E-Mail-Adresse ist beim Identitätsanbieter nicht verifiziert* | Ein Konto mit dieser Adresse existiert, aber der IdP sendet `email_verified: false` oder nichts (Entra ID). Verifizieren Sie die Adresse beim IdP oder verwenden Sie `link-users-by: username`. |
| *Ihr BuggyWuggy-Konto wurde deaktiviert* | Aktivieren Sie das Konto unter Verwaltung → Benutzer. |
| *Ein Konto mit Ihrem Benutzernamen / E-Mail-Adresse existiert bereits* | `create-users: true` wollte ein Konto erstellen, aber der Name oder die Adresse wird von einem Konto verwendet, das nicht verknüpft wurde. Verknüpfen Sie über dieses Attribut oder ändern Sie eines der Konten. |
| *bereits mit einer anderen Identität bei diesem Anbieter verknüpft* | Das Konto ist mit einer anderen `sub` des gleichen Anbieters verknüpft (z. B. das IdP-Konto wurde erneut erstellt). **Verknüpfung entfernen** unter Verwaltung → Benutzer. |
| *Ihr Benutzername beim Identitätsanbieter kann nicht verwendet werden* | Die `username-claim` fehlt oder stimmt nicht mit den Benutzernamen-Regeln von BuggyWuggy überein. Wählen Sie einen anderen Anspruch (z. B. `email`). |
| *Der Identitätsanbieter gab keine E-Mail-Adresse* | Fügen Sie den Bereich `email` hinzu und stellen Sie sicher, dass der Benutzer eine Adresse beim IdP hat. |
| *Die Anmeldung beim Identitätsanbieter wurde abgebrochen* | Der Benutzer hat abgebrochen oder die Zustimmung verweigert. |
| *Die Anmeldung mit Single-Sign-On hat nicht funktioniert* | Siehe den Log: z. B. `invalid_redirect_uri` / *redirect_uri mismatch* (Proxy-Header, siehe oben), `invalid_client` (falscher Client-Secret oder er ist abgelaufen), `invalid_id_token` (Aussteller unterscheidet sich von `issuer-uri`, oft ein fehlender oder zusätzlicher abschließender `/`; oder Uhren sind nicht synchron). |

Andere Symptome:

- **Der IdP sagt *Ungültige Umleitungs-URI*** vor dem Anmeldeformular: die Callback-URL, die BuggyWuggy gesendet hat, ist nicht registriert. Schauen Sie auf den `redirect_uri`-Parameter in der Adressleiste des Browsers;
  `http://` oder der falsche Host bedeutet, dass die oben genannten Proxy-Einstellungen fehlen.
- **Nach dem Abmelden zeigt der IdP seine eigene Seite** anstelle zurückzukehren: registrieren Sie
  `https://bugs.example.org/login` als post-logout Umleitungs-URI.
- **Gruppen werden nicht synchronisiert:** decodieren Sie den ID-Token oder userinfo (Log Ebene
  `org.springframework.security=DEBUG`, vorübergehend) und prüfen Sie den Anspruchsnamen und die genauen
  Gruppenwerte; prüfen Sie, ob die BuggyWuggy-Gruppe existiert.

## Testing {#testing}

Die Integrationstests von BuggyWuggy (`SsoIntegrationTest`, `SsoTwoFactorIntegrationTest`) melden sich
über einen echten OIDC-Anbieter an:

- standardmäßig **Keycloak** in einem Container (Testcontainers, Bild
  `quay.io/keycloak/keycloak:26.8.1`) mit dem Realm
  `server/src/test/resources/sso/keycloak-realm.json`;
- mit `BUGGYWUGGY_TEST_OIDC=mock` einem kleinen OIDC-Anbieter innerhalb des Test-JVM (Code-Flow, PKCE,
  RS256 ID-Token, Benutzerinformationen, Sitzungsende), wie bei den CI-Runner.

Um Single Sign-on manuell mit demselben Realm zu testen:

```sh
docker run --rm -p 127.0.0.1:18180:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v $PWD/server/src/test/resources/sso/keycloak-realm.json:/opt/keycloak/data/import/realm.json:ro \
  quay.io/keycloak/keycloak:26.8.1 start-dev --import-realm
```

und konfigurieren Sie den Anbieter mit `issuer-uri: http://localhost:18180/realms/buggywuggy`,
`client-id: buggywuggy`, `client-secret: test-secret`. Die Benutzer sind `alice`, `bob`, `carol`
und `dave`, jeweils mit dem Passwort `<name>-password`; `alice` ist in der Gruppe
`buggywuggy-admins`, und `carol` E-Mail-Adresse ist nicht verifiziert.
