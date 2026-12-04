<!-- source: single-sign-on.md 9385749d924ee9338975c17ebd442d325d78f62a machine -->
# Single Sign-On (OpenID Connect) {#single-sign-on-openid-connect}

Documentazione tecnica per gli amministratori che collegano BuggyWuggy a un provider di identità
(IdP) come Keycloak, Microsoft Entra ID o Authentik. L'autenticazione unica è opzionale: senza
provider nella configurazione, BuggyWuggy ha solo il proprio login con password.

## Indice {#contents}

1. [Come funziona](#how-it-works)
2. [Decisioni](#decisions)
3. [Impostazioni](#settings)
4. [Account: collegamento, creazione, placeholder](#accounts-linking-creating-placeholders)
5. [Sincronizzazione dei gruppi](#group-synchronisation)
6. [Accesso con password e accesso di emergenza](#password-login-and-emergency-access)
7. [Disconnessione](#logging-out)
8. [Esempi per ogni provider di identità](#examples-per-identity-provider)
   - [Keycloak](#keycloak)
   - [Microsoft Entra ID](#microsoft-entra-id)
   - [Authentik](#authentik)
   - [Google Workspace](#google-workspace)
   - [GitLab](#gitlab)
   - [Forgejo](#forgejo)
9. [Proxy inverso e certificati](#reverse-proxy-and-certificates)
10. [Amministrazione](#administration)
11. [Risoluzione dei problemi](#troubleshooting)
12. [Test](#testing)

## Come funziona {#how-it-works}

BuggyWuggy è un *relying party* OpenID Connect che utilizza il **authorization code flow con
PKCE** (S256), come client riservato (con un segreto client) o un client pubblico (senza).

1. La pagina di login mostra un pulsante **Accedi con *name*** per il provider. È collegato a
   `/oauth2/authorization/<id>?next=<page>`.
2. BuggyWuggy invia il browser all'IdP con `state`, `nonce` e una sfida PKCE.
3. Dopo l'accesso all'IdP, il browser torna a
   `<BuggyWuggy>/login/oauth2/code/<id>`. BuggyWuggy scambia il codice per i token tramite una
   connessione diretta all'IdP, controlla il token ID (firma dall'JWKS dell'IdP, emittente,
   destinatario, scadenza, nonce) e legge l'estremità userinfo.
4. Il reclamo `sub` dell'IdP viene cercato nella tabella `user_identity`. Se non è noto,
   BuggyWuggy collega un account esistente, ne crea uno o lo rifiuta: vedere
   [Account](#accounts-linking-creating-placeholders).
5. L'utente ottiene una sessione normale di BuggyWuggy (Spring Session nel database), con i
   permessi del proprio account BuggyWuggy, e atterra su `next`.

Fatti da sapere:

- **Scoperta.** Solo il `issuer-uri` è configurato; gli endpoint provengono da
  `<issuer-uri>/.well-known/openid-configuration`. La scoperta avviene al primo accesso, non all'avvio: BuggyWuggy avvia anche quando l'IdP è inattivo. Quando l'IdP non è raggiungibile,
  la pagina di accesso lo indica e la scoperta viene nuovamente tentata al più presto dopo un minuto.
- **Non vengono memorizzati token.** I token di accesso e di aggiornamento vengono eliminati dopo l'accesso. Solo
  il token ID rimane nella sessione dell'utente, come `id_token_hint` per il logout all'IdP.
  BuggyWuggy non chiama API dell'IdP a nome degli utenti.
- **La sessione è di BuggyWuggy.** La sua durata è il tempo di scadenza della sessione di BuggyWuggy, non la
  durata dei token dell'IdP. Un utente disattivato all'IdP mantiene una sessione di BuggyWuggy già aperta fino a quando non scade o non si disconnette; disattiva l'account in BuggyWuggy per
  terminarlo immediatamente (vedi [Amministrazione](#administration)).
- **Più fornitori** possono essere configurati contemporaneamente, ciascuno con le proprie impostazioni.
- **L'URL di callback** è `<scheme>://<host>/login/oauth2/code/<id>`, preso dalla richiesta.
  Dietro un proxy inverso, vedere [Proxy inverso](#reverse-proxy-and-certificates).

## Decisioni {#decisions}

| Argomento | Decisione |
|---|---|
| Protocollo | Solo OpenID Connect. SAML e LDAP non sono supportati; la maggior parte degli IdP che parlano SAML parlano anche OIDC. |
| Account al primo accesso | Per provider: `create-users` (default **false**: un amministratore crea l'account per prima, per ambienti ad alta sicurezza). |
| Account esistenti | Collegati al primo accesso tramite indirizzo e-mail verificato (default), tramite nome utente, o non affatto. |
| Placeholder dalle importazioni | Diventano l'account dell'utente quando collegati, quindi le segnalazioni e le osservazioni importate sono le loro. |
| Gruppi | Opzionale: l'appartenenza ai gruppi mappati di BuggyWuggy segue l'IdP. |
| Accesso con password | `all`, `system-admins` o `none`. |
| Autenticazione a due fattori | Un accesso single sign-on non chiede il secondo fattore di BuggyWuggy; imporre MFA all'IdP. |
| Disconnessione | Anche all'IdP (disconnessione inizializzata dal RP), quando l'IdP lo supporta. |
| Token | Mai archiviati nel database. |

## Impostazioni {#settings}

L'autenticazione single sign-on è configurata nel file di configurazione (vedi
[File di configurazione](installation.md#configuration-file)), sotto `buggywuggy.security.sso`.
Elenco e mappe non possono essere forniti come variabili d'ambiente, quindi utilizza il file per i fornitori;
il segreto client può comunque provenire dall'ambiente (vedi di seguito).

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

| Impostazione | Default | Significato |
|---|---|---|
| `password-login` | `all` | Chi può accedere con una password BuggyWuggy: tutti, solo gli amministratori di sistema, o nessuno. Variabile d'ambiente `BUGGYWUGGY_SSO_PASSWORD_LOGIN`. Vedi [Accesso con password](#password-login-and-emergency-access). |
| `providers.<id>` | — | Un'entry per ogni IdP. L'id fa parte degli URL (`/oauth2/authorization/<id>`, l'URL di callback) e viene memorizzato con ogni identità collegata: non cambiarlo in seguito, altrimenti ogni utente verrà ricollegato. |
| `display-name` | l'id | Nome sul pulsante di accesso e nell'amministrazione. |
| `issuer-uri` | — (obbligatorio) | L'emittente esattamente come l'IdP lo scrive nel proprio documento di scoperta, incluso un eventuale `/` finale. |
| `client-id` | — (obbligatorio) | L'id del client (applicazione) registrato presso l'IdP. |
| `client-secret` | vuoto | Il segreto del client. Vuoto: un client pubblico, autenticato solo da PKCE. |
| `scopes` | `openid, profile, email` | Deve contenere `openid`. Aggiungi lo scope che fornisce l'affermazione dei gruppi se l'IdP ne ha bisogno (es. `groups`). |
| `username-claim` | `preferred_username` | Affermazione con il nome utente per nuovi account e per `link-users-by: username`. Deve corrispondere alle regole di nome utente di BuggyWuggy: 2–100 lettere, numeri e `. _ @ + -`. |
| `create-users` | `false` | `true`: qualcuno che l'IdP conosce ma BuggyWuggy non ha un account al primo accesso, nel gruppo `users`. `false`: vengono rifiutati fino a quando un amministratore crea l'account. |
| `link-users-by` | `email` | Come un primo accesso trova un account esistente: `email` (solo se l'IdP dice che l'indirizzo è verificato, `email_verified`), `username` (l'`username-claim`), o `none`. |
| `groups-claim` | vuoto | Affermazione con i gruppi dell'utente presso l'IdP (una lista di nomi, o un unico nome). Vuoto: i gruppi non vengono sincronizzati. |
| `group-mapping` | vuoto | Elenco di `idp-group` → `group` (un gruppo BuggyWuggy). Richiede `groups-claim`. |
| `logout-at-provider` | `true` | L'uscita da BuggyWuggy chiude anche la sessione presso l'IdP. |

Il segreto client come variabile d'ambiente, ad esempio in `/etc/buggywuggy/buggywuggy.env`
(maiuscole, `.` e `-` diventano `_`):

```sh
BUGGYWUGGY_SECURITY_SSO_PROVIDERS_KEYCLOAK_CLIENT_SECRET=...
```

BuggyWuggy rifiuta di avviarsi quando un fornitore manca di `issuer-uri` o `client-id`, quando gli scope mancano di `openid`, quando `group-mapping` è impostato senza `groups-claim`, e quando
`password-login` non è `all` mentre nessun fornitore è configurato (nessuno potrebbe accedere).

### Cosa registrare nell'IdP {#what-to-register-at-the-idp}

| Elemento | Valore |
|---|---|
| Tipo di client | OpenID Connect, confidential (con segreto) — o public con PKCE |
| Grant / flusso | Authorization code (flusso standard). Nessun flusso implicito, nessun grant password. |
| Redirect URI (callback) | `https://bugs.example.org/login/oauth2/code/<id>` |
| Post-logout redirect URI | `https://bugs.example.org/login` |
| PKCE | S256 (potrebbe essere obbligatorio) |
| Scopes | `openid profile email` (+ lo scope dei gruppi, se presente) |

## Account: collegamento, creazione, account di default {#accounts-linking-creating-placeholders}

Al login, l'IdP identifica l'utente tramite il suo `sub` (soggetto): è stabile all'IdP, a differenza
di un nome utente o di un indirizzo e-mail. Un `(provider, sub)` noto porta sempre allo stesso account, anche
se il nome o l'indirizzo dell'utente cambia all'IdP.

Al **primo** login con un provider (un `sub` sconosciuto):

1. **Collega** un account esistente, come dice `link-users-by`:
   - `email` — l'account con lo stesso indirizzo e-mail (indipendentemente dalla maiuscola/minuscola). Solo quando l'IdP imposta `email_verified: true`; altrimenti il login viene rifiutato con *"Il tuo indirizzo e-mail non è verificato presso il provider di identità"*, perché altrimenti chiunque potrebbe rivendicare un account inserendo il suo indirizzo e-mail in un IdP che non controlla gli indirizzi.
   - `username` — l'account il cui nome utente è uguale al `username-claim`. Usa questa opzione solo quando i nomi utente all'IdP vengono assegnati dagli amministratori (nessuna autoregistrazione), perché dà l'account BuggyWuggy a chiunque abbia quel nome all'IdP.
   - `none` — nessun collegamento; con `create-users: true` viene creato un nuovo account, altrimenti il
     login viene rifiutato.
2. Altrimenti, con `create-users: true`, **crea** un account: nome utente da
   `username-claim`, nome visualizzato da `name`, indirizzo e-mail da `email`, membro del gruppo `users`, senza password. Rifiutato quando il nome utente o l'indirizzo e-mail è già occupato da un altro account (collega quell'account, o chiedi all'amministratore).
3. Altrimenti **rifiuta**: *"Non hai ancora un account BuggyWuggy. Chiedi all'amministratore di crearne uno."*

Un account può essere collegato a un'identità per provider. Un account inattivo non può effettuare il login,
neanche tramite single sign-on.

**Account solo SSO.** Quando un provider è configurato, un amministratore può creare un utente
con **Solo accesso single sign-on (nessuna password)** (Amministrazione → Utenti → Crea utente). Questo
utente può accedere solo tramite un IdP; il suo profilo non ha una sezione password, e l'elenco utenti lo mostra con il badge *Solo SSO*. Un amministratore può comunque dargli una password con **Impostare password**.

**Account di default da importazioni.** I tool di importazione creano *account di default* per gli autori che non hanno un account BuggyWuggy (inattivi, senza password, senza indirizzo e-mail). Quando un primo login collega un account di default, diventa un account attivo normale: le segnalazioni, le osservazioni e la cronologia importate con quel nome diventano quelle dell'utente. Poiché gli account di default non hanno **nessun indirizzo e-mail**, vengono trovati con `link-users-by: username` — il nome utente dell'account di default è il nome dell'autore nel vecchio tracker, quindi funziona solo quando corrisponde al nome utente nell'IdP. Altrimenti un amministratore può dare all'account di default l'indirizzo e-mail dell'utente, in modo che `link-users-by: email` lo trovi.

**Configurazione ad alta sicurezza.** Mantieni `create-users: false` (il valore predefinito) e `link-users-by:
email` o `username`: solo gli account creati da un amministratore possono accedere. Impostali come SSO-only
e attiva `password-login: system-admins` o `none`.

## Sincronizzazione dei gruppi {#group-synchronisation}

Con `groups-claim` e `group-mapping`, l'appartenenza di ogni **gruppo mappato** di BuggyWuggy segue l'IdP ad ogni login: un utente in `idp-group` viene aggiunto a `group`, un utente non presente viene rimosso. I gruppi che non compaiono nella mappatura vengono lasciati invariati, quindi possono comunque essere gestiti manualmente in BuggyWuggy. Più gruppi IdP possono mappare allo stesso gruppo BuggyWuggy; in tal caso, l'appartenenza a uno qualsiasi di essi è sufficiente.

- I gruppi BuggyWuggy devono esistere (Amministrazione → Gruppi). Una mappatura a un gruppo mancante viene saltata con un avviso nel log.
- I cambiamenti all'IdP diventano effettivi al prossimo login, non durante una sessione aperta.
- La mappatura a `administrators` conferisce l'amministrazione di BuggyWuggy a chi gestisce quel gruppo all'IdP. La flag *Amministratore di sistema* non viene mai impostata tramite single sign-on.
- Alcuni IdP inviano ID di gruppo o percorsi completi invece dei nomi (vedi gli esempi); scrivili in `idp-group` esattamente come appaiono nel token.

## Accesso con password e accesso di emergenza {#password-login-and-emergency-access}

| `password-login` | Pagina di accesso | Accesso con password |
|---|---|---|
| `all` | Pulsanti IdP, e il modulo di password sotto di essi | tutti coloro che hanno una password |
| `system-admins` | Pulsanti IdP; il modulo di password dietro il collegamento *Accesso amministratore con password* | solo gli amministratori di sistema |
| `none` | Solo pulsanti IdP | nessuno (`POST /api/v1/auth/login` risponde 403) |

Con `system-admins`, un utente che non è un amministratore di sistema riceve la stessa risposta di una password errata, quindi il modulo di accesso non indica quali password sono corrette.

**Accesso di emergenza.** Con `system-admins`, un amministratore di sistema con una password può sempre accedere, anche quando l'IdP è inattivo — consigliato per l'ambiente di produzione. Con `none`, un'interruzione dell'IdP blocca l'accesso a tutti; per accedere, imposta `BUGGYWUGGY_SSO_PASSWORD_LOGIN=all` (o
`system-admins`) nell'ambiente e riavvia BuggyWuggy.

**Autenticazione a due fattori.** L'autenticazione a due fattori di BuggyWuggy (`BUGGYWUGGY_TWO_FACTOR=true`)
si applica solo agli accessi con password. Un accesso single sign-on è considerato attendibile in quanto proviene dall'IdP:
configura l'MFA lì (in Keycloak: *Authentication → Required actions → Configure OTP*, o
un flusso OTP condizionale; in Entra ID: Conditional Access).

## Disconnessione {#logging-out}

Con `logout-at-provider: true` (il valore predefinito), **Esci** in BuggyWuggy termina la
sessione di BuggyWuggy e quindi invia il browser all'URI di `end_session_endpoint` dell'IdP con
`id_token_hint`, `client_id` e `post_logout_redirect_uri=<BuggyWuggy>/login`. L'IdP termina
la sua sessione (così la prossima volta che si clicca su **Accedi con …** verrà richiesta nuovamente la password) e torna alla
pagina di accesso di BuggyWuggy. Registra quell'URL come URI di reindirizzamento post-disconnessione consentito nell'IdP;
altrimenti l'IdP mostra la propria pagina "disconnesso".

Quando l'IdP non ha un'URI di `end_session_endpoint` nel proprio documento di scoperta (Google, GitLab,
Forgejo), o con `logout-at-provider: false`, solo la sessione di BuggyWuggy termina; l'utente rimane
connesso nell'IdP. La disconnessione a canale inverso (l'IdP che termina le sessioni di BuggyWuggy) non è
supportata.

Per l'API REST: `POST /api/v1/auth/logout` risponde con `204` dopo un accesso con password e `200`
con `{"redirectUrl": "..."}` dopo un accesso con single sign-on.

## Esempi per il provider di identità {#examples-per-identity-provider}

In tutti gli esempi BuggyWuggy funziona a `https://bugs.example.org`. Sostituisci i nomi host, gli id e i segreti.

### Keycloak {#keycloak}

Nell'amministratore di Keycloak (versione 26):

1. Scegli o crea il realm (qui `example`).
2. **Clienti → Crea client**: inserisci *OpenID Connect*, client id `buggywuggy`, nome
   `BuggyWuggy`. Avanti: *Autenticazione client* **su**, *Flusso standard* su, *Accesso diretto
   alle concessioni* spento. Avanti:
   - *URI di reindirizzamento validi*: `https://bugs.example.org/login/oauth2/code/keycloak`
   - *URI di reindirizzamento post logout validi*: `https://bugs.example.org/login`
   - *Origini web*: `+`
3. Scheda **Credenziali**: copia il *Client secret*.
4. Scheda **Avanzate → Impostazioni avanzate**: *Proof Key per Code Exchange Code Challenge Method*
   `S256` (opzionale, impone PKCE).
5. Gruppi: **Client scopes → buggywuggy-dedicated → Configura un nuovo mapper → Membership
   del gruppo**: nome `groups`, *Nome del claim del token* `groups`, *Percorso completo del gruppo* **spento**, *Aggiungi
   al token ID*, *token di accesso* e *userinfo* su.
6. Assicurati che gli utenti abbiano un indirizzo e-mail con *Email verificata* su (o lascia che Keycloak verifichi
   gli indirizzi: *Impostazioni realm → Login → Verifica email*).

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

(`${KEYCLOAK_SECRET}` è riempito dall'variabile ambiente di quel nome.)

Lo stesso client come **importazione del realm** (importazione parziale tramite *Impostazioni realm → Azione → Importazione parziale*,
o `kc.sh import`), come utilizzato dai propri test di BuggyWuggy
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

Con *Percorso completo del gruppo* su, il claim ha `/parent/child` percorsi; scrivi `idp-group` nello stesso modo.

### Microsoft Entra ID {#microsoft-entra-id}

Nel centro amministrativo di Entra: **Registrazioni delle app → Nuova registrazione**:

1. Nome `BuggyWuggy`, *Account in questa directory organizzativa solo*, URI di reindirizzamento
   piattaforma **Web**: `https://bugs.example.org/login/oauth2/code/entra`.
2. **Autenticazione → Web → URI di reindirizzamento**: aggiungi anche `https://bugs.example.org/login`;
   Entra ID torna solo a un URI di reindirizzamento post-logout che è registrato come URI di reindirizzamento.
3. **Certificati e segreti → Nuovo segreto client**: copia il *valore* (non l'id). Nota la
   data di scadenza: i login in BuggyWuggy falliscono una volta che scade.
4. **Configurazione del token → Aggiungi un'affermazione facoltativa → ID**: `email`, `preferred_username`.
   Per i gruppi: **Aggiungi affermazione gruppo → Gruppi di sicurezza**, affermazione ID token *ID gruppo*.
5. Copia l'*ID directory (tenant)* e *ID applicazione (client)* da **Panoramica**.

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

Note:

- Usa l'id tenant nell'issuer, non `common` o `organizations`: l'issuer nei
  token deve essere uguale a `issuer-uri`.
- Entra ID **non** invia `email_verified`, quindi `link-users-by: email` rifiuta di collegare
  gli account esistenti. Usa `username` (i nomi utente di BuggyWuggy uguali all'UPN) o `none`, o
  lascia agli amministratori creare gli account con nomi utente corrispondenti.
- L'affermazione gruppo contiene l'*object id* del gruppo, non i nomi. Gli utenti in più di 200 gruppi
  non ricevono affatto l'affermazione gruppo (*overage dei gruppi*); assegna i gruppi rilevanti all'applicazione (*Applicazioni aziendali → BuggyWuggy → Proprietà → Assegnazione necessaria*,
  e *Configurazione del token → Gruppi assegnati all'applicazione*) per rimanere al di sotto di quel limite.

### Authentik {#authentik}

In Authentik: **Applicazioni → Fornitori → Crea → Fornitore OAuth2/OpenID**:

- *Tipo client* Riservato; *URI di reindirizzamento*: `https://bugs.example.org/login/oauth2/code/authentik`
  (stretto); chiave di firma: il certificato predefinito.
- *Impostazioni avanzate del protocollo → Scopes*: `openid`, `email`, `profile` (la mappatura predefinita
  `profile` dello scope include l'affermazione `groups` con i nomi dei gruppi).
- Poi **Applicazioni → Crea** con slug `buggywuggy` e questo provider.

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

L'issuer termina con `/`. Authentik invia `email_verified: false` a meno che non venga configurato
altrimenti: per `link-users-by: email`, crea una mappatura dello scope che restituisce
`"email_verified": True` per gli indirizzi che ti fiduchi, o usa `username`.

### Google Workspace {#google-workspace}

Nella console Google Cloud dell'organizzazione: **APIs & Services → OAuth consent screen**
con *Tipo utente* **Interno** (solo account dell'organizzazione Workspace), quindi
**Credenziali → Crea credenziali → ID client OAuth**, tipo *Applicazione Web*, URI di reindirizzamento autorizzato
`https://bugs.example.org/login/oauth2/code/google`.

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

Google non invia gruppi e non ha un endpoint di logout. **Importante:** con uno schermo di consenso *Esterno*
ogni account Google al mondo può accedere; quindi mantieni `create-users: false`, in modo che solo
gli account creati da un amministratore possano accedere.

### GitLab {#gitlab}

In GitLab: **Area di amministrazione → Applicazioni → Nuova applicazione** (o all'interno di un gruppo: *Impostazioni →
Applicazioni*): URI di reindirizzamento `https://bugs.example.org/login/oauth2/code/gitlab`,
*Confidenziale* attivo, ambiti `openid`, `profile`, `email`.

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

La pretesa di GitLab `groups` (dal punto finale userinfo) include percorsi completi dei gruppi. GitLab non ha
nessun endpoint di disconnessione per le applicazioni.

### Forgejo {#forgejo}

In Forgejo: **Amministrazione del sito → Integrazioni → Applicazioni** (o *Impostazioni →
Applicazioni* di un utente o organizzazione): nome `BuggyWuggy`, URI di reindirizzamento
`https://bugs.example.org/login/oauth2/code/forgejo`, *Client riservato* attivo.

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

L'issuer è `ROOT_URL` di Forgejo, con il suffisso `/`. Con l'ambito `groups`, il
claim `groups` contiene i nomi delle organizzazioni e le voci `organisation:team`. Forgejo non ha
nessun endpoint di logout.

## Proxy inverso e certificati {#reverse-proxy-and-certificates}

**Dietro un proxy inverso** BuggyWuggy deve conoscere lo schema e il nome host pubblici, entrambi per
l'URL di callback che invia all'IdP e per quello che verifica quando il browser torna. Imposta, come
descritto in [HTTPS con un proxy inverso](installation.md#https-with-a-reverse-proxy):

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Senza `SERVER_FORWARD_HEADERS_STRATEGY=framework`, BuggyWuggy invia
`http://localhost:8080/login/oauth2/code/<id>` come callback, che l'IdP rifiuta (*invalid
redirect_uri*).

**Il certificato dell'IdP** deve essere fidato da Java. Un certificato da un CA pubblico funziona così com'è.
Per un CA interno, aggiungilo a un truststore e indicagli dove trovarlo, ad esempio in
`/etc/buggywuggy/buggywuggy.env`:

```sh
# keytool -importcert -alias company-ca -file company-ca.pem \
#         -keystore /etc/buggywuggy/truststore.p12 -storetype PKCS12 -storepass changeit -noprompt
# (also import the default CAs if other HTTPS connections, e.g. to the mail server, need them:
#  keytool -importkeystore -srckeystore $JAVA_HOME/lib/security/cacerts -srcstorepass changeit
#          -destkeystore /etc/buggywuggy/truststore.p12 -deststorepass changeit)
JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/etc/buggywuggy/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit
```

BuggyWuggy si connette all'IdP direttamente (endpoint di discovery, token, userinfo e JWKS): l'IdP deve essere raggiungibile dal server, non solo dai browser degli utenti, e sotto lo stesso
nome host di `issuer-uri`.

**Orologio.** I token ID vengono verificati per la scadenza; mantieni gli orologi di BuggyWuggy e dell'IdP
sincronizzati (NTP).

## Amministrazione {#administration}

- **Amministrazione → Utenti → *utente*** ha una sezione **Single sign-on** con i provider a cui
  l'utente è collegato, l'indirizzo e-mail fornito dall'IdP e la prima e ultima login. **Unlink**
  rimuove il collegamento e fa disconnettere l'utente ovunque; la prossima login con quel provider
  sarà nuovamente una prima login (collegata, creata o rifiutata in base alle impostazioni del
  provider). Usalo quando un account è stato collegato a una persona sbagliata, o l'IdP è stato
  sostituito.
- **Disattivare** un utente termina le sue sessioni e blocca anche i login di single sign-on.
- Gli utenti che si loggano solo attraverso un IdP non hanno una password: il badge *SSO only*.
  *Imposta password* ne dà una (utile per un amministratore di sistema con `password-login: system-admins`).
- Il registro (`journalctl -u buggywuggy`) mostra ogni login SSO, collegamento, creazione account e cambio gruppo
  al livello INFO, e i login rifiutati o falliti con il loro motivo.

La tabella del database è `user_identity` (vedi [Modello di dominio](../../domain-model.md)):

```sql
select u.username, i.provider, i.subject, i.email, i.created_at, i.last_login_at
from user_identity i join user_account u on u.id = i.user_id order by u.username;
```

## Risoluzione dei problemi {#troubleshooting}

La pagina di accesso mostra un messaggio; il registro di BuggyWuggy contiene i dettagli.

| Messaggio sulla pagina di accesso | Causa e rimedio |
|---|---|
| *Il provider di identità non può essere raggiunto al momento* | La scoperta a `<issuer-uri>/.well-known/openid-configuration` è fallita (URI errato, DNS, firewall, certificato). Il registro contiene l'eccezione. BuggyWuggy riprova dopo un minuto. |
| *Questo provider di single sign-on non è configurato* | L'id nell'URL non è presente nella configurazione (un vecchio segnalibro, o l'id è stato rinominato). |
| *Non hai ancora un account BuggyWuggy* | `create-users: false` e nessun account esistente è stato trovato da `link-users-by`. Crea l'account (solo SSO) con lo stesso indirizzo e-mail o nome utente. |
| *Il tuo indirizzo e-mail non è verificato dal provider di identità* | Esiste un account con quell'indirizzo, ma l'IdP invia `email_verified: false` o niente (Entra ID). Verifica l'indirizzo presso l'IdP o usa `link-users-by: username`. |
| *Il tuo account BuggyWuggy è stato disattivato* | Attiva l'account sotto Amministrazione → Utenti. |
| *Esiste già un account con il tuo nome utente / indirizzo e-mail* | `create-users: true` ha cercato di creare un account, ma il nome o l'indirizzo è già occupato da un account non collegato. Collega tramite quell'attributo, o modifica uno degli account. |
| *già collegato a un'altra identità presso questo provider* | L'account è collegato a un altro `sub` dello stesso provider (es. l'account IdP è stato ricreato). **Rimuovi il collegamento** sotto Amministrazione → Utenti. |
| *Il tuo nome utente presso il provider di identità non può essere utilizzato* | L'`username-claim` manca o non corrisponde alle regole del nome utente di BuggyWuggy. Scegli un altro claim (es. `email`). |
| *Il provider di identità non ha fornito un indirizzo e-mail* | Aggiungi l'ambito `email`, e assicurati che l'utente abbia un indirizzo presso l'IdP. |
| *L'accesso presso il provider di identità è stato annullato* | L'utente ha annullato, o ha rifiutato il consenso. |
| *L'accesso con single sign-on non ha funzionato* | Vedere il registro: ad esempio `invalid_redirect_uri` / *mismatch redirect_uri* (header proxy, vedere sopra), `invalid_client` (segreto client errato, o è scaduto), `invalid_id_token` (emittente diverso da `issuer-uri`, spesso un mancante o un extra finale `/`; o orologi non sincronizzati). |

Altri sintomi:

- **L'IdP dice *URI di reindirizzamento non valido*** prima del modulo di accesso: l'URL di callback inviato da BuggyWuggy
  non è registrato. Guarda il parametro `redirect_uri` nella barra degli indirizzi del browser;
  `http://` o l'host errato significa che le impostazioni proxy sopra sono mancanti.
- **Dopo il logout, l'IdP mostra la propria pagina** invece di tornare: registra
  `https://bugs.example.org/login` come URI di reindirizzamento post-logout.
- **I gruppi non sono sincronizzati:** decodifica il token ID o userinfo (livello di registro
  `org.springframework.security=DEBUG`, temporaneamente) e controlla il nome del claim e i valori esatti
  dei gruppi; controlla che il gruppo BuggyWuggy esista.

## Testing {#testing}

I test di integrazione di BuggyWuggy (`SsoIntegrationTest`, `SsoTwoFactorIntegrationTest`) effettuano l'accesso
tramite un provider OIDC reale:

- di default **Keycloak** in un container (Testcontainers, immagine
  `quay.io/keycloak/keycloak:26.8.1`) con il realm
  `server/src/test/resources/sso/keycloak-realm.json`;
- con `BUGGYWUGGY_TEST_OIDC=mock` un piccolo provider OIDC all'interno del test JVM (code flow, PKCE,
  RS256 ID tokens, userinfo, end session), come nei runner CI.

Per provare il single sign-on manualmente con lo stesso realm:

```sh
docker run --rm -p 127.0.0.1:18180:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
  -v $PWD/server/src/test/resources/sso/keycloak-realm.json:/opt/keycloak/data/import/realm.json:ro \
  quay.io/keycloak/keycloak:26.8.1 start-dev --import-realm
```

e configurare il provider con `issuer-uri: http://localhost:18180/realms/buggywuggy`,
`client-id: buggywuggy`, `client-secret: test-secret`. Gli utenti sono `alice`, `bob`, `carol`
e `dave`, ciascuno con la password `<name>-password`; `alice` è nel gruppo
`buggywuggy-admins`, e l'indirizzo e-mail di `carol` non è verificato.
