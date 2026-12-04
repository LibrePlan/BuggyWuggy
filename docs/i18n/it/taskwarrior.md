<!-- source: taskwarrior.md 1051537f8ebe9ec5f0d11eda9219fe7569e804d6 machine -->
# Urgenza di TaskWarrior {#taskwarrior-urgency}

BuggyWuggy può classificare le segnalazioni nello stesso modo in cui [TaskWarrior](https://taskwarrior.org) classifica i compiti: ogni
segnalazione aperta riceve un **urgente**, un numero che indica quanto richiede attenzione, e la
lista delle segnalazioni può mettere le segnalazioni più urgenti in cima. L'urgenza viene calcolata come TaskWarrior la calcola
([TaskWarrior: urgency](https://taskwarrior.org/docs/urgency/)), con le qualità di una segnalazione
in BuggyWuggy al posto di quelle di un compito.

## Indice {#contents}

1. [Dove viene visualizzata l'urgenza](#where-the-urgency-is-shown)
2. [Come viene calcolata l'urgenza](#how-the-urgency-is-calculated)
3. [I termini](#the-terms)
4. [Configurazione](#configuration)
5. [API](#api)
6. [Differenze rispetto a TaskWarrior](#differences-from-taskwarrior)

## Dove viene visualizzata l'urgenza {#where-the-urgency-is-shown}

L'elenco delle segnalazioni (**Segnalazioni** nella barra superiore) ha una colonna **Urgenza**. Per mettere in cima le segnalazioni più urgenti, scegli **Urgenza** sotto **Ordina per** (discendente). Come ogni condizione di ricerca, l'ordinamento fa parte dell'indirizzo della pagina e di un filtro salvato, quindi un filtro come *mie segnalazioni non risolte, per urgenza* può essere salvato e condiviso.

Nella **pagina della segnalazione**, i dettagli mostrano l'**Urgenza** della segnalazione. Clicca sul valore per vedere come è stato calcolato, riga per riga, come lo mostra TaskWarrior's `task info`:

```
Urgency       2.9

    tags    0.9 *    1 =    0.9
    age       1 *    2 =      2
                         ------
                            2.9
```

Ogni riga rappresenta un termine: il valore della segnalazione per quel termine (il suo *fattore*), moltiplicato per il *coefficiente* del termine, è la quota del termine. Vengono visualizzati solo i termini che aggiungono qualcosa. L'urgenza è la somma delle quote.

**Le segnalazioni risolte non hanno urgenza** (visualizzate come `–`): il rapporto di TaskWarrior's `next` elenca solo le attività pendenti. Quando si ordina per urgenza, vengono visualizzate per ultime.

## Come viene calcolata l'urgenza {#how-the-urgency-is-calculated}

L'urgenza è la somma di diversi termini:

    urgency = Σ factor(term) × coefficient(term)

La maggior parte dei fattori è 0 o 1 (la segnalazione ha la qualità o non l'ha); i fattori per le etichette, le annotazioni, la data di scadenza e l'età variano tra 0 e 1. I coefficienti provengono dal file di configurazione, con i valori predefiniti di TaskWarrior. Un coefficiente positivo rende le segnalazioni con quella qualità più urgenti, uno negativo le rende meno urgenti.

L'urgenza viene calcolata quando viene visualizzata, quindi cambia da sola nel tempo (età, data di scadenza) e appena una segnalazione cambia.

## I termini {#the-terms}

| Term | Fattore in BuggyWuggy | Coefficiente predefinito |
|---|---|---|
| `project` | 1 quando la segnalazione ha almeno un componente | 1.0 |
| `active` | 1 quando lo stato è nella categoria *In corso* | 4.0 |
| `scheduled` | 1 quando ha l'etichetta `scheduled` | 5.0 |
| `waiting` | 1 quando ha l'etichetta `waiting` | −3.0 |
| `blocked` | 1 quando una segnalazione non risolta *blocca* questa | −5.0 |
| `annotations` | le sue osservazioni: 0.8 per una, 0.9 per due, 1.0 per tre o più | 1.0 |
| `tags` | le sue etichette: 0.8 per una, 0.9 per due, 1.0 per tre o più | 1.0 |
| `due` | la sua data di scadenza (vedi di seguito) | 12.0 |
| `age` | la sua età in giorni diviso per `age-max` (365), al massimo 1.0 | 2.0 |
| `blocking` | 1 quando *blocca* una segnalazione non risolta | 8.0 |
| `priority <name>` | 1, per la priorità della segnalazione | Più alta 8.0, Alta 6.0, Media 3.9, Bassa 1.8, Molto bassa 0.9 |
| `project <KEY>` | 1, per il progetto della segnalazione, quando quel progetto ha un coefficiente | nessuno |
| `tag <label>` | 1, per ogni etichetta che ha un coefficiente | `next` 15.0 |

**Data di scadenza.** Come TaskWarrior, un intervallo di 21 giorni è mappato su 0.2–1.0. Con *giorni in ritardo* =
ora − la data di scadenza (contata dall'inizio di quel giorno, negativo prima):

| Giorni in ritardo | Fattore |
|---|---|
| 7 o più (una settimana o più in ritardo) | 1.0 |
| da −14 a 7 | (giorni in ritardo + 14) × 0.8 / 21 + 0.2 |
| meno di −14 (più di due settimane in anticipo) | 0.2 |
| nessuna data di scadenza | 0 |

Quindi una segnalazione con data di scadenza oggi vale 0.73 × 12 = 8.8, una con data di scadenza in due settimane o più tardi vale
0.2 × 12 = 2.4.

**Blocca.** *Bloccato* e *bloccante* utilizzano collegamenti del tipo **Blocca** (vedi *Collegare le segnalazioni*
nella [Guida per l'utente](user-guide.md#linking-issues)) a segnalazioni che non sono risolte. Una volta che
l'altra segnalazione è risolta, il collegamento non conta più.

**L'etichetta `next`.** Come in TaskWarrior, l'etichetta `next` aggiunge 15.0: una segnalazione con questa è
praticamente sempre in cima. L'etichetta conta anche per `tags`.

**Esempi.**

- Una segnalazione di un anno con due etichette: etichette 0.9 × 1 + età 1 × 2 = **2.9**.
- Una segnalazione con priorità *Alta*, l'etichetta `next`, che blocca un'altra e creata 73 giorni
  fa: etichette 0.8 + età 0.4 + bloccante 8 + priorità Alta 6 + etichetta successivo 15 = **30.2**.
- Una segnalazione bloccata da una non risolta, senza priorità, creata oggi: bloccata −5 = **−5**.

## Configurazione {#configuration}

I coefficienti vengono impostati nel file di configurazione, sotto `buggywuggy.taskwarrior.urgency`
(vedi *File di configurazione* nella [Guida all'installazione](installation.md#configuration-file)).
Il modello fornito da BuggyWuggy li contiene tutti, commentati, con i loro valori predefiniti. Un file
esistente in questa versione non li contiene ancora; copia la sezione dal modello
(`java -jar buggywuggy.jar config-template`). Riavvia BuggyWuggy dopo aver apportato modifiche.

```yaml
buggywuggy:
  taskwarrior:
    urgency:
      due-coefficient: 12.0          # urgency.due.coefficient
      blocking-coefficient: 8.0      # urgency.blocking.coefficient
      scheduled-coefficient: 5.0     # urgency.scheduled.coefficient
      active-coefficient: 4.0        # urgency.active.coefficient
      age-coefficient: 2.0           # urgency.age.coefficient
      age-max: 365                   # urgency.age.max (days; 0 means the age always counts fully)
      annotations-coefficient: 1.0   # urgency.annotations.coefficient
      tags-coefficient: 1.0          # urgency.tags.coefficient
      project-coefficient: 1.0       # urgency.project.coefficient
      waiting-coefficient: -3.0      # urgency.waiting.coefficient
      blocked-coefficient: -5.0      # urgency.blocked.coefficient
      priority:                      # urgency.uda.priority.<name>.coefficient
        Highest: 8.0
        High: 6.0
        Medium: 3.9
        Low: 1.8
        Lowest: 0.9
      tags:                          # urgency.user.tag.<label>.coefficient
        next: 15.0
      projects: {}                   # urgency.user.project.<KEY>.coefficient, e.g. {SHOP: 5.0}
```

- **Le mappe** `priority`, `tags` e `projects` aggiungono ai loro valori predefiniti: gli elementi che imposti
  sostituiscono il valore predefinito per quella chiave, gli altri mantengono i propri. Quindi `priority: {High: 7.0}` modifica
  solo *High*. Imposta un valore a 0 per disattivarlo. I nomi vengono confrontati senza considerare maiuscole e minuscole.
- **Priorità** non elencate (ad esempio una aggiunta da un amministratore) contano 0.
- **Le variabili ambiente** funzionano ugualmente, ad esempio
  `BUGGYWUGGY_TASKWARRIOR_URGENCY_DUE_COEFFICIENT=10.0`. Per le mappe il file è più semplice.

Il consiglio di TaskWarrior vale anche qui: utilizza l'urgenza per un po' prima di apportare modifiche,
modifica i coefficienti in piccoli passi (±1.0), e mantieni qualsiasi singolo termine da non dominare gli altri.
Impostare i coefficienti delle priorità a 1.0 e tutti gli altri a 0 ordina in base alla priorità sola.

## API {#api}

- `POST /api/v1/issues/search` restituisce `urgency` per ogni segnalazione (null per le segnalazioni risolte),
  e le ordina in base a essa con `"sort": "URGENCY"` (`"direction": "DESC"`, il valore predefinito, mette quelle
  più urgenti per prime; le segnalazioni risolte vengono sempre messe in fondo). L'ordinamento per urgenza considera al massimo le
  10.000 segnalazioni create di recente che corrispondono.
- `GET /api/v1/issues/{key}/urgency` restituisce l'urgenza con i suoi termini:

```json
{
  "key": "SHOP-12",
  "urgency": 2.9,
  "resolved": false,
  "terms": [
    { "name": "tags", "factor": 0.9, "coefficient": 1.0, "urgency": 0.9 },
    { "name": "age", "factor": 1.0, "coefficient": 2.0, "urgency": 2.0 }
  ]
}
```

Entrambi mostrano solo le segnalazioni dei progetti che puoi navigare.

## Differenze rispetto a TaskWarrior {#differences-from-taskwarrior}

BuggyWuggy non ha campi per alcune delle qualità di TaskWarrior; vengono utilizzati invece i seguenti:

| TaskWarrior | BuggyWuggy |
|---|---|
| tags | etichette |
| annotations | osservazioni |
| project (il task ne ha uno) | la segnalazione ha un componente; ogni segnalazione è in un progetto |
| `urgency.user.project.<name>` | per chiave del progetto |
| priority H, M, L | le priorità per nome, con l'aggiunta di Highest e Lowest |
| started (attivo) | categoria di stato *In corso* |
| scheduled (una data programmata in passato) | l'etichetta `scheduled` |
| waiting (una data di attesa in futuro) | l'etichetta `waiting` |
| depends | collegamenti del tipo *Blocca* a segnalazioni non risolte |
| completed and deleted tasks | segnalazioni risolte, senza urgenza |

Non supportato: `urgency.inherit`, `urgency.user.keyword.*` e i coefficienti per altri
attributi definiti dall'utente.
