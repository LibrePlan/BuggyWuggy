<!-- source: user-guide.md 3df722c5cee389322e46abd3e2fc6c5418106c0c machine -->
# Guida all'uso di BuggyWuggy {#buggywuggy-user-guide}

BuggyWuggy è un tracker di problemi: un posto dove un team registra, discute e segue i bug,
le attività e altri lavori. Se hai usato Jira, gran parte di esso ti sembrerà familiare.

> BuggyWuggy è in fase iniziale di sviluppo. Questa guida descrive ciò che funziona oggi. Le funzionalità che
> non sono presenti sono elencate alla fine.

## Indice {#contents}

1. [Concetti](#concepts)
2. [Login e logout](#logging-in-and-out)
3. [Navigazione](#finding-your-way-around)
4. [Progetti](#projects)
5. [Creare una segnalazione](#creating-an-issue)
6. [La pagina della segnalazione](#the-issue-page)
7. [Lavorare su una segnalazione](#working-on-an-issue)
8. [Sottotitoli ed epici](#sub-tasks-and-epics)
9. [Osservazioni](#comments)
10. [Tracciamento del tempo](#time-tracking)
11. [Formattare il testo con Markdown](#formatting-text-with-markdown)
12. [Allegati](#attachments)
13. [Collegare le segnalazioni](#linking-issues)
14. [Seguire le segnalazioni](#watching-issues)
15. [Segnalazioni con accesso limitato](#restricted-issues)
16. [Test](#tests)
17. [Processi](#processes)
18. [Cercare segnalazioni](#searching-for-issues)
19. [Il consiglio](#the-board)
20. [Filtri salvati](#saved-filters)
21. [Esportare e stampare](#exporting-and-printing)
22. [Il tuo profilo](#your-profile)
23. [Notifiche e-mail](#e-mail-notifications)
24. [Impostazioni del progetto](#project-settings)
25. [Permessi: perché non posso…?](#permissions-why-cant-i)
26. [Inviare feedback ai sviluppatori](#sending-feedback-to-the-developers)
27. [Non disponibile ancora](#not-available-yet)

## Concetti {#concepts}

| Termine | Significato |
|---|---|
| **Progetto** | Un insieme di segnalazioni, ad esempio un prodotto o un team. Ogni progetto ha una breve **chiave**, ad esempio `BUG`. |
| **Segnalazione** | Un pezzo di lavoro: un bug, un compito, una storia… Ogni segnalazione ha una **chiave** composta dalla chiave del progetto e da un numero, ad esempio `BUG-12`. |
| **Tipo di segnalazione** | Il tipo di segnalazione: **Epica**, **Storia**, **Funzionalità** (una nuova capacità o un miglioramento), **Compito**, **Bug** o **Sottotitoli**. |
| **Stato** | Dove si trova la segnalazione nella sua vita: **Aperta**, **In corso**, **Riaperta**, **Risolta** o **Chiusa**. |
| **Risoluzione** | *Perché* una segnalazione è completata: **Fissato**, **Non verrà corretto**, **Duplicato**, **Non può essere riprodotto** o **Fatto**. Una segnalazione senza una risoluzione è *non risolta*. |
| **Priorità** | Quanto importante è la segnalazione: **Massima**, **Alta**, **Media** (il valore predefinito), **Bassa**, **Minima**. |
| **Assegnata a** | La persona che lavora sulla segnalazione. |
| **Autore della segnalazione** | La persona che ha segnalato il problema (normalmente chi l'ha creata). |
| **Osservatore** | Qualcuno che segue una segnalazione. |
| **Ruolo del progetto** | Un ruolo come *Sviluppatori* o *Direttori di bilancio*. I ruoli sono gli stessi in ogni progetto, ma chi ha un ruolo è definito per progetto. |
| **Schema di permesso** | Dice per ogni permesso quali ruoli (o gruppi, utenti…) lo detengono. Uno schema appartiene a un **progetto**, non a una persona: ogni progetto utilizza uno schema, e diversi progetti possono condividerlo. |
| **Etichette, componenti, versioni** | Modi opzionali per raggruppare le segnalazioni. Le etichette sono parole libere; i componenti (parti del prodotto) e le versioni sono definite per progetto dagli amministratori del progetto. |

## Accedere e disconnettersi {#logging-in-and-out}

Apri BuggyWuggy nel tuo browser e accedi con il nome utente e la password che l'amministratore ti ha fornito. Se provi ad aprire una pagina senza essere connesso, dopo l'accesso sarai indirizzato direttamente a quella pagina.

Per disconnettersi, fai clic sul tuo nome nell'angolo in alto a destra e scegli **Esci**. L'accesso rimane valido per un certo numero di ore di inattività (di default 8); dopo di che ti verrà richiesto di accedere nuovamente.

Dopo diversi tentativi di accesso falliti, l'accesso è bloccato per un po'. Aspetta 15 minuti o chiedi all'amministratore di reimpostare la tua password.

### Autenticazione a due fattori {#two-factor-login}

Il tuo amministratore può far sì che BuggyWuggy richieda un secondo fattore: dopo la tua password, un codice di 6 cifre da un'app per l'autenticazione sul tuo telefono, come Aegis, FreeOTP, Google Authenticator o Microsoft Authenticator.

La prima volta, BuggyWuggy mostra un wizard:

1. **Scan**: scansiona il codice QR con l'app. Se non puoi, digita la chiave sotto nel codice QR nell'app.
2. **Verifica**: inserisci il codice che l'app mostra ora per BuggyWuggy.
3. **Codici di recupero**: salva i 10 codici di recupero (**Copia** o **Scarica**) in un posto sicuro, non sul tuo telefono. Ogni codice ti permette di accedere una volta quando non hai il telefono. Vengono mostrati solo una volta.

Dopo, ogni login richiede il codice corrente dall'app. Invece di esso puoi inserire un codice di recupero; BuggyWuggy ti dice allora quanti ne hai rimasti. Perduti il telefono o hai esaurito i codici di recupero? Chiedi all'amministratore di reimpostare l'autenticazione a due fattori: al prossimo login passerai nuovamente attraverso il wizard.

## Trovare la strada {#finding-your-way-around}

La barra in alto di ogni pagina contiene:

- **BuggyWuggy** (il logo): torna alla pagina principale.
- **Progetti**: tutti i progetti che puoi vedere.
- **Segnalazioni**: la pagina di ricerca, aperta con le segnalazioni assegnate a te che non sono ancora risolte.
- **La casella di ricerca**: digita una chiave di segnalazione come `BUG-12` e premi Invio per aprire subito quella segnalazione.
  Digita qualsiasi altra cosa per cercarla.
- **Amministrazione**: solo per gli amministratori di BuggyWuggy; vedi la
  [Guida all'installazione](installation.md#administration).
- **Aiuto**: questa guida per l'utente, la guida per gli amministratori (per gli amministratori), la licenza di
  BuggyWuggy (GNU AGPL) e **BuggyWuggy**: la versione, dove ottenere il codice sorgente,
  e se questa installazione supporta il progetto, e
  [**Invia feedback**](#sending-feedback-to-the-developers) e
  [**Supporto e formazione**](#support-and-training). Ogni link si apre in una nuova scheda. Il
  campo di ricerca in alto (premi **/** per saltare a esso) elenca le sezioni che
  contengono tutte le parole che digiti e segna ogni occorrenza nel testo; **Invio**
  e **Maiuscola+Invio** vanno alla prossima e alla precedente.
- **Il tuo nome**: il menu con **Profilo** e **Esci**.

Ogni segnalazione e ogni ricerca ha il proprio indirizzo (URL). Puoi segnalarlo o inviarlo a
un collega.

## Progetti {#projects}

**Progetti** elenca i progetti a cui hai accesso. Usa il campo di ricerca per trovare un progetto per
nome o chiave, e fai clic su un progetto per aprirlo. **Board**, a destra di ogni progetto, apre il suo
[board](#the-board).

Una pagina del progetto mostra il nome, la chiave, il responsabile e la descrizione del progetto, e le sue segnalazioni con quelle aggiornate di recente in primo piano. Da qui puoi:

- **Crea segnalazione**: crea una nuova segnalazione in questo progetto.
- **Board**: apri il [board](#the-board) del progetto.
- **Cerca segnalazioni**: apri la pagina di ricerca per questo progetto, mostrando le sue segnalazioni non risolte.
- **Impostazioni del progetto**: solo per gli amministratori del progetto; vedi [Impostazioni del progetto](#project-settings).

### Creare un progetto {#creating-a-project}

Se sei autorizzato a creare progetti (di default solo gli amministratori), la pagina **Progetti**
ha un pulsante **Crea un progetto**. Inserisci:

- **Nome**: ad esempio *Customer Portal*.
- **Chiave**: 2–10 caratteri; inizia con una lettera, seguita da lettere, cifre o `_`. BuggyWuggy suggerisce una chiave dal nome (*Customer Portal* → `CP`), che puoi modificare. La chiave diventa parte di ogni chiave della segnalazione, quindi tienila breve.
- **Descrizione** (opzionale).

Diventi il responsabile del progetto.

## Creare una segnalazione {#creating-an-issue}

Scegli **Crea segnalazione** su una pagina del progetto. Compila i seguenti campi:

| Campo | |
|---|---|
| **Tipo** | Obbligatorio. È selezionata per default la voce Task. |
| **Epic** | Per una storia, funzione, task o bug: l'epic a cui appartiene. Opzionale; può essere impostata anche in un secondo momento ([Cambiare il tipo o il padre](#changing-the-type-or-parent)). |
| **Sommario** | Obbligatorio. Una riga che descrive di cosa tratta la segnalazione. |
| **Descrizione** | Dettagli: passaggi per riprodurre il problema, comportamento atteso e reale, contesto. |
| **Priorità** | Media, a meno che non si scelga diversamente. |
| **Assegnata a** | Visualizzato solo se è possibile assegnare le segnalazioni. Lasciare vuoto per non assegnare la segnalazione. |
| **Etichette** | Parole libere senza spazi. Premere Invio, spazio o virgola dopo ogni etichetta. |
| **Componenti**, **Fix versions** | Visualizzati solo se il progetto li ha. |
| **Data di scadenza** | Opzionale. |

Scegli **Crea**. La nuova segnalazione si apre con lo stato **Aperta**. Tu e l'autore della segnalazione la seguite automaticamente.

## La pagina della segnalazione {#the-issue-page}

Una pagina della segnalazione mostra:

- **Breadcrumb** in alto: progetto, la segnalazione principale (per le sottotask e le segnalazioni in un epico),
  e la chiave della segnalazione.
- **Sommario** come titolo.
- **Pulsanti di azione**: Modifica, passaggi del workflow come *Inizia il progresso*, Segui, Muovetevi!, e altro.
  La maggior parte dei pulsanti viene mostrata solo quando puoi usarli. **Muovetevi!** è sempre mostrato; quando non può
  essere usato è disattivato, e il **?** accanto a esso spiega il motivo.
- **Descrizione**.
- **Sottotask** o **Problemi in questo epico**, se presenti.
- **Allegati**.
- **Problemi collegati**.
- **Collegamenti esterni**, come le richieste di pull che si riferiscono a una segnalazione importata.
- **Osservazioni** e **Storia** come schede.
- A destra, **dettagli**: stato e risoluzione, tipo, priorità, assegnata a, autore della segnalazione,
  etichette, componenti, versioni, data di scadenza, l'urgenza di TaskWarrior (*click per vedere come viene
  calcolata, vedi [TaskWarrior urgency](taskwarrior.md)), e quando la segnalazione è stata creata, aggiornata e
  risolta. Per una segnalazione importata da un altro tracker, *Imported from* mostra da dove
  proviene, come `forgejo/website#12`, con un collegamento alla versione originale.

La scheda **Storia** elenca ogni modifica mai fatta alla segnalazione: chi ha modificato quale campo, quando,
da cosa e a cosa (vecchio valore → nuovo valore). Questo include modifiche di stato, collegamenti e allegati.
Per le etichette, i componenti e le versioni mostra i valori aggiunti (**+**, verde) e rimossi
(**−**, rosso). I problemi collegati, la segnalazione principale e i collegamenti ad altri tracker possono essere cliccati; i testi lunghi
come le descrizioni vengono interrotti dopo alcune righe, con **Mostra di più** per leggerli tutti.
La storia non può essere modificata.

Le chiavi delle segnalazioni continuano a funzionare anche quando la chiave del progetto cambia: `OLD-12` poi ti porta a `NEW-12`.

**Le segnalazioni importate** mantengono gli autori originali e le date, e la loro storia dall'altro
tracker. Ricevono un nuovo numero nel progetto; il numero originale viene mostrato come *Imported from*
e nella storia. Le persone che non hanno un account in BuggyWuggy vengono mostrate per nome, da un
account *placeholder* che non può accedere. Le sottotask da GitHub diventano sottotask (a un livello
di profondità) o collegamenti *relates to*.

## Lavorare su una segnalazione {#working-on-an-issue}

### Modifica {#editing}

Scegli **Modifica** per modificare il sommario, la descrizione, la priorità, le etichette, i componenti, le versioni interessate, le versioni di correzione e la data di scadenza. Scegli **Salva**. Vengono salvati e registrati nella cronologia solo i campi che hai effettivamente modificato.

Se qualcun altro ha modificato la segnalazione mentre stavi modificando, il tuo cambiamento non viene salvato. Vedi il messaggio *Modificata da un altro utente*, e la pagina mostra la versione più recente. Modifica nuovamente il tuo cambiamento. In questo modo nessuno sovrascrive accidentalmente il lavoro di un altro.

### Assegnazione {#assigning}

Se puoi assegnare segnalazioni, il campo **Assegnata a** a destra è un menu a discesa. Digita una parte di un nome per cercare, e scegli una persona o **Non assegnata**. Il cambiamento viene salvato immediatamente. Solo le persone che possono lavorare sulle segnalazioni del progetto (di default i *Sviluppatori* e *Amministratori* del progetto) possono essere assegnate.

### Assegnare a un gruppo {#assigning-to-a-group}

Una segnalazione può essere assegnata anche a un **gruppo**, come *Supporto* o *Seconda linea*, quando non è ancora chiaro chi la prenderà. La segnalazione attende quindi nella **coda** del gruppo finché uno dei suoi membri non la prende. Scegli il gruppo nel campo **Gruppo assegnato** a destra, o quando crei la segnalazione. Possono essere scelti solo gruppi con almeno un membro che può essere assegnato segnalazioni nel progetto, e devi avere lo stesso permesso per l'assegnazione.

Una segnalazione con un gruppo può essere in uno di tre stati:

| Assegnata a | Gruppo assegnato | Significato |
|---|---|---|
| una persona | — | Una segnalazione assegnata normalmente. |
| — | un gruppo | In coda: ogni membro del gruppo la vede sotto **Attendere nei miei gruppi** e riceve le mail relative. |
| una persona | un gruppo | Presa: quel membro sta lavorando su di essa; il gruppo rimane, quindi la segnalazione può tornare in coda. |

- **Prendi** (sotto i campi a destra) ti rende l'assegnatario. Puoi prendere una segnalazione quando sei un membro del gruppo *e* puoi essere assegnato segnalazioni nel progetto. Altrimenti il pulsante è disattivato, con un **?** che spiega il motivo.
- **Indietro a *gruppo*** (Rilascia) rimuove l'assegnatario, quindi la segnalazione attende nuovamente in coda. L'assegnatario può farlo, così come chiunque possa assegnare segnalazioni.
- Prendi e Rilascia appaiono nella **Storia** della segnalazione, come qualsiasi cambiamento dell'assegnatario.
- **Le mie segnalazioni** (il collegamento **Segnalazioni** in alto) mostra le segnalazioni *Attendere nei miei gruppi* sotto le tue segnalazioni. **Filtri** ha la stessa ricerca come scorciatoia.
- Quando un gruppo viene eliminato, le sue segnalazioni lasciano la coda (con un'entrata nella storia); una segnalazione che un membro aveva già preso rimane con quel membro. Un membro che lascia il gruppo mantiene le segnalazioni che ha preso.
- Quando una segnalazione si sposta in un altro progetto dove nessuno del gruppo può essere assegnato segnalazioni, lascia la coda del gruppo; la finestra di dialogo per lo spostamento ti avvisa in anticipo.

### Spostarsi nel flusso di lavoro {#moving-through-the-workflow}

I pulsanti del flusso di lavoro spostano la segnalazione in un altro stato:

| Pulsante | Da | A |
|---|---|---|
| **Avvia il progresso** | Aperto, Riaperto | In corso |
| **Ferma il progresso** | In corso | Aperto |
| **Risolve la segnalazione** | Aperto, In corso, Riaperto | Risolta |
| **Chiudi la segnalazione** | Aperto, In corso, Riaperto, Risolta | Chiusa |
| **Riapri la segnalazione** | Risolta, Chiusa | Riaperta |

Quando risolvi o chiudi una segnalazione, BuggyWuggy ti chiede la **risoluzione** (Done è
preselezionato). Quando una segnalazione viene riaperta, la sua risoluzione viene cancellata, quindi viene considerata come non risolta
nuovamente. Le segnalazioni risolte vengono visualizzate con la loro chiave barrata nelle liste delle segnalazioni.

### Spostare una segnalazione in un altro progetto {#moving-an-issue-to-another-project}

Scegli **Muovetevi!** per spostare una segnalazione in un altro progetto, ad esempio quando è stata segnalata nel posto sbagliato. Scegli il progetto; la finestra di dialogo mostra cosa cambia durante lo spostamento, e **Muovetevi!** sposta la segnalazione.

- La segnalazione riceve una **nuova chiave** nel progetto diverso (`BUG-12` diventa, ad esempio, `SUP-48`). Mantiene
  le sue osservazioni, allegati, cronologia, collegamenti, osservatori, autore della segnalazione e priorità. Gli stati condivisi rimangono gli stessi. Uno [stato personalizzato](#custom-statuses) appartiene al progetto di origine, quindi la segnalazione assume lo stato iniziale del flusso di lavoro del progetto di destinazione (normalmente *Aperta*). La finestra di dialogo mostra un'anteprima del cambiamento, e la cronologia della segnalazione lo registra.
- Nel vecchio posto rimane una **segnalazione chiusa con la vecchia chiave**, lo stesso sommario e risoluzione
  *Spostata*. Ha un commento *Spostata a SUP-48.*, un collegamento *spostata a*, e un avviso in alto, in modo che i vecchi collegamenti e i segnalibri continuino a puntare alla segnalazione. Questa segnalazione è chiusa per sempre: non può essere riaperta né spostata di nuovo. *Spostata* non è offerta come risoluzione quando risolvi una segnalazione da solo.
- **Componenti e versioni** vengono mantenuti quando l'altro progetto ha uno con lo stesso nome;
  altrimenti vengono rimossi. L'**assegnata a** viene mantenuta quando è possibile assegnare segnalazioni nell'altro progetto; altrimenti la segnalazione diventa non assegnata. Una segnalazione in un **epico** lascia l'epico.
- Gli osservatori della segnalazione ricevono una notifica dello spostamento.
- Per una segnalazione che è arrivata **per e-mail**, le risposte per e-mail vanno ora nella casella di posta del nuovo progetto; quando quel progetto non ha una casella di posta, continuano a passare attraverso la vecchia. Le risposte alle e-mail più vecchie, con la vecchia chiave nel loro oggetto, continuano ad arrivare alla segnalazione. La finestra di dialogo dice quale casella di posta viene utilizzata.

Non ogni segnalazione può essere spostata. Il pulsante **Muovetevi!** è allora disattivato; punta sul **?** accanto a esso per vedere il motivo, o clicca su di esso per venire qui:

- Una segnalazione che è già **stata spostata** (la segnalazione chiusa con la vecchia chiave) non può essere spostata.
- **Epici** non possono essere spostati, né **sottotitoli**, né segnalazioni che **hanno sottotitoli**: un padre e i suoi figli sono sempre nello stesso progetto.
- Devi avere il diritto di **eliminare segnalazioni** nel progetto in cui si trova la segnalazione (di default
  *Amministratori* del progetto), e di **creare segnalazioni** nel progetto in cui va. Solo
  tali progetti vengono offerti.
- Le segnalazioni in un **progetto archiviato** non possono essere spostate, e i progetti archiviati non vengono offerti.

### Eliminazione {#deleting}

Se puoi eliminare le segnalazioni, il menu **⋯** accanto ai pulsanti delle azioni ha **Elimina**. L'eliminazione
non può essere annullata:

- L'eliminazione di una segnalazione elimina anche i suoi sottotitoli.
- L'eliminazione di un'epica mantiene le segnalazioni al suo interno; esse non appartengono più a un'epica.

## Sottotitoli e epici {#sub-tasks-and-epics}

Le segnalazioni possono essere organizzate in tre livelli:

```
Epic                  – a large piece of work
 └── Story, Feature, Task, Bug – a standard issue
      └── Sub-task    – a small step of a standard issue
```

- Su una **segnalazione standard**, scegli **Crea una sottoattività** per suddividere il lavoro in passaggi.
- Su un'**epica**, scegli **Aggiungi una segnalazione all’epic** per creare una storia, una funzione, un compito o un bug all'interno di essa.

I figli vengono elencati sulla pagina del genitore con lo stato, e il genitore viene visualizzato
nei breadcrumb di ciascun figlio.

Quando crei una storia, una funzione, un compito o un bug con **Crea segnalazione**, puoi scegliere subito la sua
**Epic**.

### Modificare il tipo o il padre {#changing-the-type-or-parent}

Una segnalazione che dovrebbe essere un sottotitolo, o che dovrebbe appartenere a un'epica, può essere corretta in seguito. Seleziona **Tipo o padre** sulla segnalazione (o la penna accanto al suo tipo, o l'icona dell'albero accanto alla sua scheda sul consiglio). Il dialogo mostra il **Tipo**, e sotto di esso il campo che corrisponde al tipo:

- **Epica** per una storia, funzione, compito o bug: l'epica a cui appartiene, o vuoto se non ce n'è;
- **Segnalazione padre** per un sottotitolo: la storia, funzione, compito o bug di cui è un passo;
- niente per un'epica, che non ha padre.

Entrambi i campi suggeriscono solo segnalazioni dello stesso progetto che corrispondono. Un compito diventa un sottotitolo scegliendo *Sottotitolo* e il padre in un'unica operazione; un sottotitolo diventa un compito scegliendo *Compito* (e un'epica, se si vuole). Sotto i campi, il dialogo dice cosa cambierà. Entrambi i cambi appaiono nella cronologia della segnalazione.

Alcuni tipi non possono essere scelti; vengono visualizzati in grigio con la ragione:

- una segnalazione con sottotitoli (o un'epica con segnalazioni) mantiene il suo livello finché non li elimina;
- un'esecuzione del test rimane un'esecuzione del test, un processo rimane un processo, e nessun'altra segnalazione diventa una di queste; un passo di un processo rimane un sottotitolo del processo;
- un tipo il cui flusso di lavoro non include lo stato corrente della segnalazione.

Su un'epica, **Aggiungi una segnalazione esistente** inserisce una storia, funzione, compito o bug del progetto nell'epica; se si trova in un'altra epica, il dialogo lo indica prima del trasferimento. Modificare il tipo o il padre richiede il permesso *Modifica segnalazioni*.

## Osservazioni {#comments}

La scheda **Osservazioni** mostra la discussione su una segnalazione, partendo dalle più vecchie.

- **Aggiungi un commento**: digita nel campo in basso e scegli **Aggiungi un commento**, o premi
  **Ctrl+Enter** (**⌘+Enter** su un Mac). In seguito, seguirai automaticamente la segnalazione.
- **Modifica o elimina** il tuo commento con il menu **⋯** sul commento. I commenti modificati sono
  contrassegnati *modificati*. Gli amministratori del progetto possono modificare ed eliminare i commenti di chiunque.

Le osservazioni, come le descrizioni, possono essere formattate con Markdown: vedi la sezione successiva.

Aggiungere un commento aggiorna l'orario *Aggiornato* della segnalazione, ma non interferisce mai con qualcuno che sta modificando la segnalazione nello stesso momento.

## Tracciamento del tempo {#time-tracking}

Sotto ogni editor dei commenti c'è un campo **Time spent**: quanto tempo è stato impiegato per il lavoro. Digita i giorni, le ore e i minuti, in qualsiasi ordine, con o senza spazi:

| Digiti | Significa |
|---|---|
| `15h`, `13m`, `1h 30m`, `2h30m` | ore e minuti |
| `1.5h`, `0,5d` | decimali per giorni e ore |
| `4d` | 4 giorni di 8 ore (la lunghezza del giorno è impostata dall'amministratore di BuggyWuggy) |
| `2` | un numero nudo è in ore |
| `0` | nessun tempo, di proposito |

Il campo mostra cosa ha letto mentre digiti (*= 32h*), o cosa non va. I tempi vengono archiviati
in minuti, al massimo 999 ore per commento, e sempre visualizzati in ore e minuti: un orologio con
*1h 30m* accanto alla data del commento. Chiunque possa vedere il commento vede il tempo.

- **Modificare il tempo**: modifica il commento con il menu **⋯**. Puoi anche aggiungere un tempo a un
  commento più vecchio. Ogni modifica del tempo è nell'history della segnalazione.
- **Tempo obbligatorio**: un progetto può richiedere un tempo con ogni commento. Il campo ha allora un
  asterisco rosso, e **Add comment** rimane disabilitato finché non è stato compilato (`0` è accettabile). Un tempo
  che è obbligatorio può essere impostato a `0`, ma non rimosso.
- **Nessun tasso di costo ancora**: in un progetto che richiede tempo, puoi commentare solo una volta che un budget manager ha impostato il tuo tasso di costo. Fino ad allora l'editor è disabilitato, e il **?** accanto ad esso elenca i budget manager del progetto.

Le risposte per posta e i commenti importati non necessitano mai di un tempo.

### Budget e tassi di costo {#budgets-and-cost-rates}

I direttori di bilancio (di default il ruolo *Amministratori* del progetto, con il permesso *Direttore di bilancio*) vedono i costi del tempo. Nessun altro vede i tassi, i costi o i budget: non sulla pagina della segnalazione, nelle mail, tramite l'API o nei webhooks.

- **Impostazioni del progetto → Bilancio**: il bilancio del progetto (vuoto per nessun bilancio), se è richiesto il tempo e il **tasso di costo** (un importo per ora) di ciascuna persona che può inserire osservazioni nel progetto. Le persone senza un tasso vengono visualizzate per prime.
- **Chi è un direttore di bilancio**: i membri del ruolo *Amministratori* del progetto. Per dare a qualcuno questo diritto, aggiungilo a quel ruolo sotto **Persone e ruoli**; per rimuoverlo, rimuovilo. Dare questo diritto senza l'amministrazione del progetto non è ancora possibile nell'interfaccia web.
- **I tassi sono congelati all'incasso**: un tempo mantiene il tasso del momento in cui è stato inserito, quindi un nuovo tasso si applica solo al tempo incassato da allora. Il tempo incassato senza un tasso non ha costi e viene visualizzato come *ore senza un tasso di costo*. Una volta che quelle persone hanno un tasso, **Applica i tassi correnti dove necessario** (accanto a quella riga nell'*Overview*) assegna a quel tempo il loro tasso corrente e il relativo costo, dopo una conferma. Il tempo che aveva già un tasso lo mantiene.
- **Tempo e bilancio** nella colonna di destra di una segnalazione: il tempo e il costo della segnalazione (con i suoi sottotitoli, se li ha) e il bilancio del progetto: utilizzato e rimanente, con una barra che diventa arancione al 90 % e rossa se si supera il budget.
- **Spostare una segnalazione** in un altro progetto lascia il suo tempo e costo nel bilancio del progetto in cui è stato svolto il lavoro; il pannello lo mostra come *speso nel progetto ABC*.

## Formattare il testo con Markdown {#formatting-text-with-markdown}

Le descrizioni e le osservazioni vengono scritte in **Markdown**, il formato utilizzato da GitHub e GitLab. Il testo
senza alcun formattaggio rimane semplicemente come hai digitato: ogni interruzione di riga viene mantenuta.

Mentre digiti, un'**anteprima** accanto al testo mostra il risultato; quando c'è poco spazio,
passa tra **Scrivere** e **Anteprima** sopra al testo. La barra degli strumenti sopra al testo aggiunge il
formattaggio per te, intorno al testo selezionato o nel cursore: grassetto, corsivo, barrato,
codice, link, elenchi, un elenco di compiti, un citazione e un blocco di codice. **Ctrl+B**, **Ctrl+I** e **Ctrl+K**
(**⌘** su un Mac) rendono la selezione in grassetto, corsivo o un link; **Ctrl+Z** annulla l'azione.

| Digiti | Otteni |
|---|---|
| `**bold**`, `_italic_`, `~~struck~~` | **grassetto**, *corsivo*, barrato |
| `` `code` `` | `code`, per i nomi, i comandi e i brevi frammenti di codice |
| Una riga con tre backtick, il codice, e di nuovo tre backtick | Un blocco di codice |
| `# Heading`, `## Smaller heading` | Titoli |
| `- item` o `1. item` all'inizio delle righe | Un elenco puntato o numerato |
| `- [ ] to do` e `- [x] done` | Un elenco di compiti con caselle di controllo |
| `> text` | Una citazione |
| `[text](https://example.org)` | Un link; un indirizzo `https://…` nudo diventa un link da solo |
| `BUG-12` | Un link alla segnalazione BUG-12, quando esiste il progetto BUG |
| `![screenshot](attachment:screen.png)` | L'immagine `screen.png` dagli allegati della segnalazione |
| Una tabella con `\|` tra le colonne e una riga `\|---\|---\|` sotto l'intestazione | Una tabella |

**Le immagini** vengono visualizzate solo dagli allegati della segnalazione stessa: allega l'immagine prima,
poi seleziona il pulsante immagine nella barra degli strumenti e scegli, o digita `![description](attachment:file
name)`. Scrivi un nome di file con spazi come `<attachment:my screen.png>`. Un'immagine da un
altro sito web viene visualizzata come un link, in modo che leggere una segnalazione non comunichi ad altri server chi
sei. `[the log](attachment:server.log)` collega a un allegato che non è un'immagine.

L'HTML nel testo viene visualizzato come testo, non come HTML. Le notifiche e-mail mostrano lo stesso formattaggio;
le immagini appaiono lì come link.

## Allegati {#attachments}

Allega file, come screenshot, log o documenti, nella sezione *Allegati* di una segnalazione:

- Scegli **File di allegato** e seleziona uno o più file, oppure
- trascina i file dal computer e rilasciali sulla sezione *Allegati*.

Le immagini (PNG, JPEG, GIF e WebP) vengono visualizzate come anteprime; clicca su una per vederla ingrandita. Altri
file vengono elencati con la loro dimensione, chi li ha aggiunti e quando; clicca sul nome per scaricarli.
Per motivi di sicurezza, file come pagine HTML o disegni SVG vengono sempre scaricati, mai aperti in
BuggyWuggy stesso.

Esiste un limite massimo per la dimensione di ogni file (50 MB a meno che il tuo amministratore non l'abbia modificato); la sezione
mostra il limite mentre è vuota.

Per eliminare un allegato, scegli l'icona del cestino accanto ad esso, o nella preview di un'immagine.
L'aggiunta e l'eliminazione degli allegati vengono registrate nella cronologia della segnalazione. Gli allegati non possono essere
aggiunti a segnalazioni di progetti archiviati.

## Collegamento tra segnalazioni {#linking-issues}

I collegamenti mostrano come le segnalazioni si relazionano tra loro, anche tra progetti diversi. Le relazioni disponibili sono:

| Relazione | Vista dall'altra segnalazione |
|---|---|
| blocca | è bloccata da |
| si relaziona con | si relaziona con |
| duplica | è duplicata da |
| clona | è clonata da |

Per aggiungere un collegamento, seleziona **Link issue** nella sezione *SeGNALAZIONI COLLEGATE*:

1. Scegli la relazione, come vista da questa segnalazione. Ad esempio: *questa segnalazione* **blocca** …
2. In **Issue**, digita la chiave dell'altra segnalazione o alcune parole del suo sommario, e selezionala
   dalle suggerite.
3. Scegli **Link**.

Il collegamento appare su entrambe le segnalazioni, formulato da ciascun lato (*blocca BUG-2* su una, *è bloccata da
BUG-1* sull'altra), e viene registrato nella cronologia di entrambe. Per rimuovere un collegamento, utilizza il **✕**
accanto a esso.

Vedi solo i collegamenti alle segnalazioni a cui hai accesso.

## Seguire le segnalazioni {#watching-issues}

Scegli **Segui** su una segnalazione per seguirne le modifiche, e **Smetti di seguire** per smettere. Il numero accanto al pulsante indica quanti utenti seguono la segnalazione. Se puoi gestire gli osservatori, passando il mouse sul pulsante vengono visualizzati i loro nomi.

Automaticamente segui le segnalazioni che crei, quelle di cui sei l'autore della segnalazione e quelle su cui hai lasciato osservazioni.

Gli osservatori ricevono [notifiche via e-mail](#e-mail-notifications) sulle modifiche.

## Issue con accesso limitato {#restricted-issues}

La maggior parte delle segnalazioni è visibile a chiunque possa vedere il progetto. Una **segnalazione con accesso limitato**, ad esempio un problema di sicurezza o una questione riguardante una persona, è visibile solo a:

- il suo **assegnatario** e i membri del suo **gruppo assegnato** (vedi
  [Assegnare a un gruppo](#assigning-to-a-group));
- i suoi **osservatori**: persone e gruppi scelti per questa segnalazione;
- le persone con il permesso del progetto *Visualizza segnalazioni con accesso limitato* (di default gli *Amministratori* del progetto).

Per tutti gli altri la segnalazione non esiste: non compare nelle ricerche, nei filtri, nei conteggi, nel consiglio, in *Le mie segnalazioni* o nei collegamenti e sottotitoli di altre segnalazioni, e un collegamento diretto risponde *Non trovato*. Le sue osservazioni, gli allegati e la sua storia sono nascosti nello stesso modo. Le mail su di essa vanno solo a quelle persone che possono vederla, e i webhooks inviano solo la sua chiave e lo stato.

La colonna di destra della pagina della segnalazione mostra **Visibilità**: *Tutti nel progetto* o **Accesso limitato** con gli osservatori. **Cambia** apre un dialogo con un interruttore **Accesso limitato** e gli osservatori, dove puoi aggiungere persone e gruppi o rimuoverli. Solo i detentori di *Visualizza segnalazioni con accesso limitato* possono modificare questo; per gli altri il pulsante è disattivato con un **?**. Ogni modifica appare nella storia della segnalazione.

Cose da sapere:

- **L'autore della segnalazione non è un osservatore di default.** Aggiungilo quando deve continuare a seguire la segnalazione.
- Una segnalazione con accesso limitato in una lista mostra un **blocco** prima del suo sommario.
- Quando un **problema principale** è limitato e non puoi vederlo, la segnalazione mostra
  *una segnalazione con accesso limitato* al suo posto. Un'epica o una segnalazione indica quante segnalazioni con accesso limitato lascia fuori.
- Il tempo impiegato su una segnalazione con accesso limitato conta comunque nel budget del progetto e in *includendo i sottotitoli* del problema principale, senza dire ai direttori di bilancio quale segnalazione è.
- Quando una segnalazione con accesso limitato si sposta in un altro progetto, la segnalazione chiusa con la vecchia chiave che rimane indietro è limitata per le stesse persone.

## Test {#tests}

Un **caso di prova** è un test riutilizzabile: un nome, una descrizione e un elenco di passaggi. Ogni passaggio ha un'**azione** (cosa fare) e, opzionalmente, un **risultato previsto**. Un **esecuzione del test** è una segnalazione di tipo **Test** che esegue un caso di prova: ottiene una copia propria dei passaggi, e ogni passaggio ottiene un risultato.

### Scrittura dei casi di prova {#writing-test-cases}

Apri un progetto e seleziona la scheda **Test**. Elencano i casi di prova con il numero di passi
e le esecuzioni, e l'esito e la data dell'ultima esecuzione completa. Clicca sul nome per leggere i suoi passi.

Le persone con il permesso del progetto *Test creator* (di default i *Responsabili del progetto*)
usano **Nuovo caso prova**, e il menu **⋯** di un caso di prova per **Modifica**, **Copia**, **Archivia** e
**Elimina**. Per gli altri sono disattivati con un **?**. **Copia** chiede il **progetto** della
copia: questo progetto o un altro in cui sei un creatore di test. In un altro progetto la copia
mantiene il nome; nello stesso progetto inizia come *Copia di …*. Nell'editor:

- il nome deve essere unico nel progetto; la descrizione, le azioni e i risultati previsti sono
  Markdown;
- **Aggiungi un passo** aggiunge uno alla fine; le frecce spostano un passo in alto o in basso;
- *Risolve automaticamente l'esecuzione quando passa*: vedi di seguito.

Modificare un caso di prova non modifica mai le esecuzioni che esistono già: un'esecuzione completata mostra sempre ciò che è stato effettivamente testato. Un caso di prova che ha esecuzioni non può essere eliminato; **archivialo** invece. Un caso di prova archiviato non può più essere selezionato per una nuova esecuzione (attiva *Mostra casi di prova archiviati* per vederlo e ripristinarlo).

### Eseguire un test {#running-a-test}

Chiunque possa creare segnalazioni nel progetto può eseguire un test: **Crea segnalazione**, tipo **Test**, e
scegli il **Caso di test**. Il sommario diventa *Test: <name>*, che puoi modificare. Quando il
progetto non ha ancora casi di test, il tipo *Test* è disattivato nell'elenco.

La pagina della segnalazione mostra quindi il pannello **Procedura di prova**: il caso di test, una barra di progresso
(*5 / 7 eseguito, 1 non riuscito*) e per ogni passo l'azione, il risultato previsto e i pulsanti
**Passato**, **Non riuscito** e **Non eseguito**. Quando un passo non riesce, un campo **Nota** si apre per indicare cosa è andato
storto. Ogni passo mostra chi ha impostato il risultato e quando. I passi possono essere eseguiti in qualsiasi ordine.

I risultati possono essere impostati da chi ha eseguito il test **Assegnata a**, il suo **Autore della segnalazione** e le persone che possono **modificare** la
segnalazione. Per gli altri i pulsanti sono disattivati con un **?**.

Quando non c'è più alcun passo *non eseguito*, l'esecuzione è **completa**: *Passato* quando ogni passo è passato,
altrimenti *Non riuscito*. Impostare nuovamente un passo su *non eseguito* lo rende incompleto. Completare un'esecuzione
non cambia il suo stato: risolvi come qualsiasi altra segnalazione. Eccezione quando il caso di test ha
**Risolve automaticamente l'esecuzione quando passa**: un'esecuzione che passa viene quindi risolta come *Fatto*,
fornito che la persona che ha impostato l'ultimo risultato può effettuare la transizione della segnalazione. Un'esecuzione che non riesce mai viene risolta automaticamente.

Ogni risultato e la completazione appaiono nella cronologia della segnalazione, e gli osservatori li ricevono in una
mail *segnalazione aggiornata*. Il tipo di un'esecuzione non può essere modificato, e nessun'altra segnalazione può diventare un'esecuzione.
Spostata in un altro progetto, un'esecuzione mantiene i suoi passi e i risultati.

### Trovare le esecuzioni {#finding-runs}

Le liste delle segnalazioni e il consiglio mostrano lo stato di avanzamento di un'esecuzione come **5/7**: rosso quando un passo è fallito, con un segno di spunta o una croce quando completata. Nella ricerca, **Altro** contiene i filtri **Caso di test** (scegli prima un progetto) e **Esito test** (*Non completato*, *Passato*, *Fallito*). Il numero di esecuzioni sulla scheda Test collega alle esecuzioni di quel caso di test.

## Processi {#processes}

Un **processo** è un lavoro che diverse persone svolgono in un ordine fissato, ad esempio l'onboarding di un nuovo collega: l'IT crea l'account, poi la Finanza ordina un laptop mentre l'HR effettua un controllo di background, e quando entrambi sono completati il manager ha un incontro di benvenuto. Una **definizione di processo** descrive i passi una volta; ogni volta che lo **avvii**, BuggyWuggy crea una segnalazione di tipo **Processo** con un **sottotitolo per ogni passo**. Un passo diventa il lavoro di qualcuno solo quando i passi che **aspetta per** sono completati.

### Descrivere un processo {#describing-a-process}

Apri un progetto e seleziona la scheda **Processi**. Elencano le definizioni con il numero di
passi, i processi in corso e tutte le esecuzioni. Clicca su un nome per vedere il suo flusso.

Le persone con il permesso del progetto *Creatore di processi* (di default gli
*Amministratori* del progetto) utilizzano **Nuovo processo**, e il menu **⋯** per **Modifica**, **Copia**, **Archivia** e
**Elimina**. Per gli altri sono disattivati con un **?**. Nell'editor, per ogni passo:

- **Sintesi** e **Descrizione** (Markdown): diventano il sottotitolo del passo;
- **Chi lo esegue:** *un utente*, *un gruppo* (il passo attende nella coda del
  gruppo
  [queue](#assigning-to-a-group)), *un ruolo del progetto*, *chiunque avvia il processo*, o *scelto all'avvio* (l'utente che avvia il processo sceglie un utente o un gruppo). Un **ruolo del progetto** (come
  *Testers*) fa in modo che una definizione funzioni in ogni progetto: quando il processo inizia, il passo va
  al membro del ruolo in quel progetto. Un membro è un utente, o un gruppo intero (la sua coda); solo i membri che possono essere assegnati segnalazioni contano. Quando nessuno conta, la finestra di dialogo all'avvio dice
  se il ruolo è vuoto nel progetto, o ha membri che non possono essere assegnati segnalazioni (in tal caso
  assegna al ruolo *Utente assegnabile* nello schema dei permessi, o scegli qualcuno da solo);
- **Aspetta per:** i passi che devono essere fatti prima. Un nuovo passo aspetta il precedente, quindi
  un elenco semplice rimane semplice; scegli diversi passi per unire passi paralleli, o nessuno per
  un passo che inizia subito;
- **Durata** (opzionale), in giorni o ore di tempo calendario: la scadenza del passo, calcolata da
  quando diventa il turno di qualcuno;
- **Caso di test** (opzionale): il passo è un [esecuzione del test](#tests) di questo caso di test;
- **Nascosto:** solo la persona che ha avviato il processo, chiunque esegua il passo e le persone con
  *Visualizza segnalazioni con accesso limitato* possono vederlo (vedi [Segnalazioni con accesso limitato](#restricted-issues)).

Il **Flusso** accanto ai passi mostra il risultato come un albero: ogni passo rientrato in base al numero di passi
che lo precedono, con una freccia per i passi che aspetta. BuggyWuggy rifiuta una definizione
senza un passo che inizia subito, e un **loop** (un passo che aspetta se stesso, anche attraverso
altri passi). *Risolvere automaticamente il processo quando viene completato* risolve la segnalazione del processo come
*Fatto* quando l'ultimo passo è completato.

Modificare una definizione non modifica mai i processi già in esecuzione. Una definizione che è
stata avviata non può essere eliminata; **archiviala** invece.

### Avviare un processo {#starting-a-process}

**Crea segnalazione**, scegli il tipo **Processo** e seleziona il **Processo**. Quando i passi sono *selezionati all'inizio*, la finestra di dialogo chiede chi esegue ciascuno di essi. Per un passo assegnato a un **ruolo del progetto**, la finestra di dialogo mostra il solo membro del ruolo, oppure ti permette di scegliere uno dei suoi membri quando ce ne sono diversi; quando nessuno nel progetto ha il ruolo, puoi scegliere chiunque, con una nota per compilare il ruolo in *Impostazioni del progetto → Persone e ruoli*. Quando il progetto non ha processi, il tipo *Processo* è disattivato. Tu sei l'**iniziatore** del processo.

Chi esegue un passo è stabilito all'inizio: qualcuno che si unisce a un ruolo in un secondo momento non prende il controllo di un passo in corso. Il flusso mostra il ruolo, come in *Testatori: Piet Jansen*, finché il passo non viene riassegnato.

I passi che non attendono nulla vengono avviati immediatamente; gli altri sono **in attesa**. Un passo in attesa non ha ancora nessuno assegnato (il pannello mostra chi è *previsto*), viene escluso dalle liste di segnalazioni, *Le mie segnalazioni*, code di gruppo e il consiglio, e non può essere spostato nel flusso di lavoro: i suoi pulsanti sono disattivati con un **?** che indica i passi per cui attende. Su di esso puoi lasciare commenti. Nella ricerca, **Altro → Stato del passo del processo** trova i passi per stato, anche quelli in attesa.

Quando è il turno di un passo, l'utente o il gruppo assegnati vengono assegnati *dal processo* e ricevono la mail *È il tuo turno*. La pagina del passo dice *Parte del processo … — visualizza il flusso*.

### Fatto, rifiutato, escalation {#done-rejected-escalated}

Un passo è **fatto** quando la sua segnalazione è risolta con una risoluzione che **conta come fatta** (di default *Done* e *Fixed*; gli amministratori modificano questo in **Amministrazione → Deliberazioni**). I passi che attendono poi iniziano. Qualsiasi altra risoluzione, come *Won't Fix*, **rifiuta** il passo. Un passo con un caso di prova è fatto quando il test passa; il suo sottotitolo viene quindi risolto come *Done*.

Un passo rifiutato, un test fallito o una scadenza superata **escalate** il processo al suo iniziatore: il processo e il passo mostrano un banner rosso, il passo è rosso nel flusso, e l'iniziatore riceve la mail *Processo escalato*. Un passo in ritardo rimane con il suo assegnato, che può proseguire.

Il pannello **Processo** sulla segnalazione del processo mostra il flusso con lo stato di ogni passo, chi lo esegue, la sua scadenza e l'escalation. I passi nascosti che non puoi vedere appaiono come *Passo 3: nessun diritto di accesso*.

### Modificare un processo in esecuzione {#changing-a-running-process}

Solo l'**iniziatore** può modificare un processo in esecuzione, dal menu **⋯** di un passo o dai pulsanti
sotto il flusso (per gli altri sono disattivati con un **?**):

- **Riapri** un passo escalation: una segnalazione di un passo rifiutato viene riaperta;
- **Riassegna** un passo a un altro utente o gruppo, anche mentre attende;
- **Salta** un passo, con una ragione: i passi che attendono vanno avanti come se fosse stato completato, e la sua
  segnalazione viene chiusa;
- **Modifica la scadenza**, o rimuovila; una scadenza successiva termina un'escalation in ritardo;
- **Aggiungi un passo**, in attesa dei passi del processo, per un utente, un gruppo, un ruolo del progetto (risolto
  immediatamente, come all'inizio) o l'iniziatore;
- **Interrompi il processo**: i passi aperti e la segnalazione del processo vengono chiusi con *Won't Fix*.

Quando l'iniziatore viene disattivato, gli amministratori del progetto prendono il controllo di queste azioni e delle
mail di escalation. Quando ogni passo è completato o saltato, il processo viene **completato** e l'iniziatore riceve la mail *Processo completato*. I passi e il processo non possono essere spostati in un altro
progetto, cambiare il loro tipo, o uscire dal processo.

### Esportazione e importazione {#export-and-import}

Una definizione di processo può essere scritta in un file e letta nuovamente, per modificarla in un editor di testo, conservarla nel controllo delle versioni o utilizzarla in un altro progetto o installazione. Il file è in YAML e non contiene ID dei record: i passaggi si riferiscono l'uno all'altro tramite la **chiave**, le persone e i gruppi tramite il nome utente e il nome del gruppo, i casi di prova tramite il nome.

Ogni passaggio ha una **chiave**, visualizzata accanto al suo sommario nell'editor: lettere minuscole, cifre e `-`, al massimo 50 caratteri, unica all'interno della definizione. Lasciala vuota e BuggyWuggy ne crea una dal sommario (*Prepara il laptop* diventa `prepare-the-laptop`; un secondo
`prepare-the-laptop-2`). La chiave rimane invariata anche se il sommario cambia, così l'importazione sa che un passaggio è stato modificato piuttosto che sostituito.

Nel menu **⋯** di una definizione:

- **Esporta come YAML** scarica `<name>.process.yaml` (persone con *Creatore di processo* nel
  progetto, anche in un progetto archiviato);
- **Importa su questo...** sostituisce i passaggi, la descrizione e l'auto-risoluzione di questa definizione con
  un file; il nome rimane;
- **Salva come modello** aggiunge la definizione alla [libreria](#process-templates) (solo gli amministratori).

**Importa...** accanto a **Nuovo processo** crea una nuova definizione da un file. Nella finestra di importazione,
scegli un file o incolla il YAML e fai clic su **Verifica**. Niente cambia ancora: la finestra elenca ogni problema con la sua riga nel file, o cosa farebbe l'importazione: passaggi aggiunti, rimossi e modificati (con i campi che cambiano) e quanti processi in esecuzione ci sono; questi mantengono i propri passaggi. **Importa** (o **Sostituisci**) diventa disponibile solo dopo una verifica riuscita.

Un file da un'altra installazione spesso nomina persone, gruppi, ruoli o casi di prova che non esistono qui, e allora l'importazione viene rifiutata. Segna **Chiedi utenti, gruppi e ruoli mancanti all'inizio** per
trasformare quei passaggi in *scelti all'inizio* invece; un caso di prova mancante viene allora omesso nel suo passaggio. La verifica elenca quali passaggi questo influisce.

Il file:

```yaml
format: buggywuggy-process
version: 1
name: New employee
description: |
  Everything that must be arranged before the first working day.
autoResolve: true
steps:
  - key: account
    summary: Create the accounts
    assignee: { group: Support }
    duration: 8h
  - key: laptop
    summary: Prepare the laptop
    assignee: { user: piet }
    duration: 2d
  - key: intro
    summary: Introduction meeting
    assignee: chosen-at-start
    after: [account, laptop]
  - key: check
    summary: Check the access
    description: Log in with the new account and open every system on the list.
    assignee: initiator
    test: Login of a new employee
    hidden: true
    after: [intro]
```

| Campo | |
|---|---|
| `format`, `version` | Sempre `buggywuggy-process` e `1`. |
| `name`, `description`, `autoResolve` | Come nell'editor. `name` viene utilizzato solo per una nuova definizione e non deve essere ancora in uso nel progetto. |
| `steps` | 1 a 100 passaggi, nell'ordine dell'editor. |
| `key` | Opzionale; creato dal sommario quando non è presente. |
| `summary`, `description` | Obbligatori e opzionali, in formato Markdown. |
| `assignee` | `{ user: <username> }`, `{ group: <group name> }`, `{ role: <role name> }`, `initiator` o `chosen-at-start`. |
| `after` | Le chiavi dei passaggi per cui attende; `[]` o lasciato vuoto: inizia subito. |
| `duration` | Opzionale: `<n>h` o `<n>d`; un giorno è 24 ore di tempo calendario. |
| `test` | Opzionale: il nome di un caso di prova del progetto. |
| `hidden` | `true` per un passaggio nascosto; predefinito `false`. |

Un campo sconosciuto (un errore di battitura come `afer`) è un problema, non viene ignorato. Per sicurezza BuggyWuggy rifiuta i file più grandi di 1 MB, con più di un documento, YAML anchor e alias, e tag come
`!!java…`.

### Modelli di processo {#process-templates}

**Dal modello...** accanto a **Nuovo processo** apre la **libreria**: esempi inclusi con
BuggyWuggy (*Nuovo dipendente*, *Dipendente che lascia*, *Rilascio*, *Richiesta di modifica*, *Richiesta di acquisto*)
nella lingua del tuo profilo, e i modelli aggiunti dagli amministratori. Scegliendone uno apre
il dialogo di importazione con il modello, così puoi controllarlo e modificarlo prima dell'importazione. Gli
esempi danno passi a *chiunque inizi il processo*, a un ruolo del progetto (*Rilascio* e *Richiesta di modifica*: *Sviluppatori*, *Testatori*, *Proprietari del processo*; *Richiesta di acquisto*: *Direttori di bilancio*) o
lasciarli *scelti all'inizio*, così funzionano in ogni progetto subito: un ruolo che nessuno
ha ancora è richiesto all'inizio. *Nuovo dipendente* e *Dipendente che lascia* chiedono all'inizio, poiché quel lavoro non si adatta a un ruolo standard. I ruoli vengono trovati per nome: quando l'installazione ha rinominato uno, il controllo lo segnala. Dopo l'importazione la definizione resta indipendente: modificare il modello in seguito non lo modifica.

Gli amministratori gestiscono la libreria in **Amministrazione → Modelli di processo**; vedi la
[Guida all'installazione](installation.md#process-templates).

## Ricerca delle segnalazioni {#searching-for-issues}

Apri **Segnalazioni** nella barra superiore. La pagina mostra un elenco di segnalazioni e, sopra, le condizioni di ricerca. Ogni segnalazione mostra la *urgenza* di TaskWarrior (vedi [TaskWarrior urgency](taskwarrior.md)). Ogni modifica viene applicata immediatamente.

| Condizione | |
|---|---|
| **Testo** | Parole da cercare nel sommario, nella descrizione e nelle osservazioni. Ogni parola deve apparire; le parole corrispondono anche all'inizio di una parola più lunga (`migr` trova *migration*). Una chiave di segnalazione come `BUG-12` trova quella segnalazione. |
| **Progetto, Tipo, Stato, Priorità** | Scegli uno o più valori. Il filtro stato include gli stati personalizzati dei progetti selezionati, o da tutti i progetti a cui puoi accedere se non ne sono selezionati. Uno stato personalizzato è contrassegnato con la chiave del progetto. |
| **Assegnata a** | **L'utente corrente** (chiunque utilizzi la ricerca), **Non assegnata**, o persone nominate. |
| **Risoluzione** | **Irrisolto** (lavoro ancora aperto), **Risolta**, o qualsiasi. |
| **Etichette** | Una o più etichette; le segnalazioni con qualsiasi di esse corrispondono. |
| **Altro** | **Autore della segnalazione**, **Gruppo assegnato** (**Nei miei gruppi**, **Nessun gruppo** o uno dei tuoi gruppi), e intervalli di data per **Creato** e **Aggiornato**. |

All'interno di una singola condizione, i valori sono alternative (stato *Aperto* **o** *Riaperto*). Diverse condizioni devono corrispondere tutte (stato … **e** assegnata a …).

**Ordina per** sceglie l'ordine: rilevanza (quando si cerca del testo), aggiornato, creato, chiave, priorità, stato, data di scadenza o urgenza. Il pulsante accanto a esso passa tra crescente e decrescente.
**Condizioni chiare** rimuove tutte le condizioni.

Le condizioni di ricerca fanno parte dell'indirizzo della pagina, quindi puoi segnare un bookmark di una ricerca o inviare il suo link a un collega. Vedranno la stessa ricerca, limitata ai progetti a cui hanno accesso.

Trovi solo segnalazioni nei progetti che puoi vedere, e delle [segnalazioni con accesso limitato](#restricted-issues) solo quelle che puoi vedere.

## Il consiglio {#the-board}

Ogni progetto ha un **consiglio** kanban: aprilo con **Consiglio** nell'elenco dei progetti o nella pagina del progetto. Il consiglio mostra le segnalazioni non risolte del progetto e quelle risolte negli ultimi 14 giorni (l'amministratore può modificare questo numero), in **colonne**. Ogni colonna mostra le segnalazioni con uno o più stati, ad esempio *Da fare* (Aperta, Riaperta), *In corso* e *Fatto* (Risolta, Chiusa). Il numero accanto al nome di una colonna indica quante segnalazioni contiene; passa il mouse sul nome per vedere gli stati.

Una carta mostra il tipo, la chiave, il sommario, la priorità, l'assegnata a, l'epica e
[l'urgenza di TaskWarrior](taskwarrior.md). Clicca su una carta per aprire la segnalazione.

**Numeri** dividono il consiglio in corsie orizzontali: **Nessuno**, o una corsia per **Assegnata a**, **Epica** o **Priorità**. L'amministratore decide con quale opzione iniziare il consiglio; la scelta fatta sopra il consiglio viene ricordata nel tuo browser, per progetto. I sottotitoli si trovano nella corsia dell'epica del loro principale, e un'epica si trova nella sua propria corsia. Con le corsie **Assegnata a**, ogni gruppo di coda con segnalazioni in attesa ha la sua propria corsia (*Supporto Coda*); una segnalazione presa si trova nella corsia del membro che l'ha presa.

**Trascina una carta** per modificarla:

- **In un'altra colonna**: la segnalazione passa attraverso la transizione del workflow verso uno stato di quella colonna, come con i pulsanti di transizione sulla pagina della segnalazione. Quando diverse transizioni portano a quella colonna, o la colonna significa *fatto*, BuggyWuggy chiede quale transizione e quale risoluzione utilizzare. Quando nessuna transizione porta lì dallo stato della segnalazione, la carta torna indietro.
- **In un'altra corsia**: il campo della corsia cambia: l'assegnata a (per *Non assegnata* la rimuove e il gruppo assegnato; per un gruppo di coda la mette in quella coda, senza assegnata a), l'epica (per *Nessuna epica* la rimuove), o la priorità. Solo le segnalazioni standard possono spostarsi in un'altra epica; un sottotitolo segue il principale.
- **Su o giù**: l'ordine delle segnalazioni sul consiglio. L'ordine è lo stesso in ogni corsia e colonna: una segnalazione che sposti in alto in *Da fare* rimane sopra le altre quando si sposta.

Una trascinata può fare tutte e tre le cose contemporaneamente. Ogni cambiamento appare nella **Storia** della segnalazione, come lo stesso cambiamento fatto sulla pagina della segnalazione; un nuovo posto nell'ordine mostra come *Classifica: Classificata più in alto* o *Classificata più in basso*. Nessuno viene notificato via e-mail di un nuovo ordine.

Puoi anche spostare una carta con la tastiera: passa a essa con Tab, premi Spazio, spostala con le frecce e premi Spazio nuovamente (Esc annulla).

Hai bisogno degli stessi permessi per lo stesso cambiamento sulla pagina della segnalazione: *transizione* per un'altra colonna, *assegnare* per un'altra assegnata a, e *modificare* per un'altra epica, priorità o posizione. Senza nessuno di essi il consiglio è in sola lettura. Le segnalazioni con uno stato che non è in nessuna colonna non vengono mostrate; il consiglio allora dice quali sono quegli stati.

Gli amministratori del progetto impostano le colonne del consiglio sotto
[Impostazioni del progetto → Consiglio](#project-settings).

### Stati personalizzati {#custom-statuses}

Sotto **Impostazioni del progetto → Consiglio**, scegli **Aggiungi stato** per definire una fase come *In revisione*
o *Pronta per i test*. Sceglielo nel campo **Stati** di una colonna e salva. Puoi metterlo in
una sua colonna o condividere una colonna con altri stati.

Il primo stato personalizzato dà al progetto la sua copia del piano di lavoro condiviso. Gli stati personalizzati sono incompleti e appartengono solo a questo progetto. Appaiono nelle impostazioni del consiglio, nelle transizioni delle segnalazioni e nel [filtro di ricerca delle segnalazioni](#searching-for-issues). Da uno stato Done, riapri la segnalazione prima di spostarla a uno stato personalizzato.

Rimuovere una colonna lascia gli stati nel flusso di lavoro. Se rimuovi uno stato personalizzato che
le segnalazioni ancora utilizzano, scegli uno stato incompleto rimanente mappato a una colonna; quelle segnalazioni vengono
reassegnate e il cambiamento viene registrato nella loro cronologia. Per ripristinare il consiglio predefinito, prima
rimuovi gli stati personalizzati e salva. Il progetto mantiene il proprio schema del piano di lavoro.

Quando una segnalazione in uno stato personalizzato [si sposta in un altro progetto](#moving-an-issue-to-another-project),
assume lo stato iniziale del piano di lavoro della destinazione.

## Filtri salvati {#saved-filters}

Un **filtro** è una ricerca salvata.

- **Salva una ricerca**: imposta le condizioni, scegli **Salva filtro**, inserisci un nome, scegli
  chi può utilizzarlo e scegli **Salva**:
  - **Solo me**
  - **Tutti gli utenti registrati**
  - **Membri di un progetto**: tutti coloro che possono vedere il progetto scelto.
- **Usa un filtro**: apri il menu **Filtri**. Elenca *I miei filtri* e i filtri condivisi con te.
- **Modifica un filtro**: aprilo e modifica le condizioni. Il titolo mostra *Modificato*.
  - **Salva le modifiche** memorizza le nuove condizioni nel tuo filtro.
  - **Elimina le modifiche** ripristina le condizioni salvate.
  - **Salva come...** memorizza le condizioni come un nuovo filtro. Questo funziona anche per i filtri condivisi da qualcun altro.
- **Rinomina, condividi o elimina** il tuo filtro con il menu **⋯** accanto al titolo.

Un filtro con **Assegnata a: Utente corrente** mostra a ciascuna persona le proprie segnalazioni. Un filtro condiviso come *Le mie segnalazioni aperte* funziona quindi per tutti.

## Esportazione e stampa {#exporting-and-printing}

BuggyWuggy genera report in **PDF** o **ODT**. Un PDF è adatto per la stampa e l'invio; un ODT si apre in LibreOffice, Word e altri programmi per la gestione di testi, quindi puoi modificarlo prima di stamparlo.

| Report | Dove | Cosa contiene |
|---|---|---|
| **Script di test** | scheda *Tests* di un progetto → **⋯** accanto a un caso di prova → **Print test script** | I passi con caselle vuote da contrassegnare come *Passed* o *Failed*, spazio per le note, e campi per il tester, data, ambiente e firma. Da compilare su carta. |
| **Report di test** | un'esecuzione del test → **Export** | I passi dell'esecuzione con i loro risultati, le note e chi li ha impostati quando. |
| **Panoramica dei test** | un progetto → **Reports** → **Test overview** | Tutte le esecuzioni dei test, opzionalmente di una versione di correzione o di un processo: totali, l'ultimo risultato per ogni caso di test e ogni esecuzione. |
| **Elenco segnalazioni** | **Issues** → **Export** | Le segnalazioni del risultato della ricerca corrente, con le colonne che hai scelto. |
| **Segnalazione** | una segnalazione → **Export** | I suoi campi, descrizione, sottotitoli, collegamenti e osservazioni, e se lo desideri la sua cronologia. |
| **Report delle ore** | un progetto → **Reports** → **Time report** | Ore registrate in un periodo, per persona, per segnalazione e per giorno o settimana. |
| **Note di rilascio** | un progetto → **Reports** → **Release notes** | Le segnalazioni di una versione di correzione, raggruppate per tipo. |

Ogni esportazione apre una finestra di dialogo con le opzioni del report e:

- **Formato**: PDF o ODT.
- **PDF/A per l'archiviazione**: un PDF che mostrerà sempre lo stesso aspetto anche tra molti anni; disponibile solo per
  PDF.

Un report contiene solo ciò che puoi vedere in BuggyWuggy:

- Le segnalazioni **accesso limitato** che non puoi vedere vengono escluse da ogni report.
- **Costi** nel report delle ore sono visibili solo per i **Direttori di bilancio** del progetto; per tutti gli altri
  l'opzione è disabilitata. Le ore sono visibili a tutti.
- **Note di rilascio** escludono di default le segnalazioni accesso limitato (*Solo le segnalazioni visibili a tutti*), quindi
  puoi condividerle con i clienti.

Ogni pagina ha il logo e il nome dell'organizzazione in alto, e in basso chi ha creato il report quando, il numero della pagina e che è stato creato con BuggyWuggy.

Le immagini nelle descrizioni e nelle osservazioni vengono incluse quando sono allegati della segnalazione.
Elenco segnalazioni e report delle ore molto grandi vengono rifiutati; restringi la ricerca o il periodo. L'amministratore imposta il nome dell'organizzazione, il logo e la dimensione del foglio; vedi *Reports* in
[Guida all'installazione](installation.md#reports).

## Il tuo profilo {#your-profile}

Scegli **Profilo** nel menu sotto il tuo nome per modificare:

- il tuo **nome completo** e **indirizzo e-mail**;
- la **lingua**: la lingua dell'interfaccia web e delle e-mail che ricevi. Lasciala
  vuota per seguire la lingua del tuo browser (le e-mail utilizzano allora la lingua predefinita
  dell'installazione). L'interfaccia cambia appena salvi;
- il tuo **fuso orario** (archiviato per un uso futuro; l'interfaccia web mostra gli orari nel fuso orario
  del tuo browser);
- le **notifiche e-mail**: vedi di seguito;
- la **password**: inserisci la corrente e la nuova (almeno 12 caratteri) due volte.
  Resti connesso in questo browser; le tue altre sessioni vengono disconnesse.

Il tuo nome utente non può essere modificato.

### Token API {#api-tokens}

Gli script e altri programmi possono utilizzare BuggyWuggy tramite l'API con un **token API personale**.
Nel tuo profilo, sotto **Token API**, scegli **Nuovo token API** e assegnagli:

- un **nome** che indichi a cosa serve, ad esempio "Script di backup";
- **Leggi solo**: il token può visualizzare informazioni ma non può apportare modifiche (abilitato di default);
- opzionalmente un **ultimo giorno**; senza di esso, il token funziona fino a quando non lo rimuovi.

Il token (inizia con `bw_`) viene visualizzato **una volta**: copialo immediatamente. BuggyWuggy conserva solo un'impronta digitale di esso, quindi non è possibile visualizzarlo nuovamente; se lo perdi, rimuovilo e ne crea uno nuovo. Il programma lo invia con ogni richiesta come `Authorization: Bearer <token>`.

Un token funziona con i **tuoi** diritti e non necessita di password né di un secondo fattore, quindi tienilo altrettanto sicuro di una password. **Rimuovi** un token che non utilizzi più o che potrebbe essere stato compromesso: smette di funzionare immediatamente. L'elenco mostra quando ogni token è stato utilizzato per l'ultima volta. L'account demo condiviso non può creare token.

## Notifiche via e-mail {#e-mail-notifications}

BuggyWuggy ti invia una e-mail quando accade qualcosa a una segnalazione che **segni**, **hai segnalato** o a cui sei **assegnato**: quando viene creata, modificata, assegnata, spostata in un altro stato, riceve un'osservazione o un allegato, o viene eliminata. Quando una segnalazione viene assegnata a qualcun altro, l'assegnatario precedente riceve una e-mail. Mentre una segnalazione attende nella coda di un [gruppo](#assigning-to-a-group), tutti i membri del gruppo ricevono le sue e-mail; una volta che qualcuno l'ha presa, solo l'assegnatario riceve le e-mail.
I [processi](#processes) inviano le loro proprie e-mail: *Tocco a te* quando un passo diventa tuo, e *Processo escalationato* e *Processo completato* all'iniziatore. Vengono inviate immediatamente.

- **Una sola e-mail per ogni gruppo di modifiche.** Quando qualcuno apporta diverse modifiche a una segnalazione in breve tempo, ad esempio la modifica e poi commenta, ricevi una sola e-mail con tutte le modifiche, circa un minuto dopo l'ultima modifica.
- **Non riguardano le tue modifiche**, a meno che non attivi *Anche riguardo alle mie modifiche* nel tuo profilo.
- **Solo ciò che puoi vedere.** Se perdi l'accesso a un progetto, non riceverai più e-mail riguardo alle sue segnalazioni.
- **Disattivare le e-mail:** nel tuo [profilo](#your-profile), disattiva *Inviami e-mail riguardo alle segnalazioni*.
  Ogni e-mail ha un link al tuo profilo. Per smettere di ricevere e-mail riguardo a una sola segnalazione, seleziona **Ferma il seguito** su quella segnalazione.

Le e-mail sono nella lingua del tuo profilo. Gli amministratori possono modificare il testo delle e-mail;
vedi la [Guida all'installazione](installation.md#mail-templates).

## Impostazioni del progetto {#project-settings}

Gli amministratori del progetto (di default il ruolo *Administrators* del progetto) vedono un pulsante **Impostazioni del progetto** sulla pagina del progetto. Le impostazioni hanno sei schede; la scheda **Budget** è descritta sotto [Budget e tassi di costo](#budgets-and-cost-rates).

**Dettagli**: nome, descrizione, responsabile del progetto e **assegnatario predefinito** (a chi vengono assegnate le nuove segnalazioni quando l'autore della segnalazione sceglie nessuno: nessuno, o il responsabile del progetto). Gli amministratori di BuggyWuggy possono modificare anche la **chiave del progetto** qui (le vecchie chiavi delle segnalazioni continuano a funzionare), e **archiviare**, **ripristinare** o **eliminare** il progetto:

- Un progetto archiviato è nascosto dall'elenco dei progetti (gli amministratori possono mostrarlo con *Mostra progetti archiviati*) e è in sola lettura: le sue segnalazioni possono essere visualizzate, ma non modificate o commentate.
- Eliminare un progetto elimina tutte le sue segnalazioni, commenti, allegati e storia. Per confermare, devi digitare la chiave del progetto.

**Componenti**: parti del prodotto, come *Backend* o *Documentazione*. Un componente può avere un responsabile e il proprio assegnatario predefinito: il predefinito del progetto, il responsabile del componente, il responsabile del progetto, o nessuno. Eliminare un componente lo rimuove da tutte le segnalazioni.

**Versioni**: rilasci del prodotto. Usa le frecce per modificare l'ordine; tale ordine è utilizzato ovunque vengano offerte le versioni. Con il menu **⋯** puoi modificare una versione, contrassegnarla come rilasciata, archivarla o eliminarla (che la rimuove da tutte le segnalazioni).

**Persone e ruoli**: chi ha quale ruolo in questo progetto. Aggiungi gruppi (ad esempio `users`) o singole persone a un ruolo, come *Utenti*, *Sviluppatori*, *Amministratori* o *Direttori di bilancio*. Ogni carta dice cosa può fare il ruolo in questo progetto. I ruoli che nessuno ha nel progetto ancora sono nascosti sotto **Altri ruoli**. Le modifiche si applicano immediatamente.

Per rendere qualcuno direttore di bilancio senza dargli il resto delle impostazioni: apri **Altri ruoli**, e sulla carta *Direttori di bilancio* sceglieli sotto *Aggiungi utente…*. *Testatori*, *Verificatori* e *Proprietari del processo* funzionano nello stesso modo per i casi di prova, le segnalazioni con accesso limitato e i processi.

**Controlla una persona**, in fondo alla scheda, risponde a *perché non può…?*: scegli una persona e vedi ogni permesso che ha nel progetto e da dove proviene (*ruolo Sviluppatori, come membro del gruppo supporto*), o quali ruoli darebbero un permesso che manca.

Gli amministratori di BuggyWuggy scelgono anche lo **schema dei permessi** del progetto qui; vedi [Schemi dei permessi](#permission-schemes).

**Consiglio**: le colonne del [consiglio](#the-board) del progetto. Un progetto inizia con il consiglio predefinito dell'amministratore di BuggyWuggy. Dà a ogni colonna un nome e gli stati che mostra, e usa le frecce per modificare l'ordine; uno stato può essere in una sola colonna, e gli stati che non sono in nessuna colonna vengono elencati sotto le colonne, poiché le loro segnalazioni non vengono mostrate. Scegli anche i numeri con cui inizia il consiglio e quanti giorni le segnalazioni risolte rimangono su di esso (0: lasciano il consiglio immediatamente). **Salva** dà al progetto queste colonne come sue: le modifiche al consiglio predefinito non si applicano più a esso. **Usa il consiglio predefinito** annulla questo.

## Permessi: perché non posso…? {#permissions-why-cant-i}

Cio che puoi fare dipende dal tuo ruolo in ogni progetto. La maggior parte dei pulsanti per le cose che non puoi fare non vengono mostrati; alcuni, come **Move**, vengono mostrati in grigio con un **?** che spiega il motivo. Con le impostazioni predefinite:

| Vuoi… | Chi può |
|---|---|
| Vedere un progetto e le sue segnalazioni, creare segnalazioni, commentare, allegare file, eliminare i propri allegati | Tutti coloro che appartengono al ruolo *Users* del progetto (di default tutti gli utenti) |
| Modificare, assegnare, trasferire e collegare segnalazioni; essere assegnato a segnalazioni; gestire gli osservatori | *Developers* e *Administrators* del progetto |
| Prendere una segnalazione dalla coda di un gruppo | I membri di quel gruppo che possono essere assegnati a segnalazioni nel progetto |
| Vedere ogni segnalazione accesso limitato; limitare le segnalazioni e scegliere i loro osservatori | *Administrators* e *Auditors* del progetto (permesso *View restricted issues*) |
| Creare, modificare, archiviare e eliminare casi di prova | *Administrators* e *Testers* del progetto (permesso *Test creator*) |
| Eseguire un test | Tutti coloro che possono creare segnalazioni nel progetto |
| Registrare i risultati di un test | L'assegnatario e l'autore della segnalazione dell'esecuzione, e coloro che possono modificare le segnalazioni |
| Creare, modificare, archiviare e eliminare definizioni di processo | *Administrators* e *Process owners* del progetto (permesso *Process creator*) |
| Avviare un processo | Tutti coloro che possono creare segnalazioni nel progetto |
| Riaprire, riassegnare, saltare o aggiungere passi, modificare scadenze, fermare un processo | L'iniziatore (gli amministratori del progetto quando l'iniziatore è disattivato) |
| Eliminare segnalazioni; spostare segnalazioni in un altro progetto (dove puoi creare segnalazioni); modificare o eliminare i commenti e gli allegati di altre persone; modificare le impostazioni del progetto | *Administrators* del progetto |
| Vedere e impostare i budget, i tassi di costo e *Required time*; correggere il tempo di qualsiasi commento | *Administrators* e *Budget managers* del progetto (permesso *Budget manager*) |
| Creare progetti; archiviare, eliminare o reimpostare i progetti; gestire gli utenti, i gruppi, i ruoli del progetto e gli schemi di permesso | Gli amministratori di BuggyWuggy |

Se devi fare di più in un progetto, chiedi a un amministratore del progetto di aggiungerti al ruolo che ti dà tale possibilità; il **?** accanto a un pulsante grigio indica i ruoli. Un amministratore del progetto può vedere esattamente cosa puoi fare con **Check a person** sotto *Project settings → People and roles*.

Un progetto o una segnalazione a cui non hai accesso sembra esattamente come una che non esiste (*Not found*). Questo è intenzionale: non rivela cosa esiste.

### Regimi di autorizzazione {#permission-schemes}

La tabella sopra descrive le impostazioni predefinite. Cosa puoi fare in un progetto viene decisa in
tre passaggi:

1. **Il progetto utilizza un regime di autorizzazione.** Ogni progetto ne ha esattamente uno; i nuovi progetti ottengono il regime predefinito. Un amministratore di BuggyWuggy lo sceglie.
2. **Il regime assegna ogni permesso ai detentori**, di solito ai ruoli: *Direttore di bilancio* va al ruolo *Direttori di bilancio*. Il regime è lo stesso per ogni progetto che lo utilizza.
3. **Il progetto mette le persone nei ruoli.** L'amministratore del progetto aggiunge persone o gruppi ai ruoli del loro progetto sotto *Impostazioni del progetto → Persone e ruoli*.

Quindi un regime è collegato ai progetti, mai a una persona o gruppo direttamente: qualcuno che è un direttore di bilancio in un progetto non lo è in un altro, a meno che non abbia anche quel ruolo lì. Un regime può assegnare un permesso direttamente a un gruppo o a un utente, ma allora vale per **ogni** progetto con quel regime; i ruoli sono il modo usuale.

Le **autorizzazioni globali** sono separate: *Amministra BuggyWuggy*, *Crea progetti* e *Visualizza utenti* vanno ai gruppi sotto **Amministrazione → Permessi globali**, e valgono per tutto BuggyWuggy, non per progetto.

Gli amministratori di BuggyWuggy gestiscono i regimi e i ruoli:

- **Amministrazione → Regimi di autorizzazione** elenca i regimi e i progetti che li utilizzano.
  Apri uno per vedere una tabella di tutti i permessi del progetto rispetto ai ruoli; spunta una casella per assegnare un permesso, deselezionala per rimuoverlo. Il cambiamento si applica immediatamente a ogni progetto che utilizza il regime. Oltre ai ruoli, un permesso può andare al *responsabile del progetto*, a *chiunque sia loggato*, o (con **Mostra colonna**) a un gruppo o a un singolo utente.
- **Nuovo regime** inizia vuoto; **Copia** inizia da uno esistente, per progetti che necessitano di altre regole. Scegli il regime del progetto sotto le *Impostazioni del progetto → Persone e ruoli*.
  **Fai il default** dà a nuovi progetti quel regime. Un regime non può essere eliminato mentre è il default o i progetti lo utilizzano.
- Almeno un detentore di *Amministra progetto* deve rimanere in ogni regime; BuggyWuggy rifiuta un cambiamento che bloccasse tutti. Gli amministratori di BuggyWuggy possono sempre modificare le impostazioni di ogni progetto.
- **Amministrazione → Ruoli del progetto** elenca i ruoli, che esistono in ogni progetto: crearli, rinominarli, descriverli e eliminarli. Eliminare un ruolo rimuove i suoi membri in ogni progetto e i suoi permessi in ogni regime. *Amministratori* non possono essere rinominati o eliminati, perché nuovi progetti li danno al loro responsabile. Un ruolo che definizioni di processo danno passi non può essere eliminato; il messaggio indica quelle definizioni.
- Ogni regime e ruolo mostra chi l'ha modificato l'ultima volta e quando.

## Invio di feedback ai sviluppatori {#sending-feedback-to-the-developers}

**Aiuto → Invia feedback** invia un complimento, un rapporto di bug o una richiesta di funzionalità direttamente ai
sviluppatori di BuggyWuggy (feedback@buggywuggy.org). Questo è un ringraziamento alle organizzazioni che
supportano BuggyWuggy con un donazione annuale: mentre l'installazione ha un codice di donazione valido,
ogni utente può inviare feedback. Senza uno, il modulo viene mostrato ma disabilitato, con la ragione.
Bug e desideri possono sempre essere segnalati pubblicamente nel repository del codice sorgente (vedi
**Aiuto → BuggyWuggy**).

Scegli il tipo di feedback, scrivi un oggetto e un messaggio (con
[Markdown](#formatting-text-with-markdown)), e scegli **Invia feedback**. La mail contiene
il tuo nome, nome utente e indirizzo e-mail, in modo che gli sviluppatori possano risponderti direttamente, l'indirizzo e la versione di questa BuggyWuggy, e la donazione della tua organizzazione.

Gli sviluppatori non possono garantire di agire entro un giorno, ma il feedback dei donatori va in cima
alla loro lista di cose da fare. Quando questa BuggyWuggy non può ancora inviare e-mail, la pagina mostra la mail, per inviarla con il tuo programma di posta.

## Supporto e formazione {#support-and-training}

**Aiuto → Supporto e formazione** richiede servizi a pagamento a Coderial BV, l'azienda commerciale dietro BuggyWuggy (installazione, aggiornamento, migrazione, configurazione di BuggyWuggy) o formazione (per gli utenti o gli amministratori, online o in loco). È accessibile a ogni utente, indipendentemente dal fatto che l'organizzazione doni o meno: le donazioni e i servizi a pagamento sono separati.

Scegli *Richiesta di servizio* o *Richiesta di formazione*, scrivi un oggetto e un messaggio (con [Markdown](#formatting-text-with-markdown)); organizzazione e telefono sono opzionali. La mail va a sales@coderial.com con il tuo nome, nome utente e indirizzo e-mail, in modo che Coderial possa risponderti direttamente, e l'indirizzo e la versione di questa BuggyWuggy. Quando questa BuggyWuggy non può ancora inviare e-mail, la pagina mostra la mail, per inviarla con il tuo programma di posta.

## Non disponibile ancora {#not-available-yet}

Queste funzionalità sono pianificate ma non disponibili nella versione corrente:

- Tavoli Scrum con sprint e backlog, dashboard e report
- Un linguaggio di query testuale come JQL di Jira
