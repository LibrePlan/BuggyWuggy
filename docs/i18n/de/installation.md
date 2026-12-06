<!-- source: installation.md 55855674c14b3a88d476f2e4c7f8719da6fb1431 machine -->
# BuggyWuggy-Installationsanleitung {#buggywuggy-installation-guide}

Diese Anleitung erklärt, wie Sie einen BuggyWuggy-Server installieren, konfigurieren, ausführen, sichern und aktualisieren.

> **Status:** BuggyWuggy befindet sich in der frühen Entwicklung. Es ist gut für das Ausprobieren und für kleine
> interne Verwendung. Veröffentlichte Versionen befinden sich auf der
> [Veröffentlichungsseite auf GitHub](https://github.com/LibrePlan/BuggyWuggy/releases); Sie können es auch
> aus der Quelle bauen. Die Verwaltung erfolgt teilweise über die REST-API (siehe
> [Verwaltung](#administration)).

## Inhaltsverzeichnis {#contents}

1. [Übersicht](#overview)
2. [Voraussetzungen](#requirements)
3. [Datenbank vorbereiten](#preparing-the-database)
4. [BuggyWuggy herunterladen](#getting-buggywuggy)
   - [Eine Version herunterladen](#downloading-a-release)
   - [Aus der Quelle bauen](#building-from-source)
5. [Konfiguration](#configuration)
   - [Speicherung von Anlagen](#attachment-storage)
     - [Anlagen manuell verschieben](#moving-attachments-by-hand)
   - [E-Mail](#e-mail)
   - [Vorgänge aus E-Mail](#issues-from-e-mail)
   - [Zwei-Faktor-Login](#two-factor-login)
   - [Schlüssel für Geheimnisse](#keys-for-secrets)
   - [Single Sign-on](#single-sign-on)
6. [BuggyWuggy starten](#running-buggywuggy)
7. [Erste Schritte](#first-time-setup)
8. [Als Dienst starten (systemd)](#running-as-a-service-systemd)
9. [HTTPS mit einem Reverse Proxy](#https-with-a-reverse-proxy)
10. [In einem Container laufen lassen](#running-in-a-container)
    - [Auf Kubernetes laufen lassen](#running-on-kubernetes)
11. [Verwaltung](#administration)
    - [Speicher](#storage)
    - [Sprachen](#languages)
    - [Von anderen Trackern importieren](#importing-from-other-trackers)
    - [Beispielprojekte](#example-projects)
    - [Spenden](#donation)
12. [Sicherung und Wiederherstellung](#backup-and-restore)
13. [Aktualisierung](#upgrading)
    - [Automatische Bereitstellung auf einem Testserver](#automatic-deployment-to-a-test-server)
14. [Überwachung](#monitoring)
15. [Fehlerbehebung](#troubleshooting)

## Übersicht {#overview}

BuggyWuggy ist eine einzelne Java-Anwendung (eine `.jar` Datei), die sowohl den Server als auch
die Web-Oberfläche enthält. Sie speichert ihre Daten in PostgreSQL und die Dateien, die
an Vorgängen angehängt sind, in einem Datenverzeichnis auf der Festplatte. Sie benötigt keine
anderen Dienste: keine Suchmaschine, keine Nachrichtenwarteschlange und keinen Cache.

```
 Browser ──HTTPS──> reverse proxy (nginx, Apache, Caddy …) ──HTTP──> BuggyWuggy (:8080) ──> PostgreSQL
```

- Das Datenbankschema wird automatisch erstellt und bei Bedarf aktualisiert, wenn die Anwendung gestartet wird.
- Die Suche nutzt die integrierte Volltextsuche von PostgreSQL. Es gibt keinen separaten Index, der neu erstellt werden muss.
- Login-Sitzungen werden in PostgreSQL gespeichert. Ein Neustart loggt Benutzer nicht aus, und mehrere
  Instanzen können eine gemeinsame Datenbank verwenden.

## Anforderungen {#requirements}

| Komponente | Version | Hinweise |
|---|---|---|
| Java | 25 | Nur ein Java-Runtime-System ist erforderlich, um BuggyWuggy *zu starten*; das Erstellen benötigt auch die JDK. |
| PostgreSQL | 16 oder neuer | Die `pg_trgm`-Erweiterung muss verfügbar sein (sie ist Teil der Standard-PostgreSQL-Pakete). |
| Betriebssystem | Jedes, das Java 25 ausführt | Diese Anweisungen verwenden Linux. |
| Speicher | 1 GB RAM für die Anwendung | Mehr für große Installationen. |

Um aus der Quelle **zu bauen**, benötigen Sie auch Git und Internetzugang. Maven und Node.js müssen nicht installiert sein: der enthaltene Maven-Wrapper (`./mvnw`) lädt Maven herunter, und der Bau lädt seine eigene Kopie von Node.js für die Web-Oberfläche herunter.

## Die Datenbank vorbereiten {#preparing-the-database}

Erstellen Sie einen Datenbankbenutzer und eine von diesem Benutzer besitzene Datenbank. Wählen Sie Ihr eigenes Passwort:

```sh
sudo -u postgres psql -c "create role buggywuggy login password 'choose-a-strong-password'"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
```

BuggyWuggy erstellt alle Tabellen selbst beim ersten Start. Es aktiviert auch die `pg_trgm` Erweiterung.
Wenn der Datenbankbenutzer nicht erlaubt ist, Erweiterungen zu erstellen, aktivieren Sie sie einmal als Superuser:

```sh
sudo -u postgres psql -d buggywuggy -c "create extension if not exists pg_trgm"
```

### Mit Docker ausprobieren {#trying-it-out-with-docker}

Für einen schnellen Test können Sie PostgreSQL stattdessen mit Docker starten. Das Repository enthält ein
`compose.yaml`, das PostgreSQL 16 mit Benutzer, Passwort und Datenbank alle auf
`buggywuggy` startet:

```sh
docker compose up -d
```

Verwenden Sie diese Standardanmeldeinformationen nicht in der Produktion.

## BuggyWuggy herunterladen {#getting-buggywuggy}

BuggyWuggy ist eine einzelne Datei, `buggywuggy.jar`. Laden Sie sie von einer Veröffentlichung herunter oder bauen Sie sie selbst.

### Herunterladen einer Version {#downloading-a-release}

Jede Version wird auf der
[releases Seite auf GitHub](https://github.com/LibrePlan/BuggyWuggy/releases) veröffentlicht. Eine Version enthält:

| Datei | Inhalt |
|---|---|
| `buggywuggy-<version>.jar` | BuggyWuggy selbst: Server und Web-Oberfläche. |
| `buggywuggy-<version>.jar.sha256` | Die SHA-256 Prüfsumme der jar-Datei. |
| `buggywuggy-<version>-server.cdx.json`, `buggywuggy-<version>-web.cdx.json` | Die SBOMs (CycloneDX): die Bibliotheken im Server und der Web-Oberfläche. |

Laden Sie die jar-Datei und ihre Prüfsumme herunter, überprüfen Sie die jar-Datei und installieren Sie sie unter ihrem üblichen Namen:

```sh
sha256sum -c buggywuggy-<version>.jar.sha256
sudo install -D -m 644 buggywuggy-<version>.jar /opt/buggywuggy/buggywuggy.jar
```

Jede Version wird aus ihrem Versionstag (`v<version>`) im Repository erstellt und getestet, daher ist ihr
Quellcode dieser Tag.

### Aus der Quelle bauen {#building-from-source}

```sh
git clone <repository-url> buggywuggy
cd buggywuggy
./mvnw package -DskipTests
```

Das Ergebnis ist eine einzelne Datei: `server/target/buggywuggy.jar`. Kopieren Sie sie auf den Server, beispielsweise nach `/opt/buggywuggy/buggywuggy.jar`.

Das Ausführen der Tests (`./mvnw package` ohne `-DskipTests`) benötigt auch Docker, da die Tests ihren eigenen PostgreSQL-Container starten. Siehe die README-Datei für das Ausführen von Tests ohne Docker.

## Konfiguration {#configuration}

BuggyWuggy wird mit Umgebungsvariablen oder einer [Konfigurationsdatei](#configuration-file) konfiguriert:

| Variable | Standard | Beschreibung |
|---|---|---|
| `BUGGYWUGGY_DB_URL` | `jdbc:postgresql://localhost:5432/buggywuggy` | JDBC-URL der Datenbank. |
| `BUGGYWUGGY_DB_USER` | `buggywuggy` | Datenbankbenutzer. |
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` | Datenbankpasswort. **Immer in der Produktion festlegen.** |
| `BUGGYWUGGY_PORT` | `8080` | HTTP-Port, auf dem die Anwendung lauscht. |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | Wie lange eine inaktive Anmeldung gültig bleibt, z. B. `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Auf `true` setzen, wenn Benutzer über HTTPS auf BuggyWuggy zugreifen (empfohlen). Dann wird das Session-Cookie nur über HTTPS gesendet. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(zufällig, in den Log geschrieben)* | Fixer Token für die erste Einrichtung. Nützlich für automatisierte Installationen. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relativ zum Arbeitsverzeichnis) | Verzeichnis für Anlagen, Backup-Dateien, es sei denn, sie werden in [S3](#attachment-storage) gespeichert, und, es sei denn, anders angegeben, die [Schlüssel für Geheimnisse](#keys-for-secrets). Es wird erstellt, wenn es benötigt wird, und muss von BuggyWuggy beschreibbar sein. Verwenden Sie in der Produktion einen absoluten Pfad, z. B. `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | Wo Anlagen gespeichert werden: `file` (im Datenverzeichnis) oder `s3` (in S3-kompatibler Objekt-Speicher); siehe [Anlagen-Speicher](#attachment-storage). |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | Größte Datei, die angehängt werden kann, z. B. `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Größte Gesamtgröße der Dateien in einer Upload-Operation. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Wo Benutzer die Quellcode erhalten, angezeigt unter Hilfe → Über. Die AGPL erfordert, die Quelle der Version anzubieten, die Sie laufen: richten Sie sie auf Ihr eigenes Repository, wenn Sie BuggyWuggy geändert haben. |
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | Die maximale Anzahl von Vorgängen, die eine PDF- oder ODT-Liste von Vorgängen haben kann; siehe [Berichte](#reports). |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | Die maximale Anzahl von Zeiteinträgen, die ein Zeiterfassungsbericht haben kann. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Bei Single Sign-on: wer sich mit einem Passwort anmelden darf (`all`, `system-admins`, `none`); siehe [Single Sign-on](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: jeder Benutzer meldet sich mit einem Code aus einer Authenticator-App an, zusätzlich zum Passwort; siehe [Zwei-Faktor-Anmeldung](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | Der Name, den Authenticator-Apps mit dem Code zeigen, z. B. `BuggyWuggy ACME`, wenn Benutzer mehrere Installationen haben. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY`, `BUGGYWUGGY_STORAGE_KEY` | *(die Dateien in `<data directory>/secrets/`)* | Die Schlüssel für Geheimnisse in der Datenbank, in Base64; siehe [Schlüssel für Geheimnisse](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Erstelle einen fehlenden Schlüssel für Geheimnisse, wenn dadurch nichts verloren geht (neue Installation). Setze auf `false`, wenn der Datenträger nicht beibehalten wird, z. B. auf [Kubernetes](#running-on-kubernetes); BuggyWuggy startet dann nicht ohne die Schlüssel. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Schreibe bei der ersten Start ein [Konfigurationsdateivorlage](#configuration-file), wenn keine vorhanden ist. Setze auf `false` in Containern. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Lade das xkcd-Comic des Spenden-Textes auf der Anmeldeoberfläche einmal von imgs.xkcd.com herunter (siehe [Spenden](#donation)). `false`: BuggyWuggy kontaktiert niemals xkcd.com, und die Anmeldeoberfläche zeigt nur die Attribuierung des Comics. |
| `BUGGYWUGGY_DONATION_SITE` | `https://donate.buggywuggy.org` | Die Spendenseite: ihr `/start` leitet den Browser an Open Collective weiter, und `/codes/<reference>` enthält die unterschriebenen Spendencodes (siehe [Spenden](#donation)). |
| `BUGGYWUGGY_DONATION_CODE_FETCH` | `true` | Lade den Spendencode einer von einem Administrator gestarteten Spende von der Spendenseite selbst herunter. `false`: BuggyWuggy kontaktiert niemals die Spendenseite; geben Sie den Code manuell ein. |
| `BUGGYWUGGY_SUPPORT_ADDRESS` | `sales@coderial.com` | Wo **Hilfe → Support und Schulung** E-Mails für bezahlte Dienstleistungen und Schulungen (Coderial BV) anfordert. |

**Werte aus Dateien (`_FILE`).** Jede `BUGGYWUGGY_…` Variable kann auch als denselben Namen mit `_FILE`: den Pfad einer Datei, die den Wert enthält, wie z. B. ein gemountetes Kubernetes- oder Docker-Geheimnis. Beispiel: `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Ein Zeilenumbruch am Ende der Datei wird ignoriert. Dies hält Passwörter außerhalb der Umgebung des Prozesses und außerhalb von `docker inspect`. Wenn sowohl `BUGGYWUGGY_X` als auch `BUGGYWUGGY_X_FILE` gesetzt sind, wird `BUGGYWUGGY_X` verwendet und der Log warnt; eine `_FILE`, die nicht gelesen werden kann, verhindert den Start von BuggyWuggy; (die eigene `spring.config.import=configtree:/run/secrets/` von Spring Boot funktioniert ebenfalls.)

Da BuggyWuggy eine Spring Boot-Anwendung ist, können auch alle Standard-Einstellungen von Spring Boot als Umgebungsvariable angegeben werden. Eine, die hinter einem Reverse Proxy nützlich ist:

| Variable | Empfohlener Wert | Beschreibung |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Vertraue den `X-Forwarded-*`-Header Ihres Reverse Proxys, damit die Anwendung das ursprüngliche Schema (HTTPS) und den Host kennt. Setzen Sie dies nur, wenn BuggyWuggy **nur** über den Proxy erreichbar ist. |

Login-Schutz ist integriert: nach 5 fehlgeschlagenen Anmeldeversuchen für denselben Benutzernamen von derselben Adresse werden weitere Versuche 15 Minuten lang abgelehnt, ebenso wie alle Anmeldungen von einer Adresse mit 50 fehlgeschlagenen Versuchen für beliebige Benutzernamen (Einstellungen `buggywuggy.security.login-throttle.*`).
Hinter einem Reverse Proxy hängt dies davon ab, dass der Proxy die echte Adresse des Clients übermittelt; siehe
[HTTPS mit einem Reverse Proxy](#https-with-a-reverse-proxy).

### Konfigurationsdatei {#configuration-file}

Anstelle von Umgebungsvariablen können Sie eine Konfigurationsdatei in YAML verwenden. Jede Einstellung hat
einen Namen in der Datei. BuggyWuggy liest die Datei aus einem dieser Orte:

- einen Ort, den Sie mit `--spring.config.additional-location=file:<path>` angeben oder die
  Umgebungsvariable `SPRING_CONFIG_ADDITIONAL_LOCATION=file:<path>`, beispielsweise
  `/etc/buggywuggy/application.yml`;
- andernfalls `config/application.yml` oder `application.yml` im Arbeitsverzeichnis (dem
  Verzeichnis, von dem BuggyWuggy gestartet wird).

**Vorlage.** Wenn BuggyWuggy startet und keine Konfigurationsdatei findet, erstellt es eine mit jeder
Einstellung, ihrem Standardwert und einer Erklärung, alles auskommentiert. Es geht zum Ort,
der mit `--spring.config.additional-location` angegeben ist, wenn es einen gibt (vorgestellt den Ort mit
`optional:`, wie in `optional:file:/etc/buggywuggy/application.yml`, damit BuggyWuggy starten
kann, während die Datei noch nicht existiert), andernfalls zu `config/application.yml` im Arbeitsverzeichnis. Der Log
gibt den Namen der Datei an. Sie ist nur für ihren Besitzer und Gruppe lesbar, und eine vorhandene Datei wird nie überschrieben. Wenn BuggyWuggy dort nicht schreiben kann, beispielsweise unter
systemd (siehe unten), sagt der Log das und BuggyWuggy startet normal. Sie können die Vorlage immer selbst ausdrucken, ohne BuggyWuggy zu starten:

```sh
java -jar buggywuggy.jar config-template > application.yml
```

Um eine Einstellung zu ändern, entfernen Sie den `#` vor ihr und vor den Schlüsseln, zu denen sie gehört,
behalten Sie die Einrückung bei, und starten Sie BuggyWuggy erneut. Zeilen, die mit `##` beginnen, sind Erklärungen. Setzen Sie
`BUGGYWUGGY_CONFIG_GENERATE=false`, um BuggyWuggy davon abzuhalten, die Vorlage zu schreiben.

**Welche Datei wird verwendet.** **Verwaltung → E-Mail** zeigt die Konfigurationsdatei an, die BuggyWuggy
tatsächlich gelesen hat, unter *Konfigurationsdatei*.

**Datei oder Umgebungsvariable.** Legen Sie jede Einstellung an einem Ort fest: in der Datei oder als
Umgebungsvariable, nicht beides. Wenn eine Einstellung an beiden Orten vorhanden ist, hängt es von der Einstellung ab, welche verwendet wird.

Beispiel:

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

Die Datei enthält Passwörter: machen Sie sie nur für root und die `buggywuggy` Gruppe
lesbar (`chmod 640`, `chown root:buggywuggy`).

**TaskWarrior Dringlichkeit.** Die Koeffizienten der Dringlichkeitsberechnung sind unter
`buggywuggy.taskwarrior.urgency` festgelegt; siehe [TaskWarrior Dringlichkeit](taskwarrior.md#configuration).

### Speicher für Anlagen {#attachment-storage}

Standardmäßig werden angehängte Dateien im Datenverzeichnis unter `attachments/` gespeichert. Sie können stattdessen in einem Bucket eines S3-kompatiblen Objektspeichers gespeichert werden: AWS S3 oder einen anderen Dienst mit der S3-API, selbst gehostet oder nicht (die Tests laufen gegen [Garage](https://garagehq.deuxfleurs.fr)). Verwenden Sie Objektspeicher, wenn der Server keinen eigenen dauerhaften Speicher hat (eine Containerplattform) oder um große Anlagen vom Server-Speicher zu trennen. Die Datenbank bleibt in PostgreSQL, egal welchen Weg Sie wählen.

| Einstellung | Umgebungsvariable | Standard | Beschreibung |
|---|---|---|---|
| `buggywuggy.attachment-storage.type` | `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | `file`: in `<data directory>/attachments/`. `s3`: in dem Bucket unten. |
| `buggywuggy.attachment-storage.s3.bucket` | `BUGGYWUGGY_S3_BUCKET` | *(keine)* | Der Bucket. Er muss existieren; BuggyWuggy erstellt ihn nicht. |
| `buggywuggy.attachment-storage.s3.prefix` | `BUGGYWUGGY_S3_PREFIX` | `attachments/` | Fügen Sie dies jedem Objektname voran, damit der Bucket auch andere Dinge enthalten kann. Kann leer sein. |
| `buggywuggy.attachment-storage.s3.endpoint` | `BUGGYWUGGY_S3_ENDPOINT` | *(AWS S3)* | Die Adresse eines S3-kompatiblen Dienstes, z. B. `https://s3.example.org`. |
| `buggywuggy.attachment-storage.s3.region` | `BUGGYWUGGY_S3_REGION` | *(siehe unten)* | Die Region, z. B. `eu-central-1`. Selbstgehostete Dienste haben in der Regel einen festen Namen, wie z. B. `garage` für Garage. |
| `buggywuggy.attachment-storage.s3.path-style-access` | `BUGGYWUGGY_S3_PATH_STYLE_ACCESS` | `false` | `true`: adressieren Sie den Bucket als `<endpoint>/<bucket>` anstelle von `<bucket>.<endpoint>`. Die meisten selbstgehosteten Dienste benötigen `true`. |
| `buggywuggy.attachment-storage.s3.access-key-id` | `BUGGYWUGGY_S3_ACCESS_KEY_ID` | *(siehe unten)* | Der Zugriffsschlüssel. |
| `buggywuggy.attachment-storage.s3.secret-access-key` | `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` | *(siehe unten)* | Der Geheimtext des Zugriffsschlüssels. Am besten als Datei mit `BUGGYWUGGY_S3_SECRET_ACCESS_KEY_FILE` angegeben (siehe [Konfiguration](#configuration)). |
| `buggywuggy.backup.s3-prefix` | `BUGGYWUGGY_S3_RESTORE_PREFIX` | `restore/` | Wo ein hochgeladener Backup bis zu seiner Wiederherstellung wartet, im selben Bucket; siehe [Von der Web-Oberfläche](#from-the-web-interface). |

Einstellungen, die leer gelassen werden, fallen zurück auf die Standardwerte des AWS SDKs, also funktionieren auch die Standard- AWS-Umgebungsvariablen: `AWS_ACCESS_KEY_ID` und `AWS_SECRET_ACCESS_KEY`, `AWS_REGION`, und `AWS_ENDPOINT_URL_S3` (oder `AWS_ENDPOINT_URL`) für den Endpunkt. Ohne Anmeldeinformationen in den Einstellungen oder der Umgebung versucht das SDK auch das AWS-Profil (`~/.aws/credentials`) und die Rolle einer EC2-Instanz, ECS-Aufgabe oder EKS-Pod. Ohne Region irgendwo wird `us-east-1` verwendet.

Für AWS S3 mit den Anmeldeinformationen einer Instanzrolle:

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: acme-buggywuggy
      region: eu-central-1
```

Für einen selbstgehosteten Dienst:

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

BuggyWuggy prüft beim Start, ob es mit diesen Einstellungen den Bucket erreichen kann, und stoppt mit einer Nachricht, die beschreibt, was falsch ist, wenn es dies nicht kann (solcher Bucket nicht vorhanden, Zugriff verweigert, falsche Region).

**Von der Web-Oberfläche.** Die S3-Einstellungen können auch unter **Verwaltung → Speicher** eingegeben werden, und die Anlagen können dort von dem Datenverzeichnis (und zurück) verschoben werden, während BuggyWuggy weiterläuft; siehe [Speicher](#storage). Eine Einstellung, die in der Konfigurationsdatei oder als Umgebungsvariable angegeben wird, hat Vorrang vor der Seite, und wenn `buggywuggy.attachment-storage.type` (`BUGGYWUGGY_ATTACHMENT_STORAGE`) gesetzt ist, bewegt die Seite die Anlagen nicht: dann bewegen Sie sie [manuell](#moving-attachments-by-hand).

**Der Bucket.** Halten Sie ihn privat: BuggyWuggy liefert jede Datei selbst, nachdem geprüft wurde, ob der Benutzer den Vorgang sehen darf. Der Zugriffsschlüssel benötigt diese Berechtigungen auf dem Bucket (in AWS IAM-Begriffen): `s3:ListBucket` (für die Prüfung beim Start; ohne sie liest ein fehlendes Datei als „Zugriff verweigert“ anstelle von „nicht gefunden“), und `s3:GetObject`, `s3:PutObject`, `s3:DeleteObject` und `s3:AbortMultipartUpload` auf die Objekte unter dem Präfix. Dateien größer als 8 MB werden in Teilen hochgeladen; wenn ein Upload abgebrochen wird, beendet BuggyWuggy ihn, aber eine Lebenszyklusregel, die unvollständige multipart Uploads nach einem Tag oder so entfernt, ist eine gute Schutzmaßnahme gegen Überbleibsel nach einem Absturz.

**Das Datenverzeichnis ist immer noch erforderlich** mit Objektspeicher, für die [Schlüssel für Geheimnisse](#keys-for-secrets) in `secrets/`, sofern sie nicht als Variablen angegeben werden, und als Cache. Auf einer Plattform ohne dauerhaften Speicher geben Sie die Schlüssel als Variablen an (siehe [Auf Kubernetes laufen](#running-on-kubernetes)).

#### Attachments manuell verschieben {#moving-attachments-by-hand}

Wenn der Speichertyp in der Konfigurationsdatei oder in der Umgebung (wie bei Kubernetes) festgelegt ist,
oder um sie in einen anderen Bucket zu verschieben: die Objekte haben die gleichen Namen wie die Dateien unter
`<data directory>/attachments/` (`<prefix><xx>/<key>`), also reicht eine Kopie aus. Stoppen Sie
BuggyWuggy, kopieren Sie die Dateien, ändern Sie die Einstellung und starten Sie es erneut, beispielsweise:

```sh
sudo systemctl stop buggywuggy
aws s3 sync /var/lib/buggywuggy/attachments/ s3://acme-buggywuggy/attachments/
# set BUGGYWUGGY_ATTACHMENT_STORAGE=s3 and the bucket settings, then:
sudo systemctl start buggywuggy
```

Fügen Sie `--endpoint-url https://s3.example.org` hinzu, um einen Dienst anderen als AWS S3 (`rclone sync`
funktioniert ebenfalls) zu verwenden. Das Verschieben zurück funktioniert auf die gleiche Weise, nur in die andere Richtung. Danach können Sie **Prüfen Sie die
Anlagen** unter **Verwaltung → Speicher** ausführen: es listet jede Anlage auf, die im neuen Ort fehlt. Alternativ können Sie eine [Sicherungskopie](#from-the-web-interface) vor dem Wechsel erstellen und
danach wiederherstellen.

### E-Mail {#e-mail}

BuggyWuggy sendet E-Mail-Benachrichtigungen zu Vorgängen (siehe den
[Benutzerleitfaden](user-guide.md#e-mail-notifications)). Ohne `buggywuggy.mail.host` wird keine E-Mail gesendet. Die Einstellungen, in der Konfigurationsdatei oder als Umgebungsvariablen:

| Einstellung | Umgebungsvariable | Standard | Beschreibung |
|---|---|---|---|
| `buggywuggy.base-url` | `BUGGYWUGGY_BASE_URL` | `http://localhost:8080` | Die Adresse, an der Benutzer BuggyWuggy öffnen. Links in E-Mails verweisen hierhin. **Legen Sie dies fest, wenn Sie E-Mails verwenden.** |
| `buggywuggy.mail.host` | `BUGGYWUGGY_MAIL_HOST` | *(leer: keine E-Mail)* | SMTP-Server. |
| `buggywuggy.mail.port` | `BUGGYWUGGY_MAIL_PORT` | `587` | SMTP-Port: meist 587 mit `starttls`, 465 mit `ssl`, 25 für einen lokalen Relay. |
| `buggywuggy.mail.security` | `BUGGYWUGGY_MAIL_SECURITY` | `starttls` | `starttls` (erforderlich, nicht optional), `ssl` oder `none`. |
| `buggywuggy.mail.username` | `BUGGYWUGGY_MAIL_USERNAME` | *(leer: kein Login)* | SMTP-Login. |
| `buggywuggy.mail.password` | `BUGGYWUGGY_MAIL_PASSWORD` | | SMTP-Passwort. |
| `buggywuggy.mail.from` | `BUGGYWUGGY_MAIL_FROM` | `BuggyWuggy <buggywuggy@localhost>` | Absender der E-Mails. Viele E-Mail-Server akzeptieren hier nur ihre eigenen Adressen. |
| `buggywuggy.mail.quiet-period` | | `60s` | Änderungen durch eine Person an einem Vorgang werden zu einer E-Mail zusammengefasst, sobald nichts für diese Zeit geschehen ist… |
| `buggywuggy.mail.max-delay` | | `5m` | …aber eine E-Mail wird nie länger als dies zurückgehalten. |
| `buggywuggy.mail.max-attempts` | | `8` | Versuche, eine E-Mail zu senden, bevor sie als fehlgeschlagen gilt. Die Wartezeit verdoppelt sich nach jedem Versuch (1, 2, 4 … Minuten, maximal eine Stunde). |
| `buggywuggy.mail.retention` | | `30d` | Gesendete und fehlgeschlagene E-Mails werden so lange aufbewahrt, dann gelöscht. |
| `buggywuggy.mail.timeout` | | `30s` | Zeitlimit für die Verbindung und Kommunikation mit dem E-Mail-Server. |
| `buggywuggy.mail.poll-interval` | | `10s` | Wie oft wartende Benachrichtigungen und E-Mails verarbeitet werden. |
| `buggywuggy.mail.cleanup-cron` | | `0 17 3 * * *` | Wann alte E-Mails gelöscht werden (cron: Sekunde, Minute, Stunde, Tag, Monat, Wochentag). |

E-Mails werden zunächst in der Datenbank gespeichert und dann von einem Hintergrundauftrag gesendet, sodass ein ausgeschalteter E-Mail-Server BuggyWuggy nicht verlangsamt und keine E-Mail durch einen Neustart verloren geht. Mehrere BuggyWuggy-Instanzen können eine Datenbank gemeinsam nutzen; jede E-Mail wird nur einmal gesendet.

Nachdem Sie die Einstellungen geändert haben, starten Sie BuggyWuggy neu und verwenden Sie **Testmail versenden** auf der
**Verwaltung → E-Mail**-Seite.

### Vorgänge aus E-Mail {#issues-from-e-mail}

BuggyWuggy kann Postfächer über IMAP lesen und aus jeder E-Mail einen **unzugeordneten Vorgang** erstellen, in dem Projekt, das diesem Postfach entspricht. Es können mehrere Postfächer geben, jeweils für ein Projekt (z. B. `support@` in SUP und `feedback@` in FEEDBACK); sie werden nacheinander überprüft, und ein Postfach, das nicht erreichbar ist, hält die anderen nicht auf. Sie werden nur in der Konfigurationsdatei festgelegt; **Verwaltung → E-Mail** zeigt sie an, mit der letzten Überprüfung, Fehlern und den letzten 50 E-Mails, die bearbeitet wurden.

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

| Einstellung (pro Postfach) | Standard | Beschreibung |
|---|---|---|
| `name` | | Ein Name Ihrer Wahl, für den Log und die Übersicht. Muss eindeutig sein. |
| `host`, `port` | `993` | IMAP-Server. |
| `security` | `ssl` | `ssl` (Port 993), `starttls` (Port 143, erforderlich) oder `none`. |
| `username`, `password` | | IMAP-Anmeldung. |
| `folder` | `INBOX` | Der Ordner, der gelesen wird. |
| `processed-folder` | `Processed` | Wo bearbeitete E-Mails hingelegt werden. Wird erstellt, wenn sie nicht vorhanden ist. |
| `spam-folder` | `Spam` | Wo abgewiesene E-Mails hingelegt werden. Wird erstellt, wenn sie nicht vorhanden ist. |
| `project` | | Der Schlüssel des Projekts, in das die Vorgänge gelangen. |
| `issue-type` | `Task` | Der Vorgangstyp für neue Vorgänge. |
| `accept` | `anyone` | `anyone`, oder `donor-proof`: nur E-Mails mit einer gültigen Spenderbestätigung, wie **Hilfe → Feedback senden** sie sendet; andere E-Mails sind Spam. |
| `address` | der Benutzername, wenn es eine E-Mail-Adresse ist | Wo Antworten zurückkommen: der Reply-To von externen Anmerkungen. |
| `max-attachment-size` | `10MB` | Größere Dateien werden ausgelassen (die Beschreibung sagt, welche). |
| `timeout` | `30s` | Zeitlimit für den IMAP-Server. |

`buggywuggy.inbound-mail.poll-interval` (Standard `2m`) legt fest, wie oft die Postfächer überprüft werden.
Mehrere BuggyWuggy-Instanzen, die eine Datenbank teilen, erstellen nie zwei Vorgänge für eine E-Mail, sondern lassen nur eine davon die Postfächer überprüfen.

**Was aus einer E-Mail wird.** Das Betreff wird zur Zusammenfassung, und der **ganze Text** zur Beschreibung, damit nichts verloren geht: einfacher Text bleibt so, wie er geschrieben wurde (Markdown-Charaktere werden escaped), eine E-Mail, die nur HTML enthält, wird in Text konvertiert, und darunter steht, wer sie gesendet hat und wann. Dateien werden zu Anlagen. Der Absender wird zum Meldenden: ein bestehender Account mit dieser E-Mail-Adresse, oder andernfalls ein inaktiver Platzhalter, der nach der Adresse benannt ist, damit Sie sehen, wer es war. E-Mails aus dem Feedbackformular erhalten den Vorgangstyp des Feedbacks (*Bug* oder *Feature*) und das Label `feedback`. E-Mails werden **nie gelöscht**: nach der Bearbeitung werden sie in den bearbeiteten Ordner verschoben.

**E-Mails, die keinen Vorgang darstellen.** Automatische E-Mails (Abwesenheitsmeldungen, Mailinglisten, E-Mails mit `Auto-Submitted`) und E-Mails vom eigenen Postfach-Adressen werden ignoriert, damit BuggyWuggy keinen E-Mail-Loop starten kann. Mit `accept: donor-proof` wird E-Mail ohne gültige, nicht abgelaufene Spenderbestätigung als Spam betrachtet: sie wird in den Spam-Ordner verschoben und als `spam from … removed` protokolliert. Jede E-Mail wird einmal bearbeitet (nach ihrem Message-ID), auch wenn das Verschieben fehlschlägt; eine E-Mail, die nicht bearbeitet werden kann, bleibt im Ordner und wird beim nächsten Check erneut versucht.

**Antworten per E-Mail.** Auf einen Vorgang, der per E-Mail kam, ist eine Anmerkung **intern** standardmäßig: nur Personen in BuggyWuggy sehen sie. Wählen Sie **Antwort an …** über dem Anmerkungsfeld, um sie **extern** zu machen: sie wird dann auch an den Absender als Antwort auf die ursprüngliche E-Mail gesendet, mit dem `address` des Postfachs als Reply-To. Externe Anmerkungen sind mit *Per E-Mail gesendet* markiert; späteres Bearbeiten einer solchen Anmerkung sendet sie nicht erneut. Das Senden benötigt den Mailserver der vorherigen Abschnitt.

**Antworten.** Wenn der Absender antwortet, wird die Antwort eine Anmerkung auf demselben Vorgang, die direkt unter der externen Anmerkung, die sie beantwortet (markiert mit *Antwort per E-Mail*), eingerückt angezeigt. Eine Antwort wird erkannt durch die Message-ID der E-Mail, auf die sie antwortet (In-Reply-To / References), oder andernfalls durch den Vorgangsschlüssel im Betreff (`[SUP-12]`), und nur wenn sie vom Vorgangssender kommt; E-Mails von jemand anderem werden zu einem neuen Vorgang. Antworten benötigen keine Spenderbestätigung: sie antworten auf eine unserer E-Mails. Der Text, den die Antwort zitiert (von "Auf … schrieb:" oder ähnlichen Zeilen oder `>` Zeilen am Ende), wird getrennt unter **Zitierter Text** aufbewahrt. Dateien werden zu Anlagen des Vorgangs. **Eine Antwort auf einen geschlossenen Vorgang öffnet ihn erneut.**

**Neuer Vorgang aus einer Antwort.** Wenn eine Antwort etwas Neues anspricht, macht **Neuer Vorgang aus dieser Antwort** im Menü der Anmerkung einen eigenen Vorgang daraus, mit einer Zusammenfassung, einem Projekt, einem Typ und einer Beschreibung, die ausgefüllt werden müssen. Der Absender wird zu seinem Meldenden und zur E-Mail-Kontaktperson, er erhält die Dateien der Antwort, und die beiden Vorgänge sind verknüpft (*aufgeteilt in* / *aufgeteilt von*). Als **Kopie** bleibt die Antwort, markiert mit *Abgeteilt in …*; **verschoben**, verlässt die Antwort und ihre Dateien den ursprünglichen Vorgang, der die Genehmigung erhält, alle Kommentare zu löschen.

All dies wird unter `org.buggywuggy.inbound-mail` protokolliert:

```bash
journalctl -u buggywuggy | grep "Inbound mail"
```

### Zwei-Faktor-Login {#two-factor-login}

Mit `BUGGYWUGGY_TWO_FACTOR=true` (oder `buggywuggy.security.two-factor.enabled: true` in der
Konfigurationsdatei) muss jeder Nutzer sich mit einem zweiten Faktor anmelden: nach dem Passwort
folgt ein 6-stelliger Code aus einer Authenticator-App auf dem Smartphone (TOTP, RFC 6238), wie
z. B. Aegis, FreeOTP, Google Authenticator oder Microsoft Authenticator. Es gilt für alle Nutzer,
einschließlich der Administratoren.

- **Einrichten.** Ein Nutzer, der noch keinen zweiten Faktor hat, durchläuft einen Assistenten
  direkt nach dem Passwort bei der nächsten Anmeldung: den QR-Code mit der App scannen, den
  Code, den die App anzeigt, eingeben, um zu prüfen, ob es funktioniert, und die 10 **Wiedereinziehungscodes**
  speichern. Jeder Wiedereinziehungscode dient als Anmeldung anstelle eines Codes aus der App,
  wenn das Smartphone nicht zur Hand ist. Sie werden nur dann angezeigt; BuggyWuggy speichert
  nur deren Hashes.
- **Aktivieren** beendet jede Anmeldung ohne zweiten Faktor: die Nutzer müssen sich erneut
  anmelden und den Assistenten durchlaufen. Deaktivieren bewahrt die zweiten Faktoren der Nutzer
  auf; sie werden erneut verwendet, wenn es erneut aktiviert wird.
- **Verlorenes Smartphone.** Ein Administrator öffnet den Nutzer unter **Verwaltung → Nutzer**
  und klickt auf **Zwei-Faktor-Login zurücksetzen**. Dies entfernt den Geheimcode und die
  Wiedereinziehungscodes und loggt den Nutzer überall aus; die nächste Anmeldung startet den
  Assistenten erneut. Nur Systemadministratoren können es für einen Systemadministrator
  zurücksetzen. Wenn der letzte Systemadministrator beide Smartphone und
  Wiedereinziehungscodes verloren hat, entfernen Sie den zweiten Faktor in der Datenbank:
  `delete from user_two_factor where user_id = (select id from user_account where username = 'admin');`
  (und das gleiche für `user_recovery_code`).
- **Uhr.** Die Codes hängen von der Zeit ab: synchronisieren Sie die Uhr des Servers (NTP, z. B.
  `timedatectl set-ntp true`). Auch Codes aus 30 Sekunden vor oder nach werden akzeptiert; jeder
  Code funktioniert nur einmal.
- **Falsche Codes** zählen als fehlgeschlagene Anmeldungen (siehe die Schutzfunktionen für
  Anmeldungen oben): nach 5 Versuchen muss der Nutzer 15 Minuten warten und mit dem Passwort
  erneut beginnen. Eine Anmeldung wartet maximal 5 Minuten auf den Code.
- **Der Schlüssel.** Die Geheimnisse werden in der Datenbank verschlüsselt gespeichert (AES-256-GCM),
  mit dem Schlüssel für den zweiten Faktor; siehe [Schlüssel für Geheimnisse](#keys-for-secrets). Sichern Sie
  ihn; ohne ihn muss jeder Nutzer den zweiten Faktor erneut einrichten, nachdem ein Administrator
  seine eigenen zurückgesetzt hat.
- **Skripte und die REST API** melden sich wie die Web-Oberfläche an (`POST /api/v1/auth/login`, dann
  `POST /api/v1/auth/two-factor` mit `{"code": "123456"}`), also mit aktiviertem
  Zwei-Faktor-Login können unüberwachte Skripte sich nicht anmelden.
- **Single Sign-on**-Anmeldungen fragen nicht nach diesem zweiten Faktor; erzwingen Sie MFA
  stattdessen beim Identitätsanbieter.

### Schlüssel für Geheimnisse {#keys-for-secrets}

Einige Geheimnisse werden im Datenbank mit AES-256-GCM verschlüsselt gespeichert, so dass eine Kopie der Datenbank,
wie ein Backup, sie nicht preisgibt. Jeder Typ hat seinen eigenen Schlüssel aus 32 zufälligen Bytes:

| Schlüssel | Verschlüsselt | Variable | Datei in `<data directory>/secrets/` |
|---|---|---|---|
| Zwei-Faktor | Die Geheimnisse der [Zwei-Faktor-Anmeldung](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | Die Geheimnisse, die [Webhook](#webhooks) Aufrufe signieren | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| AI-Server | Der API-Schlüssel des AI-Servers | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |
| Speicher | Das S3-Geheimnis unter [Verwaltung → Speicher](#storage) | `BUGGYWUGGY_STORAGE_KEY` | `storage.key` |
| Import | Der Token einer [Servermigration](#a-whole-server), solange er gespeichert ist | `BUGGYWUGGY_IMPORT_KEY` | `import.key` |

BuggyWuggy nimmt jeden Schlüssel aus dem ersten dieser Orte, der ihn hat:

1. die Variable, mit dem Schlüssel in Base64 (44 Zeichen);
2. die Variable mit `_FILE`, z. B. `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: der Pfad einer Datei mit
   dem Schlüssel, entweder die 32 Bytes selbst oder Base64-Text;
3. die Datei in `<data directory>/secrets/`.

Ein Wert, der zwar gesetzt, aber nicht nutzbar ist (kein Base64, nicht 32 Bytes, eine nicht lesbare Datei) stoppt
BuggyWuggy beim Start; es weicht nie auf den nächsten Ort zurück. **Verwaltung → Backup**
zeigt an, wo jeder Schlüssel herkommt, nie den Schlüssel selbst.

**Eine neue Installation** erhält ihre Schlüssel in `<data directory>/secrets/` beim ersten Start,
nur für den BuggyWuggy-Benutzer lesbar. Mit `BUGGYWUGGY_SECRETS_GENERATE=false` ist das nicht der Fall:
dann müssen die Schlüssel angegeben werden, und BuggyWuggy startet nicht ohne sie. Die Speicher- und
Import-Schlüssel sind die Ausnahme: sie kamen später, also startet BuggyWuggy dennoch ohne sie (eine
Installation, die mit drei Schlüsseln aktualisiert wird, funktioniert weiter). Ohne den Speicherschlüssel kann nur das S3-Geheimnis nicht auf der **Verwaltung → Speicher** Seite gesetzt werden; geben Sie das Geheimnis als
`BUGGYWUGGY_S3_SECRET_ACCESS_KEY` an, oder fügen Sie den Schlüssel hinzu. Ohne den Import-Schlüssel wird der Token einer
Servermigration nur im Arbeitsspeicher gespeichert, also wird er nach einem Neustart erneut gefordert.

**Ein fehlender oder geänderter Schlüssel stoppt BuggyWuggy.** BuggyWuggy erfasst einen Fingerabdruck (SHA-256) von
jedem Schlüssel in der Datenbank. Wenn ein Schlüssel später fehlt oder anders ist, oder wenn die Datenbank Geheimnisse enthält, aber der Schlüssel, der sie verschlüsselt hat, nicht mehr vorhanden ist, startet BuggyWuggy nicht, und der Log sagt
welcher Schlüssel und wo er gesucht wurde. In diesem Fall erstellt BuggyWuggy nie einen neuen Schlüssel: die Geheimnisse, die mit dem alten verschlüsselt wurden, würden verloren gehen. Geben Sie den ursprünglichen Schlüssel zurück (aus einem Backup des `secrets`
Verzeichnisses oder des Kubernetes Secrets). Nur wenn er wirklich verloren gegangen ist: entfernen Sie die Geheimnisse, die er verschlüsselt hat, und den aufgezeichneten Fingerabdruck, und starten Sie erneut, z. B. für den Zwei-Faktor-Schlüssel:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(für den Webhook-Schlüssel: `update webhook set active = false, secret_encrypted = ''::bytea;` und
geben Sie jedem Webhook ein neues Geheimnis an; für den AI-Server-Schlüssel: `delete from application_setting where
key = 'ai-server.api-key';` und geben Sie den API-Schlüssel erneut ein; für den Speicherschlüssel: `delete from
application_setting where key = 'storage.s3.secret';` und geben Sie das S3-Geheimnis erneut ein; für den
Import-Schlüssel: `update import_migration set token_encrypted = null;` und geben Sie die Tokens der
laufenden Servermigrationen erneut ein).

**Erzeugen der Schlüssel** ohne BuggyWuggy zu starten, z. B. für Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

Die erste schreibt `two-factor.key`, `webhook.key`, `ai-server.key`, `storage.key` und `import.key` in `bw-secrets/`
(nie eine Datei überschreiben); die zweite druckt `BUGGYWUGGY_TWO_FACTOR_KEY=…` Zeilen stattdessen aus.

**Verschieben einer Installation** an einen anderen Ort, z. B. Kubernetes, ohne zweiten-Faktor
Anmeldungen, Webhook-Geheimnisse und den API-Schlüssel des AI-Servers zu verlieren: auf dem alten Server, als BuggyWuggy-Benutzer
und mit seiner Umgebung, drucken Sie die Schlüssel, die er jetzt verwendet:

```sh
java -jar buggywuggy.jar secrets export --format env --data-dir /var/lib/buggywuggy
java -jar buggywuggy.jar secrets export --out bw-secrets/ --data-dir /var/lib/buggywuggy
```

Behalten Sie die Schlüssel von den Datenbank-Backups getrennt, nur für diejenigen lesbar, die BuggyWuggy verwalten.

### Single Sign-on {#single-sign-on}

BuggyWuggy kann Nutzern ermöglichen, sich über einen OpenID Connect Identitätsanbieter anzumelden, wie z. B.
Keycloak, Microsoft Entra ID, Authentik, Google Workspace, GitLab oder Forgejo, optional
Accounts erstellen und Gruppen synchronisieren. Es wird in der Konfigurationsdatei konfiguriert; siehe
[docs/single-sign-on.md](single-sign-on.md) für alle Einstellungen, Beispiele pro Anbieter und
Fehlerbehebung.

## BuggyWuggy ausführen {#running-buggywuggy}

```sh
export BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy
export BUGGYWUGGY_DB_USER=buggywuggy
export BUGGYWUGGY_DB_PASSWORD=choose-a-strong-password
export BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy
java -jar /opt/buggywuggy/buggywuggy.jar
```

Bei der ersten Start wird die Datenbankstruktur erstellt, und eine [Konfigurationsdatei](#configuration-file)
Vorlage wird in `config/application.yml` im Arbeitsverzeichnis geschrieben. Wenn der Log zeigt
`Started BuggyWuggyApplication`, öffnen Sie `http://<server>:8080` in einem Browser.

## Erste Einrichtung {#first-time-setup}

Eine neue Installation hat keine Benutzer. Der erste Administrator wird mit einem **Einrichtungstoken** erstellt, damit niemand anderes die Installation vor Ihnen beanspruchen kann.

1. Suchen Sie das Token im Anwendungsprotokoll:

   ```
   ==========================================================================
     BuggyWuggy has not been set up yet.
     Create the first administrator using this setup token:

         3f6c…

   ==========================================================================
   ```

   Wenn Sie `BUGGYWUGGY_SETUP_TOKEN` festgelegt haben, verwenden Sie diesen Wert stattdessen.

2. Öffnen Sie BuggyWuggy im Browser. Es wird die Seite **Willkommen bei BuggyWuggy** angezeigt.
3. Geben Sie das Einrichtungstoken, einen Benutzernamen, Ihren vollständigen Namen, eine E-Mail-Adresse und ein Passwort mit mindestens 12 Zeichen ein.
4. Aktivieren Sie **Beispielprojekte hinzufügen**, um drei kleine Beispielprojekte (`EX`, `TEST` und `PROC`) in der Sprache der Seite zu erhalten: eine E-Mail-Adresse eines Kunden, Tests und Prozesse, datiert über die letzten zwei Wochen, mit Beispielpersonen, die sich nicht anmelden können. Für sie wird keine E-Mail gesendet. Sie können sie entfernen oder später unter **Verwaltung → Einfuhr → Beispielprojekte** hinzufügen.
5. Wählen Sie **Administrator erstellen** und melden Sie sich mit dem neuen Konto an.

Dieses erste Konto ist ein *Systemadministrator* und Mitglied der Gruppen `administrators` und `users`. Nach der Einrichtung kann das Token nicht mehr verwendet werden.

## Als Dienst ausführen (systemd) {#running-as-a-service-systemd}

Es gibt Vorlagen für den Dienst und seine Einstellungen, mit Anweisungen am Anfang:

- der Einheit: [docs/systemd/buggywuggy.service](../../systemd/buggywuggy.service), installiert als
  `/etc/systemd/system/buggywuggy.service`;
- die Einstellungen: [docs/systemd/buggywuggy.env](../../systemd/buggywuggy.env), installiert als
  `/etc/buggywuggy/buggywuggy.env` (nur für root lesbar: es enthält das Datenbank-
  Passwort).

Installieren Sie sie als root, aus dem Verzeichnis mit dem jar und beiden Vorlagen:

```sh
useradd --system --home /opt/buggywuggy --shell /usr/sbin/nologin buggywuggy
install -d -m 755 -o root -g root /opt/buggywuggy
install -m 644 -o root -g root buggywuggy.jar /opt/buggywuggy/buggywuggy.jar
install -d -m 750 -o buggywuggy -g buggywuggy /var/lib/buggywuggy
install -d -m 750 -o root -g buggywuggy /etc/buggywuggy
install -m 600 -o root -g root buggywuggy.env /etc/buggywuggy/buggywuggy.env
```

Bearbeiten Sie `/etc/buggywuggy/buggywuggy.env`: mindestens das Datenbankpasswort und
`BUGGYWUGGY_BASE_URL`. Ohne Umkehrproxy, setzen Sie `BUGGYWUGGY_SECURE_COOKIES=false` und
entfernen Sie `SERVER_FORWARD_HEADERS_STRATEGY`. Für Einstellungen zur E-Mail, erstellen Sie auch die
[Konfigurationsdatei](#configuration-file) im gleichen Verzeichnis, mit allen Einstellungen auskommentiert:

```sh
java -jar /opt/buggywuggy/buggywuggy.jar config-template \
  | install -m 640 -o root -g buggywuggy /dev/stdin /etc/buggywuggy/application.yml
```

Der Dienst kann sie nicht selbst beim ersten Start erstellen: das ganze Dateisystem ist für
ihn schreibgeschützt, außer dem Datenverzeichnis `/var/lib/buggywuggy`. Die Vorlage hält BuggyWuggy auch
von Heimverzeichnissen, Geräten und Kernel-Einstellungen fern (`systemd-analyze security buggywuggy`
bewertet es mit 3.0, "OK").

Starten Sie ihn und folgen Sie dem Protokoll (dies ist auch der Ort, an dem der Einrichtungstoken erscheint):

```sh
install -m 644 -o root -g root buggywuggy.service /etc/systemd/system/buggywuggy.service
systemctl daemon-reload
systemctl enable --now buggywuggy
journalctl -u buggywuggy -f
```

Wenn Sie das jar oder die Daten anderswo platzieren, ändern Sie die Pfade in beiden Dateien. `-Xmx1g` in
`ExecStart` ist der maximale Speicher, den Java für BuggyWuggy selbst verwenden darf.

## HTTPS mit einem Reverse-Proxy {#https-with-a-reverse-proxy}

Führen Sie BuggyWuggy hinter einem Reverse-Proxy aus, der TLS verwaltet, und lassen Sie es nur auf localhost oder
ein internes Netzwerk lauschen. Es gibt fertige Vorlagen mit Anweisungen am Anfang:

- nginx: [docs/reverse-proxy/nginx.conf](../../reverse-proxy/nginx.conf)
- Apache httpd 2.4: [docs/reverse-proxy/apache.conf](../../reverse-proxy/apache.conf)

Ersetzen Sie `bugs.example.org`, die Zertifikatspfade und den Port von BuggyWuggy (`8080`). Beide
Vorlagen leiten HTTP an HTTPS weiter (außer bei Let's Encrypt's `/.well-known/acme-challenge/`),
übergeben den ursprünglichen Host und Schema in `X-Forwarded-*`-Headern, erlauben Uploads bis zur Standard-
`BUGGYWUGGY_MAX_UPLOAD_SIZE` von 200 MB (ändern Sie beide zusammen) und warten bis zu 5 Minuten auf
große Anlagen. Strict-Transport-Security ist in den Vorlagen, aber auskommentiert: aktivieren Sie es
einmal HTTPS funktioniert.

Dann setzen Sie in `/etc/buggywuggy/buggywuggy.env`:

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Setzen Sie nur `SERVER_FORWARD_HEADERS_STRATEGY=framework`, wenn BuggyWuggy **nur** über den Proxy erreicht werden kann:
dies macht BuggyWuggy das `X-Forwarded-*`-Header vertrauenswürdig und `Forwarded`.

**Der Proxy muss diese Header selbst festlegen.** BuggyWuggy nimmt die Client-Adresse aus dem
ersten Wert von `X-Forwarded-For` und verwendet sie, um fehlgeschlagene Anmeldungen zu begrenzen. Ein Proxy, der nur zu einem Header hinzufügt,
den der Client gesendet hat (nginx `$proxy_add_x_forwarded_for`, Standard von Apache) erlaubt einem Client,
seine eigene Adresse zu wählen und so unbegrenzt Passwörter zu probieren. Beide Vorlagen ersetzen daher
`X-Forwarded-For` und entfernen `Forwarded`, `X-Forwarded-Prefix` und `X-Forwarded-Ssl`, die von
Clients gesendet werden. Wenn Sie Ihre eigene Proxy-Konfiguration geschrieben haben oder die Vorlagen von BuggyWuggy 2.0.14
oder älter verwendet haben, prüfen Sie, ob sie dasselbe tut.

BuggyWuggy muss unter der Wurzel eines Hostnamens (`https://bugs.example.org/`) bereitgestellt werden. Das Bereitstellen
unter einem Unterpfad wie `https://example.org/bugs/` wird noch nicht unterstützt.

## In einem Container ausführen {#running-in-a-container}

Jede Veröffentlichung wird als Container-Image für amd64 und arm64 veröffentlicht:

```sh
docker pull ghcr.io/libreplan/buggywuggy:3.11
```

| Tag | Zeigt auf |
|---|---|
| `3.11.0` | Genau diese Veröffentlichung. Verwenden Sie dies für die Produktion und ändern Sie es absichtlich, um ein Upgrade durchzuführen. |
| `3.11` | Die neueste Veröffentlichung von 3.11: nur Fehlerbehebungen. |
| `3` | Die neueste Veröffentlichung von 3. |
| `latest` | Die neueste Veröffentlichung. |

Das Image enthält die jar-Datei der Veröffentlichung (`/opt/buggywuggy/buggywuggy.jar`) auf Eclipse Temurin 25 (JRE), läuft als nicht berechtigter Benutzer (uid 10001, Gruppe 0), lauscht auf Port 8080 und speichert seine Daten in `/var/lib/buggywuggy` (`BUGGYWUGGY_DATA_DIR`, ein Volume). Es schreibt keine Konfigurationsvorlage: konfigurieren Sie es mit [Umgebungsvariablen](#configuration) und Passwörtern mit `_FILE` aus einem gemounteten Geheimnis. Der Java-Heap ist maximal 75 % des Speicherlimit des Containers. Seine Quelle ist [`container/Dockerfile`](../../../container/Dockerfile); `scripts/build-image.sh`
erstellt das gleiche Image aus einer eigenen jar-Datei.

Schnellstart mit Docker, mit PostgreSQL in einem anderen Container:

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

Der Log zeigt den Setup-Token für die [erste Einrichtung](#first-time-setup) an
`http://localhost:8080`. Das Volume `buggywuggy-data` enthält die Anlagen und die
[Schlüssel für Geheimnisse](#keys-for-secrets): behalten Sie es und sichern Sie es mit der Datenbank. Befehle von
BuggyWuggy laufen im Image ebenfalls ab, z. B.
`docker run --rm ghcr.io/libreplan/buggywuggy:3.11 secrets generate --format env`.

### Auf Kubernetes laufen {#running-on-kubernetes}

BuggyWuggy läuft in einem Container wie jede Java-Service. Auf Kubernetes und anderen Plattformen, bei denen der Speicher eines Containers bei einem Neustart verloren geht, achten Sie darauf, wo sich dessen Zustand befindet:

| Was | Wo auf Kubernetes |
|---|---|
| Die Datenbank | Eine PostgreSQL außerhalb des Pods (eine verwaltete Datenbank oder ein Operator), siehe [Voraussetzungen](#requirements). |
| Einstellungen | Umgebungsvariablen aus einem ConfigMap; Passwörter aus einem Secret mit [`_FILE`](#configuration). |
| [Schlüssel für Geheimnisse](#keys-for-secrets) | Ein Secret, erstellt einmal mit `secrets generate`. **Nicht** von BuggyWuggy erstellt: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Anlagen, hochgeladene Sicherungen zum Wiederherstellen | Ein Bucket in [S3-kompatibler Objekt-Speicher](#attachment-storage) (empfohlen), oder der Datenverzeichnis auf einem PersistentVolumeClaim. |
| Temporäre Dateien | `/tmp`, ein `emptyDir`; mit S3 enthält es die Arbeitskopie einer Sicherung während einer Wiederherstellung. |

Das Repository enthält zwei Beispiele mit ConfigMap, Deployment, Service und Ingress:

- [`docs/kubernetes/buggywuggy-s3.yaml`](../../kubernetes/buggywuggy-s3.yaml): Anlagen in einem
  Bucket, **kein Volume**: der Pod behält nichts, was bei einem Neustart verloren gehen könnte;
- [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml): Anlagen auf einem
  PersistentVolumeClaim, wenn keine Objekt-Speicher vorhanden ist.

**1. Das Bild.** Die Beispiele verwenden `ghcr.io/libreplan/buggywuggy` (siehe
[Im Container laufen](#running-in-a-container)) mit einem Release-Tag wie `3.11.0`: setzen Sie das
Release, das Sie möchten, und ändern Sie es, um ein Upgrade durchzuführen. Mit Ihrem eigenen Registry, erstellen und pushen Sie das Bild
mit `scripts/build-image.sh <jar> registry.example.org/buggywuggy:3.11.0`.

**2. Die Datenbank.** Erstellen Sie die Datenbank und deren Benutzer wie in
[Vorbereiten der Datenbank](#preparing-the-database), einschließlich der `pg_trgm` Erweiterung, und legen Sie
das Passwort in einem Secret ab:

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. Die Schlüssel.** Erstellen Sie sie einmal, behalten Sie eine Kopie an einem sicheren Ort und legen Sie sie in einem Secret ab:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Bei der Migration einer bestehenden Installation: verwenden Sie `secrets export --out bw-secrets/` auf dem alten Server
stattdessen (siehe [Schlüssel für Geheimnisse](#keys-for-secrets)), und verschieben Sie die Daten mit einer
[Sicherung und Wiederherstellung über die Web-Oberfläche](#from-the-web-interface).

**4. Der Bucket** (mit `buggywuggy-s3.yaml`). Erstellen Sie einen Bucket und einen Zugriffsschlüssel, der Lesen,
Schreiben, Löschen und Auflisten in diesem ermöglicht, und legen Sie das Geheimnis des Schlüssels in einem Secret ab:

```sh
kubectl create secret generic buggywuggy-s3 --from-literal=secret-access-key='the-secret'
```

Anlagen werden unter `attachments/` und hochgeladene Sicherungen unter `restore/` im Bucket abgelegt; siehe
[Speicher für Anlagen](#attachment-storage) für die Einstellungen, auch für AWS mit einer Rolle des Pods
statt eines Schlüssels.

**5. Anwenden** des Beispiels nach dem Ändern des Bildes, des Hostnamens (`bugs.example.org`), der
Adresse der Datenbank und der S3-Einstellungen oder der Größe des Volumes:

```sh
kubectl apply -f buggywuggy-s3.yaml
kubectl logs deployment/buggywuggy -f
```

Der Pod erhält die Schlüssel und Passwörter als Dateien (`BUGGYWUGGY_…_FILE`), also nicht in seiner
Umgebung. Der Start-Test gibt den Setup-Token für die [erste Einrichtung](#first-time-setup) an;
oder setzen Sie `BUGGYWUGGY_SETUP_TOKEN` (aus einem Secret) für eine automatisierte Installation.

**Hinter dem Ingress.** Das Beispiel setzt `SERVER_FORWARD_HEADERS_STRATEGY=framework` und
`BUGGYWUGGY_SECURE_COOKIES=true`; der Ingress beendet HTTPS. Tun Sie dies nur, wenn BuggyWuggy
über den Ingress allein erreichbar ist, und prüfen Sie, dass der Ingress-Controller `X-Forwarded-For` ersetzt
statt auf das, was der Client gesendet hat (ingress-nginx tut dies, es sei denn
`use-forwarded-headers` ist aktiv); siehe [HTTPS mit einem Reverse Proxy](#https-with-a-reverse-proxy).
`proxy-body-size` ermöglicht große Sicherungen für eine Wiederherstellung; `/tmp` benötigt Platz für die größte
Sicherung (`sizeLimit` im Beispiel).

**Ein Replikat.** Führen Sie einen Pod mit der `Recreate` Strategie aus. Eine Wiederherstellung bringt nur den Pod, der
sie ausführt, in Wartung: ein zweiter Pod würde während der Wiederherstellung weiter auf Anfragen antworten und Schreibvorgänge durchführen.
Mit einem Volume ermöglicht `ReadWriteOnce` dennoch einen Pod. Sitzungen, E-Mails, geplante Aufgaben und (mit
S3) Anlagen und hochgeladene Sicherungen befinden sich außerhalb des Pods, also fährt ein neuer Pod nach einem Neustart dort fort, wo der
vorherige aufgehört hat.

**Ein Upgrade** ist das Ändern des Bildetags. Der neue Pod migriert die Datenbank beim Start; erstellen Sie zunächst eine
Datenbank-Sicherung, wie in [Upgrade](#upgrading) beschrieben.

**Einstellungen ändern.** BuggyWuggy liest das ConfigMap und die Secrets nur beim Start: nach
`kubectl apply` einer geänderten ConfigMap oder Secret, starten Sie einen neuen Pod mit
`kubectl rollout restart deployment/buggywuggy`. (Ein geändertes Bild oder Deployment startet einen neuen Pod
selbstständig.)

**Der Bucket beim Start.** Mit S3 prüft BuggyWuggy den Bucket beim Start und startet nicht ohne ihn: Objekt-Speicher, der im selben Cluster auf einem Volume eines Knotens läuft (wie
local-path) hält BuggyWuggy währenddessen offline, solange dieser Knoten nicht erreichbar ist.

**Sicherungen.** sichern Sie die Datenbank mit Ihren PostgreSQL-Tools und den Bucket (Versionierung oder
Replikation des Objekt-Speichers) oder das Volume (Snapshots); oder laden Sie eine vollständige Sicherung herunter unter **Verwaltung → Sicherung**. Bewahren Sie das Secret mit den Schlüsseln getrennt von diesen auf.

## Verwaltung {#administration}

Nutzer mit der globalen Berechtigung *BuggyWuggy verwalten* (standardmäßig die Gruppe
`administrators`) sehen **Verwaltung** in der oberen Leiste. Sie enthält folgende Seiten:

- **Nutzer**: Nutzer finden, erstellen und bearbeiten. Auf der Seite eines Nutzers können Sie den Namen und die
  E-Mail ändern, das Konto deaktivieren, ein neues Passwort setzen und Gruppenmitgliedschaften ändern. Nur
  Systemadministratoren können andere Systemadministratoren erstellen oder verwalten.
  - Neue Nutzer werden der Gruppe `users` hinzugefügt.
  - Deaktivierte Nutzer können sich nicht anmelden, ihr Name bleibt jedoch in ihren Vorgängen und Anmerkungen. 
    BuggyWuggy löscht Nutzer nicht.
  - Das Festlegen eines Passworts oder das Deaktivieren eines Nutzers meldet diesen Nutzer überall ab.
  - **Zwei-Faktor-Login zurücksetzen** verpflichtet den Nutzer, bei der nächsten Anmeldung einen neuen zweiten Faktor einzurichten;
    siehe [Zwei-Faktor-Login](#two-factor-login).
- **Gruppen**: Gruppen erstellen, umbenennen und löschen und deren Mitglieder verwalten. Die eingebauten Gruppen
  `administrators` und `users` können nicht umbenannt oder gelöscht werden.
- **Globale Berechtigungen**: welche Gruppen BuggyWuggy verwalten, Projekte erstellen und Nutzer durchsuchen dürfen.
- **Genehmigungsregelungen** und **Projektrollen**: was jede Rolle in Projekten tun darf; siehe
  *Genehmigungsregelungen* im [Benutzerhandbuch](user-guide.md#permission-schemes).
- **Board**: das Standardboard: die Säulen, Schwimmläufe und Anzahl der Tage, die gelöste Vorgänge bleiben,
  für jedes Projekt, das keine eigenen Säulen hat. Eine neue Installation hat *To Do*,
  *In Progress* und *Done*, eine pro Statuskategorie. Projektleiter können ihren
  Projekten eigene Säulen geben; siehe *Das Board* im [Benutzerhandbuch](user-guide.md#the-board).
- **Zeiterfassung**: die **Währung** von Budgets, Sätzen und Kosten (ein ISO 4217-Code wie
  `EUR`; nur zur Anzeige, das Ändern bewirkt keine Umrechnung von Beträgen) und die **Stunden pro Tag**, wie viele
  Stunden `1d` bedeuten, wenn Nutzer Zeitaufwand eingeben (Standard 8; es beeinflusst nur, wie Eingaben gelesen werden, gebuchte
  Zeit wird in Minuten gespeichert). Budgets und Kostensätze werden pro Projekt von dessen Haushaltsverwaltern festgelegt; siehe *Zeiterfassung* im [Benutzerhandbuch](user-guide.md#time-tracking).
- **Berichte**: der Firmenname, das Logo und die Papiergröße von PDF- und ODT-Berichten; siehe
  [Berichte](#reports).
- **E-Mail**: der Status des E-Mail-Servers mit **Testmail versenden** und der verwendeten Konfigurationsdatei, die E-Mail-Vorlagen, die Sprachen, in denen E-Mails verfügbar sind, und E-Mails, die nicht gesendet werden konnten. Eine Sprache kann aktiviert oder deaktiviert, als Standard gesetzt, hinzugefügt und gelöscht werden; die Standard-Sprache kann nicht deaktiviert oder gelöscht werden. Fehlgeschlagene E-Mails können erneut gesendet oder verworfen werden.
- **Einfuhr**: Vorgänge eines anderen Vorgangstrackers in BuggyWuggy kopieren; siehe
  [Importieren von anderen Trackern](#importing-from-other-trackers).
- **Webhooks**: was mit Vorgängen geschieht, an ein anderes Programm übermitteln; siehe [Webhooks](#webhooks).
- **Prozessvorlagen**: die Bibliothek, die unter *Aus Vorlage…* in jedem Projekt angeboten wird; siehe
  [Prozessvorlagen](#process-templates).
- **Speicher**: wo die Anlagen gespeichert sind; testen Sie die Verbindung, die S3-Einstellungen, verschieben Sie die
  Anlagen zwischen dem Datenverzeichnis und S3 und prüfen Sie sie; siehe [Speicher](#storage).
- **Backup**: ein vollständiges Backup herunterladen oder wiederherstellen; siehe
  [Von der Web-Oberfläche](#from-the-web-interface).
- **Spende**: das Projekt unterstützen; siehe [Spende](#donation).

### Speicher {#storage}

**Verwaltung → Speicher** zeigt an, wo die Anlagen gespeichert sind (im Datenverzeichnis oder in der S3-Objekt-Speicher), wie viele es sind und deren Größe sowie den verfügbaren Speicherplatz auf der Festplatte.

**Verbindung testen** schreibt eine kleine Datei, liest sie erneut und löscht sie mit den gespeicherten Einstellungen und zeigt jeden Schritt mit der Zeit an, oder den Fehler, wie er vom Speicher gegeben wurde (solcher Bucket nicht vorhanden, Zugriff verweigert, falsche Region).

**S3-Einstellungen.** Bucket, Präfix, Endpunkt, Region, Pfestil-Zugriff, Zugriffsschlüssel und dessen Geheimnis, wie in [Anlagen-Speicher](#attachment-storage). Beim Speichern werden sie zuerst getestet: Einstellungen, die nicht funktionieren, werden nicht gespeichert. Das Geheimnis wird mit dem [Schlüssel für Geheimnisse](#keys-for-secrets) des Speichers verschlüsselt gespeichert und wird nie erneut angezeigt; ohne diesen Schlüssel kann das Geheimnis nicht hier gespeichert werden (geben Sie ihn als `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` an). Eine Einstellung, die in der Konfigurationsdatei oder als Umgebungsvariable gegeben ist, wird angezeigt, kann aber nicht geändert werden, mit einem "?", das angibt, woher sie stammt. Solange die Anlagen oder alte Kopien davon in S3 sind, kann der Bucket nicht auf einen geändert werden, der sie nicht enthält.

**Verschieben der Anlagen** vom Datenverzeichnis nach S3 oder umgekehrt:

1. Füllen Sie die S3-Einstellungen aus und speichern Sie sie (für das Verschieben nach S3), und testen Sie sie.
2. Klicken Sie auf **Nach S3 verschieben** (oder **In das Datenverzeichnis verschieben**). Ein Hintergrundauftrag kopiert jede Anlage und überprüft jede Kopie mit ihrem SHA-256-Prüfsummen; BuggyWuggy läuft weiter, und Anlagen, die währenddessen hinzugefügt oder gelöscht wurden, werden mitgenommen. Die Seite zeigt den Fortschritt an; der Auftrag kann abgebrochen werden und läuft nach einem Neustart weiter.
3. Wenn alles kopiert ist, wechselt BuggyWuggy in einem Schritt zum anderen Speicher: neue Anlagen werden dort gespeichert, und das Lesen fällt zurück auf den alten Speicher für alles, was nicht gefunden wird.
4. Die alten Kopien bleiben. Führen Sie **Anhänge prüfen** und dann **Alte Kopien entfernen** aus. Bis Sie das tun, kopiert **Verschieben** nur das, was seitdem hinzugefügt wurde.

Eine fehlende Anlage oder eine Kopie mit einer anderen Prüfsumme (die Originaldatei ist beschädigt), stoppt das Verschieben vor dem Wechsel; die Seite listet sie mit ihrem Vorgang auf. Nichts wird dann gewechselt, und Sie können sie beheben und erneut verschieben: was bereits kopiert wurde, wird übersprungen.

Nicht möglich während einer Wiederherstellung oder eines Imports, und eine Wiederherstellung wartet auf ein Verschieben. Wenn der Speichertyp in der Konfigurationsdatei oder in der Umgebung (`BUGGYWUGGY_ATTACHMENT_STORAGE`, wie bei Kubernetes) festgelegt ist, wird die Seite nicht verschoben: siehe [Manuelles Verschieben von Anlagen](#moving-attachments-by-hand).

**Anhänge prüfen** vergleicht jede Anlage der Datenbank mit dem Speicher: vorhanden und der richtigen Größe, und mit **Auch die SHA-256-Prüfsummen vergleichen** auch den Inhalt (liest jede Datei, also langsamer). Es wird nichts geändert; die Seite listet das Falsche auf.

**Eine Wiederherstellung behält die Speichereinstellungen** der Installation, auf der sie wiederhergestellt wird, nie die der Sicherungskopie: eine Testinstallation, die aus einer Produktions-Sicherungskopie wiederhergestellt wird, schreibt nicht in den Produktions-Bucket. Die Anlagen der Sicherungskopie werden im aktuellen Speicher gespeichert.

### Berichte {#reports}

Benutzer können Testskripte, Testberichte, Vorganglisten, Vorgänge, Zeitaufwand und Freigabehinweise als
PDF oder ODT exportieren; siehe *Exportieren und Drucken* im
[Benutzerhandbuch](user-guide.md#exporting-and-printing). **Verwaltung → Berichte** legt fest,
was alle Berichte gemeinsam haben:

- **Organisation**: der Name am oberen Rand jeder Seite, neben dem Logo. Eine neue Installation
  hat *BuggyWuggy*; lassen Sie ihn leer, um keinen Namen anzuzeigen.
- **Logo**: oben links auf jeder Seite. Eine neue Installation hat das BuggyWuggy-Logo. **Logo hochladen**
  ersetzt es durch Ihr eigenes Logo: ein PNG oder JPEG mit maximal 512 KB, maximal 10 mm hoch und
  60 mm breit. Verwenden Sie ein Bild mit transparentem oder weißem Hintergrund, mindestens 300 Pixel hoch
  für scharfe Drucke. **Logo entfernen** entfernt das Logo; **BuggyWuggy-Logo verwenden** setzt
  das Standardlogo wieder her (ein Update von BuggyWuggy kann eine neuere Version davon bringen).
- **Papierformat**: *Automatisch* wählt Letter für Benutzer, deren Browser-Sprache aus den Vereinigten
  Staaten oder Kanada stammt (`en-US`, `fr-CA`, …) und A4 für alle anderen. Wählen Sie *A4* oder *Letter*, um
  ein Format für alle zu verwenden.
- **Beispiel**: ein einseitiges PDF oder ODT, um den Kopf- und Fußzeile sowie das Papierformat zu prüfen.

Der Fußzeile jeder Seite wird angezeigt, wer den Bericht erstellt hat, die Seitenzahl und *Erstellt mit
BuggyWuggy, open source software*. Während die Installation das Projekt mit einer Spende unterstützt
(siehe [Spende](#donation)), wird *Diese Organisation unterstützt das Projekt mit einer Spende.
Vielen Dank!* hinzugefügt; andernfalls wird `buggywuggy.org` hinzugefügt.

Jeder Bericht enthält nur, was der Benutzer auf dem Bildschirm sehen kann: Vorgänge, die der Benutzer
nicht sehen kann, werden weggelassen, und Kosten werden nur den Haushaltsverwaltern des Projekts angezeigt.

Zwei Grenzwerte verhindern, dass große Berichte den Server verlangsamen; ein Bericht, der einen Grenzwert überschreitet,
wird mit einer Nachricht abgelehnt, die angibt, wie viele Einträge vorhanden sind:

| Variable | Standard | Bedeutung |
|---|---|---|
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | Die maximale Anzahl an Vorgängen in einer Vorgangliste. |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | Die maximale Anzahl an Zeiteinträgen in einem Zeitsbericht. |

Berichte werden mit den Noto-Schriften erstellt, die lateinische, griechische und kyrillische Schrift abdecken. **PDF/A**
(PDF/A-2b, für Archivierung) kann bei der Exportierung eines PDFs gewählt werden; es fügt die Schriften und einen Farbprofil hinzu und ist etwas größer.

### Sprachen {#languages}

BuggyWuggy ist auf **Englisch** und **Niederländisch** verfügbar: die Web-Oberfläche, die Nachrichten des Servers,
die E-Mail-Vorlagen und die Prozessvorlagen. Die Hilfeseiten sind auf Englisch verfasst; ein
Kapitel, das übersetzt wurde, wird in der Sprache des Nutzers angezeigt, mit einem Wechsel auf den englischen
Text, und einer Notiz, wenn die Übersetzung älter ist als das englische Kapitel (siehe
*Die Hilfeseiten* in [BuggyWuggy übersetzen](../../translating.md)).

Jeder Nutzer liest BuggyWuggy in einer Sprache, die in dieser Reihenfolge ausgewählt wird:

1. die Sprache in ihrem [Profil](user-guide.md#your-profile), wenn diese Sprache aktiviert ist;
2. andernfalls die erste aktivierte Sprache ihres Browsers (`nl-BE` entspricht `nl`);
3. andernfalls die **Standard-Sprache** der Installation.

Bevor sich ein Nutzer anmeldet, folgt die Anmeldeseite dem Browser und hat ein kleines Sprachmenü; die
Auswahl wird in diesem Browser gespeichert. E-Mails haben keinen Browser: sie sind in der Sprache des Profils, oder
in der Standard-Sprache. Skripte mit einem [API-Token](#automating-with-the-rest-api) erhalten
Nachrichten in der Sprache des Nutzers des Tokens.

Auf **Verwaltung → E-Mail → Sprachen** können Sie Sprachen aktivieren und deaktivieren, die
Standard-Sprache wählen und neue hinzufügen. Die Tabelle zeigt pro Sprache, was übersetzt ist: die Web-Oberfläche,
die Servernachrichten und die E-Mail-Vorlagen (eingebaut oder von einem
Administrator verfasst). Eine Sprache kann aktiviert werden, bevor die Web-Oberfläche in diese Sprache übersetzt ist,
zum Beispiel um E-Mail-Vorlagen in dieser Sprache zu schreiben; die Oberfläche wird dann auf Englisch angezeigt, mit Daten
und Zahlen in dieser Sprache. Namen, die Administratoren eingeben, wie Vorgangstypen, Status,
Prioritäten und Projektrollen, werden nicht übersetzt: sie werden so angezeigt, wie sie eingegeben wurden.

Eine neue Übersetzung wird als Dateien hinzugefügt, ohne den Code zu ändern; siehe
[BuggyWuggy übersetzen](../../translating.md).

### E-Mail-Vorlagen {#mail-templates}

Jede E-Mail, die BuggyWuggy sendet, hat eine Vorlage pro Sprache, die Administratoren unter
**Verwaltung → E-Mail** ändern können: Vorgang erstellt, aktualisiert, zugewiesen, Status geändert, Anmerkungen hinzugefügt,
Anlage hinzugefügt, Vorgang gelöscht, die Test-E-Mail und drei für Prozesse: *Ihr Zugriff*, *Prozess
angestiegen* und *Prozess abgeschlossen* (mit den Schlüsselwörtern `{{process.name}}`, `{{process.key}}`,
`{{process.url}}` und `{{process.reason}}`). BuggyWuggy kommt mit Vorlagen in Englisch
und Niederländisch. Nutzer erhalten E-Mails in der Sprache ihres Profils; wenn diese Sprache nicht
aktiviert ist, oder keine Vorlage hat, wird die Standardsprache verwendet.

Eine Vorlage hat ein Betreff- und einen Textkörper in HTML. **Schlüsselwörter** zwischen doppelten Klammern, wie
`{{issue.key}}` oder `{{recipient.name}}`, werden durch Informationen über den Vorgang und den
Empfänger ersetzt. Das Feld neben dem Editor listet die Schlüsselwörter der Vorlage mit einer
Erklärung in Ihrer eigenen Sprache auf (wählen Sie diese in Ihrem Profil aus); klicken Sie auf eines, um es einzufügen.

- Werte von Schlüsselwörtern werden als Text eingefügt: HTML in einer Zusammenfassung eines Vorgangs wird angezeigt, nie ausgeführt.
- *Block*-Schlüsselwörter, wie `{{changes}}` (eine Tabelle, was geändert wurde) und `{{comments}}`, fügen
  fertiges HTML ein und können nur im Textkörper verwendet werden.
- Unbekannte Schlüsselwörter und nicht geschlossene Klammern werden mit ihrer Zeilennummer gemeldet, wenn Sie speichern.
- Skripte, Formulare, Ereignisbehandler und Stylesheets werden aus dem HTML entfernt; verwenden Sie `style`
  Attribute für die Formatierung. Der Textteil der E-Mail wird automatisch aus dem HTML erstellt.
- **Vorschau** zeigt die E-Mail mit Beispiel-Daten an, **Test an mich senden** sendet sie an Ihre eigene
  Adresse, und **Zurücksetzen auf Standard** ruft die integrierte Vorlage wieder herauf.

Mehrere Änderungen durch eine Person an einem Vorgang innerhalb von etwa einer Minute werden als eine E-Mail gesendet. Ihre
Vorlage wird von der wichtigsten Änderung bestimmt: ein neuer Vorgang, dann ein Kommentar, ein Status-
wechsel, eine Zuweisung, und andernfalls *Vorgang aktualisiert*.

### Prozessvorlagen {#process-templates}

**Verwaltung → Prozessvorlagen** verwaltet die Bibliothek, die Personen mit *Prozessschöpfer* unter **Prozesse → Aus dem Template...** sehen (siehe *Export und Import* im
[Benutzerhandbuch](user-guide.md#export-and-import) für das Dateiformat).

- **Vorlagen von BuggyWuggy** sind in allen acht Sprachen von BuggyWuggy vorhanden und werden vom Programm selbst gelesen, also
  sind sie direkt nach der ersten Installation vorhanden und eine neue Version bringt neue Beispiele mit.
  Nutzer sehen sie in der Sprache ihres Profils, andernfalls in der Standard-Sprache, andernfalls
  in Englisch. Sie können nicht geändert oder gelöscht werden: **Hüllen** beendet das Angebot einer Vorlage (**Wiedersehen** bringt
  sie zurück), und **Kopieren als eigenes Template** erstellt eine Kopie, die geändert werden kann.
- **Eigene Vorlagen** werden in einer Sprache geschrieben, die bei der Speicherung gewählt wird, und werden allen Nutzern angeboten.
  **Neue Vorlage** öffnet einen YAML-Editor; die Datei wird wie bei einem Import geprüft und abgewiesen, mit
  der Zeile des ersten Problems, wenn sie nicht gültig ist. **Als Template speichern** im **⋯** Menü einer
  Prozessdefinition speichert diese Definition in Ihrer Sprache. Eine eigene Vorlage kann Nutzer, Gruppen und Testfälle nennen; ihre Verwendung in einem Projekt löst sie wie bei einem Import.

Projekteinstellungen (Details, Komponenten, Versionen und Personen in Rollen) befinden sich auf der **Projekteinstellungen**-Seite jedes Projekts; siehe das [Benutzerhandbuch](user-guide.md#project-settings). Archivieren,
Löschen und Ändern des Schlüssels eines Projekts kann nur von BuggyWuggy-Administratoren durchgeführt werden.

Globale Genehmigungen werden in der Login-Sitzung gespeichert. Wenn eine Gruppe eine globale
Genehmigung gewinnt oder verliert oder jemand eine solche Gruppe beitritt oder verlässt, werden die betroffenen Nutzer abgemeldet und erhalten
die neuen Genehmigungen, wenn sie sich erneut anmelden. Dies gilt auch für Sie, wenn Sie eine Gruppe ändern, zu der Sie gehören. Um Ausfälle zu vermeiden, können Sie *BuggyWuggy verwalten* nicht von einer Gruppe entziehen, die Ihre einzige Quelle dafür ist; Systemadministratoren behalten immer jede Genehmigung.

### Import aus anderen Trackern {#importing-from-other-trackers}

**Verwaltung → Einfuhr** kopiert Vorgänge aus einem anderen Tracker in ein BuggyWuggy-Projekt, einschließlich
der Anmerkungen, Anlagen und Historie. Bugzilla (5.0 und neuer), Forgejo (es umfasst auch Gitea
und codeberg.org), GitHub (github.com und GitHub Enterprise Server), GitLab (gitlab.com und
selbstverwaltet), Jira (Cloud, oder Server / Data Center an Ihrer eigenen Adresse), MantisBT (2.0 und
neuer), Redmine und Trac sind verfügbar.

**Eine Einfuhr liest nur.** Sie verändert nie etwas in der Quelle: der Importer kann nur
Leseanfragen (GET) senden, also nichts schreiben, schließen, kommentieren oder beschriften. Ein Token mit
schreibgeschützten Berechtigungen reicht aus. Die einzige Ausnahme ist Trac, dessen XML-RPC-Schnittstelle nur
POST-Anfragen annimmt, auch zum Lesen: dort kann der Importer nur eine festgelegte Liste von Methoden aufrufen, die
lesen (wie `ticket.get` und `ticket.changeLog`); jede andere Methode wird abgelehnt, bevor etwas
gesendet wird.

#### Forgejo {#forgejo}

Die Importfunktion liest ein Forgejo-Repository über die REST-API von Forgejo. Ein Assistent führt Sie durch vier Schritte:

1. **Verbindung.** Geben Sie die Adresse des Forgejo-Servers (z. B. `https://codeberg.org`) ein und geben Sie optional einen Zugriffstoken ein, und klicken Sie auf **Test connection**.
   - Ohne Token können nur öffentliche Repositories gelesen werden.
   - Erstellen Sie einen Token in Forgejo unter *Settings → Applications*, mit Lesezugriff auf
     Repositories, Vorgänge und Benutzer.
   - Mit dem Token eines Forgejo-Administrators sieht BuggyWuggy auch E-Mail-Adressen, sodass mehr
     Personen auf ihre bestehende BuggyWuggy-Konto abgebildet werden.
2. **Repository.** Suchen Sie nach dem Repository oder geben Sie `owner/repository` ein, und wählen Sie das
   Projekt aus, in das importiert werden soll: ein neues Projekt (Schlüssel und Name werden aus dem Repository befüllt) oder
   ein bestehendes.
3. **Zuordnung.** BuggyWuggy zählt die Vorgänge, Anmerkungen und Meilensteine und listet die Labels und
   die Personen auf, die Vorgänge gemeldet haben oder zugewiesen sind.
   - **Vorgangstyp** für Vorgänge, deren Labels keinen festlegen.
   - **Labels**: jedes Label bleibt als Label (Leerzeichen werden zu Bindestrichen), legt den Vorgangstyp oder
     die Priorität fest oder wird weggelassen. Häufige Namen wie `bug`, `kind/bug` oder `priority/high`
     werden vorgeschlagen.
   - **Menschen**: Wählen Sie das BuggyWuggy-Konto für jede Person aus, oder lassen Sie es auf *Automatisch*:
     BuggyWuggy sucht dann nach einem Konto mit der gleichen E-Mail-Adresse, dann mit dem gleichen
     Benutzernamen, und erstellt andernfalls einen *Platzhalter*: ein inaktives Konto ohne Passwort oder
     E-Mail-Adresse, benannt nach dem Forgejo-Benutzer. Kommentatoren werden immer automatisch abgebildet.
4. **Start.** Der Import läuft im Hintergrund; die Seite zeigt den Fortschritt und einen Log, und
   hat einen **Cancel import**-Button. Nur ein Import läuft gleichzeitig.

Was importiert wird:

| Forgejo | BuggyWuggy |
|---|---|
| Vorgang (keine Pull-Requests) | Vorgang mit einer **neuen Nummer** im Projekt, in der Reihenfolge der Forgejo-Nummern. Die ursprüngliche (z. B. `forgejo/website#12`) mit einem Link wird als *Imported from* auf dem Vorgang und in seiner Historie angezeigt. |
| Titel, Beschreibung, Frist | Zusammenfassung, Beschreibung, Fälligkeitsdatum |
| Offen / geschlossen | Der erste Status des Projekts, oder *Wieder geöffnet* wenn es wieder geöffnet wurde; *Geschlossen* mit der Standardlösung. |
| Autor, Zuweiser | Gemeldet von; der erste Zuweiser wird als Zuweiser, alle Zuweiser werden als Beobachter. |
| Labels | Labels, Vorgangstyp oder Priorität, wie im Assistenten gewählt |
| Meilensteine | Projektversionen (geschlossene Meilensteine als veröffentlicht), und die Fixversion ihrer Vorgänge |
| Kommentare | Kommentare mit ihrem ursprünglichen Autor und Datum; Kommentatoren werden als Beobachter. |
| Anlagen von Vorgängen und Kommentaren | Anlagen. Größere Dateien als `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` werden nicht kopiert; der Text behält einen Link zur Originaldatei. |
| Abhängigkeiten | *Blocks*-Links |
| Pull-Requests, die den Vorgang erwähnen | **Externe Links** auf dem Vorgang, zum Pull-Request auf Forgejo |
| Zeitstrahl (Titel, Labels, Zuweiser, Meilenstein, Frist, Schließen, Wieder öffnen) | Historie, mit dem ursprünglichen Autor und Datum |
| `#12`, `owner/repo#12` und Anlagenlinks in Texten | Der Schlüssel des importierten Vorgangs und ein Link zur kopierten Anlage; andere Referenzen werden zu Links zu Forgejo. Codeblöcke werden nicht geändert. |

Nicht importiert: Pull-Requests selbst, Reaktionen, Zeiterfassung, Projektboards und
ob ein Vorgang festgepinnt oder gesperrt war. Forgejo zeigt gelöschte Konten als *Ghost* an; sie werden zu einem
Platzhalter namens `Ghost`.

**Grenzwerte.** Forgejo-Server können die Anzahl der Anfragen beschränken (codeberg.org erlaubt 2000 pro
10 Minuten). BuggyWuggy liest den Grenzwert aus den Antworten des Servers und wartet, wenn er fast
ausgeschöpft ist. Ein Import macht ungefähr drei Anfragen pro Vorgang, plus eine pro Anlage.

#### GitHub {#github}

Die GitHub-Importfunktion liest einen Repository über die REST-API von GitHub mit demselben vierstufigen Assistenten wie Forgejo.

1. **Verbindung.** Die Adresse ist `https://github.com`, oder die Adresse Ihres GitHub Enterprise Servers (BuggyWuggy findet seine API unter `/api/v3`). **Ein Token ist erforderlich**:
   ohne ein Token erlaubt GitHub nur 60 Anfragen pro Stunde.
   - Erstellen Sie ein *fein granulares persönliches Zugriffstoken* unter *Einstellungen → Entwickler-Einstellungen →
     Persönliche Zugriffstoken*, für das Repository mit nur Lesezugriff auf **Vorgänge** und
     **Metadaten**. Ein *klassisches* Token benötigt den `repo` Bereich für private Repositories und keinen Bereich
     für öffentliche.
   - Das Token benötigt nie Schreibzugriff: der Importer liest nur.
2. **Repository**, 3. **Zuordnung** und 4. **Start** funktionieren wie bei Forgejo. Die *Vorgangstypen* von GitHub
   (Bug, Feature, Task, …) werden mit den Labels als `type:Bug` usw. aufgelistet, sodass Sie sie einem BuggyWuggy-Vorgangstyp zuordnen können. Personen werden über die öffentliche E-Mail-Adresse ihres GitHub-Profils abgeglichen, dann über den Benutzernamen; Anzeigename stammt aus ihrem Profil.

Was importiert wird, wo es sich von Forgejo unterscheidet:

| GitHub | BuggyWuggy |
|---|---|
| Geschlossen als *abgeschlossen* / *nicht geplant* / *Doppelung* | Lösung: die Standardlösung / *Wird nicht behoben* / *Doppelung* (die Standardlösung, wenn diese nicht vorhanden sind) |
| Vorgangstyp | Der gewählte Vorgangstyp für `type:Name` im Assistenten |
| Untervorgänge | Ein Untervorgang eines Standardvorgangs wird zu seiner **Unteraufgabe**; ein Untervorgang eines Vorgangs, der zu einem Epik geworden ist, erhält ihn als Elternteil. Tiefere Ebenen und Untervorgänge in anderen Repositories werden zu *verknüpft mit* Links. |
| *Blockiert von* | *Blockiert* Links |
| Bilder und Dateien in Texten (`github.com/user-attachments/…`, `user-images.githubusercontent.com/…`) | Anlagen, und der Text verlinkt auf die Kopie. GitHub hat keine Liste der Anlagen; BuggyWuggy findet sie in den Texten. |
| Vollständige Links zu Vorgängen des Repositorys | Der Schlüssel des importierten Vorgangs |
| Zeitachse (Kommentare, Titel, Labels, Zugewiesene, Meilenstein, Schließen, Wiederöffnen, Verweise aus Pull-Requests) | Kommentare und Historie mit dem ursprünglichen Autor und Datum |

GitHub sendet Dateien von temporären Adressen an andere Orte (eine Weiterleitung); BuggyWuggy lädt sie
**ohne** das Token herunter, das nur an die API geht. Dateien von privaten Repositories können daher
häufig nicht kopiert werden; der Text behält den Link zum Original und der Log hat eine Warnung.

**Grenzwerte für Anfragen.** Mit einem Token erlaubt GitHub 5000 Anfragen pro Stunde. Ein Import erzeugt ungefähr zwei
Anfragen pro Vorgang (mehr bei Vorgängen mit Untervorgängen, Abhängigkeiten oder mehr als 100 Zeitachsen-
Einträgen), eine pro Anlage und eine pro Person. Wenn der Grenzwert erreicht ist, wartet der Import
bis GitHub ihn zurücksetzt, maximal eine Stunde; die Statuszeile zeigt bis wann an.

#### GitLab {#gitlab}

Die GitLab-Importfunktion liest ein Projekt über GitLab's REST API (v4) mit demselben vierstufigen
Assistenten.

1. **Verbindung.** Die Adresse ist `https://gitlab.com`, oder die Adresse Ihres eigenen GitLab
   (einschließlich des Pfades, z. B. `https://example.org/gitlab`; BuggyWuggy findet die API unter
   `/api/v4`). Ein Token ist für öffentliche Projekte auf einem eigenen GitLab optional, aber
   gitlab.com und die meisten anderen großen öffentlichen Server (wie gitlab.gnome.org) zeigen Bezeichnungen,
   Kommentare und Historie nur für angemeldete Benutzer an: dort reicht ein Token eines kostenlosen Kontos aus.
   *Verbindung testen* ohne Token prüft dies bereits.
   - Erstellen Sie ein persönliches, projekt- oder gruppenbasiertes Zugriffstoken mit dem **Bereich `read_api`** unter
     *Einstellungen → Zugriffstoken*. Es braucht nie mehr: der Importer liest nur.
   - Mit dem Token eines GitLab-Administrators oder für Personen, die ihre E-Mail-Adresse
     öffentlich gemacht haben, kann BuggyWuggy Personen anhand der E-Mail-Adresse auf bestehende Konten abgleichen.
2. **Repository.** Projekte können in Untergruppen sein: suchen Sie oder geben Sie den vollständigen Pfad ein, z. B.
   `group/subgroup/project`.
3. **Zuordnung** und 4. **Beginn** funktionieren wie bei Forgejo. GitLab's Vorgangstypen außer *issue*
   (*incident*, *test case*, *task*) werden als `type:Incident` usw. gelistet; sie werden nicht importiert, es sei denn,
   Sie ordnen sie einem Vorgangstyp zu.

Was importiert wird, wo sich Unterschiede zu Forgejo ergeben:

| GitLab | BuggyWuggy |
|---|---|
| Notes | Kommentare. **Interne Notizen werden nicht importiert**: BuggyWuggy hat keine internen Kommentare, daher wären sie für jeden sichtbar, der das Projekt durchsuchen kann. |
| Systemnotizen und Ressourcenevents (Bezeichnungen, Meilenstein, Schließen, Wiederöffnen, Titel, Zuweisungen, Fälligkeitsdatum) | Historie mit dem ursprünglichen Autor und Datum. Änderungen an Titel, Zuweisung und Fälligkeitsdatum werden aus GitLab's (Englischen) Systemnotizen gelesen. |
| Vertrauliche Vorgänge | **Beschränkte Vorgänge**, mit dem Melder als Zuschauer; der Zuweisungsempfänger sieht den beschränkten Vorgang ohnehin, ebenso wie alle, die *Beschränkte Vorgänge ansehen* im Projekt haben. Imports vor BuggyWuggy 3.6 haben diesen Vorgängen stattdessen die Bezeichnung `confidential` gegeben und sie sichtbar gelassen. |
| Verknüpfte Vorgänge: *is blocked by* / *relates to* | *Blocks* / *Relates* Links |
| Merge-Anfragen, die mit dem Vorgang verbunden sind | **Externe Links** zur Merge-Anfrage |
| Uploads in Texten (`/uploads/…`) | Anlagen, und der Text verlinkt auf die Kopie. BuggyWuggy verwendet die Uploads-API (GitLab 17.4 und später) und andernfalls die Webadresse des Projekts. |
| `#12`, `group/project#12`, Links zu `…/-/issues/12` | Der Schlüssel des importierten Vorgangs; andere Referenzen werden zu Links auf GitLab. `!12` (Merge-Anfragen) bleibt so, wie es ist. |

Nicht importiert: Epics, Iterationen, Gewicht, Zeiterfassung, Award-Emojis und die Aufgabenhierarchie
(Kindaufgaben werden als separate Vorgänge importiert, ohne Elternteil). 

**Grenzwerte für Anfragen.** gitlab.com erlaubt etwa 2000 API-Anfragen pro Minute mit einem Token. Ein Import erzeugt
etwa sieben Anfragen pro Vorgang, plus eine pro Anlage und eine pro Person.

#### Jira {#jira}

Die Jira-Importfunktion liest ein Jira-Projekt über die REST API v2, die sowohl Jira Cloud als auch Jira Server / Data Center besitzen, mit demselben vierstufigen Assistenten.

1. **Verbindung.** Die Adresse Ihrer Jira: `https://your-site.atlassian.net` für Jira Cloud,
   oder die Adresse Ihres eigenen Servers, einschließlich des Pfades (z. B. `https://example.org/jira`). Ein Link zu einer
   Seite von Jira (`…/browse/ABC-1`) funktioniert ebenfalls.
   - **Jira Cloud:** Ihre E-Mail-Adresse und ein **API-Token** (*Kontoeinstellungen → Sicherheit →
     Erstellen und verwalten von API-Token*). Wählen Sie bei Bedarf ein Token ohne Schreibrechte.
   - **Jira Server / Data Center:** ein **persönliches Zugriffstoken** (*Profil → Persönliche Zugriffstoken*,
     Jira 8.14 und später) mit leerem Benutzernamen-Feld, oder Ihren Benutzernamen und
     Ihr Passwort.
   - Eine öffentliche Jira kann ohne Anmeldung gelesen werden.
   Das Konto benötigt nur die Berechtigung, das Projekt zu durchsuchen; der Importer ändert nie etwas in Jira.
2. **Projekt.** Suchen Sie nach einem Teil des Namens oder geben Sie den Projektschlüssel (`ABC`) ein. Für ein neues
   BuggyWuggy-Projekt werden der Jira-Schlüssel und der Name vorgeschlagen.
3. **Zuordnung.** Neben den Labels von Jira listet der Assistent die **Issue-Typen** von Jira als `type:Bug`,
   die **Prioritäten** als `priority/Major` und die **Komponenten** als `component/Backend` auf. Die
   Vorschläge ordnen Issue-Typen und Prioritäten mit demselben (oder einem gemeinsamen) Namen, `type:Epic` zu
   dem Epictyp und Komponenten zu den Komponenten des Projekts; ändern Sie, was Sie möchten.
4. **Start** funktioniert wie bei Forgejo.

Was importiert wird:

| Jira | BuggyWuggy |
|---|---|
| Zusammenfassung, Beschreibung, Gemeldet von, Zugewiesen an, Fälligkeitsdatum, erstellt, aktualisiert, aufgelöst | Die gleichen Felder. Texte werden aus dem Jira-Wiki-Format in Markdown konvertiert. |
| Status | Offen oder geschlossen (Statuskategorie *Erledigt*); die Lösung setzt *Behoben/*Erledigt*, *Wird nicht behoben* oder *Doppelte Eintragung*. Andere Status, wie *In Bearbeitung*, werden als offen dargestellt. |
| Issue-Typ, Priorität, Komponenten, Labels | Wie im Assistenten zugeordnet |
| Fix-Versions | Versionen des Projekts; ein Issue erhält seine **erste** Fix-Version. Versionen behalten ihr Veröffentlichungsdatum und ihren Veröffentlichungszustand. |
| Anmerkungen | Anmerkungen. **Anmerkungen, die auf eine Rolle oder Gruppe beschränkt sind, und interne Anmerkungen von Jira Service Management, werden nicht importiert**: sie wären für jeden sichtbar, der das Projekt durchsuchen kann. |
| Änderungsprotokoll (Zusammenfassung, Labels, Typ, Priorität, Komponenten, Zugewiesen an, Fix-Version, Fälligkeitsdatum, Status, Lösung) | Historie mit dem ursprünglichen Autor und Datum |
| Unteraufgaben und die Issues in einem Epik | Unteraufgaben und Issues im Epik (wenn `type:Epic` auf den Epictyp abgebildet wird) |
| Issue-Links | Links des Linktyps mit demselben Namen (*Blockiert*, *Doppelte Eintragung*, *Kloner*, *Verknüpft*), andere Linktypen als *Verknüpft*. Links zu Issues, die nicht importiert wurden, werden weggelassen. |
| Web-Links (Remote-Links) | **Externe Links**; Links zu Pull- oder Merge-Anfragen werden entsprechend markiert |
| Anlagen | Anlagen; `!image.png!` und `[^file.pdf]` in Texten verweisen auf die Kopie. |
| Issues mit einer Sicherheitsstufe | **Beschränkte Issues**, mit dem Berichterstatter als Zuschauer; der Zugewiesene sieht eine beschränkte Issue ohnehin, und das tut jeder mit *Beschränkte Issues ansehen* im Projekt. Imports vor BuggyWuggy 3.6 haben diesen Issues stattdessen das Label `restricted` gegeben und sie sichtbar gelassen. |
| `ABC-12` und Links zu `…/browse/ABC-12` | Der Schlüssel des importierten Issues. Schlüssel von Issues, die nicht importiert wurden, verweisen auf Jira, wenn sie vom gleichen Projekt stammen, und bleiben andernfalls so, wie sie sind. |
| `[~user]` Erwähnungen | `@Display Name` |

Nicht importiert: Sprints, Story-Punkte und andere benutzerdefinierte Felder, Arbeitsprotokolle und Zeiterfassung,
Stimmen, Beobachter und betroffene Versionen.

**Grenzwerte.** Jira Cloud begrenzt Anfragen pro Minute und bittet Clients, zu warten, wenn sie zu viele machen;
der Import wartet dann so lange, wie Jira es verlangt. Jira Server und Data Center begrenzen
Anfragen nur, wenn ein Administrator das aktiviert hat. Ein Import erzeugt ungefähr drei Anfragen pro Issue
(das Änderungsprotokoll des Issues, Kommentare und Web-Links), plus eine pro Anlage.

#### Redmine {#redmine}

Die Redmine-Importfunktion liest ein Redmine-Projekt (ohne Unterprojekte) über die REST-API von Redmine, mit demselben vierstufigen Assistenten.

1. **Verbindung.** Die Adresse Ihrer Redmine-Instanz, einschließlich des Pfades (z. B.
   `https://example.org/redmine`); ein Link zu einer Seite von Redmine (`…/projects/web/issues`) funktioniert ebenfalls.
   - Ihr **API-Schlüssel** (*Mein Konto → API-Zugriffsschlüssel*), wobei das Feld für den Benutzernamen leer gelassen wird.
   - Oder Ihr Benutzername und Ihr Passwort.
   - Öffentliche Projekte können ohne Anmeldung gelesen werden.
   Um sich anzumelden, muss ein Administrator von Redmine **REST-Webdienst aktivieren** (*Verwaltung → Einstellungen → API*).
   Das Konto muss nur die Vorgänge des Projekts einsehen; der Importer verändert nichts in
   Redmine. Mit einem Administratorschlüssel sieht der Import auch Anmeldungen und E-Mail-Adressen, was
   hilft, Personen mit bestehenden Konten zu verknüpfen; ohne ihn sind Personen nur durch ihren Namen bekannt.
2. **Projekt.** Suchen Sie nach einem Teil des Namens oder geben Sie den Projektkennungstext (`web`) ein. Für ein neues
   BuggyWuggy-Projekt wird ein Name vorgeschlagen, und ein Schlüssel wird daraus erstellt.
3. **Zuordnung.** Redmine hat keine Labels: der Assistent listet seine **Tracker** als `type:Bug`, seine
   **Prioritäten** als `priority/High` und seine **Kategorien** als `component/Backend` auf, mit
   Vorschlägen wie bei Jira.
4. **Start** funktioniert wie bei Forgejo.

Was importiert wird:

| Redmine | BuggyWuggy |
|---|---|
| Betreff, Beschreibung, Autor, Zugewiesener, Fälligkeitsdatum, Erstellt, Aktualisiert, Geschlossen | Die gleichen Felder. Textile wird in Markdown konvertiert (siehe unten). |
| Status | Offen oder geschlossen (Status, die *Vorgang geschlossen* markieren); *Abgelehnt* und ähnliche setzen *Wird nicht behoben*, ein Vorgang, der einen anderen dupliziert, wird als *Duplikat* markiert. |
| Tracker, Priorität, Kategorie | Wie im Assistenten zugeordnet |
| Zielversion | Die Version; Versionen behalten ihr Fälligkeitsdatum und *geschlossene* Versionen werden als veröffentlicht markiert. Versionen, die von anderen Projekten geteilt werden, werden mit einbezogen. |
| Notizen | Kommentare. **Private Notizen werden nicht importiert**: sie würden für jeden sichtbar sein, der das Projekt durchsuchen kann. |
| Journal (Betreff, Tracker, Priorität, Kategorie, Zugewiesener, Zielversion, Fälligkeitsdatum, Status) | Historie mit dem ursprünglichen Autor und Datum |
| Unteraufgaben | Unteraufgaben, eine Ebene tief (tiefer liegende Ebenen als *Relates*-Links) |
| Beziehungen | *Blocks* und *precedes* werden zu Abhängigkeiten; *is duplicate of* wird zu einem *Duplicate*-Link, *copied to* zu einem *Cloners*-Link, *related to* zu einem *Relates*-Link. Beziehungen zu Vorgängen, die nicht importiert wurden, werden ignoriert; Vorgänge anderer Projekte werden gefunden, wenn das Projekt bereits importiert wurde. |
| Dateien | Anlagen; `!image.png!`, `attachment:file.pdf` und Markdown-Links zu einem Dateinamen verweisen auf die Kopie. |
| Private Vorgänge | **Beschränkte Vorgänge**, mit dem Meldenden als Zuschauer; der Zugewiesene sieht eine beschränkte Vorgang sowieso, und das tut jeder mit *Beschränkte Vorgänge einsehen* im Projekt. Importe vor BuggyWuggy 3.6 haben diesen Vorgängen stattdessen das Label `restricted` gegeben und sie sichtbar gelassen. |
| `#12` und Links zu `…/issues/12` | Der Schlüssel des importierten Vorgangs; Nummern von Vorgängen, die nicht importiert wurden, verweisen auf Redmine. |
| `[[Wiki page]]` | Ein Link zur Seite im Wiki von Redmine |

**Textformatierung.** Redmine formatiert Texte mit Textile oder Markdown, wie es der Administrator gewählt hat,
und die API sagt nicht, welches Format verwendet wird. Der Import erkennt es aus den Beschreibungen des Projekts
(`h2.`, `"text":url` und `<pre>` bedeuten Textile; `[text](url)` und Code-Blöcke bedeuten Markdown).
Textile wird in Markdown konvertiert; Markdown bleibt unverändert.

Nicht importiert: benutzerdefinierte Felder, Startdatum, % Fertig, geschätzte und geleistete Zeit, Beobachter, die
Historie der Beschreibung und das Wiki, Foren, Nachrichten, Dokumente und Repository des Projekts.

**Grenzen der Rate.** Redmine hat keine eigenen. Ein Import erzeugt eine Anfrage pro Vorgang (mit seinem
Journal), eine pro Person und eine pro Anlage, plus eine Seite mit 100 Vorgängen auf einmal.

#### Trac {#trac}

Die Trac-Importfunktion liest die Tickets eines Trac-Umgebungs durch die XML-RPC-Schnittstelle von
**TracXMLRPC plugin** (`/rpc`, und `/login/rpc` beim Anmelden), mit demselben vier-Schritt-Assistenten.
Trac selbst hat keine andere Schnittstelle, die die Originaltexte und die vollständige Änderungshistorie bereitstellt.

1. **Verbindung.** Die Adresse der Umgebung (z. B. `https://trac.example.org/project`); ein
   Link zu einem Ticket funktioniert ebenfalls. Geben Sie Ihren Trac **Benutzernamen und Passwort** ein, oder lassen Sie beide leer,
   um als anonym zu lesen. Der Benutzer (oder *anonym*) benötigt die Berechtigungen **XML_RPC** und
   **TICKET_VIEW** (*Admin → Berechtigungen*). Das Anmelden verwendet Basic-Authentifizierung auf `/login`; eine
   Trac-Instanz, die nur Digest-Authentifizierung oder ein Login-Formular anbietet, kann derzeit nicht so gelesen werden.
2. **Projekt.** Eine Umgebung ist ein Projekt: sie wird mit dem letzten Teil ihrer Adresse
   als Name aufgelistet.
3. **Zuordnung.** Der Assistent listet Tracs **Tickettypen** als `type:defect`, **Prioritäten** als
   `priority/major`, **Komponenten** als `component/core` und **Schweregrade** als
   `severity/blocker`; **Schlüsselwörter** sind Etiketten. `defect` wird als *Bug* vorgeschlagen, `enhancement`
   als *Feature*.
4. **Start** funktioniert wie bei Forgejo.

Was importiert wird:

| Trac | BuggyWuggy |
|---|---|
| Zusammenfassung, Beschreibung, Gemeldet von, Eigentümer, erstellt, geändert | Die gleichen Felder. Texte werden von WikiFormatting in Markdown konvertiert. |
| Status | Offen, oder geschlossen (Status *geschlossen*); die Lösung setzt *Fixed*, *Won't Fix* (*wontfix*, *invalid*, *worksforme*) oder *Duplicate*. |
| Typ, Priorität, Komponente, Schweregrad, Schlüsselwörter | Wie in dem Assistenten zugeordnet |
| Meilenstein | Die Version; Meilensteine behalten ihr Fälligkeitsdatum und abgeschlossene Meilensteine werden als veröffentlicht markiert. |
| Anmerkungen | Anmerkungen |
| Änderungsprotokoll (Zusammenfassung, Typ, Priorität, Komponente, Schweregrad, Schlüsselwörter, Eigentümer, Meilenstein, Status) | Historie mit dem ursprünglichen Autor und Datum |
| Anlagen | Anlagen; `[[Image(file.png)]]` und `attachment:file.txt` verweisen auf die Kopie. |
| `#12`, `ticket:12` und Links zu `…/ticket/12` | Der Schlüssel des importierten Tickets |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Links zur Seite in Trac |
| *blocked by* (MasterTickets plugin) | Abhängigkeiten |
| *parents* (Subtickets plugin) | Unteraufgaben, eine Ebene tief |
| *sensitive* (SensitiveTickets plugin) | **Beschränkte Vorgänge**, mit dem Meldenden als Zuschauer; der Zugewiesene sieht eine beschränkte Vorgang dennoch, und das tut jeder mit *Beschränkte Vorgänge ansehen* im Projekt. Importe vor BuggyWuggy 3.6 haben diesen Vorgängen stattdessen das Label `restricted` gegeben und sie sichtbar gelassen. |

Menschen werden in Trac nur durch Benutzernamen bekannt (oder durch Namen und E-Mail-Adresse, für Tickets von Personen,
die nicht angemeldet waren); der Import kann ihre Namen oder E-Mail-Adressen nicht lesen. Übereinstimmungen finden Sie
im Assistenten, wo nötig, mit bestehenden Konten.

Nicht importiert: CC, Version, andere benutzerdefinierte Felder, Zeiterfassung, Bearbeitungen von Anmerkungen, die
Historie der Beschreibung und der Wiki- und Repository-Viewer.

**Grenzen der Rate.** Trac hat keine. Ein Import macht drei Anfragen pro Ticket (das Ticket, seine
Anlagen und sein Änderungsprotokoll), plus eine pro Anlage.

#### Bugzilla {#bugzilla}

Die Bugzilla-Importfunktion liest die Fehler von einem Bugzilla-**Produkt** über die REST-API von Bugzilla
(Bugzilla 5.0 und neuer), mit demselben vierstufigen Assistenten.

1. **Verbindung.** Die Adresse Ihrer Bugzilla, einschließlich des Pfades (z. B.
   `https://bugzilla.example.org`); ein Link zu einem Fehler (`…/show_bug.cgi?id=12`) funktioniert ebenfalls. Die API befindet sich unter `/rest` oder, wenn der Webserver diesen Pfad nicht umschreibt, unter `/rest.cgi`.
   - Ihr **API-Schlüssel** (*Einstellungen → API-Schlüssel*), wobei das Feld für die Anmeldung leer gelassen wird.
   - Oder Ihre Anmeldung und Ihr Passwort.
   - Öffentliche Produkte können ohne Anmeldung gelesen werden.
   Bugzilla nimmt diese in den eigenen Header auf (`X-BUGZILLA-API-KEY`, oder `X-BUGZILLA-LOGIN` und
   `X-BUGZILLA-PASSWORD`), wodurch BuggyWuggy nur an die Bugzilla selbst gesendet wird. Das Konto muss nur die Fehler des Produkts sehen; der Importer ändert nie etwas in Bugzilla.
2. **Projekt.** Suchen Sie nach einem Teil des Produkt-Namens. Für ein neues BuggyWuggy-Projekt wird ein Name vorgeschlagen, und ein Schlüssel wird daraus erstellt.
3. **Zuordnung.** Der Assistent listet den Fehler-**Typ** als `type:defect` (vor Bugzilla 5.2, das keine Typen hat: `type:enhancement` für Fehler mit Schweregrad *enhancement*), die **Priorität** als
   `priority/P1`, die **Schweregrad** als `severity/critical` und die **Komponente** als
   `component/Backend`; **Schlüsselwörter** sind Etiketten. `defect` wird als *Bug*, `enhancement` als
   *Feature*, P1 bis P5 als *Highest* bis *Lowest* vorgeschlagen.
4. **Start** funktioniert wie bei Forgejo.

Was importiert wird:

| Bugzilla | BuggyWuggy |
|---|---|
| Zusammenfassung, Gemeldet von, Zugewiesen an, Fälligkeitsdatum, geöffnet, geändert | Die gleichen Felder |
| Kommentar 0 | Die Beschreibung |
| Status, Lösung | Offen oder geschlossen (die Status, die Bugzilla als offen oder nicht markiert); *WONTFIX*, *INVALID*, *WORKSFORME* und ähnliche setzen *Won't Fix*, eine Duplikat *Duplicate*. Der Zeitpunkt, zu dem es geschlossen wurde, stammt aus der Aktivität. |
| Typ, Priorität, Schweregrad, Komponente, Schlüsselwörter | Wie im Assistenten zugeordnet |
| Ziel Meilenstein | Die Version; inaktive Meilensteine sind veröffentlicht |
| Andere Kommentare | Kommentare. **Private Kommentare werden nicht importiert**: sie würden für jeden sichtbar sein, der das Projekt durchsuchen kann. |
| Aktivität (Zusammenfassung, Typ, Priorität, Schweregrad, Komponente, Schlüsselwörter, Zugewiesen an, Ziel Meilenstein, Fälligkeitsdatum, Status) | Historie mit dem ursprünglichen Autor und Datum |
| Abhängig von / blockiert | Abhängigkeiten. Fehler anderer Produkte werden gefunden, wenn das Produkt zuvor importiert wurde. |
| Duplikat von | Ein *Duplicate*-Link |
| Siehe auch (Fehler der gleichen Bugzilla) | Ein *Relates*-Link |
| Anlagen | Anlagen, außer veraltete und private; "Anlage 12" in einem Text verweist auf die Kopie |
| Fehler in Gruppen | **Beschränkte Vorgänge**, mit dem Melder als Zuschauer; der Zugewiesene sieht einen beschränkten Vorgang dennoch, und das tut jeder mit *Beschränkte Vorgänge ansehen* im Projekt. Importe vor BuggyWuggy 3.6 haben diesen Vorgängen stattdessen das Etikett `restricted` gegeben und sie sichtbar gelassen. |
| `bug 12` und Links zu `…/show_bug.cgi?id=12` | Der Schlüssel des importierten Vorgangs |

**Text.** Bugzilla-Kommentare sind einfacher Text (Bugzilla 5.2 kann auch Markdown verwenden, das beibehalten wird).
Der Import entflieht dem, was Markdown als Formatierung interpretieren würde, sodass `*`, `_`, `#` und `<b>` so bleiben, wie sie eingegeben wurden; zitierte Zeilen (`> …`) bleiben als Zitieren, und eingerückte Zeilen (Stacktraces) werden als
Code angezeigt.

**Personen.** Bugzilla kennt Personen über die Anmeldung, meist ihre E-Mail-Adresse. Der Teil vor dem @
wird zur Anmeldung eines Platzhalters, die Adresse zur E-Mail-Adresse, sodass der Assistent Personen
anhand der E-Mail-Adresse auf bestehende Konten abgleicht.

Nicht importiert: CC, URL, Whiteboard, Version, Plattform, Betriebssystem, Flags, Stimmen, Zeiterfassung, benutzerdefinierte Felder und Kommentar-Labels.

**Grenzen der Rate.** Bugzilla hat keine eigenen. Ein Import macht drei Anfragen pro Fehler (seine Kommentare, Aktivität und Anlagen), eine pro Person und eine pro Anlage, plus eine Seite mit 100 Fehlern auf einmal.

#### MantisBT {#mantisbt}

Die MantisBT-Importfunktion liest die **Vorgänge** eines MantisBT-Projekts über die REST-API von MantisBT
(MantisBT 2.0 und neuer; MantisBT 1.x hat nur SOAP und kann nicht gelesen werden), mit demselben
vier-Schritte-Assistenten.

1. **Verbindung.** Die Adresse Ihres MantisBT, einschließlich des Pfades (z. B.
   `https://mantis.example.org`); ein Link zu einem Vorgang (`…/view.php?id=12`) funktioniert ebenfalls. Die API befindet sich unter
   `/api/rest` oder, wenn der Webserver diesen Pfad nicht umschreibt, unter `/api/rest/index.php`.
   - Ein **API-Token** (*Mein Konto → API-Token*). Das Konto muss nur die Vorgänge des Projekts
     sehen; der Importer ändert nie etwas in MantisBT.
   - Ohne Token werden nur die Daten gelesen, die anonyme Benutzer sehen können, wenn Ihr MantisBT
     den anonymen Zugriff erlaubt.
   Das Token wird als `Authorization`-Header an MantisBT selbst gesendet.
2. **Projekt.** Suchen Sie nach einem Teil des Projektnamens. Unterprojekte werden separat aufgelistet
   (*Unterprojekt von Web Shop*) und werden einzeln importiert: die Vorgänge eines Unterprojekts sind
   nicht Teil des Imports seines Elternteils. Für ein neues BuggyWuggy-Projekt wird ein Name
   vorgeschlagen, und ein Schlüssel wird aus diesem erstellt.
3. **Zuordnung.** MantisBT hat keine Vorgangstypen: die Schweregradkategorie *Feature* wird als
   `type:feature` (vorgeschlagen als *Feature*) gelistet, jeder andere Schweregrad als `type:bug`
   (vorgeschlagen als *Bug*) plus `severity/major` und ähnliche. Die **Priorität** wird als `priority/high`
   (*immediate* und *urgent* werden als *Highest*, *high*, *normal* und *low* als *High*, *Medium*
   und *Low*) gelistet, die **Kategorie** als `component/Backend`; **Tags** sind Etiketten.
4. **Start** funktioniert wie bei Forgejo.

Was importiert wird:

| MantisBT | BuggyWuggy |
|---|---|
| Zusammenfassung, Gemeldet von, zugewiesen an, Fälligkeitsdatum, eingereicht, aktualisiert | Die gleichen Felder |
| Beschreibung, Schritte zur Wiederholung, zusätzliche Informationen | Die Beschreibung, die letzten beiden unter eigenen Überschriften |
| Benutzerdefinierte Felder, Plattform, Betriebssystem, Betriebssystemversion, Produktversion, Produktbuild, Wiederholbarkeit | Eine Tabelle am Ende der Beschreibung (nur die gefüllten Felder) |
| Status, Lösung | Geschlossen von *aufgelöst*; *doppelte* setzt *Duplicate*, *wird nicht behoben*, *nicht reproduzierbar*, *nicht behandelbar*, *keine Änderung erforderlich* und *aufgeschoben* setzt *Won't Fix*. Die Zeit, zu der es geschlossen wurde, stammt aus der Historie. |
| Schweregrad, Priorität, Kategorie, Tags | Wie im Assistenten zugeordnet |
| In Version behoben, andernfalls Zielversion | Die Version; veröffentlichte und veraltete Versionen werden als veröffentlichte Versionen importiert |
| Anmerkungen | Kommentare, mit der Zeit der Anmerkung (Zeitverfolgung) als Zeitaufwand. **Private Anmerkungen werden nicht importiert**: sie würden für jeden sichtbar sein, der den Vorgang sehen kann. |
| Private Vorgänge | **Beschränkte Vorgänge**, mit dem Melder als Zuschauer; der Zugewiesene sieht den beschränkten Vorgang dennoch, und das tut jeder, der *Beschränkte Vorgänge ansehen* in dem Projekt hat |
| Historie (Zusammenfassung, Priorität, Schweregrad, Kategorie, zugewiesen an, Version, Fälligkeitsdatum, Status) | Historie mit dem ursprünglichen Autor und Datum |
| Elternteil von / Kind von | Eine Abhängigkeit: das Elternteil wird vom Kind blockiert |
| Duplikat von / hat Duplikat | Ein *Duplicate*-Link |
| Verknüpft mit | Ein *Relates*-Link |
| Dateien des Vorgangs und seiner Anmerkungen | Anlagen des Vorgangs |
| `#12` und Links zu `…/view.php?id=12` | Der Schlüssel des importierten Vorgangs. Vorgänge anderer Projekte werden gefunden, wenn das Projekt bereits importiert wurde. |

**Text.** MantisBT-Texte sind einfacher Text. Der Import entflieht dem, was Markdown als
Formatierung interpretieren würde, also bleiben `*`, `_`, `#` und `<b>` so wie sie eingegeben wurden;
zitierte Zeilen (`> …`) bleiben als Zitate, und eingerückte Zeilen (Stacktraces) werden als Code angezeigt.
Ein Verweis auf eine Anmerkung (`~45`) bleibt Text.

**Personen.** MantisBT kennt Personen über ihren Benutzernamen. Ein Platzhalter erhält diesen Benutzernamen
und den richtigen Namen; MantisBT zeigt E-Mail-Adressen nur an, wenn sie gesehen werden dürfen
(üblicherweise Administratoren), also kann der Assistent mit dem Token eines Administrators mehr
Personen über ihre E-Mail-Adresse mit bestehenden Konten abgleichen.

Nicht importiert: Beobachter, Sponsoring, der Ankerflag, ETA und Projektion, und die Historie von
Tags und benutzerdefinierten Feldern.

**Grenzwerte.** MantisBT hat keine eigenen. Ein Import liest die Vorgänge 50 auf einmal, dann
jeden Vorgang noch einmal für seine Anmerkungen, Historie und Beziehungen, und jede Anlage.

#### Eine ganze Serverinstanz {#a-whole-server}

Um alle Projekte eines Servers zu verschieben, verwenden Sie eine **Servermigration** anstelle des Wizards pro Projekt:
Eine Seite, die alle Projekte des Servers auflistet, sie nacheinander importiert und zu jedem Zeitpunkt (auch nach einer Neuladung und für andere Administratoren) anzeigt, welche Projekte fertiggestellt, fehlgeschlagen, wartend oder noch nicht gestartet sind. Ein Fehlschlag betrifft nur das betroffene Projekt; versuchen Sie es erneut, sobald der Grund behoben ist.

1. **Verwaltung → Einfuhr → Servermigrationen → Neue Servermigration.** Wählen Sie den Typ des Servers (jeder Tracker oben), geben Sie die Adresse und den Token ein (wie im Wizard des Servers) und klicken Sie auf **Prüfung der Verbindung**, dann auf **Erstellen**. *Projekte beim Import erstellen* ist standardmäßig aktiviert.
2. **Die Seite der Migration** listet alle Projekte des Servers auf, einschließlich Unterprojekte, mit pro Projekt:
   - das **Ziel**: ein neues Projekt mit einem vorgeschlagenen Schlüssel und Namen, die noch nicht in Verwendung sind (bearbeiten Sie sie in der Zeile), oder ein bestehendes Projekt;
   - die **Zugriffsrechte** eines neuen Projekts: *Jeder* (die Standardrollen, wie bei jedem neuen Projekt) oder
     *Nur eigene Personen* für ein Projekt, das im Quellserver privat war. Dann erhält das Projekt nicht die Gruppe *Nutzer* in der Rolle Nutzer; stattdessen erhalten nach jedem Import die Personen, die in ihm auftauchen (Melder, Zugewiesener, Kommentator) und sich anmelden können, die Rolle Nutzer. Fügen Sie andere Personen anschließend unter den Projektrollen hinzu;
   - der **Status**: nicht gestartet, wartend (mit seiner Position in der Warteschlange), laufend, fertiggestellt, fertiggestellt mit Warnungen, fehlgeschlagen oder übersprungen, mit den Zählern und dem Protokoll des letzten Imports.
3. **Importieren** Sie ein Projekt, oder markieren Sie mehrere und klicken Sie auf **Ausgewählte importieren**. Imports laufen **nacheinander** in der Reihenfolge, in der Sie sie gestartet haben, auch wenn Sie die Seite verlassen; nach einem Neustart von BuggyWuggy geht die Warteschlange weiter, und ein Import, der bereits lief, endet als fehlgeschlagen: **Erneut** führt ihn einmal erneut durch und fügt nur das Fehlende hinzu. **Überspringen** markiert Projekte, die Sie nicht importieren möchten.
4. **Die Zuordnung** (Registerkarte *Zuordnung*) wird von allen Projekten der Migration gemeinsam genutzt und wird während des Imports gefüllt: die Bezeichnungen, die ein Import trifft, erhalten die Vorschläge des Wizards (`type:bug` → Vorgangstyp Fehler, `priority/high` → Priorität Hoch, `component/…` → Komponente), und die Personen des Quellservers werden einmalig abgeglichen (über E-Mail-Adresse, andernfalls als Platzhalter) und dann für jedes folgende Projekt verwendet, sodass niemand einen zweiten Platzhalter erhält. Änderungen gelten für die nächsten Imports; das bereits Importierte bleibt so, wie es war.
5. **Verweise aktualisieren.** Ein Verweis auf einen Vorgang eines Projekts, das noch nicht importiert wurde, wird zu einem Link zum Quellserver, und ein Link oder eine Abhängigkeit von ihm wartet. **Verweise aktualisieren** verwandelt diese Links in Links zu den importierten Vorgängen und macht die wartenden Links und Abhängigkeiten, ohne den Quellserver erneut zu lesen. Verwenden Sie dies, wenn das letzte Projekt fertig ist (die Seite zeigt an, wie viele Links warten), oder dazwischen.
6. **Migration abschließen**, wenn Sie fertig sind: die Seite bleibt als Aufzeichnung, nur lesbar.

**Der Token einer Migration** wird gespeichert, verschlüsselt mit dem [Importschlüssel](#keys-for-secrets), damit Imports auch während Ihrer Abwesenheit laufen können. Er wird nach 24 Stunden ohne Nutzung und wenn die Migration abgeschlossen oder gelöscht wurde entfernt; die Seite fragt ihn dann erneut an. Das Löschen einer Migration löscht niemals die Projekte, die sie importiert hat.

#### Fortschritt, Statuszeile und Log {#progress-status-line-and-log}

Während eine Einfuhr läuft, **zeigt jede Verwaltungsseite eine Statuszeile**, die den Fortschritt und
was sie tut, an, z. B. *Vorgang 12 von 140: #456*, oder *Warte auf die Ratebegrenzung von api.github.com
bis 14:05*. Die eigene Seite der Einfuhr hat die Zähler, einen **Einfuhr abbrechen**-Button und das Log.

Das Log kann als Textdatei heruntergeladen werden mit **Download Log** auf der Seite der Einfuhr
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Jeder Logeintrag wird auch in das
Anwendungslog geschrieben, unter dem Logger `org.buggywuggy.import`, also mit systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Niemand erhält E-Mails über importierte Vorgänge. Die Daten sind die ursprünglichen; der Verlaufseintrag
*Importiert von* hat das Datum und den Autor der Einfuhr.

**Erneut ausführen.** **Erneut ausführen** auf der Seite einer Einfuhr wiederholt sie mit den gleichen Einstellungen. Vorgänge,
die bereits importiert wurden, werden nicht erneut importiert (auch nicht, wenn sie sich in der Quelle geändert haben); nur
ihre neuen Anmerkungen werden hinzugefügt, und neue Vorgänge werden importiert. Wenn einige Vorgänge fehlgeschlagen sind, endet die Einfuhr als *Fehlgeschlagen* mit einer Warnung pro Vorgang; erneut ausführen importiert nur diese. Vorgänge eines gelöschten Projekts zählen als nicht importiert.

**Der Zugangscode eines Assistenten wird nie gespeichert**: nicht in der Datenbank und nicht im Log.
BuggyWuggy behält ihn 24 Stunden lang im Arbeitsspeicher, sodass **Erneut ausführen** ohne Eingabe des Codes funktioniert; nach einem Neustart wird er erneut gefordert. Eine [Servermigration](#a-whole-server) behält seinen Code verschlüsselt,
für maximal 24 Stunden ohne Nutzung.

### Beispielprojekte {#example-projects}

Die Einrichtungsseite fügt drei Beispielprojekte hinzu, es sei denn, Sie schalten **Beispielprojekte hinzufügen** aus:
*Beispielprojekt* (`EX`), *Beispiel mit Tests* (`TEST`) und *Beispiel mit Prozessen* (`PROC`).
Sie erzählen eine Geschichte über die letzten zwei Wochen: ein Kunde meldet, dass die Bestätigung der Kontaktformular nicht ankommt, ein Test reproduziert dies und verzögert eine Freigabe, und ein Prozess onboardet einen neuen Mitarbeiter. Der Text ist in der Sprache der Einrichtungsseite (Englisch, Niederländisch,
Deutsch, Französisch, Spanisch, Italienisch, Portugiesisch oder Ukrainisch; andere Sprachen erhalten Englisch).

Die Beispielpersonen (`ex.robin`, `ex.tess`, … und der Kunde Sam Peters) können sich nicht anmelden: sie
haben kein Passwort. Keine E-Mail oder Webhook wurde für etwas in den Beispielen gesendet.

Unter **Verwaltung → Einfuhr → Beispielprojekte** können Sie sie entfernen: die drei Projekte mit
allen ihren Vorgängen und die Beispielpersonen (eine Person, die noch an anderer Stelle verwendet wird, wird stattdessen deaktiviert).
Sie können sie dort erneut hinzufügen, solange kein anderes Projekt die Schlüssel `EX`, `TEST`
oder `PROC` verwendet.

### Spende {#donation}

BuggyWuggy ist open source software, aber die Entwicklung und der Support benötigen Zeit. Organisationen können ihn mit einer optionalen jährlichen Spende über
[Open Collective](https://opencollective.com/buggywuggy) unterstützen, was ein öffentliches Buchhaltungssystem für Einnahmen und Ausgaben und die Rechnungssendung beinhaltet. Eine Spende kommt mit einem *Spendencode* für ein Jahr. Unterhalb des Anmeldeformulars zeigt **Support BuggyWuggys Weiterentwicklung** an, ob diese Installation das Projekt unterstützt:

- *Noch nicht unterstützend — Werden Sie Unterstützer von BuggyWuggy!* wenn noch nie ein Spendcode eingegeben wurde;
- *Aktiver Unterstützer — Vielen Dank, dass Sie BuggyWuggy unterstützen!* während ein Spendcode gültig ist, mit dem Unternehmen, wenn eines mit der Spende gegeben wurde (nur auf der Anmeldeseite dieser Installation, nie in einer öffentlichen Liste);
- *Support abgelaufen — Erneuern Sie Ihre jährliche Spende, um die Weiterentwicklung von BuggyWuggy fortzusetzen.* wenn alle Spenden-Codes abgelaufen sind.

*Hier klicken für weitere Informationen* erklärt, warum Spenden wichtig sind. Der Link führt, nachdem man sich als Administrator angemeldet hat, zu **Verwaltung → Spende** (die Verwaltungsseiten zeigen dieselbe Anfrage an, solange kein gültiger Spendcode vorhanden ist):

1. Wählen Sie das Land (tippen Sie, um zu suchen) und die Anzahl der Nutzer (standardmäßig die Anzahl der aktiven Konten). Die empfohlene Beitragsgröße beträgt 7 € pro Nutzer pro Monat in den Niederlanden, und anderswo proportional zum Preis eines Big Macs dort (The Economist's Big Mac Index, mit BuggyWuggy enthalten, neueste Umfrage). Die Seite zeigt den jährlichen Betrag in der lokalen Währung und in Euro, der Währung der Gemeinschaft (umgerechnet mit den Wechselkursen der Umfrage). Firma, Kontakt, E-Mail und Telefon sind optional: eine Spende kann anonym sein.
2. **Über Open Collective spenden** weist dieser Spende einen neuen geheimen *Challenge*-Code und einen öffentlichen *Referenz*-Code zu, der daraus abgeleitet wird (z. B. `D-4RTA-P0ZC-7K2D-QX9M`), und öffnet die Spenseite
(`BUGGYWUGGY_DONATION_SITE`, `/start`), die an Open Collective mit dem Betrag, einem jährlichen Intervall und dem Referenz-Code als Tag weiterleitet. Zahlen Sie dort, als Gast oder *incognito*, wenn Sie möchten; eine wiederkehrende jährliche Spende erneuert sich automatisch.
3. Open Collective sendet den Browser zurück (über den Spendenlink `/done`) auf diese Seite.
Vorher kann es *Vorsicht … Ihre Anfrage wird derzeit an donate.buggywuggy.org weitergeleitet* anzeigen: Open Collective fragt dies für jede Seite, die nicht in ihrer eigenen Liste vertrauenswürdiger Seiten steht; wenn dies geschieht, wählen Sie **Weiter**.
Sobald die Spende gezahlt wurde, unterschreibt der Spendedesk des Projekts einen Code für den Referenz-Code und legt ihn auf der Spenseite ab (`/codes/<reference>`). BuggyWuggy ruft ihn selbst ab: sofort, wenn der Browser zurückkehrt, alle paar Minuten in den Stunden danach, dann täglich für 30 Tage. **Jetzt prüfen** ruft sofort ab. Der Code ist für ein Jahr gültig.
4. **Erneuerung**: ab einem Monat vor Ablauf des Codes prüft BuggyWuggy täglich nach einem neuen Code desselben Referenz-Code (eine wiederkehrende Spende). Wenn bis zwei Wochen vor Ablauf keine neue Spende eingegangen ist, sendet es die Administratoren einmal per E-Mail.

BuggyWuggy kontaktiert die Spenseite nur für eine Spende, die ein Administrator gestartet hat, und nur während es auf seinen Code wartet; es sendet nichts außer dem Referenz-Code. Der Challenge-Code verlässt die Installation nur als Beweis in Rückmeldungsmails: der Referenz-Code ist öffentlich, aber nur die Installation, die den Challenge-Code besitzt, kann zeigen, dass ein Code ihr eigener ist.

**Die manuelle Route**, wenn diese Installation das Internet nicht erreichen kann oder
`BUGGYWUGGY_DONATION_CODE_FETCH` ist `false`: die Seite zeigt den Referenz-Code und den Open Collective-Link an, um ihn auf einem anderen Computer zu öffnen. Sobald gezahlt wurde, öffnen Sie
`https://donate.buggywuggy.org/codes/<reference>` dort (oder senden Sie den Referenz-Code an
sales@buggywuggy.org), und fügen Sie den Code unter **Geben Sie den Spendencode ein** ein. Codes von Zitieranfragen vor Open Collective (`BWL1-…`) können dort ebenfalls eingegeben werden.

**Protokollierung**: jeder Schritt einer Spende wird von `org.buggywuggy.license.donation` mit seinem
Referenz-Code protokolliert: der Start-URL, die vollständige Adresse, mit der der Browser zurückgekehrt ist (was Open Collective angehängt hat), und jeder Abruf des Codes mit seiner URL, Status und Ergebnis. Mit diesem Logger auf
`DEBUG` zeigt die Spenseite jede Adresse an, bevor sie weitergeleitet wird, zum Testen.

Solange ein Spendcode gültig ist, kann jeder Nutzer Feedback an feedback@buggywuggy.org senden mit **Hilfe → Feedback senden** (siehe den Benutzerleitfaden). Die E-Mail geht über den eigenen E-Mail-Server von BuggyWuggy, mit Reply-To auf die E-Mail-Adresse des Nutzers eingestellt. Sie enthält den Namen des Nutzers, den Nutzernamen und die E-Mail-Adresse, das Unternehmen der Spende (wenn gegeben), die Adresse und Version dieser Installation, sowie den Challenge-Code und den Spendcode, im Text und in den Header `X-BuggyWuggy-Donor-Challenge` und `X-BuggyWuggy-Donor-Code`. Header `X-BuggyWuggy-Feedback`
ist `compliment`, `bug` oder `feature`. Das gemeinsame Konto eines Demo-Builds kann keine Rückmeldungen senden.

**Support und Schulung** sind nicht an Spenden gebunden: sie werden von Coderial BV, dem kommerziellen Unternehmen hinter BuggyWuggy, angeboten. Jeder Nutzer kann sie mit
**Hilfe → Support und Schulung** anfragen, per E-Mail an `BUGGYWUGGY_SUPPORT_ADDRESS`.

Die Erklärung auf der Anmeldeseite enthält den xkcd-Comic 2347 „Dependency“ von Randall Munroe,
lizenziert unter CC BY-NC 2.5 und mit dieser Namensgebung gezeigt. Er ist nicht Teil von BuggyWuggy:
nach dem ersten Start lädt BuggyWuggy ihn einmal von imgs.xkcd.com in
`<data directory>/cache/xkcd/` herunter und stellt ihn selbst bereit, so dass Besucher niemals xkcd.com kontaktieren. Wenn
der Download fehlschlägt (kein Internetzugang), versucht er täglich erneut und die Anmeldeseite zeigt
in der Zwischenzeit nur die Namensgebung an. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` schaltet den Download aus.

### Automatisierung mit der REST API {#automating-with-the-rest-api}

Alles in der Web-Oberfläche kann auch über die REST API durchgeführt werden, beispielsweise von Skripten. Die interaktive API-Dokumentation befindet sich bei `https://<your-server>/api/docs`; wenn Sie sich im selben Browser anmelden, verwendet **Try it out** Ihre Sitzung. Die Verwaltungsoperationen befinden sich unter `/api/v1/admin/` (Nutzer, Gruppen, globale Genehmigungen); die Projekt-Konfiguration befindet sich unter `/api/v1/projects/{key}/` (Komponenten, Versionen, Rollen).

Skripte und andere Programme melden sich mit einem **persönlichen API-Token** an. Jeder Nutzer erstellt sein eigenes unter **Profil → API-Token** (siehe Benutzerhandbuch); ein Token arbeitet mit den Rechten dieses Nutzers, also für ein Programm geben Sie ihm einen eigenen Nutzer mit nur den Mitgliedschaften, die er benötigt. Senden Sie es mit jeder Anfrage:

```
curl -H "Authorization: Bearer bw_..." https://<your-server>/api/v1/myself
```

- Ein Token benötigt kein CSRF-Token, keine Sitzung und keine zweite Faktor-Authentifizierung: der Nutzer hat es nach einer vollständigen Anmeldung erstellt. Es kann **nur zum Lesen** verwendet werden und kann ein **letztes Datum** haben.
- BuggyWuggy speichert nur den SHA-256-Hash eines Tokens und zeigt das Token nur einmal an, wenn es erstellt wird.
- Ein Token funktioniert nicht mehr, wenn es entfernt wird, nach seinem letzten Tag und während sein Nutzer nicht aktiv ist. Tokens werden nur erstellt und entfernt, nachdem eine Anmeldung im Browser erfolgt ist, nie mit einem Token.
- Administrator:innen sehen die Tokens eines Nutzers auf der Nutzerseite unter **Verwaltung → Nutzer**, mit dem Datum, an dem jeder zuletzt verwendet wurde, und können sie entfernen.
- Ein falsches Token ergibt 401, ein schreibgeschütztes Token, das etwas ändern möchte, ergibt 403.

### Webhooks {#webhooks}

Unter **Verwaltung → Webhooks** können Administrator:innen Webhooks erstellen: BuggyWuggy sendet, was
mit Vorgängen geschieht, als JSON an ein anderes Programm, z. B. um ein anderes System aktuell zu halten oder
um ein Programm auf neue Vorgänge reagieren zu lassen. Ein Webhook hat eine URL (http oder https), die Ereignisse, die er haben will
(`issue.created`, `issue.changed`, `issue.commented`, `issue.deleted`), und alle Projekte oder
nur einige.

- **Der Post.** `POST` mit einem JSON-Körper (`"format": "buggywuggy-webhook/1"`): das Ereignis, wann,
  wer es getan hat (`actor`), der Vorgang, wie er nach der Änderung ist (Schlüssel, URL, Zusammenfassung, Beschreibung,
  Typ, Status, Priorität, Projekt, Gemeldet von, Zugewiesen an, `assigneeGroup` (`{id, name}` oder null),
  Daten, `restricted`), und für `issue.changed` die
  geänderten Felder (`changes`, wie in der Historie), für `issue.commented` den Kommentar (mit
  `external` für Kommentare, die an einen externen Empfänger per E-Mail gesendet wurden, und `timeSpentMinutes`, null
  wenn der Kommentar keine Zeit hat). Eine Änderung der Zeit eines Kommentars ist ein `issue.changed` mit
  dem Feld `time_spent`. Kostensätze und Kosten werden nie gesendet. Bei einem **beschränkten Vorgang** hat der
  Vorgang nur `id`, `key`, `url`, `status`, `project`, `restricted` und seine Daten, `changes`
  nur die Namen der geänderten Felder, und `comment` nur seinen `id`. **Senden Sie einen Test** sendet das Ereignis
  `ping`.
- **Kopfzeilen.** `X-BuggyWuggy-Event`, `X-BuggyWuggy-Delivery` (derselbe für jeden Versuch eines
  Posts: verwenden Sie ihn, um eine Wiederholung zu überspringen) und `X-BuggyWuggy-Signature: sha256=<hex>`, der HMAC-SHA256
  des Körpers mit dem Geheimnis des Webhooks. Das Geheimnis wird nur einmal angezeigt, wenn der Webhook erstellt wird oder
  mit **Neues Geheimnis**; es wird mit `data-dir/secrets/webhook.key` verschlüsselt gespeichert (behalten Sie diese
  Datei mit den Sicherungskopien des Datenverzeichnisses).
- **Lieferung.** Ereignisse werden in derselben Transaktion wie die Änderung in die Warteschlange gestellt, sodass nichts verloren geht bei
  einem Neustart. Die Posts eines Webhooks erfolgen nacheinander, in Reihenfolge. Ein Post ohne eine Antwort mit 2xx
  innerhalb von 10 Sekunden wird nach 1, 2, 4, … Minuten erneut versucht (maximal eine Stunde zwischen
  Versuchen), 10 Mal, und dann zählt als fehlgeschlagen; der nächste geht weiter. Ein fehlgeschlagener Post kann
  erneut versucht werden von der Seite des Webhooks, die die letzten 50 Posts mit ihrer Antwort anzeigt.
  Weiterleitungen werden nicht verfolgt. Gesendete und fehlgeschlagene Posts werden nach 30 Tagen gelöscht.
- **Wer.** Nur Administrator:innen verwalten Webhooks, da ein Webhook den Inhalt von Vorgängen
  an jede Adresse senden kann und Server in Ihrem eigenen Netzwerk erreichen kann.

Einstellungen (Konfigurationsdatei oder Umgebung):

| Einstellung | Standard | |
|---|---|---|
| `buggywuggy.webhooks.timeout` | `10s` | wie lange auf eine Verbindung und eine Antwort gewartet werden soll |
| `buggywuggy.webhooks.max-attempts` | `10` | Versuche, bevor ein Post als fehlgeschlagen zählt |
| `buggywuggy.webhooks.poll-interval` | `5s` | wie oft wartende Posts überprüft werden |

### Standardgruppen, Rollen und Berechtigungen {#default-groups-roles-and-permissions}

| Gruppe | Globale Berechtigungen |
|---|---|
| `administrators` | BuggyWuggy verwalten, Projekte erstellen |
| `users` | Nutzer durchsuchen (erforderlich, um Nutzer in Suchfiltern auszuwählen) |

Jedes neue Projekt erhält sieben **Projektrollen**. Standardmäßig ist die Gruppe `users` in der Rolle
*Benutzer* und die Gruppe `administrators` in der Rolle *Administratoren*:

| Projektrolle | Was können ihre Mitglieder tun |
|---|---|
| Benutzer | Das Projekt sehen, Vorgänge erstellen, Anmerkungen abgeben, ihre eigenen Anmerkungen bearbeiten und löschen |
| Entwickler | Alles, was Benutzer können, plus Vorgänge bearbeiten, zuweisen und übergreifen, Vorgänge zugewiesen bekommen, Vorgänge verknüpfen und Beobachter verwalten |
| Administratoren | Alles, einschließlich Vorgänge löschen, Anmerkungen anderer bearbeiten und löschen, das Projekt konfigurieren, dessen Haushalt und Kostensätze verwalten (*Haushaltsverwalter*), eingeschränkte Vorgänge sehen und einschränken (*Eingeschränkte Vorgänge ansehen*), Testfälle verwalten (*Testfallersteller*) und Prozessdefinitionen verwalten (*Prozessdefinitionsersteller*) |
| Haushaltsverwalter | Das Projekt sehen, Vorgänge zugewiesen bekommen und übergreifen (für Prozessschritte); *Haushaltsverwalter* |
| Tester | Das Projekt sehen, Vorgänge erstellen, Anmerkungen abgeben, ihre eigenen Anmerkungen bearbeiten, Dateien anhängen, Vorgänge zugewiesen bekommen und übergreifen; *Testfallersteller* |
| Prüfer | Das Projekt sehen; *Eingeschränkte Vorgänge ansehen* |
| Prozessverantwortliche | Das Projekt sehen, Vorgänge erstellen, Anmerkungen abgeben, ihre eigenen Anmerkungen bearbeiten, Vorgänge zugewiesen bekommen und übergreifen; *Prozessdefinitionsersteller* |

Die letzten vier Rollen sind in jedem Projekt leer: Projektadministratoren fügen Personen unter *Projekteinstellungen → Personen und Rollen → Mehr Rollen* hinzu. BuggyWuggy-Administratoren ändern, was die Rollen tun können, unter **Verwaltung → Genehmigungsregelungen**, und fügen, umbenennen und löschen Rollen unter **Verwaltung → Projektrollen** (siehe den Benutzerleitfaden, *Genehmigungsregelungen*). Eine Genehmigungsregelung gehört zu Projekten, nicht zu Personen: die Regelung sagt, welche Rolle welche Berechtigung hat, und jedes Projekt sagt, wer welche Rolle hat. Projekte können verschiedene Regelungen verwenden: kopieren Sie eine Regelung, ändern Sie die Kopie und wählen Sie sie in den Einstellungen der Projekte aus, die sie benötigen. Eine Regelung behält immer einen Inhaber von *Projekt verwalten*.

Die Projektberechtigung *Haushaltsverwalter* (`MANAGE_BUDGET`) bestimmt, wer den Haushalt, die Kostensätze und *Erforderliche Zeit* eines Projekts sieht und festlegt. Sie ist nicht Teil der globalen Verwaltung: ein BuggyWuggy-Administrator, der nicht in einer solchen Rolle des Projekts ist, sieht keine Kosten. Um jemandem nur diese Berechtigung zu geben, fügen Sie ihn der Rolle *Haushaltsverwalter* des Projekts hinzu.

Die Projektberechtigung *Eingeschränkte Vorgänge ansehen* (`VIEW_RESTRICTED_ISSUES`) ermöglicht es jemandem, alle eingeschränkten Vorgänge des Projekts zu sehen und Vorgänge einzuschränken; siehe den Benutzerleitfaden, *Eingeschränkte Vorgänge*. Wie *Haushaltsverwalter* ist sie nicht Teil der globalen Verwaltung; geben Sie sie durch Hinzufügen einer Person zur Rolle *Prüfer* (oder *Administratoren*) des Projekts.

Die Projektberechtigung *Testfallersteller* (`MANAGE_TESTS`) ermöglicht es jemandem, Testfälle des Projekts zu erstellen, zu ändern, zu archivieren und zu löschen; siehe den Benutzerleitfaden, *Tests*. Um einen Test durchzuführen, benötigt man nur die Berechtigung, Vorgänge zu erstellen. Sie wird auch durch die Rolle *Administratoren* gewährt.

Die Projektberechtigung *Prozessdefinitionsersteller* (`MANAGE_PROCESSES`) ermöglicht es jemandem, Prozessdefinitionen des Projekts zu erstellen, zu ändern, zu archivieren und zu löschen; siehe den Benutzerleitfaden, *Prozesse*. Um einen Prozess zu starten, benötigt man nur die Berechtigung, Vorgänge zu erstellen. Sie wird durch die Rolle *Administratoren* gewährt. Unter **Verwaltung → Entschließungen** wählen Sie aus, welche Entschließungen als abgeschlossen für einen Prozessschritt gelten (standardmäßig *Abgeschlossen* und *Behoben*); jede andere Entschließung lehnt den Schritt ab. Überfällige Schritte werden jede Minute überprüft (Einstellung `buggywuggy.processes.deadline-interval`); bei mehreren BuggyWuggy-Instanzen auf einer Datenbank wird jeder Schritt einmal eskaliert.

Beachten Sie, dass gewöhnliche Nutzer jedes Projekt sehen können, aber nicht an Vorgängen arbeiten können, bis Sie sie (oder eine Gruppe) der Rolle *Entwickler* eines Projekts hinzufügen. Um ein Projekt von allen zu verbergen, außer von dessen Mitgliedern, entfernen Sie die Gruppe `users` aus der Rolle *Benutzer* des Projekts.

Änderungen an Projektrollen wirken sich sofort aus; Nutzer müssen sich nicht erneut anmelden.

## Backup und Wiederherstellung {#backup-and-restore}

BuggyWuggy speichert seine Daten an zwei Stellen, und ein vollständiger Backup enthält beide:

- die **PostgreSQL-Datenbank**: alles außer dem Inhalt der angehängten Dateien;
- das **Datenverzeichnis** (`BUGGYWUGGY_DATA_DIR`): die angehängten Dateien und die
  [Schlüssel für Geheimnisse](#keys-for-secrets) in `secrets/` (es sei denn, Sie geben sie als Variablen an). Sein
  `cache`-Verzeichnis muss nicht gesichert werden: BuggyWuggy lädt den Inhalt erneut herunter, wenn er
  fehlt. Mit [Anhängen in Objekt-Speicher](#attachment-storage) befinden sich die angehängten Dateien
  in der Bucket-Datei.

Die Schlüssel schützen die Geheimnisse in der Datenbank: sichern Sie Backups des `secrets`-Verzeichnisses (oder der
Variablen oder Secret, die die Schlüssel enthalten) getrennt von den Datenbank-Backups, wo Sie können, und nur lesbar für root.

### Datenbank {#database}

Sicherung mit `pg_dump`. Es erzeugt einen konsistenten Snapshot, während BuggyWuggy weiterläuft:

```sh
pg_dump --format=custom --file=buggywuggy-$(date +%F).dump \
        --host=localhost --username=buggywuggy buggywuggy
```

Wiederherstellung in eine leere Datenbank, mit BuggyWuggy gestoppt:

```sh
sudo systemctl stop buggywuggy
sudo -u postgres psql -c "drop database buggywuggy"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
pg_restore --dbname=buggywuggy --host=localhost --username=buggywuggy --no-owner \
           buggywuggy-2026-11-11.dump
sudo systemctl start buggywuggy
```

### Anlagendateien {#attachment-files}

Dateien werden unter `<data directory>/attachments/` mit generierten Namen gespeichert; die Datenbank
weiß, welche Datei zu welcher Anlage gehört. Dateien werden nur hinzugefügt oder gelöscht, nie
geändert, also ist eine einfache Kopie während der Laufzeit von BuggyWuggy sicher. Backen Sie **zuerst** die Datenbank und die
Dateien direkt danach auf; dann hat jede Anlage in der Datenbank-Sicherung ihre Datei:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Stellen Sie die Dateien vor dem Start von BuggyWuggy in das Datenverzeichnis wieder her, besitzt von dem
`buggywuggy` Benutzer. Dateien, die in der Kopie, aber nicht mehr in der Datenbank vorhanden sind, verursachen keinen Schaden.

Mit [Anlagen in Objekt-Speicher](#attachment-storage), sichern Sie den Bucket (oder den Teil
unter dem Präfix) auf die gleiche Weise nach der Datenbank: schalten Sie die Versionierung des Buckets ein, oder
kopieren Sie ihn in einen anderen Bucket oder auf die Festplatte. Objekte werden ebenfalls nur hinzugefügt oder gelöscht:

```sh
aws s3 sync s3://acme-buggywuggy/attachments/ /backup/buggywuggy-files/
```

Testen Sie Ihre Wiederherstellungsvorgehensweise regelmäßig.

### Aus der Web-Oberfläche {#from-the-web-interface}

**Verwaltung → Backup** erstellt und stellt ein vollständiges Backup ohne Shell-Zugriff her: um BuggyWuggy auf einen anderen Server zu verschieben, um eine Testkopie der Produktion zu erstellen oder um nach einem Fehler zurückzugehen. Für geplante Backups verwenden Sie weiterhin `pg_dump` und eine Kopie des Datenverzeichnisses wie oben beschrieben.

**Backup-Daten** lädt `buggywuggy-<host>-<date>.zip` herunter, während BuggyWuggy weiterläuft. Es enthält:

- `database/<table>.copy`: jede Tabelle, in einem konsistenten Snapshot gelesen, im Format `COPY` von PostgreSQL; BuggyWuggy benötigt keine `pg_dump` dafür. Login-Sitzungen werden ausgeschlossen.
- `attachments/`: jede angehängte Datei dieses Snapshots.
- `manifest.json`, zuletzt geschrieben: die Version von BuggyWuggy und der Datenbank, ob es sich um eine Demo-Installation handelt, wer das Backup erstellt hat und wann, ein SHA-256-Prüfsumme jeder anderen Datei und ein SHA-256-Hash jedes [Schlüssels für Geheimnisse](#keys-for-secrets) (nicht die Schlüssel selbst). Ein unterbrochenes Herunterladen hat keinen Manifest und kann nicht wiederhergestellt werden.

Unterhalb des Buttons *Schlüssel für Geheimnisse* listet die Liste die vier Schlüssel (Zweifaktor-Login, Webhooks, KI-Server) und den Ursprung jedes Schlüssels auf: *Umgebungsvariable*, *Datei (…_FILE)* oder *Geheimnisordner*, mit der Variablen oder Datei. Die Schlüssel selbst werden nie angezeigt und sind nicht im Backup enthalten: bewahren Sie sie separat sicher auf.

Das ZIP-Datei enthält jede Passwort-Hash, E-Mail-Adresse und eingeschränkten Vorgang: bewahren Sie es so sicher wie den Server auf.

**Daten wiederherstellen** fragt nach einer solchen ZIP-Datei und prüft alles, bevor sich etwas ändert: das Format, jede Prüfsumme, dass das Backup nicht von einer neueren BuggyWuggy-Version stammt (ein Backup einer älteren Version wird durch die normalen Migrationen aktualisiert), dass ein Demo-Backup in eine Demo-Installation und ein normales Backup in eine normale Installation geht und dass genügend Festplattenspeicher vorhanden ist. Die Seite sagt dann, was das Backup enthält und was mit dem Zweifaktor-Login und den Webhooks geschieht:

- **Die gleichen Schlüssel** (immer, wenn Sie auf dem Server, der das Backup erstellt hat, wiederherstellen): alle behalten ihr Zweifaktor-Login, Webhooks behalten ihre Geheimnisse und der KI-Server behält seinen API-Schlüssel. Alles ist so wie es zum Zeitpunkt des Backups war.
- **Andere Schlüssel** (ein anderer Server): das Zweifaktor-Login wird zurückgesetzt (Benutzer richten es erneut beim nächsten Login ein), Webhooks werden ohne Geheimnis deaktiviert und der API-Schlüssel des KI-Servers wird entfernt (geben Sie ihn erneut unter **Verwaltung → KI-Server** ein; Backups von BuggyWuggy 3.2.3 und älterer Versionen speichern diesen Schlüssel nicht, und dann bleibt der API-Schlüssel erhalten). Um dies zu vermeiden, geben Sie dem neuen Server die Schlüssel des alten Servers vor der Wiederherstellung, mit BuggyWuggy gestoppt: kopieren Sie den `secrets`-Verzeichnis oder verwenden Sie `secrets export` (siehe [Schlüssel für Geheimnisse](#keys-for-secrets)).

Nach der Wiederherstellung prüft BuggyWuggy seine eigenen Schlüssel beim Start, nicht die des Backups.

Um zu bestätigen, geben Sie `RESTORE` und Ihr Passwort ein (und den Code Ihres zweiten Faktors, wenn Sie einen haben; Administratoren, die sich mit Single Sign-on anmelden, müssen sich innerhalb der letzten 15 Minuten angemeldet haben). Während der Wiederherstellung zeigt jede Seite ihren Fortschritt an und die API antwortet mit 503; Hintergrundaufgaben pausieren. BuggyWuggy lädt das Backup zunächst in einen separaten Schema `bw_restore`, aktualisiert es dort, speichert die Anlagen des Backups neben den aktuellen (wenn sie bereits vorhanden sind, werden sie übersprungen), und ersetzt dann alle Daten in einer Transaktion. Nur nach diesem Vorgang löscht es die Anlagen, die nur die ersetzen Daten hatten. Wenn etwas fehlschlägt, bleiben Daten und Anlagen wie sie waren. E-Mails, Benachrichtigungen und Webhook-Aufrufe, die im Backup noch warteten, werden nicht gesendet. Danach werden alle Benutzer abgemeldet und melden sich mit den Konten des Backups an.

**Bestehende Anlagen mit SHA-256 überprüfen.** Eine Anlage, die bereits mit der Größe der Datei des Backups gespeichert ist, zählt als diese Datei: ihr Name ist ein zufälliger Schlüssel, der nie für andere Inhalte verwendet wird. Eine Datei, die beschädigt wurde, ohne ihre Größe zu ändern (ein fehlerhafter Festplatte, ein halb überschriebener Block), bleibt so beschädigt. Klicken Sie auf *Bestehende Anlagen mit SHA-256 überprüfen*, um jede solche Datei zu lesen, sie mit der Prüfsumme im Backup zu vergleichen und eine beschädigte Datei durch die Backup-Kopie zu ersetzen. Die Wiederherstellung dauert dann länger: alle Anlagen werden einmal gelesen, aus dem Bucket mit [S3](#attachment-storage). Die letzte Wiederherstellung auf der Seite sagt, wie viele Dateien ersetzt wurden.

**Wo das Upload wartet.** Das hochgeladene ZIP-Datei wird in `<data directory>/restore/` aufbewahrt, bis die Wiederherstellung beginnt oder Sie eine andere Datei auswählen. Mit [Anlagen in S3](#attachment-storage) wird es ebenfalls im Bucket gespeichert, unter `restore/` (`BUGGYWUGGY_S3_RESTORE_PREFIX`), mit einer funktionierenden Kopie im temporären Verzeichnis: auf einer Plattform ohne persistente Festplatte ist kein Volume für sie erforderlich. Ein neuer Upload entfernt den vorherigen.

Voraussetzungen:

- der Datenbankbenutzer kann in der Datenbank einen Schema erstellen (er ist der Besitzer, wie in
  [Preparing the database](#preparing-the-database)); die Prüfung sagt dies, wenn dies nicht möglich ist;
- freier Speicherplatz auf der Festplatte für das hochgeladene Zip (im Datenverzeichnis oder mit S3 im temporären
  Verzeichnis) und, wenn Anlagen im Datenverzeichnis gespeichert werden, für die Anlagen der
  Sicherungskopie, die neben den aktuellen gespeichert werden;
- ein Reverse-Proxy, der den Upload des Zip-Dateis durchlässt: die Vorlagen in
  [docs/reverse-proxy](../../reverse-proxy/) erlauben jede Größe und eine Stunde für `/api/v1/admin/restore`
  nur. Aktualisieren Sie Ihre eigene Proxy-Konfiguration auf die gleiche Weise.

Nur Administratoren (*BuggyWuggy verwalten*) können eine Sicherungskopie erstellen oder wiederherstellen. Die letzte Wiederherstellung wird
auf der Seite angezeigt und in den Server-Logbuch geschrieben.

## Upgrade {#upgrading}

1. Führen Sie eine Sicherung durch (siehe oben).
2. Bauen Sie die neue `buggywuggy.jar` selbst oder laden Sie sie herunter.
3. Beenden Sie BuggyWuggy, ersetzen Sie die jar-Datei und starten Sie sie erneut.

Eine neue Version kann neue Einstellungen haben. Ihre Konfigurationsdatei wird nie geändert; um alle Einstellungen der neuen Version anzuzeigen, drucken Sie die Vorlage mit
`java -jar buggywuggy.jar config-template` aus und vergleichen Sie sie.

Datenbankänderungen werden automatisch beim Start angewendet und werden in der Tabelle
`flyway_schema_history` protokolliert. Stellen Sie nach einer Upgrade-Änderung der Datenbank keine Downgrade auf eine ältere jar-Datei vor; stattdessen sollten Sie die Sicherung wiederherstellen.

### Von 1.x zu 2.0 {#from-1x-to-20}

Die Version 2.0 fügt Zeitverfolgung, Zuweisungsgruppen, eingeschränkte Vorgänge, Tests und Prozesse hinzu (siehe die
[Release-Notes](../../release-notes-2.0.md)). Die Aktualisierung erfolgt wie bei jeder anderen: eine Sicherungskopie erstellen, die jar-Datei ersetzen und sie starten. Eine Datenbank von 1.x erhält zunächst die Migrationen ihrer eigenen 1.x-Version und anschließend die von 2.0 (V100 bis V109), die folgende Änderungen vornehmen:

- erteilen der Rolle *Administratoren* die neuen Projekterlaubnisse *Haushaltsverwalter*, *Eingeschränkte Vorgänge ansehen*, *Test-Ersteller* und *Prozess-Ersteller* in jedem Genehmigungsregelungsschema;
- fügen die leeren Rollen *Haushaltsverwalter*, *Tester*, *Prüfer* und *Prozessbesitzer* mit ihren Erlaubnissen in jedem Schema hinzu (eine Rolle mit einem solchen Namen, die bereits existiert, bleibt bestehen); in der Standard-Genehmigungsregelung *Haushaltsverwalter*, *Tester* und *Prozessbesitzer* können auch Vorgänge zugewiesen und Übergänge durchgeführt werden, sodass sie die Schritte ihres Rollen zugewiesen bekommen können;
- fügen die Vorgangstypen *Test* und *Prozess* nach *Funktion* hinzu;
- markieren die Lösungen *Behoben* und *Erledigt* als *als erledigt zählen* (siehe **Verwaltung → Lösungen**);
- lassen alle bestehenden Vorgänge unverändert: nicht eingeschränkt, nicht in einer Gruppenwarteschlange, ohne Zeitaufwand.

Nichts weiter ist erforderlich: es gibt keine neuen erforderlichen Einstellungen, und die Web-Oberfläche und E-Mail-Vorlagen von 2.0 sind mit der jar-Datei enthalten. E-Mail-Vorlagen, die Sie selbst geändert haben, bleiben bestehen; die drei neuen Vorlagen für Prozesse beginnen mit dem Text der jar-Datei. Gehen Sie nur zurück zu 1.x, indem Sie die Sicherungskopie wiederherstellen.

### Automatische Bereitstellung auf einem Testserver {#automatic-deployment-to-a-test-server}

Der CI-Workflow (`.forgejo/workflows/ci.yml`) kann jeden erfolgreichen Build von `main` auf
einen Testserver installieren: nach dem Job `build`, kopiert der Job `deploy-test` die jar-Datei über SSH und führt
[`deploy/buggywuggy-deploy`](../../../deploy/buggywuggy-deploy) auf dem Server mit sudo aus. Dieses Skript:

1. erstellt eine Sicherung der Datenbank mit `pg_dump` in `/var/backups/buggywuggy/` (nur für root lesbar;
   die letzten 10 werden beibehalten). Wenn die Sicherung fehlschlägt, stoppt es: nichts wird installiert und die
   laufende Version bleibt weiterhin aktiv;
2. installiert die jar-Datei als `/opt/buggywuggy/buggywuggy.jar`, wobei die alte Version als
   `buggywuggy.jar.previous` beibehalten wird;
3. startet den Dienst neu und wartet bis zu drei Minuten, bis `/actuator/health` `UP` meldet.
   Wenn dies nicht geschieht, wird die vorherige jar-Datei wiederhergestellt, der Dienst wird erneut gestartet, der Sicherungsschritt von Schritt 1
   wird umbenannt und der Job schlägt fehl.

Die Daten auf dem Testserver bleiben bestehen: eine neue Version wendet nur ihre Datenbankmigrationen an, wie
bei jeder [Aktualisierung](#upgrading). Diese Migrationen werden nicht rückgängig gemacht, wenn die vorherige jar-Datei wiederhergestellt wird.
Wenn die vorherige Version nach einem fehlgeschlagenen Deployment nicht mehr startet, stellen Sie die Sicherung wieder her, die der Job-Log benennt (siehe [Datenbank](#database), mit dem Dump von
`/var/backups/buggywuggy/`).

**Der Testserver.** Installieren Sie BuggyWuggy wie oben beschrieben (Java 25, PostgreSQL,
[systemd-Dienst](#running-as-a-service-systemd), optional eine
[Umkehrproxy](#https-with-a-reverse-proxy)), `curl` und `pg_dump` (Paket
`postgresql-client`, mindestens die Version des Datenbank-Servers; es kommt mit dem
Paket `postgresql`). Erstellen Sie dann einen Benutzer für die Bereitstellungen, der nur als root das Bereitstellungsskript ausführen darf:

```sh
sudo useradd --create-home --shell /bin/bash deploy
sudo install -m 755 -o root -g root deploy/buggywuggy-deploy /usr/local/sbin/buggywuggy-deploy
echo 'deploy ALL=(root) NOPASSWD: /usr/local/sbin/buggywuggy-deploy' \
  | sudo install -m 440 -o root -g root /dev/stdin /etc/sudoers.d/buggywuggy-deploy
sudo visudo -cf /etc/sudoers.d/buggywuggy-deploy
```

Das Skript liest den Port und die Datenbankeinstellungen (`BUGGYWUGGY_PORT`, `BUGGYWUGGY_DB_URL`,
`BUGGYWUGGY_DB_USER`, `BUGGYWUGGY_DB_PASSWORD`) aus `/etc/buggywuggy/buggywuggy.env`; es liest
diese Datei, führt sie aber nicht aus. Der Dienst, die Pfade und die Anzahl der Sicherungen, die beibehalten werden sollen, befinden sich am
Anfang des Skripts.

**Ein SSH-Schlüssel für den Workflow.** Erstellen Sie ein Schlüsselpaar ohne Passphrase, nur für diesen Zweck, und erlauben Sie
es für den Benutzer `deploy` auf dem Testserver:

```sh
ssh-keygen -t ed25519 -N '' -C 'buggywuggy ci deploy' -f deploy_key
sudo install -d -m 700 -o deploy -g deploy ~deploy/.ssh
sudo install -m 600 -o deploy -g deploy deploy_key.pub ~deploy/.ssh/authorized_keys
ssh-keyscan TEST-SERVER > known_hosts    # check the fingerprint with ssh-keygen -lf known_hosts
```

**Forgejo.** In den Repository-Einstellungen unter *Actions*:

| Art | Name | Wert |
|---|---|---|
| Variable | `DEPLOY_HOST` | Der Hostname des Testservers. Ohne ihn wird der Job `deploy-test` übersprungen. |
| Variable | `DEPLOY_USER` | Optional; Standardwert `deploy`. |
| Geheimnis | `DEPLOY_SSH_KEY` | Der Inhalt von `deploy_key` (der private Schlüssel). |
| Geheimnis | `DEPLOY_KNOWN_HOSTS` | Der Inhalt von `known_hosts`: der Job verbindet sich nur mit einem Server mit dieser Host-Key. |

Löschen Sie dann die lokale `deploy_key`. Der Forgejo-Runner muss in der Lage sein, den Testserver
auf Port 22 zu erreichen. Der Job wird nur bei Push-Operationen auf `main` ausgeführt; Pull-Requests und andere Branches werden gebaut und getestet, aber nicht bereitgestellt.

## Monitoring {#monitoring}

| URL | Zweck |
|---|---|
| `/actuator/health` | Gibt `{"status":"UP"}` zurück, wenn die Anwendung und ihre Datenbank gesund sind. Verwenden Sie sie für Lastenausgleicher und Überwachung. |
| `/actuator/health/liveness` | `UP`, während die Anwendung selbst läuft, auch wenn die Datenbank ausfällt: für einen Liveness-Check, sodass ein Datenbankausfall sie nicht neu startet. |
| `/actuator/health/readiness` | `UP`, wenn die Anwendung gestartet und ihre Datenbank antwortet: für einen Readiness-Check. |
| `/actuator/info` | Grundlegende Anwendungsinformationen. |
| `/api/docs` | Interaktive API-Dokumentation. |
| `/api/openapi` | Die OpenAPI-Beschreibung der REST-API, zur Erstellung von API-Clients. |

Die Anwendung protokolliert in die Standardausgabe. Mit systemd können Sie sie mit `journalctl -u buggywuggy` ansehen.

## Problembehandlung {#troubleshooting}

**Die Anwendung startet nicht: "Connection refused" oder "password authentication failed".**
Prüfen Sie `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` und `BUGGYWUGGY_DB_PASSWORD`, und prüfen Sie, ob
PostgreSQL Verbindungen von diesem Host akzeptiert (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Aktivieren Sie die Erweiterung einmal als Superuser (siehe [Preparing the database](#preparing-the-database))
und starten Sie erneut.

**"BuggyWuggy startete nicht: ein Schlüssel für Geheimnisse in der Datenbank fehlt oder ist falsch".**
Ein Schlüssel, der Geheimnisse in der Datenbank verschlüsselt, ist verloren gegangen, oder ein anderer Schlüssel wurde angegeben (zum Beispiel
nach dem Umzug auf neue Hardware oder Kubernetes, oder ein verlorener Datenverzeichnis). Geben Sie den ursprünglichen Schlüssel
zurück; die Nachricht nennt die Variable und die Datei, nach der gesucht wurde. Lassen Sie BuggyWuggy keinen neuen Schlüssel erstellen: siehe [Keys for secrets](#keys-for-secrets), auch für das zu tun, wenn der Schlüssel wirklich
verloren gegangen ist.

**"Es gibt keinen Schlüssel … BUGGYWUGGY_SECRETS_GENERATE ist false".**
Eine neue Installation ohne Schlüssel: generieren Sie sie mit `java -jar buggywuggy.jar secrets generate`
und geben Sie sie wie in [Keys for secrets](#keys-for-secrets) beschrieben an.

**Auf Kubernetes: "Invalid value '${BUGGYWUGGY_PORT:8080}' for configuration property 'server.port'".**
Kubernetes gibt jedem Pod Variablen für jeden Service in seinem Namespace; für einen Service mit dem Namen
`buggywuggy` ist eine davon `BUGGYWUGGY_PORT=tcp://…`, die BuggyWuggy als Port liest. Setzen Sie
`enableServiceLinks: false` in der Pod-Spezifikation, wie es in den [Beispielen](#running-on-kubernetes) geschieht.

**Keine E-Mails werden empfangen.**
Öffnen Sie **Verwaltung → E-Mail**. Wenn es heißt, dass das Versenden von E-Mails nicht konfiguriert ist, setzen Sie
`buggywuggy.mail.host` und starten Sie erneut. Andernfalls verwenden Sie **Testmail versenden**: eine Fehlermeldung vom
E-Mail-Server wird sofort angezeigt. E-Mails, die wiederholt fehlgeschlagen sind, werden mit ihrer Fehlermeldung aufgelistet und
können erneut gesendet werden. Prüfen Sie auch, ob die Benutzer eine E-Mail-Adresse haben, ob sie Benachrichtigungen
in ihrem Profil nicht deaktiviert haben, und beachten Sie, dass E-Mails zusammengefasst und nach einer Minute Ruhe gesendet werden.

**Der Log sagt "a template could not be written".**
BuggyWuggy fand keine Konfigurationsdatei und kann keine erstellen, an der Stelle, die in der Nachricht genannt wird.
Das ist harmlos: es startet mit den eingebauten Standardwerten und den Umgebungsvariablen. Erstellen Sie die Datei selbst mit `java -jar buggywuggy.jar config-template`, siehe
[Konfigurationsdatei](#configuration-file).

**Meine Änderungen in der Konfigurationsdatei haben keine Wirkung.**
Prüfen Sie unter **Verwaltung → E-Mail**, welche Konfigurationsdatei verwendet wird, dass Sie den `#`
vor der Einstellung *und* vor den Schlüsseln darüber entfernt haben, dass die Einrückung unverändert blieb,
und dass Sie BuggyWuggy neu gestartet haben. Prüfen Sie auch, ob die Einstellung nicht auch als Umgebungsvariable gesetzt ist (für systemd in `/etc/buggywuggy/buggywuggy.env`).

**Ein Import schlägt mit "The server refused the access token" oder "may not read" fehl.**
Der Token ist falsch, abgelaufen oder hat keine Leseberechtigung für Repositorys oder Vorgänge. Erstellen Sie einen neuen in
Forgejo unter *Einstellungen → Anwendungen*, auf GitHub unter *Einstellungen → Entwickler-Einstellungen*, oder in
GitLab unter *Einstellungen → Zugriffstoken* (Bereich `read_api`). Für Jira Cloud geben Sie die
E-Mail-Adresse des Kontos ein, das den API-Token besitzt; für einen persönlichen Zugriffstoken in Jira lassen Sie den Benutzernamen leer. Redmine ignoriert API-Schlüssel, und Benutzernamen und Passwörter, bis ein Administrator *REST Webdienst aktivieren* aktiviert (*Verwaltung → Einstellungen → API*). Trac antwortet mit "No XML-RPC interface", wenn das TracXMLRPC-Plugin fehlt oder ausgeschaltet ist, und mit "may not read", wenn der
Benutzer die Berechtigung XML_RPC nicht hat. Für ein
privates Repository muss der
Benutzer des Tokens das Repository sehen können; für eine GitHub-Organisation, die dies erfordert, muss der Token auch von der Organisation (oder autorisiert mit SSO) genehmigt werden.

**Ein Import scheint stehen geblieben zu sein.**
Schauen Sie sich die Statuszeile an: sie wartet wahrscheinlich auf die Rate-Limitierung der Quelle und sagt bis
wann. Imports von GitHub warten maximal eine Stunde auf einmal. Der Log auf der Importseite oder
`journalctl -u buggywuggy` zeigt an, was zuletzt geschehen ist.

**Anhänge eines GitHub-Imports wurden nicht kopiert.**
GitHub gibt nur die Dateien privater Repositorys an einen angemeldeten Browser weiter. Die Texte behalten die Links zu den Originalen bei; der Log listet jede Datei auf, die nicht kopiert wurde.

**Ein Import ist "Interrupted".**
BuggyWuggy wurde während des Imports gestoppt. Verwenden Sie **Erneut ausführen**: was bereits importiert wurde, wird übersprungen.

**Ich habe den Setup-Token verloren.**
Starten Sie BuggyWuggy neu. Solange kein Administrator erstellt wurde, wird bei jedem Start ein neuer Token in den
Log geschrieben. Alternativ setzen Sie `BUGGYWUGGY_SETUP_TOKEN`.

**Das Anmelden funktioniert, aber jede Änderung schlägt mit "403 Forbidden" fehl.**
Der Browser muss den `XSRF-TOKEN` Cookie als Header zurücksenden. Dies schlägt fehl, wenn ein Proxy Cookies oder Header entfernt, oder wenn BuggyWuggy über verschiedene Hostnamen erreicht wird. Stellen Sie sicher, dass Benutzer immer eine URL verwenden, und dass der Proxy Cookies unverändert weiterleitet.

**Benutzer werden sofort hinter HTTPS abgemeldet, oder können sich nicht über plain HTTP anmelden.**
`BUGGYWUGGY_SECURE_COOKIES=true` funktioniert nur über HTTPS. Verwenden Sie `false` für Testinstallationen über plain-HTTP.
