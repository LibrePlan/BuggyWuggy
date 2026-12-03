<!-- source: taskwarrior.md 1051537f8ebe9ec5f0d11eda9219fe7569e804d6 -->
# TaskWarrior-urgentie {#taskwarrior-urgency}

BuggyWuggy kan issues rangschikken zoals [TaskWarrior](https://taskwarrior.org) taken
rangschikt: elk open issue krijgt een **urgentie**, een getal dat zegt hoeveel aandacht het
vraagt, en de issuelijst kan de meest urgente issues bovenaan zetten. De urgentie wordt berekend
zoals TaskWarrior die berekent ([TaskWarrior: urgency](https://taskwarrior.org/docs/urgency/)),
met de eigenschappen van een issue in BuggyWuggy in plaats van die van een taak.

## Inhoud {#contents}

1. [Waar de urgentie te zien is](#where-the-urgency-is-shown)
2. [Hoe de urgentie wordt berekend](#how-the-urgency-is-calculated)
3. [De termen](#the-terms)
4. [Configuratie](#configuration)
5. [API](#api)
6. [Verschillen met TaskWarrior](#differences-from-taskwarrior)

## Waar de urgentie te zien is {#where-the-urgency-is-shown}

De issuelijst (**Issues** in de bovenbalk) heeft een kolom **Urgentie**. Kies **Urgentie** bij
**Sorteren op** (aflopend) om de meest urgente issues bovenaan te zetten. Zoals elke
zoekvoorwaarde hoort de sortering bij het adres van de pagina en bij een opgeslagen filter, dus
een filter als *mijn openstaande issues, op urgentie* kun je opslaan en delen.

Op de **issuepagina** tonen de details de **Urgentie** van het issue. Klik op de waarde om te
zien hoe die is berekend, regel voor regel, zoals TaskWarriors `task info` dat laat zien:

```
Urgency       2.9

    tags    0.9 *    1 =    0.9
    age       1 *    2 =      2
                         ------
                            2.9
```

Elke regel is één term: de waarde van het issue voor die term (de *factor*), maal de
*coëfficiënt* van de term, is het aandeel van de term. Alleen termen die iets bijdragen staan
erin. De urgentie is de som van de aandelen.

**Opgeloste issues hebben geen urgentie** (getoond als `–`): het `next`-rapport van TaskWarrior
toont alleen openstaande taken. Bij sorteren op urgentie komen ze als laatste.

## Hoe de urgentie wordt berekend {#how-the-urgency-is-calculated}

De urgentie is een som van termen:

    urgentie = Σ factor(term) × coëfficiënt(term)

De meeste factoren zijn 0 of 1 (het issue heeft de eigenschap of niet); de factoren voor tags,
annotaties, vervaldatum en leeftijd liggen tussen 0 en 1. De coëfficiënten komen uit het
configuratiebestand, met de standaardwaarden van TaskWarrior. Een positieve coëfficiënt maakt
issues met die eigenschap urgenter, een negatieve minder urgent.

De urgentie wordt berekend wanneer ze wordt getoond, dus ze verandert vanzelf naarmate de tijd
verstrijkt (leeftijd, vervaldatum) en zodra een issue verandert.

## De termen {#the-terms}

| Term | Factor in BuggyWuggy | Standaardcoëfficiënt |
|---|---|---|
| `project` | 1 als het issue minstens één component heeft | 1.0 |
| `active` | 1 als de status in de categorie *In progress* valt | 4.0 |
| `scheduled` | 1 als het het label `scheduled` heeft | 5.0 |
| `waiting` | 1 als het het label `waiting` heeft | −3.0 |
| `blocked` | 1 als een niet-opgelost issue het *blokkeert* | −5.0 |
| `annotations` | de reacties: 0.8 bij één, 0.9 bij twee, 1.0 bij drie of meer | 1.0 |
| `tags` | de labels: 0.8 bij één, 0.9 bij twee, 1.0 bij drie of meer | 1.0 |
| `due` | de vervaldatum (zie hieronder) | 12.0 |
| `age` | de leeftijd in dagen gedeeld door `age-max` (365), hoogstens 1.0 | 2.0 |
| `blocking` | 1 als het een niet-opgelost issue *blokkeert* | 8.0 |
| `priority <naam>` | 1, voor de prioriteit van het issue | Highest 8.0, High 6.0, Medium 3.9, Low 1.8, Lowest 0.9 |
| `project <KEY>` | 1, voor het project van het issue, als dat project een coëfficiënt heeft | geen |
| `tag <label>` | 1, voor elk label dat een coëfficiënt heeft | `next` 15.0 |

**Vervaldatum.** Net als in TaskWarrior wordt een bereik van 21 dagen afgebeeld op 0.2–1.0. Met
*dagen over tijd* = nu − de vervaldatum (gerekend vanaf het begin van die dag, negatief daarvoor):

| Dagen over tijd | Factor |
|---|---|
| 7 of meer (een week of langer over tijd) | 1.0 |
| van −14 tot 7 | (dagen over tijd + 14) × 0.8 / 21 + 0.2 |
| minder dan −14 (meer dan twee weken vooruit) | 0.2 |
| geen vervaldatum | 0 |

Een issue dat vandaag vervalt telt dus voor 0.73 × 12 = 8.8, een issue dat over twee weken of
later vervalt voor 0.2 × 12 = 2.4.

**Blokkeren.** *Blocked* en *blocking* gebruiken koppelingen van het type **Blocks** (zie
*Issues koppelen* in de [gebruikershandleiding](user-guide.md#linking-issues)) naar issues die
niet zijn opgelost. Zodra het andere issue is opgelost, telt de koppeling niet meer.

**Het label `next`.** Net als in TaskWarrior voegt het label `next` 15.0 toe: een issue met dat
label staat vrijwel altijd bovenaan. Het label telt ook mee voor `tags`.

**Voorbeelden.**

- Een issue van een jaar oud met twee labels: tags 0.9 × 1 + age 1 × 2 = **2.9**.
- Een issue met prioriteit *High*, het label `next`, dat een ander issue blokkeert en 73 dagen
  geleden is aangemaakt: tags 0.8 + age 0.4 + blocking 8 + priority High 6 + tag next 15 =
  **30.2**.
- Een issue dat door een niet-opgelost issue wordt geblokkeerd, zonder prioriteit, vandaag
  aangemaakt: blocked −5 = **−5**.

## Configuratie {#configuration}

De coëfficiënten staan in het configuratiebestand, onder `buggywuggy.taskwarrior.urgency` (zie
*Configuratiebestand* in de [installatiehandleiding](installation.md#configuration-file)). Het
sjabloon dat BuggyWuggy schrijft bevat ze allemaal, uitgecommentarieerd, met hun
standaardwaarden. Een bestand dat al bestond vóór deze versie heeft ze nog niet; kopieer de
sectie uit het sjabloon (`java -jar buggywuggy.jar config-template`). Herstart BuggyWuggy na een
wijziging.

```yaml
buggywuggy:
  taskwarrior:
    urgency:
      due-coefficient: 12.0          # urgency.due.coefficient
      blocking-coefficient: 8.0      # urgency.blocking.coefficient
      scheduled-coefficient: 5.0     # urgency.scheduled.coefficient
      active-coefficient: 4.0        # urgency.active.coefficient
      age-coefficient: 2.0           # urgency.age.coefficient
      age-max: 365                   # urgency.age.max (dagen; 0 betekent dat de leeftijd altijd volledig telt)
      annotations-coefficient: 1.0   # urgency.annotations.coefficient
      tags-coefficient: 1.0          # urgency.tags.coefficient
      project-coefficient: 1.0       # urgency.project.coefficient
      waiting-coefficient: -3.0      # urgency.waiting.coefficient
      blocked-coefficient: -5.0      # urgency.blocked.coefficient
      priority:                      # urgency.uda.priority.<naam>.coefficient
        Highest: 8.0
        High: 6.0
        Medium: 3.9
        Low: 1.8
        Lowest: 0.9
      tags:                          # urgency.user.tag.<label>.coefficient
        next: 15.0
      projects: {}                   # urgency.user.project.<KEY>.coefficient, bijv. {SHOP: 5.0}
```

- **De maps** `priority`, `tags` en `projects` vullen hun standaardwaarden aan: waarden die je
  instelt vervangen de standaardwaarde voor die sleutel, de andere houden de hunne. Zo verandert
  `priority: {High: 7.0}` alleen *High*. Zet een waarde op 0 om hem uit te schakelen. Namen worden
  vergeleken zonder op hoofdletters te letten.
- **Prioriteiten** die er niet in staan (bijvoorbeeld een die een beheerder heeft toegevoegd)
  tellen voor 0.
- **Omgevingsvariabelen** werken ook, bijvoorbeeld
  `BUGGYWUGGY_TASKWARRIOR_URGENCY_DUE_COEFFICIENT=10.0`. Voor de maps is het bestand makkelijker.

Het advies van TaskWarrior geldt hier ook: gebruik de urgentie een tijdje voordat je iets
verandert, wijzig coëfficiënten in kleine stappen (±1.0), en zorg dat geen enkele term de andere
overheerst. Met de prioriteitscoëfficiënten op 1.0 en alle andere op 0 sorteer je alleen op
prioriteit.

## API {#api}

- `POST /api/v1/issues/search` geeft bij elk issue `urgency` terug (null voor opgeloste issues),
  en sorteert erop met `"sort": "URGENCY"` (`"direction": "DESC"`, de standaard, zet de meest
  urgente bovenaan; opgeloste issues komen altijd als laatste). Bij sorteren op urgentie worden
  hoogstens de 10.000 meest recent aangemaakte issues bekeken die aan de zoekvraag voldoen.
- `GET /api/v1/issues/{key}/urgency` geeft de urgentie met haar termen:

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

Beide tonen alleen issues van projecten die je mag bekijken.

## Verschillen met TaskWarrior {#differences-from-taskwarrior}

BuggyWuggy heeft geen velden voor sommige eigenschappen van TaskWarrior; in plaats daarvan
worden deze gebruikt:

| TaskWarrior | BuggyWuggy |
|---|---|
| tags | labels |
| annotations | reacties |
| project (de taak heeft er een) | het issue heeft een component; elk issue zit in een project |
| `urgency.user.project.<name>` | per projectsleutel |
| priority H, M, L | de prioriteiten op naam, met Highest en Lowest erbij |
| started (actief) | statuscategorie *In progress* |
| scheduled (een geplande datum in het verleden) | het label `scheduled` |
| waiting (een wachtdatum in de toekomst) | het label `waiting` |
| depends | koppelingen van het type *Blocks* naar niet-opgeloste issues |
| completed en deleted taken | opgeloste issues, zonder urgentie |

Niet ondersteund: `urgency.inherit`, `urgency.user.keyword.*`, en coëfficiënten voor andere
door de gebruiker gedefinieerde attributen.
