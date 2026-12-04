<!-- source: installation.md d702e7814cd5b20346e5a5b3d25e477034523790 machine -->
# Installatiehandleiding van BuggyWuggy {#buggywuggy-installation-guide}

Deze handleiding legt uit hoe je een BuggyWuggy-server kunt installeren, configureren, draaien, back-uppen en upgraden.

> **Status:** BuggyWuggy is in vroege ontwikkeling. Het is geschikt voor proeven en kleine
> interne gebruik. Gepubliceerde versies staan op de
> [releasespagina op GitHub](https://github.com/LibrePlan/BuggyWuggy/releases); je kunt het ook
> bouwen vanuit de bron. Beheer wordt gedeeltelijk uitgevoerd via de REST API (zie
> [Beheer](#administration)).

## Inhoud {#contents}

1. [Overzicht](#overview)
2. [Vereisten](#requirements)
3. [De database voorbereiden](#preparing-the-database)
4. [BuggyWuggy verkrijgen](#getting-buggywuggy)
   - [Een release downloaden](#downloading-a-release)
   - [Bouwen vanuit de bron](#building-from-source)
5. [Configuratie](#configuration)
   - [E-mail](#e-mail)
   - [Issues via e-mail](#issues-from-e-mail)
   - [Tweestapsverificatie](#two-factor-login)
   - [Sleutels voor geheimen](#keys-for-secrets)
   - [Single sign-on](#single-sign-on)
6. [BuggyWuggy uitvoeren](#running-buggywuggy)
7. [Eerste keer instellen](#first-time-setup)
8. [Als service uitvoeren (systemd)](#running-as-a-service-systemd)
9. [HTTPS met een reverse proxy](#https-with-a-reverse-proxy)
10. [Op Kubernetes uitvoeren](#running-on-kubernetes)
11. [Beheer](#administration)
    - [Talen](#languages)
    - [Importeren van andere trackers](#importing-from-other-trackers)
    - [Voorbeeldprojecten](#example-projects)
    - [Donatie](#donation)
12. [Back-up en herstel](#backup-and-restore)
13. [Upgraden](#upgrading)
    - [Automatische implementatie op een testserver](#automatic-deployment-to-a-test-server)
14. [Monitoreren](#monitoring)
15. [Probleemoplossing](#troubleshooting)

## Overzicht {#overview}

BuggyWuggy is een enkele Java-toepassing (één `.jar` bestand) die zowel de server als
de webinterface bevat. Het slaat zijn gegevens op in PostgreSQL, en de bestanden die
aan issues zijn bijgevoegd in een datamap op de schijf. Het heeft geen andere services nodig:
geen zoekmachine, geen berichtenwachtrij en geen cache.

```
 Browser ──HTTPS──> reverse proxy (nginx, Apache, Caddy …) ──HTTP──> BuggyWuggy (:8080) ──> PostgreSQL
```

- Het databasemodel wordt automatisch aangemaakt en bijgewerkt wanneer de toepassing start.
- Zoeken gebruikt de ingebouwde volledige tekstzoeking van PostgreSQL. Er is geen aparte index die
  opnieuw moet worden opgebouwd.
- Inlogsessies worden opgeslagen in PostgreSQL. Een herstart logt gebruikers niet uit, en meerdere
  instanties kunnen één database delen.

## Vereisten {#requirements}

| Component | Versie | Opmerkingen |
|---|---|---|
| Java | 25 | Alleen een Java runtime is nodig om BuggyWuggy *te draaien*; het bouwen vereist ook de JDK. |
| PostgreSQL | 16 of nieuwer | De `pg_trgm` extensie moet beschikbaar zijn (het is onderdeel van de standaard PostgreSQL pakketten). |
| Besturingssysteem | Elk dat Java 25 draait | Deze instructies gebruiken Linux. |
| Geheugen | 1 GB RAM voor de toepassing | Meer voor grote installaties. |

Om **te bouwen** vanuit de bron heb je ook Git en internettoegang nodig. Maven en Node.js hoeven niet geïnstalleerd te zijn: de ingebouwde Maven wrapper (`./mvnw`) downloadt Maven, en de bouw downloadt zijn eigen kopie van Node.js voor de webinterface.

## Voorbereiden van de database {#preparing-the-database}

Maak een databasegebruiker en een database aan die wordt beheerd door die gebruiker. Kies je eigen wachtwoord:

```sh
sudo -u postgres psql -c "create role buggywuggy login password 'choose-a-strong-password'"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
```

BuggyWuggy maakt alle tabellen zelf aan bij de eerste start. Het activeert ook de `pg_trgm` extensie.
Als de databasegebruiker niet is toegestaan om extensies te maken, activeer het een keer als supergebruiker:

```sh
sudo -u postgres psql -d buggywuggy -c "create extension if not exists pg_trgm"
```

### Het proberen met Docker {#trying-it-out-with-docker}

Voor een snelle test kun je PostgreSQL starten met Docker. Het repository bevat een
`compose.yaml` die PostgreSQL 16 start met gebruiker, wachtwoord en database allemaal ingesteld op
`buggywuggy`:

```sh
docker compose up -d
```

Gebruik deze standaardreferenties niet in productie.

## BuggyWuggy verkrijgen {#getting-buggywuggy}

BuggyWuggy is één bestand, `buggywuggy.jar`. Download het van een release, of bouw het zelf.

### Het downloaden van een release {#downloading-a-release}

Elke versie wordt gepubliceerd op de
[releasespagina op GitHub](https://github.com/LibrePlan/BuggyWuggy/releases). Een release bevat:

| Bestand | Inhoud |
|---|---|
| `buggywuggy-<version>.jar` | BuggyWuggy zelf: server en webinterface. |
| `buggywuggy-<version>.jar.sha256` | De SHA-256 checksum van de jar. |
| `buggywuggy-<version>-server.cdx.json`, `buggywuggy-<version>-web.cdx.json` | De SBOMs (CycloneDX): de bibliotheken in de server en de webinterface. |

Download de jar en de checksum, controleer de jar en installeer het onder zijn gebruikelijke naam:

```sh
sha256sum -c buggywuggy-<version>.jar.sha256
sudo install -D -m 644 buggywuggy-<version>.jar /opt/buggywuggy/buggywuggy.jar
```

Elke release wordt gebouwd en getest vanuit zijn versietag (`v<version>`) in de repository, dus zijn
broncode is die tag.

### Bouwen vanuit de bron {#building-from-source}

```sh
git clone <repository-url> buggywuggy
cd buggywuggy
./mvnw package -DskipTests
```

Het resultaat is één bestand: `server/target/buggywuggy.jar`. Kopieer het naar de server, bijvoorbeeld naar `/opt/buggywuggy/buggywuggy.jar`.

Het uitvoeren van de tests (`./mvnw package` zonder `-DskipTests`) vereist ook Docker, omdat de tests hun eigen PostgreSQL-container starten. Zie de README voor het uitvoeren van tests zonder Docker.

## Configuratie {#configuration}

BuggyWuggy wordt geconfigureerd met omgevingsvariabelen of een [configuratiebestand](#configuration-file):

| Variabele | Standaard | Beschrijving |
|---|---|---|
| `BUGGYWUGGY_DB_URL` | `jdbc:postgresql://localhost:5432/buggywuggy` | JDBC-URL van de database. |
| `BUGGYWUGGY_DB_USER` | `buggywuggy` | Databasegebruiker. |
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` | Database-wachtwoord. **Stel dit altijd in in productie.** |
| `BUGGYWUGGY_PORT` | `8080` | HTTP-poort waarop de toepassing luistert. |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | Hoe lang een inactieve login geldig blijft, bijvoorbeeld `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Stel dit in op `true` wanneer gebruikers BuggyWuggy bereiken via HTTPS (aanbevolen). De sessie-cookie wordt dan alleen over HTTPS verzonden. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(willekeurig, geschreven naar de log)* | Vaste token voor de eerste keer installeren. Handig voor automatische installaties. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relatief ten opzichte van de werkmap) | Map voor bijlagenbestanden en, tenzij anders opgegeven, de [sleutels voor geheimen](#keys-for-secrets). Deze wordt aangemaakt als nodig en moet schrijfbaar zijn voor BuggyWuggy. Gebruik een absolute pad in productie, bijvoorbeeld `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | Grootste bestand dat kan worden bijgevoegd, bijvoorbeeld `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Grootste totale grootte van de bestanden in één upload. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Waar gebruikers de broncode van krijgen, weergegeven onder Help → Over. De AGPL vereist het bieden van de broncode van de versie die je draait: richt het naar je eigen opslagplaats als je BuggyWuggy hebt aangepast. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Bij single sign-on: wie mag inloggen met een wachtwoord (`all`, `system-admins`, `none`); zie [Single sign-on](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: elke gebruiker logt in met een code van een authenticatorapp naast het wachtwoord; zie [Tweestapsverificatie](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | De naam die authenticatorapps tonen met de code, bijvoorbeeld `BuggyWuggy ACME` wanneer gebruikers meerdere installaties hebben. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY` | *(de bestanden in `<data directory>/secrets/`)* | De sleutels voor geheimen in de database, in Base64; zie [Sleutels voor geheimen](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Maak een ontbrekende sleutel voor geheimen aan wanneer dat niets kost (een nieuwe installatie). Stel dit in op `false` waar de schijf niet wordt behouden, bijvoorbeeld op [Kubernetes](#running-on-kubernetes); BuggyWuggy start dan niet zonder de sleutels. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Schrijf een [configuratiebestandssjabloon](#configuration-file) bij de eerste start als er geen is. Stel dit in op `false` in containers. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Download de xkcd-comic van de donatie-tekst op de inlogpagina één keer van imgs.xkcd.com (zie [Donatie](#donation)). `false`: BuggyWuggy contacteert xkcd.com nooit, en de inlogpagina toont alleen de toewijzing van de comic. |

**Waarden uit bestanden (`_FILE`).** Elke `BUGGYWUGGY_…` variabele kan ook worden gegeven als hetzelfde
naam met `_FILE`: het pad naar een bestand dat de waarde bevat, zoals een gemount Kubernetes of
Docker geheim. Bijvoorbeeld `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Één regel
break aan het einde van het bestand wordt genegeerd. Dit houdt wachtwoorden buiten de omgeving van de
proces en buiten `docker inspect`. Wanneer zowel `BUGGYWUGGY_X` en `BUGGYWUGGY_X_FILE` zijn ingesteld,
wordt `BUGGYWUGGY_X` gebruikt en de log waarschuwt; een `_FILE` dat niet gelezen kan worden stopt BuggyWuggy bij
start-up. (Spring Boot's eigen `spring.config.import=configtree:/run/secrets/` werkt ook.)

Omdat BuggyWuggy een Spring Boot-toepassing is, kan elke standaard Spring Boot-instelling ook worden
gegeven als een omgevingsvariabele. Een die nuttig is achter een reverse proxy:

| Variabele | Aanbevolen waarde | Beschrijving |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Vertrouw de `X-Forwarded-*` headers van je reverse proxy, zodat de toepassing weet van de oorspronkelijke schema (HTTPS) en host. Stel dit alleen in als BuggyWuggy **alleen** via de proxy bereikt kan worden. |

Inlogbescherming is ingebouwd: na 5 mislukte inlogpogingen voor hetzelfde gebruikersnaam vanaf het
zelfde adres, worden verdere pogingen 15 minuten geweigerd, evenals alle inlogpogingen vanaf een
adres met 50 mislukte pogingen voor elke gebruikersnaam (instellingen `buggywuggy.security.login-throttle.*`).
Achter een reverse proxy hangt dit af van de proxy die het echte adres van de client doorgeeft; zie
[HTTPS met een reverse proxy](#https-with-a-reverse-proxy).

### Configuratiebestand {#configuration-file}

In plaats van omgevingsvariabelen kun je een configuratiebestand in YAML gebruiken. Elke instelling heeft
een naam in het bestand. BuggyWuggy leest het bestand van één van deze locaties:

- een locatie die je geeft met `--spring.config.additional-location=file:<path>` of de
  omgevingsvariabele `SPRING_CONFIG_ADDITIONAL_LOCATION=file:<path>`, bijvoorbeeld
  `/etc/buggywuggy/application.yml`;
- anders `config/application.yml` of `application.yml` in het werkdirectory (de
  map waarin BuggyWuggy wordt gestart vanuit).

**Sjabloon.** Wanneer BuggyWuggy start en geen configuratiebestand vindt, schrijft het er een met elke
instelling, de standaardwaarde en een uitleg, alles gecommenteerd. Het gaat naar de locatie
die wordt gegeven met `--spring.config.additional-location` als er één is (voeg de locatie vooraf aan
`optional:` toe, zoals in `optional:file:/etc/buggywuggy/application.yml`, zodat BuggyWuggy kan starten
terwijl het bestand nog niet bestaat), anders naar `config/application.yml` in het werkdirectory.
De log noemt het bestand. Het is alleen leesbaar voor de eigenaar en groep, en een bestaand bestand wordt nooit overschreven. Wanneer BuggyWuggy het niet kan schrijven, bijvoorbeeld onder
systemd (zie hieronder), zegt de log dat en start BuggyWuggy normaal. Je kunt altijd de
sjabloon zelf afdrukken, zonder BuggyWuggy te starten:

```sh
java -jar buggywuggy.jar config-template > application.yml
```

Om een instelling te veranderen, verwijder de `#` ervoor en voor de sleutels waartoe het behoort,
bewaar de indentatie, en start BuggyWuggy opnieuw. Regels die beginnen met `##` zijn uitleg. Stel
`BUGGYWUGGY_CONFIG_GENERATE=false` in om BuggyWuggy te laten stoppen met het schrijven van de sjabloon.

**Welk bestand wordt gebruikt.** **Beheer → E-mail** toont het configuratiebestand dat BuggyWuggy
daadwerkelijk heeft gelezen, onder *Configuratiebestand*.

**Bestand of omgevingsvariabele.** Stel elke instelling in één plek in: in het bestand of als een
omgevingsvariabele, niet beide. Wanneer een instelling in beide plekken staat, varieert het gebruik per instelling.

Voorbeeld:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/buggywuggy
    username: buggywuggy
    password: choose-a-strong-password
buggywuggy:
  data-dir: /var/lib/buggywuggy
  base-url: https://bugs.example.org
  mail:
    host: smtp.example.org
    port: 587
    username: bugs@example.org
    password: the-mail-password
    security: starttls
    from: "BuggyWuggy <bugs@example.org>"
```

Het bestand bevat wachtwoorden: maak het alleen leesbaar voor root en de `buggywuggy` groep
(`chmod 640`, `chown root:buggywuggy`).

**TaskWarrior urgentie.** De coëfficiënten van de urgentieberekening worden ingesteld onder
`buggywuggy.taskwarrior.urgency`; zie [TaskWarrior urgentie](taskwarrior.md#configuration).

### E-mail {#e-mail}

BuggyWuggy stuurt e-mailmeldingen over issues (zie de
[Gebruikersgids](user-guide.md#e-mail-notifications)). Zonder `buggywuggy.mail.host`, wordt geen e-mail
gestuurd. De instellingen, in de configuratiebestand of als omgevingsvariabelen:

| Instelling | Omgevingsvariabele | Standaard | Beschrijving |
|---|---|---|---|
| `buggywuggy.base-url` | `BUGGYWUGGY_BASE_URL` | `http://localhost:8080` | Het adres waar gebruikers BuggyWuggy openen. Links in e-mails verwijzen hierheen. **Stel dit in als je e-mail gebruikt.** |
| `buggywuggy.mail.host` | `BUGGYWUGGY_MAIL_HOST` | *(leeg: geen e-mail)* | SMTP-server. |
| `buggywuggy.mail.port` | `BUGGYWUGGY_MAIL_PORT` | `587` | SMTP-poort: meestal 587 met `starttls`, 465 met `ssl`, 25 voor een lokale relay. |
| `buggywuggy.mail.security` | `BUGGYWUGGY_MAIL_SECURITY` | `starttls` | `starttls` (verplicht, niet optioneel), `ssl` of `none`. |
| `buggywuggy.mail.username` | `BUGGYWUGGY_MAIL_USERNAME` | *(leeg: geen inloggen)* | SMTP-inlognaam. |
| `buggywuggy.mail.password` | `BUGGYWUGGY_MAIL_PASSWORD` | | SMTP-wachtwoord. |
| `buggywuggy.mail.from` | `BUGGYWUGGY_MAIL_FROM` | `BuggyWuggy <buggywuggy@localhost>` | Afzender van de e-mails. Veel e-mailserver accepteren alleen hun eigen adressen hier. |
| `buggywuggy.mail.quiet-period` | | `60s` | Veranderingen door één persoon aan één issue worden samengevoegd in één e-mail zodra er niets is gebeurd gedurende deze tijd… |
| `buggywuggy.mail.max-delay` | | `5m` | …maar een e-mail wordt nooit langer dan dit vastgehouden. |
| `buggywuggy.mail.max-attempts` | | `8` | Proberen om een e-mail te sturen voordat het als mislukt wordt beschouwd. De wachttijd verdubbelt na elke poging (1, 2, 4 … minuten, maximaal een uur). |
| `buggywuggy.mail.retention` | | `30d` | Gestuurde en mislukte e-mails worden zo lang bewaard, daarna worden ze verwijderd. |
| `buggywuggy.mail.timeout` | | `30s` | Time-out voor het verbinden en communiceren met de e-mailserver. |
| `buggywuggy.mail.poll-interval` | | `10s` | Hoe vaak wachtrijmeldingen en e-mails worden verwerkt. |
| `buggywuggy.mail.cleanup-cron` | | `0 17 3 * * *` | Wanneer oude e-mails worden verwijderd (cron: seconde, minuut, uur, dag, maand, werkdag). |

E-mails worden eerst opgeslagen in de database en daarna verzonden door een achtergrondtaak, dus een e-mailserver
die offline is, vertraagt BuggyWuggy niet en geen e-mail wordt verloren bij een opstart. Meerdere
BuggyWuggy instanties kunnen één database delen; elke e-mail wordt slechts één keer verzonden.

Na het wijzigen van de instellingen, herstart BuggyWuggy en gebruik **Testmail versturen** op de
**Beheer → E-mail** pagina.

### Issues van e-mail {#issues-from-e-mail}

BuggyWuggy kan mailboxen lezen via IMAP en maakt van elke e-mail een **onbehandeld issue**, in het
project van die mailbox. Er kunnen meerdere mailboxen zijn, elk voor één project (bijvoorbeeld
`support@` in SUP en `feedback@` in FEEDBACK); ze worden één na één gecontroleerd, en een
mailbox die niet bereikt kan worden, houdt de andere niet op. Ze worden alleen in het configuratiebestand ingesteld; **Beheer → E-mail** toont ze, met de laatste controle, fouten en de laatste 50
e-mails die zijn verwerkt.

```yaml
buggywuggy:
  inbound-mail:
    poll-interval: 2m
    mailboxes:
      - name: support
        host: imap.example.org
        username: support@example.org
        password: the-imap-password
        project: SUP
      - name: feedback
        host: imap.example.org
        username: feedback@example.org
        password: the-other-password
        project: FEEDBACK
        accept: donor-proof
```

| Instelling (per mailbox) | Standaard | Beschrijving |
|---|---|---|
| `name` | | Een naam van jouw keuze, voor het logbestand en de overzicht. Moet uniek zijn. |
| `host`, `port` | `993` | IMAP-server. |
| `security` | `ssl` | `ssl` (poort 993), `starttls` (poort 143, vereist) of `none`. |
| `username`, `password` | | IMAP-login. |
| `folder` | `INBOX` | De map die wordt gelezen. |
| `processed-folder` | `Processed` | Waar verwerkte e-mails naar worden verplaatst. Aangemaakt als deze niet bestaat. |
| `spam-folder` | `Spam` | Waar afgewezen e-mails naar worden verplaatst. Aangemaakt als deze niet bestaat. |
| `project` | | De sleutel van het project waarin de issues terechtkomen. |
| `issue-type` | `Task` | Het issue-type van nieuwe issues. |
| `accept` | `anyone` | `anyone`, of `donor-proof`: alleen e-mails met een geldig donorbewijs, zoals **Help → Feedback versturen** het stuurt; andere e-mails zijn spam. |
| `address` | de gebruikersnaam, als het een e-mailadres is | Waar antwoorden terugkomen: de Reply-To van externe reacties. |
| `max-attachment-size` | `10MB` | Grotere bestanden worden overgeslagen (de beschrijving zegt welke). |
| `timeout` | `30s` | Time-out voor de IMAP-server. |

`buggywuggy.inbound-mail.poll-interval` (standaard `2m`) stelt vast hoe vaak de mailboxen worden gecontroleerd.
Meerdere BuggyWuggy instanties die een database delen maken nooit twee issues van één e-mail, maar laten
alleen één van hen de mailboxen lezen.

**Wat er van een e-mail wordt gemaakt.** Het onderwerp wordt de samenvatting, en de **hele tekst** de
omschrijving, zodat niets verloren gaat: platte tekst wordt behouden zoals het was geschreven (Markdown tekens
worden ontsnapt), een HTML-only e-mail wordt omgezet naar tekst, en onderaan staat wie het heeft gestuurd en wanneer.
Bestanden worden bijlagen. De afzender wordt de melder: een bestaand account met dat e-mailadres, of anders een inactieve placeholder genaamd naar het adres, zodat je ziet wie het was.
E-mails van het feedbackformulier krijgen het issue-type van het feedback (*Bug* of *Feature*) en de label
`feedback`. E-mails worden **nooit verwijderd**: na verwerking worden ze verplaatst naar de verwerkte map.

**E-mails die geen issue zijn.** Automatische e-mails (uitgeschakelde antwoorden, mailinglijsten, e-mails met
`Auto-Submitted`) en e-mails van het eigen adres van de mailbox worden genegeerd, zodat BuggyWuggy geen
mailloop kan starten. Met `accept: donor-proof` wordt e-mail zonder geldig, onverlopen donorbewijs
als spam beschouwd: het wordt verplaatst naar de spammap en wordt vastgelegd als `spam from … removed`. Elke e-mail wordt
één keer verwerkt (via zijn Message-ID), ook als het verplaatsen mislukt; een e-mail die niet verwerkt kan worden blijft in de
map en wordt opnieuw geprobeerd bij de volgende controle.

**Antwoorden via e-mail.** Op een issue dat via e-mail is aangemaakt, is een reactie **intern** standaard:
alleen mensen in BuggyWuggy zien het. Kies **Antwoord op …** boven het reactieveld om het
**extern** te maken: het wordt dan ook per e-mail verstuurd naar de afzender, als antwoord op de oorspronkelijke e-mail, met de
mailbox's `address` als Reply-To. Externe reacties zijn gemarkeerd *Verzonden via e-mail*; het bewerken ervan later stuurt het niet opnieuw. Het versturen vereist de mailserver van de vorige sectie.

**Antwoorden.** Wanneer de afzender antwoordt, wordt het antwoord een reactie op hetzelfde issue, getoond
rechtsonder het externe commentaar dat het antwoordt (gemarkeerd *Antwoord via e-mail*). Een antwoord wordt herkend via de Message-ID van de e-mail die het antwoordt (In-Reply-To / References), of anders via de
issue-sleutel in het onderwerp (`[SUP-12]`), en alleen wanneer het komt van de afzender van het issue; e-mail van
iemand anders wordt een nieuw issue. Antwoorden vereisen geen donorbewijs: ze antwoorden op een van onze e-mails. De
tekst die het antwoord citeert (van "Op … schreef:" of het soortgelijke, of `>` regels aan het einde) wordt apart behouden,
onder **Geciteerde tekst tonen**. Bestanden worden bijlagen van het issue. **Een antwoord op een gesloten issue
opent het opnieuw.**

**Nieuw issue vanuit een antwoord.** Wanneer een antwoord iets nieuws oproept, **Nieuw issue vanuit dit
antwoord** in het menu van het commentaar maakt er een issue van, met een samenvatting, project, type en
omschrijving om in te vullen. De afzender wordt zijn melder en contact e-mail, het krijgt de
bijlagen van het antwoord, en de twee issues zijn gekoppeld (*gesplitst van* / *gesplitst naar*). Als een **kopie** blijft het antwoord staan, gemarkeerd *Gesplitst in …*; **verplaatst**, het antwoord en zijn bijlagen verlaten het oorspronkelijke issue, dat de rechten krijgt om alle commentaren te verwijderen.

Alles van dit wordt vastgelegd onder `org.buggywuggy.inbound-mail`:

```bash
journalctl -u buggywuggy | grep "Inbound mail"
```

### Tweestapsverificatie {#two-factor-login}

Met `BUGGYWUGGY_TWO_FACTOR=true` (of `buggywuggy.security.two-factor.enabled: true` in de
configuratiebestand) logt elke gebruiker in met een tweede factor: na de wachtwoord, een 6-cijferige code
van een authenticatorapp op hun telefoon (TOTP, RFC 6238), zoals Aegis, FreeOTP, Google
Authenticator of Microsoft Authenticator. Het geldt voor alle gebruikers, inclusief beheerders.

- **Instellen.** Een gebruiker die nog geen tweede factor heeft, gaat via een wizard direct na de
  wachtwoord bij de volgende login: scan de QR-code met de app, voer de code in die de app toont om
  te controleren dat het werkt, en bewaar de 10 **herstelcodes**. Elke herstelcode logt in één keer
  in in plaats van een code van de app, wanneer de telefoon niet ter hand is. Ze worden alleen
  dan getoond; BuggyWuggy bewaart alleen hun hashes.
- **Aanzetten** eindigt elke login gemaakt zonder tweede factor: gebruikers loggen opnieuw in, en
  gaan via de wizard. Uitzetten houdt de tweede factoren van de gebruikers; ze worden opnieuw gebruikt
  wanneer het weer wordt aangezet.
- **Verloren telefoon.** Een beheerder opent de gebruiker onder **Beheer → Gebruikers** en
  klikt op **Tweestapsverificatie resetten**. Dit verwijdert het geheim en de herstelcodes en logt
  de gebruiker uit overal; de volgende login start de wizard opnieuw. Alleen systeem
  beheerders kunnen het resetten voor een systeembeheerder. Wanneer de laatste systeembeheerder
  beide telefoon en herstelcodes heeft verloren, verwijder dan de tweede factor in de database:
  `delete from user_two_factor where user_id = (select id from user_account where username = 'admin');`
  (en hetzelfde voor `user_recovery_code`).
- **Klok.** De codes zijn afhankelijk van de tijd: houd de klok van de server gesynchroniseerd (NTP, bijvoorbeeld
  `timedatectl set-ntp true`). Codes van 30 seconden voor of na worden ook geaccepteerd; elke
  code werkt slechts één keer.
- **Verkeerde codes** tellen als mislukte inlogpogingen (zie de inlogbescherming hierboven): na 5, moet de gebruiker
  15 minuten wachten en opnieuw beginnen met het wachtwoord. Een inlogpoging wacht maximaal 5 minuten
  op de code.
- **De sleutel.** De geheimen worden versleuteld opgeslagen in de database (AES-256-GCM), met de
  tweestapsverificatiesleutel; zie [Sleutels voor geheimen](#keys-for-secrets). Back-up het; zonder het moet elke gebruiker
  tweestapsverificatie opnieuw instellen, na een beheerder die hun heeft gereset.
- **Scripts en de REST API** loggen in zoals de webinterface (`POST /api/v1/auth/login`, dan
  `POST /api/v1/auth/two-factor` met `{"code": "123456"}`), dus met tweestapsverificatie aan,
  onbeheerde scripts kunnen niet inloggen.
- **Single sign-on** inlogpogingen vragen niet om deze tweede factor; dwing MFA aan de identiteitsprovider in plaats daarvan.

### Sleutels voor geheimen {#keys-for-secrets}

Sommige geheimen worden versleuteld opgeslagen in de database (AES-256-GCM), zodat een kopie van de database,
zoals een back-up, ze niet blootgeeft. Elke soort heeft zijn eigen sleutel van 32 willekeurige bytes:

| Sleutel | Versleutelt | Variabele | Bestand in `<data directory>/secrets/` |
|---|---|---|---|
| Tweestapsverificatie | De geheimen van [tweestapsverificatie](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | De geheimen die [webhook](#webhooks) oproepen ondertekenen | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| AI-server | De API-sleutel van de AI-server | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |

BuggyWuggy haalt elke sleutel op van de eerste van deze locaties die de sleutel heeft:

1. de variabele, met de sleutel in Base64 (44 tekens);
2. de variabele met `_FILE`, bijvoorbeeld `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: het pad naar een bestand met
   de sleutel, ofwel de 32 bytes zelf of Base64 tekst;
3. het bestand in `<data directory>/secrets/`.

Een waarde die is ingesteld maar niet bruikbaar is (geen Base64, niet 32 bytes, een onleesbaar bestand) stopt
BuggyWuggy bij het opstarten; het valt nooit terug op de volgende locatie. **Beheer → Back-up**
toont waar elke sleutel vandaan komt, nooit de sleutel zelf.

**Een nieuwe installatie** krijgt zijn sleutels in `<data directory>/secrets/` bij de eerste start,
leesbaar alleen voor de BuggyWuggy-gebruiker. Met `BUGGYWUGGY_SECRETS_GENERATE=false` gebeurt dat niet:
dan moeten de sleutels worden opgegeven, en BuggyWuggy start niet zonder ze.

**Een ontbrekende of gewijzigde sleutel stopt BuggyWuggy.** BuggyWuggy registreert een vingerafdruk (SHA-256) van
elke sleutel in de database. Wanneer een sleutel later ontbreekt of anders is, of wanneer de database geheimen bevat maar de sleutel die ze versleutelde is verdwenen, stopt BuggyWuggy niet starten, en de log zegt
welke sleutel en waar het heeft gekeken. Het maakt nooit een nieuwe sleutel in dat geval: de geheimen die
versleuteld zijn met de oude sleutel zouden verloren gaan. Geef de oorspronkelijke sleutel terug (uit een back-up van de `secrets`
map of van de Kubernetes Secret). Alleen wanneer het echt verloren is: verwijder de geheimen die het versleutelde en de opgeslagen vingerafdruk, en start opnieuw, bijvoorbeeld voor de tweestapsverificatiesleutel:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(voor de webhook-sleutel: `update webhook set active = false, secret_encrypted = ''::bytea;` en
geef elke webhook een nieuw geheim; voor de AI-serversleutel: `delete from application_setting where
key = 'ai-server.api-key';` en voer de API-sleutel opnieuw in).

**Genereren van de sleutels** zonder BuggyWuggy te starten, bijvoorbeeld voor Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

De eerste schrijft `two-factor.key`, `webhook.key` en `ai-server.key` in `bw-secrets/`
(altijd zonder een bestand te overschrijven); de tweede drukt `BUGGYWUGGY_TWO_FACTOR_KEY=…` regels af in plaats daarvan.

**Verplaatsen van een installatie** naar een ander plek, zoals Kubernetes, zonder tweestapsverificatie
inloggen, webhook-geheimen en de AI-servers API-sleutel te verliezen: op de oude server, als de BuggyWuggy-gebruiker
en met zijn omgeving, druk de sleutels af die hij nu gebruikt:

```sh
java -jar buggywuggy.jar secrets export --format env --data-dir /var/lib/buggywuggy
java -jar buggywuggy.jar secrets export --out bw-secrets/ --data-dir /var/lib/buggywuggy
```

Houd de sleutels apart van de database-back-ups, leesbaar alleen voor wie BuggyWuggy beheert.

### Single sign-on {#single-sign-on}

BuggyWuggy kan gebruikers toelaten om in te loggen via een OpenID Connect identiteitsprovider, zoals
Keycloak, Microsoft Entra ID, Authentik, Google Workspace, GitLab of Forgejo, met de optie
om accounts aan te maken en groepen te synchroniseren. Het wordt geconfigureerd in de configuratiebestand; zie
[docs/single-sign-on.md](single-sign-on.md) voor alle instellingen, voorbeelden per provider en
probleemoplossing.

## BuggyWuggy uitvoeren {#running-buggywuggy}

```sh
export BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy
export BUGGYWUGGY_DB_USER=buggywuggy
export BUGGYWUGGY_DB_PASSWORD=choose-a-strong-password
export BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy
java -jar /opt/buggywuggy/buggywuggy.jar
```

Bij de eerste start wordt het databasemodel aangemaakt, en wordt een [configuratiebestand](#configuration-file)
sjabloon geschreven naar `config/application.yml` in de werkmap. Wanneer de log tonen
`Started BuggyWuggyApplication`, open `http://<server>:8080` in een browser.

## Eerste keer instellen {#first-time-setup}

Een nieuwe installatie heeft geen gebruikers. De eerste beheerder wordt aangemaakt met een **setup token**, zodat niemand anders de installatie kan claimen voordat jij dat doet.

1. Zoek het token in de applicatie log:

   ```
   ==========================================================================
     BuggyWuggy has not been set up yet.
     Create the first administrator using this setup token:

         3f6c…

   ==========================================================================
   ```

   Als je `BUGGYWUGGY_SETUP_TOKEN` hebt ingesteld, gebruik dan die waarde in plaats daarvan.

2. Open BuggyWuggy in de browser. Het toont de **Welkom bij BuggyWuggy** pagina.
3. Voer het setup token, een gebruikersnaam, je volledige naam, een e-mailadres en een wachtwoord in van
   minstens 12 tekens.
4. Laat **Voorbeeldprojecten toevoegen** aanstaan om drie kleine voorbeeldprojecten (`EX`, `TEST` en
   `PROC`) in de taal van de pagina te krijgen: een klant e-mail, tests en processen, gedateerd over
   de afgelopen twee weken, met voorbeeldpersonen die niet kunnen inloggen. Er wordt geen e-mail verzonden voor hen. Je
   kunt ze verwijderen, of later toevoegen onder **Beheer → Importeren → Voorbeeldprojecten**.
5. Kies **Beheerder aanmaken** en log in met het nieuwe account.

Deze eerste account is een *systeembeheerder* en lid van de groepen `administrators` en
`users`. Na de installatie kan het token niet langer worden gebruikt.

## Uitvoeren als service (systemd) {#running-as-a-service-systemd}

Er zijn sjablonen voor de service en haar instellingen, met instructies bovenaan:

- de eenheid: [docs/systemd/buggywuggy.service](../../systemd/buggywuggy.service), geïnstalleerd als
  `/etc/systemd/system/buggywuggy.service`;
- de instellingen: [docs/systemd/buggywuggy.env](../../systemd/buggywuggy.env), geïnstalleerd als
  `/etc/buggywuggy/buggywuggy.env` (alleen leesbaar voor root: het bevat het wachtwoord van de database).

Installeer ze als root, vanuit de map met de jar en beide sjablonen:

```sh
useradd --system --home /opt/buggywuggy --shell /usr/sbin/nologin buggywuggy
install -d -m 755 -o root -g root /opt/buggywuggy
install -m 644 -o root -g root buggywuggy.jar /opt/buggywuggy/buggywuggy.jar
install -d -m 750 -o buggywuggy -g buggywuggy /var/lib/buggywuggy
install -d -m 750 -o root -g buggywuggy /etc/buggywuggy
install -m 600 -o root -g root buggywuggy.env /etc/buggywuggy/buggywuggy.env
```

Bewerk `/etc/buggywuggy/buggywuggy.env`: ten minste het wachtwoord van de database en
`BUGGYWUGGY_BASE_URL`. Zonder omgekeerde proxy, stel `BUGGYWUGGY_SECURE_COOKIES=false` in en
verwijder `SERVER_FORWARD_HEADERS_STRATEGY`. Voor e-mailinstellingen, maak ook de
[configuratiebestand](#configuration-file) in dezelfde map aan, met alle instellingen uitgeschakeld:

```sh
java -jar /opt/buggywuggy/buggywuggy.jar config-template \
  | install -m 640 -o root -g buggywuggy /dev/stdin /etc/buggywuggy/application.yml
```

De service kan het niet zelf aanmaken bij de eerste start: het hele bestandssysteem is alleen-lezen voor
het, behalve de data-map `/var/lib/buggywuggy`. De sjabloon houdt BuggyWuggy ook ver weg
van home-mappen, apparaten en kernelinstellingen (`systemd-analyze security buggywuggy`
beoordeelt het 3.0, "OK").

Start het en volg de log (dit is ook waar de setup-token verschijnt):

```sh
install -m 644 -o root -g root buggywuggy.service /etc/systemd/system/buggywuggy.service
systemctl daemon-reload
systemctl enable --now buggywuggy
journalctl -u buggywuggy -f
```

Als je de jar of de data ergens anders plaatst, verander dan de paden in beide bestanden. `-Xmx1g` in
`ExecStart` is de meeste geheugen die Java mag gebruiken voor BuggyWuggy zelf.

## HTTPS met een reverse proxy {#https-with-a-reverse-proxy}

Laat BuggyWuggy draaien achter een reverse proxy die TLS afhandelt, en laat het alleen luisteren op localhost of
een intern netwerk. Er zijn voorbereide sjablonen, met instructies bovenaan:

- nginx: [docs/reverse-proxy/nginx.conf](../../reverse-proxy/nginx.conf)
- Apache httpd 2.4: [docs/reverse-proxy/apache.conf](../../reverse-proxy/apache.conf)

Vervang `bugs.example.org`, de certificaatpaden en de poort van BuggyWuggy (`8080`). Beide
sjablonen sturen HTTP om naar HTTPS (uitgezonderd voor Let's Encrypt's `/.well-known/acme-challenge/`),
geven de oorspronkelijke host en schema door in `X-Forwarded-*`-headers, toestaan uploads tot de standaard
`BUGGYWUGGY_MAX_UPLOAD_SIZE` van 200 MB (verander beide samen) en wachten maximaal 5 minuten op
grote bijlagen. Strict-Transport-Security is in de sjablonen maar uitgeschakeld: schakel het in
zodra HTTPS werkt.

Stel dan in `/etc/buggywuggy/buggywuggy.env`:

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Stel `SERVER_FORWARD_HEADERS_STRATEGY=framework` alleen in als BuggyWuggy **alleen** kan worden bereikt
via de proxy: het maakt BuggyWuggy vertrouwen op de `X-Forwarded-*`-headers, en `Forwarded`.

**De proxy moet deze headers zelf instellen.** BuggyWuggy haalt de clientadres op uit de
eerste waarde van `X-Forwarded-For`, en gebruikt het om mislukte inlogpogingen te beperken. Een proxy die alleen toevoegt aan
een header het adres dat de client heeft gestuurd (nginx `$proxy_add_x_forwarded_for`, standaard van Apache) laat een client
zijn eigen adres kiezen, en dus onbeperkt wachtwoorden proberen. Beide sjablonen vervangen daarom
`X-Forwarded-For` en verwijderen `Forwarded`, `X-Forwarded-Prefix` en `X-Forwarded-Ssl` die
door clients worden gestuurd. Als je je eigen proxyconfiguratie hebt geschreven, of de sjablonen van BuggyWuggy 2.0.14
of ouder hebt gebruikt, controleer dan of het hetzelfde doet.

BuggyWuggy moet worden geleverd op de hoofdlocatie van een hostnaam (`https://bugs.example.org/`). Het leveren
onder een subpad zoals `https://example.org/bugs/` wordt nog niet ondersteund.

## Uitvoeren op Kubernetes {#running-on-kubernetes}

BuggyWuggy draait in een container, net als elke Java-service. Op Kubernetes, en op andere platforms
waarbij de schijf van een container verloren gaat bij een herstart, let op waar zijn staat is:

| Wat | Waar op Kubernetes |
|---|---|
| De database | Een PostgreSQL buiten de pod (een beheerde database of een operator), zie [Vereisten](#requirements). |
| Instellingen | Omgevingsvariabelen van een ConfigMap; wachtwoorden van een Secret met [`_FILE`](#configuration). |
| [Sleutels voor geheimen](#keys-for-secrets) | Een Secret, gemaakt één keer met `secrets generate`. **Niet** aangemaakt door BuggyWuggy: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Bijlagen, geüploade back-ups om te herstellen | De data-directory, op een PersistentVolumeClaim. |
| Tijdelijke bestanden | `/tmp`, een `emptyDir`. |

Het opslagplaats heeft een voorbeeld: [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml)
(ConfigMap, PersistentVolumeClaim, Deployment, Service en Ingress), en
[`docs/kubernetes/Dockerfile`](../../kubernetes/Dockerfile) voor de afbeelding.

**1. De afbeelding.** Er is nog geen gepubliceerde afbeelding. Bouw er één vanuit een release: plaats
`buggywuggy.jar` naast de `Dockerfile` en voer uit

```sh
docker build -t registry.example.org/buggywuggy:3.2.3 .
docker push registry.example.org/buggywuggy:3.2.3
```

De afbeelding draait als een onbevoegde gebruiker (uid 10001) met de data-directory
`/var/lib/buggywuggy`, en schrijft geen configuratiesjabloon.

**2. De database.** Maak de database en de gebruiker aan zoals beschreven in
[Bereid de database voor](#preparing-the-database), inclusief de `pg_trgm` extensie, en plaats
het wachtwoord in een Secret:

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. De sleutels.** Genereer ze één keer, bewaar een kopie op een veilige plek, en plaats ze in een Secret:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Een bestaande installatie verplaatsen: gebruik `secrets export --out bw-secrets/` op de oude server
in plaats daarvan (zie [Sleutels voor geheimen](#keys-for-secrets)), en verplaats de data met een
[back-up en herstel via de webinterface](#from-the-web-interface).

**4. Toepassen** het voorbeeld na het wijzigen van de afbeelding, de hostnaam (`bugs.example.org`), de
adres van de database en de grootte van het volume:

```sh
kubectl apply -f buggywuggy.yaml
kubectl logs deployment/buggywuggy -f
```

De pod krijgt de sleutels en het wachtwoord van de database als bestanden (`BUGGYWUGGY_…_FILE`), dus ze zijn
niet in zijn omgeving. De startproef geeft de database migraties van een upgrade tot
tien minuten. De log toont het setup-token voor de [eerste keer instellen](#first-time-setup);
of stel `BUGGYWUGGY_SETUP_TOKEN` (vanuit een Secret) in voor een geautomatiseerde installatie.

**Achter de Ingress.** Het voorbeeld stelt `SERVER_FORWARD_HEADERS_STRATEGY=framework` en
`BUGGYWUGGY_SECURE_COOKIES=true` in; de Ingress beëindigt HTTPS. Doe dit alleen als BuggyWuggy
via de Ingress alleen bereikbaar is, en controleer dat de Ingress-controller `X-Forwarded-For` vervangt
in plaats van toevoegt aan wat de client heeft gestuurd (ingress-nginx doet dit tenzij
`use-forwarded-headers` is aan) ; zie [HTTPS met een reverse proxy](#https-with-a-reverse-proxy).
`proxy-body-size` laat grote back-ups door voor een herstel.

**Één replica.** Voer één pod uit, met de `Recreate` strategie: de volume is `ReadWriteOnce`, en
een herstel (zijn upload en zijn voortgang) wordt verwerkt door de pod die het heeft ontvangen. Sessies,
mails en geplande taken zijn in de database, dus een herstarte pod gaat verder waar de vorige
is gestopt.

**Upgraden** is het veranderen van het afbeeldingsteken. De nieuwe pod migreert de database bij het opstarten; maak eerst een
database back-up, zoals beschreven in [Upgraden](#upgrading).

**Back-ups.** Back-up de database met je PostgreSQL-tools en het volume met je
volume snapshots, of download een volledige back-up onder **Beheer → Back-up**. Bewaar de
Secret met de sleutels apart van deze.

## Beheer {#administration}

Gebruikers met de globale rechten *BuggyWuggy beheren* (standaard de groep
`administrators`) zien **Beheer** in de bovenbalk. Het heeft deze pagina's:

- **Gebruikers**: zoeken, aanmaken en bewerken van gebruikers. Op de pagina van een gebruiker kunt u de naam en
  e-mail wijzigen, het account deactiveren, een nieuw wachtwoord instellen en groepsleden wijzigen. Alleen
  systeembeheerders kunnen andere systeembeheerders aanmaken of beheren.
  - Nieuwe gebruikers worden toegevoegd aan de groep `users`.
  - Deactiverde gebruikers kunnen niet inloggen, maar hun naam blijft op hun issues en reacties staan.
    BuggyWuggy verwijdert geen gebruikers.
  - Het instellen van een wachtwoord of het deactiveren van een gebruiker logt die gebruiker ergens anders uit.
  - **Tweestapsverificatie resetten** laat de gebruiker een nieuwe tweede factor instellen bij de volgende inlog;
    zie [Tweestapsverificatie](#two-factor-login).
- **Groepen**: aanmaken, hernoemen en verwijderen van groepen en het beheren van hun leden. De ingebouwde groepen
  `administrators` en `users` kunnen niet worden hernoemd of verwijderd.
- **Globale rechten**: welke groepen BuggyWuggy kunnen beheren, projecten kunnen aanmaken en gebruikers kunnen
  bekijken.
- **Rechtenschema's** en **Projectrollen**: wat elke rol mag doen in de projecten; zie
  *Rechtenschema's* in de [Gebruikersgids](user-guide.md#permission-schemes).
- **Bord**: het standaardbord: de kolommen, banen en aantal dagen dat opgeloste issues blijven,
  voor elk project dat geen eigen kolommen heeft. Een nieuwe installatie heeft *Te doen*,
  *In behandeling* en *Klaar*, één per statuscategorie. Projectbeheerders kunnen hun
  project eigen kolommen geven; zie *Het bord* in de [Gebruikersgids](user-guide.md#the-board).
- **Tijdregistratie**: de **valuta** van budgetten, tarieven en kosten (een ISO 4217 code zoals
  `EUR`; alleen voor weergave, het wijzigen ervan verandert geen bedragen) en de **uren per dag**, hoeveel
  uren `1d` betekent wanneer mensen tijd invoeren (standaard 8; het beïnvloedt alleen hoe invoer wordt gelezen, ingeboekte
  tijd wordt opgeslagen in minuten). Budgetten en kostentarieven worden per project ingesteld door de budgetbeheerders; zie *Tijdregistratie* in de [Gebruikersgids](user-guide.md#time-tracking).
- **E-mail**: de status van de e-mailserver met **Testmail versturen** en de configuratiebestand in
  gebruik, de e-mail sjablonen, de talen waarin e-mails beschikbaar zijn, en e-mails die niet zijn
  verzonden. Een taal kan worden ingeschakeld of uitgeschakeld, als standaard ingesteld, toegevoegd en verwijderd; de
  standaardtaal kan niet worden uitgeschakeld of verwijderd. Mislukte e-mails kunnen opnieuw worden verzonden of verwijderd.
- **Importeren**: kopieer de issues van een ander issue tracker naar BuggyWuggy; zie
  [Importeren van andere trackers](#importing-from-other-trackers).
- **Webhooks**: post wat er gebeurt met issues naar een ander programma; zie [Webhooks](#webhooks).
- **Processjablonen**: de bibliotheek die beschikbaar is onder *Van sjabloon…* in elk project; zie
  [Processjablonen](#process-templates).
- **Back-up**: download een volledige back-up of herstel er een; zie
  [Vanaf de webinterface](#from-the-web-interface).
- **Donatie**: steun het project; zie [Donatie](#donation).

### Talen {#languages}

BuggyWuggy is beschikbaar in **Engels** en **Nederlands**: de webinterface, de berichten van de server,
de e-mail sjablonen en de proces sjablonen. De helpgidsen zijn geschreven in Engels; een
hoofdstuk dat is vertaald wordt weergegeven in de taal van de gebruiker, met een knop om
terug te gaan naar het Engelse
tekst, en een opmerking wanneer de vertaling ouder is dan het Engelse hoofdstuk (zie
*De helpgidsen* in [Vertalen van BuggyWuggy](../../translating.md)).

Elke gebruiker leest BuggyWuggy in één taal, gekozen in deze volgorde:

1. de taal in hun [profiel](user-guide.md#your-profile), wanneer die taal is ingeschakeld;
2. anders de eerste ingeschakelde taal van hun browser (`nl-BE` overeenkomt met `nl`);
3. anders de **standaardtaal** van de installatie.

Voor het inloggen, volgt de inlogpagina de browser en heeft een klein taalmenu; de
keuze wordt opgeslagen in die browser. E-mails hebben geen browser: ze zijn in de taal van het profiel, of
in de standaardtaal. Scripts met een [API-token](#automating-with-the-rest-api) krijgen
berichten in de taal van de gebruiker van het token.

Op **Beheer → E-mail → Talen** schakel je talen in en uit, kies je de
standaardtaal en voeg je nieuwe talen toe. De tabel toont per taal wat is vertaald: de web
interface, de serverberichten, en de e-mail sjablonen (ingebouwd, of geschreven door een
beheerder). Een taal kan ingeschakeld worden voordat de webinterface is vertaald naar die taal,
bijvoorbeeld om e-mail sjablonen in die taal te schrijven; de interface wordt dan weergegeven in Engels, met datums
en getallen in die taal. Namen die beheerders typen, zoals issue types, statuses,
prioriteiten en projectrollen, worden niet vertaald: ze worden weergegeven zoals ze zijn getypt.

Een nieuwe vertaling wordt toegevoegd als bestanden, zonder code te wijzigen; zie
[Vertalen van BuggyWuggy](../../translating.md).

### E-mail sjablonen {#mail-templates}

Elke e-mail die BuggyWuggy stuurt, heeft een sjabloon per taal, die beheerders kunnen aanpassen op
**Beheer → E-mail**: issue aangemaakt, bijgewerkt, toegewijst, status gewijzigd, reactie toegevoegd,
bijlage toegevoegd, issue verwijderd, de test-e-mail, en drie voor processen: *Je beurt*, *Proces
verhoogd* en *Proces voltooid* (met de trefwoorden `{{process.name}}`, `{{process.key}}`,
`{{process.url}}` en `{{process.reason}}`). BuggyWuggy heeft sjablonen in het Engels
en Nederlands. Gebruikers krijgen e-mails in de taal van hun profiel; wanneer die taal niet
is ingeschakeld, of geen sjabloon heeft, wordt de standaardtaal gebruikt.

Een sjabloon heeft een onderwerp en een lichaam in HTML. **Trefwoorden** tussen dubbele haakjes, zoals
`{{issue.key}}` of `{{recipient.name}}`, worden vervangen door informatie over het issue en de
ontvanger. Het vakje naast de editor toont de trefwoorden van het sjabloon met een
verklaring, in jouw eigen taal (kies het in jouw profiel); klik er op om het in te voegen.

- Waarden van trefwoorden worden ingevoegd als tekst: HTML in een issue samenvatting wordt getoond, nooit uitgevoerd.
- *Blokketrefwoorden*, zoals `{{changes}}` (een tabel van wat veranderd is) en `{{comments}}`, voegen
  gereedgemaakte HTML toe en kunnen alleen in het lichaam worden gebruikt.
- Onbekende trefwoorden en niet-afgesloten haakjes worden gemeld met hun regelnummer wanneer je opslaat.
- Scripts, formulieren, gebeurtenisafhandelaars en stijlbladen worden verwijderd uit de HTML; gebruik `style`
  attributen voor lay-out. De platte tekstdeel van de e-mail wordt automatisch gemaakt van de HTML.
- **Voorbeeld** toont de e-mail met voorbeeldgegevens, **Test naar mij versturen** stuurt het naar jouw eigen
  adres, en **Standaard terugzetten** brengt de ingebouwde sjabloon terug.

Meerdere wijzigingen door één persoon aan één issue binnen ongeveer een minuut worden als één e-mail gestuurd. Het
sjabloon wordt gekozen door de belangrijkste wijziging: een nieuw issue, dan een reactie, een status
wijziging, een toewijzing, en anders *issue bijgewerkt*.

### Processjablonen {#process-templates}

**Beheer → Processjablonen** beheert de bibliotheek die mensen met *Processcreator* zien onder **Processen → Uit sjabloon…** (zie *Export en import* in de
[Gebruikersgids](user-guide.md#export-and-import) voor het bestandsformaat).

- **Jablonen van BuggyWuggy** komen voor in het Engels en het Nederlands en worden gelezen uit het programma zelf, dus
  zijn ze direct beschikbaar na de eerste installatie en een nieuwe versie brengt nieuwe voorbeelden met zich mee.
  Gebruikers zien ze in de taal van hun profiel, anders in de standaardtaal, anders
  in het Engels. Ze kunnen niet worden gewijzigd of verwijderd: **Verbergen** stopt het aanbieden ervan (**Weer tonen** toont
  het weer), en **Kopiëren als eigen sjabloon** maakt een kopie die gewijzigd kan worden.
- **Eigen sjablonen** worden geschreven in één taal, gekozen bij het opslaan, en worden aangeboden aan iedereen.
  **Nieuw sjabloon** opent een YAML-editor; het bestand wordt gecontroleerd als een import en wordt geweigerd, met
  de regel van het eerste probleem, wanneer het niet geldig is. **Opslaan als sjabloon** in het **⋯** menu van
  een procesdefinitie slaat die definitie op, in jouw taal. Een eigen sjabloon kan gebruikers, groepen en testcases noemen; het gebruiken in een project lost ze op zoals bij een import.

Projectinstellingen (details, componenten, versies en mensen in rollen) staan op de **Projectinstellingen** pagina van elk project; zie de [Gebruikersgids](user-guide.md#project-settings). Archiveren,
verwijderen en wijzigen van de sleutel van een project kan alleen door BuggyWuggy beheerders.

Globale rechten worden opgeslagen in de inlogsessie. Wanneer een groep een globale rechten krijgt of verliest, of iemand bij of verlaat zo'n groep, worden de beïnvloede gebruikers uitgelogd en krijgen de nieuwe rechten wanneer ze opnieuw inloggen. Dit geldt ook voor jou wanneer je een groep wijzigt waarvan je lid bent. Om blokkades te voorkomen, kun je *BuggyWuggy beheren* niet ontnemen van een groep die je enige bron ervan is; systeembeheerders houden altijd alle rechten.

### Importeren van andere trackers {#importing-from-other-trackers}

**Beheer → Importeren** kopieert issues van een andere tracker naar een BuggyWuggy-project, met
hun reacties, bijlagen en geschiedenis. Bugzilla (5.0 en nieuer), Forgejo (het dekt ook Gitea
en codeberg.org), GitHub (github.com en GitHub Enterprise Server), GitLab (gitlab.com en
zelfbeheerd), Jira (Cloud, of Server / Data Center op jouw eigen adres), Redmine en Trac zijn
beschikbaar.

**Een import leest alleen.** Het verandert nooit iets in de bron: de importer kan alleen lezen (GET)-aanvragen verzenden, dus hij kan daar niets schrijven, sluiten, reageren of labelen. Een token met alleen-lezen-rechten is voldoende. De enige uitzondering is Trac, waarvan de XML-RPC-interface alleen POST-aanvragen accepteert, ook voor lezen: daar kan de importer alleen een vaste lijst van methodes aanroepen die lezen (zoals `ticket.get` en `ticket.changeLog`); elke andere methode wordt geweigerd voordat er iets
wordt verzonden.

#### Forgejo {#forgejo}

De import leest één Forgejo-repository via de REST API van Forgejo. Een wizard leidt je door vier stappen:

1. **Verbinding.** Voer het adres van de Forgejo-server in (bijvoorbeeld `https://codeberg.org`) en, indien gewenst, een toegangstoken, en klik op **Verbinding testen**.
   - Zonder token kunnen alleen openbare repositories gelezen worden.
   - Maak een token aan in Forgejo onder *Instellingen → Toepassingen*, met leesrechten voor
     repositories, issues en gebruikers.
   - Met het token van een Forgejo-beheerder ziet BuggyWuggy ook e-mailadressen, zodat meer
     mensen worden gekoppeld aan hun bestaande BuggyWuggy-account.
2. **Repository.** Zoek naar de repository of typ `owner/repository`, en kies het
   project waarnaar geïmporteerd moet worden: een nieuw project (sleutel en naam worden ingevuld op basis van de repository) of
   een bestaand project.
3. **Toewijzing.** BuggyWuggy telt de issues, reacties en mijlpalen, en lijst de labels en
   de personen op die issues hebben gemeld of eraan zijn toegewezen.
   - **Issue type** voor issues waarvan de labels er geen bepalen.
   - **Labels**: elk label wordt behouden als label (spaties worden strepen), bepaalt het issue type of
     de prioriteit, of wordt overgeslagen. Veelvoorkomende namen zoals `bug`, `kind/bug` of `priority/high`
     worden voorgesteld.
   - **Personen**: kies het BuggyWuggy-account voor elke persoon, of laat het op *Automatisch*:
     BuggyWuggy zoekt dan naar een account met hetzelfde e-mailadres, daarna met hetzelfde
     gebruikersnaam, en maakt anders een *tijdelijk account*: een inactief account zonder wachtwoord of
     e-mailadres, genaamd naar de Forgejo-gebruiker. Reactiegevers worden altijd automatisch gekoppeld.
4. **Start.** De import draait in de achtergrond; de pagina toont de voortgang en een log, en
   heeft een **Import afbreken**-knop. Er loopt maar één import tegelijk.

Wat wordt geïmporteerd:

| Forgejo | BuggyWuggy |
|---|---|
| Issue (geen pull requests) | Issue met een **nieuw nummer** in het project, in de volgorde van de Forgejo-nummers. Het origineel (bijvoorbeeld `forgejo/website#12`) met een link wordt weergegeven als *Geïmporteerd van* op de issue en in de geschiedenis. |
| Titel, beschrijving, deadline | Samenvatting, beschrijving, vervaldatum |
| Open / gesloten | Het eerste status van het project, of *Heropend* als het opnieuw is geopend; *Gesloten* met de standaardoplossing. |
| Auteur, toegewezene | Melder; de eerste toegewezene wordt de toegewezene, alle toegewezene worden volgers. |
| Labels | Labels, issue type of prioriteit, zoals gekozen in de wizard |
| Mijlpalen | Projectversies (gesloten mijlpalen als vrijgegeven), en de fixversie van hun issues |
| Reacties | Reacties met hun oorspronkelijke auteur en datum; reactiegevers worden volgers. |
| Bijlagen van issues en reacties | Bijlagen. Bestanden groter dan `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` worden niet gekopieerd; het tekst blijft een link naar het origineel. |
| Afhankelijkheden | *Blokkeert* links |
| Pull requests die naar de issue verwijzen | **Externe links** op de issue, naar de pull request op Forgejo |
| Tijdlijn (titel, labels, toegewezene, mijlpaal, deadline, sluiten, heropenen) | Geschiedenis, met de oorspronkelijke auteur en datum |
| `#12`, `owner/repo#12` en bijlage links in teksten | De sleutel van de geïmporteerde issue en een link naar de gekopieerde bijlage; andere verwijzingen worden links naar Forgejo. Codeblokken worden niet veranderd. |

Niet geïmporteerd: pull requests zelf, reacties, tijdsregistratie, projectborden, en
of een issue was vastgezet of vergrendeld. Forgejo toont verwijderde accounts als *Ghost*; ze worden één
tijdelijk account genaamd `Ghost`.

**Beperkingen op tarief.** Forgejo-servers kunnen het aantal aanvragen beperken (codeberg.org toestaat 2000 per
10 minuten). BuggyWuggy leest de beperking af uit de antwoorden van de server en wacht als het bijna
is bereikt. Een import maakt ongeveer drie aanvragen per issue, plus één per bijlage.

#### GitHub {#github}

De GitHub-import leest één opslagplaats via GitHub's REST API, met hetzelfde vierstaps-wizardproces
als Forgejo.

1. **Verbinding.** De adres is `https://github.com`, of het adres van je GitHub
   Enterprise Server (BuggyWuggy vindt zijn API onder `/api/v3`). **Een token is vereist**:
   zonder een token toestaat GitHub slechts 60 aanvragen per uur.
   - Maak een *fine-grained personal access token* aan onder *Settings → Developer settings →
     Personal access tokens*, voor de opslagplaats, met alleen-lezen toegang tot **Issues** en
     **Metadata**. Een *classic* token heeft het `repo` bereik voor privé-opslagplaatsen en geen bereik
     voor openbare.
   - Het token heeft nooit schrijftoegang nodig: de importer leest alleen.
2. **Opslagplaats**, 3. **Omzetting** en 4. **Starten** werken hetzelfde als bij Forgejo. GitHub's *issue types*
   (Bug, Feature, Task, …) worden weergegeven met labels als `type:Bug` enz., zodat je ze kunt toewijzen
   aan een BuggyWuggy issue type. Personen worden overeenstemmend met de openbare e-mailadres van hun GitHub
   profiel, daarna met gebruikersnaam; weergavenamen komen van hun profiel.

Wat er geïmporteerd wordt, en waar het verschilt van Forgejo:

| GitHub | BuggyWuggy |
|---|---|
| Gesloten als *completed* / *not planned* / *duplicate* | Oplossing: de standaard / *Won't Fix* / *Duplicate* (de standaard als die niet bestaan) |
| Issue type | Het issue type gekozen voor `type:Name` in de wizard |
| Sub-issues | Een sub-issue van een standaard issue wordt zijn **subtaak**; een sub-issue van een issue dat een epic geworden is krijgt het als bovenliggend issue. Dieper niveaus, en sub-issues in andere opslagplaatsen, worden *relates to* links. |
| *Blocked by* | *Blocks* links |
| Afbeeldingen en bestanden in teksten (`github.com/user-attachments/…`, `user-images.githubusercontent.com/…`) | Bijlagen, en de tekst links naar de kopie. GitHub heeft geen lijst van bijlagen; BuggyWuggy vindt ze in de teksten. |
| Volledige links naar issues van de opslagplaats | De sleutel van het geïmporteerde issue |
| Timeline (reacties, titel, labels, toegewezene, mijlpaal, sluiten, heropenen, verwijzingen van pull requests) | Reacties en geschiedenis met de oorspronkelijke auteur en datum |

GitHub stuurt bestanden van tijdelijke adressen elders heen (een redirect); BuggyWuggy downloadt ze
**zonder** het token, dat alleen naar de API gaat. Bestanden van privé-opslagplaatsen kunnen daarom
vaak niet gekopieerd worden; de tekst behoudt de link naar het origineel en de log heeft een waarschuwing.

**Aanvraaglimieten.** Met een token toestaat GitHub 5000 aanvragen per uur. Een import maakt ongeveer twee
aanvragen per issue (meer voor issues met sub-issues, afhankelijkheden of meer dan 100 timeline
items), één per bijlage en één per persoon. Wanneer de limiet is bereikt, wacht de import
tot GitHub het reset, maximaal een uur; de statusregel toont tot wanneer.

#### GitLab {#gitlab}

De GitLab import leest één project via GitLab's REST API (v4), met hetzelfde vierstaps
wizard.

1. **Verbinding.** De adres is `https://gitlab.com`, of het adres van je eigen GitLab
   (inclusief zijn pad, bijvoorbeeld `https://example.org/gitlab`; BuggyWuggy vindt de API onder
   `/api/v4`). Een token is optioneel voor openbare projecten op een GitLab van jezelf, maar
   gitlab.com en de meeste andere grote openbare servers (zoals gitlab.gnome.org) tonen labels,
   reacties en geschiedenis alleen aan ingelogde gebruikers: daar is elke gratis accounttoken voldoende.
   *Test verbinding* zonder token controleert dit al.
   - Maak een persoonlijk, project of groep toegangstoken aan met de **`read_api`** scope onder
     *Instellingen → Toegangstokens*. Het heeft nooit meer nodig: de importer leest alleen.
   - Met de token van een GitLab beheerder, of voor mensen die hun e-mailadres
     openbaar hebben gemaakt, kan BuggyWuggy mensen koppelen aan bestaande accounts via e-mailadres.
2. **Repository.** Projecten kunnen in subgroepen zijn: zoek, of typ het volledige pad zoals
   `group/subgroup/project`.
3. **Omzetting** en 4. **Starten** werken hetzelfde als voor Forgejo. GitLab's issue types anders dan *issue*
   (*incident*, *testcase*, *taak*) worden gelijst als `type:Incident` enzovoorts; ze worden overgeslagen tenzij
   je ze toewijst aan een issue type.

Wat er geïmporteerd wordt, waar het verschilt van Forgejo:

| GitLab | BuggyWuggy |
|---|---|
| Notes | Reacties. **Interne notes worden niet geïmporteerd**: BuggyWuggy heeft geen interne reacties, dus ze zouden zichtbaar worden voor iedereen die het project kan bekijken. |
| Systeemnotities en resource events (labels, mijlpaal, sluiten, heropenen, titel, toegewezene, vervaldatum) | Geschiedenis met de oorspronkelijke auteur en datum. Titel, toegewezene en vervaldatum veranderingen worden gelezen uit GitLab's (Engelse) systeemnotities. |
| Vertrouwelijke issues | Issues met de label `confidential`. BuggyWuggy heeft geen vertrouwelijke issues: beperk wie het project kan bekijken als nodig. |
| Koppelingen: *is geblokkeerd door* / *gerelateerd aan* | *Blokkeert* / *Gerelateerd* links |
| Merge requests gerelateerd aan de issue | **Externe links** naar de merge request |
| Uploads in teksten (`/uploads/…`) | Bijlagen, en de tekst links naar de kopie. BuggyWuggy gebruikt de uploads API (GitLab 17.4 en later) en anders het project webadres. |
| `#12`, `group/project#12`, links naar `…/-/issues/12` | De sleutel van het geïmporteerde issue; andere verwijzingen worden links naar GitLab. `!12` (merge requests) blijft hetzelfde. |

Niet geïmporteerd: epics, iteraties, gewicht, tijdsregistratie, award emoji en de taakhiërarchie
(kindertaken worden geïmporteerd als afzonderlijke issues, zonder een bovenliggend issue).

**Beperkingen.** gitlab.com toestaat ongeveer 2000 API-aanvragen per minuut met een token. Een import maakt
ongeveer zeven aanvragen per issue, plus één per bijlage en één per persoon.

#### Jira {#jira}

De Jira-import leest één Jira-project via REST API v2, wat zowel Jira Cloud als Jira Server /
Data Center beiden hebben, met hetzelfde vierstaps-wizard.

1. **Verbinding.** Het adres van jouw Jira: `https://your-site.atlassian.net` voor Jira Cloud,
   of dat van jouw eigen server, inclusief de pad (bijvoorbeeld `https://example.org/jira`). Een link naar een
   pagina van Jira (`…/browse/ABC-1`) werkt ook.
   - **Jira Cloud:** jouw e-mailadres en een **API-token** (*Account instellingen → Beveiliging →
     Aanmaken en beheren van API-tokens*). Kies een token zonder schrijfrechten als dat mogelijk is.
   - **Jira Server / Data Center:** een **persoonlijk toegangstoken** (*Profiel → Persoonlijke toegangstokens*,
     Jira 8.14 en later) met het gebruikersnaamveld leeg gelaten, of jouw gebruikersnaam en
     wachtwoord.
   - Een openbare Jira kan worden gelezen zonder in te loggen.
   Het account hoeft alleen maar het project te kunnen bekijken; de importer verandert nooit iets in Jira.
2. **Project.** Zoek op een deel van de naam, of typ de projectcode (`ABC`). Voor een nieuw
   BuggyWuggy-project worden de Jira-code en naam voorgesteld.
3. **Toewijzing.** Naast de labels van Jira, lijst de wizard de **issue types** van Jira als `type:Bug`,
   de **prioriteiten** als `priority/Major` en de **componenten** als `component/Backend`. De
   suggesties koppelen issue types en prioriteiten met dezelfde (of een gemeenschappelijke) naam, `type:Epic`
   aan het epic-type en componenten aan componenten van het project; verander wat je wilt.
4. **Start** werkt hetzelfde als voor Forgejo.

Wat wordt geïmporteerd:

| Jira | BuggyWuggy |
|---|---|
| Samenvatting, omschrijving, melder, toegewezene, vervaldatum, aangemaakt, bijgewerkt, opgelost | Dezelfde velden. Teksten worden omgezet van Jira's wiki-markup naar Markdown. |
| Status | Open of gesloten (statuscategorie *Done*); de oplossing stelt *Fixed*/*Done*, *Won't Fix* of *Duplicate* in. Andere statussen, zoals *In Progress*, worden open. |
| Issue type, prioriteit, componenten, labels | Zoals in de wizard is gekoppeld |
| Fixversies | Versies van het project; een issue krijgt zijn **eerste** fixversie. Versies behouden hun release datum en released status. |
| Reacties | Reacties. **Reacties beperkt tot een rol of groep, en interne reacties van Jira Service Management, worden niet geïmporteerd**: ze zouden zichtbaar worden voor iedereen die het project kan bekijken. |
| Changelog (samenvatting, labels, type, prioriteit, componenten, toegewezene, fixversie, vervaldatum, status, oplossing) | Geschiedenis met de originele auteur en datum |
| Sub-taken, en de issues in een epic | Sub-taken, en issues in het epic (wanneer `type:Epic` is gekoppeld aan het epic-type) |
| Issue links | Links van het linktype met hetzelfde naam (*Blocks*, *Duplicate*, *Cloners*, *Relates*), andere linktypes als *Relates*. Links naar issues die niet zijn geïmporteerd worden overgeslagen. |
| Web links (remote links) | **Externe links**; links naar pull- of merge-aanvragen worden gemarkeerd als zodanig |
| Bijlagen | Bijlagen; `!image.png!` en `[^file.pdf]` in teksten wijzen naar de kopie. |
| Issues met een beveiligingsniveau | Issues met het label `restricted`. BuggyWuggy heeft geen issuebeveiliging: beperk wie het project kan bekijken als dat nodig is. |
| `ABC-12` en links naar `…/browse/ABC-12` | De sleutel van het geïmporteerde issue. Sleutels van issues die niet zijn geïmporteerd wijzen naar Jira wanneer ze van hetzelfde project zijn, en blijven anders hetzelfde. |
| `[~user]` vermeldingen | `@Display Name` |

Niet geïmporteerd: sprints, story punten en andere aangepaste velden, werklogboeken en tijdsregistratie,
stemmen, volgers en beïnvloede versies.

**Beperkingen op tarief.** Jira Cloud beperkt het aantal aanvragen per minuut en vraagt clients om te wachten wanneer ze te veel aanvragen doen; de import wacht dan zo lang als Jira zegt. Jira Server en Data Center beperken alleen aanvragen wanneer een beheerder dat heeft ingeschakeld. Een import maakt ongeveer drie aanvragen per issue
(de changelog van het issue, reacties en web links), plus één per bijlage.

#### Redmine {#redmine}

De Redmine-import leest één Redmine-project (zonder subprojecten) via de REST API van Redmine, met hetzelfde vierstaps-wizardproces.

1. **Verbinding.** Het adres van je Redmine, inclusief zijn pad (bijvoorbeeld
   `https://example.org/redmine`); een link naar een pagina van Redmine (`…/projects/web/issues`) werkt ook.
   - Je **API-sleutel** (*Mijn account → API-toegangssleutel*), met het gebruikersnaamveld leeg gelaten.
   - Of je gebruikersnaam en wachtwoord.
   - Openbare projecten kunnen worden gelezen zonder in te loggen.
   Om in te loggen, moet een beheerder van Redmine **REST web service inschakelen**
   (*Beheer → Instellingen → API*).
   Het account hoeft alleen de projectissues te kunnen bekijken; de importeerder verandert niets in
   Redmine. Met een beheerderssleutel ziet de import ook inlognaam en e-mailadressen, wat
   helpt bij het koppelen van personen aan bestaande accounts; zonder deze sleutel zijn personen alleen bekend door hun naam.
2. **Project.** Zoek op een deel van de naam, of typ de projectidentificatie (`web`). Voor een nieuw
   BuggyWuggy-project wordt de naam voorgesteld, en een sleutel gemaakt op basis daarvan.
3. **Toewijzing.** Redmine heeft geen labels: de wizard toont zijn **trackers** als `type:Bug`, zijn
   **prioriteiten** als `priority/High` en zijn **categorieën** als `component/Backend`, met
   suggesties zoals bij Jira.
4. **Start** werkt zoals bij Forgejo.

Wat wordt geïmporteerd:

| Redmine | BuggyWuggy |
|---|---|
| Onderwerp, beschrijving, auteur, toegewezene, vervaldatum, aangemaakt, bijgewerkt, gesloten | Dezelfde velden. Textile wordt omgezet naar Markdown (zie hieronder). |
| Status | Open of gesloten (statussen gemarkeerd als *Issue closed*); *Rejected* en dergelijke stellen *Won't Fix*, een issue die een ander issue dubbeleert *Duplicate*. |
| Tracker, prioriteit, categorie | Zoals in de wizard toegewezen |
| Doelversie | De versie; versies behouden hun vervaldatum, en *gesloten* versies worden vrijgegeven. Versies die gedeeld worden door andere projecten worden opgenomen. |
| Notities | Reacties. **Privénotities worden niet geïmporteerd**: ze zouden zichtbaar worden voor iedereen die het project kan bekijken. |
| Journal (onderwerp, tracker, prioriteit, categorie, toegewezene, doelversie, vervaldatum, status) | Geschiedenis met de originele auteur en datum |
| Subtasks | Subtaken, één niveau diep (dieper niveau als *Relates*-links) |
| Relaties | *Blocks* en *precedes* worden afhankelijkheden; *is duplicate of* een *Duplicate*-link, *copied to* een *Cloners*-link, *related to* een *Relates*-link. Relaties naar issues die niet zijn geïmporteerd worden overgeslagen; issues van andere projecten worden gevonden als dat project eerder is geïmporteerd. |
| Bestanden | Bijlagen; `!image.png!`, `attachment:file.pdf` en Markdown-links naar een bestandsnaam verwijzen naar de kopie. |
| Privéissues | Issues met het label `restricted`. BuggyWuggy heeft geen privéissues: beperk wie kan navigeren in het project als nodig. |
| `#12` en links naar `…/issues/12` | De sleutel van het geïmporteerde issue; nummers van issues die niet zijn geïmporteerd verwijzen naar Redmine. |
| `[[Wiki page]]` | Een link naar de pagina in Redmine's wiki |

**Tekstformattering.** Redmine formateert teksten met Textile of Markdown, zoals de beheerder heeft gekozen,
en de API zegt niet welke. De import gokt het op basis van de beschrijvingen van het project
(`h2.`, `"text":url` en `<pre>` betekenen Textile; `[text](url)` en codevelden betekenen Markdown).
Textile wordt omgezet naar Markdown; Markdown blijft behouden.

Niet geïmporteerd: aangepaste velden, startdatum, % afgerond, geschatte en bestede tijd, volgers, de
geschiedenis van de beschrijving, en de wiki, forums, nieuws, documenten en opslagplaats van het project.

**Beperkingen op snelheid.** Redmine heeft er geen van eigen. Een import maakt één aanvraag per issue (met zijn
journal), één per persoon en één per bijlage, plus een pagina van 100 issues tegelijk.

#### Trac {#trac}

De Trac import leest de tickets van één Trac-omgeving via de XML-RPC interface van de
**TracXMLRPC plugin** (`/rpc`, en `/login/rpc` bij het inloggen), met hetzelfde vierstapswizard.
Trac zelf heeft geen andere interface die de originele teksten en de volledige wijzigingsgeschiedenis geeft.

1. **Verbinding.** De adres van de omgeving (bijvoorbeeld `https://trac.example.org/project`); een
   link naar een ticket werkt ook. Voer je Trac **gebruikersnaam en wachtwoord** in, of laat beide leeg
   om anoniem te lezen. De gebruiker (of *anoniem*) moet de rechten **XML_RPC** en
   **TICKET_VIEW** (*Beheer → Rechten*). Inloggen gebruikt basisauthenticatie op `/login`; een
   Trac die alleen digest authenticatie of een inlogformulier aanbiedt kan nog niet op deze manier gelezen worden.
2. **Project.** Een omgeving is één project: het wordt gelijst met de laatste onderdeel van zijn adres
   als naam.
3. **Toewijzing.** De wizard lijst Trac's **ticket types** als `type:defect`, **prioriteiten** als
   `priority/major`, **componenten** als `component/core` en **ernst** als
   `severity/blocker`; **trefwoorden** zijn labels. `defect` wordt voorgesteld als *Bug*, `enhancement`
   als *Feature*.
4. **Start** werkt zoals voor Forgejo.

Wat geïmporteerd wordt:

| Trac | BuggyWuggy |
|---|---|
| Samenvatting, omschrijving, melder, eigenaar, aangemaakt, gewijzigd | Dezelfde velden. Teksten worden omgezet van WikiFormatting naar Markdown. |
| Status | Open, of gesloten (status *gesloten*); de oplossing stelt *Vastgesteld*, *Niet oplossen* (*wontfix*, *ongeldig*, *werktvoor mij*) of *Duplicaat*. |
| Type, prioriteit, component, ernst, trefwoorden | Zoals in de wizard toegewezen |
| Milestone | De versie; milestones behouden hun vervaldatum, en afgeronde worden vrijgegeven. |
| Reacties | Reacties |
| Wijzigingslog (samenvatting, type, prioriteit, component, ernst, trefwoorden, eigenaar, milestone, status) | Geschiedenis met de originele auteur en datum |
| Bijlagen | Bijlagen; `[[Image(file.png)]]` en `attachment:file.txt` wijzen naar de kopie. |
| `#12`, `ticket:12` en links naar `…/ticket/12` | De sleutel van het geïmporteerde ticket |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Links naar de pagina in Trac |
| *blocked by* (MasterTickets plugin) | Afhankelijkheden |
| *parents* (Subtickets plugin) | Sub-taken, één niveau diep |
| *sensitive* (SensitiveTickets plugin) | Issues met het label `restricted` |

Personen worden in Trac alleen gekend via gebruikersnaam (of via naam en e-mailadres, voor tickets van personen
die niet waren ingelogd); de import kan hun namen of e-mailadressen niet lezen. Match ze met
bestaande accounts in de wizard waar nodig.

Niet geïmporteerd: CC, versie, andere aangepaste velden, tijdsregistratie, wijzigingen van reacties, de
geschiedenis van de omschrijving, en de wiki en repository browser.

**Beperkingen op snelheid.** Trac heeft er geen. Een import maakt drie aanvragen per ticket (het ticket, zijn
bijlagen en zijn wijzigingslog), plus één per bijlage.

#### Bugzilla {#bugzilla}

De Bugzilla import leest de bugs van één Bugzilla **product** via Bugzilla's REST API
(Bugzilla 5.0 en nieuwer), met hetzelfde vierstapswizard.

1. **Verbinding.** Het adres van je Bugzilla, inclusief zijn pad (bijvoorbeeld
   `https://bugzilla.example.org`); een link naar een bug (`…/show_bug.cgi?id=12`) werkt ook. De API is
   te vinden onder `/rest` of, waar de webserver dat niet herschrijft, `/rest.cgi`.
   - Je **API-sleutel** (*Instellingen → API-sleutels*), met het loginveld leeg gelaten.
   - Of je login en wachtwoord.
   - Openbare producten kunnen worden gelezen zonder in te loggen.
   Bugzilla neemt deze op in de headers van zijn eigen (`X-BUGZILLA-API-KEY`, of `X-BUGZILLA-LOGIN` en
   `X-BUGZILLA-PASSWORD`), die BuggyWuggy alleen naar Bugzilla zelf stuurt. Het account hoeft
   alleen de bugs van het product te kunnen zien; de importer verandert nooit iets in Bugzilla.
2. **Project.** Zoek naar een deel van de productnaam. Voor een nieuw BuggyWuggy project wordt de naam
   voorgesteld, en een sleutel gemaakt daaruit.
3. **Toewijzing.** De wizard lijst de bug **type** als `type:defect` (voor Bugzilla 5.2, die geen types heeft: `type:enhancement` voor bugs met ernst *verbetering*), de **prioriteit** als
   `priority/P1`, de **ernst** als `severity/critical` en de **component** als
   `component/Backend`; **trefwoorden** zijn labels. `defect` wordt voorgesteld als *Bug*, `enhancement` als
   *Feature*, P1 tot P5 als *Highest* tot *Lowest*.
4. **Start** werkt hetzelfde als voor Forgejo.

Wat wordt geïmporteerd:

| Bugzilla | BuggyWuggy |
|---|---|
| Samenvatting, melder, toegewezene, vervaldatum, aangemaakt, gewijzigd | De zelfde velden |
| Commentaar 0 | De omschrijving |
| Status, oplossing | Open of gesloten (de statussen die Bugzilla als open of niet open markeert); *WONTFIX*, *INVALID*, *WORKSFORME* en dergelijke stellen *Won't Fix*, een duplicaat *Duplicate*. De tijd waarop het gesloten is komt uit de activiteit. |
| Type, prioriteit, ernst, component, trefwoorden | Zoals in de wizard is toegewezen |
| Doelstelling milestone | De versie; inactieve milestones zijn vrijgegeven |
| Andere commentaren | Commentaren. **Privé commentaren worden niet geïmporteerd**: ze zouden zichtbaar worden voor iedereen die het project kan bekijken. |
| Activiteit (samenvatting, type, prioriteit, ernst, component, trefwoorden, toegewezene, doelstelling milestone, vervaldatum, status) | Geschiedenis met de originele auteur en datum |
| Afhankelijk van / blokkeert | Afhankelijkheden. Bugs van andere producten worden gevonden wanneer dat product eerder is geïmporteerd. |
| Duplicaat van | Een *Duplicate* koppeling |
| Zie ook (bugs van dezelfde Bugzilla) | Een *Relates* koppeling |
| Bijlagen | Bijlagen, behalve verouderde en privé bijlagen; "bijlage 12" in een tekst verwijst naar de kopie |
| Bugs in groepen | Issues met de label `restricted`. BuggyWuggy heeft geen privé issues: beperk wie kan navigeren in het project als nodig. |
| `bug 12` en koppelingen naar `…/show_bug.cgi?id=12` | De sleutel van het geïmporteerde issue |

**Tekst.** Bugzilla commentaren zijn platte tekst (Bugzilla 5.2 kan ook Markdown gebruiken, wat behouden blijft).
De import ontvlucht wat Markdown zou lezen als opmaak, dus `*`, `_`, `#` en `<b>` blijven als
ze zijn getypt; geciteerde regels (`> …`) blijven als citaten, en ingesprongen regels (stacktraces) worden getoond als
code.

**Personen.** Bugzilla kent mensen via login, meestal hun e-mailadres. Het deel voor de @
wordt de login van een tijdelijke gebruiker, het adres zijn e-mailadres, dus de wizard koppelt personen
aan bestaande accounts via e-mailadres.

Niet geïmporteerd: CC, URL, whiteboard, versie, platform, OS, vlaggen, stemmen, tijdsregistratie, aangepaste
velden en commentaartags.

**Beperkingen op snelheid.** Bugzilla heeft er geen van eigen. Een import maakt drie aanvragen per bug (zijn
commentaar, activiteit en bijlagen), één per persoon en één per bijlage, plus een pagina van 100
bugs tegelijk.

#### Vooruitgang, statusregel en log {#progress-status-line-and-log}

Tijdens een import tonen **alle beheerpagina's een statusregel** met de vooruitgang en
wat er gebeurt, bijvoorbeeld *Issue 12 van 140: #456*, of *Wachten op de rate limit van api.github.com
tot 14:05*. De eigen pagina van de import bevat de tellers, een **Import afbreken** knop en de log.

De log kan worden gedownload als een tekstbestand met **Log downloaden** op de importpagina
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Elke logregel wordt ook geschreven naar de
toepassingslog, onder de logger `org.buggywuggy.import`, dus met systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Niemand krijgt e-mail over geïmporteerde issues. Datums zijn de originele; de historie-tekst
*Geïmporteerd van* heeft de datum en auteur van de import.

**Opnieuw uitvoeren.** **Opnieuw uitvoeren** op een importpagina herhaalt het met dezelfde instellingen. Issues
die eerder zijn geïmporteerd worden niet opnieuw geïmporteerd (ook niet als ze in de bron zijn gewijzigd); alleen
hun nieuwe reacties worden toegevoegd, en nieuwe issues worden geïmporteerd. Als sommige issues zijn mislukt, eindigt de import als *Mislukt* met een waarschuwing per issue; opnieuw uitvoeren importeert alleen die. Issues van een
verwijderd project worden als niet geïmporteerd beschouwd.

**Het toegangstoken wordt nooit opgeslagen**: niet in de database en niet in de log. BuggyWuggy houdt het in het geheugen voor 24 uur, dus **Opnieuw uitvoeren** werkt zonder het te hoeven typen; na een opnieuw opstarten wordt het opnieuw gevraagd.

### Voorbeeldprojecten {#example-projects}

De instellingenpagina voegt drie voorbeeldprojecten toe, tenzij je **Voorbeeldprojecten toevoegen** uitschakelt:
*Voorbeeldproject* (`EX`), *Voorbeeld met tests* (`TEST`) en *Voorbeeld met processen* (`PROC`).
Ze vertellen één verhaal over de afgelopen twee weken: een klant mailt dat de contactformulierbevestiging niet aankomt, een test herhaalt het en blokkeert een release, en een proces onboarding een nieuwe medewerker. De teksten zijn in de taal van de instellingenpagina (Engels, Nederlands,
Duits, Frans, Spaans, Italiaans, Portugees of Oekraïens; andere talen krijgen Engels).

De voorbeeldpersonen (`ex.robin`, `ex.tess`, … en de klant Sam Peters) kunnen niet inloggen: ze
hebben geen wachtwoord. Geen e-mail of webhook is verzonden voor iets in de voorbeelden.

Bij **Beheer → Importeren → Voorbeeldprojecten** verwijder je ze: de drie projecten met
alle hun issues, en de voorbeeldpersonen (een persoon die nog ergens anders wordt gebruikt wordt in plaats daarvan gedeactiveerd).
Je kunt ze weer toevoegen daar, zolang geen ander project de sleutels `EX`, `TEST`
of `PROC` gebruikt.

### Donatie {#donation}

BuggyWuggy is gratis software, maar het ontwikkelen en ondersteunen ervan kost tijd. Organisaties kunnen
het ondersteunen met een optionele jaarlijkse bijdrage: een donatie, gefactureerd per jaar, die een
*donatiecode* bevat die geldig is voor dat jaar. Onder het aanmeldveld ziet **Support BuggyWuggy's continued
development** of deze installatie het project ondersteunt:

- *Nog niet ondersteunend — Word een BuggyWuggy supporter!* wanneer nog nooit een donatiecode is ingevoerd;
- *Actieve supporter — Dankjewel voor het ondersteunen van BuggyWuggy!* terwijl een donatiecode geldig is;
- *Ondersteuning verlopen — Vernieuw je jaarlijkse bijdrage om het ontwikkelen van BuggyWuggy verder te ondersteunen.*
  wanneer alle donatiecodes verlopen zijn.

*Klik hier voor meer informatie* legt uit waarom donaties belangrijk zijn: gratis software gaat over
vrijheid, niet over prijs; echte mensen werken aan BuggyWuggy; en donaties houden het project gaande en betalen
voor nieuwe functies. De link *Offerte aanvragen* leidt, na inloggen als beheerder,
naar **Beheer → Donatie** (de beheerpagina's tonen dezelfde aanvraag terwijl er geen geldige donatiecode is):

- **Offerte aanvragen**: kies het land (typ om te zoeken) en het aantal gebruikers (standaard het aantal actieve accounts). De voorgestelde bijdrage is 7 € per gebruiker per maand in Nederland, en elders in verhouding tot de prijs van een Big Mac daar (The Economist's Big Mac index, ingebouwd in BuggyWuggy, laatste onderzoek): 7 € × Big Mac in het land / Big Mac in Nederland, in de lokale valuta. Eurolanden zonder eigen prijs gebruiken die van de eurozone; landen zonder enige prijs betalen 7 €. De pagina toont het jaarlijkse totaal in de lokale valuta. Vul de bedrijfsnaam, contactnaam, e-mailadres en telefoonnummer in (het begint met de landcode van het gekozen land) en kies **Offerteaanvraag per e-mail versturen**.
  BuggyWuggy stuurt de aanvraag, met een unieke *uitdaging*, naar sales@buggywuggy.org via zijn
  eigen e-mailserver. Wanneer e-mail nog niet is geconfigureerd, wacht de aanvraag tot het is geconfigureerd, en de pagina
  biedt het tekstbestand aan om zelf te verzenden.
- **Donatiecode invullen**: de code die je met de factuur ontvangt beantwoordt de uitdaging van je aanvraag. Zodra deze is ingevoerd, toont de aanmeldpagina deze installatie als actieve
  supporter tot de code verloopt, meestal na een jaar. Een maand voor dat moment stuurt BuggyWuggy
  sales@buggywuggy.org één keer, om een vernieuwing te bespreken. BuggyWuggy bewaart de code: het bewijst
  in feedbackmails dat ze komen van een ondersteunende installatie. Een code die is ingevoerd voor
  BuggyWuggy had de feedbackformulier niet bewaard; **vul dezelfde code opnieuw in** om
  **Help → Feedback versturen** te laten werken.

Zolang een donatiecode geldig is, kan elke gebruiker feedback versturen naar feedback@buggywuggy.org met
**Help → Feedback versturen** (zie de gebruikershandleiding). De e-mail gaat via BuggyWuggys eigen e-mail
server, met Reply-To ingesteld op het e-mailadres van de gebruiker. Het bevat de naam van de gebruiker, gebruikersnaam
en e-mailadres, het bedrijf van de donatie, het adres en de versie van deze installatie,
en de uitdaging en donatiecode, in de tekst en in de headers `X-BuggyWuggy-Donor-Challenge`
en `X-BuggyWuggy-Donor-Code`. Header `X-BuggyWuggy-Feedback` is `compliment`, `bug` of
`feature`. Het gedeelde account van een demo installatie kan geen feedback versturen.

De aanvraage-mail bevat de details die je hebt ingevuld, de prijs, en het adres van deze
installatie (`buggywuggy.base-url`).

De uitleg op de aanmeldpagina bevat de xkcd strip 2347 "Dependency" van Randall Munroe,
licentie CC BY-NC 2.5 en wordt getoond met die toewijzing. Het is niet onderdeel van BuggyWuggy:
na de eerste start, downloadt BuggyWuggy het een keer van imgs.xkcd.com naar
`<data directory>/cache/xkcd/` en serveert het zelf, zodat bezoekers nooit contact maken met xkcd.com. Wanneer
de download mislukt (geen internettoegang), probeert het opnieuw elke dag en toont de aanmeldpagina alleen
de toewijzing intussen. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` schakelt de download uit.

### Automatiseren met de REST API {#automating-with-the-rest-api}

Alles in de webinterface kan ook via de REST API, bijvoorbeeld vanuit
scripts. De interactieve API-documentatie is te vinden op `https://<your-server>/api/docs`; wanneer je
ingelogd bent in dezelfde browser, werkt **Try it out** met je sessie. De beheeroperaties
zijn onder `/api/v1/admin/` (gebruikers, groepen, globale rechten); projectconfiguratie is onder
`/api/v1/projects/{key}/` (componenten, versies, rollen).

Scripts en andere programma's loggen in met een **persoonlijk API-token**. Elke gebruiker maakt er eigen
onder **Profiel → API-tokens** (zie de gebruikersgids); een token werkt met de rechten van die gebruiker,
dus voor een programma geef je het een eigen gebruiker met alleen de lidmaatschappen die het nodig heeft. Stuur het mee met
elke aanvraag:

```
curl -H "Authorization: Bearer bw_..." https://<your-server>/api/v1/myself
```

- Een token heeft geen CSRF-token en geen sessie, en geen tweestapsverificatie: de gebruiker maakte het na een
  volledige inlogging. Het kan **alleen lezen** zijn en kan een **laatste dag** hebben.
- BuggyWuggy bewaart alleen een SHA-256-hash van een token, en toont het token slechts één keer, wanneer het gemaakt wordt.
- Een token werkt niet meer wanneer het verwijderd is, na zijn laatste dag, en terwijl zijn gebruiker niet
  actief is. Tokens worden gemaakt en verwijderd alleen na een inlogging in de browser, nooit met een token.
- Beheerders zien de tokens van een gebruiker op de gebruikerspagina onder **Beheer → Gebruikers**,
  met het tijdstip waarop elk voor het laatst gebruikt is, en kunnen ze verwijderen.
- Een verkeerd token geeft 401, een alleen-lezen token die iets probeert te veranderen geeft 403.

### Webhooks {#webhooks}

Bij **Beheer → Webhooks** kunnen beheerders webhooks maken: BuggyWuggy stuurt wat er met issues gebeurt als JSON naar een ander programma, bijvoorbeeld om een ander systeem up to date te houden of om een programma te laten reageren op nieuwe issues. Een webhook heeft een URL (http of https), de gebeurtenissen die het wil (`issue.created`, `issue.changed`, `issue.commented`, `issue.deleted`), en alle projecten of alleen sommige.

- **De post.** `POST` met een JSON-lichaam (`"format": "buggywuggy-webhook/1"`): de gebeurtenis, wanneer, wie het deed (`actor`), de issue zoals deze er na de wijziging uitziet (sleutel, URL, samenvatting, omschrijving, type, status, prioriteit, project, melder, toegewezene, `assigneeGroup` (`{id, name}` of null), datums, `restricted`), en voor `issue.changed` de gewijzigde velden (`changes`, zoals in de geschiedenis), voor `issue.commented` de reactie (met `external` voor reacties die per e-mail zijn verstuurd aan een externe ontvanger, en `timeSpentMinutes`, null wanneer de reactie geen tijd heeft). Een wijziging van de tijd van een reactie is een `issue.changed` met het veld `time_spent`. Uurtarieven en kosten worden nooit verstuurd. Voor een **afgeschermd issue** bevat het issue alleen `id`, `key`, `url`, `status`, `project`, `restricted` en zijn datums, `changes` alleen de namen van de gewijzigde velden, en `comment` alleen zijn `id`. **Test versturen** stuurt de gebeurtenis `ping`.
- **Koppen.** `X-BuggyWuggy-Event`, `X-BuggyWuggy-Delivery` (hetzelfde voor elke poging van een post: gebruik het om herhalingen te overslaan) en `X-BuggyWuggy-Signature: sha256=<hex>`, de HMAC-SHA256 van het lichaam met het geheim van de webhook. Het geheim wordt maar één keer getoond, wanneer de webhook wordt gemaakt of met **Nieuw geheim**; het wordt versleuteld opgeslagen met `data-dir/secrets/webhook.key` (bewaar dat bestand met de back-ups van de data-map).
- **Levering.** Gebeurtenissen worden in dezelfde transactie in de wachtrij gezet als de wijziging, dus niets wordt verloren bij een opstart. De posts van een webhook volgen elkaar op, in de juiste volgorde. Een post zonder een 2xx-antwoord binnen 10 seconden wordt na 1, 2, 4, … minuten opnieuw geprobeerd (maximaal een uur tussen pogingen), 10 keer, en daarna wordt het als mislukt geteld; de volgende poging gaat verder. Een mislukte post kan opnieuw worden geprobeerd vanaf de pagina van de webhook, die de laatste 50 posts met hun antwoord toont. Omleidingen worden niet gevolgd. Verzonden en mislukte posts worden na 30 dagen verwijderd.
- **Wie.** Alleen beheerders kunnen webhooks beheren, omdat een webhook de inhoud van issues naar elke adres kan sturen en servers in je eigen netwerk kan bereiken.

Instellingen (configuratiebestand of omgevingsvariabelen):

| Instelling | Standaard | |
|---|---|---|
| `buggywuggy.webhooks.timeout` | `10s` | hoe lang moet er gewacht worden op een verbinding en een antwoord |
| `buggywuggy.webhooks.max-attempts` | `10` | pogingen voordat een post als mislukt wordt beschouwd |
| `buggywuggy.webhooks.poll-interval` | `5s` | hoe vaak wachtrijposts worden bekeken |

### Standaardgroepen, rollen en rechten {#default-groups-roles-and-permissions}

| Groep | Globale rechten |
|---|---|
| `administrators` | Beheer BuggyWuggy, projecten aanmaken |
| `users` | Gebruikers bekijken (nodig om gebruikers in zoekfilters te selecteren) |

Elk nieuw project krijgt zeven **projectrollen**. Standaard is de groep `users` in de rol
*Gebruikers* en de groep `administrators` in de rol *Beheerders*:

| Projectrol | Wat leden ervan kunnen doen |
|---|---|
| Gebruikers | Het project bekijken, issues aanmaken, reageren, hun eigen reacties bewerken en verwijderen |
| Ontwikkelaars | Alles wat Gebruikers kunnen doen, plus issues bewerken, toewijzen en overgangen maken, issues toegewezen krijgen, issues koppelen en volgers beheren |
| Beheerders | Alles, inclusief issues verwijderen, reacties van anderen bewerken en verwijderen, het project configureren, het budget en de uurtarieven beheren (*Budgetbeheerder*), beperkte issues bekijken en beperken (*Beperkte issues bekijken*), testcases beheren (*Testauteur*) en procesdefinities beheren (*Procesauteur*) |
| Budgetbeheerders | Het project bekijken, issues toegewezen krijgen en overgangen maken (voor processtappen); *Budgetbeheerder* |
| Testers | Het project bekijken, issues aanmaken, reageren, hun eigen reacties bewerken, bestanden bijvoegen, issues toegewezen krijgen en overgangen maken; *Testauteur* |
| Auditors | Het project bekijken; *Beperkte issues bekijken* |
| Proceseigenaren | Het project bekijken, issues aanmaken, reageren, hun eigen reacties bewerken, issues toegewezen krijgen en overgangen maken; *Procesauteur* |

De laatste vier rollen beginnen leeg in elk project: projectbeheerders voegen mensen toe aan hen
onder *Projectinstellingen → Personen en rollen → Meer rollen*. BuggyWuggy-beheerders veranderen wat
rollen mogen doen onder **Beheer → Rechtenschema's**, en voegen, hernoemen en verwijderen rollen
onder **Beheer → Projectrollen** (zie de Gebruikersgids, *Rechtenschema's*). Een
rechtenschema behoort tot projecten, niet tot mensen: het schema zegt welke rol welke
recht heeft, en elk project zegt wie welke rol heeft. Projecten
kunnen verschillende schema's gebruiken: kopieer een schema, verander de kopie, en kies het in de instellingen van de
projecten die het nodig hebben. Een schema houdt altijd een houder van *Project beheren*.

Het projectrecht *Budgetbeheerder* (`MANAGE_BUDGET`) bepaalt wie het budget,
de kostentarieven en *Vereiste tijd* van een project ziet en instelt. Het is geen onderdeel van globaal beheer:
een BuggyWuggy-beheerder die niet in zo'n rol van het project zit, ziet geen kosten. Om
iemand alleen dit recht te geven, voeg hem toe aan de rol *Budgetbeheerders* van het project.

Het projectrecht *Beperkte issues bekijken* (`VIEW_RESTRICTED_ISSUES`) laat iemand elke
beperkte issue van het project zien en beperken; zie de Gebruikersgids, *Beperkte issues*.
Net als *Budgetbeheerder*, is het geen onderdeel van globaal beheer; geef het door iemand toe te voegen aan
de rol *Auditors* (of *Beheerders*) van het project.

Het projectrecht *Testauteur* (`MANAGE_TESTS`) laat iemand testcases van het project aanmaken, wijzigen, archiveren en
verwijderen; zie de Gebruikersgids, *Tests*. Een test uitvoeren vereist alleen het recht om issues aan te maken. Het wordt ook gegeven via de rol *Beheerders*.

Het projectrecht *Procesauteur* (`MANAGE_PROCESSES`) laat iemand procesdefinities van het project aanmaken, wijzigen,
archiveren en verwijderen; zie de Gebruikersgids, *Processen*.
Een proces starten vereist alleen het recht om issues aan te maken. Het wordt gegeven via de rol
*Beheerders*. Op **Beheer → Oplossingen** kies je welke oplossingen als afgerond worden beschouwd
voor een processtap (standaard *Afgerond* en *Vastgesteld*); elke andere oplossing weigert de stap.
Te laat stappen worden elke minuut gecontroleerd (instelling `buggywuggy.processes.deadline-interval`); met
meerdere BuggyWuggy-instanties op één database, wordt elke stap één keer verhoogd.

Let op dat gewone gebruikers elke project kunnen zien, maar niet kunnen werken aan issues totdat je
hen (of een groep) toevoegt aan de rol *Ontwikkelaars* van een project. Om een project te verbergen van iedereen
behalve de leden, verwijder de groep `users` uit de rol *Gebruikers* van het project.

Wijzigingen aan projectrollen zijn direct van kracht; gebruikers hoeven niet opnieuw in te loggen.

## Back-up en herstel {#backup-and-restore}

BuggyWuggy bewaart zijn gegevens op twee plaatsen, en een volledige back-up bevat beide:

- de **PostgreSQL-database**: alles behalve de inhoud van bijlagen;
- de **data-map** (`BUGGYWUGGY_DATA_DIR`): de bijlagen, en de
  [sleutels voor geheimen](#keys-for-secrets) in `secrets/` (tenzij je ze geeft als variabelen). De
  `cache`-map hoeft niet gedeback-upped te worden: BuggyWuggy downloadt de inhoud opnieuw wanneer deze
  ontbreekt.

De sleutels beschermen de geheimen in de database: bewaar back-ups van de `secrets`-map (of van
de variabelen of Secret die de sleutels bevatten) apart van de database-back-ups waar je dat kan,
en alleen leesbaar voor root.

### Database {#database}

Back-up met `pg_dump`. Het genereert een consistente snapshot terwijl BuggyWuggy draait:

```sh
pg_dump --format=custom --file=buggywuggy-$(date +%F).dump \
        --host=localhost --username=buggywuggy buggywuggy
```

Herstel in een lege database, met BuggyWuggy gestopt:

```sh
sudo systemctl stop buggywuggy
sudo -u postgres psql -c "drop database buggywuggy"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
pg_restore --dbname=buggywuggy --host=localhost --username=buggywuggy --no-owner \
           buggywuggy-2026-11-11.dump
sudo systemctl start buggywuggy
```

### Bijlagenbestanden {#attachment-files}

Bestanden worden opgeslagen onder `<data directory>/attachments/` met gegenereerde namen; de database
weet welk bestand bij welke bijlage hoort. Bestanden worden alleen ooit toegevoegd of verwijderd, nooit
veranderd, dus een gewone kopie is veilig terwijl BuggyWuggy draait. Back-up de database **eerst** en de
bestanden daarna; dan heeft elk bijlagebestand in de back-up van de database zijn bestand:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Herstel de bestanden naar de data-map voor het starten van BuggyWuggy, eigendom van de
`buggywuggy` gebruiker. Bestanden die in de kopie zijn maar niet meer in de database zijn geen schade. 

Test je herstelprocedures regelmatig.

### Vanaf de webinterface {#from-the-web-interface}

**Beheer → Backup** maakt en herstelt een volledige backup zonder shell-toegang: om BuggyWuggy naar een andere server te verplaatsen, om een testkopie van productie te maken of om terug te gaan na een fout. Voor geplande back-ups, gebruik dan `pg_dump` en een kopie van de data-directory zoals hierboven beschreven.

**Backup van de gegevens** downloadt `buggywuggy-<host>-<date>.zip` terwijl BuggyWuggy doorgaat met het draaien. Het bevat:

- `database/<table>.copy`: elke tabel, gelezen in één consistente snapshot, in het `COPY` formaat van PostgreSQL; BuggyWuggy heeft geen `pg_dump` nodig voor dit bestand. Inlogsessies worden uitgesloten.
- `attachments/`: elke bijlage van die snapshot.
- `manifest.json`, geschreven als laatste: de versie van BuggyWuggy en van de database, of het een demo-installatie is, wie de backup heeft gemaakt en wanneer, een SHA-256 checksum van elk ander bestand, en een SHA-256 hash van elk [sleutel voor geheimen](#keys-for-secrets) (niet de sleutels zelf). Een download die onderbroken is, heeft geen manifest en kan niet worden hersteld.

Onder de knop, *Sleutels voor geheimen* lijst de drie sleutels (tweestapsverificatie, webhooks, AI-server) en waar elk vandaan komt: *Omgevingsvariabele*, *Bestand (…_FILE)* of *Geheimenmap*, met de variabele of het bestand. De sleutels zelf worden nooit getoond en zijn niet in de backup: bewaar ze apart.

Het zip-bestand bevat elke wachtwoordhash, e-mailadres en afgeschermd issue: bewaar het net zo veilig als de server.

**Gegevens terugzetten** vraagt om zo'n zip en controleert alles ervan voor het eerste veranderingen toepast: het formaat, elke checksum, dat de backup niet van een nieuwere BuggyWuggy is (een backup van een oudere versie wordt bijgewerkt via de normale migraties), dat een demo-backup naar een demo-installatie gaat en een normale naar een normale installatie, en dat er genoeg schijfruimte is. De pagina zegt dan wat de backup bevat en wat er met tweestapsverificatie en webhooks gebeurt:

- **Dezelfde sleutels** (altijd wanneer je herstelt op de server die de backup heeft gemaakt): iedereen behoudt hun tweestapsverificatie, webhooks behouden hun geheimen, en de AI-server behoudt zijn API-sleutel. Alles is zoals het was op het moment van de backup.
- **Andere sleutels** (een andere server): tweestapsverificatie wordt gereset (gebruikers stellen het opnieuw in bij hun volgende inlogging), webhooks worden uitgeschakeld zonder geheim, en de API-sleutel van de AI-server wordt verwijderd (voer het opnieuw in onder **Beheer → AI-server**; back-ups van BuggyWuggy 3.2.3 en ouder registreren deze sleutel niet, en dan blijft de API-sleutel behouden). Om dit te voorkomen, geef de nieuwe server de sleutels van de oude server al voor het herstellen, met BuggyWuggy gestopt: kopieer de `secrets` directory, of gebruik `secrets export` (zie [Sleutels voor geheimen](#keys-for-secrets)).

Na een herstel blijft BuggyWuggy zijn eigen sleutels controleren bij het opstarten, niet die van de backup.

Om te bevestigen, typ `RESTORE` en je wachtwoord (en de code van je tweede factor als je die hebt; beheerders die inloggen met single sign-on moeten maximaal 15 minuten geleden zijn ingelogd). Tijdens het herstellen toont elke pagina zijn voortgang en antwoordt de API 503; achtergrondtaken pauzeren. BuggyWuggy laadt eerst de backup in een aparte schema `bw_restore`, upgrade het daar, ontgrendelt de bijlagen naast de huidige, en vervangt dan alle gegevens in één transactie. Als iets misgaat, blijven de gegevens zoals ze waren. Mails, meldingen en webhook-aanroepen die nog steeds in de backup lagen, worden niet verzonden. Daarna wordt iedereen uitgelogd, en logt iedereen in met de accounts van de backup.

Vereisten:

- de databasegebruiker mag een schema in de database aanmaken (hij is de eigenaar, zoals in [Database voorbereiden](#preparing-the-database)); de controle zegt dit wanneer het niet mag;
- vrije schijfruimte in de data-directory voor het geüploade zip-bestand en de bijlagen, die naast de huidige worden ontgrendeld;
- een reverse proxy die het uploaden van het zip-bestand toestaat: de templates in
  [docs/reverse-proxy](../../reverse-proxy/) toestaan elke grootte en een uur voor `/api/v1/admin/restore`
  alleen. Werk je eigen proxyconfiguratie op dezelfde manier bij.

Alleen beheerders (*BuggyWuggy beheren*) kunnen een backup maken of herstellen. De laatste herstel wordt op de pagina getoond en geschreven naar de serverlog.

## Upgrading {#upgrading}

1. Maak een back-up (zie hierboven).
2. Bouw of download de nieuwe `buggywuggy.jar`.
3. Stop BuggyWuggy, vervang de jar en start het opnieuw.

Een nieuwe versie kan nieuwe instellingen bevatten. Je configuratiebestand wordt nooit aangepast; om alle instellingen van de nieuwe versie te zien, druk de sjabloon af met
`java -jar buggywuggy.jar config-template` en vergelijk deze.

Databaseveranderingen worden automatisch toegepast bij het opstarten en worden vastgelegd in de tabel
`flyway_schema_history`. Downgrade niet naar een oudere jar na een upgrade die de database heeft gewijzigd; herstel de back-up in plaats daarvan.

### Van 1.x naar 2.0 {#from-1x-to-20}

Release 2.0 voegt tijdregistratie, toegewezen groepen, afgeschermd issues, tests en processen toe (zie de
[release notes](../../release-notes-2.0.md)). De upgrade is hetzelfde als elke andere: maak een back-up,
vervang de jar, start het. Een 1.x database krijgt eerst de migraties van zijn eigen 1.x versie, en
dan die van 2.0 (V100 tot V109), welke:

- geven de rol *Beheerders* de nieuwe projectrechten *Budgetbeheerder*, *Beperkte issues bekijken*, *Testcreator* en *Procescreator*, in elk rechtenschema;
- voegen de lege rollen *Budgetbeheerders*, *Testers*, *Auditors* en *Proceseigenaren* met hun rechten toe in elk schema (een rol met zo'n naam die al bestaat, blijft behouden); in het standaard rechtenschema *Budgetbeheerders*, *Testers* en *Proceseigenaren* kunnen ook issues worden toegewezen en overgangen worden uitgevoerd, zodat ze de processtappen die aan hun rol zijn toegewezen kunnen uitvoeren;
- voegen de issue types *Test* en *Proces* toe na *Feature*;
- markeren de oplossingen *Fixed* en *Done* als *telt als afgerond* (zie **Beheer → Oplossingen**);
- laten elke bestaande issue ongewijzigd: niet afgeschermd, niet in een groepswachtrij, zonder tijd.

Er is niets anders nodig: er zijn geen vereiste nieuwe instellingen, en de webinterface en mailtemplates van 2.0 komen met de jar. Aangepaste mailtemplates blijven behouden; de drie nieuwe voor processen beginnen met het tekstbestand van de jar. Ga terug naar 1.x alleen door de back-up te herstellen.

### Automatische implementatie op een testserver {#automatic-deployment-to-a-test-server}

De CI-werkstroom (`.forgejo/workflows/ci.yml`) kan elke succesvolle build van `main` installeren op
een testserver: na de taak `build`, voert de taak `deploy-test` het jar-bestand over SSH over en voert
[`deploy/buggywuggy-deploy`](../../../deploy/buggywuggy-deploy) uit op de server met sudo. Dat script:

1. maakt een back-up van de database met `pg_dump` in `/var/backups/buggywuggy/` (alleen leesbaar
   voor root; de laatste 10 worden bewaard). Als de back-up mislukt, stopt het: niets wordt geïnstalleerd en de
   huidige versie blijft draaien;
2. installeert het jar als `/opt/buggywuggy/buggywuggy.jar`, en houdt de oude versie aan als
   `buggywuggy.jar.previous`;
3. herstart het service en wacht tot drie minuten tot `/actuator/health` rapporteert `UP`.
   Als dat niet gebeurt, wordt de vorige jar teruggezet, wordt het service opnieuw gestart, wordt de back-up van stap 1
   genoemd en faalt de taak.

De gegevens op de testserver worden behouden: een nieuwe versie toepassen alleen de database migraties, zoals
bij elke [upgrade](#upgrading). Die migraties worden niet ongedaan gemaakt als de vorige jar teruggezet wordt.
Als de vorige versie niet meer kan starten na een mislukte implementatie, herstel dan de back-up die de taaklog noemt (zie [Database](#database), met de dump van
`/var/backups/buggywuggy/`).

**De testserver.** Installeer BuggyWuggy zoals hierboven beschreven (Java 25, PostgreSQL,
[systemd service](#running-as-a-service-systemd), optioneel een
[reverse proxy](#https-with-a-reverse-proxy)), `curl` en `pg_dump` (pakket
`postgresql-client`, ten minste de versie van de database server; het komt met de
`postgresql` pakket). Vervolgens maak een gebruiker aan voor de implementaties die alleen als root het implementatiescript mag uitvoeren:

```sh
sudo useradd --create-home --shell /bin/bash deploy
sudo install -m 755 -o root -g root deploy/buggywuggy-deploy /usr/local/sbin/buggywuggy-deploy
echo 'deploy ALL=(root) NOPASSWD: /usr/local/sbin/buggywuggy-deploy' \
  | sudo install -m 440 -o root -g root /dev/stdin /etc/sudoers.d/buggywuggy-deploy
sudo visudo -cf /etc/sudoers.d/buggywuggy-deploy
```

Het script leest de poort en de database-instellingen (`BUGGYWUGGY_PORT`, `BUGGYWUGGY_DB_URL`,
`BUGGYWUGGY_DB_USER`, `BUGGYWUGGY_DB_PASSWORD`) van `/etc/buggywuggy/buggywuggy.env`; het leest
dat bestand, maar voert het niet uit. De service, paden en het aantal back-ups dat behouden moet worden staan
aan het begin van het script.

**Een SSH-sleutel voor de werkstroom.** Maak een sleutelpaar zonder wachtwoord, alleen voor dit doel, en geef het toe aan de gebruiker `deploy` op de testserver:

```sh
ssh-keygen -t ed25519 -N '' -C 'buggywuggy ci deploy' -f deploy_key
sudo install -d -m 700 -o deploy -g deploy ~deploy/.ssh
sudo install -m 600 -o deploy -g deploy deploy_key.pub ~deploy/.ssh/authorized_keys
ssh-keyscan TEST-SERVER > known_hosts    # check the fingerprint with ssh-keygen -lf known_hosts
```

**Forgejo.** In de repository-instellingen, onder *Actions*:

| Type | Naam | Waarde |
|---|---|---|
| Variabele | `DEPLOY_HOST` | De hostnaam van de testserver. Zonder deze variabele wordt de taak `deploy-test` overgeslagen. |
| Variabele | `DEPLOY_USER` | Optioneel; standaard `deploy`. |
| Geheim | `DEPLOY_SSH_KEY` | De inhoud van `deploy_key` (het privédeel van de sleutel). |
| Geheim | `DEPLOY_KNOWN_HOSTS` | De inhoud van `known_hosts`: de taak verbindt alleen met een server met deze hostkey. |

Vervolgens moet de lokale `deploy_key` worden verwijderd. De Forgejo-runner moet in staat zijn om de testserver te bereiken
op poort 22. De taak wordt alleen uitgevoerd bij pushes naar `main`; pull-requests en andere branches worden gebouwd en getest, maar niet geïmplementeerd.

## Monitoring {#monitoring}

| URL | Doel |
|---|---|
| `/actuator/health` | Geeft `{"status":"UP"}` terug wanneer de toepassing en haar database gezond zijn. Gebruik het voor load balancers en monitoring. |
| `/actuator/info` | Basisinformatie over de toepassing. |
| `/api/docs` | Interactieve API-documentatie. |
| `/api/openapi` | De OpenAPI-beschrijving van de REST API, voor het genereren van API-clients. |

De toepassing logt naar standaarduitvoer. Met systemd kun je het bekijken met `journalctl -u buggywuggy`.

## Probleemoplossing {#troubleshooting}

**De toepassing start niet: "Connection refused" of "password authentication failed".**
Controleer `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` en `BUGGYWUGGY_DB_PASSWORD`, en controleer of
PostgreSQL verbindingen accepteert vanaf deze host (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Schakel de extensie één keer in als supergebruiker (zie [Preparing the database](#preparing-the-database))
en start opnieuw.

**"BuggyWuggy start niet: een sleutel voor geheimen in de database ontbreekt of is verkeerd".**
Een sleutel die geheimen in de database versleutelde, is verdwenen, of een andere sleutel is gegeven (bijvoorbeeld
na een verplaatsing naar nieuwe hardware of naar Kubernetes, of een verloren gegevensmap). Geef de oorspronkelijke sleutel
terug; het bericht noemt de variabele en het bestand waarin het gezocht heeft. Laat BuggyWuggy geen
nieuwe aanmaken: zie [Keys for secrets](#keys-for-secrets), ook voor wat je moet doen als de sleutel echt
verloren is.

**"Er is geen sleutel … BUGGYWUGGY_SECRETS_GENERATE is false".**
Een nieuwe installatie zonder sleutels: genereer ze met `java -jar buggywuggy.jar secrets generate`
en geef ze zoals beschreven in [Keys for secrets](#keys-for-secrets).

**Er komen geen e-mails aan.**
Open **Beheer → E-mail**. Als het zegt dat het verzenden van e-mails niet is ingesteld, stel
`buggywuggy.mail.host` in en herstart. Anders gebruik **Testmail versturen**: een foutbericht van de
e-mailserver wordt direct weergegeven. E-mails die meerdere keren zijn mislukt, worden met hun fout vermeld
en kunnen opnieuw worden verzonden. Controleer ook of gebruikers een e-mailadres hebben, of ze de meldingen
uit hun profiel hebben uitgeschakeld, en onthoud dat e-mails worden gecombineerd en na een minuut stilte worden verzonden.

**De log zegt "a template could not be written".**
BuggyWuggy vond geen configuratiebestand en kan er geen aanmaken op de locatie in het bericht.
Dit is onschadelijk: het start met de ingebouwde standaardwaarden en de omgevingsvariabelen. Maak
het bestand zelf aan met `java -jar buggywuggy.jar config-template`, zie
[Configuration file](#configuration-file).

**Mijn wijzigingen in het configuratiebestand hebben geen effect.**
Controleer op **Beheer → E-mail** welk configuratiebestand wordt gebruikt, dat je de `#`
voor de instelling hebt verwijderd *en* voor de sleutels erboven, dat de inspringing onveranderd is,
en dat je BuggyWuggy hebt herstart. Controleer ook of de instelling niet ook is ingesteld als een omgevingsvariabele
(voor systemd in `/etc/buggywuggy/buggywuggy.env`).

**Een import mislukt met "The server refused the access token" of "may not read".**
De token is verkeerd, verlopen of mist leesrechten voor opslagplaatsen of issues. Maak een nieuwe aan in
Forgejo onder *Instellingen → Toepassingen*, op GitHub onder *Instellingen → Developer settings*, of in
GitLab onder *Voorkeuren → Access tokens* (scope `read_api`). Voor Jira Cloud, voer het
e-mailadres van het account in dat het API-token bezit; voor een Jira persoonlijk toegangstoken, laat het gebruikersnaam leeg. Redmine negeert API-sleutels, en gebruikersnaam en wachtwoord, totdat een beheerder *Enable REST web service* inschakelt (*Beheer → Instellingen → API*). Trac antwoordt "No XML-RPC
interface" wanneer het TracXMLRPC plugin ontbreekt of uitgeschakeld is, en "may not read" wanneer de
gebruiker de XML_RPC rechten mist. Voor een
privé-opslagplaats moet de
token gebruiker in staat zijn om de opslagplaats te zien; voor een GitHub organisatie die dat vereist, moet de
token ook goedgekeurd zijn (of geautoriseerd met SSO) door de organisatie.

**Een import lijkt vast te zitten.**
Kijk naar de statusregel: het wacht waarschijnlijk op de rate limit van de bron, en zegt tot wanneer.
Imports van GitHub wachten maximaal een uur per keer. De log op de importpagina, of
`journalctl -u buggywuggy`, laat zien wat het laatst heeft gedaan.

**Bijlagen van een GitHub import zijn niet gekopieerd.**
GitHub geeft alleen de bestanden van privé-opslagplaatsen door aan een ingelogde browser. De teksten behouden
de links naar de originele bestanden; de log vermeldt elk bestand dat niet is gekopieerd.

**Een import is "Interrupted".**
BuggyWuggy is gestopt terwijl de import liep. Gebruik **Opnieuw uitvoeren**: wat al is geïmporteerd, wordt
overgeslagen.

**Ik heb de setup token verloren.**
Herstart BuggyWuggy. Zolang er geen beheerder is aangemaakt, wordt bij elke start een nieuwe token geschreven naar de
log. Alternatief stel `BUGGYWUGGY_SETUP_TOKEN` in.

**Inloggen werkt, maar elke wijziging mislukt met "403 Forbidden".**
De browser moet de `XSRF-TOKEN` cookie terugsturen als header. Dit mislukt wanneer een proxy cookies of headers verwijdert,
of wanneer BuggyWuggy via verschillende hostnamen wordt bereikt. Zorg ervoor dat gebruikers altijd één URL gebruiken,
en dat de proxy cookies onveranderd doorgeeft.

**Gebruikers worden direct uitgelogd achter HTTPS, of kunnen niet inloggen over plain HTTP.**
`BUGGYWUGGY_SECURE_COOKIES=true` werkt alleen over HTTPS. Gebruik `false` voor testinstallaties over plain-HTTP.

**"Te veel mislukte inlogpogingen".**
Wacht 15 minuten, of laat een beheerder het wachtwoord resetten.
