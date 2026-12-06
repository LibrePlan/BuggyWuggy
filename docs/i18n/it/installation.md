<!-- source: installation.md 52a4bc3a9d4e690f4e0615386253c05054c60816 machine -->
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
   - [Costruisci da fonte](#building-from-source)
5. [Configurazione](#configuration)
   - [Archiviazione degli allegati](#attachment-storage)
     - [Spostare gli allegati manualmente](#moving-attachments-by-hand)
   - [E-mail](#e-mail)
   - [Segnalazioni da e-mail](#issues-from-e-mail)
   - [Autenticazione a due fattori](#two-factor-login)
   - [Chiavi per segreti](#keys-for-secrets)
   - [Segnale singolo](#single-sign-on)
6. [Esecuzione di BuggyWuggy](#running-buggywuggy)
7. [Configurazione iniziale](#first-time-setup)
8. [Esecuzione come servizio (systemd)](#running-as-a-service-systemd)
9. [HTTPS con un proxy inverso](#https-with-a-reverse-proxy)
10. [Esecuzione in un contenitore](#running-in-a-container)
    - [Esecuzione su Kubernetes](#running-on-kubernetes)
11. [Amministrazione](#administration)
    - [Archiviazione](#storage)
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
| `BUGGYWUGGY_SESSION_TIMEOUT` | `8h` | Quanto tempo rimane valida un'identità inattiva, ad esempio `30m`, `8h`, `7d`. |
| `BUGGYWUGGY_SECURE_COOKIES` | `false` | Imposta su `true` quando gli utenti raggiungono BuggyWuggy tramite HTTPS (consigliato). La cookie di sessione viene quindi inviata solo tramite HTTPS. |
| `BUGGYWUGGY_SETUP_TOKEN` | *(random, scritto nei log)* | Token fisso per l'installazione iniziale. Utile per installazioni automatizzate. |
| `BUGGYWUGGY_DATA_DIR` | `data` (relativo alla directory di lavoro) | Directory per i file allegati (a meno che non siano [archiviati in S3](#attachment-storage)), i backup caricati e, a meno che non siano specificati diversamente, le [chiavi per i segreti](#keys-for-secrets). Viene creata se necessario e deve essere scrivibile da BuggyWuggy. Usa un percorso assoluto in produzione, ad esempio `/var/lib/buggywuggy`. |
| `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | Dove vengono archiviati i file allegati: `file` (nella directory dati) o `s3` (in un'archiviazione oggetti compatibile con S3); vedi [Storage degli allegati](#attachment-storage). |
| `BUGGYWUGGY_MAX_ATTACHMENT_SIZE` | `50MB` | File più grande che può essere allegato, ad esempio `10MB`, `1GB`. |
| `BUGGYWUGGY_MAX_UPLOAD_SIZE` | `200MB` | Dimensione totale massima dei file in un'unica caricamento. |
| `BUGGYWUGGY_SOURCE_URL` | `https://github.com/libreplan/buggywuggy` | Dove gli utenti ottengono il codice sorgente, visualizzato sotto Aiuto → Informazioni. L'AGPL richiede di offrire il codice della versione che si esegue: puntalo al tuo repository se hai modificato BuggyWuggy. |
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | Il numero massimo di segnalazioni che una lista di segnalazioni in formato PDF o ODT può avere; vedi [Rapporti](#reports). |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | Il numero massimo di voci di tempo che un rapporto di tempo può avere. |
| `BUGGYWUGGY_SSO_PASSWORD_LOGIN` | `all` | Con l'autenticazione unica: chi può accedere con una password (`all`, `system-admins`, `none`); vedi [Autenticazione unica](#single-sign-on). |
| `BUGGYWUGGY_TWO_FACTOR` | `false` | `true`: ogni utente si autentica con un codice da un'applicazione autenticatore oltre alla password; vedi [Autenticazione a due fattori](#two-factor-login). |
| `BUGGYWUGGY_TWO_FACTOR_ISSUER` | `BuggyWuggy` | Il nome che le app autenticatore mostrano con il codice, ad esempio `BuggyWuggy ACME` quando gli utenti hanno diverse installazioni. |
| `BUGGYWUGGY_TWO_FACTOR_KEY`, `BUGGYWUGGY_WEBHOOK_KEY`, `BUGGYWUGGY_AI_SERVER_KEY`, `BUGGYWUGGY_STORAGE_KEY` | *(i file in `<data directory>/secrets/`)* | Le chiavi per i segreti nel database, in Base64; vedi [Chiavi per i segreti](#keys-for-secrets). |
| `BUGGYWUGGY_SECRETS_GENERATE` | `true` | Crea una chiave mancante per i segreti quando non si perde nulla (nuova installazione). Imposta su `false` dove il disco non è conservato, ad esempio su [Kubernetes](#running-on-kubernetes); BuggyWuggy non avvia senza le chiavi. |
| `BUGGYWUGGY_CONFIG_GENERATE` | `true` | Scrivi un [modello del file di configurazione](#configuration-file) alla prima avvio quando non esiste. Imposta su `false` nei contenitori. |
| `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD` | `true` | Scarica il fumetto xkcd del testo della donazione sulla pagina di accesso una volta da imgs.xkcd.com (vedi [Donazione](#donation)). `false`: BuggyWuggy non contatta mai xkcd.com, e la pagina di accesso mostra solo l'attribuzione del fumetto. |
| `BUGGYWUGGY_DONATION_SITE` | `https://donate.buggywuggy.org` | Il sito di donazione: il suo `/start` passa il browser a Open Collective, e `/codes/<reference>` tiene i codici di donazione firmati (vedi [Donazione](#donation)). |
| `BUGGYWUGGY_DONATION_CODE_FETCH` | `true` | Recupera il codice di donazione di una donazione avviata da un amministratore direttamente dal sito di donazione. `false`: BuggyWuggy non contatta mai il sito di donazione; inserisci il codice manualmente. |
| `BUGGYWUGGY_SUPPORT_ADDRESS` | `sales@coderial.com` | Dove **Aiuto → Supporto e formazione** invia le richieste per i servizi pagati e la formazione (Coderial BV). |

**Valori da file (`_FILE`).** Ogni variabile `BUGGYWUGGY_…` può essere anche fornita con lo stesso nome ma con `_FILE`: il percorso di un file che contiene il valore, ad esempio un segreto montato in Kubernetes o
Docker. Ad esempio `BUGGYWUGGY_DB_PASSWORD_FILE=/run/secrets/db-password`. Una riga
di interruzione alla fine del file viene ignorata. Questo mantiene le password fuori dall'ambiente del
processo e fuori da `docker inspect`. Quando entrambi `BUGGYWUGGY_X` e `BUGGYWUGGY_X_FILE` sono impostati,
viene utilizzato `BUGGYWUGGY_X` e il log avvisa; un `_FILE` che non può essere letto blocca BuggyWuggy al
avvio. (Funziona anche il proprio `spring.config.import=configtree:/run/secrets/` di Spring Boot.)

Poiché BuggyWuggy è un'applicazione Spring Boot, qualsiasi impostazione standard di Spring Boot può essere anche fornita come variabile ambiente. Una che è utile dietro un proxy inverso:

| Variabile | Valore consigliato | Descrizione |
|---|---|---|
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | Fidati degli header `X-Forwarded-*` del tuo proxy inverso, in modo che l'applicazione conosca lo schema originale (HTTPS) e l'host. Imposta questo solo quando BuggyWuggy può essere raggiunta **solo** tramite il proxy. |

La protezione dell'accesso è integrata: dopo 5 tentativi di accesso falliti per lo stesso nome utente provenienti dallo
stesso indirizzo, ulteriori tentativi vengono rifiutati per 15 minuti, così come tutti gli accessi da un
indirizzo con 50 tentativi falliti per qualsiasi nome utente (impostazioni `buggywuggy.security.login-throttle.*`).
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

### Archiviazione degli allegati {#attachment-storage}

Per default, i file allegati vengono archiviati nella directory dati, sotto `attachments/`. Possono
essere archiviati in un bucket di un object store compatibile con S3: AWS S3, o un altro servizio
con l'API S3, autohostato o no (i test vengono eseguiti su
[Garage](https://garagehq.deuxfleurs.fr)). Usa l'archiviazione object quando il server non ha
un disco persistente (una piattaforma container), o per tenere allegati di grandi dimensioni lontano dal
disco del server. Il database rimane in PostgreSQL in ogni caso.

| Impostazione | Variabile ambiente | Default | Descrizione |
|---|---|---|---|
| `buggywuggy.attachment-storage.type` | `BUGGYWUGGY_ATTACHMENT_STORAGE` | `file` | `file`: in `<data directory>/attachments/`. `s3`: nel bucket sotto. |
| `buggywuggy.attachment-storage.s3.bucket` | `BUGGYWUGGY_S3_BUCKET` | *(nessuno)* | Il bucket. Deve esistere; BuggyWuggy non lo crea. |
| `buggywuggy.attachment-storage.s3.prefix` | `BUGGYWUGGY_S3_PREFIX` | `attachments/` | Metti davanti a ogni nome dell'oggetto, in modo che il bucket possa contenere anche altre cose. Può essere vuoto. |
| `buggywuggy.attachment-storage.s3.endpoint` | `BUGGYWUGGY_S3_ENDPOINT` | *(AWS S3)* | L'indirizzo di un servizio compatibile con S3, ad esempio `https://s3.example.org`. |
| `buggywuggy.attachment-storage.s3.region` | `BUGGYWUGGY_S3_REGION` | *(vedi di seguito)* | La regione, ad esempio `eu-central-1`. I servizi autohostati hanno generalmente un nome fisso, ad esempio `garage` per Garage. |
| `buggywuggy.attachment-storage.s3.path-style-access` | `BUGGYWUGGY_S3_PATH_STYLE_ACCESS` | `false` | `true`: indica il bucket come `<endpoint>/<bucket>` invece di `<bucket>.<endpoint>`. La maggior parte dei servizi autohostati richiede `true`. |
| `buggywuggy.attachment-storage.s3.access-key-id` | `BUGGYWUGGY_S3_ACCESS_KEY_ID` | *(vedi di seguito)* | La chiave di accesso. |
| `buggywuggy.attachment-storage.s3.secret-access-key` | `BUGGYWUGGY_S3_SECRET_ACCESS_KEY` | *(vedi di seguito)* | Il segreto della chiave di accesso. Meglio fornito come file con `BUGGYWUGGY_S3_SECRET_ACCESS_KEY_FILE` (vedi [Configurazione](#configuration)). |
| `buggywuggy.backup.s3-prefix` | `BUGGYWUGGY_S3_RESTORE_PREFIX` | `restore/` | Dove un backup caricato attende finché non viene ripristinato, nello stesso bucket; vedi [Dall'interfaccia web](#from-the-web-interface). |

Le impostazioni lasciate vuote si riconoscono ai valori predefiniti del SDK AWS, quindi le variabili ambiente standard funzionano altrettanto bene: `AWS_ACCESS_KEY_ID` e `AWS_SECRET_ACCESS_KEY`,
`AWS_REGION`, e `AWS_ENDPOINT_URL_S3` (o `AWS_ENDPOINT_URL`) per l'endpoint. Senza
credenziali nelle impostazioni o nell'ambiente, il SDK prova anche il profilo AWS
(`~/.aws/credentials`) e il ruolo di un'istanza EC2, task ECS o pod EKS. Senza una regione
da nessuna parte, viene usata `us-east-1`.

Per AWS S3, con le credenziali di un ruolo di istanza:

```yaml
buggywuggy:
  attachment-storage:
    type: s3
    s3:
      bucket: acme-buggywuggy
      region: eu-central-1
```

Per un servizio autohostato:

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

BuggyWuggy verifica all'avvio che possa raggiungere il bucket con queste impostazioni, e si ferma con
un messaggio che indica cosa non va quando non riesce (nessun tale bucket, accesso negato, regione errata).

**Dall'interfaccia web.** Le impostazioni S3 possono essere inserite anche sotto
**Amministrazione → Archiviazione**, e gli allegati spostati lì dalla directory dati (e
indietro) mentre BuggyWuggy continua a funzionare; vedi [Archiviazione](#storage). Un'impostazione fornita nel
file di configurazione o come variabile ambiente ha la precedenza sulla pagina, e quando
`buggywuggy.attachment-storage.type` (`BUGGYWUGGY_ATTACHMENT_STORAGE`) è impostata, la pagina non
sposta gli allegati: in tal caso spostali [manualmente](#moving-attachments-by-hand).

**Il bucket.** Tienilo privato: BuggyWuggy serve ogni file direttamente, dopo aver verificato che
l'utente possa vedere la segnalazione. La chiave di accesso deve avere questi permessi sul bucket (in termini di IAM AWS): `s3:ListBucket` (per il controllo all'avvio; senza di essa un file mancante legge come "accesso negato" invece che "non trovato"), e `s3:GetObject`, `s3:PutObject`, `s3:DeleteObject` e
`s3:AbortMultipartUpload` sugli oggetti sotto il prefisso. I file più grandi di 8 MB vengono caricati
in parti; quando un caricamento si interrompe, BuggyWuggy lo annulla, ma una regola di ciclo di vita che elimina i caricamenti incompleti dopo un giorno o così è un buon rimedio contro i residui dopo un
crash.

**La directory dati è comunque necessaria** con l'archiviazione object, per le
[chiavi per i segreti](#keys-for-secrets) in `secrets/` a meno che non siano fornite come variabili, e come
una cache. Su una piattaforma senza disco persistente, fornisci le chiavi come variabili (vedi
[Running on Kubernetes](#running-on-kubernetes)).

#### Spostare gli allegati manualmente {#moving-attachments-by-hand}

Quando il tipo di archiviazione è impostato nel file di configurazione o nell'ambiente (come in Kubernetes),
o per spostarli in un altro bucket: gli oggetti hanno gli stessi nomi dei file sotto
`<data directory>/attachments/` (`<prefix><xx>/<key>`), quindi una copia è sufficiente. Ferma
BuggyWuggy, copia i file, cambia l'impostazione e riavviala, ad esempio:

```sh
sudo systemctl stop buggywuggy
aws s3 sync /var/lib/buggywuggy/attachments/ s3://acme-buggywuggy/attachments/
# set BUGGYWUGGY_ATTACHMENT_STORAGE=s3 and the bucket settings, then:
sudo systemctl start buggywuggy
```

Aggiungi `--endpoint-url https://s3.example.org` per un servizio diverso da AWS S3 (`rclone sync`
funziona ugualmente). Lo spostamento inverso funziona allo stesso modo, nell'altro verso. Poi esegui **Verifica gli
allegati** sotto **Amministrazione → Archiviazione**: elenca ogni allegato che manca nel
nuovo posto. Alternativamente, fai un [backup](#from-the-web-interface) prima di passare e
ripristinalo successivamente.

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

Alcuni segreti vengono conservati crittografati nel database (AES-256-GCM), in modo che una copia del database, ad esempio un backup, non li rivelasse. Ogni tipo ha la propria chiave di 32 byte casuali:

| Chiave | Crittografa | Variabile | File in `<data directory>/secrets/` |
|---|---|---|---|
| Autenticazione a due fattori | I segreti di [autenticazione a due fattori](#two-factor-login) | `BUGGYWUGGY_TWO_FACTOR_KEY` | `two-factor.key` |
| Webhook | I segreti che firmano le chiamate [webhook](#webhooks) | `BUGGYWUGGY_WEBHOOK_KEY` | `webhook.key` |
| Server AI | La chiave API del server AI | `BUGGYWUGGY_AI_SERVER_KEY` | `ai-server.key` |
| Archiviazione | Il set di segreti S3 sotto [Amministrazione → Archiviazione](#storage) | `BUGGYWUGGY_STORAGE_KEY` | `storage.key` |
| Import | Il token di una [migrazione del server](#a-whole-server), mentre è conservato | `BUGGYWUGGY_IMPORT_KEY` | `import.key` |

BuggyWuggy prende ogni chiave dal primo di questi posti che la ha:

1. la variabile, con la chiave in Base64 (44 caratteri);
2. la variabile con `_FILE`, ad esempio `BUGGYWUGGY_TWO_FACTOR_KEY_FILE`: il percorso di un file con
   la chiave, che può essere i 32 byte stessi o testo in Base64;
3. il file in `<data directory>/secrets/`.

Un valore che è impostato ma non utilizzabile (nessun Base64, non 32 byte, un file non leggibile) blocca
BuggyWuggy all'avvio; non torna mai al posto successivo. **Amministrazione → Backup**
mostra da dove proviene ogni chiave, mai la chiave stessa.

**Una nuova installazione** ottiene le sue chiavi in `<data directory>/secrets/` al primo avvio,
leggibili solo per l'utente BuggyWuggy. Con `BUGGYWUGGY_SECRETS_GENERATE=false` non lo fa:
in quel caso le chiavi devono essere fornite, e BuggyWuggy non avvia senza di esse. Le chiavi di archiviazione e
import sono l'eccezione: arrivano in seguito, quindi senza di esse BuggyWuggy avvia comunque (un'installazione che aggiorna con tre chiavi continua a funzionare). Senza la chiave di archiviazione solo il segreto S3 non può essere impostato sulla pagina **Amministrazione → Archiviazione**; fornisci il segreto come
`BUGGYWUGGY_S3_SECRET_ACCESS_KEY`, oppure aggiungi la chiave. Senza la chiave di importazione il token di una
migrazione del server è conservato solo in memoria, quindi ti verrà richiesto nuovamente dopo un riavvio.

**Una chiave mancante o cambiata blocca BuggyWuggy.** BuggyWuggy registra un'impronta digitale (SHA-256) di
ogni chiave nel database. Quando una chiave è successivamente mancante o diversa, o quando il database conserva segreti ma la chiave che li ha crittografati è sparita, BuggyWuggy non avvia, e il log indica
quali chiavi e dove ha cercato. Non crea mai una nuova chiave in quel caso: i segreti crittografati
con l'antica sarebbero persi. Restituisce la chiave originale (da un backup della cartella `secrets`
o del Kubernetes Secret). Solo quando è veramente persa: rimuovi i segreti che ha crittografato e l'impronta digitale registrata, e ricomincia, ad esempio per la chiave di autenticazione a due fattori:

```sql
delete from user_recovery_code;
delete from user_two_factor;
delete from application_setting where key = 'secrets.keys';
```

(per la chiave webhook: `update webhook set active = false, secret_encrypted = ''::bytea;` e
fornisci a ogni webhook un nuovo segreto; per la chiave del server AI: `delete from application_setting where
key = 'ai-server.api-key';` e reinserisci la chiave API; per la chiave di archiviazione: `delete from
application_setting where key = 'storage.s3.secret';` e reinserisci il segreto S3; per la chiave di importazione: `update import_migration set token_encrypted = null;` e reinserisci i token delle
migrazioni del server in corso).

**Generare le chiavi** senza avviare BuggyWuggy, ad esempio per Kubernetes:

```sh
java -jar buggywuggy.jar secrets generate --out bw-secrets/
java -jar buggywuggy.jar secrets generate --format env
```

La prima scrive `two-factor.key`, `webhook.key`, `ai-server.key`, `storage.key` e `import.key` in `bw-secrets/`
(mai sovrascrivendo un file); la seconda stampa `BUGGYWUGGY_TWO_FACTOR_KEY=…` righe invece.

**Spostare un'installazione** in un altro posto, ad esempio Kubernetes, senza perdere i login a due fattori, i segreti webhook e la chiave API del server AI: sull'antico server, come utente BuggyWuggy
e con il suo ambiente, stampa le chiavi che utilizza ora:

```sh
java -jar buggywuggy.jar secrets export --format env --data-dir /var/lib/buggywuggy
java -jar buggywuggy.jar secrets export --out bw-secrets/ --data-dir /var/lib/buggywuggy
```

Mantieni le chiavi separate dai backup del database, leggibili solo da chi gestisce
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

## Esecuzione in un contenitore {#running-in-a-container}

Ogni rilascio viene pubblicato come immagine del contenitore per amd64 e arm64:

```sh
docker pull ghcr.io/libreplan/buggywuggy:3.11
```

| Tag | Punti a |
|---|---|
| `3.11.0` | Esattamente quel rilascio. Usa questo per la produzione, e cambialo di proposito per aggiornare. |
| `3.11` | L'ultimo rilascio di 3.11: solo correzioni di bug. |
| `3` | L'ultimo rilascio di 3. |
| `latest` | L'ultimo rilascio. |

L'immagine contiene il jar del rilascio (`/opt/buggywuggy/buggywuggy.jar`) su Eclipse Temurin
25 (JRE), viene eseguita come utente non privilegiato (uid 10001, gruppo 0), ascolta sulla porta 8080, e mantiene i propri
dati in `/var/lib/buggywuggy` (`BUGGYWUGGY_DATA_DIR`, un volume). Non scrive alcun modello di configurazione
: configurala con [variabili di ambiente](#configuration), e le password con
`_FILE` da un segreto montato. L'heap Java è al massimo il 75% del limite di memoria del contenitore.
La sua origine è [`container/Dockerfile`](../../../container/Dockerfile); `scripts/build-image.sh`
costruisce la stessa immagine da un jar dei propri.

Un avvio rapido con Docker, con PostgreSQL in un altro contenitore:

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

Il log mostra il token di configurazione per l' [impostazione iniziale](#first-time-setup) a
`http://localhost:8080`. Il volume `buggywuggy-data` contiene gli allegati e le
[chiavi per i segreti](#keys-for-secrets): tienilo, e fai un backup con il database. I comandi di
BuggyWuggy vengono eseguiti nell'immagine, ad esempio
`docker run --rm ghcr.io/libreplan/buggywuggy:3.11 secrets generate --format env`.

### Esecuzione su Kubernetes {#running-on-kubernetes}

BuggyWuggy funziona in un container come qualsiasi servizio Java. Su Kubernetes e su altre piattaforme dove il disco di un container viene perso al riavvio, tieni presente dove si trova il suo stato:

| Cosa | Dove su Kubernetes |
|---|---|
| Il database | Un PostgreSQL esterno al pod (un database gestito o un operatore), vedi [Requisiti](#requirements). |
| Impostazioni | Variabili d'ambiente da un ConfigMap; password da un Secret con [`_FILE`](#configuration). |
| [Chiavi per i segreti](#keys-for-secrets) | Un Secret, creato una volta con `secrets generate`. **Non** creato da BuggyWuggy: `BUGGYWUGGY_SECRETS_GENERATE=false`. |
| Allegati, backup caricati per il ripristino | Un bucket in [S3-compatible object storage](#attachment-storage) (consigliato), o la directory dei dati su un PersistentVolumeClaim. |
| File temporanei | `/tmp`, un `emptyDir`; con S3 conserva la copia di lavoro di un backup durante il ripristino. |

Il repository ha due esempi, con ConfigMap, Deployment, Service e Ingress:

- [`docs/kubernetes/buggywuggy-s3.yaml`](../../kubernetes/buggywuggy-s3.yaml): allegati in un
  bucket, **nessun volume**: il pod non conserva nulla che potrebbe non essere perso al riavvio;
- [`docs/kubernetes/buggywuggy.yaml`](../../kubernetes/buggywuggy.yaml): allegati su un
  PersistentVolumeClaim, quando non c'è un'archiviazione oggetti.

**1. L'immagine.** Gli esempi utilizzano `ghcr.io/libreplan/buggywuggy` (vedi
[Esecuzione in un container](#running-in-a-container)) con un tag di rilascio come `3.11.0`: imposta il
rilascio che desideri, e cambialo per aggiornare. Con il tuo registro, costruisci e carica l'immagine
con `scripts/build-image.sh <jar> registry.example.org/buggywuggy:3.11.0`.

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

**4. Il bucket** (con `buggywuggy-s3.yaml`). Crea un bucket e una chiave di accesso che possa leggere,
scrivere, eliminare e elencare in esso, e metti il segreto della chiave in un Secret:

```sh
kubectl create secret generic buggywuggy-s3 --from-literal=secret-access-key='the-secret'
```

Gli allegati vanno sotto `attachments/` e i backup caricati sotto `restore/` nel bucket; vedi
[Archiviazione degli allegati](#attachment-storage) per le impostazioni, anche per AWS con un ruolo del pod
invece di una chiave.

**5. Applica** l'esempio dopo aver modificato l'immagine, il nome host (`bugs.example.org`), l'indirizzo del database, e le impostazioni S3 o la dimensione del volume:

```sh
kubectl apply -f buggywuggy-s3.yaml
kubectl logs deployment/buggywuggy -f
```

Il pod riceve le chiavi e le password come file (`BUGGYWUGGY_…_FILE`), quindi non sono nell'ambiente. La probe di avvio fornisce le migrazioni del database per un aggiornamento fino a dieci minuti. Il log mostra il token di configurazione per l'[installazione iniziale](#first-time-setup); oppure imposta `BUGGYWUGGY_SETUP_TOKEN` (da un Secret) per un'installazione automatica.

**Dietro l'Ingress.** L'esempio imposta `SERVER_FORWARD_HEADERS_STRATEGY=framework` e
`BUGGYWUGGY_SECURE_COOKIES=true`; l'Ingress termina HTTPS. Esegui questa operazione solo quando BuggyWuggy
può essere raggiunto attraverso l'Ingress da solo, e verifica che il controller dell'Ingress sostituisca
`X-Forwarded-For` invece di aggiungere a ciò che il client ha inviato (ingress-nginx lo fa a meno che
`use-forwarded-headers` non sia attivo); vedi [HTTPS con un proxy inverso](#https-with-a-reverse-proxy).
`proxy-body-size` permette backup di grandi dimensioni per il ripristino; `/tmp` richiede spazio per il backup più grande (`sizeLimit` nell'esempio).

**Un'istanza.** Esegui un solo pod, con la strategia `Recreate`. Un ripristino mette solo il pod che
lo esegue in manutenzione: un secondo pod risponderebbe e scriverebbe durante il ripristino.
Con un volume, `ReadWriteOnce` permette comunque un solo pod. Sessioni, mail, lavori pianificati e (con
S3) allegati e backup caricati sono fuori dal pod, quindi un pod riavviato riprende dove l'ultimo era fermato.

**Aggiornamenti** consistono nel modificare il tag dell'immagine. Il nuovo pod migra il database all'avvio; fai prima un backup del database, come in [Aggiornamento](#upgrading).

**Modifica delle impostazioni.** BuggyWuggy legge il ConfigMap e i Secrets all'avvio solo: dopo
`kubectl apply` di un ConfigMap o Secret modificato, avvia un nuovo pod con
`kubectl rollout restart deployment/buggywuggy`. (Un'immagine o un Deployment modificato avvia automaticamente un nuovo pod.)

**Il bucket all'avvio.** Con S3, BuggyWuggy controlla il bucket all'avvio e non
avvia senza di esso: l'archiviazione oggetti che funziona nello stesso cluster su un volume di un nodo (come
local-path) mantiene BuggyWuggy inattivo mentre quel nodo è lontano.

**Backup.** Fai un backup del database con gli strumenti PostgreSQL, e del bucket (versioning o
replicazione dell'archiviazione oggetti) o del volume (snapshots); oppure scarica un backup completo
sotto **Amministrazione → Backup**. Conserva il Secret con le chiavi separate da esse.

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
- **Permessi globali**: quali gruppi possono amministrare BuggyWuggy, creare progetti e navigare
  tra gli utenti.
- **Regime di autorizzazione** e **I ruoli del progetto**: cosa può fare ogni ruolo nei progetti; vedi
  *Regime di autorizzazione* nella [Guida all'utente](user-guide.md#permission-schemes).
- **Consiglio**: il consiglio predefinito: le colonne, i numeri e il numero di giorni che le segnalazioni risolte rimangono,
  per ogni progetto che non ha le proprie colonne. Una nuova installazione ha *Da fare*,
  *In corso* e *Fatto*, uno per categoria di stato. Gli amministratori di progetto possono dare al loro
  progetto le proprie colonne; vedi *Il consiglio* nella [Guida all'utente](user-guide.md#the-board).
- **Monitoraggio del tempo**: la **valuta** dei budget, dei tassi e dei costi (un codice ISO 4217 come
  `EUR`; solo per visualizzazione, cambiarla non converte alcuna quantità) e le **ore al giorno**, quante
  ore `1d` significano quando le persone inseriscono il tempo (predefinito 8; influisce solo su come viene letto l'input, il tempo registrato è conservato in minuti). I budget e i tassi di costo vengono impostati per progetto dal direttore di bilancio; vedi *Monitoraggio del tempo* nella [Guida all'utente](user-guide.md#time-tracking).
- **Report**: il nome dell'organizzazione, il logo e la dimensione del foglio per i report PDF e ODT; vedi
  [Report](#reports).
- **E-mail**: lo stato del server di posta con **Invia la mail di prova** e il file di configurazione in
  uso, i modelli di posta, le lingue disponibili per le mail e le mail che non sono state
  inviate. Una lingua può essere abilitata o disabilitata, impostata come predefinita, aggiunta o eliminata; la
  lingua predefinita non può essere disabilitata o eliminata. Le mail fallite possono essere rinviate o eliminate.
- **Importazioni**: copiare le segnalazioni di un altro tracker di problemi in BuggyWuggy; vedi
  [Importazione da altri tracker](#importing-from-other-trackers).
- **Webhook**: inviare a un altro programma ciò che accade alle segnalazioni; vedi [Webhook](#webhooks).
- **Modelli di processo**: la libreria offerta sotto *Da modello…* in ogni progetto; vedi
  [Modelli di processo](#process-templates).
- **Archiviazione**: dove si trovano gli allegati; testare la connessione, le impostazioni S3, spostare gli
  allegati tra la directory dati e S3, e controllarli; vedi [Archiviazione](#storage).
- **Backup**: scaricare un backup completo o ripristinarlo; vedi
  [Dalla interfaccia web](#from-the-web-interface).
- **Donazione**: supportare il progetto; vedi [Donazione](#donation).

### Archiviazione {#storage}

**Amministrazione → Archiviazione** mostra dove sono gli allegati (la cartella dei dati o l'archiviazione S3), quanti sono e la loro dimensione, e lo spazio libero sul disco.

**Prova la connessione** scrive un piccolo file, lo legge di nuovo e lo elimina, con le impostazioni salvate, e mostra ogni passo con il tempo impiegato, o l'errore come lo ha dato l'archiviazione (nessun tale bucket, accesso negato, regione errata).

**Impostazioni S3.** Bucket, prefisso, endpoint, regione, accesso in stile percorso, chiave di accesso e il suo segreto, come in [Archiviazione allegati](#attachment-storage). Salvando si testano prima: le impostazioni che non funzionano non vengono salvate. Il segreto viene conservato crittografato con la [chiave per i segreti](#keys-for-secrets) dell'archiviazione e non viene mai mostrato di nuovo; senza quella chiave il segreto non può essere salvato qui (dall'utente forniscilo come `BUGGYWUGGY_S3_SECRET_ACCESS_KEY`). Un'impostazione fornita nel file di configurazione o come variabile ambiente viene mostrata ma non può essere modificata, con un "?" che indica da dove proviene. Mentre gli allegati, o le vecchie copie di essi, sono in S3, il bucket non può essere cambiato in uno che non li contiene.

**Spostare gli allegati** dalla cartella dei dati a S3, o viceversa:

1. Compila e salva le impostazioni S3 (per uno spostamento verso S3), e testale.
2. Clicca **Sposta in S3** (o **Sposta nella cartella dei dati**). Un lavoro in background copia ogni allegato e controlla ogni copia con il checksum SHA-256; BuggyWuggy continua a funzionare, e gli allegati aggiunti o eliminati nel frattempo vengono presi in considerazione. La pagina mostra il progresso; il lavoro può essere annullato e riprende da solo dopo un riavvio.
3. Quando tutto è copiato, BuggyWuggy passa all'altro tipo di archiviazione in un solo passo: i nuovi allegati vanno lì, e il recupero torna all'archiviazione vecchia per tutto ciò che non è stato trovato.
4. Le vecchie copie rimangono. Esegui **Controlla gli allegati** e poi **Rimuovi le vecchie copie**. Finché non lo fai, **Sposta** indietro copia solo ciò che è stato aggiunto da allora.

Un allegato che manca, o la cui copia ha un altro checksum (l'originale è danneggiato), ferma lo spostamento prima del passaggio; la pagina li elenca con la loro segnalazione. Niente viene cambiato allora, e puoi correggerli e spostare di nuovo: ciò che è stato copiato già viene saltato.

Non possibile durante un ripristino o un import, e un ripristino attende uno spostamento. Quando il tipo di archiviazione è impostato nel file di configurazione o nell'ambiente (`BUGGYWUGGY_ATTACHMENT_STORAGE`, come su Kubernetes), la pagina non si sposta: vedi [Spostare gli allegati manualmente](#moving-attachments-by-hand).

**Controlla gli allegati** confronta ogni allegato del database con l'archiviazione: presente e della dimensione corretta, e con **Confronta anche i checksum SHA-256** anche il contenuto (legge ogni file, quindi più lento). Non cambia niente; la pagina elenca ciò che è sbagliato.

**Un ripristino mantiene le impostazioni di archiviazione** dell'installazione su cui effettua il ripristino, mai quelle del backup: un'installazione di test ripristinata da un backup di produzione non inizia a scrivere nel bucket di produzione. Gli allegati del backup vengono conservati nell'archiviazione corrente.

### Reporti {#reports}

Gli utenti possono esportare script di test, report di test, elenchi di segnalazioni, segnalazioni, tempo e note di rilascio come
PDF o ODT; vedi *Esportazione e stampa* in
[Guida all'uso](user-guide.md#exporting-and-printing). **Amministrazione → Reporti** imposta cosa
ha in comune ogni report:

- **Organizzazione**: il nome in alto su ogni pagina, accanto al logo. Una nuova installazione
  ha *BuggyWuggy*; lasciala vuota per non mostrarlo.
- **Logo**: in alto a sinistra su ogni pagina. Una nuova installazione ha il logo di BuggyWuggy. **Carica logo**
  lo sostituisce con il tuo: un PNG o JPEG di al massimo 512 KB, mostrato al massimo 10 mm di altezza e
  60 mm di larghezza. Usa un'immagine con uno sfondo trasparente o bianco, almeno 300 pixel di altezza
  per stampare nitidamente. **Rimuovi logo** lo elimina; **Usa il logo di BuggyWuggy** lo riporta
  al valore predefinito (un aggiornamento di BuggyWuggy potrebbe portare una versione più recente).
- **Formato carta**: *Automatico* utilizza Letter per gli utenti il cui linguaggio del browser proviene dagli Stati Uniti o dal Canada (`en-US`, `fr-CA`, …) e A4 per tutti gli altri. Scegli *A4* o *Letter* per
  utilizzare una dimensione per tutti.
- **Esempio**: un PDF o ODT di una pagina per controllare l'intestazione, il piè di pagina e il formato carta.

Il piè di pagina di ogni pagina indica chi ha creato il report quando, il numero della pagina, e *Realizzato con
BuggyWuggy, software open source*. Mentre l'installazione supporta il progetto con una donazione
(vedi [Donazione](#donation)), aggiunge *Questa organizzazione supporta il progetto con una donazione.
Grazie!*; altrimenti aggiunge `buggywuggy.org`.

Ogni report contiene solo ciò che l'utente può vedere sullo schermo: le segnalazioni limitate che l'utente
non può vedere vengono omesse, e i costi vengono visualizzati solo ai direttori del bilancio del progetto.

Due limiti impediscono ai report molto grandi di rallentare il server; un report che supera un limite viene rifiutato
con un messaggio che indica quanti elementi ci sono:

| Variabile | Predefinito | Significato |
|---|---|---|
| `BUGGYWUGGY_REPORTS_MAX_ISSUES` | `2000` | Il numero massimo di segnalazioni in un elenco di segnalazioni. |
| `BUGGYWUGGY_REPORTS_MAX_TIME_ENTRIES` | `20000` | Il numero massimo di voci di tempo in un report sul tempo. |

I report vengono realizzati con i font Noto, che coprono i caratteri latini, greci e cirillici. **PDF/A**
(PDF/A-2b, per l'archiviazione) può essere scelto quando si esporta un PDF; include i font e un profilo colore e è leggermente più grande.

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

- **Modelli di BuggyWuggy** sono disponibili in tutti e otto i linguaggi di BuggyWuggy e vengono letti direttamente dal programma stesso, quindi
  sono disponibili subito dopo l'installazione iniziale e una nuova versione porta nuovi esempi.
  Gli utenti li vedono nel linguaggio del loro profilo, altrimenti nel linguaggio predefinito, altrimenti
  in inglese. Non possono essere modificati o eliminati: **Nascondi** smette di offrirne uno (**Mostra di nuovo** lo riporta
  indietro), e **Copia come modello** crea una copia che può essere modificata.
- **Modelli personali** vengono scritti in un unico linguaggio, scelto al momento del salvataggio, e vengono offerti a tutti.
  **Nuovo modello** apre un editor YAML; il file viene verificato come un import e rifiutato, con
  la riga del primo problema, quando non è valido. **Salva come modello** nel menu **⋯** di
  una definizione del processo memorizza quella definizione, nel tuo linguaggio. Un modello personale può nominare utenti,
  gruppi e casi di prova; utilizzarlo in un progetto li risolve come un import.

Le impostazioni globali (dettagli, componenti, versioni e persone nei ruoli) si trovano sulla pagina **Impostazioni del progetto**
di ogni progetto; vedi la [Guida all'uso](user-guide.md#project-settings). L'archiviazione,
l'eliminazione e la modifica della chiave di un progetto possono essere fatte solo dagli amministratori di BuggyWuggy.

### Importazione da altri tracker {#importing-from-other-trackers}

**Amministrazione → Importazioni** copia le segnalazioni da un altro tracker in un progetto BuggyWuggy, con
le loro osservazioni, allegati e storia. Bugzilla (5.0 e versioni successive), Forgejo (copre anche Gitea
e codeberg.org), GitHub (github.com e GitHub Enterprise Server), GitLab (gitlab.com e
autogestito), Jira (Cloud, o Server / Data Center nel tuo indirizzo), MantisBT (2.0 e
versioni successive), Redmine e Trac sono disponibili.

**Un'importazione legge solo.** Mai modifica nulla nella fonte: l'importatore può inviare solo
richieste di lettura (GET), quindi non può scrivere, chiudere, commentare o etichettare nulla lì. Un token con
permessi di sola lettura è sufficiente. L'unica eccezione è Trac, il cui interfaccia XML-RPC accetta
solo richieste POST, anche per la lettura: lì l'importatore può chiamare solo un elenco fisso di metodi che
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

L'importazione da GitLab legge un progetto tramite l'API REST di GitLab (v4), con lo stesso wizard a quattro passi.

1. **Connessione.** L'indirizzo è `https://gitlab.com`, o l'indirizzo del tuo GitLab
   (incluso il percorso, ad esempio `https://example.org/gitlab`; BuggyWuggy trova l'API sotto
   `/api/v4`). Un token è opzionale per i progetti pubblici su un GitLab di tua proprietà, ma
   gitlab.com e la maggior parte degli altri grandi server pubblici (come gitlab.gnome.org) mostrano etichette,
   commenti e storia solo agli utenti autenticati: lì, qualsiasi token di un account gratuito è sufficiente.
   *Test connection* senza un token verifica già questo.
   - Crea un token personale, di progetto o di gruppo con l'ambito **`read_api`** sotto
     *Preferenze → Token di accesso*. Non ne serve mai di più: l'importatore legge solo.
   - Con il token di un amministratore GitLab, o per le persone che hanno reso pubblico il loro indirizzo e-mail,
     BuggyWuggy può abbinare le persone a account esistenti tramite l'indirizzo e-mail.
2. **Repository.** I progetti possono essere in sottogruppi: cerca, o digita il percorso completo come
   `group/subgroup/project`.
3. **Mapping** e 4. **Start** funzionano come per Forgejo. I tipi di problema di GitLab diversi da *issue*
   (*incidente*, *caso di prova*, *task*) vengono elencati come `type:Incident` ecc.; vengono ignorati a meno che
   non vengano mappati a un tipo di problema.

Cosa viene importata, dove differisce da Forgejo:

| GitLab | BuggyWuggy |
|---|---|
| Notes | Commenti. **Le note interne non vengono importate**: BuggyWuggy non ha commenti interni, quindi diventerebbero visibili a tutti coloro che possono navigare nel progetto. |
| Note del sistema e eventi delle risorse (etichette, milestone, chiusura, riapertura, titolo, assegnatari, data di scadenza) | Storia con l'autore originale e la data. I cambiamenti del titolo, dell'assegnatario e della data di scadenza vengono letti dalle note del sistema di GitLab (in inglese). |
| Problemi riservati | **Problemi con accesso limitato**, con l'autore della segnalazione come osservatore; l'assegnatario vede comunque un problema riservato, così come tutti coloro che hanno *Visualizza problemi riservati* nel progetto. Gli import prima di BuggyWuggy 3.6 assegnavano a questi problemi l'etichetta `confidential` invece, lasciandoli visibili. |
| Problemi collegati: *is blocked by* / *relates to* | Collegamenti *Blocks* / *Relates* |
| Richieste di fusione correlate al problema | **Collegamenti esterni** alla richiesta di fusione |
| Caricamenti nei testi (`/uploads/…`) | Allegati, e i collegamenti al testo vengono copiati. BuggyWuggy utilizza l'API uploads (GitLab 17.4 e successivi) e altrimenti l'indirizzo web del progetto. |
| `#12`, `group/project#12`, collegamenti a `…/-/issues/12` | La chiave dell'issue importata; altre referenze diventano collegamenti a GitLab. `!12` (richieste di fusione) rimane come è. |

Non importati: epici, iterazioni, peso, tracciamento del tempo, emoji di premio e la gerarchia delle attività
(i compiti figli vengono importati come issue separate, senza un problema principale).

**Limiti di velocità.** gitlab.com consente circa 2000 richieste API al minuto con un token. Un import effettua
circa sette richieste per issue, più una per allegato e una per persona.

#### Jira {#jira}

L'importazione da Jira legge un progetto Jira tramite REST API v2, che sia Jira Cloud che Jira Server /
Data Center dispongono entrambi, con lo stesso wizard a quattro passi.

1. **Connessione.** L'indirizzo del tuo Jira: `https://your-site.atlassian.net` per Jira Cloud,
   o l'indirizzo del tuo server, incluso il percorso (es. `https://example.org/jira`). Funziona anche un collegamento a una
   pagina di Jira (`…/browse/ABC-1`).
   - **Jira Cloud:** il tuo indirizzo e-mail e un **token API** (*Account settings → Security →
     Create and manage API tokens*). Se puoi, scegli un token senza permessi di scrittura.
   - **Jira Server / Data Center:** un **personal access token** (*Profile → Personal Access
     Tokens*, Jira 8.14 e successivi) con il campo username lasciato vuoto, o il tuo nome utente e
     password.
   - Un Jira pubblico può essere letto senza effettuare l'accesso.
   L'account ha bisogno solo di navigare nel progetto; l'importatore non modifica mai nulla in Jira.
2. **Progetto.** Cerca una parte del nome, o digita la chiave del progetto (`ABC`). Per un nuovo
   progetto BuggyWuggy vengono suggerite la chiave e il nome di Jira.
3. **Mapping.** Oltre alle etichette di Jira, il wizard elenca i **tipi di segnalazione** di Jira come `type:Bug`,
   le **priorità** come `priority/Major` e i **componenti** come `component/Backend`. Le
   suggerite mappano i tipi di segnalazione e le priorità con lo stesso (o un comune) nome, `type:Epic` al
   tipo epico e i componenti ai componenti del progetto; cambia ciò che ti piace.
4. **Start** funziona come per Forgejo.

Cosa viene importato:

| Jira | BuggyWuggy |
|---|---|
| Sommario, descrizione, autore della segnalazione, assegnata a, data di scadenza, creato, aggiornato, risolta | Gli stessi campi. I testi vengono convertiti dal markup wiki di Jira a Markdown. |
| Stato | Aperto o chiuso (categoria di stato *Done*); la risoluzione imposta *Fixed*/*Done*, *Won't Fix* o *Duplicate*. Altri stati, come *In Progress*, diventano aperti. |
| Tipo di segnalazione, priorità, componenti, etichette | Come mappato nel wizard |
| Versioni di correzione | Versioni del progetto; una segnalazione riceve la sua **prima** versione di correzione. Le versioni mantengono la data di rilascio e lo stato rilasciato. |
| Osservazioni | Osservazioni. **Le osservazioni limitate a un ruolo o gruppo, e le osservazioni interne di Jira Service Management, non vengono importate**: diventerebbero visibili a tutti coloro che possono navigare nel progetto. |
| Cronologia dei cambiamenti (sommario, etichette, tipo, priorità, componenti, assegnata a, versione di correzione, data di scadenza, stato, risoluzione) | Storia con l'autore originale e la data |
| Sottotitoli, e le segnalazioni in un epico | Sottotitoli, e segnalazioni nell'epico (quando `type:Epic` è mappato al tipo epico) |
| Collegamenti tra segnalazioni | Collegamenti del tipo di collegamento con lo stesso nome (*Blocks*, *Duplicate*, *Cloners*, *Relates*), altri tipi di collegamento come *Relates*. I collegamenti a segnalazioni non importate vengono omessi. |
| Collegamenti web (collegamenti remoti) | **Collegamenti esterni**; i collegamenti a richieste di pull o merge vengono contrassegnati come tali |
| Allegati | Allegati; `!image.png!` e `[^file.pdf]` nei testi si riferiscono alla copia. |
| Segnalazioni con un livello di sicurezza | **Segnalazioni limitate**, con l'autore come osservatore; l'assegnata vede comunque una segnalazione limitata, così come tutti coloro che hanno *View restricted issues* nel progetto. Gli import prima di BuggyWuggy 3.6 assegnavano a queste segnalazioni l'etichetta `restricted`, e le lasciavano visibili. |
| `ABC-12` e collegamenti a `…/browse/ABC-12` | La chiave della segnalazione importata. Le chiavi delle segnalazioni non importate si collegano a Jira quando appartengono allo stesso progetto, altrimenti rimangono come sono. |
| `[~user]` menzioni | `@Display Name` |

Non importati: sprints, punti storia e altri campi personalizzati, registri di lavoro e tracciamento del tempo,
voti, osservatori e versioni interessate.

**Limiti di velocità.** Jira Cloud limita le richieste al minuto e chiede ai clienti di attendere quando ne fanno troppe; l'importazione attende quindi per quanto Jira richiede. Jira Server e Data Center limitano le richieste solo quando un amministratore ha attivato questa funzione. Un importazione effettua circa tre richieste per segnalazione
( la cronologia dei cambiamenti, le osservazioni e i collegamenti web), più una per ogni allegato.

#### Redmine {#redmine}

L'import da Redmine legge un singolo progetto Redmine (senza i suoi sottoprogetti) attraverso l'API REST di Redmine, con lo stesso wizard a quattro passaggi.

1. **Connessione.** L'indirizzo del tuo Redmine, incluso il percorso (es.
   `https://example.org/redmine`); funziona anche un link a una pagina di Redmine (`…/projects/web/issues`).
   - La tua **chiave API** (*My account → API access key*), lasciando il campo username vuoto.
   - Oppure il tuo username e password.
   - I progetti pubblici possono essere letti senza effettuare l'accesso.
   Per effettuare l'accesso, un amministratore di Redmine deve aver attivato **Enable REST web service**
   (*Administration → Settings → API*).
   L'account ha bisogno solo di visualizzare le segnalazioni del progetto; l'importatore non modifica mai nulla in
   Redmine. Con una chiave di amministratore l'import vede anche i login e gli indirizzi e-mail, che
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
| Sottotask | Sottotask, un livello profondo (livelli più profondi come link *Relates*) |
| Relazioni | *Blocks* e *precedes* diventano dipendenze; *is duplicate of* un link *Duplicate*, *copied to* un link *Cloners*, *related to* un link *Relates*. Le relazioni a segnalazioni non importate vengono omesse; le segnalazioni di altri progetti vengono trovate quando quel progetto è stato importato prima. |
| File | Allegati; `!image.png!`, `attachment:file.pdf` e link Markdown a un nome di file puntano alla copia. |
| Segnalazioni private | **Segnalazioni con accesso limitato**, con l'autore della segnalazione come osservatore; l'assegnata a vede comunque una segnalazione con accesso limitato, così come tutti coloro che hanno *View restricted issues* nel progetto. Gli import prima di BuggyWuggy 3.6 assegnavano a queste segnalazioni l'etichetta `restricted` invece, e le lasciavano visibili. |
| `#12` e link a `…/issues/12` | La chiave della segnalazione importata; i numeri delle segnalazioni non importate puntano a Redmine. |
| `[[Wiki page]]` | Un link alla pagina nel wiki di Redmine |

**Formattazione del testo.** Redmine formatta i testi con Textile o Markdown, come scelto dall'amministratore,
e l'API non dice quale. L'import lo indovina dalle descrizioni del progetto
(`h2.`, `"text":url` e `<pre>` significano Textile; `[text](url)` e code fences significano Markdown).
Il Textile viene convertito in Markdown; il Markdown viene mantenuto.

Non importato: campi personalizzati, data di inizio, % completato, tempo stimato e impiegato, osservatori, la
storia della descrizione, e il wiki, forum, notizie, documenti e repository del progetto.

**Limiti di velocità.** Redmine non ne ha propri. Un import effettua una richiesta per segnalazione (con il suo
journal), una per persona e una per allegato, più una pagina di 100 segnalazioni alla volta.

#### Trac {#trac}

L'importazione da Trac legge i ticket di un ambiente Trac tramite l'interfaccia XML-RPC
del **plugin TracXMLRPC** (`/rpc`, e `/login/rpc` durante l'accesso), con lo stesso wizard a quattro passaggi.
Trac non ha altre interfacce che forniscono i testi originali e la cronologia completa dei cambiamenti.

1. **Connessione.** L'indirizzo dell'ambiente (es. `https://trac.example.org/project`); un
   link a un ticket funziona ugualmente. Inserisci il **nome utente e password** di Trac, o lascia entrambi vuoti
   per leggere come utente anonimo. L'utente (o *anonymous*) deve avere i permessi **XML_RPC** e
   **TICKET_VIEW** (*Admin → Permissions*). L'accesso su `/login` utilizza l'autenticazione base; un
   Trac che offre solo l'autenticazione digest o un modulo di login non può essere letto in questo modo.
2. **Progetto.** Un ambiente è un progetto: è elencato con l'ultima parte del suo indirizzo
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
| Type, priority, component, severity, keywords | Come mappati nel wizard |
| Milestone | La versione; i milestone mantengono la data di scadenza, e quelli completati vengono rilasciati. |
| Comments | Commenti |
| Change log (summary, type, priority, component, severity, keywords, owner, milestone, status) | Cronologia con l'autore originale e la data |
| Attachments | Allegati; `[[Image(file.png)]]` e `attachment:file.txt` puntano alla copia. |
| `#12`, `ticket:12` e link a `…/ticket/12` | La chiave del ticket importato |
| `wiki:Page`, `milestone:1.0`, `source:…`, `changeset:…` | Link alla pagina in Trac |
| *blocked by* (MasterTickets plugin) | Dipendenze |
| *parents* (Subtickets plugin) | Sottotitoli, un livello profondo |
| *sensitive* (SensitiveTickets plugin) | **Segnalazioni con accesso limitato**, con l'autore della segnalazione come osservatore; l'assegnata vede comunque una segnalazione con accesso limitato, così come tutti coloro che hanno *View restricted issues* nel progetto. Gli import prima di BuggyWuggy 3.6 assegnavano a queste segnalazioni l'etichetta `restricted`, e le rendevano visibili. |

Le persone in Trac sono note solo per il nome utente (o per il nome e l'indirizzo e-mail, per i ticket di persone
che non eranologgiate); l'import non può leggere i loro nomi o indirizzi e-mail. Assegna a
controllare gli account esistenti nel wizard dove necessario.

Non importato: CC, versione, altri campi personalizzati, tracciamento del tempo, modifiche ai commenti, la
cronologia della descrizione, e il browser wiki e repository.

**Limiti di velocità.** Trac non ne ha. Un import effettua tre richieste per ticket (il ticket, i
suoi allegati e la sua cronologia dei cambiamenti), più una per allegato.

#### Bugzilla {#bugzilla}

L'importazione da Bugzilla legge le segnalazioni di un **prodotto** Bugzilla tramite l'API REST di Bugzilla
(Bugzilla 5.0 e versioni successive), con lo stesso wizard a quattro passaggi.

1. **Connessione.** L'indirizzo del tuo Bugzilla, incluso il percorso (es.
   `https://bugzilla.example.org`); un link a una segnalazione (`…/show_bug.cgi?id=12`) funziona ugualmente. L'API si trova
   sotto `/rest` o, dove il server web non riscrive quel percorso, `/rest.cgi`.
   - La tua **chiave API** (*Preferenze → Chiavi API*), lasciando il campo login vuoto.
   - Oppure il tuo login e password.
   - I prodotti pubblici possono essere letti senza effettuare l'accesso.
   Bugzilla riceve queste informazioni negli header propri (`X-BUGZILLA-API-KEY`, o `X-BUGZILLA-LOGIN` e
   `X-BUGZILLA-PASSWORD`), che BuggyWuggy invia solo a Bugzilla stessa. L'account ha bisogno
   solo di vedere le segnalazioni del prodotto; l'importatore non modifica mai nulla in Bugzilla.
2. **Progetto.** Cerca una parte del nome del prodotto. Per un nuovo progetto BuggyWuggy, il nome è
   suggerito, e una chiave creata da esso.
3. **Mapping.** Il wizard elenca il **tipo** di segnalazione come `type:defect` (prima di Bugzilla 5.2, che non ha tipi: `type:enhancement` per le segnalazioni con gravità *enhancement*), la **priorità** come
   `priority/P1`, la **gravità** come `severity/critical` e il **componente** come
   `component/Backend`; le **parole chiave** sono etichette. `defect` è suggerito come *Bug*, `enhancement` come
   *Feature*, P1 a P5 come *Highest* a *Lowest*.
4. **Inizio** funziona come per Forgejo.

Cosa viene importato:

| Bugzilla | BuggyWuggy |
|---|---|
| Sommario, autore della segnalazione, assegnata a, scadenza, aperta, modificata | Gli stessi campi |
| Commento 0 | La descrizione |
| Stato, risoluzione | Aperta o chiusa (i stati che Bugzilla segna come aperti o non aperti); *WONTFIX*, *INVALID*, *WORKSFORME* e simili impostano *Won't Fix*, un duplicato *Duplicate*. L'orario in cui è stata chiusa proviene dall'attività. |
| Tipo, priorità, gravità, componente, parole chiave | Come mappato nel wizard |
| Milestone obiettivo | La versione; le milestone inattive sono rilasciate |
| Altri commenti | Commenti. **I commenti privati non vengono importati**: diventerebbero visibili a tutti coloro che possono navigare nel progetto. |
| Attività (sommario, tipo, priorità, gravità, componente, parole chiave, assegnata a, milestone obiettivo, scadenza, stato) | Storia con l'autore originale e la data |
| Dipende da / blocca | D dipendenze. Le segnalazioni di altri prodotti vengono trovate quando quel prodotto è stato importato prima. |
| Duplicato di | Un collegamento *Duplicate* |
| Vedi anche (segnalazioni dello stesso Bugzilla) | Un collegamento *Relates* |
| Allegati | Allegati, tranne quelli obsoleti e privati; "allegato 12" in un testo punta alla copia |
| Segnalazioni in gruppi | **Segnalazioni con accesso limitato**, con l'autore della segnalazione come osservatore; l'assegnata vede comunque una segnalazione con accesso limitato, così come tutti coloro che hanno *Visualizza segnalazioni con accesso limitato* nel progetto. Gli import prima di BuggyWuggy 3.6 assegnavano a queste segnalazioni l'etichetta `restricted`, lasciandole visibili. |
| `bug 12` e link a `…/show_bug.cgi?id=12` | La chiave della segnalazione importata |

**Testo.** I commenti di Bugzilla sono testo normale (Bugzilla 5.2 può anche usare Markdown, che viene conservato).
L'importazione evade ciò che Markdown leggerebbe come formattazione, quindi `*`, `_`, `#` e `<b>` rimangono come
sono stati digitati; le righe citate (`> …`) rimangono citate, e le righe indentate (tracce degli errori) vengono mostrate come
codice.

**Persone.** Bugzilla conosce le persone tramite il login, di solito il loro indirizzo e-mail. La parte prima del @
diventa il login di un placeholder, l'indirizzo l'e-mail, quindi il wizard associa le persone
alle account esistenti tramite l'indirizzo e-mail.

Non importati: CC, URL, whiteboard, versione, piattaforma, sistema operativo, flag, voti, tracciamento del tempo, campi personalizzati e tag dei commenti.

**Limiti di velocità.** Bugzilla non ne ha propri. Un import effettua tre richieste per segnalazione (i suoi
commenti, attività e allegati), una per persona e una per allegato, più una pagina di 100
segnalazioni alla volta.

#### MantisBT {#mantisbt}

L'importazione da MantisBT legge le **segnalazioni** di un progetto MantisBT tramite l'API REST di MantisBT
(MantisBT 2.0 e versioni successive; MantisBT 1.x ha solo SOAP e non può essere letto), con lo stesso
wizard a quattro passaggi.

1. **Connessione.** L'indirizzo del tuo MantisBT, incluso il percorso (es.
   `https://mantis.example.org`); un link a una segnalazione (`…/view.php?id=12`) funziona ugualmente. L'API si trova
   sotto `/api/rest` o, dove il server web non riscrive quel percorso, `/api/rest/index.php`.
   - Un **token API** (*My Account → API Tokens*). L'account ha bisogno solo di vedere le segnalazioni del progetto;
     l'importatore non modifica mai nulla in MantisBT.
   - Senza un token vengono lette solo le cose che gli utenti anonimi possono vedere, se il tuo MantisBT permette
     l'accesso anonimo.
   Il token viene inviato come l'intestazione `Authorization`, solo al MantisBT stesso.
2. **Progetto.** Cerca una parte del nome del progetto. I sottoprogetti vengono elencati separatamente (*Sottoprogetto
   di Web Shop*) e importati singolarmente: le segnalazioni di un sottoprogetto non fanno parte dell'import
   del progetto principale. Per un nuovo progetto BuggyWuggy viene suggerito il nome, e una chiave creata da esso.
3. **Mapping.** MantisBT non ha tipi di segnalazione: la gravità *feature* è elencata come `type:feature`
   (suggerita come *Feature*), ogni altra gravità come `type:bug` (suggerita come *Bug*) più
   `severity/major` e simili. La **priorità** è elencata come `priority/high` (*immediate* e
   *urgent* sono suggerite come *Highest*, *high*, *normal* e *low* come *High*, *Medium* e *Low*),
   la **categoria** come `component/Backend`; **etichette** sono etichette.
4. **Start** funziona come per Forgejo.

Cosa viene importata:

| MantisBT | BuggyWuggy |
|---|---|
| Sommario, autore della segnalazione, assegnata a, data di scadenza, inviata, aggiornata | Gli stessi campi |
| Descrizione, passi per riprodurre, informazioni aggiuntive | La descrizione, gli ultimi due sotto i propri titoli |
| Campi personalizzati, piattaforma, sistema operativo, versione del sistema operativo, versione del prodotto, build del prodotto, riproducibilità | Una tabella alla fine della descrizione (solo i campi compilati) |
| Stato, risoluzione | Chiusa da *risolta*; *duplicato* imposta *Duplicate*, *non risolveremo*, *non riesco a riprodurre*, *non risolvibile*, *nessun cambiamento richiesto* e *sospeso* imposta *Won't Fix*. Il momento in cui è stata chiusa proviene dalla cronologia. |
| Gravità, priorità, categoria, etichette | Come mappato nel wizard |
| Fissato nella versione, altrimenti versione mirata | La versione; le versioni rilasciate e obsolete sono rilasciate |
| Note | Commenti, con il momento della nota (tracciamento del tempo) come tempo impiegato. **Le note private non vengono importate**: diventerebbero visibili a tutti coloro che possono vedere la segnalazione. |
| Segnalazioni private | **Segnalazioni con accesso limitato**, con l'autore della segnalazione come osservatore; l'assegnata vede comunque una segnalazione con accesso limitato, così come tutti coloro che hanno *Visualizza segnalazioni con accesso limitato* nel progetto |
| Cronologia (sommario, priorità, gravità, categoria, assegnata a, versione, data di scadenza, stato) | Cronologia con l'autore originale e la data |
| Genitore / figlio | Una dipendenza: il genitore è bloccato dal figlio |
| Duplicato di / ha duplicato | Un collegamento *Duplicate* |
| Relativo a | Un collegamento *Relates* |
| File della segnalazione e delle sue note | Allegati della segnalazione |
| `#12` e link a `…/view.php?id=12` | La chiave della segnalazione importata. Le segnalazioni di altri progetti vengono trovate quando quel progetto è stato importato prima. |

**Testo.** I testi di MantisBT sono testo normale. L'importazione evade ciò che Markdown leggerebbe come
formattazione, quindi `*`, `_`, `#` e `<b>` rimangono come sono stati digitati; le righe citate (`> …`) rimangono citate,
e le righe indentate (tracce degli errori) vengono visualizzate come codice. Un riferimento a una nota (`~45`) rimane testo.

**Persone.** MantisBT conosce le persone per nome utente. Un placeholder ottiene quel nome utente e il nome reale;
MantisBT mostra gli indirizzi e-mail solo a coloro che possono vederli (di solito gli amministratori),
quindi con il token di un amministratore il wizard può abbinare più persone a account esistenti per
indirizzo e-mail.

Non importato: monitor, sponsor, flag adesivo, ETA e proiezione, e la cronologia delle etichette
e dei campi personalizzati.

**Limiti di velocità.** MantisBT non ne ha. Un import legge le segnalazioni 50 alla volta, quindi
ogni segnalazione una volta di più per le sue note, cronologia e relazioni, e ogni allegato.

#### Un intero server {#a-whole-server}

Per spostare tutti i progetti di un server, usa una **migrazione del server** invece del wizard per progetto:
una pagina che elenca ogni progetto del server, li importa uno alla volta e mostra in ogni momento
(anche dopo un ripristino e per altri amministratori) quali progetti sono completi, falliti,
in attesa o non ancora iniziati. Un fallimento interrompe solo quel progetto; riprova quando la causa è
risolta.

1. **Amministrazione → Importazioni → Migrazioni di server → Nuova migrazione del server.** Scegli il tipo di
   server (ogni tracker sopra), inserisci l'indirizzo e il token (come nel suo wizard) e clicca
   **Collegamento di prova**, quindi **Crea**. *Crea progetti all'importazione* è attivo per default.
2. **La pagina della migrazione** elenca tutti i progetti del server, inclusi i sottoprogetti, con
   per progetto:
   - il **target**: un nuovo progetto, con una chiave e un nome proposti che non sono ancora in uso (modificali nella
     riga), o un progetto esistente;
   - **accesso** di un nuovo progetto: *Tutti* (i ruoli predefiniti, come per qualsiasi nuovo progetto) o
     *Solo le persone proprie* per un progetto che era privato nella fonte. In tal caso, il progetto non
     riceve il gruppo *utenti* nel ruolo Utenti; invece, dopo ogni importazione, le persone che appaiono
     in esso (autore della segnalazione, assegnata a, osservazioni) e possono accedere ricevono il ruolo Utenti. Aggiungi altri
     successivamente nei ruoli del progetto;
   - lo **stato**: non iniziato, in attesa (con la sua posizione nella coda), in esecuzione, completato, completato con
     avvisi, fallito o saltato, con i contatori e il log dell'ultima importazione.
3. **Importa** un progetto, o seleziona diversi e **Importa selezionati**. Le importazioni vengono eseguite **una alla volta**
   nell'ordine in cui le hai avviate, anche quando lasci la pagina; dopo un riavvio di BuggyWuggy
   la coda continua, e un'importazione in corso finisce come fallita: **Di nuovo** la esegue una volta di più
   e aggiunge solo ciò che manca. **Salta** segna i progetti che non vuoi.
4. **La mappatura** (scheda *Mapping*) è condivisa da tutti i progetti della migrazione e viene compilata man mano che
   vai: le etichette che un'importazione incontra ricevono la proposta del wizard (`type:bug` → tipo di segnalazione Bug,
   `priority/high` → priorità Alta, `component/…` → componente), e le persone della fonte
   vengono abbinate una volta (per indirizzo e-mail, altrimenti come placeholder) e poi vengono utilizzate per ogni prossimo
   progetto, così nessuno riceve un secondo placeholder. Le modifiche si applicano alle prossime importazioni; ciò che è
   stato importato rimane come era.
5. **Aggiorna i riferimenti.** Un riferimento a una segnalazione di un progetto che non è stato ancora importato
   diventa un collegamento alla fonte, e un collegamento o una dipendenza da esso attende. **Aggiorna i riferimenti**
   trasforma quei collegamenti in collegamenti alle segnalazioni importate e rende i collegamenti in attesa e
   le dipendenze, senza leggere nuovamente la fonte. Usalo quando l'ultimo progetto è completato (la pagina mostra quanti collegamenti attendono),
   o in mezzo.
6. **Concludi la migrazione** quando sei pronto: la pagina rimane come un record, in sola lettura.

**Il token di una migrazione** viene conservato, crittografato con la [chiave di importazione](#keys-for-secrets), in modo
che le importazioni possano procedere mentre sei lontano. Viene rimosso dopo 24 ore senza utilizzo e quando la
migrazione è completata o eliminata; la pagina chiede nuovamente il token. Eliminare una migrazione non elimina mai
i progetti che ha importato.

#### Progresso, riga di stato e registro {#progress-status-line-and-log}

Mentre un'importazione è in corso, **tutte le pagine di amministrazione mostrano una riga di stato** con il suo progresso e
cosa sta facendo, ad esempio *Segnalazione 12 di 140: #456*, o *In attesa del limite di velocità di api.github.com
fino alle 14:05*. La pagina dedicata all'importazione ha i contatori, un **Annulla l'importazione** pulsante e il registro.

Il registro può essere scaricato come file di testo con **Scarica il registro** sulla pagina dell'importazione
(`GET /api/v1/admin/import/jobs/{id}/log.txt`). Ogni riga del registro è anche scritta nel
registro dell'applicazione, sotto il logger `org.buggywuggy.import`, quindi con systemd:

```bash
journalctl -u buggywuggy | grep "Import job"
```

Nessuno riceve e-mail sulle segnalazioni importate. Le date sono quelle originali; l'entry di storia
*Importato da* ha la data e l'autore dell'importazione.

**Eseguire nuovamente.** **Correre di nuovo** sulla pagina di un'importazione la ripete con le stesse impostazioni. Le segnalazioni
che sono state importate prima non vengono importate nuovamente (neanche se sono cambiate nella fonte); vengono aggiunte solo le loro nuove osservazioni, e nuove segnalazioni vengono importate. Quando alcune segnalazioni sono fallite, l'importazione
finisce come *Fallita* con un avviso per segnalazione; eseguendola nuovamente vengono importate solo quelle. Le segnalazioni di un
progetto eliminato vengono considerate non importate.

**L'accesso token di un wizard non viene mai memorizzato**: non nel database e non nel registro.
BuggyWuggy lo mantiene in memoria per 24 ore, quindi **Correre di nuovo** funziona senza doverlo digitare; dopo un
riavvio ti verrà chiesto nuovamente. Una [migrazione del server](#a-whole-server) mantiene il suo token
crittografato, per al massimo 24 ore senza utilizzo.

### Progetti di esempio {#example-projects}

La pagina di configurazione aggiunge tre progetti di esempio, a meno che non disattivi **Aggiungi progetti di esempio**:
*Progetto di esempio* (`EX`), *Esempio con test* (`TEST`) e *Esempio con processi* (`PROC`).
Raccontano una storia negli ultimi due settimane: un cliente invia una mail che indica che la conferma del modulo di contatto non arriva, un test la riproduce e blocca un rilascio, e un processo onboarding di un nuovo dipendente. I testi sono nella lingua della pagina di configurazione (inglese, olandese, tedesco, francese, spagnolo, italiano, portoghese o ucraino; per altre lingue viene utilizzato l'inglese).

Le persone di esempio (`ex.robin`, `ex.tess`, … e il cliente Sam Peters) non possono accedere: non hanno una password. Non è stata inviata alcuna e-mail o webhook per nulla negli esempi.

Sotto **Amministrazione → Importazioni → Progetti di esempio** puoi rimuoverli: i tre progetti con tutte le loro segnalazioni, e le persone di esempio (una persona che è ancora utilizzata altrove viene disattivata invece). Puoi aggiungerli nuovamente lì, fintanto che nessun altro progetto utilizza le chiavi `EX`, `TEST` o `PROC`.

### Donazione {#donation}

BuggyWuggy è un software open source, ma svilupparlo e supportarlo richiede tempo. Le organizzazioni possono supportarlo con una donazione annuale opzionale tramite
[Open Collective](https://opencollective.com/buggywuggy), che mantiene un registro pubblico di ciò che entra e a cosa viene utilizzato, e invia le ricevute. Una donazione include un *codice di donazione* per un anno. Sotto il modulo di login, **Supporta lo sviluppo continuo di BuggyWuggy** indica se questa installazione supporta il progetto:

- *Non supporta ancora — Diventa un sostenitore di BuggyWuggy!* quando non è mai stato inserito alcun codice di donazione;
- *Sostenitore attivo — Grazie per aver supportato BuggyWuggy!* mentre il codice di donazione è valido, con il nome dell'azienda quando è stato fornito con la donazione (solo sulla pagina di login di questa installazione, mai in una lista pubblica);
- *Supporto scaduto — Rinnova la tua contribuzione annuale per continuare a supportare lo sviluppo di BuggyWuggy* quando tutti i codici di donazione sono scaduti.

*Fai clic qui per ulteriori informazioni* spiega perché le donazioni sono importanti. Il collegamento porta, dopo aver effettuato l'accesso come amministratore, a **Amministrazione → Donazione** (le pagine di amministrazione mostrano la stessa richiesta mentre non c'è un codice di donazione valido):

1. Scegli il paese (digita per cercare) e il numero di utenti (di default il numero di account attivi). La contribuzione suggerita è di 7 € per utente al mese nei Paesi Bassi, e altrove in proporzione al prezzo di un Big Mac lì (l'indice Big Mac di The Economist, incluso con BuggyWuggy, ultima indagine). La pagina mostra l'importo annuale nella valuta locale e in euro, la valuta del collettivo (convertito con le quotazioni dell'indagine). Compagnia, contatto, e-mail e telefono sono opzionali: una donazione può essere anonima.
2. **Dona tramite Open Collective** assegna a questa donazione un nuovo segreto *challenge* e un riferimento pubblico derivato da esso (ad esempio `D-4RTA-P0ZC-7K2D-QX9M`), e apre il sito della donazione
(`BUGGYWUGGY_DONATION_SITE`, `/start`), che passa a Open Collective con l'importo, un intervallo annuale e il riferimento come tag. Paghi lì, come ospite o *incognito* se preferisci; una contribuzione ricorrente annuale si rinnova da sola.
3. Open Collective invia il browser indietro (tramite il `/done` del sito della donazione) a questa pagina.
Prima di ciò potrebbe mostrare *Fai attenzione ... la tua richiesta sta per essere reindirizzata a donate.buggywuggy.org*: Open Collective lo chiede per ogni sito che non è nella sua lista di siti attendibili; se lo fa, scegli **Continua**.
Una volta pagata la donazione, il banco delle donazioni del progetto firma un codice per il riferimento e lo mette sul sito della donazione (`/codes/<reference>`). BuggyWuggy lo recupera da solo: subito quando il browser torna, ogni pochi minuti nelle ore successive, poi quotidianamente per 30 giorni. **Controlla ora** recupera subito. Il codice è valido per un anno.
4. **Rinnovo**: un mese prima che il codice scada, BuggyWuggy cerca quotidianamente un nuovo codice dello stesso riferimento (una contribuzione ricorrente). Quando non ne è arrivato nessuno due settimane prima della fine, invia una mail agli amministratori una volta.

BuggyWuggy contatta il sito delle donazioni solo per una donazione iniziata da un amministratore, e solo mentre aspetta il suo codice; non invia nient'altro che il riferimento. Il challenge non lascia mai l'installazione tranne che come prova nelle mail di feedback: il riferimento è pubblico, ma solo l'installazione che detiene il challenge può mostrare che un codice è il proprio.

**La via manuale**, quando questa installazione non può raggiungere Internet o
`BUGGYWUGGY_DONATION_CODE_FETCH` è `false`: la pagina mostra il riferimento e il collegamento a Open Collective da aprire su un altro computer. Una volta pagato, apri
`https://donate.buggywuggy.org/codes/<reference>` lì (o invia il riferimento a
sales@buggywuggy.org), e incolla il codice sotto **Inserisci il codice di donazione**. I codici delle richieste di citazione prima di Open Collective (`BWL1-…`) possono essere inseriti lì anche.

**Registrazione**: ogni passo di una donazione è registrato da `org.buggywuggy.license.donation` con il suo
riferimento: l'URL di partenza, l'indirizzo completo da cui il browser è tornato (quello che Open Collective ha aggiunto), e ogni recupero del codice con il suo URL, stato e risultato. Con quel registratore attivo su
`DEBUG`, il sito delle donazioni mostra ogni indirizzo prima che vada avanti, per il test.

Mentre un codice di donazione è valido, ogni utente può inviare feedback a feedback@buggywuggy.org con **Aiuto → Invia feedback** (vedi la guida utente). La mail passa attraverso il proprio server di posta di BuggyWuggy, con Reply-To impostato sull'indirizzo e-mail dell'utente. Contiene il nome dell'utente, il nome utente e l'indirizzo e-mail, la compagnia della donazione (quando fornita), l'indirizzo e la versione di questa installazione, e il challenge e il codice di donazione, nel testo e negli header
`X-BuggyWuggy-Donor-Challenge` e `X-BuggyWuggy-Donor-Code`. Header `X-BuggyWuggy-Feedback`
è `compliment`, `bug` o `feature`. L'account condiviso di un build demo non può inviare feedback.

**Supporto e formazione** non sono legati alle donazioni: vengono offerti da Coderial BV, la parte commerciale dietro BuggyWuggy. Ogni utente può richiederli con
**Aiuto → Supporto e formazione**, inviati a `BUGGYWUGGY_SUPPORT_ADDRESS`.

L'illustrazione sulla pagina di accesso include il fumetto xkcd 2347 "Dependency" di Randall Munroe,
licenziato con CC BY-NC 2.5 e mostrato con l'attribuzione corrispondente. Non fa parte di BuggyWuggy:
dopo il primo avvio, BuggyWuggy lo scarica una volta da imgs.xkcd.com in
`<data directory>/cache/xkcd/` e lo serve da solo, così i visitatori non contattano mai xkcd.com. Quando
lo scaricamento fallisce (nessuna connessione internet), tenta nuovamente una volta al giorno e la pagina di accesso mostra solo
l'attribuzione nel frattempo. `BUGGYWUGGY_DONATION_COMIC_DOWNLOAD=false` disattiva lo scaricamento.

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
  directory `cache` non deve essere copiata: BuggyWuggy scarica nuovamente il suo contenuto quando manca. Con [allegati in archiviazione oggetti](#attachment-storage), i file allegati
  si trovano nel bucket invece.

Le chiavi proteggono i segreti nel database: conserva i backup della directory `secrets` (o delle
variabili o Secret che contengono le chiavi) separatamente dai backup del database dove puoi,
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

### Allegati {#attachment-files}

I file vengono archiviati sotto `<data directory>/attachments/` con nomi generati; il database
sa a quale allegato appartiene ogni file. I file vengono aggiunti o eliminati, mai
modificati, quindi una copia normale è sicura mentre BuggyWuggy è in esecuzione. Fai un backup del database **prima** e
dei file subito dopo; in questo modo ogni allegato nel backup del database ha il suo file:

```sh
rsync -a --delete /var/lib/buggywuggy/ /backup/buggywuggy-files/
```

Prima di avviare BuggyWuggy, ripristina i file nella directory dati, posseduti dall'utente
`buggywuggy`. I file presenti nella copia ma non più nel database non causano danni.

Con [allegati in archiviazione oggetti](#attachment-storage), esegui il backup del bucket (o della parte
sotto il prefisso) nello stesso modo, dopo il database: attiva la versionatura del bucket, o
copia il bucket in un altro bucket o su disco. Gli oggetti vengono aggiunti o eliminati, mai
modificati:

```sh
aws s3 sync s3://acme-buggywuggy/attachments/ /backup/buggywuggy-files/
```

Testa regolarmente la procedura di ripristino.

### Dalla interfaccia web {#from-the-web-interface}

**Amministrazione → Backup** crea e ripristina un backup completo senza accesso al shell: per spostare
BuggyWuggy su un altro server, per creare una copia di test della produzione o per tornare indietro dopo un errore.
Per i backup programmatori, continua a usare `pg_dump` e una copia della directory dei dati come sopra.

**Backup data** scarica `buggywuggy-<host>-<date>.zip` mentre BuggyWuggy continua a funzionare. Contiene:

- `database/<table>.copy`: ogni tabella, letta in uno snapshot coerente, nel formato `COPY` di PostgreSQL;
  BuggyWuggy non ha bisogno di `pg_dump` per esso. Le sessioni di login vengono escluse.
- `attachments/`: ogni file allegato di quel snapshot.
- `manifest.json`, scritto per ultimo: la versione di BuggyWuggy e del database, se è un'installazione demo, chi ha creato il backup e quando, un checksum SHA-256 di ogni altro file, e un
  hash SHA-256 di ogni [chiave per i segreti](#keys-for-secrets) (non le chiavi stesse). Un download
  interrotto non ha manifest e non può essere ripristinato.

Sotto il pulsante, *Chiavi per i segreti* elenca le chiavi (autenticazione a due fattori, webhook, server di IA,
archiviazione degli allegati e importazioni) e da dove proviene ciascuna: *Variabile ambiente*, *File (…_FILE)* o *Cartella dei segreti*,
con la variabile o il file. Le chiavi stesse non vengono mai mostrate e non sono nel backup: tienile
sicure separatamente.

Il file zip contiene ogni hash della password, indirizzo e-mail e segnalazione con accesso limitato: tienilo
altrettanto sicuro del server.

**Ripristina dati** chiede un tale zip e controlla tutto prima che qualsiasi cambiamento avvenga: il formato,
ogni checksum, che il backup non sia di una versione più recente di BuggyWuggy (un backup di una versione più vecchia
viene aggiornato dalle normali migrazioni), che un backup demo vada a un'installazione demo e uno normale a un'installazione normale, e che ci sia abbastanza spazio su disco. La pagina dice poi cosa
contiene il backup e cosa succede all'autenticazione a due fattori e ai webhook:

- **Le stesse chiavi** (sempre quando ripristini sul server che ha creato il backup): tutti
  mantengono l'autenticazione a due fattori, i webhook mantengono i loro segreti, e il server di IA mantiene la sua chiave API.
  Tutte sono come erano al momento del backup.
- **Altre chiavi** (un altro server): l'autenticazione a due fattori viene reimpostata (gli utenti la reimpostano al loro
  prossimo login), i webhook vengono disattivati senza un segreto, e la chiave API del server di IA
  viene rimossa (inseriscila nuovamente sotto **Amministrazione → Server di IA**; i backup di BuggyWuggy 3.2.3 e
  versioni più vecchie non registrano questa chiave, e allora la chiave API viene mantenuta). Per evitare questo, dà al nuovo
  server le chiavi dell'antico prima del ripristino, con BuggyWuggy fermo: copia la directory `secrets`,
  o usa `secrets export` (vedi [Chiavi per i segreti](#keys-for-secrets)).

Dopo un ripristino, BuggyWuggy continua a controllare le proprie chiavi all'avvio, non quelle del backup.

Per confermare, digita `RESTORE` e la tua password (e il codice del tuo secondo fattore se ne hai
uno; gli amministratori che si loggano con il segnale singolo devono aver effettuato l'accesso al massimo 15 minuti
fa). Durante il ripristino ogni pagina mostra il suo progresso e l'API risponde 503; i lavori in background
si sospendono. BuggyWuggy carica il backup in uno schema separato `bw_restore`, lo aggiorna lì,
poi memorizza gli allegati del backup accanto a quelli correnti (saltando quelli che già ha), e
poi sostituisce tutti i dati in una transazione. Solo dopo ciò elimina gli allegati che aveva solo i dati sostituiti. Se qualcosa fallisce, i dati e gli allegati rimangono come erano. Le mail,
le notifiche e le chiamate webhook che erano ancora in attesa nel backup non vengono inviate. Dopo ciò tutti vengono disconnessi, e si loggano con gli account del backup.

**Verifica gli allegati esistenti con SHA-256.** Un allegato che è già archiviato con la dimensione del file del backup
viene contato come quel file: il suo nome è una chiave casuale che non viene mai usata
per altri contenuti. Un file che è stato danneggiato senza cambiare la sua dimensione (un disco difettoso, un blocco mezzo sovrascritto) rimarrebbe danneggiato. Seleziona *Verifica gli allegati esistenti con SHA-256*
per leggere ogni tale file, confrontarlo con il checksum nel backup e sostituire uno danneggiato con la copia del backup. Il ripristino dura quindi più a lungo: tutti gli allegati vengono letti una volta, dal bucket con [S3](#attachment-storage). L'ultimo ripristino sulla pagina dice quanti file sono
stati sostituiti.

**Dove l'upload attende.** Il zip caricato viene conservato in `<data directory>/restore/` finché
il ripristino non inizia o scegli un altro file. Con [allegati in S3](#attachment-storage) viene
archiviato nel bucket, sotto `restore/` (`BUGGYWUGGY_S3_RESTORE_PREFIX`), con una copia funzionante nella directory temporanea: su una piattaforma senza disco persistente non è necessario un volume per esso. Un nuovo upload elimina il precedente.

Requisiti:

- l'utente del database può creare uno schema nel database (è il proprietario, come in
  [Preparazione del database](#preparing-the-database)); il controllo lo dice quando non è possibile;
- spazio libero sul disco per il file zip caricato (nella directory dati, o con S3 nella directory temporanea)
  e, quando gli allegati sono archiviati nella directory dati, per gli allegati del backup, che vengono archiviati accanto a quelli correnti;
- un proxy inverso che permette il caricamento del file zip: i template in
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
| `/actuator/health/liveness` | `UP` mentre l'applicazione stessa è in esecuzione, anche quando il database è inattivo: per un probe di vitalità, in modo che un'interruzione del database non lo riavvii. |
| `/actuator/health/readiness` | `UP` quando l'applicazione è avviata e il database risponde: per un probe di prontezza. |
| `/actuator/info` | Informazioni di base sull'applicazione. |
| `/api/docs` | Documentazione interattiva dell'API. |
| `/api/openapi` | La descrizione OpenAPI dell'API REST, per generare client API. |

L'applicazione registra i log in uscita standard. Con systemd, visualizzalo con `journalctl -u buggywuggy`.

## Risoluzione dei problemi {#troubleshooting}

**L'applicazione non parte: "Connection refused" o "password authentication failed".**
Controlla `BUGGYWUGGY_DB_URL`, `BUGGYWUGGY_DB_USER` e `BUGGYWUGGY_DB_PASSWORD`, e verifica che
PostgreSQL accetti connessioni da questo host (`pg_hba.conf`).

**"permission denied to create extension pg_trgm".**
Abilita l'estensione una volta come superutente (vedi [Preparing the database](#preparing-the-database))
e ripartire.

**"BuggyWuggy non è partito: manca o è errata una chiave per i segreti nel database".**
Una chiave che ha crittografato i segreti nel database è andata persa, o è stata fornita un'altra chiave (ad esempio
dopo un trasferimento su nuovi hardware o su Kubernetes, o una directory dei dati persa). Restituisci la chiave originale;
il messaggio indica la variabile e il file che ha cercato. Non permettere a BuggyWuggy di crearne una
nuova: vedi [Keys for secrets](#keys-for-secrets), anche per ciò da fare quando la chiave è veramente
persa.

**"Non esiste alcuna chiave … BUGGYWUGGY_SECRETS_GENERATE è falso".**
Un'installazione nuova senza chiavi: genera quelle con `java -jar buggywuggy.jar secrets generate`
e forniscile come descritto in [Keys for secrets](#keys-for-secrets).

**Su Kubernetes: "Invalid value '${BUGGYWUGGY_PORT:8080}' for configuration property 'server.port'".**
Kubernetes fornisce a ogni pod le variabili per ogni Service nel suo namespace; per un Service chiamato
`buggywuggy` una di esse è `BUGGYWUGGY_PORT=tcp://…`, che BuggyWuggy legge come porta. Imposta
`enableServiceLinks: false` nella specifica del pod, come fanno gli [esempi](#running-on-kubernetes).

**Non arrivano e-mail.**
Apri **Amministrazione → E-mail**. Se dice che l'invio e-mail non è configurato, imposta
`buggywuggy.mail.host` e riavvia. Altrimenti usa **Invia e-mail di prova**: un messaggio di errore dal
server e-mail viene mostrato subito. Le e-mail che hanno fallito ripetutamente vengono elencate con il loro errore e
possono essere inviate di nuovo. Controlla anche che gli utenti abbiano un indirizzo e-mail, non abbiano disattivato le notifiche
nella loro profilazione, e ricorda che le e-mail vengono combinate e inviate dopo un minuto di silenzio.

**Il log dice "a template could not be written".**
BuggyWuggy non ha trovato un file di configurazione e potrebbe non crearne uno nella posizione indicata nel messaggio.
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
GitLab sotto *Preferenze → Access tokens* (ambito `read_api`). Per Jira Cloud, inserisci l'indirizzo e-mail dell'account che possiede il token API; per un token di accesso personale di Jira, lascia vuoto l'username. Redmine ignora le chiavi API, e gli username e le password, finché un amministratore non attiva
*Enable REST web service* (*Amministrazione → Impostazioni → API*). Trac risponde "No XML-RPC
interface" quando il plugin TracXMLRPC è mancante o disattivato, e "may not read" quando l'utente non ha il permesso XML_RPC. Per un
repository privato l'utente del token deve poter vedere il repository; per un'organizzazione GitHub che lo richiede, il
token deve essere anche approvato (o autorizzato con SSO) dall'organizzazione.

**Un import sembra bloccarsi.**
Guarda la riga di stato: probabilmente attende il limite di velocità del source, e dice fino a
quando. Gli import di GitHub attendono al massimo un'ora alla volta. Il log sulla pagina dell'import, o
`journalctl -u buggywuggy`, mostra cosa ha fatto l'ultima volta.

**Gli allegati di un import da GitHub non sono stati copiati.**
GitHub fornisce i file solo dei repository privati a un browser connesso. I testi mantengono i collegamenti ai file originali; il log elenca ogni file che non è stato copiato.

**Un import è "Interrupted".**
BuggyWuggy è stato fermato mentre l'import era in corso. Usa **Run again**: ciò che è già stato importato viene
saltato.

**Ho perso il token di configurazione.**
Riavvia BuggyWuggy. Finché non è stato creato un amministratore, un nuovo token viene scritto nel
log ad ogni avvio. Oppure imposta `BUGGYWUGGY_SETUP_TOKEN`.

**L'accesso funziona, ma ogni modifica fallisce con "403 Forbidden".**
Il browser deve restituire il cookie `XSRF-TOKEN` come header. Questo fallisce quando un proxy elimina i cookie o gli header, o quando BuggyWuggy è raggiunto attraverso diversi nomi host. Assicurati che gli utenti usino sempre un URL, e che il proxy passi i cookie senza modifiche.

**Gli utenti vengono disconnessi immediatamente dietro HTTPS, o non possono accedere su HTTP normale.**
`BUGGYWUGGY_SECURE_COOKIES=true` funziona solo su HTTPS. Usa `false` per installazioni di test su HTTP normale.

**"Too many failed login attempts".**
Aspetta 15 minuti, o fai in modo che un amministratore reimposti la password.
