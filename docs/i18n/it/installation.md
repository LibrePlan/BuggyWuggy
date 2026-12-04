<!-- source: installation.md d702e7814cd5b20346e5a5b3d25e477034523790 machine -->
# Guida all'installazione di BuggyWuggy {#buggywuggy-installation-guide}

Questa guida spiega come installare, configurare, eseguire, creare un backup e aggiornare un server BuggyWuggy.

> **Stato:** BuggyWuggy è in fase iniziale di sviluppo. È adatto per l'uso sperimentale e per piccoli
> utilizzi interni. Le versioni rilasciate si trovano sulla
> [pagina dei rilasci su GitHub](https://github.com/LibrePlan/BuggyWuggy/releases); puoi anche
> compilarlo dal codice sorgente. L'amministrazione è parzialmente eseguita tramite l'API REST (vedi
> [Amministrazione](#administration)).

## Indice {#contents}

1. [Panoramica](#overview)
2. [Requisiti](#requirements)
3. [Preparazione del database](#preparing-the-database)
4. [Ottenere BuggyWuggy](#getting-buggywuggy)
   - [Scaricare una versione](#downloading-a-release)
   - [Costruire da origine](#building-from-source)
5. [Configurazione](#configuration)
   - [E-mail](#e-mail)
   - [Segnalazioni da e-mail](#issues-from-e-mail)
   - [Autenticazione a due fattori](#two-factor-login)
   - [Chiavi per segreti](#keys-for-secrets)
   - [Segnale singolo](#single-sign-on)
6. [Esecuzione di BuggyWuggy](#running-buggywuggy)
7. [Configurazione iniziale](#first-time-setup)
8. [Esecuzione come servizio (systemd)](#running-as-a-service-systemd)
9. [HTTPS con un proxy inverso](#https-with-a-reverse-proxy)
10. [Esecuzione su Kubernetes](#running-on-kubernetes)
11. [Amministrazione](#administration)
    - [Lingue](#languages)
    - [Importare da altri tracker](#importing-from-other-trackers)
    - [Progetti di esempio](#example-projects)
    - [Donazione](#donation)
12. [Backup e ripristino](#backup-and-restore)
13. [Aggiornamento](#upgrading)
    - [Distribuzione automatica su un server di test](#automatic-deployment-to-a-test-server)
14. [Monitoraggio](#monitoring)
15. [Risoluzione dei problemi](#troubleshooting)

## Panoramica {#overview}

BuggyWuggy è un'unica applicazione Java (un solo file `.jar`) che contiene sia il server che
l'interfaccia web. Memorizza i propri dati in PostgreSQL e i file allegati alle segnalazioni in una directory dati sul disco. Non necessita di altri servizi: nessun motore di ricerca, nessuna coda di messaggi e nessun cache.

```
 Browser ──HTTPS──> reverse proxy (nginx, Apache, Caddy …) ──HTTP──> BuggyWuggy (:8080) ──> PostgreSQL
```

- Lo schema del database viene creato e aggiornato automaticamente quando l'applicazione viene avviata.
- La ricerca utilizza la ricerca full-text integrata di PostgreSQL. Non esiste un indice separato che necessiti
  di essere ricostruito.
- Le sessioni di login vengono memorizzate in PostgreSQL. Un riavvio non disconnette gli utenti, e diverse
  istanze possono condividere un unico database.

## Requisiti {#requirements}

| Componente | Versione | Note |
|---|---|---|
| Java | 25 | È necessario solo un runtime Java per *eseguire* BuggyWuggy; per la compilazione è necessario anche il JDK. |
| PostgreSQL | 16 o versione successiva | L'estensione `pg_trgm` deve essere disponibile (fa parte dei pacchetti standard di PostgreSQL). |
| Sistema operativo | Qualsiasi che esegua Java 25 | Queste istruzioni utilizzano Linux. |
| Memoria | 1 GB RAM per l'applicazione | Di più per le installazioni di grandi dimensioni. |

Per **compilare** da fonte hai anche bisogno di Git e di accesso a Internet. Maven e Node.js non devono essere installati: il wrapper Maven incluso (`./mvnw`) scarica Maven, e la compilazione scarica la sua copia di Node.js per l'interfaccia web.

## Preparazione del database {#preparing-the-database}

Crea un utente del database e un database di proprietà di quell'utente. Scegli tu stesso la password:

```sh
sudo -u postgres psql -c "create role buggywuggy login password 'choose-a-strong-password'"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
```

BuggyWuggy crea tutte le tabelle da solo al primo avvio. Abilita anche l'estensione `pg_trgm`.
Se l'utente del database non è autorizzato a creare estensioni, abilitala una volta come superutente:

```sh
sudo -u postgres psql -d buggywuggy -c "create extension if not exists pg_trgm"
```

### Prova con Docker {#trying-it-out-with-docker}

Per un rapido test puoi avviare PostgreSQL con Docker. Il repository contiene un
`compose.yaml` che avvia PostgreSQL 16 con utente, password e database tutti impostati a
`buggywuggy`:

```sh
docker compose up -d
```

Non utilizzare queste credenziali predefinite in produzione.

## Ottenere BuggyWuggy {#getting-buggywuggy}

BuggyWuggy è un unico file, `buggywuggy.jar`. Scaricalo da un rilascio, o compila tu stesso.

### Scaricamento di una versione {#downloading-a-release}

Ogni versione viene pubblicata sulla
[pagina delle versioni su GitHub](https://github.com/LibrePlan/BuggyWuggy/releases). Una versione contiene:

| File | Contenuti |
|---|---|
| `buggywuggy-<version>.jar` | BuggyWuggy stessa: server e interfaccia web. |
| `buggywuggy-<version>.jar.sha256` | Il checksum SHA-256 del jar. |
| `buggywuggy-<version>-server.cdx.json`, `buggywuggy-<version>-web.cdx.json` | Gli SBOM (CycloneDX): le librerie nel server e nell'interfaccia web. |

Scarica il jar e il checksum, verifica il jar e installalo con il nome usuale:

```sh
sha256sum -c buggywuggy-<version>.jar.sha256
sudo install -D -m 644 buggywuggy-<version>.jar /opt/buggywuggy/buggywuggy.jar
```

Ogni versione viene costruita e testata dal suo tag di versione (`v<version>`) nel repository, quindi il
codice sorgente è quel tag.

### Compilazione da origine {#building-from-source}

```sh
git clone <repository-url> buggywuggy
cd buggywuggy
./mvnw package -DskipTests
```

Il risultato è un unico file: `server/target/buggywuggy.jar`. Copialo sul server, ad
esempio in `/opt/buggywuggy/buggywuggy.jar`.

Eseguire i test (`./mvnw package` senza `-DskipTests`) richiede anche Docker, poiché i test
avviano il loro contenitore PostgreSQL. Vedere il README per eseguire i test senza Docker.

## Configurazione {#configuration}

BuggyWuggy è configurata con le variabili ambiente o un [file di configurazione](#configuration-file):

| Variabile | Default | Descrizione |
|---|---|---|
| `BUGGYWUGGY_DB_URL` | `jdbc:postgresql://localhost:5432/buggywuggy` | URL JDBC del database. |
| `BUGGYWUGGY_DB_USER` | `buggywuggy` | Utente del database. |
| `BUGGYWUGGY_DB_PASSWORD` | `buggywuggy` | Password del database. **Impostala sempre in produzione.** |
| `BUGGYWUGGY_PORT` | `8080` | Porta HTTP su cui l'applicazione ascolta. |
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | Quanto tempo rimane valida una sessione di login inattiva, ad esempio `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Imposta su `true` quando gli utenti raggiungono BuggyWuggy tramite HTTPS (consigliato). La cookie di sessione viene inviata solo tramite HTTPS. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(random, scritto nei log)* | Token fisso per la prima configurazione. Utile per installazioni automatizzate. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relativo alla directory di lavoro) | Directory per i file allegati e, se non specificato diversamente, le [chiavi per i segreti](#keys-for-secrets). Viene creata se necessario e deve essere scrivibile da BuggyWuggy. Usa un percorso assoluto in produzione, ad esempio `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | File più grande che può essere allegato, ad esempio `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Dimensione totale massima dei file in un'unica upload. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Dove gli utenti ottengono il codice sorgente, mostrato sotto Aiuto → Informazioni. L'AGPL richiede di offrire il codice della versione che si esegue: puntalo al tuo repository se hai modificato BuggyWuggy. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Con l'autenticazione unica: chi può accedere con una password (`all`, `system-admins`, `none`); vedi [Autenticazione unica](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: ogni utente si autentica con un codice da un'applicazione autenticatore oltre alla password; vedi [Autenticazione a due fattori](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | Il nome che le app autenticatore mostrano con il codice, ad esempio `BuggyWuggy ACME` quando gli utenti hanno diverse installazioni. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY` | *(i file in `<data directory>/secrets/`)* | Le chiavi per i segreti nel database, in Base64; vedi [Chiavi per i segreti](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Crea una chiave mancante per i segreti quando non si perde nulla (nuova installazione). Imposta su `false` dove il disco non è conservato, ad esempio su [Kubernetes](#running-on-kubernetes); BuggyWuggy non avvia senza le chiavi. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Scrivi un [modello del file di configurazione](#configuration-file) alla prima avvio quando non esiste. Imposta su `false` nei contenitori. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Scarica il fumetto xkcd del testo della donazione sulla pagina di login una volta da imgs.xkcd.com (vedi [Donazione](#donation)). `false`: BuggyWuggy non contatta mai xkcd.com, e la pagina di login mostra solo l'attribuzione del fumetto. |

**Valori da file (`_FILE`).** Ogni variabile `BUGGYWUGGY_…` può essere anche fornita con lo stesso nome con `_FILE`: il percorso di un file che contiene il valore, ad esempio un segreto montato Kubernetes o Docker. Ad esempio `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Una riga di interruzione alla fine del file viene ignorata. Questo mantiene le password fuori dall'ambiente del processo e fuori da `docker inspect`. Quando entrambi `BUGGYWUGGY_X` e `BUGGYWUGGY_X_FILE` sono impostati, `BUGGYWUGGY_X` è usato e il log avvisa; un `_FILE` che non può essere letto blocca BuggyWuggy all'avvio. (Funziona anche la propria `spring.config.import=configtree:/run/secrets/` di Spring Boot.)

Poiché BuggyWuggy è un'applicazione Spring Boot, qualsiasi impostazione standard di Spring Boot può essere fornita anche come variabile ambiente. Una utile dietro un proxy inverso:

| Variabile | Valore consigliato | Descrizione |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Fidati delle intestazioni `X-Forwarded-*` del tuo proxy inverso, in modo che l'applicazione sappia lo schema originale (HTTPS) e l'host. Imposta questo solo quando BuggyWuggy può essere raggiunta **solo** tramite il proxy. |

La protezione del login è integrata: dopo 5 tentativi di login falliti per lo stesso nome utente da un indirizzo, ulteriori tentativi vengono rifiutati per 15 minuti, così come tutti i login da un indirizzo con 50 tentativi falliti per qualsiasi nome utente (impostazioni `buggywuggy.security.login-throttle.*`).
Dietro un proxy inverso dipende dal proxy che passa l'indirizzo reale del client; vedi
[HTTPS con un proxy inverso](#https-with-a-reverse-proxy).

### File di configurazione {#configuration-file}

Invece delle variabili d'ambiente puoi utilizzare un file di configurazione in YAML. Ogni impostazione ha
un nome nel file. BuggyWuggy legge il file da uno di questi luoghi:

- una posizione che tu fornisce con `--spring.config.additional-location=file:<path>` o la
  variabile d'ambiente `SPRING_CONFIG_ADDITIONAL_LOCATION=file:<path>`, ad esempio
  `/etc/buggywuggy/application.yml`;
- altrimenti `config/application.yml` o `application.yml` nella directory di lavoro (la
  directory da cui BuggyWuggy viene avviata).

**Modello.** Quando BuggyWuggy si avvia e non trova un file di configurazione, ne scrive uno con ogni
impostazione, il valore predefinito e un'esplicazione, tutti commentati. Va nella posizione
indicata con `--spring.config.additional-location` se ce n'è una (premetti la posizione con
`optional:`, come in `optional:file:/etc/buggywuggy/application.yml`, così BuggyWuggy può avviarsi
mentre il file non esiste ancora), altrimenti in `config/application.yml` nella directory di lavoro.
Il log indica il nome del file. È leggibile solo per il proprietario e il gruppo, e un file esistente non viene mai sovrascritto. Quando BuggyWuggy non può scrivere lì, ad esempio sotto
systemd (vedi di seguito), il log lo indica e BuggyWuggy si avvia normalmente. Puoi sempre stampare il
modello da solo, senza avviare BuggyWuggy:

```sh
java -jar buggywuggy.jar config-template > application.yml
```

Per modificare un'impostazione, rimuovi il `#` davanti a essa e davanti alle chiavi a cui appartiene,
mantieni l'indentazione, e riavvia BuggyWuggy. Le righe che iniziano con `##` sono spiegazioni. Imposta
`BUGGYWUGGY_CONFIG_GENERATE=false` per impedire a BuggyWuggy di scrivere il modello.

**Quale file viene utilizzato.** **Amministrazione → E-mail** mostra il file di configurazione effettivamente letto da BuggyWuggy
sotto *File di configurazione*.

**File o variabile d'ambiente.** Imposta ogni impostazione in un unico luogo: nel file o come
variabile d'ambiente, non entrambi. Quando un'impostazione è presente in entrambi i luoghi, quale viene utilizzata varia
per impostazione.

Esempio:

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

Il file contiene password: rendilo leggibile solo per root e il gruppo `buggywuggy`
(`chmod 640`, `chown root:buggywuggy`).

**Urgenza di TaskWarrior.** I coefficienti del calcolo dell'urgenza sono impostati sotto
`buggywuggy.taskwarrior.urgency`; vedi [TaskWarrior urgency](taskwarrior.md#configuration).

### E-mail {#e-mail}

BuggyWuggy invia notifiche via e-mail sulle segnalazioni (vedi la
[Guida all'uso](user-guide.md#e-mail-notifications)). Senza `buggywuggy.mail.host`, non vengono
inviati messaggi. Le impostazioni, nel file di configurazione o come variabili d'ambiente:

| Impostazione | Variabile d'ambiente | Default | Descrizione |
|---|---|---|---|
| `buggywuggy.base-url` | `BUGGYWUGGY_BASE_URL` | `http://localhost:8080` | L'indirizzo dove gli utenti aprono BuggyWuggy. I collegamenti nelle e-mail rimandano qui. **Imposta questo quando utilizzi la posta.** |
| `buggywuggy.mail.host` | `BUGGYWUGGY_MAIL_HOST` | *(vuoto: nessuna e-mail)* | Server SMTP. |
| `buggywuggy.mail.port` | `BUGGYWUGGY_MAIL_PORT` | `587` | Porta SMTP: solitamente 587 con `starttls`, 465 con `ssl`, 25 per un relay locale. |
| `buggywuggy.mail.security` | `BUGGYWUGGY_MAIL_SECURITY` | `starttls` | `starttls` (obbligatorio, non opzionale), `ssl` o `none`. |
| `buggywuggy.mail.username` | `BUGGYWUGGY_MAIL_USERNAME` | *(vuoto: nessun login)* | Login SMTP. |
| `buggywuggy.mail.password` | `BUGGYWUGGY_MAIL_PASSWORD` | | Password SMTP. |
| `buggywuggy.mail.from` | `BUGGYWUGGY_MAIL_FROM` | `BuggyWuggy <buggywuggy@localhost>` | Mittente delle e-mail. Molti server di posta accettano solo i propri indirizzi qui. |
| `buggywuggy.mail.quiet-period` | | `60s` | Le modifiche apportate da una persona a una segnalazione vengono combinate in una sola e-mail una volta che non è successo nulla per questo periodo di tempo… |
| `buggywuggy.mail.max-delay` | | `5m` | …ma una e-mail non viene mai ritardata per più di questo periodo. |
| `buggywuggy.mail.max-attempts` | | `8` | Tentativi di inviare una e-mail prima che venga considerata fallita. Il tempo di attesa raddoppia dopo ogni tentativo (1, 2, 4 … minuti, al massimo un'ora). |
| `buggywuggy.mail.retention` | | `30d` | Le e-mail inviate e fallite vengono conservate per questo periodo, dopodiché vengono eliminate. |
| `buggywuggy.mail.timeout` | | `30s` | Timeout per la connessione e la comunicazione con il server di posta. |
| `buggywuggy.mail.poll-interval` | | `10s` | Frequenza con cui vengono elaborate le notifiche in sospeso e le e-mail. |
| `buggywuggy.mail.cleanup-cron` | | `0 17 3 * * *` | Quando vengono eliminate le e-mail vecchie (cron: secondo, minuto, ora, giorno, mese, giorno della settimana). |

Le e-mail vengono prima salvate nel database e poi inviate da un lavoro in background, quindi un server di posta
non funzionante non rallenta BuggyWuggy e non vengono perse e-mail a causa di un riavvio. Più
istanze di BuggyWuggy possono condividere un unico database; ogni e-mail viene inviata una volta sola.

Dopo aver modificato le impostazioni, riavvia BuggyWuggy e utilizza **Invia la mail di prova** sulla
pagina **Amministrazione → E-mail**.

### Segnalazioni da e-mail {#issues-from-e-mail}

BuggyWuggy può leggere le mailbox tramite IMAP e creare una **segnalazione non assegnata** per ogni e-mail, nel
progetto associato a quella mailbox. Possono esserci diverse mailbox, ciascuna per un progetto (es.
`support@` in SUP e `feedback@` in FEEDBACK); vengono controllate una dopo l'altra, e una
mailbox che non può essere raggiunta non blocca le altre. Vengono impostate solo nel file di configurazione;
**Amministrazione → E-mail** le mostra, con l'ultima verifica, gli errori e le ultime 50
e-mail gestite.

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

| Impostazione (per mailbox) | Predefinito | Descrizione |
|---|---|---|
| `name` | | Un nome a tua scelta, per i log e l'overview. Deve essere unico. |
| `host`, `port` | `993` | Server IMAP. |
| `security` | `ssl` | `ssl` (porta 993), `starttls` (porta 143, richiesto) o `none`. |
| `username`, `password` | | Login IMAP. |
| `folder` | `INBOX` | La cartella che viene letta. |
| `processed-folder` | `Processed` | Dove vengono spostate le e-mail gestite. Verrà creata se non esiste. |
| `spam-folder` | `Spam` | Dove vengono spostate le e-mail rifiutate. Verrà creata se non esiste. |
| `project` | | La chiave del progetto in cui vanno le segnalazioni. |
| `issue-type` | `Task` | Il tipo di segnalazione per le nuove segnalazioni. |
| `accept` | `anyone` | `anyone`, o `donor-proof`: solo le e-mail con una prova del donatore valida, come **Aiuto → Invia feedback** le invia; altre e-mail sono spam. |
| `address` | l'username, se è un indirizzo e-mail | Dove vengono restituite le risposte: il Reply-To dei commenti esterni. |
| `max-attachment-size` | `10MB` | I file più grandi vengono esclusi (la descrizione indica quali). |
| `timeout` | `30s` | Timeout per il server IMAP. |

`buggywuggy.inbound-mail.poll-interval` (predefinito `2m`) imposta con quale frequenza vengono controllate le mailbox.
Diverse istanze di BuggyWuggy che condividono un database non creano mai due segnalazioni per una stessa e-mail, ma ne leggono solo una.

**Cosa diventa di una e-mail.** L'oggetto diventa il sommario, e il **testo completo** la
descrizione, in modo che nulla venga perso: il testo normale viene mantenuto come era stato scritto (i caratteri Markdown vengono escapati), un'e-mail HTML viene convertita in testo, e sotto di essa è indicato chi l'ha inviata e quando.
I file diventano allegati. L'inviatore diventa l'autore della segnalazione: un account esistente con quell'indirizzo e-mail, o un placeholder inattivo con il nome dell'indirizzo, in modo che tu possa vedere chi era.
Le e-mail del modulo di feedback ricevono il tipo di segnalazione del feedback (*Bug* o *Feature*) e l'etichetta
`feedback`. Le e-mail **non vengono mai eliminate**: dopo la gestione vengono spostate nella cartella elaborata.

**E-mail che non sono segnalazioni.** Le e-mail automatiche (risposte fuori ufficio, liste di distribuzione, e-mail con
`Auto-Submitted`) e quelle provenienti dall'indirizzo della mailbox stessa vengono ignorate, in modo che BuggyWuggy non
possa iniziare un ciclo di e-mail. Con `accept: donor-proof`, le e-mail senza una prova del donatore valida e non scaduta
vengono considerate spam: vengono spostate nella cartella spam e registrate come `spam from … removed`. Ogni e-mail viene gestita
una volta (in base al Message-ID), anche se lo spostamento è fallito; un'e-mail che non può essere gestita rimane nella
cartella e verrà nuovamente provata al prossimo controllo.

**Rispondere per e-mail.** Su una segnalazione arrivata per e-mail, un commento è **interno** di default:
solo le persone in BuggyWuggy lo vedono. Scegli **Rispondi a …** sopra il campo commento per renderlo
**esterno**: verrà inoltre inviata all'inviatore, come risposta all'e-mail originale, con il
`address` della mailbox come Reply-To. I commenti esterni sono contrassegnati *Inviato per e-mail*; modificare uno
di essi in seguito non lo invia nuovamente. L'invio richiede il server mail della sezione precedente.

**Risposte.** Quando l'inviatore risponde, la risposta diventa un commento sulla stessa segnalazione, mostrato
indentato subito sotto il commento esterno a cui risponde (contrassegnato *Risposta per e-mail*). Una risposta è
riconosciuta dal Message-ID dell'e-mail a cui risponde (In-Reply-To / References), o dal
codice della segnalazione nell'oggetto (`[SUP-12]`), e solo quando proviene dall'inviatore della segnalazione; un'e-mail da
qualcun altro diventa una nuova segnalazione. Le risposte non necessitano di una prova del donatore: rispondono a una nostra e-mail. Il
testo citato nella risposta (da "Su … ha scritto:" o simili, o le `>` righe alla fine) viene mantenuto separatamente,
sotto **Mostra testo citato**. I file diventano allegati della segnalazione. **Una risposta a una segnalazione chiusa la riapre.**

**Nuova segnalazione da una risposta.** Quando una risposta solleva qualcosa di nuovo, **Nuova segnalazione da questa
risposta** nel menu del commento crea una sua segnalazione, con un sommario, un progetto, un tipo e una descrizione da compilare. L'inviatore diventa il relatore e il contatto e-mail, riceve i file della risposta, e le due segnalazioni sono collegate (*diviso in* / *diviso da*). Come **copia**, la risposta rimane, contrassegnata *Diviso in …*; **spostata**, la risposta e i suoi file lasciano la segnalazione originale, che acquisisce il permesso di eliminare tutti i commenti.

Tutto questo è registrato sotto `org.buggywuggy.inbound-mail`:

```bash
journalctl -u buggywuggy | grep "Inbound mail"
```

### Autenticazione a due fattori {#two-factor-login}

Con `BUGGYWUGGY_TWO_FACTOR=true` (o `buggywuggy.security.two-factor.enabled: true` nel
file di configurazione) ogni utente effettua l'accesso con un secondo fattore: dopo la password, un codice di 6 cifre
da un'app per l'autenticazione sul loro telefono (TOTP, RFC 6238), come Aegis, FreeOTP, Google
Authenticator o Microsoft Authenticator. Si applica a tutti gli utenti, inclusi gli amministratori.

- **Impostazione.** Un utente che non ha ancora un secondo fattore passa attraverso un wizard subito dopo la
  password al prossimo accesso: scansiona il codice QR con l'app, inserisci il codice che l'app mostra per
  verificare che funziona, e salva i 10 **codici di recupero**. Ogni codice di recupero effettua l'accesso una volta
  al posto di un codice dall'app, quando il telefono non è disponibile. Vengono visualizzati solo
  in quel momento; BuggyWuggy conserva solo i loro hash.
- **Attivare** termina ogni accesso effettuato senza un secondo fattore: gli utenti effettuano nuovamente l'accesso, e
  passano attraverso il wizard. Disattivarlo di nuovo mantiene i secondi fattori degli utenti; vengono utilizzati
  nuovamente quando viene riattivato.
- **Telefono perso.** Un amministratore apre l'utente sotto **Amministrazione → Utenti** e
  clicca **Reset login a due fattori**. Questo elimina il segreto e i codici di recupero e disconnette
  l'utente ovunque; l'accesso successivo riavvia il wizard. Solo gli amministratori di sistema possono reimpostarlo per un amministratore di sistema. Quando l'ultimo amministratore di sistema ha perso entrambi il telefono e i codici di recupero, rimuovi il secondo fattore nel database:
  `delete from user_two_factor where user_id = (select id from user_account where username = 'admin');`
  (e lo stesso per `user_recovery_code`).
- **Orologio.** I codici dipendono dall'orario: mantieni l'orologio del server sincronizzato (NTP, ad esempio
  `timedatectl set-ntp true`). I codici da 30 secondi prima o dopo vengono accettati anche; ogni
  codice funziona solo una volta.
- **Codici errati** contano come accessi falliti (vedi la protezione degli accessi sopra): dopo 5, l'utente
  deve attendere 15 minuti e ricominciare con la password. Un accesso attende al massimo 5 minuti
  per il codice.
- **La chiave.** I segreti vengono archiviati crittografati nel database (AES-256-GCM), con la
  chiave a due fattori; vedi [Chiavi per i segreti](#keys-for-secrets). Fai un backup; senza di essa ogni utente
  deve reimpostare nuovamente l'autenticazione a due fattori, dopo che un amministratore ha reimpostato le sue.
- **Script e l'API REST** effettuano l'accesso come l'interfaccia web (`POST /api/v1/auth/login`, quindi
  `POST /api/v1/auth/two-factor` con `{"code": "123456"}`), quindi con l'autenticazione a due fattori attiva,
  gli script non supervisionati non possono effettuare l'accesso.
- **Login Single sign-on** non chiedono questo secondo fattore; imporre MFA presso il provider di identità invece.

### Chiavi per i segreti {#keys-for-secrets}

Alcuni segreti vengono conservati crittografati nel database (AES-256-GCM), in modo che una copia del database,
come un backup, non li rivelerebbe. Ogni tipo ha la propria chiave di 32 byte casuali:

| Chiave | Crittografa | Variabile | File in `<data directory>/secrets/` |
|---|---|---|---|
| Autenticazione a due fattori | I segreti dell'[autenticazione a due fattori](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | I segreti che firmano le chiamate [webhook](#webhooks) | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| Server AI | La chiave API del server AI | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |

BuggyWuggy preleva ogni chiave dal primo di questi luoghi che la contiene:

1. la variabile, con la chiave in Base64 (44 caratteri);
2. la variabile con `_FILE`, ad esempio `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: il percorso di un file con
   la chiave, che può essere i 32 byte stessi o testo in Base64;
3. il file in `<data directory>/secrets/`.

Un valore che è impostato ma non utilizzabile (nessun Base64, non 32 byte, un file non leggibile) blocca
BuggyWuggy all'avvio; non torna mai al luogo successivo. **Amministrazione → Backup**
mostra da dove proviene ogni chiave, mai la chiave stessa.

**Una nuova installazione** ottiene le sue chiavi in `<data directory>/secrets/` al primo avvio,
leggibili solo per l'utente BuggyWuggy. Con `BUGGYWUGGY_SECRETS_GENERATE=false` non lo fa:
in quel caso le chiavi devono essere fornite, e BuggyWuggy non avvia senza di esse.

**Una chiave mancante o modificata blocca BuggyWuggy.** BuggyWuggy registra un'impronta digitale (SHA-256) di
ogni chiave nel database. Quando una chiave è successivamente mancante o diversa, o quando il database contiene
segreti ma la chiave che li ha crittografati è sparita, BuggyWuggy non avvia, e il log indica
quali chiavi e dove ha cercato. Mai genera una nuova chiave in quel caso: i segreti crittografati
con l'antica sarebbero persi. Reinstaura la chiave originale (da un backup della cartella `secrets`
o del Kubernetes Secret). Solo quando è veramente persa: rimuovi i segreti che ha crittografato e l'impronta digitale registrata, e ricomincia, ad esempio per la chiave di autenticazione a due fattori:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(per la chiave webhook: `update webhook set active = false, secret_encrypted = ''::bytea;` e
assegna a ogni webhook un nuovo segreto; per la chiave del server AI: `delete from application_setting where
key = 'ai-server.api-key';` e reinserisci la chiave API).

**Generare le chiavi** senza avviare BuggyWuggy, ad esempio per Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

La prima scrive `two-factor.key`, `webhook.key` e `ai-server.key` in `bw-secrets/`
(mai sovrascrivendo un file); la seconda stampa `BUGGYWUGGY_TWO_FACTOR_KEY=…` righe invece.

**Spostare un'installazione** in un altro luogo, ad esempio Kubernetes, senza perdere le autenticazioni a due fattori,
i segreti webhook e la chiave API del server AI: sull'antico server, come utente BuggyWuggy
e con il suo ambiente, stampa le chiavi che utilizza ora:

```sh
java -jar buggywuggy.jar secrets export --format env --data-dir /var/lib/buggywuggy
java -jar buggywuggy.jar secrets export --out bw-secrets/ --data-dir /var/lib/buggywuggy
```

Tieni le chiavi separate dai backup del database, leggibili solo da chi gestisce
BuggyWuggy.

### Single sign-on {#single-sign-on}

BuggyWuggy può permettere agli utenti di accedere attraverso un'identità OpenID Connect, come
Keycloak, Microsoft Entra ID, Authentik, Google Workspace, GitLab o Forgejo, opzionalmente
creando account e sincronizzando i gruppi. È configurato nel file di configurazione; vedi
[docs/single-sign-on.md](single-sign-on.md) per tutte le impostazioni, gli esempi per ogni fornitore e
risoluzione dei problemi.

## Esecuzione di BuggyWuggy {#running-buggywuggy}

```sh
export BUGGYWUGGY_DB_URL=jdbc:postgresql://localhost:5432/buggywuggy
export BUGGYWUGGY_DB_USER=buggywuggy
export BUGGYWUGGY_DB_PASSWORD=choose-a-strong-password
export BUGGYWUGGY_DATA_DIR=/var/lib/buggywuggy
java -jar /opt/buggywuggy/buggywuggy.jar
```

All'avvio iniziale lo schema del database viene creato, e un [file di configurazione](#configuration-file)
viene scritto in `config/application.yml` nella directory di lavoro. Quando il log mostra
`Started BuggyWuggyApplication`, apri `http://<server>:8080` in un browser.

## Prima configurazione {#first-time-setup}

Una nuova installazione non ha utenti. L'amministratore iniziale viene creato con un **token di configurazione** utilizzabile una sola volta, in modo che nessun altro possa rivendicare l'installazione prima di te.

1. Trova il token nei log dell'applicazione:

   ```
   ==========================================================================
     BuggyWuggy has not been set up yet.
     Create the first administrator using this setup token:

         3f6c…

   ==========================================================================
   ```

   Se hai impostato `BUGGYWUGGY_SETUP_TOKEN`, usa quel valore invece.

2. Apri BuggyWuggy nel browser. Mostra la pagina **Benvenuti a BuggyWuggy**.
3. Inserisci il token di configurazione, un nome utente, il tuo nome completo, un indirizzo e-mail e una password di almeno 12 caratteri.
4. Lascia attivo **Aggiungi progetti di esempio** per ottenere tre piccoli progetti di esempio (`EX`, `TEST` e `PROC`) nella lingua della pagina: un'e-mail del cliente, test e processi, datati negli ultimi due settimane, con esempi di persone che non possono accedere. Non viene inviata alcuna e-mail per loro. Puoi rimuoverli o aggiungerli in seguito, sotto **Amministrazione → Importazioni → Progetti di esempio**.
5. Scegli **Crea amministratore** e accedi con il nuovo account.

Questo primo account è un *amministratore di sistema* e membro dei gruppi `administrators` e `users`. Dopo la configurazione, il token non può più essere utilizzato.

## Esecuzione come servizio (systemd) {#running-as-a-service-systemd}

Esistono modelli per il servizio e le sue impostazioni, con istruzioni in alto:

- l'unità: [docs/systemd/buggywuggy.service](../../systemd/buggywuggy.service), installata come
  `/etc/systemd/system/buggywuggy.service`;
- le impostazioni: [docs/systemd/buggywuggy.env](../../systemd/buggywuggy.env), installata come
  `/etc/buggywuggy/buggywuggy.env` (leggibile solo da root: contiene la password del database).

Installa i file come root, dalla directory con il jar e entrambi i modelli:

```sh
useradd --system --home /opt/buggywuggy --shell /usr/sbin/nologin buggywuggy
install -d -m 755 -o root -g root /opt/buggywuggy
install -m 644 -o root -g root buggywuggy.jar /opt/buggywuggy/buggywuggy.jar
install -d -m 750 -o buggywuggy -g buggywuggy /var/lib/buggywuggy
install -d -m 750 -o root -g buggywuggy /etc/buggywuggy
install -m 600 -o root -g root buggywuggy.env /etc/buggywuggy/buggywuggy.env
```

Modifica `/etc/buggywuggy/buggywuggy.env`: almeno la password del database e
`BUGGYWUGGY_BASE_URL`. Senza un proxy inverso, imposta `BUGGYWUGGY_SECURE_COOKIES=false` e
rimuovi `SERVER_FORWARD_HEADERS_STRATEGY`. Per le impostazioni della posta, crea anche il
[file di configurazione](#configuration-file) nella stessa directory, con tutte le impostazioni commentate:

```sh
java -jar /opt/buggywuggy/buggywuggy.jar config-template \
  | install -m 640 -o root -g buggywuggy /dev/stdin /etc/buggywuggy/application.yml
```

Il servizio non può crearlo al primo avvio: l'intero sistema di file è in sola lettura per
esso, tranne la directory dei dati `/var/lib/buggywuggy`. Il modello mantiene anche BuggyWuggy lontano
dalle directory home, dispositivi e impostazioni del kernel (`systemd-analyze security buggywuggy`
lo valuta 3.0, "OK").

Avvialo e segui il log (è anche dove compare il token di configurazione):

```sh
install -m 644 -o root -g root buggywuggy.service /etc/systemd/system/buggywuggy.service
systemctl daemon-reload
systemctl enable --now buggywuggy
journalctl -u buggywuggy -f
```

Se metti il jar o i dati altrove, modifica i percorsi in entrambi i file. `-Xmx1g` in
`ExecStart` è la quantità massima di memoria che Java può utilizzare per BuggyWuggy stesso.

## HTTPS with a reverse proxy {#https-with-a-reverse-proxy}

Run BuggyWuggy behind a reverse proxy that handles TLS, and let it listen only on localhost or
an internal network. There are ready-to-use templates, with instructions at the top:

- nginx: [docs/reverse-proxy/nginx.conf](../../reverse-proxy/nginx.conf)
- Apache httpd 2.4: [docs/reverse-proxy/apache.conf](../../reverse-proxy/apache.conf)

Replace `bugs.example.org`, the certificate paths and the port of BuggyWuggy (`8080`). Both
templates redirect HTTP to HTTPS (except for Let's Encrypt's `/.well-known/acme-challenge/`),
pass the original host and scheme in `X-Forwarded-*` headers, allow uploads up to the default
`BUGGYWUGGY_MAX_UPLOAD_SIZE` of 200 MB (change both together) and wait up to 5 minutes for
large attachments. Strict-Transport-Security is in the templates but commented out: enable it
once HTTPS works.

Then set in `/etc/buggywuggy/buggywuggy.env`:

```sh
BUGGYWUGGY_BASE_URL=https://bugs.example.org
BUGGYWUGGY_SECURE_COOKIES=true
SERVER_FORWARD_HEADERS_STRATEGY=framework
```

Only set `SERVER_FORWARD_HEADERS_STRATEGY=framework` when BuggyWuggy can **only** be reached
through the proxy: it makes BuggyWuggy trust the `X-Forwarded-*` headers, and `Forwarded`.

**The proxy must set these headers itself.** BuggyWuggy takes the client's address from the
first value of `X-Forwarded-For`, and uses it to limit failed logins. A proxy that only adds to
a header the client sent (nginx `$proxy_add_x_forwarded_for`, Apache's default) lets a client
choose its own address, and so try passwords without limit. Both templates therefore replace
`X-Forwarded-For` and remove `Forwarded`, `X-Forwarded-Prefix` and `X-Forwarded-Ssl` sent by
clients. If you wrote your own proxy configuration, or used the templates of BuggyWuggy 2.0.14
or older, check that it does the same.

BuggyWuggy must be served at the root of a host name (`https://bugs.example.org/`). Serving
it under a sub-path such as `https://example.org/bugs/` is not supported yet.

## Esecuzione su Kubernetes {#running-on-kubernetes}

BuggyWuggy funziona in un container come qualsiasi servizio Java. Su Kubernetes, e su altre piattaforme
dove il disco di un container viene perso al riavvio, tieni presente dove si trova il suo stato:

| Cosa | Dove su Kubernetes |
|---|---|
| Il database | Un PostgreSQL esterno al pod (un database gestito o un operatore), vedi [Requisiti](#requirements). |
| Impostazioni | Variabili d'ambiente da un ConfigMap; password da un Secret con [`_FILE`](#configuration). |
| [Chiavi per i segreti](#keys-for-secrets) | Un Secret, creato una volta con `secrets generate`. **Non** creato da BuggyWuggy: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Allegati, backup caricati per il ripristino | La directory dei dati, su un PersistentVolumeClaim. |
| File temporanei | `/tmp`, un `emptyDir`. |

Il repository ha un esempio: [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml)
(ConfigMap, PersistentVolumeClaim, Deployment, Service e Ingress), e
[`docs/kubernetes/Dockerfile`](../../kubernetes/Dockerfile) per l'immagine.

**1. L'immagine.** Non esiste ancora un'immagine pubblicata. Costruiscine una da un rilascio: metti
`buggywuggy.jar` accanto a `Dockerfile` e esegui

```sh
docker build -t registry.example.org/buggywuggy:3.2.3 .
docker push registry.example.org/buggywuggy:3.2.3
```

L'immagine funziona come un utente non privilegiato (uid 10001) con la directory dei dati
`/var/lib/buggywuggy`, e non scrive alcun modello di configurazione.

**2. Il database.** Crea il database e il suo utente come in
[Preparazione del database](#preparing-the-database), incluso l'estensione `pg_trgm`, e metti
la password in un Secret:

```sh
kubectl create secret generic buggywuggy-db --from-literal=password='choose-a-strong-password'
```

**3. Le chiavi.** Generalele una volta, conserva una copia in un posto sicuro, e mettile in un Secret:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
kubectl create secret generic buggywuggy-keys --from-file=bw-secrets/
```

Trasferire un'installazione esistente: usa `secrets export --out bw-secrets/` sul vecchio server
invece (vedi [Chiavi per i segreti](#keys-for-secrets)), e trasferisci i dati con un
[backup e ripristino dall'interfaccia web](#from-the-web-interface).

**4. Applica** l'esempio dopo aver modificato l'immagine, il nome host (`bugs.example.org`), l'indirizzo del database e la dimensione del volume:

```sh
kubectl apply -f buggywuggy.yaml
kubectl logs deployment/buggywuggy -f
```

Il pod riceve le chiavi e la password del database come file (`BUGGYWUGGY_…_FILE`), quindi non sono nell'ambiente. La probe di avvio fornisce le migrazioni del database per un aggiornamento fino a
dieci minuti. Il log mostra il token di configurazione per l' [impostazione iniziale](#first-time-setup);
o imposta `BUGGYWUGGY_SETUP_TOKEN` (da un Secret) per un'installazione automatica.

**Dietro l'Ingress.** L'esempio imposta `SERVER_FORWARD_HEADERS_STRATEGY=framework` e
`BUGGYWUGGY_SECURE_COOKIES=true`; l'Ingress termina HTTPS. Esegui questa operazione solo quando BuggyWuggy
può essere raggiunta attraverso l'Ingress da solo, e verifica che il controller dell'Ingress sostituisca
`X-Forwarded-For` invece di aggiungere a ciò che il client ha inviato (ingress-nginx lo fa a meno che
`use-forwarded-headers` non sia attivo); vedi [HTTPS con un proxy inverso](#https-with-a-reverse-proxy).
`proxy-body-size` permette backup di grandi dimensioni per il ripristino.

**Un'istanza.** Esegui un solo pod, con la strategia `Recreate`: il volume è `ReadWriteOnce`, e
un ripristino (il suo caricamento e il suo progresso) è gestito dal pod che lo ha ricevuto. Sessioni,
mail e lavori programmati sono nel database, quindi un pod riavviato riprende dove l'ultimo
si era fermato.

**Aggiornamento** è cambiare l'etichetta dell'immagine. Il nuovo pod migra il database all'avvio; fai prima un
backup del database, come in [Aggiornamento](#upgrading).

**Backup.** Fai il backup del database con gli strumenti PostgreSQL e del volume con i tuoi
snapshot del volume, o scarica un backup completo sotto **Amministrazione → Backup**. Conserva il
Secret con le chiavi separate da essi.

## Amministrazione {#administration}

Gli utenti con il permesso globale *Amministra BuggyWuggy* (di default il gruppo
`administrators`) vedono **Amministrazione** nella barra superiore. Ha queste pagine:

- **Utenti**: trovare, creare e modificare utenti. Su una pagina utente puoi cambiare il nome e
  l'e-mail, disattivare l'account, impostare una nuova password e modificare l'appartenenza ai gruppi. Solo
  gli amministratori di sistema possono creare o gestire altri amministratori di sistema.
  - Gli utenti nuovi vengono aggiunti al gruppo `users`.
  - Gli utenti disattivati non possono accedere, ma il loro nome rimane sulle loro segnalazioni e osservazioni.
    BuggyWuggy non elimina gli utenti.
  - Impostare una password o disattivare un utente fa in modo che quell'utente venga disconnesso ovunque.
  - **Reset two-factor login** fa in modo che l'utente imposti un nuovo fattore secondario al prossimo accesso;
    vedi [Autenticazione a due fattori](#two-factor-login).
- **Gruppi**: creare, rinominare e eliminare gruppi e gestire i loro membri. I gruppi predefiniti
  `administrators` e `users` non possono essere rinominati o eliminati.
- **Permessi globali**: quali gruppi possono amministrare BuggyWuggy, creare progetti e visualizzare
  gli utenti.
- **Regime di autorizzazione** e **I ruoli del progetto**: cosa può fare ogni ruolo nei progetti; vedi
  *Regime di autorizzazione* nella [Guida all'utente](user-guide.md#permission-schemes).
- **Consiglio**: il consiglio predefinito: le colonne, i numeri e il numero di giorni in cui le segnalazioni risolte rimangono,
  per ogni progetto che non ha le proprie colonne. Un'installazione nuova ha *Da fare*,
  *In corso* e *Fatto*, uno per categoria di stato. Gli amministratori di progetto possono dare al loro
  progetto le proprie colonne; vedi *Il consiglio* nella [Guida all'utente](user-guide.md#the-board).
- **Monitoraggio del tempo**: la **valuta** dei budget, dei tassi e dei costi (un codice ISO 4217 come
  `EUR`; solo per visualizzazione, il cambiamento non converte alcuna quantità) e le **ore al giorno**, quante
  ore `1d` significano quando le persone inseriscono il tempo (predefinito 8; influisce solo su come l'input viene letto, il tempo registrato è conservato in minuti). I budget e i tassi di costo vengono impostati per progetto dal direttore di bilancio; vedi *Monitoraggio del tempo* nella [Guida all'utente](user-guide.md#time-tracking).
- **E-mail**: lo stato del server di posta con **Invia la mail di prova** e il file di configurazione in uso, i modelli di posta, le lingue disponibili per le mail e le mail che non sono state inviate. Una lingua può essere abilitata o disabilitata, impostata come predefinita, aggiunta o eliminata; la lingua predefinita non può essere disabilitata o eliminata. Le mail fallite possono essere rinviate o eliminate.
- **Importazioni**: copiare le segnalazioni da un altro tracker di segnalazioni in BuggyWuggy; vedi
  [Importare da altri tracker](#importing-from-other-trackers).
- **Webhook**: inviare a un altro programma ciò che accade alle segnalazioni; vedi [Webhook](#webhooks).
- **Modelli di processo**: la libreria offerta sotto *Da modello…* in ogni progetto; vedi
  [Modelli di processo](#process-templates).
- **Backup**: scaricare un backup completo o ripristinarlo; vedi
  [Dall'interfaccia web](#from-the-web-interface).
- **Donazione**: supportare il progetto; vedi [Donazione](#donation).

### Lingue {#languages}

BuggyWuggy è disponibile in **inglese** e in **olandese**: l'interfaccia web, i messaggi del server,
i modelli di posta elettronica e i modelli di processo. Le guide di aiuto sono scritte in inglese; un
capitolo che è stato tradotto viene mostrato nella lingua dell'utente, con un pulsante per passare al testo in inglese,
e una nota quando la traduzione è più vecchia del capitolo in inglese (vedi
*Le guide di aiuto* in [Tradurre BuggyWuggy](../../translating.md)).

Ogni utente legge BuggyWuggy in una lingua, scelta in questo ordine:

1. la lingua nel loro [profilo](user-guide.md#your-profile), quando quella lingua è abilitata;
2. altrimenti la prima lingua abilitata del loro browser (`nl-BE` corrisponde a `nl`);
3. altrimenti la **lingua predefinita** dell'installazione.

Prima di accedere, la pagina di accesso segue il browser e ha un piccolo menu delle lingue; la
scelta viene conservata in quel browser. Le e-mail non hanno un browser: sono nella lingua del profilo, o
nella lingua predefinita. Gli script con un [token API](#automating-with-the-rest-api) ricevono
messaggi nella lingua dell'utente del token.

Su **Amministrazione → E-mail → Lingue** abiliti e disabiliti le lingue, scegli la
lingua predefinita e aggiungi nuove lingue. La tabella mostra per lingua cosa è tradotto: l'interfaccia web,
i messaggi del server, e i modelli di posta elettronica (integrati, o scritti da un
amministratore). Una lingua può essere abilitata prima che l'interfaccia web venga tradotta in essa,
ad esempio per scrivere modelli di posta elettronica in essa; l'interfaccia viene mostrata in inglese, con date
e numeri in quella lingua. I nomi che gli amministratori digitano, come i tipi di segnalazione, gli stati,
le priorità e i ruoli del progetto, non vengono tradotti: vengono mostrati come sono stati digitati.

Una nuova traduzione viene aggiunta come file, senza modificare il codice; vedi
[Tradurre BuggyWuggy](../../translating.md).

### Modelli di posta elettronica {#mail-templates}

Ogni mail che BuggyWuggy invia ha un modello per lingua, che gli amministratori possono modificare su
**Amministrazione → E-mail**: segnalazione creata, aggiornata, assegnata, stato modificato, osservazioni aggiunte,
allegato aggiunto, segnalazione eliminata, la mail di test, e tre per i processi: *Toecco a te*, *Processo
escalato* e *Processo completato* (con le parole chiave `{{process.name}}`, `{{process.key}}`,
`{{process.url}}` e `{{process.reason}}`). BuggyWuggy include modelli in inglese
e olandese. Gli utenti ricevono le mail nella lingua del loro profilo; quando quella lingua non è
abilitata, o non ha un modello, viene utilizzata la lingua predefinita.

Un modello ha un oggetto e un corpo in HTML. **Parole chiave** tra doppie graffe, come
`{{issue.key}}` o `{{recipient.name}}`, vengono sostituite da informazioni sulla segnalazione e il
destinatario. La casella accanto all'editor elenca le parole chiave del modello con un
spiegazione, nella tua lingua (scegliela nel tuo profilo); fai clic su una per inserirla.

- I valori delle parole chiave vengono inseriti come testo: l'HTML in un sommario di una segnalazione viene visualizzato, mai eseguito.
- *Parole chiave di blocco*, come `{{changes}}` (una tabella di cosa è cambiato) e `{{comments}}`, inseriscono
  HTML già pronto e possono essere utilizzati solo nel corpo.
- Le parole chiave sconosciute e le parentesi non chiuse vengono segnalate con il loro numero di riga quando salvi.
- Gli script, i moduli, gli handler degli eventi e i fogli di stile vengono rimossi dall'HTML; utilizza `style`
  attributi per il layout. La parte in testo normale della mail viene creata automaticamente dall'HTML.
- **Anteprima** mostra la mail con dati di esempio, **Invia prova a me** la invia al tuo indirizzo,
  e **Ripristino di default** riporta il modello predefinito.

Varie modifiche effettuate da una persona a una segnalazione entro circa un minuto vengono inviate come una sola mail. Il
modello scelto è determinato dalla modifica più importante: una nuova segnalazione, poi un commento, un cambiamento di stato,
un'assegnazione, e altrimenti *segnalazione aggiornata*.

### Modelli di processo {#process-templates}

**Amministrazione → Modelli di processo** gestisce la libreria che le persone con *Creatore di processo*
vedono sotto **Processi → Dal modello...** (vedi *Esportazione e importazione* in
[Guida all'uso](user-guide.md#export-and-import) per il formato del file).

- **Modelli di BuggyWuggy** sono disponibili in inglese e olandese e vengono letti direttamente dal programma stesso, quindi
  sono disponibili immediatamente dopo l'installazione iniziale e una nuova versione introduce nuovi esempi.
  Gli utenti li vedono nella lingua del loro profilo, altrimenti nella lingua predefinita, altrimenti
  in inglese. Non possono essere modificati o eliminati: **Nascondi** smette di offrirne uno (**Mostra di nuovo** lo riporta
  indietro), e **Copia come modello** crea una copia che può essere modificata.
- **Modelli personali** vengono scritti in una lingua, scelta al momento del salvataggio, e vengono offerti a tutti.
  **Nuovo modello** apre un editor YAML; il file viene verificato come un import e rifiutato, con
  la riga del primo problema, quando non è valido. **Salva come modello** nel menu **⋯** di
  una definizione di processo memorizza quella definizione, nella tua lingua. Un modello personale può nominare utenti,
  gruppi e casi di prova; utilizzarlo in un progetto li risolve come un import.

Le impostazioni globali (dettagli, componenti, versioni e persone nei ruoli) si trovano sulla pagina **Impostazioni del progetto**
di ogni progetto; vedi la [Guida all'uso](user-guide.md#project-settings). L'archiviazione,
l'eliminazione e la modifica della chiave di un progetto possono essere eseguite solo dagli amministratori di BuggyWuggy.

I permessi globali vengono memorizzati nella sessione di login. Quando un gruppo guadagna o perde un permesso globale,
o qualcuno si unisce o lascia un tale gruppo, gli utenti interessati vengono disconnessi e ricevono i nuovi permessi al momento
del nuovo login. Questo include te quando modifichi un gruppo di cui sei membro. Per evitare blocchi, non puoi togliere *Amministra BuggyWuggy*
da un gruppo che è l'unica fonte di tale permesso; gli amministratori di sistema mantengono sempre ogni permesso.

### Importazione da altri tracker {#importing-from-other-trackers}

**Amministrazione → Importazioni** copia le segnalazioni da un altro tracker in un progetto BuggyWuggy, con
le loro osservazioni, allegati e storia. Bugzilla (5.0 e versioni successive), Forgejo (copre anche Gitea
e codeberg.org), GitHub (github.com e GitHub Enterprise Server), GitLab (gitlab.com e
autogestito), Jira (Cloud, o Server / Data Center al tuo indirizzo), Redmine e Trac sono
disponibili.

**Un'importazione legge solo.** Mai modifica nulla nella fonte: l'importatore può inviare solo
richieste di lettura (GET), quindi non può scrivere, chiudere, commentare o etichettare nulla lì. Un token con
permessi di sola lettura è sufficiente. L'unica eccezione è Trac, il cui interfaccia XML-RPC accetta solo
richieste POST, anche per la lettura: lì l'importatore può chiamare solo un elenco fisso di metodi che
leggono (come `ticket.get` e `ticket.changeLog`); qualsiasi altro metodo viene rifiutato prima che
qualcosa venga inviato.

#### Forgejo {#forgejo}

L'importazione legge un repository Forgejo tramite l'API REST di Forgejo. Un wizard ti guida attraverso
quattro passaggi:

1. **Connessione.** Inserisci l'indirizzo del server Forgejo (es. `https://codeberg.org`) e,
   opzionalmente, un token di accesso, e clicca **Test connection**.
   - Senza un token possono essere letti solo repository pubblici.
   - Crea un token in Forgejo sotto *Settings → Applications*, con accesso in lettura a
     repository, segnalazioni e utenti.
   - Con il token di un amministratore Forgejo BuggyWuggy vede anche gli indirizzi e-mail, quindi più
     persone vengono associate al loro account esistente in BuggyWuggy.
2. **Repository.** Cerca il repository, o digita `owner/repository`, e scegli il
   progetto in cui importare: un nuovo progetto (la chiave e il nome vengono riempiti dal repository) o
   uno esistente.
3. **Mapping.** BuggyWuggy conta le segnalazioni, le osservazioni e i milestone, e elenca le etichette e
   le persone che hanno segnalato o sono assegnate alle segnalazioni.
   - **Tipo di segnalazione** per le segnalazioni il cui etichetta non ne definisce uno.
   - **Etichette**: ogni etichetta viene mantenuta come etichetta (gli spazi diventano trattini), imposta il tipo di segnalazione o
     la priorità, o viene omessa. I nomi comuni come `bug`, `kind/bug` o `priority/high`
     vengono suggeriti.
   - **Persone**: scegli l'account BuggyWuggy per ogni persona, o lascialo su *Automatico*:
     BuggyWuggy cerca allora un account con lo stesso indirizzo e-mail, poi con lo stesso
     nome utente, e altrimenti crea un *placeholder*: un account inattivo senza password o
     indirizzo e-mail, battezzato con il nome dell'utente Forgejo. Gli osservatori vengono sempre associati automaticamente.
4. **Avvia.** L'importazione procede in background; la sua pagina mostra il progresso e un log, e
   ha un pulsante **Annulla l'importazione**. Solo un'importazione alla volta può procedere.

Cosa viene importata:

| Forgejo | BuggyWuggy |
|---|---|
| Segnalazione (non le richieste di pull) | Segnalazione con un **nuovo numero** nel progetto, nell'ordine dei numeri di Forgejo. L'originale (es. `forgejo/website#12`) con un collegamento viene mostrata come *Importata da* sulla segnalazione e nella sua storia. |
| Titolo, descrizione, scadenza | Sommario, descrizione, data di scadenza |
| Aperta / chiusa | Lo stato iniziale del progetto, o *Riaperta* quando è stata riaperta; *Chiusa* con la risoluzione predefinita. |
| Autore, assegnatari | Autore della segnalazione; il primo assegnatario diventa l'assegnatario, tutti gli assegnatari diventano osservatori. |
| Etichette | Etichette, tipo di segnalazione o priorità, come scelto nel wizard |
| Milestone | Versioni del progetto (milestone chiuse come rilasciate), e la versione di correzione delle loro segnalazioni |
| Commenti | Commenti con l'autore originale e la data; gli osservatori diventano osservatori. |
| Allegati delle segnalazioni e dei commenti | Allegati. I file più grandi di `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` non vengono copiati; il testo mantiene un collegamento all'originale. |
| Dipendenze | Collegamenti *Blocca* |
| Richieste di pull che si riferiscono alla segnalazione | **Collegamenti esterni** sulla segnalazione, alla richiesta di pull su Forgejo |
| Timeline (titolo, etichette, assegnatari, milestone, scadenza, chiusura, riapertura) | Storia, con l'autore originale e la data |
| `#12`, `owner/repo#12` e collegamenti agli allegati nei testi | La chiave della segnalazione importata e un collegamento all'allegato copiato; altre referenze diventano collegamenti a Forgejo. I blocchi di codice non vengono modificati. |

Non importato: le richieste di pull stesse, le reazioni, il tracciamento del tempo, le tavole dei progetti, e
se una segnalazione era fissata o bloccata. Forgejo mostra gli account eliminati come *Ghost*; diventano un
placeholder battezzato `Ghost`.

**Limiti di velocità.** I server Forgejo possono limitare il numero di richieste (codeberg.org permette 2000 ogni
10 minuti). BuggyWuggy legge il limite dalle risposte del server e attende quando è quasi
esaurito. Un'importazione effettua circa tre richieste per segnalazione, più una per allegato.

#### GitHub {#github}

L'importazione da GitHub legge un repository tramite l'API REST di GitHub, con lo stesso wizard a quattro passaggi di Forgejo.

1. **Connessione.** L'indirizzo è `https://github.com`, o l'indirizzo del tuo GitHub
   Enterprise Server (BuggyWuggy trova l'API sotto `/api/v3`). **È richiesto un token**:
   senza un token GitHub permette solo 60 richieste all'ora.
   - Crea un *token di accesso personale fine-grained* sotto *Settings → Developer settings →
     Personal access tokens*, per il repository, con accesso in sola lettura a **Issues** e
     **Metadata**. Un token *classico* necessita dell'ambito `repo` per i repository privati e nessun ambito
     per quelli pubblici.
   - Il token non necessita mai di accesso in scrittura: l'importatore legge solo.
2. **Repository**, 3. **Mapping** e 4. **Start** funzionano come per Forgejo. I *tipi di issue* di GitHub
   (Bug, Feature, Task, …) vengono elencati con le etichette come `type:Bug`, ecc., quindi puoi mapparli a
   un tipo di issue di BuggyWuggy. Le persone vengono abbinate all'indirizzo e-mail pubblico del loro profilo GitHub, quindi al nome utente; i nomi visualizzati provengono dal loro profilo.

Cosa viene importata, dove differisce da Forgejo:

| GitHub | BuggyWuggy |
|---|---|
| Chiusa come *completed* / *not planned* / *duplicate* | Risoluzione: la predefinita / *Won't Fix* / *Duplicate* (la predefinita se non esistono) |
| Tipo di issue | Il tipo di issue scelto per `type:Name` nel wizard |
| Sotto-issues | Una sotto-issue di un'issue standard diventa il suo **sub-task**; una sotto-issue di un'issue che è diventata un epic ne diventa la principale. Livelli più profondi, e sotto-issues in altri repository, diventano *relates to* links. |
| *Blocked by* | *Blocks* links |
| Immagini e file nei testi (`github.com/user-attachments/…`, `user-images.githubusercontent.com/…`) | Allegati, e i collegamenti al testo. GitHub non ha un elenco degli allegati; BuggyWuggy li trova nei testi. |
| Link completi alle issue del repository | La chiave dell'issue importata |
| Timeline (commenti, titolo, etichette, assegnatari, milestone, chiusura, riapertura, riferimenti da pull requests) | Commenti e storia con l'autore originale e la data |

GitHub invia i file da indirizzi temporanei altrove (un redirect); BuggyWuggy li scarica
**senza** il token, che va solo all'API. I file dei repository privati non possono quindi
essere spesso copiati; il testo mantiene il collegamento all'originale e il log ha un avviso.

**Limiti di velocità.** Con un token GitHub permette 5000 richieste all'ora. Un import crea circa due
richieste per issue (di più per le issue con sotto-issues, dipendenze o più di 100 voci nella timeline),
una per allegato e una per persona. Quando il limite è esaurito, l'importazione attende
fino a quando GitHub lo reimposta, al massimo un'ora; la riga di stato mostra fino a quando.

#### GitLab {#gitlab}

L'importazione da GitLab legge un progetto tramite l'API REST di GitLab (v4), con lo stesso wizard a quattro passaggi.

1. **Connessione.** L'indirizzo è `https://gitlab.com`, o l'indirizzo del tuo GitLab
   (incluso il percorso, ad esempio `https://example.org/gitlab`; BuggyWuggy trova l'API sotto
   `/api/v4`). Un token è opzionale per i progetti pubblici su un GitLab di proprietà, ma
   gitlab.com e la maggior parte degli altri grandi server pubblici (come gitlab.gnome.org) mostrano etichette,
   commenti e storia solo agli utenti autenticati: lì, un token di qualsiasi account gratuito è sufficiente.
   *Test connection* senza un token verifica già questo.
   - Crea un token personale, di progetto o di gruppo con l'ambito **`read_api`** sotto
     *Preferenze → Token di accesso*. Non ne serve mai di più: l'importatore legge solo.
   - Con il token di un amministratore GitLab, o per le persone che hanno reso pubblico il loro indirizzo e-mail,
     BuggyWuggy può abbinare le persone agli account esistenti tramite l'indirizzo e-mail.
2. **Repository.** I progetti possono essere in sottogruppi: cerca, o digita il percorso completo come
   `group/subgroup/project`.
3. **Mapping** e 4. **Start** funzionano come per Forgejo. I tipi di problema di GitLab diversi da *issue*
   (*incidente*, *caso di prova*, *task*) vengono elencati come `type:Incident` ecc.; vengono ignorati a meno che
   non vengano mappati a un tipo di problema.

Cosa viene importata, dove differisce da Forgejo:

| GitLab | BuggyWuggy |
|---|---|
| Notes | Commenti. **Le note interne non vengono importate**: BuggyWuggy non ha commenti interni, quindi diventerebbero visibili a tutti coloro che possono navigare nel progetto. |
| Note del sistema e eventi delle risorse (etichette, milestone, chiusura, riapertura, titolo, assegnatari, data di scadenza) | Storia con l'autore originale e la data. I cambiamenti al titolo, all'assegnatario e alla data di scadenza vengono letti dalle note del sistema di GitLab (in inglese). |
| Problemi confidenziali | Problemi con l'etichetta `confidential`. BuggyWuggy non ha problemi confidenziali: limita chi può navigare nel progetto se necessario. |
| Problemi collegati: *is blocked by* / *relates to* | Collegamenti *Blocks* / *Relates* |
| Richieste di fusione correlate al problema | **Collegamenti esterni** alla richiesta di fusione |
| Caricamenti nei testi (`/uploads/…`) | Allegati, e i collegamenti al testo. BuggyWuggy utilizza l'API di caricamento (GitLab 17.4 e successivi) e altrimenti l'indirizzo web del progetto. |
| `#12`, `group/project#12`, collegamenti a `…/-/issues/12` | La chiave del problema importato; altre referenze diventano collegamenti a GitLab. `!12` (richieste di fusione) rimane come è. |

Non importati: epici, iterazioni, peso, tracciamento del tempo, emoji di premio e la gerarchia delle attività
(i compiti figli vengono importati come problemi separati, senza un problema principale).

**Limiti di velocità.** gitlab.com consente circa 2000 richieste API al minuto con un token. Un'importazione genera
circa sette richieste per problema, più una per ogni allegato e una per ogni persona.

#### Jira {#jira}

L'importazione da Jira legge un progetto Jira tramite REST API v2, che sia Jira Cloud o Jira Server /
Data Center dispongono entrambi, con lo stesso wizard a quattro passi.

1. **Connessione.** L'indirizzo del tuo Jira: `https://your-site.atlassian.net` per Jira Cloud,
   o l'indirizzo del tuo server, incluso il percorso (es. `https://example.org/jira`). Funziona anche un collegamento a una
   pagina di Jira (`…/browse/ABC-1`).
   - **Jira Cloud:** il tuo indirizzo e-mail e un **token API** (*Impostazioni account → Sicurezza →
     Crea e gestisci token API*). Se puoi, scegli un token senza permessi di scrittura.
   - **Jira Server / Data Center:** un **token di accesso personale** (*Profilo → Token di accesso
     personale*, Jira 8.14 e successivi) con il campo username lasciato vuoto, o il tuo username e
     password.
   - Un Jira pubblico può essere letto senza effettuare l'accesso.
   L'account ha bisogno solo di navigare nel progetto; l'importatore non modifica mai nulla in Jira.
2. **Progetto.** Cerca una parte del nome, o digita la chiave del progetto (`ABC`). Per un nuovo
   progetto BuggyWuggy vengono suggerite la chiave e il nome di Jira.
3. **Mapping.** Oltre alle etichette di Jira, il wizard elenca i **tipi di segnalazione** di Jira come `type:Bug`,
   le **priorità** come `priority/Major` e i **componenti** come `component/Backend`. Le
   suggerite mappano i tipi di segnalazione e le priorità con lo stesso (o un nome comune), `type:Epic` al
   tipo epico e i componenti ai componenti del progetto; cambia ciò che ti piace.
4. **Start** funziona come per Forgejo.

Cosa viene importato:

| Jira | BuggyWuggy |
|---|---|
| Sommario, descrizione, autore della segnalazione, assegnata a, data di scadenza, creato, aggiornato, risolta | Gli stessi campi. I testi vengono convertiti dal markup wiki di Jira in Markdown. |
| Stato | Aperto o chiuso (categoria di stato *Done*); la risoluzione imposta *Fixed*/*Done*, *Won't Fix* o *Duplicate*. Altri stati, come *In Progress*, diventano aperti. |
| Tipo di segnalazione, priorità, componenti, etichette | Come mappato nel wizard |
| Versioni di correzione | Versioni del progetto; una segnalazione riceve la sua **prima** versione di correzione. Le versioni mantengono la data di rilascio e lo stato rilasciato. |
| Osservazioni | Osservazioni. **Le osservazioni limitate a un ruolo o gruppo e le osservazioni interne di Jira Service Management non vengono importate**: diventerebbero visibili a tutti coloro che possono navigare nel progetto. |
| Cronologia dei cambiamenti (sommario, etichette, tipo, priorità, componenti, assegnata a, versione di correzione, data di scadenza, stato, risoluzione) | Storia con l'autore originale e la data |
| Sottotitoli, e le segnalazioni in un epico | Sottotitoli, e segnalazioni nell'epico (quando `type:Epic` è mappato al tipo epico) |
| Collegamenti alle segnalazioni | Collegamenti del tipo di collegamento con lo stesso nome (*Blocks*, *Duplicate*, *Cloners*, *Relates*), altri tipi di collegamento come *Relates*. I collegamenti a segnalazioni non importate vengono omessi. |
| Collegamenti web (collegamenti remoti) | **Collegamenti esterni**; i collegamenti a richieste di pull o merge vengono contrassegnati come tali |
| Allegati | Allegati; `!image.png!` e `[^file.pdf]` nei testi si riferiscono alla copia. |
| Segnalazioni con un livello di sicurezza | Segnalazioni con l'etichetta `restricted`. BuggyWuggy non ha sicurezza delle segnalazioni: limita chi può navigare nel progetto se necessario. |
| `ABC-12` e collegamenti a `…/browse/ABC-12` | La chiave della segnalazione importata. Le chiavi delle segnalazioni non importate si collegano a Jira quando appartengono allo stesso progetto, altrimenti rimangono come sono. |
| `[~user]` menzioni | `@Display Name` |

Non importati: sprints, punti storia e altri campi personalizzati, registri di lavoro e tracciamento del tempo,
voti, osservatori e versioni interessate.

**Limiti di velocità.** Jira Cloud limita le richieste al minuto e chiede ai clienti di attendere quando ne fanno troppe; l'importazione attende così a lungo quanto Jira richiede. Jira Server e Data Center limitano le richieste solo quando un amministratore ha attivato questa funzione. Un'importazione effettua circa tre richieste per segnalazione
( la cronologia delle modifiche, commenti e collegamenti web), più una per ogni allegato.

#### Redmine {#redmine}

L'importazione da Redmine legge un singolo progetto Redmine (senza i suoi sottoprogetti) attraverso l'API REST di Redmine, con lo stesso wizard a quattro passaggi.

1. **Connessione.** L'indirizzo del tuo Redmine, incluso il percorso (es.
   `https://example.org/redmine`); un link a una pagina di Redmine (`…/projects/web/issues`) funziona ugualmente.
   - La tua **chiave API** (*My account → API access key*), lasciando il campo username vuoto.
   - Oppure il tuo username e password.
   - I progetti pubblici possono essere letti senza effettuare l'accesso.
   Per effettuare l'accesso, un amministratore di Redmine deve aver attivato **Enable REST web service**
   (*Administration → Settings → API*).
   L'account ha bisogno solo di visualizzare le segnalazioni del progetto; l'importatore non modifica mai nulla in
   Redmine. Con una chiave di amministratore l'importazione vede anche i login e gli indirizzi e-mail, che
   aiuta a corrispondere le persone agli account esistenti; senza di essa, le persone sono note solo per nome.
2. **Progetto.** Cerca una parte del nome, o digita l'identificatore del progetto (`web`). Per un nuovo
   progetto BuggyWuggy il nome è suggerito, e una chiave creata da esso.
3. **Mapping.** Redmine non ha etichette: il wizard elenca i suoi **trackers** come `type:Bug`, i suoi
   **priorità** come `priority/High` e i suoi **categorie** come `component/Backend`, con
   suggerimenti come per Jira.
4. **Start** funziona come per Forgejo.

Cosa viene importato:

| Redmine | BuggyWuggy |
|---|---|
| Oggetto, descrizione, autore, assegnata a, data di scadenza, creato, aggiornato, chiuso | Gli stessi campi. Il testo in Textile viene convertito in Markdown (vedi di seguito). |
| Stato | Aperto o chiuso (stati contrassegnati *Issue closed*); *Rejected* e simili impostano *Won't Fix*, una segnalazione che duplica un'altra *Duplicate*. |
| Tracker, priorità, categoria | Come mappato nel wizard |
| Versione target | La versione; le versioni mantengono la loro data di scadenza, e le versioni *closed* vengono rilasciate. Le versioni condivise da altri progetti vengono incluse. |
| Note | Commenti. **Le note private non vengono importate**: diventerebbero visibili a tutti coloro che possono navigare nel progetto. |
| Journal (oggetto, tracker, priorità, categoria, assegnata a, versione target, data di scadenza, stato) | Storia con l'autore originale e la data |
| Sottotask | Sottotask, un livello profondo (livelli più profondi come collegamenti *Relates*) |
| Relazioni | *Blocks* e *precedes* diventano dipendenze; *is duplicate of* un collegamento *Duplicate*, *copied to* un collegamento *Cloners*, *related to* un collegamento *Relates*. Le relazioni a segnalazioni non importate vengono omesse; le segnalazioni di altri progetti vengono trovate quando quel progetto è stato importato prima. |
| File | Allegati; `!image.png!`, `attachment:file.pdf` e collegamenti Markdown a un nome di file si riferiscono alla copia. |
| Segnalazioni private | Segnalazioni con l'etichetta `restricted`. BuggyWuggy non ha segnalazioni private: limita chi può navigare nel progetto se necessario. |
| `#12` e collegamenti a `…/issues/12` | La chiave della segnalazione importata; i numeri delle segnalazioni non importate si riferiscono a Redmine. |
| `[[Wiki page]]` | Un collegamento alla pagina nel wiki di Redmine |

**Formattazione del testo.** Redmine formatta i testi con Textile o Markdown, come scelto dall'amministratore,
e l'API non dice quale. L'importazione lo indovina dalle descrizioni del progetto
(`h2.`, `"text":url` e `<pre>` significano Textile; `[text](url)` e code fences significano Markdown).
Il Textile viene convertito in Markdown; il Markdown viene mantenuto.

Non importati: campi personalizzati, data di inizio, % completato, tempo stimato e impiegato, osservatori, la
storia della descrizione, e il wiki, forum, notizie, documenti e repository del progetto.

**Limiti di velocità.** Redmine non ne ha propri. Un importazione effettua una richiesta per segnalazione (con il suo
journal), una per persona e una per allegato, più una pagina di 100 segnalazioni alla volta.

#### Trac {#trac}

L'importazione da Trac legge i ticket di un ambiente Trac tramite l'interfaccia XML-RPC
del **plugin TracXMLRPC** (`/rpc`, e `/login/rpc` durante l'accesso), con lo stesso wizard a quattro passaggi.
Trac non ha altre interfacce che forniscono i testi originali e l'intera cronologia delle modifiche.

1. **Connessione.** L'indirizzo dell'ambiente (es. `https://trac.example.org/project`); un
   link a un ticket funziona ugualmente. Inserisci il **nome utente e password** di Trac, o lascia
   entrambi vuoti per leggere come utente anonimo. L'utente (o *anonymous*) deve avere i permessi **XML_RPC** e
   **TICKET_VIEW** (*Admin → Permissions*). L'accesso utilizza l'autenticazione base su `/login`; un
   Trac che offre solo l'autenticazione digest o un modulo di login non può essere letto in questo modo.
2. **Progetto.** Un ambiente è un progetto: viene elencato con l'ultima parte del suo indirizzo
   come nome.
3. **Mapping.** Il wizard elenca i **tipi di ticket** di Trac come `type:defect`, le **priorità** come
   `priority/major`, i **componenti** come `component/core` e le **gravità** come
   `severity/blocker`; le **parole chiave** sono etichette. `defect` è suggerito come *Bug*, `enhancement`
   come *Feature*.
4. **Start** funziona come per Forgejo.

Cosa viene importato:

| Trac | BuggyWuggy |
|---|---|
| Summary, description, reporter, owner, created, changed | Gli stessi campi. I testi vengono convertiti da WikiFormatting a Markdown. |
| Status | Aperto, o chiuso (status *closed*); la risoluzione imposta *Fixed*, *Won't Fix* (*wontfix*, *invalid*, *worksforme*) o *Duplicate*. |
| Type, priority, component, severity, keywords | Come mappato nel wizard |
| Milestone | La versione; i milestone mantengono la data di scadenza, e quelli completati vengono rilasciati. |
| Comments | Commenti |
| Change log (summary, type, priority, component, severity, keywords, owner, milestone, status) | Cronologia con l'autore originale e la data |
| Attachments | Allegati; `[[Image(file.png)]]` e `attachment:file.txt` puntano alla copia. |
| `#12`, `ticket:12` e link a `…/ticket/12` | La chiave del ticket importato |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Link alla pagina in Trac |
| *blocked by* (MasterTickets plugin) | Dipendenze |
| *parents* (Subtickets plugin) | Sottotitoli, un livello profondo |
| *sensitive* (SensitiveTickets plugin) | Problemi con l'etichetta `restricted` |

Le persone in Trac sono note solo per il nome utente (o per il nome e l'indirizzo e-mail, per i ticket di persone
che non eranologgati); l'importazione non può leggere i loro nomi o indirizzi e-mail. Assegnale agli
account esistenti nel wizard dove necessario.

Non importati: CC, versione, altri campi personalizzati, tracciamento del tempo, modifiche ai commenti, la
cronologia della descrizione, e il browser wiki e repository.

**Limiti di velocità.** Trac non ne ha. Un'importazione effettua tre richieste per ticket (il ticket, i
suoi allegati e la sua cronologia delle modifiche), più una per allegato.

#### Bugzilla {#bugzilla}

L'importazione da Bugzilla legge le **bug** di un prodotto Bugzilla tramite l'API REST di Bugzilla
(Bugzilla 5.0 e versioni successive), con lo stesso wizard a quattro passaggi.

1. **Connessione.** L'indirizzo del tuo Bugzilla, incluso il percorso (es.
   `https://bugzilla.example.org`); un link a una bug (`…/show_bug.cgi?id=12`) funziona altrettanto bene. L'API si trova
   sotto `/rest` oppure, dove il server web non riscrive quel percorso, `/rest.cgi`.
   - La tua **chiave API** (*Preferenze → Chiavi API*), lasciando il campo login vuoto.
   - Oppure il tuo login e password.
   - I prodotti pubblici possono essere letti senza effettuare l'accesso.
   Bugzilla riceve queste informazioni nei propri header (`X-BUGZILLA-API-KEY`, o `X-BUGZILLA-LOGIN` e
   `X-BUGZILLA-PASSWORD`), che BuggyWuggy invia solo a Bugzilla stessa. L'account ha bisogno
   solo di vedere le bug del prodotto; l'importatore non modifica mai nulla in Bugzilla.
2. **Progetto.** Cerca una parte del nome del prodotto. Per un nuovo progetto BuggyWuggy il nome è
   suggerito, e una chiave generata da esso.
3. **Mapping.** Il wizard elenca il **tipo** di bug come `type:defect` (prima della versione 5.2 di Bugzilla, che non ha tipi: `type:enhancement` per le bug con gravità *enhancement*), la **priorità** come
   `priority/P1`, la **gravità** come `severity/critical` e il **componente** come
   `component/Backend`; le **parole chiave** sono etichette. `defect` è suggerito come *Bug*, `enhancement` come
   *Feature*, P1 a P5 come *Highest* a *Lowest*.
4. **Start** funziona come per Forgejo.

Cosa viene importato:

| Bugzilla | BuggyWuggy |
|---|---|
| Summary, reporter, assignee, deadline, opened, changed | Gli stessi campi |
| Comment 0 | La descrizione |
| Status, resolution | Aperto o chiuso (i status che Bugzilla segna come aperti o non aperti); *WONTFIX*, *INVALID*, *WORKSFORME* e simili impostano *Won't Fix*, un duplicato *Duplicate*. L'orario in cui è stata chiusa proviene dall'attività. |
| Type, priority, severity, component, keywords | Come mappato nel wizard |
| Target milestone | La versione; le milestone inattive sono rilasciate |
| Other comments | Commenti. **I commenti privati non vengono importati**: diventerebbero visibili a tutti coloro che possono navigare nel progetto. |
| Activity (summary, type, priority, severity, component, keywords, assignee, target milestone, deadline, status) | Storia con l'autore originale e la data |
| Depends on / blocks | Dipendenze. Le bug di altri prodotti vengono trovate quando quel prodotto è stato importato prima. |
| Duplicate of | Un collegamento *Duplicate* |
| See also (bugs of the same Bugzilla) | Un collegamento *Relates* |
| Attachments | Allegati, tranne quelli obsoleti e privati; "attachment 12" in un testo punta alla copia |
| Bugs in groups | Issue con l'etichetta `restricted`. BuggyWuggy non ha issue private: limita chi può navigare nel progetto se necessario. |
| `bug 12` e link a `…/show_bug.cgi?id=12` | La chiave dell'issue importata |

**Testo.** I commenti di Bugzilla sono testo normale (Bugzilla 5.2 può anche usare Markdown, che viene conservato).
L'importazione ignora ciò che Markdown leggerebbe come formattazione, quindi `*`, `_`, `#` e `<b>` rimangono come
sono stati digitati; le righe citate (`> …`) rimangono citate, e le righe indentate (tracce di stack) vengono mostrate come
codice.

**Persone.** Bugzilla conosce le persone tramite il login, di solito il loro indirizzo e-mail. La parte prima del @
diventa il login di un placeholder, l'indirizzo e-mail il suo indirizzo e-mail, quindi il wizard associa le persone
ai conti esistenti tramite l'indirizzo e-mail.

Non importati: CC, URL, whiteboard, versione, piattaforma, sistema operativo, flag, voti, tracciamento del tempo, campi personalizzati e tag dei commenti.

**Limiti di velocità.** Bugzilla non ne ha propri. Un'importazione effettua tre richieste per ogni bug (i suoi commenti, attività e allegati), una per persona e una per allegato, più una pagina di 100 bug alla volta.

#### Progresso, riga di stato e registro {#progress-status-line-and-log}

Mentre un'importazione è in corso, **tutte le pagine di amministrazione mostrano una riga di stato** con il suo progresso e
ciò che sta facendo, ad esempio *Segnalazione 12 di 140: #456*, o *In attesa del limite di velocità di api.github.com
fino alle 14:05*. La pagina dedicata all'importazione ha i contatori, un **Annulla l'importazione** pulsante e il registro.

Il registro può essere scaricato come file di testo con **Scarica il registro** sulla pagina dell'importazione
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Ogni riga del registro viene anche scritta nel
registro dell'applicazione, sotto il logger `org.buggywuggy.import`, quindi con systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Nessuno riceve e-mail sulle segnalazioni importate. Le date sono quelle originali; l'entry di storia
*Importato da* ha la data e l'autore dell'importazione.

**Esecuzione nuovamente.** **Correre di nuovo** sulla pagina di un'importazione la ripete con le stesse impostazioni. Le segnalazioni
che sono state importate prima non vengono importate nuovamente (neanche se sono cambiate nella fonte); vengono aggiunti solo
i loro nuovi commenti, e vengono importate le nuove segnalazioni. Quando alcune segnalazioni sono fallite, l'importazione
si conclude come *Fallita* con un avviso per ogni segnalazione; eseguendola nuovamente vengono importate solo quelle. Le segnalazioni di un
progetto eliminato vengono considerate non importate.

**L'accesso token non viene mai memorizzato**: non nel database e non nel registro. BuggyWuggy lo mantiene in memoria per 24 ore, quindi **Correre di nuovo** funziona senza doverlo digitare nuovamente; dopo un riavvio ti verrà richiesto nuovamente.

### Progetti di esempio {#example-projects}

La pagina di configurazione aggiunge tre progetti di esempio, a meno che non disattivi **Aggiungi progetti di esempio**:
*Progetto di esempio* (`EX`), *Esempio con test* (`TEST`) e *Esempio con processi* (`PROC`).
Raccontano una storia negli ultimi due settimane: un cliente invia una mail che indica che la conferma del modulo di contatto non arriva, un test la riproduce e blocca un rilascio, e un processo onboarding di un nuovo dipendente. I testi sono nella lingua della pagina di configurazione (inglese, olandese, tedesco, francese, spagnolo, italiano, portoghese o ucraino; per altre lingue viene utilizzato l'inglese).

Le persone di esempio (`ex.robin`, `ex.tess`, … e il cliente Sam Peters) non possono accedere: non hanno una password. Non è stata inviata alcuna e-mail o webhook per nulla negli esempi.

Sotto **Amministrazione → Importazioni → Progetti di esempio** puoi rimuoverli: i tre progetti con tutte le loro segnalazioni, e le persone di esempio (una persona che è ancora utilizzata altrove viene disattivata invece). Puoi aggiungerli nuovamente lì, fintanto che nessun altro progetto utilizza le chiavi `EX`, `TEST` o `PROC`.

### Donazione {#donation}

BuggyWuggy è un software open source, ma svilupparlo e supportarlo richiede tempo. Le organizzazioni possono supportarlo con un contributo annuale opzionale: una donazione, fatturata annualmente, che include un *codice di donazione* valido per quell'anno. Sotto il modulo di accesso, **Supporta lo sviluppo continuo di BuggyWuggy** indica se questa installazione supporta il progetto:

- *Non supporta ancora — Diventa un sostenitore di BuggyWuggy!* quando non è mai stato inserito alcun codice di donazione;
- *Sostenitore attivo — Grazie per il tuo supporto a BuggyWuggy!* mentre il codice di donazione è valido;
- *Supporto scaduto — Rinnova il tuo contributo annuale per continuare a supportare lo sviluppo di BuggyWuggy.* quando tutti i codici di donazione sono scaduti.

*Fai clic qui per ulteriori informazioni* spiega perché le donazioni sono importanti: il software open source riguarda la libertà, non il prezzo; persone reali lavorano su BuggyWuggy; e le donazioni mantengono il progetto in attività e pagano nuove funzionalità. Il collegamento *Richiedi una quotazione* porta, dopo l'accesso come amministratore, a **Amministrazione → Donazione** (le pagine di amministrazione mostrano la stessa richiesta mentre non c'è un codice di donazione valido):

- **Richiedi una quotazione**: scegli il paese (digita per cercare) e il numero di utenti (di default il numero di account attivi). La contribuzione suggerita è di 7 € per utente al mese nei Paesi Bassi, e altrove in proporzione al prezzo di un Big Mac lì (l'indice Big Mac di The Economist, incluso con BuggyWuggy, ultima indagine): 7 € × Big Mac nel paese / Big Mac nei Paesi Bassi, in valuta locale. Le pagine mostrano il totale annuale in valuta locale. Compila il nome dell'azienda, il nome del contatto, l'indirizzo e-mail e il numero di telefono (comincia con il prefisso del paese scelto) e scegli **Invia richiesta di quotazione e-mail**.
  BuggyWuggy invia la richiesta, con un unico *challenge*, a sales@buggywuggy.org attraverso il proprio server di posta. Quando la posta non è ancora configurata, la richiesta attende finché non lo è, e la pagina offre il testo da inviare da soli.
- **Inserisci il codice di donazione**: il codice che ricevi con la fattura risponde al challenge della tua richiesta. Una volta inserito, la pagina di accesso mostra questa installazione come sostenitore attivo finché il codice non scade, normalmente dopo un anno. Un mese prima, BuggyWuggy invia un'e-mail a sales@buggywuggy.org una volta, per discutere il rinnovo. BuggyWuggy conserva il codice: dimostra nelle e-mail di feedback che provengono da un'installazione sostenitrice. Un codice inserito prima che BuggyWuggy avesse il modulo di feedback non è stato conservato; **inserisci lo stesso codice nuovamente** per far funzionare **Aiuto → Invia feedback**.

Mentre un codice di donazione è valido, ogni utente può inviare feedback a feedback@buggywuggy.org con **Aiuto → Invia feedback** (vedi la guida utente). L'e-mail passa attraverso il proprio server di posta di BuggyWuggy, con Reply-To impostato sull'indirizzo e-mail dell'utente. Contiene il nome dell'utente, il nome utente e l'indirizzo e-mail, l'azienda della donazione, l'indirizzo e la versione di questa installazione, e il challenge e il codice di donazione, nel testo e negli header `X-BuggyWuggy-Donor-Challenge`
e `X-BuggyWuggy-Donor-Code`. L'header `X-BuggyWuggy-Feedback` è `compliment`, `bug` o
`feature`. L'account condiviso di una build di demo non può inviare feedback.

L'e-mail di richiesta contiene i dettagli che hai inserito, il prezzo e l'indirizzo di questa
installazione (`buggywuggy.base-url`).

L'esplicazione sulla pagina di accesso include il fumetto xkcd 2347 "Dependency" di Randall Munroe,
licenziato sotto CC BY-NC 2.5 e mostrato con quella attribuzione. Non fa parte di BuggyWuggy:
dopo il primo avvio, BuggyWuggy lo scarica una volta da imgs.xkcd.com in
`<data directory>/cache/xkcd/` e lo serve da solo, così i visitatori non contattano mai xkcd.com. Quando
lo scarico fallisce (nessun accesso a internet), lo tenta nuovamente una volta al giorno e la pagina mostra solo l'attribuzione nel frattempo. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` disattiva lo scarico.

### Automazione con l'API REST {#automating-with-the-rest-api}

Tutto ciò che è possibile fare nell'interfaccia web può essere fatto anche tramite l'API REST, ad esempio da
script. La documentazione interattiva dell'API è a `https://<your-server>/api/docs`; quando sei
loggato nello stesso browser, **Prova** utilizza la tua sessione. Le operazioni di amministrazione
si trovano a `/api/v1/admin/` (utenti, gruppi, permessi globali); la configurazione del progetto è a
`/api/v1/projects/{key}/` (componenti, versioni, ruoli).

Gli script e altri programmi si loggano con un **token API personale**. Ogni utente ne crea uno
proprio sotto **Profilo → Token API** (vedi la guida utente); un token funziona con i diritti di quell'utente,
quindi per un programma dàgli un utente proprio con solo le appartenenze necessarie. Invialo con
ogni richiesta:

```
curl -H "Authorization: Bearer bw_..." https://<your-server>/api/v1/myself
```

- Un token non necessita di un token CSRF e nessuna sessione, né di un secondo fattore: l'utente l'ha creato dopo un
  login completo. Può essere **solo lettura** e può avere un **ultimo giorno**.
- BuggyWuggy conserva solo l'hash SHA-256 di un token, e lo mostra una volta, quando viene creato.
- Un token smette di funzionare quando viene rimosso, dopo il suo ultimo giorno, e quando l'utente non è
  attivo. I token vengono creati e rimossi solo dopo un login nel browser, mai con un token.
- Gli amministratori vedono i token di un utente sulla pagina dell'utente sotto **Amministrazione → Utenti**,
  con la data in cui ciascuno è stato ultimamente utilizzato, e possono rimuoverli.
- Un token errato riceve 401, un token solo lettura che tenta di modificare qualcosa riceve 403.

### Webhooks {#webhooks}

Sotto **Amministrazione → Webhooks** gli amministratori creano webhooks: BuggyWuggy invia ciò che accade alle segnalazioni come JSON a un altro programma, ad esempio per mantenere un altro sistema aggiornato o per far sì che un programma agisca su nuove segnalazioni. Un webhook ha un URL (http o https), gli eventi che desidera (`issue.created`, `issue.changed`, `issue.commented`, `issue.deleted`), e tutti i progetti o solo alcuni.

- **L'invio.** `POST` con un corpo JSON (`"format": "buggywuggy-webhook/1"`): l'evento, quando,
  chi l'ha fatto (`actor`), la segnalazione come è dopo il cambiamento (chiave, URL, sommario, descrizione,
  tipo, stato, priorità, progetto, autore della segnalazione, assegnata a, `assigneeGroup` (`{id, name}` o null),
  date, `restricted`), e per `issue.changed` i
  campi modificati (`changes`, come nella cronologia), per `issue.commented` il commento (con
  `external` per i commenti che sono stati inviati a un mittente esterno, e `timeSpentMinutes`, null
  quando il commento non ha un orario). Un cambiamento dell'orario di un commento è un `issue.changed` con
  il campo `time_spent`. I tassi di costo e i costi non vengono mai inviati. Per una **segnalazione con accesso limitato** la
  segnalazione ha solo `id`, `key`, `url`, `status`, `project`, `restricted` e le sue date, `changes`
  solo i nomi dei campi modificati, e `comment` solo il suo `id`. **Invia un test** invia l'evento
  `ping`.
- **Intestazioni.** `X-BuggyWuggy-Event`, `X-BuggyWuggy-Delivery` (lo stesso per ogni tentativo di un
  invio: utilizzalo per saltare un ripetizione) e `X-BuggyWuggy-Signature: sha256=<hex>`, l'HMAC-SHA256
  del corpo con il segreto del webhook. Il segreto viene visualizzato una volta, quando viene creato il webhook o
  con **Nuovo segreto**; viene memorizzato crittografato con `data-dir/secrets/webhook.key` (tieni quel
  file con i backup della directory dei dati).
- **Consegna.** Gli eventi vengono messi in coda nello stesso transaction come il cambiamento, quindi niente viene perso al
  riavvio. Gli invii di un webhook vengono fatti uno dopo l'altro, nell'ordine. Un invio senza una risposta 2xx
  entro 10 secondi viene riprovato dopo 1, 2, 4, … minuti (al massimo un'ora tra
  i tentativi), 10 volte, e poi viene contato come fallito; il successivo procede. Un invio fallito può essere
  riprovato dal pagina del webhook, che mostra gli ultimi 50 invii con la loro risposta.
  Non vengono seguiti i reindirizzamenti. Gli invii inviati e falliti vengono rimossi dopo 30 giorni.
- **Chi.** Solo gli amministratori gestiscono i webhooks, perché un webhook invia il contenuto delle segnalazioni
  a qualsiasi indirizzo e può raggiungere server nella tua rete.

Impostazioni (file di configurazione o ambiente):

| Impostazione | Predefinito | |
|---|---|---|
| `buggywuggy.webhooks.timeout` | `10s` | quanto tempo attendere per una connessione e una risposta |
| `buggywuggy.webhooks.max-attempts` | `10` | tentativi prima che un invio venga contato come fallito |
| `buggywuggy.webhooks.poll-interval` | `5s` | quanto spesso vengono controllati gli invii in attesa |

### Gruppi, ruoli e permessi predefiniti {#default-groups-roles-and-permissions}

| Gruppo | Permessi globali |
|---|---|
| `administrators` | Amministra BuggyWuggy, crea progetti |
| `users` | Visualizza utenti (necessario per selezionare utenti nei filtri di ricerca) |

Ogni nuovo progetto riceve sette **ruoli del progetto**. Per default il gruppo `users` è nel ruolo
*Utenti* e il gruppo `administrators` è nel ruolo *Amministratori*:

| Ruolo del progetto | Cosa possono fare i membri |
|---|---|
| Utenti | Visualizza il progetto, crea segnalazioni, commenta, modifica e elimina i propri commenti |
| Sviluppatori | Tutto ciò che possono fare gli Utenti, più modificare, assegnare e trasferire le segnalazioni, essere assegnati a segnalazioni, collegare segnalazioni e gestire i watcher |
| Amministratori | Tutto, incluso eliminare segnalazioni, modificare e eliminare i commenti di chiunque, configurare il progetto, gestire il budget e i tassi di costo (*Direttore di bilancio*), visualizzare e limitare le segnalazioni con accesso limitato (*Visualizza segnalazioni con accesso limitato*), gestire i casi di prova (*Creatore di test*) e le definizioni dei processi (*Creatore di processi*) |
| Direttori di bilancio | Visualizza il progetto, essere assegnati a segnalazioni e trasferirle (per i passi del processo); *Direttore di bilancio* |
| Tester | Visualizza il progetto, crea segnalazioni, commenta, modifica i propri commenti, allega file, essere assegnati a segnalazioni e trasferirle; *Creatore di test* |
| Auditori | Visualizza il progetto; *Visualizza segnalazioni con accesso limitato* |
| Proprietari del processo | Visualizza il progetto, crea segnalazioni, commenta, modifica i propri commenti, essere assegnati a segnalazioni e trasferirle; *Creatore di processi* |

Gli ultimi quattro ruoli iniziano vuoti in ogni progetto: gli amministratori del progetto aggiungono persone a questi ruoli
sotto *Impostazioni del progetto → Persone e ruoli → Altri ruoli*. Gli amministratori di BuggyWuggy modificano cosa
i ruoli possono fare sotto **Amministrazione → Regime di autorizzazione**, e aggiungere, rinominare e eliminare ruoli
sotto **Amministrazione → Ruoli del progetto** (vedi la Guida all'utente, *Regime di autorizzazione*). Un
schema di autorizzazione appartiene ai progetti, non alle persone: lo schema dice quale ruolo ha quali
permessi, e ogni progetto dice chi ha quale ruolo. I progetti
possono utilizzare diversi schemi: copia uno schema, modificalo, e sceglielo nelle impostazioni dei
progetti che ne hanno bisogno. Uno schema mantiene sempre un detentore di *Amministra progetto*.

Il permesso del progetto *Direttore di bilancio* (`MANAGE_BUDGET`) decide chi visualizza e imposta il budget,
i tassi di costo e *Tempo richiesto* di un progetto. Non è parte dell'amministrazione globale:
un amministratore di BuggyWuggy che non è in un tale ruolo del progetto non vede i costi. Per
dare a qualcuno solo questo permesso, aggiungilo al ruolo *Direttori di bilancio* del progetto.

Il permesso del progetto *Visualizza segnalazioni con accesso limitato* (`VIEW_RESTRICTED_ISSUES`) permette a qualcuno di visualizzare ogni
segnalazione con accesso limitato del progetto e limitare le segnalazioni; vedi la Guida all'utente, *Segnalazioni con accesso limitato*.
Come *Direttore di bilancio*, non è parte dell'amministrazione globale; dalo aggiungendo qualcuno al
ruolo *Auditori* (o *Amministratori*) del progetto.

Il permesso del progetto *Creatore di test* (`MANAGE_TESTS`) permette a qualcuno di creare, modificare, archiviare e
eliminare i casi di prova del progetto; vedi la Guida all'utente, *Test*. Eseguire un test richiede solo
il permesso di creare segnalazioni. Viene anche dato attraverso il ruolo *Amministratori*.

Il permesso del progetto *Creatore di processi* (`MANAGE_PROCESSES`) permette a qualcuno di creare, modificare,
archiviare e eliminare le definizioni dei processi del progetto; vedi la Guida all'utente, *Processi*.
Avviare un processo richiede solo il permesso di creare segnalazioni. Viene dato attraverso il ruolo
*Amministratori*. Su **Amministrazione → Deliberazioni** si sceglie quali deliberazioni contano come completate
per un passo del processo (di default *Completato* e *Fissato*); qualsiasi altra deliberazione rifiuta il passo.
I passi in ritardo vengono controllati ogni minuto (impostazione `buggywuggy.processes.deadline-interval`); con
diverse istanze di BuggyWuggy su un'unica database, ogni passo si scalda una volta.

Nota che gli utenti normali possono vedere ogni progetto ma non possono lavorare sulle segnalazioni finché non li aggiungi
(o un gruppo) al ruolo *Sviluppatori* di un progetto. Per nascondere un progetto da tutti
tranne i suoi membri, rimuovi il gruppo `users` dal ruolo *Utenti* del progetto.

Le modifiche ai ruoli del progetto entrano in vigore immediatamente; gli utenti non devono riconnettersi.

## Backup e ripristino {#backup-and-restore}

BuggyWuggy conserva i propri dati in due luoghi, e un backup completo include entrambi:

- il **database PostgreSQL**: tutto tranne il contenuto dei file allegati;
- la **directory dati** (`BUGGYWUGGY_DATA_DIR`): i file allegati e le
  [chiavi per i segreti](#keys-for-secrets) in `secrets/` (a meno che non vengano fornite come variabili). La
  directory `cache` non deve essere copiata: BuggyWuggy scarica nuovamente il suo contenuto quando manca.

Le chiavi proteggono i segreti nel database: conserva i backup della directory `secrets` (o delle
variabili o Secret che contengono le chiavi) separatamente dai backup del database, dove puoi,
e leggibili solo da root.

### Database {#database}

Fai un backup con `pg_dump`. Produce uno snapshot coerente mentre BuggyWuggy continua a funzionare:

```sh
pg_dump --format=custom --file=buggywuggy-$(date +%F).dump \
        --host=localhost --username=buggywuggy buggywuggy
```

Ripristina in un database vuoto, con BuggyWuggy fermo:

```sh
sudo systemctl stop buggywuggy
sudo -u postgres psql -c "drop database buggywuggy"
sudo -u postgres psql -c "create database buggywuggy owner buggywuggy"
pg_restore --dbname=buggywuggy --host=localhost --username=buggywuggy --no-owner \
           buggywuggy-2026-11-11.dump
sudo systemctl start buggywuggy
```

### File di allegato {#attachment-files}

I file vengono archiviati sotto `<data directory>/attachments/` con nomi generati; il database
sa a quale file appartiene ogni allegato. I file vengono aggiunti o eliminati, mai
modificati, quindi una copia normale è sicura mentre BuggyWuggy è in esecuzione. Fai un backup del database **prima** e i
file subito dopo; quindi ogni allegato nel backup del database ha il suo file:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Ripristina i file nella directory dati prima di avviare BuggyWuggy, posseduti dall'utente
`buggywuggy`. I file che sono nella copia ma non più nel database non causano danni.

Testa regolarmente il tuo procedimento di ripristino.

### Dalla interfaccia web {#from-the-web-interface}

**Amministrazione → Backup** crea e ripristina un backup completo senza accesso al shell: per spostare
BuggyWuggy su un altro server, per creare una copia di test della produzione, o per tornare indietro dopo un errore.
Per i backup programmatori, continua a usare `pg_dump` e una copia della directory dei dati come sopra.

**Backup data** scarica `buggywuggy-<host>-<date>.zip` mentre BuggyWuggy continua a funzionare. Contiene:

- `database/<table>.copy`: ogni tabella, letta in uno snapshot coerente, nel formato `COPY` di PostgreSQL;
  BuggyWuggy non ha bisogno di `pg_dump` per questo. Le sessioni di login vengono escluse.
- `attachments/`: ogni file allegato di quel snapshot.
- `manifest.json`, scritto per ultimo: la versione di BuggyWuggy e del database, se è un'installazione demo,
  chi ha creato il backup e quando, un checksum SHA-256 di ogni altro file, e un
  hash SHA-256 di ogni [chiave per i segreti](#keys-for-secrets) (non le chiavi stesse). Un download
  che si interrompe non ha manifest e non può essere ripristinato.

Sotto il pulsante, *Chiavi per i segreti* elenca le tre chiavi (autenticazione a due fattori, webhook, server di IA)
e da dove provengono ciascuna: *Variabile ambiente*, *File (…_FILE)* o *Cartella dei segreti*,
con la variabile o il file. Le chiavi stesse non vengono mai mostrate e non sono nel backup: tienile al sicuro separatamente.

Il file zip contiene ogni hash della password, indirizzo e-mail e segnalazione con accesso limitato: tienilo
altrettanto sicuro del server.

**Ripristina i dati** chiede un tale zip e controlla tutto prima che cambi qualcosa: il formato,
ogni checksum, che il backup non sia di una versione più recente di BuggyWuggy (un backup di una versione
più vecchia viene aggiornato dalle migrazioni normali), che un backup demo vada a un'installazione demo e uno
normale a un'installazione normale, e che ci sia abbastanza spazio su disco. La pagina dice quindi cosa
contiene il backup e cosa succede all'autenticazione a due fattori e ai webhook:

- **Le stesse chiavi** (sempre quando ripristini sul server che ha creato il backup): tutti
  mantengono la propria autenticazione a due fattori, i webhook mantengono i propri segreti, e il server di IA
  mantiene la propria chiave API. Tutte sono come erano al momento del backup.
- **Altre chiavi** (un altro server): l'autenticazione a due fattori viene reimpostata (gli utenti la reimpostano
  al prossimo login), i webhook vengono disattivati senza un segreto, e la chiave API del server di IA
  viene rimossa (inseriscila nuovamente sotto **Amministrazione → Server di IA**; i backup di BuggyWuggy 3.2.3
  e versioni più vecchie non registrano questa chiave, e allora la chiave API viene conservata). Per evitare
  questo, dà al nuovo server le chiavi dell'antico prima del ripristino, con BuggyWuggy fermo: copia la directory `secrets`,
  o usa `secrets export` (vedi [Chiavi per i segreti](#keys-for-secrets)).

Dopo un ripristino, BuggyWuggy continua a controllare le proprie chiavi all'avvio, non quelle del backup.

Per confermare, digita `RESTORE` e la tua password (e il codice del tuo secondo fattore se ne hai
uno; gli amministratori che si loggano con single sign-on devono aver effettuato l'accesso al massimo 15 minuti fa).
Durante il ripristino ogni pagina mostra il suo progresso e l'API risponde 503; i lavori in background si sospendono.
BuggyWuggy carica il backup in uno schema separato `bw_restore`, lo aggiorna lì, estrae gli allegati accanto a quelli
correnti, e poi sostituisce tutti i dati in una transazione. Se qualcosa fallisce, i dati rimangono come erano.
Le mail, le notifiche e le chiamate webhook che erano ancora in attesa nel backup non vengono inviate.
Dopo, tutti vengono disconnessi e si loggano con gli account del backup.

Requisiti:

- l'utente del database può creare uno schema nel database (è il proprietario, come in
  [Preparazione del database](#preparing-the-database)); il controllo lo dice quando non può;
- spazio libero su disco nella directory dei dati per il zip caricato e gli allegati, che vengono
  estratti accanto ai correnti;
- un proxy inverso che permette il caricamento del zip: i template in
  [docs/reverse-proxy](../../reverse-proxy/) permettono qualsiasi dimensione e un'ora per `/api/v1/admin/restore`
  solo. Aggiorna la tua configurazione del proxy nello stesso modo.

Solo gli amministratori (*Amministra BuggyWuggy*) possono creare o ripristinare un backup. L'ultimo ripristino
viene mostrato sulla pagina e scritto nei log del server.

## Aggiornamento {#upgrading}

1. Fai un backup (vedi sopra).
2. Costruisci o scarica la nuova `buggywuggy.jar`.
3. Ferma BuggyWuggy, sostituisci il jar e riavviallo.

Una nuova versione può avere nuove impostazioni. Il tuo file di configurazione non viene mai modificato; per vedere tutte le impostazioni della nuova versione, stampa il modello con
`java -jar buggywuggy.jar config-template` e confrontalo.

Le modifiche al database vengono applicate automaticamente all'avvio e vengono registrate nella tabella
`flyway_schema_history`. Non tornare indietro a un jar più vecchio dopo un aggiornamento che ha modificato il
database; ripristina invece il backup.

### Dalla 1.x alla 2.0 {#from-1x-to-20}

La versione 2.0 aggiunge il tracciamento del tempo, i gruppi di assegnazione, le segnalazioni con accesso limitato, i test e i processi (vedi le
[release notes](../../release-notes-2.0.md)). L'aggiornamento è lo stesso di qualsiasi altro: fai un backup,
sostituisci il jar, avvialo. Un database 1.x prima riceve le migrazioni della sua versione 1.x, e
poi quelle di 2.0 (V100 a V109), che:

- danno al ruolo *Amministratori* i nuovi permessi del progetto *Direttore di bilancio*, *Visualizza segnalazioni limitate*, *Creatore di test* e *Creatore di processi*, in ogni schema di permesso;
- aggiungono i ruoli vuoti *Direttori di bilancio*, *Testatori*, *Auditori* e *Proprietari di processi* con i loro permessi in ogni schema (un ruolo con un nome simile che esiste già viene mantenuto); nel
  schema di permesso predefinito *Direttori di bilancio*, *Testatori* e *Proprietari di processi* possono anche essere
  assegnati segnalazioni e trasferirle, in modo da poter eseguire i passi del processo assegnati al loro ruolo;
- aggiungono i tipi di segnalazione *Test* e *Processo* dopo *Funzionalità*;
- segnano le risoluzioni *Fissato* e *Fatto* come *conta come completato* (vedi **Amministrazione →
  Risoluzioni**);
- lasciano ogni segnalazione esistente come era: non limitata, non in nessuna coda di gruppo, senza tempo.

Non è necessario altro: non ci sono nuove impostazioni obbligatorie, e l'interfaccia web e i modelli di posta di 2.0 vengono inclusi nel jar. I modelli di posta che hai modificato personalmente vengono mantenuti; i tre nuovi modelli per i processi iniziano con il testo del jar. Torna indietro alla 1.x solo ripristinando il backup.

### Deployment automatico su un server di test {#automatic-deployment-to-a-test-server}

Il flusso di lavoro CI (`.forgejo/workflows/ci.yml`) può installare ogni build riuscita di `main` su
un server di test: dopo il lavoro `build`, il lavoro `deploy-test` copia il jar via SSH e lo esegue
[`deploy/buggywuggy-deploy`](../../../deploy/buggywuggy-deploy) sul server con sudo. Questo script:

1. crea un backup del database con `pg_dump` in `/var/backups/buggywuggy/` (leggibile
   solo da root; vengono conservati gli ultimi 10). Se il backup fallisce, si ferma: niente viene installato e la
   versione in esecuzione continua a funzionare;
2. installa il jar come `/opt/buggywuggy/buggywuggy.jar`, mantenendo il vecchio come
   `buggywuggy.jar.previous`;
3. riavvia il servizio e attende fino a tre minuti finché `/actuator/health` segnala `UP`.
   Se non lo fa, rimette il jar precedente, riavvia nuovamente, nomina il backup del passo 1
   e il lavoro fallisce.

I dati sul server di test vengono mantenuti: una nuova versione applica solo le migrazioni del database, come
in qualsiasi [aggiornamento](#upgrading). Queste migrazioni non vengono annullate quando il jar precedente viene
rimesso. Se la versione precedente non parte più dopo un deploy fallito, ripristina il
backup che il log del lavoro indica (vedi [Database](#database), con il dump da
`/var/backups/buggywuggy/`).

**Il server di test.** Installa BuggyWuggy come descritto sopra (Java 25, PostgreSQL,
[service systemd](#running-as-a-service-systemd), opzionalmente un
[proxy inverso](#https-with-a-reverse-proxy)), `curl` e `pg_dump` (pacchetto
`postgresql-client`, almeno la versione del server del database; è incluso nel
pacchetto `postgresql`). Poi crea un utente per i deploy che possa eseguire solo lo script di deploy come root:

```sh
sudo useradd --create-home --shell /bin/bash deploy
sudo install -m 755 -o root -g root deploy/buggywuggy-deploy /usr/local/sbin/buggywuggy-deploy
echo 'deploy ALL=(root) NOPASSWD: /usr/local/sbin/buggywuggy-deploy' \
  | sudo install -m 440 -o root -g root /dev/stdin /etc/sudoers.d/buggywuggy-deploy
sudo visudo -cf /etc/sudoers.d/buggywuggy-deploy
```

Lo script legge la porta e le impostazioni del database (`BUGGYWUGGY_PORT`, `BUGGYWUGGY_DB_URL`,
`BUGGYWUGGY_DB_USER`, `BUGGYWUGGY_DB_PASSWORD`) da `/etc/buggywuggy/buggywuggy.env`; legge
quel file, ma non lo esegue. Il servizio, i percorsi e il numero di backup da mantenere sono in
alto nello script.

**Una chiave SSH per il flusso di lavoro.** Crea una coppia di chiavi senza passphrase, solo per questo scopo, e permettila all'utente `deploy` sul server di test:

```sh
ssh-keygen -t ed25519 -N '' -C 'buggywuggy ci deploy' -f deploy_key
sudo install -d -m 700 -o deploy -g deploy ~deploy/.ssh
sudo install -m 600 -o deploy -g deploy deploy_key.pub ~deploy/.ssh/authorized_keys
ssh-keyscan TEST-SERVER > known_hosts    # check the fingerprint with ssh-keygen -lf known_hosts
```

**Forgejo.** Nelle impostazioni del repository, sotto *Actions*:

| Tipo | Nome | Valore |
|---|---|---|
| Variabile | `DEPLOY_HOST` | Il nome host del server di test. Senza di esso il lavoro `deploy-test` viene saltato. |
| Variabile | `DEPLOY_USER` | Opzionale; predefinito `deploy`. |
| Segreto | `DEPLOY_SSH_KEY` | Il contenuto di `deploy_key` (la chiave privata). |
| Segreto | `DEPLOY_KNOWN_HOSTS` | Il contenuto di `known_hosts`: il lavoro si connette solo a un server con questa chiave host. |

Poi elimina il locale `deploy_key`. Il runner di Forgejo deve essere in grado di raggiungere il server di test
sulla porta 22. Il lavoro viene eseguito solo sui push a `main`; le richieste di pull e altre branch vengono costruite e testate, ma non deployate.

## Monitoraggio {#monitoring}

| URL | Scopo |
|---|---|
| `/actuator/health` | Restituisce `{"status":"UP"}` quando l'applicazione e il suo database sono sani. Utilizzalo per i load balancer e il monitoraggio. |
| `/actuator/info` | Informazioni di base sull'applicazione. |
| `/api/docs` | Documentazione interattiva dell'API. |
| `/api/openapi` | La descrizione OpenAPI dell'API REST, per generare client API. |

L'applicazione registra su standard output. Con systemd, visualizzalo con `journalctl -u buggywuggy`.

## Risoluzione dei problemi {#troubleshooting}

**L'applicazione non parte: "Connection refused" o "password authentication failed".**
Controlla `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` e `BUGGYWUGGY_DB_PASSWORD`, e controlla che
PostgreSQL accetti connessioni da questo host (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Abilita l'estensione una volta come superutente (vedi [Preparing the database](#preparing-the-database))
e ripartire.

**"BuggyWuggy non è partita: manca o è errata una chiave per i segreti nel database".**
Una chiave che ha crittografato i segreti nel database è andata persa, o è stata fornita un'altra chiave (ad esempio
dopo un trasferimento su nuovi hardware o su Kubernetes, o una directory dei dati persa). Reinstaura la chiave originale;
il messaggio indica la variabile e il file che ha cercato. Non permettere a BuggyWuggy di crearne una
nuova: vedi [Keys for secrets](#keys-for-secrets), anche per ciò da fare quando la chiave è veramente
persa.

**"Non esiste una chiave … BUGGYWUGGY_SECRETS_GENERATE è falso".**
Un'installazione nuova senza chiavi: genera quelle con `java -jar buggywuggy.jar secrets generate`
e forniscile come descritto in [Keys for secrets](#keys-for-secrets).

**Non arrivano e-mail.**
Apri **Amministrazione → E-mail**. Se dice che l'invio delle e-mail non è configurato, imposta
`buggywuggy.mail.host` e riavvia. Altrimenti usa **Invia e-mail di prova**: un messaggio di errore dal
server delle e-mail viene mostrato subito. Le e-mail che hanno fallito ripetutamente vengono elencate con il loro errore e
possono essere inviate di nuovo. Controlla anche che gli utenti abbiano un indirizzo e-mail, non abbiano disattivato le notifiche
nel loro profilo, e ricorda che le e-mail vengono unite e inviate dopo un minuto di inattività.

**Il log dice "a template could not be written".**
BuggyWuggy non ha trovato un file di configurazione e non può crearne uno nella posizione indicata nel messaggio.
Questo non è dannoso: parte con le impostazioni predefinite e le variabili d'ambiente. Crea tu stesso il file con `java -jar buggywuggy.jar config-template`, vedi
[File di configurazione](#configuration-file).

**Le mie modifiche nel file di configurazione non hanno effetto.**
Controlla su **Amministrazione → E-mail** quale file di configurazione viene utilizzato, che hai rimosso il `#`
davanti all'impostazione *e* davanti alle chiavi sopra, che l'indentazione non è cambiata,
e che hai riavviato BuggyWuggy. Controlla anche che l'impostazione non sia impostata come variabile d'ambiente
anche (per systemd in `/etc/buggywuggy/buggywuggy.env`).

**Un import fallisce con "The server refused the access token" o "may not read".**
Il token è errato, scaduto o manca l'accesso in lettura ai repository o alle segnalazioni. Crea uno nuovo in
Forgejo sotto *Impostazioni → Applicazioni*, su GitHub sotto *Impostazioni → Developer settings*, o in
GitLab sotto *Preferenze → Access tokens* (ambito `read_api`). Per Jira Cloud, inserisci
l'indirizzo e-mail del conto che possiede il token API; per un token di accesso personale di Jira, lascia
vuoto l'username. Redmine ignora le chiavi API, e gli username e password, finché un amministratore non attiva
*Enable REST web service* (*Amministrazione → Impostazioni → API*). Trac risponde "No XML-RPC
interface" quando il plugin TracXMLRPC è mancante o disattivato, e "may not read" quando
l'utente non ha il permesso XML_RPC. Per un
repository privato l'utente del token deve poter vedere il repository; per un'organizzazione GitHub che lo richiede, il
token deve essere approvato (o autorizzato con SSO) dall'organizzazione.

**Un import sembra bloccarsi.**
Guarda la riga di stato: probabilmente attende il limite di velocità del source, e dice fino a
quando. Gli import di GitHub attendono al massimo un'ora alla volta. Il log sulla pagina dell'import, o
`journalctl -u buggywuggy`, mostra cosa ha fatto l'ultima volta.

**Gli allegati di un import da GitHub non sono stati copiati.**
GitHub fornisce i file solo dei repository privati a un browser connesso. I testi mantengono i collegamenti ai file originali; il log elenca ogni file che non è stato copiato.

**Un import è "Interruppto".**
BuggyWuggy è stato fermato mentre l'import era in corso. Usa **Ripeti**: ciò che è già stato importato viene saltato.

**Ho perso il token di configurazione.**
Riavvia BuggyWuggy. Finché non è stato creato un amministratore, un nuovo token viene scritto nel
log ad ogni avvio. Oppure imposta `BUGGYWUGGY_SETUP_TOKEN`.

**L'accesso funziona, ma ogni modifica fallisce con "403 Forbidden".**
Il browser deve inviare di nuovo il cookie `XSRF-TOKEN` come header. Questo fallisce quando un proxy elimina i cookie o gli header, o quando BuggyWuggy è raggiungibile tramite diversi nomi host. Assicurati che gli utenti usino sempre un URL, e che il proxy passi i cookie invariati.

**Gli utenti vengono disconnessi immediatamente dietro HTTPS, o non possono accedere su HTTP normale.**
`BUGGYWUGGY_SECURE_COOKIES=true` funziona solo su HTTPS. Usa `false` per installazioni di test su HTTP normale.

**"Too many failed login attempts".**
Aspetta 15 minuti, o fai in modo che un amministratore reimposti la password.
