<!-- source: taskwarrior.md 1051537f8ebe9ec5f0d11eda9219fe7569e804d6 machine -->
# TaskWarrior Dringlichkeit {#taskwarrior-urgency}

BuggyWuggy kann Vorgänge so einordnen, wie [TaskWarrior](https://taskwarrior.org) Aufgaben einordnet: Jeder
offene Vorgang erhält eine **Dringlichkeit**, eine Zahl, die angibt, wie sehr er Aufmerksamkeit erfordert, und die
Liste der Vorgänge kann die dringendsten Vorgänge an erster Stelle anzeigen. Die Dringlichkeit wird so berechnet, wie TaskWarrior sie berechnet
([TaskWarrior: Dringlichkeit](https://taskwarrior.org/docs/urgency/)), wobei die Merkmale eines Vorgangs
in BuggyWuggy die Merkmale einer Aufgabe ersetzen.

## Inhaltsverzeichnis {#contents}

1. [Wo die Dringlichkeit angezeigt wird](#where-the-urgency-is-shown)
2. [Wie die Dringlichkeit berechnet wird](#how-the-urgency-is-calculated)
3. [Die Begriffe](#the-terms)
4. [Konfiguration](#configuration)
5. [API](#api)
6. [Unterschiede zu TaskWarrior](#differences-from-taskwarrior)

## Wo die Dringlichkeit angezeigt wird {#where-the-urgency-is-shown}

Die Vorgangliste (**Vorgänge** in der oberen Leiste) hat eine **Dringlichkeit**-Säule. Um die dringendsten
Vorgänge an erster Stelle anzuzeigen, wählen Sie **Dringlichkeit** unter **Sortieren nach** (absteigend). Wie jede Suchbedingung
ist die Sortierung Teil der Seitenadresse und eines gespeicherten Filters, sodass ein Filter wie *meine ungeklärten
Vorgänge, nach Dringlichkeit* gespeichert und geteilt werden kann.

Auf der **Vorgangsseite** zeigen die Details die **Dringlichkeit** des Vorgangs an. Klicken Sie auf den Wert, um zu sehen, wie er
berechnet wurde, Zeile für Zeile, wie es `task info` von TaskWarrior zeigt:

```
Urgency       2.9

    tags    0.9 *    1 =    0.9
    age       1 *    2 =      2
                         ------
                            2.9
```

Jede Zeile ist ein Begriff: der Wert des Vorgangs für diesen Begriff (sein *Faktor*), multipliziert mit dem *Koeffizienten* des Begriffs,
ist der Anteil des Begriffs. Nur Begriffe, die etwas beitragen, werden aufgelistet. Die Dringlichkeit ist
die Summe der Anteile.

**Aufgelöste Vorgänge haben keine Dringlichkeit** (angezeigt als `–`): Der Bericht `next` von TaskWarrior listet nur
ausstehende Aufgaben auf. Beim Sortieren nach Dringlichkeit kommen sie zuletzt.

## Wie die Dringlichkeit berechnet wird {#how-the-urgency-is-calculated}

Die Dringlichkeit ist die Summe von Termen:

    urgency = Σ factor(term) × coefficient(term)

Die meisten Faktoren sind 0 oder 1 (der Vorgang hat die Qualität oder nicht); die Faktoren für Tags, Annotationen,
Fälligkeitsdatum und Alter variieren zwischen 0 und 1. Die Koeffizienten stammen aus der Konfigurationsdatei, mit
den Standardwerten von TaskWarrior. Ein positiver Koeffizient macht Vorgänge mit dieser Qualität dringlicher, ein
negativer macht sie weniger dringlich.

Die Dringlichkeit wird berechnet, wenn sie angezeigt wird, also verändert sich von selbst mit der Zeit (Alter, Fälligkeitsdatum)
und sobald ein Vorgang sich ändert.

## Die Begriffe {#the-terms}

| Begriff | Faktor in BuggyWuggy | Standardkoeffizient |
|---|---|---|
| `project` | 1, wenn der Vorgang mindestens eine Komponente hat | 1.0 |
| `active` | 1, wenn der Status in der Kategorie *In Bearbeitung* ist | 4.0 |
| `scheduled` | 1, wenn es das Label `scheduled` hat | 5.0 |
| `waiting` | 1, wenn es das Label `waiting` hat | −3.0 |
| `blocked` | 1, wenn ein nicht aufgelöster Vorgang *ihn blockiert* | −5.0 |
| `annotations` | seine Anmerkungen: 0.8 für eine, 0.9 für zwei, 1.0 für drei oder mehr | 1.0 |
| `tags` | seine Labels: 0.8 für eines, 0.9 für zwei, 1.0 für drei oder mehr | 1.0 |
| `due` | sein Fälligkeitsdatum (siehe unten) | 12.0 |
| `age` | sein Alter in Tagen geteilt durch `age-max` (365), maximal 1.0 | 2.0 |
| `blocking` | 1, wenn er *einen nicht aufgelösten Vorgang blockiert* | 8.0 |
| `priority <name>` | 1, für die Priorität des Vorgangs | Höchstpriorität 8.0, Hoch 6.0, Mittel 3.9, Niedrig 1.8, Sehr niedrig 0.9 |
| `project <KEY>` | 1, für den Vorgang's Projekt, wenn dieses Projekt einen Koeffizienten hat | keine |
| `tag <label>` | 1, für jedes Label, das einen Koeffizienten hat | `next` 15.0 |

**Fälligkeitsdatum.** Wie bei TaskWarrior wird ein Bereich von 21 Tagen auf 0.2–1.0 abgebildet. Mit *Tage überfällig* =
jetzt − das Fälligkeitsdatum (ab dem Beginn des Tages gezählt, negativ vorher):

| Tage überfällig | Faktor |
|---|---|
| 7 oder mehr (eine Woche oder mehr überfällig) | 1.0 |
| von −14 bis 7 | (Tage überfällig + 14) × 0.8 / 21 + 0.2 |
| weniger als −14 (mehr als zwei Wochen vorher) | 0.2 |
| kein Fälligkeitsdatum | 0 |

Ein Vorgang, der heute fällig ist, zählt 0.73 × 12 = 8.8, einer, der in zwei Wochen oder später fällig ist, zählt 0.2 × 12 = 2.4.

**Blockiert.** *Blockiert* und *blockend* verwenden Links des Typs **Blockiert** (siehe *Vorgänge verknüpfen* im [Benutzerhandbuch](user-guide.md#linking-issues)) zu Vorgängen, die nicht aufgelöst sind. Sobald der andere Vorgang aufgelöst ist, zählt der Link nicht mehr.

**Das Label `next`.** Wie bei TaskWarrior fügt das Label `next` 15.0 hinzu: ein Vorgang mit diesem Label ist praktisch immer ganz oben. Sein Label zählt auch für `tags`.

**Beispiele.**

- Ein einjähriger Vorgang mit zwei Labels: Tags 0.9 × 1 + Alter 1 × 2 = **2.9**.
- Ein Vorgang mit Priorität *Hoch*, dem Label `next`, der einen anderen blockiert und vor 73 Tagen erstellt wurde: Tags 0.8 + Alter 0.4 + blockend 8 + Priorität Hoch 6 + Label next 15 = **30.2**.
- Ein Vorgang, der von einem nicht aufgelösten Vorgang blockiert wird, ohne Priorität, erstellt heute: blockiert −5 = **−5**.

## Konfiguration {#configuration}

Die Koeffizienten werden in der Konfigurationsdatei unter `buggywuggy.taskwarrior.urgency` festgelegt
(siehe *Konfigurationsdatei* im [Installationsleitfaden](installation.md#configuration-file)).
Der Vorlagen-Datei, die BuggyWuggy schreibt, enthalten sie alle, kommentiert, mit ihren Standardwerten. Eine Datei,
die vor dieser Version existierte, enthält sie noch nicht; kopieren Sie den Abschnitt aus der Vorlage
(`java -jar buggywuggy.jar config-template`). Starten Sie BuggyWuggy nach einer Änderung neu.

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

- **Die Karten** `priority`, `tags` und `projects` fügen ihre Standardwerte hinzu: die von Ihnen festgelegten Einträge
  ersetzen den Standardwert für diesen Schlüssel, die anderen behalten ihre. Also ändert `priority: {High: 7.0}`
  nur *High*. Stellen Sie einen Wert auf 0, um ihn zu deaktivieren. Namen werden ohne Berücksichtigung der Groß- und Kleinschreibung abgeglichen.
- **Prioritäten**, die nicht aufgelistet sind (z. B. eine, die ein Administrator hinzugefügt hat), zählen 0.
- **Umgebungsvariablen** funktionieren ebenfalls, z. B.
  `BUGGYWUGGY_TASKWARRIOR_URGENCY_DUE_COEFFICIENT=10.0`. Für die Karten ist die Datei einfacher.

Der Rat von TaskWarrior gilt hier ebenfalls: verwenden Sie die Dringlichkeit für eine Weile, bevor Sie etwas ändern,
ändern Sie die Koeffizienten in kleinen Schritten (±1.0), und lassen Sie keine einzelne Komponenten die anderen dominieren.
Die Prioritäten-Koeffizienten auf 1.0 und alle anderen auf 0 einzustellen, sortiert nach Priorität allein.

## API {#api}

- `POST /api/v1/issues/search` gibt `urgency` für jeden Vorgang zurück (null bei aufgelösten Vorgängen),
  und sortiert nach diesem mit `"sort": "URGENCY"` (`"direction": "DESC"`, der Standard, stellt die dringendsten
  zuerst dar; aufgelöste Vorgänge kommen immer zuletzt). Das Sortieren nach Dringlichkeit berücksichtigt maximal die
  10.000 kürzlichsten erstellten Vorgänge, die übereinstimmen.
- `GET /api/v1/issues/{key}/urgency` gibt die Dringlichkeit mit ihren Begriffen zurück:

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

Beide zeigen nur Vorgänge von Projekten an, die Sie durchsuchen dürfen.

## Unterschiede zu TaskWarrior {#differences-from-taskwarrior}

BuggyWuggy hat keine Felder für einige der Qualitäten von TaskWarrior; stattdessen werden diese verwendet:

| TaskWarrior | BuggyWuggy |
|---|---|
| tags | labels |
| annotations | comments |
| project (das Task hat einen) | der Vorgang hat eine Komponente; jeder Vorgang ist in einem Projekt |
| `urgency.user.project.<name>` | pro Projekt-Schlüssel |
| priority H, M, L | die Prioritäten nach Namen, mit Highest und Lowest hinzugefügt |
| started (aktiv) | Statuskategorie *In Bearbeitung* |
| scheduled (ein geplanter Datum in der Vergangenheit) | das Label `scheduled` |
| waiting (ein Warte-Datum in der Zukunft) | das Label `waiting` |
| depends | Links vom Typ *Blocks* zu ungeklärten Vorgängen |
| completed and deleted tasks | gelöste Vorgänge, ohne Dringlichkeit |

Nicht unterstützt: `urgency.inherit`, `urgency.user.keyword.*` und Koeffizienten für andere
benutzerdefinierte Attribute.
