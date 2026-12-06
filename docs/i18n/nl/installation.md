<!-- source: installation.md 52a4bc3a9d4e690f4e0615386253c05054c60816 machine -->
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
   - [Opslag van bijlagen](#attachment-storage)
     - [Bijlagen handmatig verplaatsen](#moving-attachments-by-hand)
   - [E-mail](#e-mail)
   - [Issues vanuit e-mail](#issues-from-e-mail)
   - [Tweestapsverificatie](#two-factor-login)
   - [Sleutels voor geheimen](#keys-for-secrets)
   - [Single sign-on](#single-sign-on)
6. [BuggyWuggy draaien](#running-buggywuggy)
7. [Eerste keer instellen](#first-time-setup)
8. [Als service draaien (systemd)](#running-as-a-service-systemd)
9. [HTTPS met een reverse proxy](#https-with-a-reverse-proxy)
10. [In een container draaien](#running-in-a-container)
    - [Op Kubernetes draaien](#running-on-kubernetes)
11. [Beheer](#administration)
    - [Opslag](#storage)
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
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` | Wachtwoord van de database. **Stel dit altijd in productie in.** |
| `BUGGYWUGGY_PORT` | `8080` | HTTP-poort waarop de applicatie luistert. |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | Hoe lang een inactieve login geldig blijft, bijvoorbeeld `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Stel dit in op `true` wanneer gebruikers BuggyWuggy bereiken via HTTPS (aangeraden). Dan wordt het sessie-cookie alleen over HTTPS verzonden. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(willekeurig, geschreven naar de log)* | Vaste token voor de eerste keer instellen. Handig voor automatische installaties. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relatief ten opzichte van de werkmap) | Map voor bijlagenbestanden (tenzij ze worden [opgeslagen in S3](#attachment-storage)), geüploade back-ups en, tenzij anders aangegeven, de [sleutels voor geheimen](#keys-for-secrets). Deze wordt aangemaakt als nodig en moet schrijfbaar zijn voor BuggyWuggy. Gebruik een absolute pad in productie, bijvoorbeeld `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | Waar bijlagenbestanden worden opgeslagen: `file` (in de datamap) of `s3` (in S3-compatibele objectopslag); zie [Bijlagenopslag](#attachment-storage). |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | Grootste bestand dat kan worden bijgevoegd, bijvoorbeeld `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Grootste totale grootte van de bestanden in één upload. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Waar gebruikers de broncode kunnen krijgen, weergegeven onder Help → Over. De AGPL vereist het bieden van de broncode van de versie die je draait: stel het in op je eigen opslagplaats als je BuggyWuggy hebt aangepast. |
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | Het aantal issues dat een lijst met issues als PDF of ODT kan bevatten; zie [Rapporten](#reports). |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | Het aantal tijdsregistraties dat een tijdsrapport kan bevatten. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Bij single sign-on: wie mag inloggen met een wachtwoord (`all`, `system-admins`, `none`); zie [Single sign-on](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: elke gebruiker logt in met een code van een authenticatorapp naast het wachtwoord; zie [Tweestapsverificatie](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | De naam die authenticatorapps tonen met de code, bijvoorbeeld `BuggyWuggy ACME` wanneer gebruikers meerdere installaties hebben. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY`, `BUGGYWUGGY_STORAGE_KEY` | *(de bestanden in `<data directory>/secrets/`)* | De sleutels voor geheimen in de database, in Base64; zie [Sleutels voor geheimen](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Maak een ontbrekende sleutel voor geheimen aan wanneer dat niets kost (een nieuwe installatie). Stel dit in op `false` waar de schijf niet wordt behouden, bijvoorbeeld op [Kubernetes](#running-on-kubernetes); BuggyWuggy start dan niet zonder de sleutels. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Schrijf een [sjabloon voor het configuratiebestand](#configuration-file) bij de eerste start als er geen is. Stel dit in op `false` in containers. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Download de xkcd-comic van de donatie-tekst op de inlogpagina één keer van imgs.xkcd.com (zie [Donatie](#donation)). `false`: BuggyWuggy contacteert nooit xkcd.com, en de inlogpagina toont alleen de toewijzing van de comic. |
| `BUGGYWUGGY_DONATION_SITE` | `https://donate.buggywuggy.org` | De donatiepagina: de `/start` stuurt de browser door naar Open Collective, en `/codes/<reference>` bevat de ondertekende donatiecodes (zie [Donatie](#donation)). |
| `BUGGYWUGGY_DONATION_CODE_FETCH` | `true` | Haal de donatiecode op van een donatie die een beheerder heeft gestart van de donatiepagina zelf. `false`: BuggyWuggy contacteert nooit de donatiepagina; voer de code handmatig in. |
| `BUGGYWUGGY_SUPPORT_ADDRESS` | `sales@coderial.com` | Waar **Help → Support en training** e-mails voor betaalde diensten en training (Coderial BV) worden verzonden. |

**Waarden uit bestanden (`_FILE`).** Elke `BUGGYWUGGY_…` variabele kan ook worden gegeven als hetzelfde
naam met `_FILE`: het pad naar een bestand dat de waarde bevat, zoals een gemount Kubernetes of
Docker geheim. Bijvoorbeeld `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Één regel
break aan het einde van het bestand wordt genegeerd. Dit houdt wachtwoorden buiten de omgeving van de
proces en buiten `docker inspect`. Wanneer zowel `BUGGYWUGGY_X` en `BUGGYWUGGY_X_FILE` zijn ingesteld,
wordt `BUGGYWUGGY_X` gebruikt en de log waarschuwt; een `_FILE` dat niet gelezen kan worden stopt BuggyWuggy bij
start-up. (Spring Boot's eigen `spring.config.import=configtree:/run/secrets/` werkt ook.)

Omdat BuggyWuggy een Spring Boot applicatie is, kan elke standaard Spring Boot instelling ook worden
gegeven als een omgevingsvariabele. Een die handig is achter een reverse proxy:

| Variabele | Aanbevolen waarde | Beschrijving |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Vertrouw op de `X-Forwarded-*` headers van je reverse proxy, zodat de applicatie weet van het oorspronkelijke schema (HTTPS) en host. Stel dit alleen in als BuggyWuggy **alleen** bereikt kan worden via de proxy. |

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

### Opslag van bijlagen {#attachment-storage}

Standaard worden bijgevoegde bestanden opgeslagen in de data-map, onder `attachments/`. Ze kunnen
ook opgeslagen worden in een bucket van een S3-compatibele objectopslag: AWS S3, of een ander
dienst met de S3 API, zelfgehost of niet (de tests draaien tegen
[Garage](https://garagehq.deuxfleurs.fr)). Gebruik objectopslag wanneer de server geen
eigen persistente schijf heeft (een containerplatform), of om grote bijlagen van de
schijf van de server te houden. De database blijft in PostgreSQL, op welke manier ook.

| Instelling | Omgevingsvariabele | Standaard | Beschrijving |
|---|---|---|---|
| `buggywuggy.attachment-storage.type` | `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | `file`: in `<data directory>/attachments/`. `s3`: in de bucket hieronder. |
| `buggywuggy.attachment-storage.s3.bucket` | `BUGGYWUGGY_S3_BUCKET` | *(geen)* | De bucket. Ze moet bestaan; BuggyWuggy maakt haar niet aan. |
| `buggywuggy.attachment-storage.s3.prefix` | `BUGGYWUGGY_S3_PREFIX` | `attachments/` | Voeg toe aan het begin van elke objectnaam, zodat de bucket ook andere dingen kan bevatten. Mag leeg zijn. |
| `buggywuggy.attachment-storage.s3.endpoint` | `BUGGYWUGGY_S3_ENDPOINT` | *(AWS S3)* | Het adres van een S3-compatibele service, bijvoorbeeld `https://s3.example.org`. |
| `buggywuggy.attachment-storage.s3.region` | `BUGGYWUGGY_S3_REGION` | *(zie hieronder)* | De regio, bijvoorbeeld `eu-central-1`. Zelfgehoste diensten hebben meestal een vaste naam, zoals `garage` voor Garage. |
| `buggywuggy.attachment-storage.s3.path-style-access` | `BUGGYWUGGY_S3_PATH_STYLE_ACCESS` | `false` | `true`: adres de bucket als `<endpoint>/<bucket>` in plaats van `<bucket>.<endpoint>`. De meeste zelfgehoste diensten hebben `true` nodig. |
| `buggywuggy.attachment-storage.s3.access-key-id` | `BUGGYWUGGY_S3_ACCESS_KEY_ID` | *(zie hieronder)* | De toegangssleutel. |
| `buggywuggy.attachment-storage.s3.secret-access-key` | `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` | *(zie hieronder)* | Het geheim van de toegangssleutel. Het is beter om het als een bestand met `BUGGYWUGGY_S3_SECRET_ACCESS_KEY_FILE` op te geven (zie [Configuratie](#configuration)). |
| `buggywuggy.backup.s3-prefix` | `BUGGYWUGGY_S3_RESTORE_PREFIX` | `restore/` | Waar een geüploade back-up wacht tot het wordt hersteld, in dezelfde bucket; zie [Vanaf de webinterface](#from-the-web-interface). |

Instellingen die leeg gelaten worden, vallen terug op de standaardwaarden van de AWS SDK, dus de standaard AWS
omgevingsvariabelen werken ook: `AWS_ACCESS_KEY_ID` en `AWS_SECRET_ACCESS_KEY`,
`AWS_REGION`, en `AWS_ENDPOINT_URL_S3` (of `AWS_ENDPOINT_URL`) voor het eindpunt. Zonder
referenties in de instellingen of de omgeving, probeert de SDK ook het AWS profiel
(`~/.aws/credentials`) en de rol van een EC2-instantie, ECS-taak of EKS-pod. Zonder een regio
ergens, wordt `us-east-1` gebruikt.

Voor AWS S3, met de referenties van een instantierol:

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: acme-buggywuggy
      region: eu-central-1
```

Voor een zelfgehoste dienst:

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: buggywuggy
      endpoint: https://s3.example.org
      region: garage
      path-style-access: true
      access-key-id: the-access-key-id
      secret-access-key: the-secret-access-key
```

BuggyWuggy controleert bij het opstarten of het de bucket kan bereiken met deze instellingen, en stopt met
een bericht dat zegt wat er fout is wanneer het dat niet kan (zo'n bucket bestaat niet, toegang geweigerd, verkeerde regio).

**Vanaf de webinterface.** De S3-instellingen kunnen ook ingevuld worden onder
**Beheer → Opslag**, en de bijlagen kunnen daar naartoe verplaatst worden vanuit de data-map (en
terug) terwijl BuggyWuggy blijft draaien; zie [Opslag](#storage). Een instelling die in de
configuratiebestand of als omgevingsvariabele is opgegeven wint van de pagina, en wanneer
`buggywuggy.attachment-storage.type` (`BUGGYWUGGY_ATTACHMENT_STORAGE`) is ingesteld, verplaatst de pagina de bijlagen niet:
verplaats ze dan [handmatig](#moving-attachments-by-hand).

**De bucket.** Houd haar privé: BuggyWuggy levert elk bestand zelf, na te controleren dat de
gebruiker het issue kan zien. De toegangssleutel heeft deze rechten op de bucket (in AWS IAM
termen): `s3:ListBucket` (voor de controle bij het opstarten; zonder deze leest een ontbrekend bestand als "toegang
geweigerd" in plaats van "niet gevonden"), en `s3:GetObject`, `s3:PutObject`, `s3:DeleteObject` en
`s3:AbortMultipartUpload` op de objecten onder de prefix. Bestanden groter dan 8 MB worden
in stukken geüpload; wanneer een upload onderbroken wordt, stopt BuggyWuggy deze, maar een levenscyclusregel die onvolledige multipart uploads verwijdert na een dag of zo is een goede bescherming tegen restanten na een
crash.

**De data-map is nog steeds nodig** met objectopslag, voor de
[sleutels voor geheimen](#keys-for-secrets) in `secrets/` tenzij ze als variabelen worden opgegeven, en als
een cache. Op een platform zonder persistente schijf, geef de sleutels als variabelen op (zie
[Op Kubernetes draaien](#running-on-kubernetes)).

#### Handmatig bijlagen verplaatsen {#moving-attachments-by-hand}

Wanneer het opslagtype is ingesteld in het configuratiebestand of de omgeving (zoals bij Kubernetes),
of om te verplaatsen naar een ander bucket: de objecten hebben dezelfde namen als de bestanden onder
`<data directory>/attachments/` (`<prefix><xx>/<key>`), dus een kopie is alles wat nodig is. Stop
BuggyWuggy, kopieer de bestanden, verander de instelling en start het opnieuw, bijvoorbeeld:

```sh
sudo systemctl stop buggywuggy
aws s3 sync /var/lib/buggywuggy/attachments/ s3://acme-buggywuggy/attachments/
# set BUGGYWUGGY_ATTACHMENT_STORAGE=s3 and the bucket settings, then:
sudo systemctl start buggywuggy
```

Voeg `--endpoint-url https://s3.example.org` toe voor een dienst anders dan AWS S3 (`rclone sync`
werkt ook). Terugverplaatsen werkt op dezelfde manier, maar in de andere richting. Daarna voer **Controleer de
bijlagen** uit onder **Beheer → Opslag**: het toont elk bestand dat ontbreekt in
de nieuwe locatie. Alternatief, maak een [back-up](#from-the-web-interface) voorafgaand aan het veranderen en
herstel het daarna.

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
zoals een back-up, ze niet blootlegt. Elke soort heeft zijn eigen sleutel van 32 willekeurige bytes:

| Sleutel | Versleutelt | Variabele | Bestand in `<data directory>/secrets/` |
|---|---|---|---|
| Tweestapsverificatie | De geheimen van [tweestapsverificatie](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | De geheimen die [webhook](#webhooks) oproepen ondertekenen | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| AI-server | De API-sleutel van de AI-server | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |
| Opslag | Het S3-geheim onder [Beheer → Opslag](#storage) | `BUGGYWUGGY_STORAGE_KEY` | `storage.key` |
| Import | Het token van een [servermigratie](#a-whole-server), terwijl het wordt bewaard | `BUGGYWUGGY_IMPORT_KEY` | `import.key` |

BuggyWuggy haalt elke sleutel op uit de eerste van deze locaties die de sleutel heeft:

1. de variabele, met de sleutel in Base64 (44 tekens);
2. de variabele met `_FILE`, bijvoorbeeld `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: het pad naar een bestand met
   de sleutel, ofwel de 32 bytes zelf of Base64 tekst;
3. het bestand in `<data directory>/secrets/`.

Een waarde die is ingesteld maar niet bruikbaar is (geen Base64, geen 32 bytes, een onleesbaar bestand) stopt
BuggyWuggy bij het opstarten; het valt nooit terug op de volgende locatie. **Beheer → Back-up**
toont waar elke sleutel vandaan komt, nooit de sleutel zelf.

**Een nieuwe installatie** krijgt zijn sleutels in `<data directory>/secrets/` bij de eerste start,
leesbaar alleen voor de BuggyWuggy-gebruiker. Met `BUGGYWUGGY_SECRETS_GENERATE=false` gebeurt dat niet:
dan moeten de sleutels worden gegeven, en BuggyWuggy start niet zonder ze. De opslag- en
import-sleutels zijn de uitzondering: ze kwamen later, dus zonder ze start BuggyWuggy toch (een
installatie die wordt bijgewerkt met drie sleutels werkt verder). Zonder de opslagsleutel kan alleen het S3-geheim niet worden ingesteld op de **Beheer → Opslag** pagina; geef het geheim op als
`BUGGYWUGGY_S3_SECRET_ACCESS_KEY` dan, of voeg de sleutel toe. Zonder de import-sleutel wordt het token van een
servermigratie alleen in het geheugen bewaard, dus het wordt weer gevraagd na een herstart.

**Een ontbrekende of gewijzigde sleutel stopt BuggyWuggy.** BuggyWuggy registreert een vingerafdruk (SHA-256) van
elke sleutel in de database. Wanneer een sleutel later ontbreekt of anders is, of wanneer de database geheimen bevat maar de sleutel die ze versleutelde is verdwenen, start BuggyWuggy niet, en de log zegt
welke sleutel en waar het heeft gekeken. Het maakt nooit een nieuwe sleutel in dat geval: de geheimen die met de oude sleutel zijn versleuteld, zouden verloren gaan. Geef de oorspronkelijke sleutel terug (uit een back-up van de `secrets`
map of van de Kubernetes Secret). Alleen wanneer het echt verloren is: verwijder de geheimen die het versleutelde en de opgeslagen vingerafdruk, en start opnieuw, bijvoorbeeld voor de tweestapsverificatiesleutel:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(voor de webhook-sleutel: `update webhook set active = false, secret_encrypted = ''::bytea;` en
geef elk webhook een nieuw geheim; voor de AI-serversleutel: `delete from application_setting where
key = 'ai-server.api-key';` en voer de API-sleutel opnieuw in; voor de opslagsleutel: `delete from
application_setting where key = 'storage.s3.secret';` en voer het S3-geheim opnieuw in; voor de
import-sleutel: `update import_migration set token_encrypted = null;` en voer de tokens van
lopende servermigraties opnieuw in).

**Genereren van de sleutels** zonder BuggyWuggy te starten, bijvoorbeeld voor Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

De eerste schrijft `two-factor.key`, `webhook.key`, `ai-server.key`, `storage.key` en `import.key` in `bw-secrets/`
(altijd zonder een bestand te overschrijven); de tweede print `BUGGYWUGGY_TWO_FACTOR_KEY=…` regels in plaats daarvan.

**Verplaatsen van een installatie** naar een ander plek, zoals Kubernetes, zonder tweestapsverificatie
aanmeldingen, webhook-geheimen en de API-sleutel van de AI-server te verliezen: op de oude server, als de BuggyWuggy-gebruiker
en met zijn omgeving, print de sleutels die hij nu gebruikt:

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

## Uitvoeren in een container {#running-in-a-container}

Elke release wordt uitgegeven als een containerimage voor amd64 en arm64:

```sh
docker pull ghcr.io/libreplan/buggywuggy:3.11
```

| Tag | Punten naar |
|---|---|
| `3.11.0` | Precies die release. Gebruik dit voor productie, en wijzig het op doelbewuste wijze om te upgraden. |
| `3.11` | De nieuwste release van 3.11: alleen bugfixes. |
| `3` | De nieuwste release van 3. |
| `latest` | De nieuwste release. |

Het image bevat de jar van de release (`/opt/buggywuggy/buggywuggy.jar`) op Eclipse Temurin
25 (JRE), draait als een onbevoegde gebruiker (uid 10001, groep 0), luistert naar poort 8080, en bewaart zijn
gegevens in `/var/lib/buggywuggy` (`BUGGYWUGGY_DATA_DIR`, een volume). Het schrijft geen configuratie
sjabloon: stel het in met [omgevingsvariabelen](#configuration), en wachtwoorden met
`_FILE` vanuit een gemount geheim. De Java heap is maximaal 75% van de geheugenlimiet van de container.
Zijn bron is [`container/Dockerfile`](../../../container/Dockerfile); `scripts/build-image.sh`
bouwt hetzelfde image op vanuit een jar van jouw eigen.

Snel starten met Docker, met PostgreSQL in een andere container:

```sh
docker network create buggywuggy
docker run -d --name buggywuggy-db --network buggywuggy \
    -e POSTGRES_DB=buggywuggy -e POSTGRES_USER=buggywuggy -e POSTGRES_PASSWORD=choose-a-password \
    -v buggywuggy-db:/var/lib/postgresql/data postgres:16
docker run -d --name buggywuggy --network buggywuggy -p 8080:8080 \
    -e BUGGYWUGGY_DB_URL=jdbc:postgresql://buggywuggy-db:5432/buggywuggy \
    -e BUGGYWUGGY_DB_PASSWORD=choose-a-password \
    -v buggywuggy-data:/var/lib/buggywuggy ghcr.io/libreplan/buggywuggy:3.11
docker logs -f buggywuggy
```

De log toont het setup token voor de [eerstmaals setup](#first-time-setup) op
`http://localhost:8080`. Het volume `buggywuggy-data` bevat de bijlagen en de
[sleutels voor geheimen](#keys-for-secrets): bewaar het, en back-up het samen met de database. Opdrachten van
BuggyWuggy worden uitgevoerd in het image, bijvoorbeeld
`docker run --rm ghcr.io/libreplan/buggywuggy:3.11 secrets generate --format env`.

### Aan de slag met Kubernetes {#running-on-kubernetes}

BuggyWuggy draait in een container, net zoals elke Java-service. Op Kubernetes, en op andere platforms waarbij de schijf van een container verloren gaat bij een herstart, let op waar zijn staat is:

| Wat | Waar op Kubernetes |
|---|---|
| De database | Een PostgreSQL buiten de pod (een beheerde database of een operator), zie [Vereisten](#requirements). |
| Instellingen | Omgevingsvariabelen van een ConfigMap; wachtwoorden van een Secret met [`_FILE`](#configuration). |
| [Sleutels voor geheimen](#keys-for-secrets) | Een Secret, gemaakt één keer met `secrets generate`. **Niet** aangemaakt door BuggyWuggy: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Bijlagen, geüploade back-ups om te herstellen | Een bucket in [S3-compatibele objectopslag](#attachment-storage) (aangeraden), of de data-directory op een PersistentVolumeClaim. |
| Tijdelijke bestanden | `/tmp`, een `emptyDir`; met S3 bevat het de werkversie van een back-up tijdens een herstel. |

Het repository heeft twee voorbeelden, met ConfigMap, Deployment, Service en Ingress:

- [`docs/kubernetes/buggywuggy-s3.yaml`](../../kubernetes/buggywuggy-s3.yaml): bijlagen in een
  bucket, **geen volume**: de pod houdt niets vast dat verloren kan gaan bij een herstart;
- [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml): bijlagen op een
  PersistentVolumeClaim, wanneer er geen objectopslag is.

**1. Het beeld.** De voorbeelden gebruiken `ghcr.io/libreplan/buggywuggy` (zie
[Aan de slag in een container](#running-in-a-container)) met een release-tag zoals `3.11.0`: stel de
release in die je wilt, en verander deze om te upgraden. Met je eigen register, bouw en push het beeld
met `scripts/build-image.sh <jar> registry.example.org/buggywuggy:3.11.0`.

**2. De database.** Maak de database en de gebruiker aan zoals in
[De database voorbereiden](#preparing-the-database), inclusief de `pg_trgm` extensie, en zet
het wachtwoord in een Secret:

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. De sleutels.** Genereer ze één keer, houd een kopie op een veilige plek, en zet ze in een Secret:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Een bestaande installatie verplaatsen: gebruik `secrets export --out bw-secrets/` op de oude server
in plaats daarvan (zie [Sleutels voor geheimen](#keys-for-secrets)), en verplaats de data met een
[back-up en herstel via de webinterface](#from-the-web-interface).

**4. De bucket** (met `buggywuggy-s3.yaml`). Maak een bucket en een toegangsleutel aan die mag lezen,
schrijven, verwijderen en lijsten in de bucket, en zet het geheim van de sleutel in een Secret:

```sh
kubectl create secret generic buggywuggy-s3 --from-literal=secret-access-key='the-secret'
```

Bijlagen worden onder `attachments/` en geüploade back-ups onder `restore/` in de bucket geplaatst; zie
[Bijlagen opslaan](#attachment-storage) voor de instellingen, eveneens voor AWS met een rol van de pod
in plaats van een sleutel.

**5. Toepassen** het voorbeeld na het wijzigen van het beeld, de hostnaam (`bugs.example.org`), de
adres van de database, en de S3-instellingen of de grootte van het volume:

```sh
kubectl apply -f buggywuggy-s3.yaml
kubectl logs deployment/buggywuggy -f
```

De pod krijgt de sleutels en de wachtwoorden als bestanden (`BUGGYWUGGY_…_FILE`), dus ze zijn niet in zijn
omgeving. De startproef geeft de database migraties van een upgrade tot tien minuten. De log toont de setup token voor de [eerste keer instellen](#first-time-setup);
of stel `BUGGYWUGGY_SETUP_TOKEN` (vanuit een Secret) in voor een automatische installatie.

**Achter de Ingress.** Het voorbeeld stelt `SERVER_FORWARD_HEADERS_STRATEGY=framework` en
`BUGGYWUGGY_SECURE_COOKIES=true` in; de Ingress beëindigt HTTPS. Doe dit alleen als BuggyWuggy
via de Ingress alleen bereikbaar is, en controleer dat de Ingress-controller `X-Forwarded-For` vervangt
in plaats van toevoegt aan wat de client stuurt (ingress-nginx doet dit tenzij
`use-forwarded-headers` aan staat); zie [HTTPS met een reverse proxy](#https-with-a-reverse-proxy).
`proxy-body-size` laat grote back-ups door voor een herstel; `/tmp` heeft ruimte nodig voor de grootste
back-up (`sizeLimit` in het voorbeeld).

**Één replica.** Draai één pod, met de `Recreate` strategie. Een herstel zet alleen de pod die
erbij draait in onderhoud: een tweede pod zou verder kunnen antwoorden, en schrijven, tijdens het herstel.
Met een volume, `ReadWriteOnce` toestaat één pod op elk geval. Sessies, e-mails, geplande taken en (met
S3) bijlagen en geüploade back-ups zijn buiten de pod, dus een herstart pod gaat verder waar de
vorige stopte.

**Upgraden** is het veranderen van de beeldtag. De nieuwe pod migreert de database bij start-up; maak eerst een
database back-up, zoals in [Upgraden](#upgrading).

**Instellingen wijzigen.** BuggyWuggy leest de ConfigMap en de Secrets alleen bij start-up: na
`kubectl apply` van een gewijzigde ConfigMap of Secret, start een nieuwe pod met
`kubectl rollout restart deployment/buggywuggy`. (Een gewijzigd beeld of Deployment start een nieuwe pod
zelfstandig.)

**De bucket bij start-up.** Met S3 controleert BuggyWuggy de bucket bij het starten en start niet zonder deze: objectopslag die draait in hetzelfde cluster op een volume van één knooppunt (zoals
local-path doet) houdt BuggyWuggy tegen terwijl dat knooppunt niet beschikbaar is.

**Back-ups.** Back-up de database met je PostgreSQL-tools, en de bucket (versiebeheer of
replicatie van de objectopslag) of het volume (snapshots); of download een volledige back-up
onder **Beheer → Back-up**. Houd de Secret met de sleutels apart van de rest.

## Beheer {#administration}

Gebruikers met de globale rechten *BuggyWuggy beheren* (standaard de groep
`administrators`) zien **Beheer** in de bovenbalk. Het heeft deze pagina's:

- **Gebruikers**: zoeken, aanmaken en bewerken van gebruikers. Op de pagina van een gebruiker kunt u de naam en e-mail wijzigen, het account deactiveren, een nieuw wachtwoord instellen en groepsleden wijzigen. Alleen
  systeembeheerders kunnen andere systeembeheerders aanmaken of beheren.
  - Nieuwe gebruikers worden toegevoegd aan de groep `users`.
  - Deactiverde gebruikers kunnen niet inloggen, maar hun naam blijft op hun issues en reacties staan.
    BuggyWuggy verwijdert geen gebruikers.
  - Het instellen van een wachtwoord of het deactiveren van een gebruiker logt die gebruiker ergens anders uit.
  - **Tweestapsverificatie resetten** laat de gebruiker een nieuwe tweede factor instellen bij de volgende inlogpoging;
    zie [Tweestapsverificatie](#two-factor-login).
- **Groepen**: aanmaken, hernoemen en verwijderen van groepen en het beheren van hun leden. De ingebouwde groepen
  `administrators` en `users` kunnen niet worden hernoemd of verwijderd.
- **Globale rechten**: welke groepen BuggyWuggy kunnen beheren, projecten kunnen aanmaken en gebruikers kunnen bekijken.
- **Rechtenschema's** en **Projectrollen**: wat elke rol mag doen in de projecten; zie
  *Rechtenschema's* in de [Gebruikersgids](user-guide.md#permission-schemes).
- **Bord**: het standaardbord: de kolommen, banen en aantal dagen dat opgeloste issues blijven,
  voor elk project dat geen eigen kolommen heeft. Een nieuwe installatie heeft *Te doen*,
  *In behandeling* en *Klaar*, één per statuscategorie. Projectbeheerders kunnen hun
  project eigen kolommen geven; zie *Het bord* in de [Gebruikersgids](user-guide.md#the-board).
- **Tijdregistratie**: de **valuta** van budgetten, tarieven en kosten (een ISO 4217 code zoals
  `EUR`; alleen voor weergave, het wijzigen ervan verandert geen bedragen) en de **uren per dag**, hoeveel
  uren `1d` betekent wanneer mensen tijd invoeren (standaard 8; het beïnvloedt alleen hoe invoer wordt gelezen, ingeboekte tijd wordt opgeslagen in minuten). Budgetten en kostentarieven worden per project ingesteld door de budgetbeheerders; zie *Tijdregistratie* in de [Gebruikersgids](user-guide.md#time-tracking).
- **Rapporten**: de organisatienaam, logo en papierformaat van PDF- en ODT-rapporten; zie
  [Rapporten](#reports).
- **E-mail**: de status van de e-mailserver met **Testmail versturen** en de configuratiebestand dat wordt gebruikt, de e-mail sjablonen, de talen waarin e-mails beschikbaar zijn, en e-mails die niet zijn verzonden. Een taal kan worden ingeschakeld of uitgeschakeld, als standaardtaal worden ingesteld, toegevoegd of verwijderd; de standaardtaal kan niet worden uitgeschakeld of verwijderd. Mislukte e-mails kunnen opnieuw worden verzonden of verwijderd.
- **Importeren**: kopieer de issues van een ander issue tracker naar BuggyWuggy; zie
  [Importeren van andere trackers](#importing-from-other-trackers).
- **Webhooks**: post wat er gebeurt met issues naar een ander programma; zie [Webhooks](#webhooks).
- **Processjablonen**: de bibliotheek die wordt aangeboden onder *Van sjabloon…* in elk project; zie
  [Processjablonen](#process-templates).
- **Opslag**: waar de bijlagen zijn; test de verbinding, de S3-instellingen, verplaats de
  bijlagen tussen de data-map en S3, en controleer ze; zie [Opslag](#storage).
- **Back-up**: download een volledige back-up of herstel er een; zie
  [Vanaf de webinterface](#from-the-web-interface).
- **Donatie**: steun het project; zie [Donatie](#donation).

### Opslag {#storage}

**Beheer → Opslag** laat zien waar de bijlagen zijn (in de datamap of in S3-objectopslag), hoeveel er zijn en hun grootte, en de vrije ruimte op de schijf.

**Verbinding testen** schrijft een klein bestand, leest het terug en verwijdert het, met de opgeslagen instellingen, en laat elk stap met zijn tijd zien, of de fout zoals de opslag hem gaf (zo'n bucket bestaat niet, toegang geweigerd, verkeerde regio).

**S3-instellingen.** Bucket, voorvoegsel, eindpunt, regio, padstijl toegang, toegangssleutel en zijn geheim, zoals in [Attachment storage](#attachment-storage). Bij het opslaan worden ze eerst getest: instellingen die niet werken worden niet opgeslagen. Het geheim wordt versleuteld opgeslagen met de [sleutel voor geheimen](#keys-for-secrets) van de opslag en wordt nooit weer getoond; zonder die sleutel kan het geheim niet opgeslagen worden hier (geef het dan als `BUGGYWUGGY_S3_SECRET_ACCESS_KEY`). Een instelling die in het configuratiebestand of als omgevingsvariabele is opgegeven wordt getoond, maar kan niet worden gewijzigd, met een "?" die aangeeft waar het vandaan komt. Zolang de bijlagen, of oude kopieën ervan, in S3 zijn, kan de bucket niet worden gewijzigd naar een die ze niet heeft.

**Verplaatsen van de bijlagen** van de datamap naar S3, of terug:

1. Vul de S3-instellingen in en sla ze op (voor een verplaatsing naar S3), en test ze.
2. Klik op **Verhuizen naar S3** (of **Verhuizen naar de datamap**). Een achtergrondtaak kopieert elk bijlage en controleert elk kopie met zijn SHA-256-hash; BuggyWuggy blijft draaien, en bijlagen die daarna zijn toegevoegd of verwijderd worden meegenomen. De pagina laat de voortgang zien; de taak kan worden geannuleerd, en gaat verder na een herstart.
3. Zodra alles is gekopieerd, schakelt BuggyWuggy in één stap over naar de andere opslag: nieuwe bijlagen gaan daar naartoe, en het lezen valt terug op de oude opslag voor alles dat niet is gevonden.
4. De oude kopieën blijven staan. Voer **Bijlagen controleren** uit en vervolgens **Oude kopieën verwijderen**. Totdat je dat doet, kopieert **Verplaatsen** alleen wat sindsdien is toegevoegd.

Een bijlage die ontbreekt, of waarvan de kopie een andere hash heeft (het origineel is beschadigd), stopt de verplaatsing voor de overgang; de pagina lijst ze op met hun issue. Er wordt dan niets overgeschakeld, en je kunt ze herstellen en opnieuw verplaatsen: wat al is gekopieerd wordt overgeslagen.

Niet mogelijk tijdens een herstel of import, en een herstel wacht op een verplaatsing. Wanneer het opslagtype is ingesteld in het configuratiebestand of de omgeving (`BUGGYWUGGY_ATTACHMENT_STORAGE`, zoals op Kubernetes), wordt de pagina niet verplaatst: zie [Bijlagen handmatig verplaatsen](#moving-attachments-by-hand).

**Bijlagen controleren** vergelijkt elk bijlage van de database met de opslag: aanwezig en van de juiste grootte, en met **Ook de SHA-256-hash vergelijken** ook de inhoud (leest elk bestand, dus langzamer). Het verandert niets; de pagina lijst wat fout is.

**Een herstel behoudt de opslaginstellingen** van de installatie waarop het herstel wordt uitgevoerd, nooit die van de back-up: een testinstallatie die is hersteld vanuit een productieback-up begint niet met schrijven naar de productiebucket. De bijlagen van de back-up worden opgeslagen in de huidige opslag.

### Rapporten {#reports}

Gebruikers kunnen testscripts, testrapporten, lijsten met issues, issues, tijd en release notes exporteren als
PDF of ODT; zie *Exporteren en afdrukken* in de
[Gebruikersgids](user-guide.md#exporting-and-printing). **Beheer → Rapporten** bepaalt wat
elk rapport gemeen heeft:

- **Organisatie**: de naam bovenaan elke pagina, naast het logo. Een nieuwe installatie
  heeft *BuggyWuggy*; laat het leeg om geen naam te tonen.
- **Logo**: linksboven op elke pagina. Een nieuwe installatie heeft het BuggyWuggy-logo. **Logo uploaden**
  vervangt het met jouw eigen logo: een PNG of JPEG met een maximale grootte van 512 KB, getoond met een maximale hoogte van 10 mm en
  een maximale breedte van 60 mm. Gebruik een afbeelding met een transparante of witte achtergrond, minstens 300 pixels hoog
  voor scherpe afdrukken. **Logo verwijderen** laat het logo weg; **BuggyWuggy-logo gebruiken** brengt
  het standaardlogo terug (een update van BuggyWuggy kan een nieuwere versie van het logo brengen).
- **Papierformaat**: *Automatisch* kiest Letter voor gebruikers waarvan de browsertaal uit de Verenigde
  Staten of Canada komt (`en-US`, `fr-CA`, …) en A4 voor iedereen anders. Kies *A4* of *Letter* om
  één formaat voor iedereen te gebruiken.
- **Voorbeeld**: een enkele pagina PDF of ODT om de kop, voettekst en papierformaat te controleren.

De voettekst van elke pagina zegt wie het rapport heeft gemaakt wanneer, de paginanummer, en *Gemaakt met
BuggyWuggy, open source software*. Terwijl de installatie het project ondersteunt met een donatie
(zie [Donatie](#donation)), voegt het toe *Deze organisatie ondersteunt het project met een donatie.
Dankjewel!*; anders voegt het `buggywuggy.org` toe.

Elk rapport bevat alleen wat de gebruiker op het scherm kan zien: beperkte issues die de gebruiker
niet kan zien worden weggelaten, en kosten worden alleen getoond aan de budgetbeheerders van het project.

Twee limieten voorkomen dat grote rapporten de server vertragen; een rapport dat een limiet overschrijdt wordt geweigerd
met een bericht dat aangeeft hoeveel er zijn:

| Variabele | Standaard | Betekenis |
|---|---|---|
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | Het aantal issues in een lijst met issues. |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | Het aantal tijdsregistraties in een tijdsrapport. |

Rapporten worden gemaakt met de Noto-lettertypen, die Latijn, Grieks en Cyrilisch script dekken. **PDF/A**
(PDF/A-2b, voor archivering) kan worden gekozen wanneer een PDF wordt geëxporteerd; het bevat de lettertypen en een kleurprofiel en is iets groter.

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

**Beheer → Processjablonen** beheert de bibliotheek die mensen met *Process creator* zien onder **Processen → Uit sjabloon…** (zie *Export en import* in de
[Gebruikersgids](user-guide.md#export-and-import) voor het bestandsformaat).

- **Jablonen van BuggyWuggy** komen voor in alle acht de talen van BuggyWuggy en worden gelezen vanuit het programma zelf, dus
  zijn ze direct beschikbaar na de eerste installatie en een nieuwe versie brengt nieuwe voorbeelden met zich mee.
  Gebruikers zien ze in de taal van hun profiel, anders in de standaardtaal, anders
  in het Engels. Ze kunnen niet worden gewijzigd of verwijderd: **Verbergen** stopt het aanbieden van één (**Weer tonen** brengt
  het weer terug), en **Kopiëren als eigen sjabloon** maakt een kopie die gewijzigd kan worden.
- **Eigen sjablonen** worden geschreven in één taal, gekozen bij het opslaan, en worden aangeboden aan iedereen.
  **Nieuw sjabloon** opent een YAML-editor; het bestand wordt gecontroleerd als een import en wordt geweigerd, met
  de regel van het eerste probleem, wanneer het niet geldig is. **Opslaan als sjabloon** in het **⋯** menu van
  een procesdefinitie slaat die definitie op, in jouw taal. Een eigen sjabloon kan gebruikers, groepen en testcases noemen; het gebruiken ervan in een project lost ze op zoals bij een import.

Projectinstellingen (details, componenten, versies en personen in rollen) zijn op de **Projectinstellingen** pagina van elk project; zie de [Gebruikersgids](user-guide.md#project-settings). Archiveren,
verwijderen en wijzigen van de sleutel van een project kan alleen door BuggyWuggy beheerders.

Globale rechten worden opgeslagen in de inlogsessie. Wanneer een groep een globale
recht krijgt of verliest, of iemand bij of verlaat zo'n groep, worden de betrokkene gebruikers uitgelogd en krijgen
de nieuwe rechten wanneer ze opnieuw inloggen. Dit geldt ook voor jou wanneer je een groep wijzigt waarvan je lid bent. Om lock-outs te voorkomen, kun je *Beheer BuggyWuggy* niet ontnemen van een groep die je enige bron ervan is; systeembeheerders behouden altijd elk recht.

### Importeren vanuit andere trackers {#importing-from-other-trackers}

**Beheer → Importeren** kopieert issues vanuit een andere tracker naar een BuggyWuggy-project, met
hun reacties, bijlagen en geschiedenis. Bugzilla (5.0 en nieuer), Forgejo (het dekt ook Gitea
en codeberg.org), GitHub (github.com en GitHub Enterprise Server), GitLab (gitlab.com en
zelfbeheerd), Jira (Cloud, of Server / Data Center op jouw eigen adres), MantisBT (2.0 en
nieuer), Redmine en Trac zijn beschikbaar.

**Een import leest alleen.** Het verandert nooit iets in de bron: de importer kan alleen lezen
(GET-aanvragen), dus hij kan er niets schrijven, sluiten, reageren of labelen. Een token met
alleen-lezen-rechten is voldoende. De enige uitzondering is Trac, waarvan de XML-RPC-interface
alleen POST-aanvragen accepteert, ook voor lezen: daar kan de importer alleen een vastgesteld
lijstje methodes aanroepen die lezen (zoals `ticket.get` en `ticket.changeLog`); elke andere methode wordt geweigerd
voorafgaand aan het verzenden van iets.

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
   reacties en geschiedenis alleen aan ingelogde gebruikers: daar is elke gratis account's token voldoende.
   *Test verbinding* zonder token controleert dit al.
   - Maak een persoonlijk, project of groeps toegangstoken aan met het **`read_api`** bereik onder
     *Instellingen → Toegangstokens*. Het heeft nooit meer nodig: de importeur leest alleen.
   - Met het token van een GitLab beheerder, of voor mensen die hun e-mailadres
     openbaar hebben gemaakt, kan BuggyWuggy mensen koppelen aan bestaande accounts via e-mailadres.
2. **Repository.** Projecten kunnen in subgroepen zijn: zoek, of typ het volledige pad zoals
   `group/subgroup/project`.
3. **Omzetting** en 4. **Starten** werken zoals bij Forgejo. GitLab's issue types anders dan *issue*
   (*incident*, *testcase*, *taak*) worden vermeld als `type:Incident` enzovoort; ze worden overgeslagen tenzij
   je ze toekent aan een issue type.

Wat geïmporteerd wordt, waar het verschilt van Forgejo:

| GitLab | BuggyWuggy |
|---|---|
| Notes | Reacties. **Interne notes worden niet geïmporteerd**: BuggyWuggy heeft geen interne reacties, dus ze zouden zichtbaar worden voor iedereen die het project kan bekijken. |
| Systeemnotities en resource events (labels, mijlpaal, sluiten, heropenen, titel, toegewezene, vervaldatum) | Geschiedenis met de originele auteur en datum. Titel, toegewezene en vervaldatum veranderingen worden gelezen uit GitLab's (Engelse) systeemnotities. |
| Vertrouwelijke issues | **Afgeschermd issues**, met de melder als kijker; de toegewezene ziet een afgeschermd issue op alle geval, en ook iedereen met *Afgeschermd issues bekijken* in het project. Importen voor BuggyWuggy 3.6 gaven deze issues het label `confidential` in plaats daarvan, en lieten ze zichtbaar blijven. |
| Koppelingen: *is geblokkeerd door* / *gerelateerd aan* | *Blokkeert* / *Gerelateerd* koppelingen |
| Merge requests gerelateerd aan het issue | **Externe links** naar de merge request |
| Uploads in teksten (`/uploads/…`) | Bijlagen, en de tekst links naar de kopie. BuggyWuggy gebruikt de uploads API (GitLab 17.4 en later) en anders het project's webadres. |
| `#12`, `group/project#12`, links naar `…/-/issues/12` | De sleutel van het geïmporteerde issue; andere verwijzingen worden links naar GitLab. `!12` (merge requests) blijft zoals het is. |

Niet geïmporteerd: epics, iteraties, gewicht, tijdsregistratie, award emoji en de taakhiërarchie
(kindertaken worden geïmporteerd als afzonderlijke issues, zonder een bovenliggend issue).

**Beperkingen.** gitlab.com toestaat ongeveer 2000 API-aanvragen per minuut met een token. Een import maakt
ongeveer zeven aanvragen per issue, plus één per bijlage en één per persoon.

#### Jira {#jira}

De Jira-import leest één Jira-project via REST API v2, wat zowel Jira Cloud als Jira Server /
Data Center beide hebben, met hetzelfde vierstaps-wizard.

1. **Verbinding.** Het adres van je Jira: `https://your-site.atlassian.net` voor Jira Cloud,
   of dat van je eigen server, inclusief de pad (bijvoorbeeld `https://example.org/jira`). Een link naar een
   pagina van Jira (`…/browse/ABC-1`) werkt ook.
   - **Jira Cloud:** je e-mailadres en een **API-token** (*Account instellingen → Beveiliging →
     Aanmaken en beheren van API-tokens*). Kies een token zonder schrijfrechten als je dat kunt.
   - **Jira Server / Data Center:** een **persoonlijk toegangstoken** (*Profiel → Persoonlijke toegangstokens*,
     Jira 8.14 en later) met het gebruikersnaamveld leeg gelaten, of je gebruikersnaam en
     wachtwoord.
   - Een openbare Jira kan gelezen worden zonder in te loggen.
   Het account hoeft alleen maar het project te kunnen bekijken; de importer verandert nooit iets in Jira.
2. **Project.** Zoek op een deel van de naam, of typ de projectcode (`ABC`). Voor een nieuw
   BuggyWuggy-project worden de Jira-code en -naam voorgesteld.
3. **Toewijzing.** Naast Jira's labels, toont de wizard Jira's **issue types** als `type:Bug`,
   zijn **prioriteiten** als `priority/Major` en zijn **componenten** als `component/Backend`. De
   suggesties koppelen issue types en prioriteiten met dezelfde (of een gemeenschappelijke) naam, `type:Epic`
   aan het epic-type en componenten aan componenten van het project; verander wat je wilt.
4. **Start** werkt hetzelfde als bij Forgejo.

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
| Web links (externe links) | **Externe links**; links naar pull- of merge-aanvragen worden zo gemarkeerd |
| Bijlagen | Bijlagen; `!image.png!` en `[^file.pdf]` in teksten wijzen naar de kopie. |
| Issues met een beveiligingsniveau | **Afgeschermd issues**, met de melder als kijker; de toegewezene ziet een afgeschermd issue op alle geval, en doet dat iedereen met *View restricted issues* in het project. Importen voor BuggyWuggy 3.6 gaven deze issues de label `restricted` in plaats daarvan, en lieten ze zichtbaar zijn. |
| `ABC-12` en links naar `…/browse/ABC-12` | De sleutel van het geïmporteerde issue. Sleutels van issues die niet zijn geïmporteerd linken naar Jira wanneer ze van hetzelfde project zijn, en blijven anders hetzelfde. |
| `[~user]` vermeldingen | `@Display Name` |

Niet geïmporteerd: sprints, storypunten en andere aangepaste velden, werklogboeken en tijdsregistratie,
stemmen, volgers en beïnvloede versies.

**Beperkingen op snelheid.** Jira Cloud beperkt het aantal aanvragen per minuut en vraagt clients om te wachten wanneer ze te veel aanvragen doen; de import wacht dan zo lang als Jira zegt. Jira Server en Data Center beperken alleen aanvragen wanneer een beheerder dat heeft ingeschakeld. Een import maakt ongeveer drie aanvragen per issue
(de changelog van het issue, reacties en web links), plus één per bijlage.

#### Redmine {#redmine}

De Redmine-import leest één Redmine-project (zonder subprojecten) via de REST API van Redmine, met hetzelfde vierstaps-wizardproces.

1. **Verbinding.** De adres van je Redmine, inclusief het pad (bijvoorbeeld
   `https://example.org/redmine`); een link naar een pagina van Redmine (`…/projects/web/issues`) werkt ook.
   - Je **API-sleutel** (*Mijn account → API-toegangssleutel*), met het gebruikersnaamveld leeg gelaten.
   - Of je gebruikersnaam en wachtwoord.
   - Openbare projecten kunnen worden gelezen zonder in te loggen.
   Om in te loggen, moet een beheerder van Redmine **REST web service inschakelen**
   (*Beheer → Instellingen → API*).
   Het account hoeft alleen de projectissues te kunnen bekijken; de importer verandert nooit iets in
   Redmine. Met een beheerderssleutel ziet de import ook inloggegevens en e-mailadressen, wat
   helpt om mensen te koppelen aan bestaande accounts; zonder het, zijn mensen alleen bekend door hun naam.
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
| Tracker, prioriteit, categorie | Zoals toegewezen in de wizard |
| Doelversie | De versie; versies behouden hun vervaldatum, en *gesloten* versies worden vrijgegeven. Versies die gedeeld worden door andere projecten worden opgenomen. |
| Notities | Reacties. **Privénotities worden niet geïmporteerd**: ze zouden zichtbaar worden voor iedereen die het project kan bekijken. |
| Journal (onderwerp, tracker, prioriteit, categorie, toegewezene, doelversie, vervaldatum, status) | Geschiedenis met de originele auteur en datum |
| Subtaken | Subtaken, één niveau diep (dieper niveaus als *Relates*-links) |
| Relaties | *Blocks* en *precedes* worden afhankelijkheden; *is duplicate of* een *Duplicate*-link, *copied to* een *Cloners*-link, *related to* een *Relates*-link. Relaties naar issues die niet zijn geïmporteerd worden overgeslagen; issues van andere projecten worden gevonden als dat project eerder is geïmporteerd. |
| Bestanden | Bijlagen; `!image.png!`, `attachment:file.pdf` en Markdown-links naar een bestandsnaam verwijzen naar de kopie. |
| Privéissues | **Afgeschermd issues**, met de melder als kijker; de toegewezene ziet een afgeschermd issue op alle geval, en ook iedereen met *Afgeschermd issues bekijken* in het project. Importen voor BuggyWuggy 3.6 gaven deze issues het label `restricted` in plaats daarvan, en lieten ze zichtbaar zijn. |
| `#12` en links naar `…/issues/12` | De sleutel van het geïmporteerde issue; nummers van issues die niet zijn geïmporteerd verwijzen naar Redmine. |
| `[[Wiki page]]` | Een link naar de pagina in Redmine's wiki |

**Tekstformattering.** Redmine formateert teksten met Textile of Markdown, zoals de beheerder heeft gekozen,
en de API zegt niet welke. De import gokt het uit de beschrijvingen van het project
(`h2.`, `"text":url` en `<pre>` betekenen Textile; `[text](url)` en code fences betekenen Markdown).
Textile wordt omgezet naar Markdown; Markdown blijft behouden.

Niet geïmporteerd: aangepaste velden, startdatum, % afgerond, geschatte en bestede tijd, volgers, de
geschiedenis van de beschrijving, en de wiki, forums, nieuws, documenten en repository van het project.

**Beperkingen op snelheid.** Redmine heeft er geen van eigen. Een import maakt één aanvraag per issue (met zijn
journal), één per persoon en één per bijlage, plus een pagina van 100 issues tegelijk.

#### Trac {#trac}

De Trac import leest de tickets van één Trac-omgeving via de XML-RPC interface van de
**TracXMLRPC plugin** (`/rpc`, en `/login/rpc` bij het inloggen), met hetzelfde vierstaps-wizard.
Trac zelf heeft geen andere interface die de originele teksten en de volledige wijzigingsgeschiedenis geeft.

1. **Verbinding.** Het adres van de omgeving (bijvoorbeeld `https://trac.example.org/project`); een
   link naar een ticket werkt ook. Voer je Trac **gebruikersnaam en wachtwoord** in, of laat beide leeg
   om anoniem te lezen. De gebruiker (of *anoniem*) moet de rechten **XML_RPC** en
   **TICKET_VIEW** (*Beheer → Rechten*). Inloggen gebruikt basisverificatie op `/login`; een
   Trac die alleen digest-verificatie of een inlogformulier aanbiedt kan nog niet op deze manier gelezen worden.
2. **Project.** Een omgeving is één project: het wordt gelijst met de laatste onderdeel van zijn adres
   als naam.
3. **Toewijzing.** De wizard lijst Trac's **tickettypes** als `type:defect`, **prioriteiten** als
   `priority/major`, **componenten** als `component/core` en **ernst** als
   `severity/blocker`; **trefwoorden** zijn labels. `defect` wordt voorgesteld als *Bug*, `enhancement`
   als *Feature*.
4. **Start** werkt hetzelfde als voor Forgejo.

Wat geïmporteerd wordt:

| Trac | BuggyWuggy |
|---|---|
| Samenvatting, omschrijving, melder, eigenaar, aangemaakt, gewijzigd | Dezelfde velden. Teksten worden omgezet van WikiFormatting naar Markdown. |
| Status | Open, of gesloten (status *gesloten*); de oplossing stelt *Vastgesteld*, *Niet oplossen* (*wontfix*, *ongeldig*, *werktvoor mij*) of *Duplicaat*. |
| Type, prioriteit, component, ernst, trefwoorden | Zoals in de wizard toegewezen |
| Milestone | De versie; milestones behouden hun vervaldatum, en afgeronde milestones zijn vrijgegeven. |
| Reacties | Reacties |
| Wijzigingslog (samenvatting, type, prioriteit, component, ernst, trefwoorden, eigenaar, milestone, status) | Geschiedenis met de originele auteur en datum |
| Bijlagen | Bijlagen; `[[Image(file.png)]]` en `attachment:file.txt` wijzen naar de kopie. |
| `#12`, `ticket:12` en links naar `…/ticket/12` | De sleutel van het geïmporteerde ticket |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Links naar de pagina in Trac |
| *blocked by* (MasterTickets plugin) | Afhankelijkheden |
| *parents* (Subtickets plugin) | Subtaken, één niveau diep |
| *sensitive* (SensitiveTickets plugin) | **Afgeschermd issue**, met de melder als kijker; de toegewezene ziet een afgeschermd issue op alle geval, en ook iedereen met *Afgeschermd issue bekijken* in het project. Importen voor BuggyWuggy 3.6 gaven deze issues de label `restricted` in plaats daarvan, en lieten ze zichtbaar blijven. |

Mensen worden in Trac alleen gekend via gebruikersnaam (of via naam en e-mailadres, voor tickets van mensen
die niet waren ingelogd); de import kan hun namen of e-mailadressen niet lezen. Match ze met
bestaande accounts in de wizard waar nodig.

Niet geïmporteerd: CC, versie, andere aangepaste velden, tijdsregistratie, wijzigingen van reacties, de
geschiedenis van de omschrijving, en de wiki en repositorybrowser.

**Beperkingen op snelheid.** Trac heeft er geen. Een import maakt drie aanvragen per ticket (het ticket, zijn
bijlagen en zijn wijzigingslog), plus één per bijlage.

#### Bugzilla {#bugzilla}

De Bugzilla-import leest de bugs van één Bugzilla **product** via Bugzilla's REST API
(Bugzilla 5.0 en nieuer), met hetzelfde vierstaps-wizard.

1. **Verbinding.** Het adres van je Bugzilla, inclusief de pad (bijvoorbeeld
   `https://bugzilla.example.org`); een link naar een bug (`…/show_bug.cgi?id=12`) werkt ook. De API is
   te vinden onder `/rest` of, waar de webserver dat niet herschrijft, `/rest.cgi`.
   - Je **API-sleutel** (*Instellingen → API-sleutels*), met het loginveld leeg gelaten.
   - Of je login en wachtwoord.
   - Openbare producten kunnen worden gelezen zonder in te loggen.
   Bugzilla neemt deze op in de headers van zijn eigen (`X-BUGZILLA-API-KEY`, of `X-BUGZILLA-LOGIN` en
   `X-BUGZILLA-PASSWORD`), die BuggyWuggy alleen naar Bugzilla zelf stuurt. Het account hoeft
   alleen de bugs van het product te kunnen zien; de importer verandert nooit iets in Bugzilla.
2. **Project.** Zoek naar een deel van de productnaam. Voor een nieuw BuggyWuggy-project wordt een naam voorgesteld, en een sleutel gemaakt daaruit.
3. **Toewijzing.** De wizard toont de bug **type** als `type:defect` (voor Bugzilla 5.2, die geen types heeft: `type:enhancement` voor bugs met ernst *enhancement*), de **prioriteit** als
   `priority/P1`, de **ernst** als `severity/critical` en de **component** als
   `component/Backend`; **trefwoorden** zijn labels. `defect` wordt voorgesteld als *Bug*, `enhancement` als
   *Feature*, P1 tot P5 als *Highest* tot *Lowest*.
4. **Start** werkt hetzelfde als voor Forgejo.

Wat wordt geïmporteerd:

| Bugzilla | BuggyWuggy |
|---|---|
| Samenvatting, melder, toegewezene, vervaldatum, aangemaakt, gewijzigd | De zelfde velden |
| Comment 0 | De omschrijving |
| Status, oplossing | Open of gesloten (de statussen die Bugzilla als open of niet open markeert); *WONTFIX*, *INVALID*, *WORKSFORME* en dergelijke stellen *Won't Fix*, een duplicaat *Duplicate*. De tijd waarop het gesloten was komt uit de activiteit. |
| Type, prioriteit, ernst, component, trefwoorden | Zoals in de wizard is toegewezen |
| Doelstelling milestone | De versie; inactieve milestones zijn vrijgegeven |
| Andere reacties | Reacties. **Privéreacties worden niet geïmporteerd**: ze zouden zichtbaar worden voor iedereen die het project kan bekijken. |
| Activiteit (samenvatting, type, prioriteit, ernst, component, trefwoorden, toegewezene, doelstelling milestone, vervaldatum, status) | Geschiedenis met de originele auteur en datum |
| Afhankelijk van / blokkeert | Afhankelijkheden. Bugs van andere producten worden gevonden wanneer dat product eerder is geïmporteerd. |
| Duplicaat van | Een *Duplicate*-koppeling |
| Zie ook (bugs van dezelfde Bugzilla) | Een *Relates*-koppeling |
| Bijlagen | Bijlagen, behalve verouderde en privé bijlagen; "bijlage 12" in een tekst verwijst naar de kopie |
| Bugs in groepen | **Afgeschermd issues**, met de melder als kijker; de toegewezene ziet een afgeschermd issue op alle geval, evenals iedereen met *Afgeschermd issues bekijken* in het project. Importen voor BuggyWuggy 3.6 gaven deze issues de label `restricted` in plaats daarvan, en lieten ze zichtbaar blijven. |
| `bug 12` en links naar `…/show_bug.cgi?id=12` | De sleutel van het geïmporteerde issue |

**Tekst.** Bugzilla-reacties zijn platte tekst (Bugzilla 5.2 kan ook Markdown gebruiken, wat behouden blijft).
De import ontsnapt wat Markdown zou lezen als opmaak, dus `*`, `_`, `#` en `<b>` blijven zoals ze zijn getypt; geciteerde regels (`> …`) blijven als citaten, en ingesprongen regels (stacktraces) worden getoond als code.

**Personen.** Bugzilla kent mensen via login, meestal hun e-mailadres. Het deel voor de @
wordt de login van een tijdelijke gebruiker, het adres wordt het e-mailadres, dus de wizard koppelt personen aan bestaande accounts via het e-mailadres.

Niet geïmporteerd: CC, URL, whiteboard, versie, platform, OS, vlaggen, stemmen, tijdregistratie, aangepaste
velden en reactietags.

**Beperkingen op snelheid.** Bugzilla heeft er geen. Een import maakt drie aanvragen per bug (zijn
reacties, activiteit en bijlagen), één per persoon en één per bijlage, plus een pagina van 100
bugs tegelijk.

#### MantisBT {#mantisbt}

De import van MantisBT leest de issues van één MantisBT **project** via de REST API van MantisBT
(MantisBT 2.0 en nieuer; MantisBT 1.x heeft alleen SOAP en kan niet worden gelezen), met hetzelfde vierstaps
wizard.

1. **Verbinding.** Het adres van je MantisBT, inclusief de pad (bijvoorbeeld
   `https://mantis.example.org`); een link naar een issue (`…/view.php?id=12`) werkt ook. De API is
   te vinden onder `/api/rest` of, waar de webserver dat niet herschrijft, `/api/rest/index.php`.
   - Een **API token** (*Mijn account → API tokens*). Het account hoeft alleen de issues van het project te kunnen zien;
     de importer verandert nooit iets in MantisBT.
   - Zonder token wordt alleen wat anonieme gebruikers kunnen zien gelezen, indien je MantisBT anonieme toegang toestaat.
   Het token wordt verzonden als de `Authorization` header, alleen naar MantisBT zelf.
2. **Project.** Zoek naar een deel van de projectnaam. Subprojecten worden apart gelijst (*Subproject
   van Web Shop*) en geïmporteerd op hun eigen rechte: de issues van een subproject zijn niet onderdeel van de import
   van hun bovenliggend project. Voor een nieuw BuggyWuggy project wordt een naam voorgesteld, en een sleutel gemaakt daaruit.
3. **Toewijzing.** MantisBT heeft geen issue types: de ernst *feature* wordt vermeld als `type:feature`
   (voorgesteld als *Feature*), elke andere ernst als `type:bug` (voorgesteld als *Bug*) plus
   `severity/major` en dergelijke. De **prioriteit** wordt vermeld als `priority/high` (*immediate* en
   *urgent* worden voorgesteld als *Highest*, *high*, *normal* en *low* als *High*, *Medium* en *Low*),
   de **categorie** als `component/Backend`; **labels** zijn labels.
4. **Start** werkt hetzelfde als voor Forgejo.

Wat wordt geïmporteerd:

| MantisBT | BuggyWuggy |
|---|---|
| Samenvatting, melder, toegewezene, vervaldatum, ingediend, bijgewerkt | Dezelfde velden |
| Omschrijving, stappen om te reproduceren, extra informatie | De omschrijving, de laatste twee onder hun eigen koppen |
| Aangepaste velden, platform, OS, OS-versie, productversie, productbuild, reproducerbaarheid | Een tabel aan het einde van de omschrijving (alleen de velden die zijn ingevuld) |
| Status, oplossing | Gesloten vanuit *opgelost*; *duplicate* stelt *Duplicate*, *won't fix*, *unable to reproduce*, *not fixable*, *no change required* en *suspended* stelt *Won't Fix*. De tijd waarop het gesloten was komt uit de geschiedenis. |
| Ernst, prioriteit, categorie, labels | Zoals in de wizard is toegewezen |
| Vastgelegd in versie, anders doelversie | De versie; uitgegeven en verouderde versies worden uitgegeven |
| Notities | Reacties, met de tijd van de notitie (tijdregistratie) als bestede tijd. **Privénotities worden niet geïmporteerd**: ze zouden zichtbaar worden voor iedereen die het issue kan zien. |
| Privéissues | **Afgeschermd issues**, met de melder als kijker; de toegewezene ziet een afgeschermd issue op alle geval, en ook iedereen met *Afgeschermd issues bekijken* in het project |
| Geschiedenis (samenvatting, prioriteit, ernst, categorie, toegewezene, versie, vervaldatum, status) | Geschiedenis met de originele auteur en datum |
| Onderliggend van / bovenliggend van | Een afhankelijkheid: het bovenliggend issue wordt geblokkeerd door het onderliggend issue |
| Dubbele van / heeft dubbele | Een *Duplicate* link |
| Gerelateerd aan | Een *Relates* link |
| Bestanden van het issue en van zijn notities | Bijlagen van het issue |
| `#12` en links naar `…/view.php?id=12` | De sleutel van het geïmporteerde issue. Issues van andere projecten worden gevonden wanneer dat project eerder is geïmporteerd. |

**Tekst.** MantisBT teksten zijn platte tekst. De import ontvlucht wat Markdown zou lezen als
opmaak, dus `*`, `_`, `#` en `<b>` blijven zoals ze zijn getypt; geciteerde lijnen (`> …`) blijven als citaten,
en ingesprongen lijnen (stacktraces) worden weergegeven als code. Een verwijzing naar een notitie (`~45`) blijft tekst.

**Personen.** MantisBT kent personen via hun gebruikersnaam. Een tijdelijke naam krijgt die gebruikersnaam en de echte
naam; MantisBT toont e-mailadressen alleen aan wie die kunnen zien (meestal beheerders),
dus met de token van een beheerder kan de wizard meer personen matchen met bestaande accounts via
e-mailadres.

Niet geïmporteerd: monitors, sponsorships, het vaste vlag, ETA en projectie, en de geschiedenis van labels
en aangepaste velden.

**Beperkingen op snelheid.** MantisBT heeft er geen van eigen. Een import leest de issues 50 tegelijk, daarna
elke issue nogmaals voor zijn notities, geschiedenis en relaties, en elke bijlage.

#### Een hele server {#a-whole-server}

Om alle projecten van een server te verplaatsen, gebruik dan een **servermigratie** in plaats van de wizard per project:
één pagina die alle projecten van de server oplost, ze één voor één importeert en op elk moment (ook na een herlaad, en voor andere beheerders) aangeeft welke projecten klaar zijn, gefaald zijn, wachten of nog niet zijn begonnen. Een fout stopt alleen dat project; probeer het opnieuw wanneer de oorzaak is opgelost.

1. **Beheer → Importeren → Servermigraties → Nieuwe servermigratie.** Kies het type server (elke tracker hierboven), voer het adres en token in (zoals in de wizard van de server) en klik op **Verbinding testen**, dan op **Aanmaken**. *Projecten aanmaken bij import* is standaard aan.
2. **De pagina van de migratie** toont alle projecten van de server, inclusief subprojecten, met per project:
   - de **doel**: een nieuw project, met een voorgesteld sleutel en naam die nog niet in gebruik zijn (bewerk ze in de rij), of een bestaand project;
   - **toegang** van een nieuw project: *Iedereen* (de standaardrollen, zoals voor elk nieuw project) of
     *Alleen eigen mensen* voor een project dat privé was in de bron. Dan krijgt het project de groep *gebruikers* niet in de rol Gebruikers; in plaats daarvan krijgen na elke import de mensen die in het project verschijnen (melder, toegewezene, reagerende) en kunnen inloggen de rol Gebruikers. Voeg anderen later toe onder de projectrollen;
   - de **status**: niet begonnen, wachten (met zijn plaats in de wachtrij), actief, klaar, klaar met waarschuwingen, gefaald of overgeslagen, met de tellers en de log van de laatste import.
3. **Importeer** een project, of kies er meerdere en klik op **Geselecteerde importeren**. Imports worden **één voor één** uitgevoerd in de volgorde waarin je ze hebt gestart, ook als je de pagina verlaat; na een herstart van BuggyWuggy gaat de wachtrij verder, en een import die actief was eindigt als gefaald: **Opnieuw** voert het één keer opnieuw uit en voegt alleen wat ontbreekt toe. **Overslaan** markeert projecten die je niet wilt.
4. **De toewijzing** (tabblad *Toewijzing*) is gedeeld door alle projecten van de migratie en wordt opgevuld terwijl je doorgaat: de labels die een import tegenkomt krijgen de suggestie van de wizard (`type:bug` → issue type Bug,
   `priority/high` → prioriteit Hoog, `component/…` → component), en de mensen van de bron
   worden één keer gematcht (via e-mailadres, anders als tijdelijke namen) en daarna gebruikt voor elk volgend project, zodat niemand een tweede tijdelijke naam krijgt. Veranderingen gelden voor de volgende imports; wat is geïmporteerd blijft zoals het was.
5. **Verwijzingen bijwerken.** Een verwijzing naar een issue van een project dat nog niet is geïmporteerd wordt een link naar de bron, en een link of afhankelijkheid van het wachtend. **Verwijzingen bijwerken**
   verandert die links in links naar de geïmporteerde issues en maakt de wachtende links en
   afhankelijkheden, zonder de bron opnieuw te lezen. Gebruik het wanneer het laatste project klaar is (de pagina laat zien hoeveel links wachten), of ertussenin.
6. **Migratie afronden** wanneer je klaar bent: de pagina blijft als een record, alleen-lezen.

**Het token van een migratie** wordt bewaard, versleuteld met de [import sleutel](#keys-for-secrets), zodat imports kunnen lopen terwijl je er niet bent. Het wordt verwijderd na 24 uur zonder gebruik en wanneer de
migratie is afgerond of verwijderd; de pagina vraagt het dan opnieuw. Verwijderen van een migratie verwijdert nooit de projecten die ze heeft geïmporteerd.

#### Vooruitgang, statusregel en log {#progress-status-line-and-log}

Tijdens een import tonen **alle beheerpagina's een statusregel** met de vooruitgang en
wat er gebeurt, bijvoorbeeld *Issue 12 van 140: #456*, of *Wachten op het tariefslimiet van api.github.com
tot 14:05*. De eigen pagina van de import bevat de tellers, een **Import afbreken** knop en de log.

De log kan worden gedownload als een tekstbestand met **Log downloaden** op de importpagina
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Elke logregel wordt ook geschreven naar de
toepassingslog, onder de logger `org.buggywuggy.import`, dus met systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Niemand ontvangt e-mail over geïmporteerde issues. Datums zijn de originele; de historie-tekst
*Geïmporteerd van* heeft de datum en auteur van de import.

**Opnieuw uitvoeren.** **Opnieuw uitvoeren** op de importpagina herhaalt het met dezelfde instellingen. Issues
die eerder zijn geïmporteerd worden niet opnieuw geïmporteerd (ook niet als ze in de bron zijn gewijzigd); alleen
hun nieuwe reacties worden toegevoegd, en nieuwe issues worden geïmporteerd. Als enkele issues zijn mislukt, eindigt de import als *Mislukt* met een waarschuwing per issue; opnieuw uitvoeren importeert alleen die. Issues van een
verwijderd project worden als niet geïmporteerd beschouwd.

**Het toegangstoken van een wizard wordt nooit opgeslagen**: niet in de database en niet in de log.
BuggyWuggy houdt het in het geheugen voor 24 uur, dus **Opnieuw uitvoeren** werkt zonder het te hoeven typen; na een
herstart wordt het opnieuw gevraagd. Een [server migratie](#a-whole-server) houdt het token
versleuteld, maximaal 24 uur zonder gebruik.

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

BuggyWuggy is open source software, maar het ontwikkelen en ondersteunen ervan kost tijd. Organisaties kunnen het ondersteunen met een optionele jaarlijkse donatie via
[Open Collective](https://opencollective.com/buggywuggy), die een openbaar boekhoudingssysteem houdt van wat binnenkomt en waarvoor het wordt gebruikt, en de ontvangstbewijzen verstuurt. Een donatie komt met een *donatiecode* voor een jaar. Onder het aanmeldveld staat **Steun de verdere ontwikkeling van BuggyWuggy** om aan te geven of deze installatie het project ondersteunt:

- *Nog niet ondersteunend — Word een BuggyWuggy supporter!* als nooit een donatiecode is ingevuld;
- *Actieve supporter — Dankjewel voor het ondersteunen van BuggyWuggy!* terwijl de donatiecode geldig is, met de naam van de organisatie als deze met de donatie is gegeven (alleen op de aanmeldpagina van deze installatie, nooit in een openbare lijst);
- *Ondersteuning verlopen — Vernieuw je jaarlijkse bijdrage om het ondersteunen van BuggyWuggy te blijven voortzetten.* als alle donatiecodes verlopen zijn.

*Klik hier voor meer informatie* legt uit waarom donaties belangrijk zijn. De link leidt, na inloggen als beheerder, naar **Beheer → Donatie** (de beheerpagina's tonen dezelfde aanvraag zolang er geen geldige donatiecode is):

1. Kies het land (typ om te zoeken) en het aantal gebruikers (standaard het aantal actieve accounts). De voorgestelde bijdrage is 7 € per gebruiker per maand in Nederland, en elders in verhouding tot de prijs van een Big Mac daar (The Economist's Big Mac index, ingebouwd in BuggyWuggy, nieuwste onderzoek). De pagina toont het jaarlijkse bedrag in de lokale valuta en in euro's, de valuta van de collectie (omgerekend met de wisselkoersen van het onderzoek). Bedrijf, contact, e-mail en telefoon zijn optioneel: een donatie kan anoniem zijn.
2. **Doneren via Open Collective** geeft deze donatie een nieuwe geheime *uitdaging* en een openbare *referentie* die daaruit wordt afgeleid (zoals `D-4RTA-P0ZC-7K2D-QX9M`), en opent de donatiesite
(`BUGGYWUGGY_DONATION_SITE`, `/start`), die dit doorgeeft aan Open Collective met het bedrag, een jaarlijkse interval en de referentie als tag. Betaal daar, als gast of *incognito* als je dat wilt; een herhalende jaarlijkse bijdrage vernieuwt zichzelf.
3. Open Collective stuurt de browser terug (via de `/done` van de donatiesite) naar deze pagina.
   Daarvoor kan het *Wees voorzichtig … je aanvraag wordt momenteel doorgestuurd naar donate.buggywuggy.org* tonen: Open Collective vraagt dit van elke site die niet op hun eigen lijst van vertrouwde sites staat; als dat het geval is, kies dan **Doorgaan**.
   Zodra de donatie is betaald, tekent de donatieafdeling van het project een code voor de referentie en plaatst deze op de donatiesite (`/codes/<reference>`). BuggyWuggy haalt het zelf op: direct wanneer de browser terugkeert, elke paar minuten in de uren daarna, en dan dagelijks gedurende 30 dagen. **Nu controleren** haalt het direct op. De code is geldig voor een jaar.
4. **Herstel**: vanaf een maand voor het einde van de code, zoekt BuggyWuggy dagelijks naar een nieuwe code van dezelfde referentie (een herhalende bijdrage). Als er er geen is gekomen twee weken voor het einde, stuurt het de beheerders eenmaal een e-mail.

BuggyWuggy communiceert met de donatiesite alleen voor een donatie die een beheerder heeft gestart, en alleen terwijl het op zijn code wacht; het stuurt niets anders dan de referentie. De uitdaging verlaat de installatie alleen als bewijs in feedbacke-mails: de referentie is openbaar, maar alleen de installatie die de uitdaging bevat kan aantonen dat een code van haar is.

**De manuele route**, wanneer deze installatie geen internetverbinding kan maken of
`BUGGYWUGGY_DONATION_CODE_FETCH` is `false`: de pagina toont de referentie en de Open Collective link om op een andere computer te openen. Zodra het is betaald, open
`https://donate.buggywuggy.org/codes/<reference>` daar (of stuur de referentie naar
sales@buggywuggy.org), en plak de code onder **Donatiecode invullen**. Codes van voorafgaande aanvragen voor citaten van vóór Open Collective (`BWL1-…`) kunnen daar ook worden ingevuld.

**Logboekregistratie**: elk stapje van een donatie wordt door `org.buggywuggy.license.donation` met zijn
referentie gelogd: de start URL, de volledige adres waar de browser terugkeerde (wat Open Collective toevoegde), en elke ophaling van de code met zijn URL, status en uitkomst. Met die logger op
`DEBUG`, toont de donatiesite elk adres vooraf, voor testen.

Zolang een donatiecode geldig is, kan elke gebruiker feedback sturen naar feedback@buggywuggy.org met **Help → Feedback versturen** (zie de gebruikersgids). De e-mail gaat via BuggyWuggys eigen e-mailserver, met Reply-To ingesteld op de e-mailadres van de gebruiker. Het bevat de naam van de gebruiker, gebruikersnaam en e-mailadres, het bedrijf van de donatie (als gegeven), het adres en versie van deze installatie, en de uitdaging en donatiecode, in de tekst en in de headers
`X-BuggyWuggy-Donor-Challenge` en `X-BuggyWuggy-Donor-Code`. Header `X-BuggyWuggy-Feedback`
is `compliment`, `bug` of `feature`. De gedeelde account van een demo installatie kan geen feedback sturen.

**Support en training** zijn niet gekoppeld aan donaties: ze worden aangeboden door Coderial BV, de commerciële partij achter BuggyWuggy. Elke gebruiker kan hierom vragen met
**Help → Support en training**, gemaild naar `BUGGYWUGGY_SUPPORT_ADDRESS`.

De uitleg op de loginpagina bevat de xkcd strip 2347 "Dependency" van Randall Munroe,
licentie CC BY-NC 2.5 en wordt getoond met die toewijzing. Het is geen onderdeel van BuggyWuggy:
na de eerste start, downloadt BuggyWuggy het een keer van imgs.xkcd.com naar
`<data directory>/cache/xkcd/` en serveert het zelf, zodat bezoekers nooit contact opnemen met xkcd.com. Wanneer
de download mislukt (geen internettoegang), probeert het opnieuw een keer per dag en toont de loginpagina alleen
de toewijzing tijdelijk. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` schakelt de download uit.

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
  [sleutels voor geheimen](#keys-for-secrets) in `secrets/` (tenzij je ze als variabelen geeft). De
  `cache`-map hoeft niet gedeback-upped te worden: BuggyWuggy downloadt de inhoud opnieuw wanneer deze
  ontbreekt. Met [bijlagen in objectopslag](#attachment-storage), bevinden de bijlagen zich in de bucket in plaats daarvan.

De sleutels beschermen de geheimen in de database: houd back-ups van de `secrets`-map (of van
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
gewijzigd, dus een gewone kopie is veilig terwijl BuggyWuggy draait. Back-up de database **eerst** en de
bestanden daarna; dan heeft elke bijlage in de back-up van de database zijn bestand:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Herstel de bestanden naar de data-map voor het starten van BuggyWuggy, eigendom van de
`buggywuggy` gebruiker. Bestanden die in de kopie zijn maar niet langer in de database staan, doen geen schade.

Met [bijlagen in objectopslag](#attachment-storage), back-up de bucket (of het deel
onder de voorvoegsel) op dezelfde manier, na de database: schakel versiebeheer van de bucket in, of
kopieer het naar een andere bucket of naar de schijf. Objecten worden ook alleen ooit toegevoegd of verwijderd:

```sh
aws s3 sync s3://acme-buggywuggy/attachments/ /backup/buggywuggy-files/
```

Test je herstelprocedures regelmatig.

### Vanuit de webinterface {#from-the-web-interface}

**Beheer → Backup** maakt en herstelt een volledige backup zonder shell-toegang: om BuggyWuggy naar een andere server te verplaatsen, om een testkopie van de productieomgeving te maken of om terug te gaan na een fout. Voor geplande back-ups gebruik je `pg_dump` en een kopie van de data-map zoals hierboven beschreven.

**Backup van de gegevens** downloadt `buggywuggy-<host>-<date>.zip` terwijl BuggyWuggy doorgaat met het draaien. Het bevat:

- `database/<table>.copy`: elke tabel, gelezen in één consistente snapshot, in het `COPY` formaat van PostgreSQL; BuggyWuggy heeft geen `pg_dump` nodig voor dit bestand. Login-sessies worden uitgesloten.
- `attachments/`: elke bijlage van die snapshot.
- `manifest.json`, geschreven als laatste: de versie van BuggyWuggy en van de database, of het een demo-installatie is, wie de backup heeft gemaakt en wanneer, een SHA-256 controleomvang van elk ander bestand, en een SHA-256 hash van elk [sleutel voor geheimen](#keys-for-secrets) (niet de sleutels zelf). Een onderbroken download heeft geen manifest en kan niet worden hersteld.

Onder de knop, *Sleutels voor geheimen* lijst de sleutels (tweestapsverificatie, webhooks, AI-server, bijlageopslag en importen) en waar elk vandaan komt: *Omgevingsvariabele*, *Bestand (…_FILE)* of *Geheimenmap*, met de variabele of het bestand. De sleutels zelf worden nooit getoond en zijn niet in de backup: bewaar ze apart.

Het zip-bestand bevat elke wachtwoordhash, e-mailadres en afgeschermd issue: bewaar het net zo veilig als de server.

**Gegevens terugzetten** vraagt om zo'n zip en controleert alles ervan voor het eerste veranderingen toepast: het formaat, elke controleomvang, dat de backup niet van een nieuwere BuggyWuggy is (een backup van een oudere versie wordt bijgewerkt via de normale migraties), dat een demo-backup naar een demo-installatie gaat en een normale naar een normale installatie, en dat er genoeg schijfruimte is. De pagina zegt dan wat de backup bevat en wat er met tweestapsverificatie en webhooks gebeurt:

- **Dezelfde sleutels** (altijd wanneer je herstelt op de server die de backup heeft gemaakt): iedereen behoudt hun tweestapsverificatie, webhooks behouden hun geheimen, en de AI-server behoudt zijn API-sleutel. Alles is zoals het was op het moment van de backup.
- **Andere sleutels** (een andere server): tweestapsverificatie wordt gereset (gebruikers stellen het opnieuw in bij hun volgende login), webhooks worden uitgeschakeld zonder geheim, en de API-sleutel van de AI-server wordt verwijderd (voer het opnieuw in onder **Beheer → AI-server**; backups van BuggyWuggy 3.2.3 en ouder registreren deze sleutel niet, en dan blijft de API-sleutel behouden). Om dit te voorkomen, geef de nieuwe server de sleutels van de oude server al voor het herstellen, met BuggyWuggy gestopt: kopieer de `secrets` map, of gebruik `secrets export` (zie [Sleutels voor geheimen](#keys-for-secrets)).

Na een herstel blijft BuggyWuggy zijn eigen sleutels controleren bij het opstarten, niet die van de backup.

Om te bevestigen, typ `RESTORE` en je wachtwoord (en de code van je tweede factor als je die hebt; beheerders die inloggen met single sign-on moeten binnen de afgelopen 15 minuten zijn ingelogd). Tijdens het herstellen toont elke pagina zijn voortgang en antwoordt de API 503; achtergrondtaken pauzeren. BuggyWuggy laadt de backup eerst in een aparte schema `bw_restore`, werkt het daar bij, slaat de bijlagen van de backup vervolgens naast de huidige op (met de al bestaande overslaan), en vervangt daarna alle gegevens in één transactie. Pas daarna verwijdert het de bijlagen die alleen in de vervangen gegevens voorkwamen. Als iets misgaat, blijven de gegevens en bijlagen zoals ze waren. Mails, meldingen en webhook-aanroepen die nog in de backup stonden, worden niet verzonden. Daarna wordt iedereen uitgelogd en logt iedereen in met de accounts van de backup.

**Bestaande bijlagen controleren met SHA-256.** Een bijlage die al opgeslagen is met de grootte van het bestand van de backup wordt beschouwd als dat bestand: zijn naam is een willekeurige sleutel die nooit voor andere inhoud wordt gebruikt. Een bestand dat beschadigd is zonder de grootte te veranderen (een defecte schijf, een half overschreven blok) blijft dan beschadigd. Markeer *Bestaande bijlagen controleren met SHA-256* om elk dergelijk bestand te lezen, te vergelijken met de controleomvang in de backup en een beschadigd bestand te vervangen met de kopie van de backup. Het herstel duurt dan langer: alle bijlagen worden één keer gelezen, vanuit de bucket met [S3](#attachment-storage). De laatste herstel op de pagina zegt hoeveel bestanden vervangen zijn.

**Waar de upload wacht.** Het geüploade zip-bestand wordt in `<data directory>/restore/` gehouden totdat het herstel begint of je een ander bestand kiest. Bij [bijlagen in S3](#attachment-storage) wordt het ook opgeslagen in de bucket, onder `restore/` (`BUGGYWUGGY_S3_RESTORE_PREFIX`), met een werkende kopie in de tijdelijke map: op een platform zonder een blijvende schijf is geen volume nodig voor het. Een nieuwe upload verwijdert de vorige.

- de databasegebruiker kan een schema aanmaken in de database (hij is de eigenaar, zoals beschreven in
  [Preparing the database](#preparing-the-database)); de controle zegt dit wanneer het niet mag;
- vrije schijfruimte voor het geüploade zipbestand (in de data-map, of met S3 in de tijdelijke
  map) en, wanneer bijlagen opgeslagen worden in de data-map, voor de bijlagen van de
  back-up, die naast de huidige bijlagen worden opgeslagen;
- een reverse proxy die het uploaden van het zipbestand toestaat: de sjablonen in
  [docs/reverse-proxy](../../reverse-proxy/) staan voor elke grootte en een uur voor `/api/v1/admin/restore`
  alleen. Pas je eigen proxyconfiguratie op dezelfde manier aan.

Alleen beheerders (*Administer BuggyWuggy*) kunnen een back-up maken of herstellen. De laatste herstelactie wordt weergegeven op de pagina en geschreven naar de serverlog.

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
| `/actuator/health/liveness` | `UP` terwijl de toepassing zelf draait, ook wanneer de database niet beschikbaar is: voor een liveness probe, zodat een database storing de toepassing niet opnieuw start. |
| `/actuator/health/readiness` | `UP` wanneer de toepassing is gestart en haar database antwoordt: voor een readiness probe. |
| `/actuator/info` | Basisinformatie over de toepassing. |
| `/api/docs` | Interactieve API-documentatie. |
| `/api/openapi` | De OpenAPI-beschrijving van de REST API, voor het genereren van API-clients. |

De toepassing logt naar standaarduitvoer. Met systemd, bekijk het met `journalctl -u buggywuggy`.

## Probleemoplossing {#troubleshooting}

**De toepassing start niet: "Connection refused" of "password authentication failed".**
Controleer `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` en `BUGGYWUGGY_DB_PASSWORD`, en controleer of
PostgreSQL verbindingen accepteert vanaf deze host (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Schakel de extensie één keer in als supergebruiker (zie [Preparing the database](#preparing-the-database))
en start opnieuw.

**"BuggyWuggy start niet: een sleutel voor geheimen in de database ontbreekt of is verkeerd".**
Een sleutel die geheimen in de database versleutelde, is verdwenen, of een andere sleutel is gegeven (bijvoorbeeld
na een verplaatsing naar nieuwe hardware of naar Kubernetes, of een verloren data-directory). Geef de oorspronkelijke sleutel
terug; het bericht noemt de variabele en het bestand waarin het gezocht heeft. Laat BuggyWuggy geen
nieuwe aanmaken: zie [Keys for secrets](#keys-for-secrets), ook voor wat je moet doen als de sleutel echt
verloren is.

**"Er is geen sleutel … BUGGYWUGGY_SECRETS_GENERATE is false".**
Een nieuwe installatie zonder sleutels: genereer ze met `java -jar buggywuggy.jar secrets generate`
en geef ze zoals beschreven in [Keys for secrets](#keys-for-secrets).

**Op Kubernetes: "Invalid value '${BUGGYWUGGY_PORT:8080}' for configuration property 'server.port'".**
Kubernetes geeft elke pod variabelen voor elke Service in zijn namespace; voor een Service genaamd
`buggywuggy` is er één van hen `BUGGYWUGGY_PORT=tcp://…`, die BuggyWuggy leest als zijn poort. Stel
`enableServiceLinks: false` in de pod specificatie in, zoals de [voorbeelden](#running-on-kubernetes) doen.

**Er komen geen e-mails aan.**
Open **Beheer → E-mail**. Als het zegt dat het verzenden van e-mails niet is geconfigureerd, stel
`buggywuggy.mail.host` in en herstart. Anders gebruik **Testmail versturen**: een foutbericht van de
e-mailserver wordt direct weergegeven. E-mails die herhaaldelijk zijn mislukt, worden vermeld met hun fout en
kunnen opnieuw worden verzonden. Controleer ook of gebruikers een e-mailadres hebben, hun meldingen
niet hebben uitgeschakeld in hun profiel, en onthoud dat e-mails worden gecombineerd en na een minuut stilte worden verzonden.

**Het logbestand zegt "a template could not be written".**
BuggyWuggy heeft geen configuratiebestand gevonden en kan er geen aanmaken op de locatie in het bericht.
Dit is onschadelijk: het start met de ingebouwde standaardwaarden en de omgevingsvariabelen. Maak
het bestand zelf aan met `java -jar buggywuggy.jar config-template`, zie
[Configuration file](#configuration-file).

**Mijn wijzigingen in het configuratiebestand hebben geen effect.**
Controleer op **Beheer → E-mail** welk configuratiebestand wordt gebruikt, dat je de `#`
voor de instelling *en* voor de sleutels hierboven hebt verwijderd, dat de inspringing onveranderd is,
en dat je BuggyWuggy hebt herstart. Controleer ook of de instelling ook als omgevingsvariabele is ingesteld
(voor systemd in `/etc/buggywuggy/buggywuggy.env`).

**Een import mislukt met "The server refused the access token" of "may not read".**
De token is verkeerd, verlopen of heeft geen leesrechten voor opslagplaatsen of issues. Maak een nieuwe aan in
Forgejo onder *Instellingen → Toepassingen*, op GitHub onder *Instellingen → Developer settings*, of in
GitLab onder *Voorkeuren → Access tokens* (scope `read_api`). Voor Jira Cloud, voer het
e-mailadres van het account in dat de API token bezit; voor een Jira persoonlijke toegangstoken, laat het gebruikersnaam leeg. Redmine negeert API-sleutels, en gebruikersnamen en wachtwoorden, totdat een beheerder *Enable REST web service* inschakelt (*Beheer → Instellingen → API*). Trac antwoordt "No XML-RPC
interface" wanneer het TracXMLRPC plugin ontbreekt of uitgeschakeld is, en "may not read" wanneer de
gebruiker geen XML_RPC rechten heeft. Voor een
privé-opslagplaats moet de
token gebruiker in staat zijn om de opslagplaats te zien; voor een GitHub organisatie die dat vereist, moet de
token ook goedgekeurd zijn (of geautoriseerd met SSO) door de organisatie.

**Een import lijkt te blijven steken.**
Kijk naar de statusregel: het wacht waarschijnlijk op de rate limit van de bron, en zegt tot wanneer.
Imports van GitHub wachten maximaal een uur per keer. Het logbestand op de importpagina, of
`journalctl -u buggywuggy`, laat zien wat het laatst deed.

**Bijlagen van een GitHub import zijn niet gekopieerd.**
GitHub geeft alleen de bestanden van privé-opslagplaatsen aan een ingelogde browser. De teksten behouden
de links naar de originele bestanden; het logbestand vermeldt elk bestand dat niet is gekopieerd.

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

**Gebruikers worden direct uitgelogd achter HTTPS, of kunnen niet inloggen via plain HTTP.**
`BUGGYWUGGY_SECURE_COOKIES=true` werkt alleen via HTTPS. Gebruik `false` voor testinstallaties via plain-HTTP.
