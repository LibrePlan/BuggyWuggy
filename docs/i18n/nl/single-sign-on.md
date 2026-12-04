<!-- source: single-sign-on.md 9385749d924ee9338975c17ebd442d325d78f62a machine -->
# Single Sign-On (OpenID Connect) {#single-sign-on-openid-connect}

Technische documentatie voor beheerders die BuggyWuggy verbinden met een identiteitsprovider
(IdP) zoals Keycloak, Microsoft Entra ID of Authentik. Single sign-on is optioneel: zonder
providers in de configuratie heeft BuggyWuggy alleen zijn eigen wachtwoordlogin.

## Inhoud {#contents}

1. [Hoe het werkt](#how-it-works)
2. [Beslissingen](#decisions)
3. [Instellingen](#settings)
4. [Accounts: koppelen, aanmaken, tijdelijke waarden](#accounts-linking-creating-placeholders)
5. [Groepsynchronisatie](#group-synchronisation)
6. [Wachtwoordlogin en noodgevalstoegang](#password-login-and-emergency-access)
7. [Uitloggen](#logging-out)
8. [Voorbeelden per identiteitsprovider](#examples-per-identity-provider)
   - [Keycloak](#keycloak)
   - [Microsoft Entra ID](#microsoft-entra-id)
   - [Authentik](#authentik)
   - [Google Workspace](#google-workspace)
   - [GitLab](#gitlab)
   - [Forgejo](#forgejo)
9. [Reverse proxy en certificaten](#reverse-proxy-and-certificates)
10. [Beheer](#administration)
11. [Probleemoplossing](#troubleshooting)
12. [Testen](#testing)

## Hoe werkt het {#how-it-works}

BuggyWuggy is een OpenID Connect *relying party* die de **authorization code flow met
PKCE** (S256) gebruikt, als een vertrouwelijk client (met een client secret) of een openbare client (zonder).

1. De loginpagina toont een knop **Log in met *naam*** per provider. Het linkt naar
   `/oauth2/authorization/<id>?next=<page>`.
2. BuggyWuggy stuurt de browser naar de IdP met `state`, `nonce` en een PKCE challenge.
3. Na de login bij de IdP, keert de browser terug naar
   `<BuggyWuggy>/login/oauth2/code/<id>`. BuggyWuggy wisselt de code om naar tokens via een
   directe verbinding met de IdP, controleert het ID token (handtekening van de IdP's JWKS, uitgever,
   publiek, vervaldatum, nonce) en leest de userinfo endpoint.
4. De claim `sub` van de IdP wordt opgezocht in de tabel `user_identity`. Als het niet bekend is,
   linkt BuggyWuggy een bestaand account, maakt er een, of weigert het: zie
   [Accounts](#accounts-linking-creating-placeholders).
5. De gebruiker krijgt een normale BuggyWuggy sessie (Spring Session in de database), met de
   rechten van zijn BuggyWuggy account, en komt terecht op `next`.

Belangrijke feiten:

- **Ontdekking.** Alleen de `issuer-uri` is geconfigureerd; de endpoints komen van
  `<issuer-uri>/.well-known/openid-configuration`. Ontdekking gebeurt bij de eerste login, niet bij
  opstarten: BuggyWuggy start ook als de IdP offline is. Als de IdP niet bereikbaar is,
  zegt de loginpagina dat, en wordt ontdekking opnieuw geprobeerd na minstens een minuut.
- **Geen tokens worden opgeslagen.** Access en refresh tokens worden na de login verworpen. Alleen
  het ID token blijft in de gebruikerssessie, als `id_token_hint` voor het uitloggen bij de IdP.
  BuggyWuggy roept geen APIs van de IdP op namens gebruikers.
- **De sessie is van BuggyWuggy.** De levensduur is de sessietijd van BuggyWuggy, niet de
  levensduur van de tokens van de IdP. Een gebruiker die is gedeactiveerd bij de IdP behoudt een BuggyWuggy sessie die
  al open is totdat deze verloopt of ze uitloggen; de account in BuggyWuggy deactiveren om het direct te beëindigen (zie [Beheer](#administration)).
- **Meerdere providers** kunnen tegelijkertijd worden geconfigureerd, elk met hun eigen instellingen.
- **De callback URL** is `<scheme>://<host>/login/oauth2/code/<id>`, genomen uit de aanvraag.
  Achter een reverse proxy, zie [Reverse proxy](#reverse-proxy-and-certificates).

## Beslissingen {#decisions}

| Onderwerp | Beslissing |
|---|---|
| Protocol | Alleen OpenID Connect. SAML en LDAP worden niet ondersteund; de meeste IdPs die SAML gebruiken, gebruiken ook OIDC. |
| Accounts bij de eerste aanmelding | Per provider: `create-users` (standaard **false**: een beheerder maakt de account eerst, voor omgevingen met hoge beveiliging). |
| Bestaande accounts | Worden gekoppeld bij de eerste aanmelding via een geverifieerde e-mailadres (standaard), via gebruikersnaam, of helemaal niet. |
| Tijdelijke waarden uit importen | Worden de gebruikersaccount wanneer gekoppeld, zodat geïmporteerde issues en reacties van hen zijn. |
| Groepen | Optioneel: lidmaatschap van gemapte BuggyWuggy-groepen volgt de IdP. |
| Wachtwoordaanmelding | `all`, `system-admins` of `none`. |
| Tweestapsverificatie | Een single sign-on aanmelding vraagt niet om BuggyWuggys eigen tweede factor; dwing MFA aan de IdP. |
| Uitloggen | Ook bij de IdP (RP-initiated logout), wanneer de IdP dit ondersteunt. |
| Tokens | Ooit opgeslagen in de database. |

## Instellingen {#settings}

Single sign-on wordt geconfigureerd in het configuratiebestand (zie
[Configuratiebestand](installation.md#configuration-file)), onder `buggywuggy.security.sso`.
Lijsten en kaarten kunnen niet goed als omgevingsvariabelen worden gegeven, dus gebruik het bestand voor providers;
het clientgeheim kan nog steeds uit de omgeving komen (zie hieronder).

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

| Instelling | Standaard | Betekenis |
|---|---|---|
| `password-login` | `all` | Wie kan inloggen met een BuggyWuggy-wachtwoord: iedereen, alleen systeembeheerders of niemand. Omgevingsvariabele `BUGGYWUGGY_SSO_PASSWORD_LOGIN`. Zie [Wachtwoordinloggen](#password-login-and-emergency-access). |
| `providers.<id>` | — | Één ingave per IdP. De id is onderdeel van URL's (`/oauth2/authorization/<id>`, de callback-URL) en wordt opgeslagen met elke gekoppelde identiteit: verander het later niet, anders wordt elke gebruiker opnieuw gekoppeld. |
| `display-name` | de id | Naam op de inlogknop en in de beheerinstellingen. |
| `issuer-uri` | — (vereist) | De uitgever precies zoals de IdP het schrijft in zijn ontdekdocument, inclusief een achterliggende `/` als deze er één heeft. |
| `client-id` | — (vereist) | De client (toepassing) id geregistreerd bij de IdP. |
| `client-secret` | leeg | Het clientgeheim. Leeg: een openbare client, geauthenticeerd door PKCE alleen. |
| `scopes` | `openid, profile, email` | Moet `openid` bevatten. Voeg de scope toe die de groepenclaim geeft als de IdP dat nodig heeft (bijvoorbeeld `groups`). |
| `username-claim` | `preferred_username` | Claim met de gebruikersnaam voor nieuwe accounts en voor `link-users-by: username`. Moet overeenkomen met de gebruikersnaamregels van BuggyWuggy: 2–100 letters, cijfers en `. _ @ + -`. |
| `create-users` | `false` | `true`: iemand die de IdP kent maar BuggyWuggy niet krijgt een account bij hun eerste login, in de groep `users`. `false`: ze worden geweigerd totdat een beheerder het account aanmaakt. |
| `link-users-by` | `email` | Hoe een eerste login een bestaand account vindt: `email` (alleen als de IdP zegt dat de e-mailadres is geverifieerd, `email_verified`), `username` (de `username-claim`), of `none`. |
| `groups-claim` | leeg | Claim met de groepen van de gebruiker bij de IdP (een lijst van namen, of één naam). Leeg: groepen worden niet gesynchroniseerd. |
| `group-mapping` | leeg | Lijst van `idp-group` → `group` (een BuggyWuggy-groep). Vereist `groups-claim`. |
| `logout-at-provider` | `true` | Uitloggen van BuggyWuggy eindigt ook de sessie bij de IdP. |

Het clientgeheim als omgevingsvariabele, bijvoorbeeld in `/etc/buggywuggy/buggywuggy.env`
(uppercase, `.` en `-` worden `_`):

```sh
BUGGYWUGGY_SECURITY_SSO_PROVIDERS_KEYCLOAK_CLIENT_SECRET=...
```

BuggyWuggy weigert te starten wanneer een provider `issuer-uri` of `client-id` mist, wanneer de
scopes `openid` misten, wanneer `group-mapping` is ingesteld zonder `groups-claim`, en wanneer
`password-login` niet `all` is terwijl er geen provider is geconfigureerd (niemand kan inloggen).

### Wat je moet registreren bij de IdP {#what-to-register-at-the-idp}

| Item | Waarde |
|---|---|
| Client type | OpenID Connect, vertrouwelijk (met geheim) — of openbaar met PKCE |
| Grant / flow | Authorization code (standaard flow). Geen impliciete flow, geen password grant. |
| Redirect URI (callback) | `https://bugs.example.org/login/oauth2/code/<id>` |
| Post-logout redirect URI | `https://bugs.example.org/login` |
| PKCE | S256 (kan verplicht zijn) |
| Scopes | `openid profile email` (+ het groups scope, indien van toepassing) |

## Accounts: koppelen, aanmaken, tijdelijke accounts {#accounts-linking-creating-placeholders}

Bij elke aanmelding identificeert de IdP's `sub` (onderwerp) de gebruiker: het is stabiel bij de IdP, in tegenstelling
met een gebruikersnaam of e-mailadres. Een bekende `(provider, sub)` leidt altijd naar hetzelfde account, zelfs
als de gebruikersnaam of het adres van de gebruiker verandert bij de IdP.

Bij de **eerste** aanmelding met een provider (een onbekende `sub`):

1. **Koppel** een bestaand account, zoals `link-users-by` zegt:
   - `email` — het account met hetzelfde e-mailadres (case-insensitive). Alleen wanneer de
     IdP `email_verified: true` instelt; anders wordt de aanmelding geweigerd met *"Je e-mail
     adres is niet geverifieerd bij de identiteitsprovider"*, omdat anders iedereen anders
     een account zou kunnen claimen door het adres in te vullen bij een IdP die adressen niet controleert.
   - `username` — het account waarvan de gebruikersnaam gelijk is aan de `username-claim`. Gebruik dit alleen
     wanneer gebruikersnamen bij de IdP worden toegewezen door beheerders (geen zelfregistratie),
     omdat dit het BuggyWuggy-account overhandigt aan wie maar de naam heeft bij de IdP.
   - `none` — geen koppeling; met `create-users: true` wordt een nieuw account aangemaakt, anders wordt de
     aanmelding geweigerd.
2. Anders, met `create-users: true`, **aanmaken** van een account: gebruikersnaam van
   `username-claim`, weergavenaam van `name`, e-mailadres van `email`, lid van de
   groep `users`, zonder wachtwoord. Geweigerd wanneer de gebruikersnaam of het e-mailadres al is ingenomen
   door een ander account (koppel dat, of vraag de beheerder).
3. Anders **weigeren**: *"Je hebt nog geen BuggyWuggy-account. Vraag je beheerder om er een aan te maken."*

Een account kan gekoppeld worden aan één identiteit per provider. Een inactieve account kan niet aanmelden,
ook niet via single sign-on.

**Accounts met alleen SSO.** Wanneer een provider is geconfigureerd, kan een beheerder een gebruiker
aanmaken met **Alleen single sign-on (geen wachtwoord)** (Beheer → Gebruikers → Gebruiker aanmaken). Zulke
gebruiker kan alleen aanmelden via een IdP; hun profiel heeft geen wachtwoordsectie, en de gebruikerslijst toont hen met het badge *Alleen SSO*. Een beheerder kan hen toch een wachtwoord geven met **Wachtwoord instellen**.

**Tijdelijke accounts van importen.** Importeurs maken *tijdelijke* accounts aan voor auteurs die geen
BuggyWuggy-account hebben (inactief, geen wachtwoord, geen e-mailadres). Wanneer een eerste aanmelding een tijdelijke account koppelt, wordt deze een normale actieve account: problemen, reacties en geschiedenis die zijn geïmporteerd onder die naam zijn dan van de gebruiker. Omdat tijdelijke accounts **geen e-mailadres** hebben, worden ze gevonden met `link-users-by: username` — de gebruikersnaam van de tijdelijke account is de naam van de auteur in de oude tracker, dus dit werkt alleen als dat overeenkomt met de gebruikersnaam bij de IdP. Anders kan een beheerder eerst het e-mailadres van de gebruiker aan de tijdelijke account geven, zodat `link-users-by: email` het vindt.

**Hoogveilig instelling.** Behoud `create-users: false` (de standaard) en `link-users-by:
email` of `username`: alleen accounts die een beheerder heeft aangemaakt kunnen aanmelden. Maak ze SSO-only
en stel `password-login: system-admins` of `none` in.

## Groepsynchronisatie {#group-synchronisation}

Met `groups-claim` en `group-mapping` volgt de ledenlijst van elke **gemapte** BuggyWuggy groep de IdP bij elke aanmelding: een gebruiker in `idp-group` wordt toegevoegd aan `group`, een gebruiker die er niet in zit wordt verwijderd. Groepen die niet in de mapping voorkomen worden onaangeroerd, zodat ze nog steeds handmatig kunnen worden beheerd in BuggyWuggy. Meerdere IdP groepen kunnen worden gemappt naar dezelfde BuggyWuggy groep; dan is het lidmaatschap van een van hen voldoende.

- De BuggyWuggy groepen moeten bestaan (Beheer → Groepen). Een mapping naar een ontbrekende groep wordt overgeslagen met een waarschuwing in de log.
- Wijzigingen bij de IdP nemen effect bij de volgende aanmelding, niet tijdens een open sessie.
- Mapping naar `administrators` geeft BuggyWuggy beheer aan wie de groep beheert bij de IdP. Het vlag *Systeembeheerder* wordt nooit ingesteld via single sign-on.
- Sommige IdPs sturen groep id's of volledige paden in plaats van namen (zie de voorbeelden); schrijf ze in `idp-group` precies zoals ze in het token voorkomen.

## Wachtwoordlogin en noodgevalstoegang {#password-login-and-emergency-access}

| `password-login` | Loginpagina | Wachtwoordlogin |
|---|---|---|
| `all` | IdP-knoppen, en het wachtwoordformulier eronder | iedereen met een wachtwoord |
| `system-admins` | IdP-knoppen; het wachtwoordformulier achter de link *Beheerder login met wachtwoord* | alleen systeembeheerders |
| `none` | Alleen IdP-knoppen | niemand (`POST /api/v1/auth/login` antwoordt 403) |

Met `system-admins` krijgt een gebruiker die geen systeembeheerder is hetzelfde antwoord als bij
een verkeerd wachtwoord, dus het loginformulier vertelt niet welke wachtwoorden correct zijn.

**Noodtoegang.** Met `system-admins` kan een systeembeheerder met een wachtwoord altijd
inloggen, ook als de IdP niet beschikbaar is — aanbevolen voor productieomgevingen. Met `none` blokkeert een storing van de
IdP iedereen; om toegang te krijgen, stel `BUGGYWUGGY_SSO_PASSWORD_LOGIN=all` (of
`system-admins`) in de omgeving in en start BuggyWuggy opnieuw.

**Tweestapsverificatie.** De eigen tweestapsverificatie van BuggyWuggy (`BUGGYWUGGY_TWO_FACTOR=true`)
is alleen van toepassing op wachtwoordlogins. Een single sign-on login wordt als vertrouwd beschouwd omdat deze komt van de IdP:
stel MFA in daar (in Keycloak: *Authenticatie → Vereiste acties → Configureer OTP*, of
een voorwaardelijke OTP-stroom; in Entra ID: Conditional Access).

## Uitloggen {#logging-out}

Met `logout-at-provider: true` (de standaardinstelling), **Uitloggen** in BuggyWuggy beëindigt de
BuggyWuggy-sessie en stuurt de browser vervolgens naar de `end_session_endpoint` van de IdP met
`id_token_hint`, `client_id` en `post_logout_redirect_uri=<BuggyWuggy>/login`. De IdP beëindigt
zijn eigen sessie (zodat de volgende keer dat **Inloggen met …** wordt geklikt, het wachtwoord opnieuw wordt gevraagd) en keert terug naar
de inlogpagina van BuggyWuggy. Registreer die URL als toegestane post-uitlogredirect-URI bij de IdP;
anders toont de IdP zijn eigen "uitgelogd" pagina.

Wanneer de IdP geen `end_session_endpoint` heeft in zijn ontdekkingssdocument (Google, GitLab,
Forgejo), of met `logout-at-provider: false`, beëindigt alleen de BuggyWuggy-sessie; de gebruiker blijft
ingelogd bij de IdP. Uitloggen via de achterkant (de IdP beëindigt BuggyWuggy-sessies) wordt niet
ondersteund.

Voor de REST API: `POST /api/v1/auth/logout` antwoordt met `204` na een wachtwoordinlogging en `200`
met `{"redirectUrl": "..."}` na een single sign-on inlogging.

## Voorbeelden per identiteitsprovider {#examples-per-identity-provider}

In alle voorbeelden draait BuggyWuggy op `https://bugs.example.org`. Vervang hostnamen, ids en
geheimen.

### Keycloak {#keycloak}

In de adminconsole van Keycloak (versie 26):

1. Kies of maak het realm aan (hier `example`).
2. **Clients → Client aanmaken**: typ *OpenID Connect*, client id `buggywuggy`, naam
   `BuggyWuggy`. Volgende: *Client authenticatie* **aan**, *Standard flow* aan, *Direct access
   grants* uit. Volgende:
   - *Geldige redirect URI's*: `https://bugs.example.org/login/oauth2/code/keycloak`
   - *Geldige post logout redirect URI's*: `https://bugs.example.org/login`
   - *Web origins*: `+`
3. Tabblad **Credentials**: kopieer de *Client secret*.
4. Tabblad **Advanced → Advanced settings**: *Proof Key for Code Exchange Code Challenge Method*
   `S256` (optioneel, dwingt PKCE op.
5. Groepen: **Client scopes → buggywuggy-dedicated → Configureer een nieuwe mapper → Group
   Membership**: naam `groups`, *Token Claim Name* `groups`, *Full group path* **uit**, *Toevoegen
   aan ID token*, *access token* en *userinfo* aan.
6. Zorg ervoor dat gebruikers een e-mailadres hebben met *Email verified* aan (of laat Keycloak e-mailadressen verifiëren:
   *Realm settings → Login → Verify email*).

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

(`${KEYCLOAK_SECRET}` wordt ingevuld vanuit de omgevingsvariabele met die naam.)

Dezelfde client als een **realm import** (deeltelijke import via *Realm settings → Action → Partial
import*, of `kc.sh import`), zoals gebruikt door de eigen tests van BuggyWuggy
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

Met *Full group path* aan, heeft de claim `/parent/child` paden; schrijf `idp-group` op dezelfde manier.

### Microsoft Entra ID {#microsoft-entra-id}

In het Entra admin centrum: **App registraties → Nieuwe registratie**:

1. Naam `BuggyWuggy`, *Accounts in deze organisatorische directory alleen*, redirect URI
   platform **Web**: `https://bugs.example.org/login/oauth2/code/entra`.
2. **Authenticatie → Web → Redirect URIs**: voeg `https://bugs.example.org/login` toe;
   Entra ID keert alleen terug naar een post-logout redirect URI die is geregistreerd als redirect URI.
3. **Certificaten & geheimen → Nieuw clientgeheim**: kopieer de *waarde* (niet de id). Noteer de
   verloopdatum: BuggyWuggy inloggen mislukt zodra het verloopt.
4. **Token configuratie → Optie claim toevoegen → ID**: `email`, `preferred_username`.
   Voor groepen: **Groepen claim toevoegen → Beveiligingsgroepen**, ID token *Groep ID*.
5. Kopieer de *Directory (tenant) ID* en *Application (client) ID* van **Overzicht**.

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

Opmerkingen:

- Gebruik de tenant id in de uitgever, niet `common` of `organizations`: de uitgever in de
  tokens moet gelijk zijn aan `issuer-uri`.
- Entra ID stuurt **niet** `email_verified`, dus `link-users-by: email` weigert bestaande accounts te koppelen.
  Gebruik `username` (BuggyWuggy gebruikersnaam gelijk aan de UPN) of `none`, of
  laat beheerders de accounts aanmaken met overeenkomende gebruikersnaam.
- De groepen claim bevat groep **object ids**, niet namen. Gebruikers in meer dan 200 groepen
  krijgen helemaal geen groepen claim (*groepen overage*); toekennen van de relevante groepen aan de
  toepassing (*Enterprise applications → BuggyWuggy → Eigenschappen → Toewijzing vereist*,
  en *Token configuratie → Groepen toegewezen aan de toepassing*) om onder die limiet te blijven.

### Authentik {#authentik}

In Authentik: **Applicaties → Providers → Aanmaken → OAuth2/OpenID Provider**:

- *Client type* Vertrouwd; *Redirect URIs*: `https://bugs.example.org/login/oauth2/code/authentik`
  (strict); ondertekeningssleutel: de standaardcertificaat.
- *Geavanceerde protocolinstellingen → Scopes*: `openid`, `email`, `profile` (de standaard
  `profile` scope-mapping bevat de claim `groups` met groepsnamen).
- Vervolgens **Applicaties → Aanmaken** met slug `buggywuggy` en deze provider.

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

De uitgever eindigt met `/`. Authentik stuurt `email_verified: false` tenzij anders is
geconfigureerd: voor `link-users-by: email`, maak een scope-mapping aan die `"email_verified": True` retourneert
voor adressen die je vertrouwt, of gebruik `username`.

### Google Workspace {#google-workspace}

In de Google Cloud console van de organisatie: **APIs & Services → OAuth toestemmingscherm**
met *Gebruikertype* **Intern** (alleen accounts van de Workspace organisatie), daarna
**Referenties → Referenties maken → OAuth client ID**, type *Web applicatie*, geautoriseerde
omleidings-URI `https://bugs.example.org/login/oauth2/code/google`.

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

Google stuurt geen groepen en heeft geen afmeldings-eindpunt. **Belangrijk:** met een *Externe* toestemmingscherm kan elke Google account ter wereld inloggen; houd dan `create-users: false` aan, zodat alleen
accounts die een beheerder heeft gemaakt toegang krijgen.

### GitLab {#gitlab}

In GitLab: **Beheerarea → Toepassingen → Nieuwe toepassing** (of onder een groep: *Instellingen →
Toepassingen*): redirect URI `https://bugs.example.org/login/oauth2/code/gitlab`,
*Vertrouwelijk* aan, scopes `openid`, `profile`, `email`.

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

GitLab's `groups` claim (van de userinfo endpoint) heeft volledige groepsadressen. GitLab heeft geen
uitloggen endpoint voor toepassingen.

### Forgejo {#forgejo}

In Forgejo: **Sitebeheer → Integraties → Toepassingen** (of *Instellingen →
Toepassingen* van een gebruiker of organisatie): naam `BuggyWuggy`, omleidings-URI
`https://bugs.example.org/login/oauth2/code/forgejo`, *Vertrouwelijk client* aan.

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

De uitgever is Forgejo's `ROOT_URL`, met de achterliggende `/`. Met de scope `groups`, bevat de
`groups` claim organisatienaam en `organisation:team` entries. Forgejo heeft geen
uitloggen eindpunt.

## Reverse proxy en certificaten {#reverse-proxy-and-certificates}

**Achter een reverse proxy** moet BuggyWuggy zijn openbare schema en hostnaam weten, zowel voor de
callback-URL die het naar de IdP stuurt, als voor de die het controleert wanneer de browser terugkomt. Stel dit in, zoals beschreven in [HTTPS met een reverse proxy](installation.md#https-with-a-reverse-proxy):

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Zonder `SERVER_FORWARD_HEADERS_STRATEGY=framework` stuurt BuggyWuggy
`http://localhost:8080/login/oauth2/code/<id>` als callback, wat de IdP weigert (*ongeldige
redirect_uri*).

**Het certificaat van de IdP** moet door Java vertrouwd worden. Een certificaat van een openbare CA werkt direct. Voor een interne CA, voeg het toe aan een truststore en wijzig Java erop, bijvoorbeeld in
`/etc/buggywuggy/buggywuggy.env`:

```sh
# keytool -importcert -alias company-ca -file company-ca.pem \
#         -keystore /etc/buggywuggy/truststore.p12 -storetype PKCS12 -storepass changeit -noprompt
# (also import the default CAs if other HTTPS connections, e.g. to the mail server, need them:
#  keytool -importkeystore -srckeystore $JAVA_HOME/lib/security/cacerts -srcstorepass changeit
#          -destkeystore /etc/buggywuggy/truststore.p12 -deststorepass changeit)
JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/etc/buggywuggy/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit
```

BuggyWuggy verbindt zich direct met de IdP (ontdekking, token, userinfo en JWKS-eindpunten): de
IdP moet bereikbaar zijn vanaf de server, niet alleen vanaf de browsers van de gebruikers, en onder dezelfde
hostnaam als in `issuer-uri`.

**Klok.** ID-tokens worden gecontroleerd op verloop; houd de klokken van BuggyWuggy en de IdP
synchroniseerd (NTP).

## Beheer {#administration}

- **Beheer → Gebruikers → *gebruiker*** heeft een sectie **Single sign-on** met de providers die
  de gebruiker is gekoppeld, het e-mailadres dat de IdP gaf, en de eerste en laatste login. **Ontkoppelen**
  verwijdert de koppeling en logt de gebruiker uit overal; hun volgende login met die provider is weer
  een eerste login (gekoppeld, aangemaakt of geweigerd per de instellingen van de provider). Gebruik het wanneer
  een account is gekoppeld aan de verkeerde persoon, of de IdP is vervangen.
- **Deactiveren** van een gebruiker eindigt hun sessies en blokkeert ook single sign-on inloggen.
- Gebruikers die alleen inloggen via een IdP hebben geen wachtwoord: het badge *SSO only*. *Wachtwoord instellen*
  geeft ze er een (handig voor een systeembeheerder met `password-login: system-admins`).
- Het logboek (`journalctl -u buggywuggy`) toont elke SSO inlog, koppeling, accountaanmaak en groepswijziging op niveau INFO, en geweigerde of mislukte inloggen met hun reden.

De database tabel is `user_identity` (zie [Domain model](../../domain-model.md)):

```sql
select u.username, i.provider, i.subject, i.email, i.created_at, i.last_login_at
from user_identity i join user_account u on u.id = i.user_id order by u.username;
```

## Probleemoplossing {#troubleshooting}

De loginpagina toont een bericht; de log van BuggyWuggy bevat de details.

| Bericht op de loginpagina | Oorzaak en oplossing |
|---|---|
| *De identity provider kan op dit moment niet worden bereikt* | Ontdekking bij `<issuer-uri>/.well-known/openid-configuration` is mislukt (verkeerde URI, DNS, firewall, certificaat). De log bevat de uitzondering. BuggyWuggy probeert het na een minuut opnieuw. |
| *Deze single sign-on provider is niet geconfigureerd* | De id in de URL staat niet in de configuratie (oude bladwijzer, of de id is hernoemd). |
| *Je hebt nog geen BuggyWuggy account* | `create-users: false` en geen bestaand account is gevonden door `link-users-by`. Maak het account aan (alleen SSO) met dezelfde e-mailadres of gebruikersnaam. |
| *Je e-mailadres is niet gecontroleerd bij de identity provider* | Er bestaat een account met dat adres, maar de IdP stuurt `email_verified: false` of niets (Entra ID). Controleer het adres bij de IdP of gebruik `link-users-by: username`. |
| *Je BuggyWuggy account is gedeactiveerd* | Activeer het account onder Beheer → Gebruikers. |
| *Er bestaat al een account met je gebruikersnaam / e-mailadres* | `create-users: true` wilde een account aanmaken, maar de naam of het adres is al in gebruik door een account dat niet is gelinkt. Link via dat kenmerk, of verander één van de accounts. |
| *al gelinkt aan een andere identiteit bij deze provider* | Het account is gelinkt aan een andere `sub` van dezelfde provider (bijvoorbeeld het IdP account is opnieuw aangemaakt). **Ontkoppel** onder Beheer → Gebruikers. |
| *Je gebruikersnaam bij de identity provider kan niet worden gebruikt* | De `username-claim` ontbreekt of komt niet overeen met de gebruikersnaamregels van BuggyWuggy. Kies een ander claim (bijvoorbeeld `email`). |
| *De identity provider gaf geen e-mailadres* | Voeg het bereik `email` toe, en zorg dat de gebruiker een adres heeft bij de IdP. |
| *De login bij de identity provider is geannuleerd* | De gebruiker heeft het geannuleerd, of heeft toestemming geweigerd. |
| *Inloggen met single sign-on werkte niet* | Zie de log: bijvoorbeeld `invalid_redirect_uri` / *redirect_uri mismatch* (proxy headers, zie hierboven), `invalid_client` (verkeerd client secret, of het is verlopen), `invalid_id_token` (uitgever verschilt van `issuer-uri`, vaak een ontbrekend of extra achterliggend `/`; of klokken zijn niet gesynchroniseerd). |

Andere symptomen:

- **De IdP zegt *Ongeldig redirect URI*** voor het loginformulier: het callback URL dat BuggyWuggy
  heeft gestuurd, is niet geregistreerd. Kijk naar de `redirect_uri` parameter in de adresbalk van de browser;
  `http://` of het verkeerde host betekent dat de proxyinstellingen hierboven ontbreken.
- **Na het uitloggen toont de IdP zijn eigen pagina** in plaats van terug te keren: registreer
  `https://bugs.example.org/login` als post-logout redirect URI.
- **Groepen zijn niet gesynchroniseerd:** decodeer de ID token of userinfo (log niveau
  `org.springframework.security=DEBUG`, tijdelijk) en controleer de claimnaam en de exacte
  groepswaarden; controleer dat de BuggyWuggy groep bestaat.

## Testen {#testing}

De integratietests van BuggyWuggy (`SsoIntegrationTest`, `SsoTwoFactorIntegrationTest`) loggen in
via een echte OIDC-provider:

- standaard **Keycloak** in een container (Testcontainers, afbeelding
  `quay.io/keycloak/keycloak:26.8.1`) met het realm
  `server/src/test/resources/sso/keycloak-realm.json`;
- met `BUGGYWUGGY_TEST_OIDC=mock` een klein OIDC-provider binnen de test JVM (code flow, PKCE,
  RS256 ID tokens, userinfo, end session), zoals op de CI runners.

Om single sign-on handmatig te proberen met hetzelfde realm:

```sh
docker run --rm -p 127.0.0.1:18180:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v $PWD/server/src/test/resources/sso/keycloak-realm.json:/opt/keycloak/data/import/realm.json:ro \
  quay.io/keycloak/keycloak:26.8.1 start-dev --import-realm
```

en configureer de provider met `issuer-uri: http://localhost:18180/realms/buggywuggy`,
`client-id: buggywuggy`, `client-secret: test-secret`. De gebruikers zijn `alice`, `bob`, `carol`
en `dave`, elk met het wachtwoord `<name>-password`; `alice` is in de groep
`buggywuggy-admins`, en `carol`'s e-mailadres is niet geverifieerd.
