<!-- source: installation.md d702e7814cd5b20346e5a5b3d25e477034523790 machine -->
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
   - [E-Mail](#e-mail)
   - [Vorgänge per E-Mail](#issues-from-e-mail)
   - [Zwei-Faktor-Login](#two-factor-login)
   - [Schlüssel für Geheimnisse](#keys-for-secrets)
   - [Single Sign-on](#single-sign-on)
6. [BuggyWuggy ausführen](#running-buggywuggy)
7. [Erste Schritte](#first-time-setup)
8. [Als Dienst ausführen (systemd)](#running-as-a-service-systemd)
9. [HTTPS mit einem Reverse Proxy](#https-with-a-reverse-proxy)
10. [Auf Kubernetes ausführen](#running-on-kubernetes)
11. [Verwaltung](#administration)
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
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Auf `true` setzen, wenn Benutzer über HTTPS auf BuggyWuggy zugreifen (empfohlen). Das Session-Cookie wird dann nur über HTTPS gesendet. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(zufällig, in den Log geschrieben)* | Festes Token für die erste Einrichtung. Nützlich für automatisierte Installationen. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relativ zum Arbeitsverzeichnis) | Verzeichnis für Anlagen und, sofern nicht anders angegeben, die [Schlüssel für Geheimnisse](#keys-for-secrets). Es wird angelegt, wenn es nicht vorhanden ist, und muss von BuggyWuggy beschreibbar sein. Verwenden Sie in der Produktion einen absoluten Pfad, z. B. `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | Größte Datei, die angehängt werden kann, z. B. `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Größte Gesamtgröße der Dateien in einem Upload. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Wo Benutzer die Quellcode erhalten, angezeigt unter Hilfe → Über. Die AGPL erfordert, die Quelle der Version anzubieten, die Sie ausführen: richten Sie sie auf Ihr eigenes Repository, wenn Sie BuggyWuggy geändert haben. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Bei Single Sign-on: wer sich mit einem Passwort anmelden darf (`all`, `system-admins`, `none`); siehe [Single Sign-on](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: jeder Benutzer meldet sich mit einem Code aus einer Authenticator-App an, zusätzlich zum Passwort; siehe [Zwei-Faktor-Anmeldung](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | Der Name, den Authenticator-Apps mit dem Code anzeigen, z. B. `BuggyWuggy ACME`, wenn Benutzer mehrere Installationen haben. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY` | *(die Dateien in `<data directory>/secrets/`)* | Die Schlüssel für Geheimnisse in der Datenbank, in Base64; siehe [Schlüssel für Geheimnisse](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Erstelle einen fehlenden Schlüssel für Geheimnisse, wenn dadurch nichts verloren geht (neue Installation). Auf `false` setzen, wenn der Datenträger nicht beibehalten wird, z. B. auf [Kubernetes](#running-on-kubernetes); BuggyWuggy startet dann nicht ohne die Schlüssel. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Schreibe eine [Konfigurationsdateivorlage](#configuration-file) beim ersten Start, wenn keine vorhanden ist. Auf `false` setzen in Containern. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Lade das xkcd-Comic des Spenden-Textes auf der Anmeldeoberfläche einmal von imgs.xkcd.com herunter (siehe [Spende](#donation)). `false`: BuggyWuggy kontaktiert xkcd.com nie, und die Anmeldeoberfläche zeigt nur die Attribuierung des Comics an. |

**Werte aus Dateien (`_FILE`).** Jede `BUGGYWUGGY_…` Variable kann auch als denselben Namen mit `_FILE`: den Pfad einer Datei, die den Wert enthält, wie z. B. eine gemountete Kubernetes- oder Docker-Secret. Beispiel: `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Ein Zeilenumbruch am Ende der Datei wird ignoriert. Dies hält Passwörter außerhalb der Umgebung des Prozesses und außerhalb von `docker inspect`. Wenn sowohl `BUGGYWUGGY_X` als auch `BUGGYWUGGY_X_FILE` gesetzt sind, wird `BUGGYWUGGY_X` verwendet und der Log warnt; eine `_FILE`, die nicht gelesen werden kann, stoppt BuggyWuggy beim Start. (Spring Boots eigene `spring.config.import=configtree:/run/secrets/` funktioniert ebenfalls.)

Da BuggyWuggy eine Spring Boot-Anwendung ist, können beliebige Standard-Einstellungen von Spring Boot auch als Umgebungsvariable angegeben werden. Eine, die hinter einem Reverse Proxy nützlich ist:

| Variable | Empfohlener Wert | Beschreibung |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Vertraue den `X-Forwarded-*`-Headern Ihres Reverse Proxys, damit die Anwendung den ursprünglichen Schema (HTTPS) und Host kennt. Setzen Sie dies nur, wenn BuggyWuggy **nur** über den Proxy erreicht werden kann. |

Die Anmelde-Sicherheit ist integriert: nach 5 fehlgeschlagenen Anmeldeversuchen für denselben Benutzernamen von derselben Adresse werden weitere Versuche 15 Minuten lang abgelehnt, ebenso alle Anmeldungen von einer Adresse mit 50 fehlgeschlagenen Versuchen für beliebige Benutzernamen (Einstellungen `buggywuggy.security.login-throttle.*`).
Hinter einem Reverse Proxy hängt dies davon ab, dass der Proxy den echten Client-Adressen weiterleitet; siehe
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

Einige Geheimnisse werden im Datenbank mit AES-256-GCM verschlüsselt gespeichert, sodass eine Kopie der Datenbank,
wie ein Backup, sie nicht preisgibt. Jeder Typ hat seinen eigenen Schlüssel aus 32 zufälligen Bytes:

| Schlüssel | Verschlüsselt | Variable | Datei in `<data directory>/secrets/` |
|---|---|---|---|
| Zwei-Faktor | Die Geheimnisse der [Zwei-Faktor-Anmeldung](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | Die Geheimnisse, die [Webhook](#webhooks)-Aufrufe signieren | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| AI-Server | Der API-Schlüssel des AI-Servers | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |

BuggyWuggy nimmt jeden Schlüssel aus dem ersten dieser Orte, der ihn hat:

1. die Variable, mit dem Schlüssel in Base64 (44 Zeichen);
2. die Variable mit `_FILE`, z. B. `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: der Pfad einer Datei mit
   dem Schlüssel, entweder die 32 Bytes selbst oder Base64-Text;
3. die Datei in `<data directory>/secrets/`.

Ein Wert, der gesetzt, aber nicht nutzbar ist (kein Base64, nicht 32 Bytes, eine nicht lesbare Datei) stoppt
BuggyWuggy beim Start; es wechselt nie zum nächsten Ort. **Verwaltung → Backup**
zeigt an, wo jeder Schlüssel herkommt, nie den Schlüssel selbst.

**Eine neue Installation** erhält ihre Schlüssel in `<data directory>/secrets/` beim ersten Start,
nur für den BuggyWuggy-Benutzer lesbar. Mit `BUGGYWUGGY_SECRETS_GENERATE=false` ist das nicht der Fall:
dann müssen die Schlüssel gegeben werden, und BuggyWuggy startet nicht ohne sie.

**Ein fehlender oder geänderter Schlüssel stoppt BuggyWuggy.** BuggyWuggy erfasst einen Fingerabdruck (SHA-256) von
jedem Schlüssel in der Datenbank. Wenn ein Schlüssel später fehlt oder anders ist, oder wenn die Datenbank Geheimnisse enthält, aber der Schlüssel, der sie verschlüsselt hat, weg ist, startet BuggyWuggy nicht, und der Log sagt
welcher Schlüssel und wo er gesucht wurde. In diesem Fall erstellt es nie einen neuen Schlüssel: die Geheimnisse, die mit dem alten verschlüsselt wurden, würden verloren gehen. Geben Sie den ursprünglichen Schlüssel zurück (aus einem Backup des `secrets`
Verzeichnisses oder des Kubernetes Secrets). Nur wenn er wirklich verloren ist: entfernen Sie die Geheimnisse, die er verschlüsselt hat, und den aufgezeichneten Fingerabdruck, und starten Sie erneut, z. B. für den Zwei-Faktor-Schlüssel:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(für den Webhook-Schlüssel: `update webhook set active = false, secret_encrypted = ''::bytea;` und
geben Sie jedem Webhook ein neues Geheimnis; für den AI-Server-Schlüssel: `delete from application_setting where
key = 'ai-server.api-key';` und geben Sie den API-Schlüssel erneut ein).

**Erzeugen der Schlüssel** ohne BuggyWuggy zu starten, z. B. für Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

Der erste schreibt `two-factor.key`, `webhook.key` und `ai-server.key` in `bw-secrets/`
(nie eine Datei überschreiben); der zweite druckt `BUGGYWUGGY_TWO_FACTOR_KEY=…` Zeilen stattdessen aus.

**Verschieben einer Installation** an einen anderen Ort, z. B. Kubernetes, ohne zweiten-Faktor
Anmeldungen, Webhook-Geheimnisse und den API-Schlüssel des AI-Servers zu verlieren: auf dem alten Server, als BuggyWuggy-Benutzer
und mit seiner Umgebung, drucken Sie die Schlüssel aus, die er jetzt verwendet:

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

## Auf Kubernetes laufen {#running-on-kubernetes}

BuggyWuggy läuft in einem Container wie jede Java-Service. Auf Kubernetes und anderen Plattformen, bei denen der Speicher eines Containers bei einem Neustart verloren geht, achten Sie darauf, wo sich dessen Zustand befindet:

| Was | Wo auf Kubernetes |
|---|---|
| Die Datenbank | Eine PostgreSQL außerhalb des Pods (eine verwaltete Datenbank oder ein Operator), siehe [Voraussetzungen](#requirements). |
| Einstellungen | Umgebungsvariablen aus einem ConfigMap; Passwörter aus einem Secret mit [`_FILE`](#configuration). |
| [Schlüssel für Geheimnisse](#keys-for-secrets) | Ein Secret, erstellt einmal mit `secrets generate`. **Nicht** von BuggyWuggy erstellt: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Anlagen, hochgeladene Sicherungen zum Wiederherstellen | Das Datenverzeichnis, auf einem PersistentVolumeClaim. |
| Temporäre Dateien | `/tmp`, eine `emptyDir`. |

Das Repository enthält ein Beispiel: [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml)
(ConfigMap, PersistentVolumeClaim, Deployment, Service und Ingress), und
[`docs/kubernetes/Dockerfile`](../../kubernetes/Dockerfile) für das Bild.

**1. Das Bild.** Es gibt noch kein veröffentlichtes Bild. Erstellen Sie eines aus einer Version: setzen Sie
`buggywuggy.jar` neben `Dockerfile` und führen Sie aus

```sh
docker build -t registry.example.org/buggywuggy:3.2.3 .
docker push registry.example.org/buggywuggy:3.2.3
```

Das Bild läuft als nicht berechtigter Benutzer (uid 10001) mit dem Datenverzeichnis
`/var/lib/buggywuggy`, und schreibt keine Konfigurationsvorlage.

**2. Die Datenbank.** Erstellen Sie die Datenbank und ihren Benutzer wie in
[Vorbereiten der Datenbank](#preparing-the-database), einschließlich der Erweiterung `pg_trgm`, und setzen Sie
das Passwort in ein Secret:

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. Die Schlüssel.** Erstellen Sie sie einmal, bewahren Sie eine Kopie an einem sicheren Ort auf, und setzen Sie sie in ein Secret:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Um eine bestehende Installation zu verschieben: verwenden Sie `secrets export --out bw-secrets/` auf dem alten Server
stattdessen (siehe [Schlüssel für Geheimnisse](#keys-for-secrets)), und verschieben Sie die Daten mit einer
[Sicherung und Wiederherstellung über die Web-Oberfläche](#from-the-web-interface).

**4. Anwenden** des Beispiels nachdem Sie das Bild, den Hostnamen (`bugs.example.org`), die
Adresse der Datenbank und die Größe des Volumes geändert haben:

```sh
kubectl apply -f buggywuggy.yaml
kubectl logs deployment/buggywuggy -f
```

Der Pod erhält die Schlüssel und das Datenbankpasswort als Dateien (`BUGGYWUGGY_…_FILE`), also
nicht in seiner Umgebung. Der Start-Test gibt den Setup-Token für die [erste Einrichtung](#first-time-setup);
oder setzen Sie `BUGGYWUGGY_SETUP_TOKEN` (aus einem Secret) für eine automatisierte Installation.

**Hinter dem Ingress.** Das Beispiel setzt `SERVER_FORWARD_HEADERS_STRATEGY=framework` und
`BUGGYWUGGY_SECURE_COOKIES=true`; der Ingress beendet HTTPS. Tun Sie dies nur, wenn BuggyWuggy
über den Ingress allein erreicht werden kann, und prüfen Sie, dass der Ingress-Controller `X-Forwarded-For` ersetzt
statt was der Client gesendet hat (ingress-nginx tut dies, es sei denn
`use-forwarded-headers` ist aktiv); siehe [HTTPS mit einem Reverse Proxy](#https-with-a-reverse-proxy).
`proxy-body-size` ermöglicht große Sicherungen für eine Wiederherstellung.

**Ein Replikat.** Führen Sie einen Pod mit der Strategie `Recreate` aus: das Volume ist `ReadWriteOnce`, und
eine Wiederherstellung (ihre Upload und ihr Fortschritt) wird vom Pod bearbeitet, der sie empfangen hat. Sitzungen,
E-Mails und geplante Aufgaben sind in der Datenbank, also setzt ein neu gestarteter Pod dort fort, wo der vorherige
aufgehört hat.

**Ein Upgrade** ist das Ändern des Bild-Labels. Der neue Pod migriert die Datenbank beim Start; erstellen Sie zuerst
eine Datenbank-Sicherung, wie in [Ein Upgrade](#upgrading).

**Sicherungen.** Sicherung der Datenbank mit Ihren PostgreSQL-Tools und des Volumes mit Ihren
Volumensicherungen, oder laden Sie eine vollständige Sicherung unter **Verwaltung → Sicherung** herunter. Bewahren Sie den
Secret mit den Schlüsseln getrennt von diesen auf.

## Verwaltung {#administration}

Nutzer mit der globalen Berechtigung *BuggyWuggy verwalten* (standardmäßig die Gruppe
`administrators`) sehen **Verwaltung** in der oberen Leiste. Sie hat diese Seiten:

- **Nutzer**: Nutzer finden, erstellen und bearbeiten. Auf der Seite eines Nutzers können Sie den Namen und
  E-Mail-Adresse ändern, das Konto deaktivieren, ein neues Passwort setzen und Gruppenmitgliedschaften ändern. Nur
  Systemadministratoren können andere Systemadministratoren erstellen oder verwalten.
  - Neue Nutzer werden der Gruppe `users` hinzugefügt.
  - Deaktivierte Nutzer können sich nicht anmelden, aber ihr Name bleibt auf ihren Vorgängen und Anmerkungen.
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
  Projekt Säulen hinzufügen; siehe *Das Board* im [Benutzerhandbuch](user-guide.md#the-board).
- **Zeiterfassung**: die **Währung** von Budgets, Sätzen und Kosten (ein ISO 4217-Code wie
  `EUR`; nur zur Anzeige, das Ändern bewirkt keine Umrechnung von Beträgen) und die **Stunden pro Tag**, wie viele
  Stunden `1d` bedeuten, wenn Nutzer Zeit eingeben (Standardwert 8; es beeinflusst nur, wie Eingaben gelesen werden, gebuchte
  Zeit wird in Minuten gespeichert). Budgets und Kostenätze werden pro Projekt von deren Haushaltsverwaltern festgelegt; siehe *Zeiterfassung* im [Benutzerhandbuch](user-guide.md#time-tracking).
- **E-Mail**: der Status des E-Mail-Server mit **Testmail versenden** und der verwendeten Konfigurationsdatei, die E-Mail-Vorlagen, die Sprachen, in denen E-Mails verfügbar sind, und E-Mails, die nicht gesendet werden konnten. Eine Sprache kann aktiviert oder deaktiviert, zur Standard-Sprache gemacht, hinzugefügt und gelöscht werden; die Standard-Sprache kann nicht deaktiviert oder gelöscht werden. Fehlgeschlagene E-Mails können erneut gesendet oder verworfen werden.
- **Einfuhr**: kopieren Sie die Vorgänge eines anderen Vorgangstrackers in BuggyWuggy; siehe
  [Importieren von anderen Trackern](#importing-from-other-trackers).
- **Webhooks**: posten Sie, was mit Vorgängen geschieht, in ein anderes Programm; siehe [Webhooks](#webhooks).
- **Prozessvorlagen**: die Bibliothek, die unter *Aus Vorlage…* in jedem Projekt angeboten wird; siehe
  [Prozessvorlagen](#process-templates).
- **Backup**: ein vollständiges Backup herunterladen oder eins wiederherstellen; siehe
  [Von der Web-Oberfläche](#from-the-web-interface).
- **Spende**: unterstützen Sie das Projekt; siehe [Spende](#donation).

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

- **Vorlagen von BuggyWuggy** sind auf Englisch und Niederländisch vorhanden und werden aus dem Programm selbst gelesen, also sind sie direkt nach der ersten Installation vorhanden und eine neue Version bringt neue Beispiele mit. Nutzer sehen sie in der Sprache ihres Profils, andernfalls in der Standard-Sprache, andernfalls auf Englisch. Sie können nicht geändert oder gelöscht werden: **Hüllen** beendet das Angebot einer Vorlage (**Wiedersehen** bringt sie zurück), und **Kopieren als eigene Vorlage** erstellt eine Kopie, die geändert werden kann.
- **Eigene Vorlagen** werden in einer Sprache geschrieben, die bei der Speicherung gewählt wird, und werden allen Nutzern angeboten. **Neue Vorlage** öffnet einen YAML-Editor; die Datei wird wie bei einem Import überprüft und abgewiesen, mit der Zeile des ersten Problems, wenn sie nicht gültig ist. **Als Vorlage speichern** im **⋯** Menü einer Prozessdefinition speichert diese Definition in Ihrer Sprache. Eine eigene Vorlage kann Nutzer, Gruppen und Testfälle benennen; wenn sie in einem Projekt verwendet wird, werden sie wie bei einem Import aufgelöst.

Projekteinstellungen (Details, Komponenten, Versionen und Personen in Rollen) befinden sich auf der **Projekteinstellungen**-Seite jedes Projekts; siehe das [Benutzerhandbuch](user-guide.md#project-settings). Archivieren,
Löschen und Ändern des Schlüssels eines Projekts kann nur von BuggyWuggy-Administratoren durchgeführt werden.

Globale Genehmigungen werden in der Anmelde-Sitzung gespeichert. Wenn eine Gruppe eine globale Genehmigung gewinnt oder verliert, oder jemand einer solchen Gruppe beitritt oder verlässt, werden die betroffenen Nutzer abgemeldet und erhalten die neuen Genehmigungen, wenn sie sich erneut anmelden. Dies gilt auch für Sie, wenn Sie eine Gruppe ändern, zu der Sie gehören. Um Ausfälle zu vermeiden, können Sie *BuggyWuggy verwalten* nicht von einer Gruppe entziehen, die Ihre einzige Quelle dafür ist; Systemadministratoren behalten immer jede Genehmigung.

### Import aus anderen Trackern {#importing-from-other-trackers}

**Verwaltung → Einfuhr** kopiert Vorgänge aus einem anderen Tracker in ein BuggyWuggy-Projekt, einschließlich
der Anmerkungen, Anlagen und Historie. Bugzilla (5.0 und neuer), Forgejo (es umfasst auch Gitea
und codeberg.org), GitHub (github.com und GitHub Enterprise Server), GitLab (gitlab.com und
selbstverwaltet), Jira (Cloud, oder Server / Data Center an Ihrer eigenen Adresse), Redmine und Trac sind
verfügbar.

**Eine Einfuhr liest nur.** Sie verändert nichts im Quellsystem: der Importer kann nur Leseanfragen (GET) senden,
also nichts schreiben, schließen, kommentieren oder markieren. Ein Token mit
schreibgeschützten Berechtigungen reicht aus. Die einzige Ausnahme ist Trac, dessen XML-RPC-Schnittstelle
nur POST-Anfragen annimmt, auch zum Lesen: dort kann der Importer nur eine festgelegte Liste von Methoden
aufrufen, die lesen (wie `ticket.get` und `ticket.changeLog`); jede andere Methode wird abgewiesen, bevor etwas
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

Die GitLab-Importfunktion liest ein Projekt über GitLab's REST API (v4), mit demselben vierstufigen
Assistenten.

1. **Verbindung.** Die Adresse ist `https://gitlab.com`, oder die Adresse Ihres eigenen GitLab
   (einschließlich des Pfades, z. B. `https://example.org/gitlab`; BuggyWuggy findet die API unter
   `/api/v4`). Ein Token ist für öffentliche Projekte auf einem eigenen GitLab optional, aber
   gitlab.com und die meisten anderen großen öffentlichen Server (z. B. gitlab.gnome.org) zeigen Bezeichnungen,
   Kommentare und Historie nur für angemeldete Benutzer an: dort reicht ein Token eines beliebigen kostenlosen Kontos aus.
   *Verbindung testen* ohne Token prüft dies bereits.
   - Erstellen Sie ein persönliches, projekt- oder gruppenbezogenes Zugriffstoken mit dem **Bereich `read_api`** unter
     *Einstellungen → Zugriffstoken*. Es braucht nie mehr: der Importer liest nur.
   - Mit dem Token eines GitLab-Administrators oder für Personen, die ihre E-Mail-Adresse
     öffentlich gemacht haben, kann BuggyWuggy Personen anhand der E-Mail-Adresse auf bestehende Konten abgleichen.
2. **Repository.** Projekte können in Untergruppen sein: suchen Sie oder geben Sie den vollständigen Pfad ein, z. B.
   `group/subgroup/project`.
3. **Zuordnung** und 4. **Beginn** funktionieren wie bei Forgejo. Andere GitLab-Vorgangstypen als *issue*
   (*incident*, *test case*, *task*) werden als `type:Incident` usw. gelistet; sie werden nicht importiert, es sei denn,
   Sie ordnen sie einem Vorgangstyp zu.

Was importiert wird, wo sich dies von Forgejo unterscheidet:

| GitLab | BuggyWuggy |
|---|---|
| Notizen | Kommentare. **Interne Notizen werden nicht importiert**: BuggyWuggy hat keine internen Kommentare, daher wären sie für jeden sichtbar, der das Projekt durchsuchen kann. |
| Systemnotizen und Ressourcenereignisse (Bezeichnungen, Meilenstein, Schließen, Wiederöffnen, Titel, Zugewiesene, Fälligkeitsdatum) | Historie mit dem ursprünglichen Autor und Datum. Änderungen an Titel, Zugewiesenen und Fälligkeitsdatum werden aus GitLab's (Englischen) Systemnotizen gelesen. |
| Vertrauliche Vorgänge | Vorgänge mit der Bezeichnung `confidential`. BuggyWuggy hat keine vertraulichen Vorgänge: beschränken Sie ggf. die Personen, die das Projekt durchsuchen können. |
| Verknüpfte Vorgänge: *is blocked by* / *relates to* | *Blocks* / *Relates* Links |
| Merge-Anfragen, die mit dem Vorgang zusammenhängen | **Externe Links** zur Merge-Anfrage |
| Uploads in Texten (`/uploads/…`) | Anlagen, und der Text verlinkt auf die Kopie. BuggyWuggy verwendet die Uploads-API (GitLab 17.4 und später) und andernfalls die Webadresse des Projekts. |
| `#12`, `group/project#12`, Links zu `…/-/issues/12` | Der Schlüssel des importierten Vorgangs; andere Referenzen werden zu Links auf GitLab. `!12` (Merge-Anfragen) bleibt so, wie es ist. |

Nicht importiert: Epics, Iterationen, Gewicht, Zeiterfassung, Award-Emojis und die Aufgabenhierarchie
(Kinderaufgaben werden als separate Vorgänge importiert, ohne Elternteil).

**Grenzwerte.** gitlab.com erlaubt etwa 2000 API-Anfragen pro Minute mit einem Token. Ein Import erzeugt
etwa sieben Anfragen pro Vorgang, plus eine pro Anlage und eine pro Person.

#### Jira {#jira}

Die Jira-Importfunktion liest ein Jira-Projekt über die REST API v2, die sowohl Jira Cloud als auch Jira Server / Data Center besitzen, mit demselben vierstufigen Assistenten.

1. **Verbindung.** Die Adresse Ihres Jira: `https://your-site.atlassian.net` für Jira Cloud,
   oder die Adresse Ihres eigenen Servers, einschließlich des Pfades (z. B. `https://example.org/jira`). Ein Link zu einer
   Seite von Jira (`…/browse/ABC-1`) funktioniert ebenfalls.
   - **Jira Cloud:** Ihre E-Mail-Adresse und ein **API-Token** (*Kontoeinstellungen → Sicherheit →
     Erstellen und verwalten von API-Token*). Wählen Sie bei Bedarf ein Token ohne Schreibrechte.
   - **Jira Server / Data Center:** ein **persönliches Zugriffstoken** (*Profil → Persönliche Zugriffstoken*,
     Jira 8.14 und später) mit leerem Benutzername-Feld, oder Ihren Benutzernamen und
     Ihr Passwort.
   - Ein öffentliches Jira kann ohne Anmeldung gelesen werden.
   Das Konto benötigt nur die Berechtigung, das Projekt zu durchsuchen; der Importer ändert nie etwas in Jira.
2. **Projekt.** Suchen Sie nach einem Teil des Namens oder geben Sie den Projektschlüssel (`ABC`) ein. Für ein neues
   BuggyWuggy-Projekt werden der Jira-Schlüssel und der Name vorgeschlagen.
3. **Zuordnung.** Neben den Labels von Jira listet der Assistent die **Vorgangstypen** von Jira als `type:Bug`,
   seine **Prioritäten** als `priority/Major` und seine **Komponenten** als `component/Backend` auf. Die
   Vorschläge ordnen Vorgangstypen und Prioritäten mit demselben (oder einem gemeinsamen) Namen, `type:Epic` zu
   dem Epictyp und Komponenten zu den Komponenten des Projekts; ändern Sie, was Sie möchten.
4. **Start** funktioniert wie bei Forgejo.

Was importiert wird:

| Jira | BuggyWuggy |
|---|---|
| Zusammenfassung, Beschreibung, Gemeldet von, Zugewiesen an, Fälligkeitsdatum, erstellt, aktualisiert, aufgelöst | Die gleichen Felder. Texte werden von Jira's Wiki-Markup in Markdown konvertiert. |
| Status | Offen oder geschlossen (Statuskategorie *Erledigt*); die Lösung setzt *Behoben/*Erledigt*, *Wird nicht behoben* oder *Doppelte*. Andere Status, wie *In Bearbeitung*, werden als offen dargestellt. |
| Vorgangstyp, Priorität, Komponenten, Labels | Wie im Assistenten zugeordnet |
| Fix-Versions | Versionen des Projekts; ein Vorgang erhält seine **erste** Fix-Version. Versionen behalten ihr Veröffentlichungsdatum und ihren Veröffentlichungszustand. |
| Anmerkungen | Anmerkungen. **Anmerkungen, die auf eine Rolle oder Gruppe beschränkt sind, und interne Anmerkungen von Jira Service Management, werden nicht importiert**: sie wären für jeden sichtbar, der das Projekt durchsuchen kann. |
| Änderungsprotokoll (Zusammenfassung, Labels, Typ, Priorität, Komponenten, Zugewiesen an, Fix-Version, Fälligkeitsdatum, Status, Lösung) | Historie mit dem ursprünglichen Autor und Datum |
| Unteraufgaben, und die Vorgänge in einem Epik | Unteraufgaben, und Vorgänge im Epik (wenn `type:Epic` auf den Epictyp abgebildet wird) |
| Vorgangslinks | Links des Linktyps mit demselben Namen (*Blockiert*, *Doppelte*, *Kloner*, *Verknüpft*), andere Linktypen als *Verknüpft*. Links zu Vorgängen, die nicht importiert wurden, werden weggelassen. |
| Web-Links (remote links) | **Externe Links**; Links zu Pull- oder Merge-Anfragen werden entsprechend markiert |
| Anlagen | Anlagen; `!image.png!` und `[^file.pdf]` in Texten verweisen auf die Kopie. |
| Vorgänge mit einer Sicherheitsstufe | Vorgänge mit dem Label `restricted`. BuggyWuggy hat keine Vorgangsicherheit: beschränken Sie, wer das Projekt durchsuchen kann, wenn nötig. |
| `ABC-12` und Links zu `…/browse/ABC-12` | Der Schlüssel des importierten Vorgangs. Schlüssel von Vorgängen, die nicht importiert wurden, verweisen auf Jira, wenn sie vom gleichen Projekt stammen, und bleiben andernfalls unverändert. |
| `[~user]` Erwähnungen | `@Display Name` |

Nicht importiert: Sprints, Story-Punkte und andere benutzerdefinierte Felder, Arbeitsprotokolle und Zeiterfassung,
Stimmen, Beobachter und betroffene Versionen.

**Grenzwerte.** Jira Cloud begrenzt Anfragen pro Minute und bittet Clients, zu warten, wenn sie zu viele stellen;
der Import wartet dann so lange, wie Jira es verlangt. Jira Server und Data Center begrenzen
Anfragen nur, wenn ein Administrator dies aktiviert hat. Ein Import erstellt etwa drei Anfragen pro Vorgang
(das Änderungsprotokoll des Vorgangs, Kommentare und Web-Links), plus eine pro Anlage.

#### Redmine {#redmine}

Die Redmine-Importfunktion liest ein Redmine-Projekt (ohne Unterprojekte) über die REST-API von Redmine, mit demselben vierstufigen Assistenten.

1. **Verbindung.** Die Adresse Ihrer Redmine-Instanz, einschließlich des Pfades (z. B.
   `https://example.org/redmine`); ein Link zu einer Seite von Redmine (`…/projects/web/issues`) funktioniert ebenfalls.
   - Ihr **API-Schlüssel** (*Mein Konto → API-Zugriffsschlüssel*), wobei das Feld für den Benutzernamen leer gelassen wird.
   - Oder Ihr Benutzername und Ihr Passwort.
   - Öffentliche Projekte können ohne Anmeldung gelesen werden.
   Um sich anzumelden, muss ein Administrator von Redmine **REST-Webdienst aktivieren** (*Verwaltung → Einstellungen → API*).
   Das Konto muss nur in der Lage sein, die Vorgänge des Projekts anzuzeigen; der Importer ändert nie etwas in
   Redmine. Mit einem Administratorschlüssel sieht der Import auch Anmeldungen und E-Mail-Adressen, was
   hilft, Personen mit bestehenden Konten zu verknüpfen; ohne ihn werden Personen nur durch ihren Namen bekannt.
2. **Projekt.** Suchen Sie nach einem Teil des Namens oder geben Sie den Projektkennungstext ein (`web`). Für ein neues
   BuggyWuggy-Projekt wird ein Name vorgeschlagen, und ein Schlüssel wird daraus erstellt.
3. **Zuordnung.** Redmine hat keine Labels: der Assistent listet seine **Trackers** als `type:Bug`, seine
   **Prioritäten** als `priority/High` und seine **Kategorien** als `component/Backend` auf, mit
   Vorschlägen wie bei Jira.
4. **Start** funktioniert wie bei Forgejo.

Was importiert wird:

| Redmine | BuggyWuggy |
|---|---|
| Betreff, Beschreibung, Autor, Zugewiesen an, Fälligkeitsdatum, erstellt, aktualisiert, geschlossen | Die gleichen Felder. Textile wird in Markdown konvertiert (siehe unten). |
| Status | Offen oder geschlossen (Status, die *Issue closed* markieren); *Abgelehnt* und ähnliche setzen *Won't Fix*, ein Vorgang, der einen anderen dupliziert, wird als *Duplicate* markiert. |
| Tracker, Priorität, Kategorie | Wie im Assistenten zugeordnet |
| Zielversion | Die Version; Versionen behalten ihr Fälligkeitsdatum und *geschlossene* Versionen werden als veröffentlicht markiert. Versionen, die von anderen Projekten geteilt werden, werden mit einbezogen. |
| Notizen | Kommentare. **Private Notizen werden nicht importiert**: sie würden für jeden sichtbar werden, der das Projekt durchsuchen kann. |
| Journal (Betreff, Tracker, Priorität, Kategorie, Zugewiesen an, Zielversion, Fälligkeitsdatum, Status) | Historie mit dem ursprünglichen Autor und Datum |
| Unteraufgaben | Unteraufgaben, eine Ebene tief (tiefer als *Relates* Links) |
| Beziehungen | *Blocks* und *precedes* werden zu Abhängigkeiten; *is duplicate of* wird zu einem *Duplicate*-Link, *copied to* zu einem *Cloners*-Link, *related to* zu einem *Relates*-Link. Beziehungen zu Vorgängen, die nicht importiert wurden, werden ignoriert; Vorgänge anderer Projekte werden gefunden, wenn das Projekt zuvor importiert wurde. |
| Dateien | Anlagen; `!image.png!`, `attachment:file.pdf` und Markdown-Links zu einem Dateinamen verweisen auf die Kopie. |
| Private Vorgänge | Vorgänge mit dem Label `restricted`. BuggyWuggy hat keine privaten Vorgänge: beschränken Sie gegebenenfalls, wer das Projekt durchsuchen kann. |
| `#12` und Links zu `…/issues/12` | Der Schlüssel des importierten Vorgangs; Nummern von Vorgängen, die nicht importiert wurden, verweisen auf Redmine. |
| `[[Wiki page]]` | Ein Link zur Seite im Wiki von Redmine |

**Textformatierung.** Redmine formatiert Texte mit Textile oder Markdown, wie es der Administrator gewählt hat,
und die API gibt nicht an, welches Format verwendet wird. Der Import erkennt es aus den Beschreibungen des Projekts
(`h2.`, `"text":url` und `<pre>` bedeuten Textile; `[text](url)` und Code-Felder bedeuten Markdown).
Textile wird in Markdown konvertiert; Markdown bleibt unverändert.

Nicht importiert: benutzerdefinierte Felder, Startdatum, % Fertigstellung, geschätzte und geleistete Zeit, Beobachter, die
Historie der Beschreibung und das Wiki, Foren, Nachrichten, Dokumente und Repository des Projekts.

**Grenzwerte.** Redmine hat keine eigenen. Ein Import erzeugt eine Anfrage pro Vorgang (mit seinem
Journal), eine pro Person und eine pro Anlage, plus eine Seite mit 100 Vorgängen auf einmal.

#### Trac {#trac}

Die Trac-Importfunktion liest die Tickets eines Trac-Umgebungs durch die XML-RPC-Schnittstelle von
**TracXMLRPC plugin** (`/rpc`, und `/login/rpc` beim Anmelden), mit demselben vierstufigen Assistenten.
Trac selbst hat keine andere Schnittstelle, die die ursprünglichen Texte und die vollständige Änderungshistorie bereitstellt.

1. **Verbindung.** Die Adresse der Umgebung (z. B. `https://trac.example.org/project`); ein
   Link zu einem Ticket funktioniert ebenfalls. Geben Sie Ihren Trac **Benutzernamen und Passwort** ein, oder lassen Sie beide leer,
   um anonym zu lesen. Der Benutzer (oder *anonymous*) benötigt die Berechtigungen **XML_RPC** und
   **TICKET_VIEW** (*Admin → Berechtigungen*). Das Anmelden verwendet Basic-Authentifizierung auf `/login`; ein
   Trac, das nur Digest-Authentifizierung oder ein Login-Formular anbietet, kann derzeit nicht so gelesen werden.
2. **Projekt.** Eine Umgebung ist ein Projekt: sie wird mit dem letzten Teil ihrer Adresse
   als Name aufgelistet.
3. **Zuordnung.** Der Assistent listet Tracs **Ticket-Typen** als `type:defect`, **Prioritäten** als
   `priority/major`, **Komponenten** als `component/core` und **Schweregrade** als
   `severity/blocker`; **Schlüsselwörter** sind Labels. `defect` wird als *Bug*, `enhancement`
   als *Feature* vorgeschlagen.
4. **Beginn** funktioniert wie bei Forgejo.

Was importiert wird:

| Trac | BuggyWuggy |
|---|---|
| Zusammenfassung, Beschreibung, Gemeldet von, Eigentümer, erstellt, geändert | Die gleichen Felder. Texte werden von WikiFormatting in Markdown konvertiert. |
| Status | Offen, oder geschlossen (Status *geschlossen*); die Lösung setzt *Fixed*, *Won't Fix* (*wontfix*, *invalid*, *worksforme*) oder *Duplicate*. |
| Typ, Priorität, Komponente, Schweregrad, Schlüsselwörter | Wie in dem Assistenten abgebildet |
| Meilenstein | Die Version; Meilensteine behalten ihr Fälligkeitsdatum und abgeschlossene Meilensteine werden als veröffentlicht markiert. |
| Anmerkungen | Anmerkungen |
| Änderungsprotokoll (Zusammenfassung, Typ, Priorität, Komponente, Schweregrad, Schlüsselwörter, Eigentümer, Meilenstein, Status) | Historie mit dem ursprünglichen Autor und Datum |
| Anlagen | Anlagen; `[[Image(file.png)]]` und `attachment:file.txt` verweisen auf die Kopie. |
| `#12`, `ticket:12` und Links zu `…/ticket/12` | Der Schlüssel des importierten Tickets |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Links zur Seite in Trac |
| *blocked by* (MasterTickets plugin) | Abhängigkeiten |
| *parents* (Subtickets plugin) | Unteraufgaben, eine Ebene tief |
| *sensitive* (SensitiveTickets plugin) | Vorgänge mit dem Label `restricted` |

Menschen werden in Trac nur durch Benutzernamen bekannt (oder durch Namen und E-Mail-Adresse, für Tickets von Personen,
die nicht angemeldet waren); der Import kann ihre Namen oder E-Mail-Adressen nicht lesen. Ordnen Sie sie bei Bedarf
im Assistenten bestehenden Konten zu.

Nicht importiert: CC, Version, andere benutzerdefinierte Felder, Zeiterfassung, Bearbeitungen von Anmerkungen, die
Historie der Beschreibung, und der Wiki- und Repository-Viewer.

**Grenzwerte.** Trac hat keine. Ein Import erzeugt drei Anfragen pro Ticket (das Ticket, seine
Anlagen und sein Änderungsprotokoll), plus eine pro Anlage.

#### Bugzilla {#bugzilla}

Die Bugzilla-Importfunktion liest die Fehlermeldungen eines Bugzilla-**Produkts** über die REST-API von Bugzilla
(Bugzilla 5.0 und neuer), mit demselben vierstufigen Assistenten.

1. **Verbindung.** Die Adresse Ihrer Bugzilla, einschließlich des Pfades (z. B.
   `https://bugzilla.example.org`); ein Link zu einem Fehler (`…/show_bug.cgi?id=12`) funktioniert ebenfalls. Die API befindet sich unter `/rest` oder, wenn der Webserver diesen Pfad nicht umschreibt, unter `/rest.cgi`.
   - Ihr **API-Schlüssel** (*Einstellungen → API-Schlüssel*), wobei das Feld für die Anmeldung leer gelassen wird.
   - Oder Ihre Anmeldung und Ihr Passwort.
   - Öffentliche Produkte können ohne Anmeldung gelesen werden.
   Bugzilla nimmt diese Daten in den eigenen Header auf (`X-BUGZILLA-API-KEY`, oder `X-BUGZILLA-LOGIN` und
   `X-BUGZILLA-PASSWORD`), die BuggyWuggy nur an Bugzilla selbst sendet. Das Konto muss nur die Fehlermeldungen des Produkts sehen; der Importer ändert nie etwas in Bugzilla.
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
| Status, Lösung | Geöffnet oder geschlossen (die Status, die Bugzilla als geöffnet oder nicht markiert); *WONTFIX*, *INVALID*, *WORKSFORME* und ähnliche setzen *Won't Fix*, ein Duplikat *Duplicate*. Der Zeitpunkt, zu dem es geschlossen wurde, stammt aus der Aktivität. |
| Typ, Priorität, Schweregrad, Komponente, Schlüsselwörter | Wie im Assistenten zugeordnet |
| Ziel Meilenstein | Die Version; inaktive Meilensteine sind veröffentlicht |
| Andere Kommentare | Kommentare. **Private Kommentare werden nicht importiert**: sie wären für alle sichtbar, die das Projekt durchsuchen können. |
| Aktivität (Zusammenfassung, Typ, Priorität, Schweregrad, Komponente, Schlüsselwörter, Zugewiesen an, Ziel Meilenstein, Fälligkeitsdatum, Status) | Historie mit dem ursprünglichen Autor und Datum |
| Abhängig von / blockiert | Abhängigkeiten. Fehlermeldungen anderer Produkte werden gefunden, wenn das Produkt bereits importiert wurde. |
| Duplikat von | Ein *Duplicate*-Link |
| Siehe auch (Fehlermeldungen der gleichen Bugzilla) | Ein *Relates*-Link |
| Anlagen | Anlagen, außer veraltete und private; "Anlage 12" in einem Text verweist auf die Kopie |
| Fehlermeldungen in Gruppen | Vorgänge mit dem Label `restricted`. BuggyWuggy hat keine privaten Vorgänge: beschränken Sie, wer das Projekt durchsuchen kann, wenn nötig. |
| `bug 12` und Links zu `…/show_bug.cgi?id=12` | Der Schlüssel des importierten Vorgangs |

**Text.** Bugzilla-Kommentare sind einfacher Text (Bugzilla 5.2 kann auch Markdown verwenden, das beibehalten wird).
Der Import entflieht dem, was Markdown als Formatierung interpretieren würde, also bleiben `*`, `_`, `#` und `<b>` so, wie sie eingegeben wurden; zitierte Zeilen (`> …`) bleiben als Zitate, und eingerückte Zeilen (Stacktraces) werden als Code angezeigt.

**Personen.** Bugzilla kennt Personen über die Anmeldung, meistens ihre E-Mail-Adresse. Der Teil vor dem @
wird zur Anmeldung eines Platzhalterkontos, die Adresse zur E-Mail-Adresse, also passt der Assistent Personen an vorhandene Konten über die E-Mail-Adresse an.

Nicht importiert: CC, URL, Whiteboard, Version, Plattform, Betriebssystem, Flags, Stimmen, Zeiterfassung, benutzerdefinierte Felder und Kommentar-Labels.

**Grenzwerte.** Bugzilla hat keine eigenen. Ein Import erstellt drei Anfragen pro Fehler (seine Kommentare, Aktivität und Anlagen), eine pro Person und eine pro Anlage, plus eine Seite mit 100 Fehlern auf einmal.

#### Fortschritt, Statuszeile und Log {#progress-status-line-and-log}

Während eine Einfuhr läuft, **zeigt jede Verwaltungsseite eine Statuszeile**, die den Fortschritt und
was sie tut, z. B. *Vorgang 12 von 140: #456*, oder *Warte auf die Geschwindigkeitsbegrenzung von api.github.com
bis 14:05*. Die eigene Seite der Einfuhr hat die Zähler, einen **Einfuhr abbrechen**-Button und das Log.

Das Log kann als Textdatei mit **Download Log** auf der Seite der Einfuhr
(`GET /api/v1/admin/import/jobs/{id}/log.txt`) heruntergeladen werden. Jeder Logeintrag wird auch in
den Anwendungslog geschrieben, unter dem Logger `org.buggywuggy.import`, also mit systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Niemand erhält E-Mails über importierte Vorgänge. Die Daten sind die ursprünglichen; der Verlaufseintrag
*Von importiert* hat das Datum und den Autor der Einfuhr.

**Erneut ausführen.** **Erneut ausführen** auf der Seite einer Einfuhr wiederholt sie mit den gleichen Einstellungen. Vorgänge,
die bereits importiert wurden, werden nicht erneut importiert (auch nicht, wenn sie sich in der Quelle geändert haben); nur
ihre neuen Anmerkungen werden hinzugefügt, und neue Vorgänge werden importiert. Wenn einige Vorgänge fehlgeschlagen sind, endet die Einfuhr mit *Fehlgeschlagen* und einer Warnung pro Vorgang; sie erneut auszuführen importiert nur diese. Vorgänge eines gelöschten Projekts zählen als nicht importiert.

**Der Zugriffstoken wird nie gespeichert**: nicht in der Datenbank und nicht im Log. BuggyWuggy behält ihn 24 Stunden lang im Speicher, damit **Erneut ausführen** funktioniert, ohne ihn erneut einzugeben; nach einem Neustart wird er erneut gefordert.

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

BuggyWuggy ist freie Software, aber die Entwicklung und der Support benötigen Zeit. Organisationen können
es mit einer optionalen jährlichen Unterstützung fördern: eine Spende, die jährlich abgerechnet wird und mit einem
*Spendencode* verknüpft ist, der für dieses Jahr gültig ist. Unterhalb des Anmeldeformulars zeigt **Support BuggyWuggys weiteren Entwicklung** an, ob diese Installation das Projekt unterstützt:

- *Noch nicht unterstützend — Werden Sie Unterstützer von BuggyWuggy!* wenn noch nie ein Spendcode eingegeben wurde;
- *Aktiver Unterstützer — Vielen Dank, dass Sie BuggyWuggy unterstützen!* während der Spendcode gültig ist;
- *Unterstützung abgelaufen — Erneuern Sie Ihre jährliche Unterstützung, um BuggyWuggys Entwicklung weiter zu fördern.* wenn alle Spencodes abgelaufen sind.

*Hier klicken für weitere Informationen* erklärt, warum Spenden wichtig sind: freie Software geht um Freiheit, nicht um Preis; echte Menschen arbeiten an BuggyWuggy; und Spenden halten das Projekt am Laufen und finanzieren neue Funktionen. Der Link *Angebot anfordern* führt, nachdem man sich als Administrator angemeldet hat, zu **Verwaltung → Spende** (die Verwaltungsseiten zeigen denselben Antrag an, solange kein gültiger Spendcode vorhanden ist):

- **Angebot anfordern**: wählen Sie das Land (tippen Sie zum Suchen) und die Anzahl der Nutzer (standardmäßig die Anzahl der aktiven Konten). Der vorgeschlagene Beitrag beträgt 7 € pro Nutzer pro Monat in den Niederlanden, und anderswo proportional zum Preis eines Big Macs dort (der Big Mac Index von The Economist, der mit BuggyWuggy geliefert wird, letzte Umfrage): 7 € × Big Mac im Land / Big Mac in den Niederlanden, in der lokalen Währung. Die Seite zeigt den jährlichen Gesamtbetrag in der lokalen Währung an. Geben Sie den Firmennamen, den Kontaktnamen, die E-Mail-Adresse und die Telefonnummer ein (es beginnt mit der Vorwahl des gewählten Landes) und wählen Sie **E-Mail-Anfrage senden**.
  BuggyWuggy sendet die Anfrage mit einem eindeutigen *Challenge* an sales@buggywuggy.org über seinen eigenen E-Mail-Server. Wenn die E-Mail noch nicht konfiguriert ist, wartet die Anfrage bis dahin, und die Seite bietet den Text an, um sie selbst zu senden.
- **Spendencode eingeben**: der Code, den Sie mit der Rechnung erhalten, beantwortet das Challenge Ihrer Anfrage. Sobald er eingegeben wurde, zeigt die Anmeldeseite diese Installation als aktiven Unterstützer, bis der Code abläuft, normalerweise nach einem Jahr. Ein Monat vorher sendet BuggyWuggy sales@buggywuggy.org einmal eine E-Mail, um eine Verlängerung zu besprechen. BuggyWuggy speichert den Code: er beweist in Feedback-E-Mails, dass sie von einer unterstützenden Installation kommen. Ein Code, der vor der Einführung des Feedback-Formulars von BuggyWuggy eingegeben wurde, wurde nicht gespeichert; **geben Sie denselben Code erneut ein**, um **Hilfe → Feedback senden** zu aktivieren.

Solange der Spendcode gültig ist, kann jeder Nutzer mit **Hilfe → Feedback senden** Feedback an feedback@buggywuggy.org senden (siehe den Benutzerleitfaden). Die E-Mail wird über den eigenen E-Mail-Server von BuggyWuggy gesendet, mit Reply-To auf die E-Mail-Adresse des Nutzers gesetzt. Sie enthält den Namen des Nutzers, den Nutzernamen und die E-Mail-Adresse, den Namen des Unternehmens der Spende, die Adresse und die Version dieser Installation, sowie das Challenge und den Spendcode, im Text und in den Header `X-BuggyWuggy-Donor-Challenge`
und `X-BuggyWuggy-Donor-Code`. Header `X-BuggyWuggy-Feedback` ist `compliment`, `bug` oder
`feature`. Das gemeinsame Konto einer Demo-Installation kann keine Feedback-E-Mails senden.

Die Anfrage-E-Mail enthält die von Ihnen eingegebenen Details, den Preis und die Adresse dieser
Installation (`buggywuggy.base-url`).

Die Erklärung auf der Anmeldeseite enthält den xkcd Comic 2347 "Dependency" von Randall Munroe,
lizenziert unter CC BY-NC 2.5 und mit dieser Zuordnung gezeigt. Es ist nicht Teil von BuggyWuggy:
nach dem ersten Start lädt BuggyWuggy ihn einmal von imgs.xkcd.com in
`<data directory>/cache/xkcd/` herunter und liefert ihn selbst, sodass Besucher niemals xkcd.com kontaktieren. Wenn
der Download fehlschlägt (kein Internetzugang), versucht er es täglich erneut und die Anmeldeseite zeigt nur die Zuordnung an. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` deaktiviert den Download.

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

BuggyWuggy speichert seine Daten an zwei Orten, und ein vollständiger Backup enthält beide:

- die **PostgreSQL-Datenbank**: alles außer dem Inhalt der angehängten Dateien;
- das **Datenverzeichnis** (`BUGGYWUGGY_DATA_DIR`): die angehängten Dateien und die
  [Schlüssel für Geheimnisse](#keys-for-secrets) in `secrets/` (es sei denn, Sie geben sie als Variablen an). Das
  `cache`-Verzeichnis muss nicht gesichert werden: BuggyWuggy lädt seinen Inhalt erneut herunter, wenn er
  fehlt.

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
geändert, sodass eine einfache Kopie während der Laufzeit von BuggyWuggy sicher ist. Backen Sie **zuerst** die Datenbank und die
Dateien direkt danach auf; anschließend hat jede Anlage in der Datenbank-Sicherung ihre Datei:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Stellen Sie die Dateien vor dem Start von BuggyWuggy in das Datenverzeichnis wieder her, und zwar vom
Benutzer `buggywuggy` besitzt. Dateien, die in der Kopie vorhanden sind, aber nicht mehr in der Datenbank enthalten sind, verursachen keinen Schaden.

Testen Sie Ihre Wiederherstellungsvorgehensweise regelmäßig.

### Aus der Web-Oberfläche {#from-the-web-interface}

**Verwaltung → Backup** erstellt und stellt ein vollständiges Backup ohne Shell-Zugriff her: um BuggyWuggy auf einen anderen Server zu verschieben, um eine Testkopie der Produktion zu erstellen oder um nach einem Fehler zurückzugehen. Für geplante Backups verwenden Sie weiterhin `pg_dump` und eine Kopie des Datenverzeichnisses wie oben beschrieben.

**Backup-Daten** lädt `buggywuggy-<host>-<date>.zip` herunter, während BuggyWuggy weiterläuft. Es enthält:

- `database/<table>.copy`: jede Tabelle, in einem konsistenten Snapshot gelesen, im Format von PostgreSQLs `COPY`;
  BuggyWuggy benötigt keinen `pg_dump` dafür. Login-Sitzungen werden ausgeschlossen.
- `attachments/`: jede angehängte Datei dieses Snapshots.
- `manifest.json`, zuletzt geschrieben: die Version von BuggyWuggy und der Datenbank, ob es sich um eine
  Demo-Installation handelt, wer das Backup erstellt hat und wann, ein SHA-256-Prüfsumme jeder anderen Datei und eine
  SHA-256-Hash von jedem [Schlüssel für Geheimnisse](#keys-for-secrets) (nicht die Schlüssel selbst). Ein heruntergeladenes
  Backup, das abgebrochen wurde, hat keinen Manifest und kann nicht wiederhergestellt werden.

Unterhalb des Buttons listet *Schlüssel für Geheimnisse* die drei Schlüssel (Zweifaktor-Login, Webhooks, KI-Server) und den Ursprung jedes Schlüssels auf: *Umgebungsvariable*, *Datei (…_FILE)* oder *Geheimnisordner*,
mit der Variablen oder Datei. Die Schlüssel selbst werden nie angezeigt und sind nicht im Backup enthalten: bewahren Sie sie separat sicher auf.

Das ZIP-Datei enthält jede Passwort-Hash, E-Mail-Adresse und beschränkten Vorgang: bewahren Sie es so sicher wie den Server auf.

**Daten wiederherstellen** fragt nach solch einem ZIP-Datei und prüft alles davon, bevor etwas geändert wird: das Format,
jede Prüfsumme, dass das Backup nicht von einer neueren BuggyWuggy-Version stammt (ein Backup einer älteren Version wird durch die normalen Migrationen aktualisiert), dass ein Demo-Backup in eine Demo-Installation geht und ein normales Backup in eine normale Installation, und dass genügend Festplattenspeicher vorhanden ist. Die Seite sagt dann, was das Backup enthält und was mit dem Zweifaktor-Login und Webhooks geschieht:

- **Die gleichen Schlüssel** (immer, wenn Sie auf dem Server, der das Backup erstellt hat, wiederherstellen): alle
  behalten ihr Zweifaktor-Login, Webhooks behalten ihre Geheimnisse, und der KI-Server behält seinen API-Schlüssel. Alle sind so wie sie zum Zeitpunkt des Backups waren.
- **Andere Schlüssel** (ein anderer Server): Zweifaktor-Login wird zurückgesetzt (Benutzer richten es erneut beim nächsten Login ein), Webhooks werden ohne Geheimnis ausgeschaltet, und der API-Schlüssel des KI-Servers wird
  entfernt (geben Sie ihn erneut unter **Verwaltung → KI-Server** ein; Backups von BuggyWuggy 3.2.3 und
  älterer Versionen speichern diesen Schlüssel nicht, und dann bleibt der API-Schlüssel bestehen). Um dies zu vermeiden, geben Sie dem neuen
  Server die Schlüssel des alten Servers vor der Wiederherstellung, mit BuggyWuggy gestoppt: kopieren Sie den `secrets`
  Ordner, oder verwenden Sie `secrets export` (siehe [Schlüssel für Geheimnisse](#keys-for-secrets)).

Nach einer Wiederherstellung prüft BuggyWuggy weiterhin seine eigenen Schlüssel beim Start, nicht die des Backups.

Um zu bestätigen, geben Sie `RESTORE` und Ihr Passwort ein (und den Code Ihres zweiten Faktors, wenn Sie einen haben; Administratoren, die sich mit Single Sign-on anmelden, müssen sich innerhalb der letzten 15 Minuten angemeldet haben). Während der Wiederherstellung zeigt jede Seite ihren Fortschritt an und die API antwortet mit 503; Hintergrundaufgaben pausieren. BuggyWuggy lädt das Backup zunächst in einen separaten Schema `bw_restore`, aktualisiert es dort,
entpackt die Anlagen neben den aktuellen, und ersetzt dann alle Daten in einer Transaktion. Wenn etwas fehlschlägt, bleibt die Daten wie sie war. E-Mails, Benachrichtigungen und Webhook-Aufrufe, die noch in der Wiederherstellung warteten, werden nicht gesendet. Danach werden alle Benutzer abgemeldet und melden sich mit den Konten des Backups an.

Voraussetzungen:

- der Datenbankbenutzer darf in der Datenbank ein Schema erstellen (er ist der Eigentümer, wie in
  [Datenbank vorbereiten](#preparing-the-database)); die Prüfung sagt dies, wenn es nicht möglich ist;
- freier Festplattenspeicher im Datenverzeichnis für das hochgeladene ZIP und die Anlagen, die neben den aktuellen entpackt werden;
- ein Reverse-Proxy, der die ZIP-Datei hochladen lässt: die Vorlagen in
  [docs/reverse-proxy](../../reverse-proxy/) erlauben jede Größe und eine Stunde für `/api/v1/admin/restore`
  nur. Aktualisieren Sie Ihre eigene Proxy-Konfiguration auf die gleiche Weise.

Nur Administratoren (*BuggyWuggy verwalten*) können ein Backup erstellen oder wiederherstellen. Die letzte Wiederherstellung wird auf der Seite angezeigt und in den Server-Logbuch geschrieben.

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
| `/actuator/health` | Gibt `{"status":"UP"}` zurück, wenn die Anwendung und ihre Datenbank gesund sind. Nutzen Sie sie für Lastverteilung und Überwachung. |
| `/actuator/info` | Grundlegende Anwendungsinformationen. |
| `/api/docs` | Interaktive API-Dokumentation. |
| `/api/openapi` | Die OpenAPI-Beschreibung der REST-API, zur Erstellung von API-Clients. |

Die Anwendung protokolliert in die Standardausgabe. Mit systemd können Sie sie mit `journalctl -u buggywuggy` ansehen.

## Problembehandlung {#troubleshooting}

**Die Anwendung startet nicht: „Verbindung abgelehnt“ oder „Passwort-Authentifizierung fehlgeschlagen“.**  
Prüfen Sie `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` und `BUGGYWUGGY_DB_PASSWORD`, und prüfen Sie, ob  
PostgreSQL Verbindungen von diesem Host akzeptiert (`pg_hba.conf`).

**„Berechtigung verweigert, um die Erweiterung pg_trgm zu erstellen“.**  
Aktivieren Sie die Erweiterung einmal als Superbenutzer (siehe [Datenbank vorbereiten](#preparing-the-database))  
und starten Sie erneut.

**„BuggyWuggy startete nicht: ein Schlüssel für Geheimnisse in der Datenbank fehlt oder ist falsch“.**  
Ein Schlüssel, der Geheimnisse in der Datenbank verschlüsselt, ist verloren gegangen, oder ein anderer Schlüssel wurde verwendet (z. B.  
nach dem Umzug auf neue Hardware oder Kubernetes oder nach dem Verlust des Datenverzeichnisses). Geben Sie den ursprünglichen Schlüssel  
zurück; die Nachricht nennt die Variable und die Datei, nach der gesucht wurde. Lassen Sie BuggyWuggy keinen neuen Schlüssel erstellen: siehe [Schlüssel für Geheimnisse](#keys-for-secrets), auch für das zu tun, wenn der Schlüssel tatsächlich  
verloren gegangen ist.

**„Es gibt keinen Schlüssel … BUGGYWUGGY_SECRETS_GENERATE ist falsch“.**  
Eine neue Installation ohne Schlüssel: generieren Sie sie mit `java -jar buggywuggy.jar secrets generate`  
und geben Sie sie wie in [Schlüssel für Geheimnisse](#keys-for-secrets) beschrieben an.

**Keine E-Mails eintreffen.**  
Öffnen Sie **Verwaltung → E-Mail**. Wenn es heißt, dass das Versenden von E-Mails nicht konfiguriert ist, setzen Sie  
`buggywuggy.mail.host` und starten Sie erneut. Andernfalls verwenden Sie **Testmail versenden**: eine Fehlermeldung vom  
E-Mail-Server wird sofort angezeigt. E-Mails, die wiederholt fehlschlugen, werden mit ihrer Fehlermeldung aufgelistet und können erneut gesendet werden. Prüfen Sie auch, dass die Benutzer eine E-Mail-Adresse haben, die Benachrichtigungen nicht in ihrem Profil deaktiviert haben und beachten Sie, dass E-Mails zusammengefasst und nach einer Minute Ruhe gesendet werden.

**Der Log sagt „ein Template konnte nicht geschrieben werden“.**  
BuggyWuggy fand keine Konfigurationsdatei und kann keine erstellen, an der Stelle, die in der Nachricht genannt wird.  
Das ist harmlos: es startet mit den eingebauten Standardwerten und den Umgebungsvariablen. Erstellen Sie die Datei selbst mit `java -jar buggywuggy.jar config-template`, siehe  
[Konfigurationsdatei](#configuration-file).

**Meine Änderungen in der Konfigurationsdatei haben keine Wirkung.**  
Prüfen Sie auf **Verwaltung → E-Mail**, welche Konfigurationsdatei verwendet wird, dass Sie den `#`  
vor der Einstellung *und* vor den Schlüsseln darüber entfernt haben, dass die Einrückung unverändert blieb,  
und dass Sie BuggyWuggy neu gestartet haben. Prüfen Sie auch, ob die Einstellung nicht auch als Umgebungsvariable gesetzt ist (für systemd in `/etc/buggywuggy/buggywuggy.env`).

**Ein Import schlägt mit „Der Server lehnte den Zugriffstoken ab“ oder „darf nicht lesen“ fehl.**  
Der Token ist falsch, abgelaufen oder hat keinen Leserecht auf Repositorys oder Vorgängen. Erstellen Sie einen neuen in  
Forgejo unter *Einstellungen → Anwendungen*, auf GitHub unter *Einstellungen → Entwickler-Einstellungen*, oder in  
GitLab unter *Einstellungen → Zugriffstoken* (Bereich `read_api`). Für Jira Cloud geben Sie die  
E-Mail-Adresse des Kontos ein, das den API-Token besitzt; für einen persönlichen Jira-Zugriffstoken lassen Sie den Benutzernamen leer. Redmine ignoriert API-Schlüssel, und Benutzernamen und Passwörter, bis ein Administrator *REST-Webdienst aktivieren* einschaltet (*Verwaltung → Einstellungen → API*). Trac antwortet „Keine XML-RPC-Schnittstelle“, wenn das TracXMLRPC-Plugin fehlt oder ausgeschaltet ist, und „darf nicht lesen“, wenn der  
Benutzer keine XML_RPC-Berechtigung hat. Für ein  
privates Repository muss der  
Token-Benutzer das Repository sehen können; für eine GitHub-Organisation, die dies erfordert, muss der Token auch von der Organisation genehmigt werden (oder mit SSO autorisiert werden).

**Ein Import scheint stehen geblieben zu sein.**  
Schauen Sie sich die Statuszeile an: sie wartet wahrscheinlich auf die Rate-Limitierung der Quelle und sagt bis wann. Imports von GitHub warten maximal eine Stunde auf einmal. Der Log auf der Importseite oder  
`journalctl -u buggywuggy` zeigt an, was zuletzt geschehen ist.

**Anhänge eines GitHub-Imports wurden nicht kopiert.**  
GitHub gibt nur die Dateien privater Repositorys an einen angemeldeten Browser weiter. Die Texte behalten die Links zu den Originalen bei; der Log listet jede Datei auf, die nicht kopiert wurde.

**Ein Import ist „unterbrochen“.**  
BuggyWuggy wurde während des Imports gestoppt. Verwenden Sie **Erneut ausführen**: was bereits importiert wurde, wird übersprungen.

**Ich habe den Setup-Token verloren.**  
Starten Sie BuggyWuggy neu. Solange kein Administrator erstellt wurde, wird bei jedem Start ein neuer Token in den  
Log geschrieben. Alternativ setzen Sie `BUGGYWUGGY_SETUP_TOKEN`.

**Das Anmelden funktioniert, aber jede Änderung schlägt mit „403 Forbidden“ fehl.**  
Der Browser muss den `XSRF-TOKEN` Cookie als Header zurücksenden. Dies schlägt fehl, wenn ein Proxy Cookies oder Header entfernt, oder wenn BuggyWuggy über verschiedene Hostnamen erreicht wird. Stellen Sie sicher, dass Benutzer immer eine URL verwenden, und dass der Proxy Cookies unverändert weiterleitet.

**Benutzer werden sofort hinter HTTPS abgemeldet, oder können sich nicht über plain HTTP anmelden.**  
`BUGGYWUGGY_SECURE_COOKIES=true` funktioniert nur über HTTPS. Verwenden Sie `false` für Testinstallationen über plain-HTTP.  

**„Zu viele fehlgeschlagene Anmeldeversuche“.**  
Warten Sie 15 Minuten, oder lassen Sie einen Administrator das Passwort zurücksetzen.
