<!-- source: taskwarrior.md 1051537f8ebe9ec5f0d11eda9219fe7569e804d6 machine -->
# Urgence de TaskWarrior {#taskwarrior-urgency}

BuggyWuggy peut classer les tickets de la même manière que [TaskWarrior](https://taskwarrior.org) classe les tâches : chaque
ticket ouvert reçoit une **urgence**, un nombre qui indique à quel point il nécessite une attention, et la
liste des tickets peut afficher en premier les tickets les plus urgents. L'urgence est calculée comme le fait TaskWarrior
([TaskWarrior: urgency](https://taskwarrior.org/docs/urgency/)), avec les qualités d'un ticket
dans BuggyWuggy à la place de celles d'une tâche.

## Contenu {#contents}

1. [Où l'urgence est affichée](#where-the-urgency-is-shown)
2. [Comment l'urgence est calculée](#how-the-urgency-is-calculated)
3. [Les termes](#the-terms)
4. [Configuration](#configuration)
5. [API](#api)
6. [Différences par rapport à TaskWarrior](#differences-from-taskwarrior)

## Où l'urgence est affichée {#where-the-urgency-is-shown}

La liste des tickets (**Tickets** dans la barre supérieure) a une colonne **Urgence**. Pour placer en premier les tickets les plus urgents, choisissez **Urgence** sous **Trier par** (décroissant). Comme toute condition de recherche, le tri fait partie de l'adresse de la page et d'un filtre enregistré, donc un filtre tel que *mes tickets non résolus, par urgence* peut être enregistré et partagé.

Sur la **page du ticket**, les détails affichent l'**Urgence** du ticket. Cliquez sur la valeur pour voir comment elle a été calculée, ligne par ligne, comme le montre `task info` de TaskWarrior :

```
Urgency       2.9

    tags    0.9 *    1 =    0.9
    age       1 *    2 =      2
                         ------
                            2.9
```

Chaque ligne correspond à un terme : la valeur du ticket pour ce terme (son *facteur*), multipliée par le *coefficient* du terme, est la part du terme. Seuls les termes qui ajoutent quelque chose sont listés. L'urgence est la somme des parts.

**Les tickets résolus n'ont pas d'urgence** (affichés comme `–`) : la liste de rapports de `next` de TaskWarrior ne contient que les tâches en attente. Lors du tri par urgence, ils apparaissent en dernier.

## Comment l'urgence est calculée {#how-the-urgency-is-calculated}

L'urgence est la somme de plusieurs termes :

    urgency = Σ factor(term) × coefficient(term)

La plupart des facteurs sont 0 ou 1 (le ticket possède ou non la qualité) ; les facteurs pour les étiquettes, les annotations, la date d'échéance et l'âge varient entre 0 et 1. Les coefficients proviennent du fichier de configuration, avec les valeurs par défaut de TaskWarrior. Un coefficient positif rend les tickets possédant cette qualité plus urgents, un coefficient négatif moins urgents.

L'urgence est calculée lorsqu'elle est affichée, donc elle change d'elle-même au fil du temps (âge, date d'échéance) et dès qu'un ticket change.

## Les termes {#the-terms}

| Terme | Facteur dans BuggyWuggy | Coefficient par défaut |
|---|---|---|
| `project` | 1 lorsque le ticket a au moins une composante | 1.0 |
| `active` | 1 lorsque son état est dans la catégorie *En cours* | 4.0 |
| `scheduled` | 1 lorsqu'il a l'étiquette `scheduled` | 5.0 |
| `waiting` | 1 lorsqu'il a l'étiquette `waiting` | −3.0 |
| `blocked` | 1 lorsqu'un ticket non résolu *bloque* celui-ci | −5.0 |
| `annotations` | ses commentaires : 0.8 pour un, 0.9 pour deux, 1.0 pour trois ou plus | 1.0 |
| `tags` | ses étiquettes : 0.8 pour une, 0.9 pour deux, 1.0 pour trois ou plus | 1.0 |
| `due` | sa date d'échéance (voir ci-dessous) | 12.0 |
| `age` | son âge en jours divisé par `age-max` (365), au maximum 1.0 | 2.0 |
| `blocking` | 1 lorsqu'il *bloque* un ticket non résolu | 8.0 |
| `priority <name>` | 1, pour la priorité du ticket | Très haute 8.0, Haute 6.0, Moyenne 3.9, Basse 1.8, Très basse 0.9 |
| `project <KEY>` | 1, pour le projet du ticket, lorsque ce projet a un coefficient | none |
| `tag <label>` | 1, pour chaque étiquette qui a un coefficient | `next` 15.0 |

**Date d'échéance.** Comme TaskWarrior, une plage de 21 jours est mappée à 0.2–1.0. Avec *jours en retard* =
maintenant − la date d'échéance (comptée à partir du début de cette journée, négative avant celle-ci) :

| Jours en retard | Facteur |
|---|---|
| 7 ou plus (un mois ou plus en retard) | 1.0 |
| de −14 à 7 | (jours en retard + 14) × 0.8 / 21 + 0.2 |
| moins de −14 (plus de deux semaines à l'avance) | 0.2 |
| pas de date d'échéance | 0 |

Ainsi, un ticket dû aujourd'hui compte pour 0.73 × 12 = 8.8, un ticket dû dans deux semaines ou plus tard pour
0.2 × 12 = 2.4.

**Bloque.** *Bloqué* et *bloquant* utilisent des liens du type **Bloque** (voir *Lier des tickets*
dans le [Guide utilisateur](user-guide.md#linking-issues)) vers des tickets non résolus. Une fois que
l'autre ticket est résolu, le lien ne compte plus.

**L'étiquette `next`.** Comme dans TaskWarrior, l'étiquette `next` ajoute 15.0 : un ticket avec celle-ci est
pratiquement toujours en tête. Son étiquette compte également pour `tags`.

**Exemples.**

- Un ticket d'un an avec deux étiquettes : étiquettes 0.9 × 1 + âge 1 × 2 = **2.9**.
- Un ticket avec la priorité *Haute*, l'étiquette `next`, qui bloque un autre et a été créé il y a 73 jours :
  étiquettes 0.8 + âge 0.4 + bloquant 8 + priorité haute 6 + étiquette suivante 15 = **30.2**.
- Un ticket bloqué par un ticket non résolu, sans priorité, créé aujourd'hui : bloqué −5 = **−5**.

## Configuration {#configuration}

Les coefficients sont définis dans le fichier de configuration, sous `buggywuggy.taskwarrior.urgency`
(voir *Fichier de configuration* dans le [Guide d'installation](installation.md#configuration-file)).
Le modèle fourni par BuggyWuggy les contient tous, commentés, avec leurs valeurs par défaut. Un fichier
existant avant cette version ne les contient pas encore ; copiez la section du modèle
(`java -jar buggywuggy.jar config-template`). Redémarrez BuggyWuggy après toute modification.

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

- **Les cartes** `priority`, `tags` et `projects` ajoutent à leurs valeurs par défaut : les entrées que vous définissez
  remplacent la valeur par défaut pour cette clé, les autres conservent les leurs. Ainsi `priority: {High: 7.0}` modifie
  uniquement *High*. Définissez une valeur à 0 pour la désactiver. Les noms sont comparés sans tenir compte de la casse.
- **Les priorités** non listées (par exemple une que l'administrateur a ajoutée) comptent pour 0.
- **Les variables d'environnement** fonctionnent également, par exemple
  `BUGGYWUGGY_TASKWARRIOR_URGENCY_DUE_COEFFICIENT=10.0`. Pour les cartes, le fichier est plus facile à utiliser.

Le conseil de TaskWarrior s'applique ici également : utilisez l'urgence pendant un certain temps avant de modifier quoi que ce soit,
modifiez les coefficients par petites étapes (±1.0), et veillez à ce qu'aucun terme unique ne domine les autres.
En définissant les coefficients de priorité à 1.0 et tous les autres à 0, le tri se fait uniquement par priorité.

## API {#api}

- `POST /api/v1/issues/search` renvoie `urgency` avec chaque ticket (null pour les tickets résolus),
  et les trie selon ce critère avec `"sort": "URGENCY"` (`"direction": "DESC"`, la valeur par défaut, place les
  tickets les plus urgents en premier ; les tickets résolus apparaissent toujours en dernier). Le tri par urgence tient compte au maximum des
  10 000 tickets les plus récents créés qui correspondent.
- `GET /api/v1/issues/{key}/urgency` renvoie l'urgence avec ses termes :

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

Les deux ne montrent que les tickets des projets que vous pouvez consulter.

## Différences par rapport à TaskWarrior {#differences-from-taskwarrior}

BuggyWuggy n'a pas de champs pour certaines des qualités de TaskWarrior ; ceux-ci sont utilisés à la place :

| TaskWarrior | BuggyWuggy |
|---|---|
| tags | étiquettes |
| annotations | commentaires |
| projet (le task en a un) | le ticket a une composante ; chaque ticket est dans un projet |
| `urgency.user.project.<name>` | par clé de projet |
| priorité H, M, L | les priorités par nom, avec Highest et Lowest ajoutés |
| started (actif) | catégorie d'état *En cours* |
| scheduled (une date planifiée dans le passé) | l'étiquette `scheduled` |
| waiting (une date d'attente dans le futur) | l'étiquette `waiting` |
| depends | liens du type *Bloque* vers des tickets non résolus |
| tâches terminées et supprimées | tickets résolus, sans urgence |

Non pris en charge : `urgency.inherit`, `urgency.user.keyword.*`, et les coefficients pour d'autres
attributs définis par l'utilisateur.
