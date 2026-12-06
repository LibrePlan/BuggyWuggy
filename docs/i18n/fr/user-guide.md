<!-- source: user-guide.md 3df722c5cee389322e46abd3e2fc6c5418106c0c machine -->
# Guide utilisateur de BuggyWuggy {#buggywuggy-user-guide}

BuggyWuggy est un outil de suivi des problèmes : un endroit où une équipe enregistre, discute et suit les bugs,
les tâches et d'autres travaux. Si vous avez déjà utilisé Jira, beaucoup de choses vous sembleront familières.

> BuggyWuggy est en phase de développement précoce. Ce guide décrit ce qui fonctionne aujourd'hui. Les fonctionnalités
> qui ne sont pas encore disponibles sont listées à la fin.

## Contenu {#contents}

1. [Concepts](#concepts)
2. [Se connecter et se déconnecter](#logging-in-and-out)
3. [Se repérer](#finding-your-way-around)
4. [Projets](#projects)
5. [Créer un ticket](#creating-an-issue)
6. [Page du ticket](#the-issue-page)
7. [Travailler sur un ticket](#working-on-an-issue)
8. [Sous-tâches et épopées](#sub-tasks-and-epics)
9. [Commentaires](#comments)
10. [Suivi du temps](#time-tracking)
11. [Mise en forme du texte avec Markdown](#formatting-text-with-markdown)
12. [Pièces jointes](#attachments)
13. [Lier des tickets](#linking-issues)
14. [Suivre des tickets](#watching-issues)
15. [Tickets restreints](#restricted-issues)
16. [Tests](#tests)
17. [Processus](#processes)
18. [Rechercher des tickets](#searching-for-issues)
19. [Le tableau](#the-board)
20. [Filtres enregistrés](#saved-filters)
21. [Exporter et imprimer](#exporting-and-printing)
22. [Votre profil](#your-profile)
23. [Notifications par e-mail](#e-mail-notifications)
24. [Paramètres du projet](#project-settings)
25. [Autorisations : pourquoi ne puis-je pas… ?](#permissions-why-cant-i)
26. [Envoyer des retours aux développeurs](#sending-feedback-to-the-developers)
27. [Non disponible pour le moment](#not-available-yet)

## Concepts {#concepts}

| Term | Meaning |
|---|---|
| **Projet** | Une collection de tickets, par exemple un produit ou une équipe. Chaque projet a un **code** court, tel que `BUG`. |
| **Ticket** | Une unité de travail : un bug, une tâche, une histoire… Chaque ticket a un **code** composé du code du projet et d'un numéro, par exemple `BUG-12`. |
| **Type de ticket** | Le type de ticket : **Épopée**, **Histoire**, **Fonctionnalité** (une nouvelle capacité ou une amélioration), **Tâche**, **Bug** ou **Sous-tâche**. |
| **État** | Où se trouve le ticket dans sa vie : **Ouvert**, **En cours**, **Réouvert**, **Résolu** ou **Fermé**. |
| **Résolution** | *Pourquoi* un ticket est terminé : **Corrigé**, **Ne sera pas corrigé**, **Doublon**, **Impossible de reproduire** ou **Fait**. Un ticket sans résolution est *non résolu*. |
| **Priorité** | Combien le ticket est important : **Très élevée**, **Élevée**, **Moyenne** (la valeur par défaut), **Basse**, **Très basse**. |
| **Assigné à** | La personne qui travaille sur le ticket. |
| **Auteur du ticket** | La personne qui a signalé le ticket (normalement celle qui l'a créé). |
| **Suivre** | Quelqu'un qui suit un ticket. |
| **Rôles du projet** | Un rôle tel que *Développeurs* ou *Directeurs budgétaires*. Les rôles sont les mêmes dans chaque projet, mais qui a un rôle est défini par projet. |
| **Régime d'autorisation** | Indique, pour chaque autorisation, quels rôles (ou groupes, utilisateurs…) la détiennent. Un régime appartient à un **projet**, pas à une personne : chaque projet utilise un régime, et plusieurs projets peuvent le partager. |
| **Étiquettes, composantes, versions** | Des moyens optionnels de regrouper les tickets. Les étiquettes sont des mots libres ; les composantes (parties du produit) et les versions sont définies par projet par ses administrateurs. |

## Connexion et déconnexion {#logging-in-and-out}

Ouvrez BuggyWuggy dans votre navigateur et connectez-vous avec le nom d'utilisateur et le mot de passe que votre administrateur
vous a fournis. Si vous essayez d'ouvrir une page sans être connecté, vous êtes redirigé vers cette page
immédiatement après la connexion.

Pour vous déconnecter, cliquez sur votre nom dans le coin supérieur droit et choisissez **Se déconnecter**. Une connexion reste
valide pendant un certain nombre d'heures d'inactivité (8 par défaut) ; après cela, vous êtes invité à vous reconnecter.

Après plusieurs tentatives de connexion infructueuses, la connexion est bloquée pendant un certain temps. Attendez 15 minutes ou
demandez à votre administrateur de réinitialiser votre mot de passe.

### Authentification à deux facteurs {#two-factor-login}

Votre administrateur peut faire en sorte que BuggyWuggy demande un deuxième facteur : après votre mot de passe, un code à 6 chiffres provenant d'une application d'authentification sur votre téléphone, telle que Aegis, FreeOTP, Google Authenticator ou Microsoft Authenticator.

La première fois, BuggyWuggy affiche un assistant :

1. **Scan** : scannez le code QR avec l'application. Si vous ne pouvez pas le faire, saisissez la clé située en dessous dans l'application.
2. **Vérifier** : entrez le code que l'application affiche maintenant pour BuggyWuggy.
3. **Codes de récupération** : enregistrez les 10 codes de récupération (**Copier** ou **Télécharger**) quelque part en sécurité, ne pas les stocker sur votre téléphone. Chacun permet de vous connecter une seule fois lorsque vous n'avez pas votre téléphone. Ils ne sont affichés qu'une seule fois.

Après cela, chaque connexion demande le code actuel de l'application. À la place, vous pouvez entrer un code de récupération ; BuggyWuggy vous indique alors combien de codes vous avez encore restants. Perdu votre téléphone ou avez-vous épuisé vos codes de récupération ? Demandez à votre administrateur de réinitialiser votre authentification à deux facteurs : vous passerez à nouveau par l'assistant lors de la prochaine connexion.

## Trouver votre chemin {#finding-your-way-around}

La barre en haut de chaque page contient :

- **BuggyWuggy** (le logo) : retour à la page d'accueil.
- **Projets** : tous les projets que vous pouvez voir.
- **Tickets** : la page de recherche, ouverte avec les tickets assignés à vous qui ne sont pas encore résolus.
- **Le champ de recherche** : tapez une clé de ticket telle que `BUG-12` et appuyez sur Entrée pour ouvrir ce ticket
  immédiatement. Tapez n'importe quoi d'autre pour le rechercher.
- **Administration** : uniquement pour les administrateurs de BuggyWuggy ; voir le
  [Guide d'installation](installation.md#administration).
- **Aide** : ce guide utilisateur, le guide administrateur (pour les administrateurs), la licence de
  BuggyWuggy (la GNU AGPL) et **À propos de BuggyWuggy** : la version, où obtenir le code source,
  et si cette installation prend en charge le projet, et
  [**Envoyer des commentaires**](#sending-feedback-to-the-developers) et
  [**Support et formation**](#support-and-training). Chacun s'ouvre dans un nouvel onglet. Le
  champ de recherche en haut (appuyez sur **/** pour y accéder) liste les sections qui
  contiennent toutes les mots que vous tapez et marque chaque occurrence dans le texte ; **Entrée**
  et **Maj+Entrée** vont au suivant et au précédent.
- **Votre nom** : le menu avec **Profil** et **Se déconnecter**.

Chaque ticket et chaque recherche a son propre adresse (URL). Vous pouvez la sauvegarder en signet ou la transmettre à
un collègue.

## Projets {#projects}

**Projets** affiche les projets auxquels vous avez accès. Utilisez le champ de recherche pour trouver un projet par
nom ou clé, puis cliquez sur un projet pour l'ouvrir. **Board**, à droite de chaque projet, ouvre son
[board](#the-board).

Une page de projet affiche le nom, la clé, le responsable et la description du projet, ainsi que ses tickets avec
les plus récents mis à jour en premier. À partir d'ici, vous pouvez :

- **Créer un ticket** : créer un nouveau ticket dans ce projet.
- **Board** : ouvrir le [board](#the-board) du projet.
- **Rechercher des tickets** : ouvrir la page de recherche pour ce projet, affichant ses tickets non résolus.
- **Paramètres du projet** : uniquement pour les administrateurs de projet ; voir [Paramètres du projet](#project-settings).

### Créer un projet {#creating-a-project}

Si vous êtes autorisé à créer des projets (par défaut uniquement les administrateurs), la page **Projets** a un bouton **Créer un projet**. Entrez :

- **Dénomination** : par exemple *Portail client*.
- **Clé** : 2 à 10 caractères ; une lettre d'abord, puis des lettres, des chiffres ou `_`. BuggyWuggy propose une clé à partir du nom (*Portail client* → `CP`), que vous pouvez modifier. La clé devient partie de chaque clé de ticket, donc gardez-la courte.
- **Désignation des marchandises** (facultatif).

Vous devenez le responsable du projet.

## Créer un ticket {#creating-an-issue}

Choisissez **Créer un ticket** sur une page de projet. Remplissez les champs suivants :

| Champ | |
|---|---|
| **Type** | Obligatoire. La tâche est préselectionnée. |
| **Épopée** | Pour une histoire, une fonctionnalité, une tâche ou un bug : l'épopée à laquelle il appartient. Facultatif ; il peut également être défini plus tard ([Changer le type ou le parent](#changing-the-type-or-parent)). |
| **Résumé** | Obligatoire. Une ligne qui indique de quoi le ticket traite. |
| **Désignation des marchandises** | Détails : étapes pour reproduire, comportement attendu et réel, contexte. |
| **Priorité** | Moyenne sauf si vous choisissez autre chose. |
| **Assigné à** | Affiché uniquement si vous pouvez assigner des tickets. Laissez vide pour ne pas assigner le ticket. |
| **Étiquettes** | Mots libres sans espaces. Appuyez sur Entrée, espace ou virgule après chaque étiquette. |
| **Composantes**, **Correction des versions** | Affichés uniquement si le projet les a. |
| **Date d'échéance** | Facultatif. |

Choisissez **Créer**. Le nouveau ticket s'ouvre, avec l'état **Ouvert**. Vous et l'auteur du ticket le suivez automatiquement.

## La page du ticket {#the-issue-page}

Une page de ticket affiche :

- **Le fil d'ariane** en haut : le projet, le ticket parent (pour les sous-tâches et les tickets dans une épopée),
  et la clé du ticket.
- Le **résumé** comme titre.
- **Les boutons d'action** : Éditer, étapes du workflow telles que *Démarrer le progrès*, Suivre, Bouger, et plus.
  La plupart des boutons ne sont visibles que si vous pouvez les utiliser. **Bouger** est toujours visible ; lorsqu'il ne peut
  pas être utilisé, il est gris, et le **?** à côté indique pourquoi.
- **La désignation des marchandises**.
- **Les sous-tâches** ou **Les enjeux de cette épopée**, s'il y en a.
- **Les pièces jointes**.
- **Les questions liées**.
- **Les liens externes**, tels que les demandes de tirage qui se réfèrent à un ticket importé.
- **Les onglets Commentaires** et **Historique**.
- À droite, les **détails** : l'état et la résolution, le type, la priorité, l'assigné à, l'auteur du ticket,
  les étiquettes, les composantes, les versions, la date d'échéance, l'*urgence* de TaskWarrior (cliquez dessus pour voir comment elle est
  calculée, voir [TaskWarrior urgency](taskwarrior.md)), et quand le ticket a été créé, mis à jour et
  résolu. Pour un ticket importé d'un autre suivi, *Importé depuis* indique d'où
  il provient, tel que `forgejo/website#12`, avec un lien vers l'original.

L'onglet **Historique** liste chaque modification jamais faite au ticket : qui a changé quel champ, quand,
de quoi à quoi (valeur ancienne → nouvelle valeur). Cela inclut les changements d'état, les liens et les pièces jointes.
Pour les étiquettes, les composantes et les versions, il affiche les valeurs ajoutées (**+**, vert) et supprimées
(**−**, rouge). Les tickets liés, le parent et les liens vers d'autres suivi peuvent être cliqués ; les longs textes
tels que les désignations des marchandises sont coupés après quelques lignes, avec **Afficher plus** pour lire tout.
L'historique ne peut pas être modifié.

Les clés de ticket continuent de fonctionner lorsqu'une clé de projet change : `OLD-12` puis mène à `NEW-12`.

Les **tickets importés** conservent leurs auteurs et dates originaux, ainsi que leur historique du suivi d'origine.
Ils reçoivent un nouveau numéro dans le projet ; le numéro original est affiché comme *Importé depuis*
et dans l'historique. Les personnes n'ayant pas de compte dans BuggyWuggy sont affichées par leur nom, depuis un
compte *témoin* qui ne peut pas se connecter. Les sous-tickets de GitHub deviennent des sous-tâches (un niveau
profond) ou des liens *relates to*.

## Travailler sur un ticket {#working-on-an-issue}

### Modification {#editing}

Choisissez **Modifier** pour changer le résumé, la désignation des marchandises, la priorité, les étiquettes, les composantes, les versions affectées, les versions de correction et la date d'échéance. Choisissez **Enregistrer**. Seuls les champs que vous avez effectivement modifiés sont enregistrés et inscrits dans l'historique.

Si quelqu'un d'autre a modifié le ticket pendant que vous étiez en train de le modifier, votre modification n'est pas enregistrée. Vous voyez le message *Modifié par quelqu'un d'autre*, et la page affiche la dernière version. Réalisez à nouveau votre modification. Ainsi, personne ne surécrit par accident le travail de quelqu'un d'autre.

### Attribution {#assigning}

Si vous pouvez attribuer des tickets, le champ **Assigné à** à droite est un menu déroulant. Tapez une partie d'un
nom pour effectuer une recherche, puis sélectionnez une personne ou **Non assigné**. Le changement est enregistré immédiatement. Seules
les personnes qui peuvent travailler sur des tickets dans le projet (par défaut les *Développeurs* et *Administrateurs*
du projet) peuvent être attribuées.

### Attribution à un groupe {#assigning-to-a-group}

Un ticket peut également être attribué à un **groupe**, tel que *Support* ou *Deuxième ligne*, lorsqu'il n'est pas encore clair qui le prendra. Le ticket attend alors dans la **file d'attente** du groupe jusqu'à ce qu'un de ses membres le prenne. Choisissez le groupe dans le champ **Groupe assigné** à droite, ou lors de la création du ticket. Seuls les groupes comportant au moins un membre pouvant être attribué des tickets dans le projet peuvent être sélectionnés, et vous devez avoir la même autorisation qu'pour l'attribution.

Un ticket attribué à un groupe peut être dans l'un des trois états suivants :

| Assigné à | Groupe assigné | Signification |
|---|---|---|
| une personne | — | Un ticket attribué normalement. |
| — | un groupe | En file d'attente : chaque membre du groupe le voit sous **Attendre dans mes groupes** et reçoit les e-mails concernant ce ticket. |
| une personne | un groupe | Pris : ce membre travaille dessus ; le groupe reste, donc le ticket peut revenir en file d'attente. |

- **Prenez** (sous les champs à droite) vous attribue le ticket. Vous pouvez prendre un ticket lorsque vous êtes membre du groupe *et* pouvez être attribué des tickets dans le projet. Sinon, le bouton est gris, avec un **?** qui indique la raison.
- **Retourner au *groupe*** (Libérer) supprime l'assigné, donc le ticket attend à nouveau dans la file d'attente. L'assigné peut le faire, ainsi que toute personne pouvant attribuer des tickets.
- Prendre et Libérer apparaissent dans l'**Historique** du ticket, comme tout changement d'assigné.
- **Mes tickets** (le lien **Tickets** en haut) affiche les tickets *Attendre dans mes groupes* en dessous de vos propres tickets. **Filtres** propose la même recherche en raccourci.
- Lorsqu'un groupe est supprimé, ses tickets quittent la file d'attente (avec une entrée dans l'historique) ; un ticket que membre a déjà pris reste avec ce membre. Un membre qui quitte le groupe garde les tickets qu'il a pris.
- Lorsqu'un ticket se déplace vers un autre projet où personne dans le groupe ne peut être attribué de tickets, il quitte la file d'attente du groupe ; la boîte de dialogue de déplacement vous informe à l'avance.

### Déplacement dans le workflow {#moving-through-the-workflow}

Les boutons du workflow déplacent le ticket vers un autre état :

| Bouton | De | Vers |
|---|---|---|
| **Démarrer le travail** | Ouvert, Réouvert | En cours |
| **Arrêter le travail** | En cours | Ouvert |
| **Résoudre le ticket** | Ouvert, En cours, Réouvert | Résolu |
| **Fermer le ticket** | Ouvert, En cours, Réouvert, Résolu | Fermé |
| **Réouvrir le ticket** | Résolu, Fermé | Réouvert |

Lorsque vous résolvez ou fermez un ticket, BuggyWuggy demande la **résolution** (« Terminé » est préselectionné). Lorsqu'un ticket est réouvert, sa résolution est effacée, donc il est considéré comme non résolu à nouveau. Les tickets résolus sont affichés avec leur clé barrée dans les listes de tickets.

### Déplacer un ticket vers un autre projet {#moving-an-issue-to-another-project}

Choisissez **Déplacer** pour transférer un ticket vers un autre projet, par exemple lorsqu'il a été signalé dans le mauvais endroit. Choisissez le projet ; la boîte de dialogue montre les changements qui interviennent, et **Déplacer** déplace le ticket.

- Le ticket obtient une **nouvelle clé** dans le projet cible (`BUG-12` devient, disons, `SUP-48`). Il garde
  ses commentaires, pièces jointes, historique, liens, personnes qui le suivent, auteur du ticket et priorité. Les états partagés restent les mêmes. Un [état personnalisé](#custom-statuses) appartient au projet source, donc le ticket prend l'état de départ du workflow de destination (normalement *Ouvert*). La boîte de dialogue affiche un aperçu du changement, et l'historique du ticket le note.
- Dans son ancien emplacement reste un **ticket fermé avec l'ancienne clé**, le même résumé et résolution
  *Déplacé*. Il a un commentaire *Déplacé vers SUP-48.*, un lien *déplacé vers*, et une notice en haut, donc les anciens liens et signets mènent toujours au ticket. Ce ticket est fermé définitivement : il ne peut pas être rouvert ou déplacé lui-même. *Déplacé* n'est pas proposé comme résolution lorsqu'on résout un ticket soi-même.
- **Composantes et versions** sont conservées si le projet cible en a une avec le même nom ; sinon elles sont supprimées. L'**assigné à** est conservé s'il peut être assigné des tickets dans le projet cible ; sinon le ticket devient non assigné. Un ticket dans une **épopée** quitte l'épopée.
- Les personnes qui suivent le ticket reçoivent une notification du déplacement.
- Pour un ticket qui est arrivé **par e-mail**, les réponses par e-mail passent maintenant par la boîte aux lettres du nouveau projet ; si ce projet n'a pas de boîte aux lettres, elles continuent à passer par l'ancienne. Les réponses aux anciens e-mails, avec l'ancienne clé dans leur objet, atteignent toujours le ticket. La boîte de dialogue indique quelle boîte aux lettres est utilisée.

Tous les tickets ne peuvent pas être déplacés. Le bouton **Déplacer** est alors gris ; pointez le **?** à côté
pour voir pourquoi, ou cliquez dessus pour venir ici :

- Un ticket qui a déjà été **déplacé** (le ticket fermé avec l'ancienne clé) ne peut pas être déplacé.
- Les **épopées** ne peuvent pas être déplacées, ni les **sous-tâches**, ni les tickets qui **ont des sous-tâches** : un parent et ses enfants sont toujours dans le même projet.
- Vous devez avoir le droit de **supprimer des tickets** dans le projet où se trouve le ticket (par défaut
  *Administrateurs* du projet), et de **créer des tickets** dans le projet vers lequel il va. Seuls
  ces projets sont proposés.
- Les tickets dans un projet **archivé** ne peuvent pas être déplacés, et les projets archivés ne sont pas proposés.

### Suppression {#deleting}

Si vous pouvez supprimer des tickets, le menu **⋯** à côté des boutons d'action a l'option **Supprimer**. La suppression
n'est pas réversible :

- La suppression d'un ticket supprime également ses sous-tâches.
- La suppression d'une épopée conserve les tickets qu'elle contient ; ils n'appartiennent simplement plus à une épopée.

## Sous-tâches et épopées {#sub-tasks-and-epics}

Les tickets peuvent être organisés en trois niveaux :

```
Epic                  – a large piece of work
 └── Story, Feature, Task, Bug – a standard issue
      └── Sub-task    – a small step of a standard issue
```

- Sur un **ticket standard**, choisissez **Créer une sous-tâche** pour diviser le travail en étapes.
- Sur une **épopée**, choisissez **Ajouter un ticket à l’épopée** pour créer une histoire, une fonctionnalité, une tâche ou un bug à l’intérieur.

Les enfants sont listés sur la page du parent avec leur état, et le parent est affiché dans
les fil d’ariane de chaque enfant.

Lorsque vous créez une histoire, une fonctionnalité, une tâche ou un bug avec **Créer un ticket**, vous pouvez choisir son
**Épopée** dès le départ.

### Changer le type ou le parent {#changing-the-type-or-parent}

Un ticket qui aurait dû être une sous-tâche, ou qui aurait dû appartenir à une épopée, peut être corrigé ultérieurement. Choisissez **Type ou parent** sur le ticket (ou le stylo à côté de son type, ou l'icône d'arbre sur sa carte sur le conseil). Le dialogue affiche le **Type**, et en dessous le champ qui correspond au type :

- **Épopée** pour une histoire, fonctionnalité, tâche ou bug : l'épopée à laquelle il appartient, ou vide s'il n'en a pas ;
- **Ticket parent** pour une sous-tâche : l'histoire, fonctionnalité, tâche ou bug dont elle est une étape ;
- rien pour une épopée, qui n'a pas de parent.

Les deux champs suggèrent uniquement les tickets du même projet qui correspondent. Une tâche devient une sous-tâche en choisissant *Sous-tâche* et son parent en une seule fois ; une sous-tâche devient une tâche en choisissant *Tâche* (et une épopée, si vous le souhaitez). En dessous des champs, le dialogue indique ce qui changera. Les deux changements apparaissent dans l'historique du ticket.

Certains types ne peuvent pas être choisis ; ils sont affichés en gris avec la raison :

- un ticket avec des sous-tâches (ou une épopée avec des tickets) garde son niveau tant qu'il en a ;
- une exécution de test reste une exécution de test, un processus reste un processus, et aucun autre ticket ne devient un processus ; une étape d'un processus reste une sous-tâche de ce processus ;
- un type dont le workflow n'a pas l'état actuel du ticket.

Sur une épopée, **Ajouter un ticket existant** place une histoire, fonctionnalité, tâche ou bug du projet dans l'épopée ; si elle est dans une autre épopée, le dialogue le précise avant de la déplacer. Le changement de type ou de parent nécessite l'autorisation *Modifier les tickets*.

## Commentaires {#comments}

L'onglet **Commentaires** affiche la discussion sur un ticket, du plus ancien au plus récent.

- **Ajouter un commentaire** : tapez dans la zone située en bas et choisissez **Ajouter un commentaire**, ou appuyez sur
  **Ctrl+Enter** (**⌘+Enter** sur un Mac). Vous suivez alors automatiquement le ticket.
- **Modifier ou supprimer** votre propre commentaire avec le menu **⋯** sur le commentaire. Les commentaires modifiés sont
  marqués *édités*. Les administrateurs de projet peuvent modifier et supprimer les commentaires de tout le monde.

Les commentaires, comme les descriptions, peuvent être formatés avec Markdown : voir la section suivante.

Ajouter un commentaire met à jour l'heure *Mis à jour* du ticket, mais ne perturbe jamais quelqu'un qui modifie le ticket en même temps.

## Suivi du temps {#time-tracking}

En dessous de chaque éditeur de commentaire se trouve un champ **Temps passé** : combien de temps le travail a pris. Tapez-le en jours,
heures et minutes, dans n'importe quel ordre, avec ou sans espaces :

| Vous tapez | Cela signifie |
|---|---|
| `15h`, `13m`, `1h 30m`, `2h30m` | heures et minutes |
| `1.5h`, `0,5d` | décimales pour les jours et les heures |
| `4d` | 4 jours de 8 heures (la durée de la journée est définie par votre administrateur BuggyWuggy) |
| `2` | un nombre seul est en heures |
| `0` | aucun temps, intentionnellement |

Le champ affiche ce qu'il a lu à mesure que vous tapez (*= 32h*), ou ce qui n'est pas correct. Les temps sont stockés
en minutes, au maximum 999 heures par commentaire, et toujours affichés en heures et minutes : une horloge avec
*1h 30m* à côté de la date du commentaire. Tout le monde qui peut voir le commentaire voit son temps.

- **Changer le temps** : éditez le commentaire avec le menu **⋯**. Vous pouvez également ajouter un temps à un
  commentaire plus ancien. Chaque modification d'un temps est enregistrée dans l'historique du ticket.
- **Temps requis** : un projet peut exiger un temps avec chaque commentaire. Le champ a alors un
  astérisque rouge, et **Ajouter un commentaire** reste désactivé jusqu'à ce qu'il soit rempli (`0` est acceptable). Un temps
  requis peut être défini à `0`, mais ne peut pas être supprimé.
- **Aucun taux de coût encore** : dans un projet qui exige un temps, vous ne pouvez commenter qu'une fois qu'un directeur budgétaire a défini votre taux de coût. Jusqu'à ce moment-là, l'éditeur est désactivé, et le **?** à côté de lui
  mentionne les directeurs budgétaires du projet.

Les réponses par courriel et les commentaires importés n'ont jamais besoin d'un temps.

### Budgets et taux de coût {#budgets-and-cost-rates}

Les directeurs budgétaires (par défaut le rôle *Administrateurs* du projet, avec l'autorisation *Directeur budgétaire*) voient les coûts de temps. Personne d'autre ne voit les taux, les coûts ou les budgets : pas sur la page du ticket, dans les e-mails, via l'API ou dans les webhooks.

- **Paramètres du projet → Budget** : le budget du projet (vide pour aucun budget), si le temps est requis, et le **taux de coût** (un montant par heure) de chaque personne qui peut commenter dans le projet. Les personnes sans taux apparaissent en premier.
- **Qui est un directeur budgétaire** : les membres du rôle *Administrateurs* du projet. Pour donner à quelqu'un ce droit, ajoutez-le à ce rôle sous **Personnes et rôles** ; pour le retirer, supprimez-le. Donner ce droit sans administration de projet n'est pas encore possible via l'interface web.
- **Les taux sont figés à la réservation** : un temps conserve le taux du moment où il a été entré, donc un nouveau taux s'applique uniquement au temps réservé à partir de ce moment. Le temps réservé sans taux n'a aucun coût et est affiché comme *heures sans taux de coût*. Une fois que ces personnes ont un taux, **Appliquer les taux actuels là où nécessaire** (à côté de cette ligne dans l'*Aperçu*) donne à ce temps leur taux actuel et son coût, après confirmation. Le temps qui avait déjà un taux le conserve.
- **Temps et budget** dans la colonne de droite d'un ticket : le temps et le coût du ticket (avec ses sous-tâches, s'il en a) et le budget du projet : utilisé et restant, avec une barre qui devient orange à partir de 90 % et rouge au-delà du budget.
- **Déplacer un ticket** vers un autre projet laisse son temps et son coût dans le budget du projet où le travail a été effectué ; le panneau l'affiche comme *dépensé dans le projet ABC*.

## Formatage du texte avec Markdown {#formatting-text-with-markdown}

Les descriptions et les commentaires sont rédigés en **Markdown**, le format utilisé par GitHub et GitLab. Le texte
sans aucun formatage reste tel que vous l'avez tapé : chaque saut de ligne est conservé.

Alors que vous tapez, un **aperçu** à côté du texte affiche le résultat ; lorsque l'espace est limité,
commutez entre **Écrire** et **Aperçu** au-dessus du texte. La barre d'outils au-dessus du texte ajoute le
formatage pour vous, autour du texte sélectionné ou au curseur : gras, italique, barré,
code, lien, listes, une liste de tâches, une citation et un bloc de code. **Ctrl+B**, **Ctrl+I** et **Ctrl+K**
(**⌘** sur un Mac) rendent la sélection en gras, italique ou un lien ; **Ctrl+Z** l'annule.

| Vous tapez | Vous obtenez |
|---|---|
| `**bold**`, `_italic_`, `~~struck~~` | **gras**, *italique*, barré |
| `` `code` `` | `code`, pour les noms, les commandes et les petits morceaux de code |
| Une ligne avec trois guillemets inversés, le code, et à nouveau trois guillemets inversés | Un bloc de code |
| `# Heading`, `## Smaller heading` | Les titres |
| `- item` ou `1. item` au début des lignes | Une liste à puces ou numérotée |
| `- [ ] to do` et `- [x] done` | Une liste de tâches avec des cases à cocher |
| `> text` | Une citation |
| `[text](https://example.org)` | Un lien ; une adresse `https://…` non formatée devient un lien par elle-même |
| `BUG-12` | Un lien vers le ticket BUG-12, lorsque le projet BUG existe |
| `![screenshot](attachment:screen.png)` | L'image `screen.png` depuis les pièces jointes du ticket |
| Un tableau avec `\|` entre les colonnes et une ligne `\|---\|---\|` sous l'en-tête | Un tableau |

**Les images** sont affichées uniquement à partir des pièces jointes du ticket : attachez d'abord l'image, puis
choisissez le bouton image dans la barre d'outils et sélectionnez-la, ou tapez `![description](attachment:file
name)`. Écrivez un nom de fichier avec des espaces comme `<attachment:my screen.png>`. Une image provenant d'un autre
site web est affichée comme un lien, afin que la lecture d'un ticket ne révèle jamais à un autre serveur qui
vous êtes. `[the log](attachment:server.log)` pointe vers une pièce jointe qui n'est pas une image.

L'HTML dans le texte est affiché comme du texte, et non comme HTML. Les notifications par e-mail montrent le même formatage ;
les images y apparaissent comme des liens.

## Pièces jointes {#attachments}

Joindre des fichiers, tels que des captures d'écran, des journaux ou des documents, dans la section *Pièces jointes* d'un ticket :

- Choisissez **Joindre des fichiers** et sélectionnez un ou plusieurs fichiers, ou
- glissez des fichiers depuis votre ordinateur et déposez-les sur la section *Pièces jointes*.

Les images (PNG, JPEG, GIF et WebP) sont affichées sous forme de miniatures ; cliquez sur l'une d'elles pour l'afficher en plus grande taille. Les autres
fichiers sont listés avec leur taille, celui qui les a ajoutés et la date ; cliquez sur le nom pour les télécharger.
Pour des raisons de sécurité, des fichiers tels que les pages HTML ou les dessins SVG sont toujours téléchargés, jamais ouverts dans
BuggyWuggy lui-même.

Il existe une taille maximale par fichier (50 Mo sauf si votre administrateur l'a modifiée) ; la section
affiche la limite tant qu'elle est vide.

Pour supprimer une pièce jointe, choisissez l'icône de corbeille à côté, ou dans la prévisualisation d'une image.
L'ajout et la suppression de pièces jointes sont enregistrés dans l'historique du ticket. Les pièces jointes ne peuvent pas être
ajoutées à des tickets de projets archivés.

## Liens entre les tickets {#linking-issues}

Les liens montrent comment les tickets sont liés les uns aux autres, même entre des projets différents. Les relations disponibles sont les suivantes :

| Relation | Vue depuis l'autre ticket |
|---|---|
| blocks | est bloqué par |
| relates to | est lié à |
| duplicates | est dupliqué par |
| clones | est cloné par |

Pour ajouter un lien, choisissez **Link issue** dans la section *Linked issues* :

1. Choisissez la relation, telle qu'elle est vue depuis ce ticket. Par exemple : *ce ticket* **blocks** …
2. Dans le champ **Issue**, tapez la clé du ticket ou quelques mots de son résumé, puis sélectionnez-le parmi les suggestions.
3. Cliquez sur **Link**.

Le lien apparaît sur les deux tickets, formulé depuis chaque côté (*blocks BUG-2* sur l'un, *est bloqué par BUG-1* sur l'autre), et est enregistré dans l'historique des deux tickets. Pour supprimer un lien, utilisez le **✕** à côté.

Vous ne voyez que les liens vers les tickets auxquels vous avez accès.

## Suivi des tickets {#watching-issues}

Choisissez **Suivre** sur un ticket pour le suivre, et **Ne plus suivre** pour arrêter. Le nombre à côté
du bouton indique combien de personnes suivent le ticket. Si vous pouvez gérer les personnes qui suivent, le passage de la souris sur
le bouton affiche leurs noms.

Vous suivez automatiquement les tickets que vous créez, les tickets dont vous êtes l'auteur, et les tickets sur lesquels vous
ajoutez des commentaires.

Les personnes qui suivent reçoivent des [notifications par e-mail](#e-mail-notifications) concernant les changements.

## Issues restreints {#restricted-issues}

La plupart des tickets peuvent être vus par tout le monde qui peut voir le projet. Un **ticket restreint**, par exemple un problème de sécurité ou une question concernant une seule personne, ne peut être vu que par :

- son **assigné** et les membres de son **groupe assigné** (voir
  [Assigner à un groupe](#assigning-to-a-group));
- ses **affichages** : personnes et groupes choisis pour ce ticket ;
- les personnes ayant l'autorisation de projet *Voir les tickets restreints* (par défaut les *Administrateurs* du projet).

Pour tout le monde d'autre, le ticket n'existe pas : il n'apparaît pas dans les recherches, filtres, comptages, le conseil, *Mes tickets* ou les liens et sous-tâches d'autres tickets, et un lien direct répond *Non trouvé*. Ses commentaires, pièces jointes et historique sont cachés de la même manière. Les e-mails concernant ce ticket ne sont envoyés qu'aux personnes qui peuvent le voir, et les boucliers web envoient uniquement sa clé et son état.

La colonne de droite de la page du ticket affiche **Visibilité** : *Tout le monde dans le projet* ou **Restreint** avec les affichages. **Changement** ouvre une boîte de dialogue avec un interrupteur **Restreint** et les affichages, où vous pouvez ajouter des personnes et des groupes ou les supprimer. Seuls les détenteurs de *Voir les tickets restreints* peuvent modifier cela ; pour les autres, le bouton est gris et affiche un **?**. Chaque modification apparaît dans l'historique du ticket.

Points à savoir :

- **L'auteur du ticket n'est pas un affichage par défaut.** Ajoutez-le lorsqu'il devrait continuer à suivre le ticket.
- Un ticket restreint dans une liste affiche un **verrou** avant son résumé.
- Lorsque le **parent** d'un ticket est restreint et que vous ne pouvez pas le voir, le ticket affiche
  *un ticket restreint* à sa place. Une épopée ou un ticket indique combien de sous-tâches restreintes
  elle omet.
- Le temps passé sur un ticket restreint compte toujours dans le budget du projet et dans *y compris
  les sous-tâches* de son parent, sans indiquer aux directeurs budgétaires quel ticket il est.
- Lorsqu'un ticket restreint se déplace vers un autre projet, le ticket fermé avec l'ancienne clé qui reste
  en arrière-plan est restreint pour les mêmes personnes.

## Tests {#tests}

Un **cas d'essai** est un test réutilisable : un nom, une **désignation des marchandises** et une liste d'**étapes**. Chaque étape a une **action** (ce qu'il faut faire) et, en option, un **résultat attendu**. Une **exécution de test** est un ticket de type **Test** qui exécute un cas d'essai : il obtient sa propre copie des étapes, et chaque étape obtient un résultat.

### Écrire des cas d'essai {#writing-test-cases}

Ouvrez un projet et sélectionnez l'onglet **Essais**. Il liste les cas d'essai avec leur nombre d'étapes
et d'exécutions, ainsi que le résultat et la date de la dernière exécution complète. Cliquez sur un nom pour lire ses étapes.

Les personnes ayant l'autorisation de projet *Créateur de test* (par défaut les *Administrateurs* du projet)
utilisent **Nouveau cas d'essai**, et le menu **⋯** d'un cas d'essai pour **Modifier**, **Copier**, **Archiver** et
**Supprimer**. Pour les autres, ces options sont grisées avec un **?**. **Copier** demande le **projet** de la
copie : ce projet ou un autre dans lequel vous êtes créateur de test. Dans un autre projet, la copie
garde son nom ; dans le même projet, elle commence par *Copie de …*. Dans l'éditeur :

- le nom doit être unique dans le projet ; la description, les actions et les résultats attendus sont
  du Markdown ;
- **Ajouter une étape** ajoute une étape à la fin ; les flèches déplacent une étape vers le haut ou vers le bas ;
- *Résoudre l'exécution automatiquement lorsqu'elle passe* : voir ci-dessous.

Modifier un cas d'essai ne modifie jamais les exécutions qui existent déjà : une exécution terminée affiche toujours ce qui a été réellement testé. Un cas d'essai qui a des exécutions ne peut pas être supprimé ; **archivez-le** à la place. Un cas d'essai archivé ne peut plus être choisi pour une nouvelle exécution (activez *Afficher les cas d'essai archivés* pour le voir et le restaurer).

### Exécuter un test {#running-a-test}

Tout le monde qui peut créer des tickets dans le projet peut exécuter un test : **Créer un ticket**, taper **Test**, et choisir le **Cas de test**. Le résumé devient *Test : <name>*, que vous pouvez modifier. Lorsque le projet n’a pas encore de cas de test, le type *Test* est gris dans la liste.

La page du ticket affiche alors le panneau **Étapes d'essai** : le cas de test, une barre de progression (*5 / 7 exécuté, 1 échec*) et pour chaque étape l’action, le résultat attendu et les boutons **Décédé**, **Échec** et **Non exécuté**. Lorsqu’une étape échoue, un champ **Remarque** s’ouvre pour indiquer ce qui s’est passé. Chaque étape indique qui a défini son résultat et quand. Les étapes peuvent être effectuées dans n’importe quel ordre.

Les résultats peuvent être définis par l’**assigné** de l’exécution, son **auteur du ticket** et les personnes qui peuvent **éditer** le ticket. Pour les autres, les boutons sont gris avec un **?**.

Lorsqu’aucune étape n’est plus *non exécutée*, l’exécution est **terminée** : *Décédé* si toutes les étapes ont réussi, sinon *Échec*. Réinitialiser une étape à *non exécutée* la rend à nouveau incomplète. Terminer une exécution ne change pas son état : résolvez-la comme tout autre ticket. À l’exception du cas où le cas de test a **Résoudre l’exécution automatiquement lorsqu’elle réussit** : une exécution réussie est alors résolue comme *Terminée*, à condition que la personne qui a défini le dernier résultat puisse changer l’état du ticket. Une exécution qui échoue n’est jamais résolue automatiquement.

Chaque résultat et la complétion apparaissent dans l’historique du ticket, et les personnes qui suivent reçoivent ces informations dans un seul courriel *ticket mis à jour*. Le type d’une exécution ne peut pas être changé, et aucun autre ticket ne peut devenir une exécution. Déplacé vers un autre projet, une exécution garde ses étapes et résultats.

### Trouver les exécutions {#finding-runs}

Les listes de tickets et le conseil affichent l'avancement d'une exécution sous la forme **5/7** : en rouge lorsqu'une étape a échoué, avec une coche ou une croix lorsqu'elle est terminée. Dans la recherche, **Plus** propose les filtres **Cas de test** (choisir d'abord un projet) et **Résultat de l'essai** (*Non terminé*, *Réussi*, *Échoué*). Le nombre d'exécutions sur l'onglet Tests est un lien vers les exécutions de ce cas de test.

## Processus {#processes}

Un **processus** est un travail que plusieurs personnes effectuent dans un ordre fixe, tel que l'intégration d'un nouveau collègue : l'IT crée le compte, puis la finance commande un ordinateur pendant que le RH effectue une vérification de fond, et lorsque les deux sont terminés, le manager a une réunion de bienvenue. Une **définition de processus** décrit les étapes une seule fois ; chaque fois que vous **démarrer** un processus, BuggyWuggy crée un ticket de type **Processus** avec une **sous-tâche par étape**. Une étape devient le travail de quelqu'un uniquement lorsque les étapes qu'elle **attend** sont terminées.

### Décrire un processus {#describing-a-process}

Ouvrez un projet et choisissez l'onglet **Processus**. Il liste les définitions avec leur nombre d'étapes, les processus en cours et toutes les exécutions. Cliquez sur un nom pour voir son débit.

Les personnes disposant de l'autorisation de projet *Créateur de processus* (par défaut les *Administrateurs* du projet) utilisent **Nouveau processus**, et le menu **⋯** pour **Modifier**, **Copier**, **Archiver** et **Supprimer**. Pour les autres, ces options sont grisées avec un **?**. Dans l'éditeur, par étape :

- **Résumé** et **Désignation des marchandises** (Markdown) : ils deviennent la sous-tâche de l'étape ;
- **Qui le fait :** *un utilisateur*, *un groupe* (l'étape attend dans la file d'attente du groupe [queue](#assigning-to-a-group)), *un rôle de projet*, *celui qui démarre le processus*, ou *choisi au début* (la personne qui démarre le processus choisit un utilisateur ou un groupe). Un **rôle de projet** (tel que *Testeurs*) fait fonctionner une définition dans chaque projet : lorsque le processus démarre, l'étape va vers le membre du rôle dans ce projet. Un membre est un utilisateur, ou un groupe entier (sa file d'attente) ; seuls les membres qui peuvent être assignés des tickets comptent. Lorsque personne ne compte, la boîte de dialogue de démarrage indique si le rôle est vide dans le projet, ou a des membres qui ne peuvent pas être assignés de tickets (dans ce cas, accordez au rôle *Utilisateur assignable* dans son régime d'autorisation, ou choisissez quelqu'un vous-même) ;
- **Attendre :** les étapes qui doivent être faites en premier. Une nouvelle étape attend la précédente, donc une liste simple reste simple ; choisissez plusieurs étapes pour regrouper des étapes parallèles, ou aucune pour une étape qui démarre immédiatement ;
- **Durée** (facultatif), en jours ou en heures de temps calendaire : la date limite de l'étape, calculée à partir du moment où elle devient le tour de quelqu'un ;
- **Cas de test** (facultatif) : l'étape est une [exécution de test](#tests) de ce cas de test ;
- **Caché :** uniquement la personne qui a démarré le processus, celui qui fait l'étape et les personnes disposant de *Voir les tickets restreints* peuvent le voir (voir [Tickets restreints](#restricted-issues)).

Le **Débit** à côté des étapes montre le résultat sous forme d'arbre : chaque étape indentée selon le nombre d'étapes qui la précèdent, avec une flèche pour les étapes qu'elle attend. BuggyWuggy refuse une définition sans une étape qui démarre immédiatement, et une **boucle** (une étape qui attend elle-même, également via d'autres étapes). *Résoudre automatiquement le processus lorsqu'il est terminé* résout le ticket du processus comme *Terminé* lorsque la dernière étape est terminée.

Modifier une définition ne modifie jamais les processus déjà en cours. Une définition qui a été démarrée ne peut pas être supprimée ; **archivez-la** plutôt.

### Démarrer un processus {#starting-a-process}

**Créer un ticket**, choisissez le type **Processus**, et sélectionnez le **Processus**. Lorsque les étapes sont *choisies au début*, la fenêtre de dialogue demande qui exécute chacune d'entre elles. Pour une étape attribuée à un **rôle du projet**, la fenêtre de dialogue affiche le seul membre du rôle, ou vous permet de choisir l'un de ses membres lorsqu'il y en a plusieurs ; si personne dans le projet n'a ce rôle, vous pouvez choisir n'importe qui, avec une note à remplir le rôle dans *Paramètres du projet → Personnes et rôles*. Lorsque le projet n'a aucun processus, le type *Processus* est grisé. Vous êtes le **démarrage** du processus.

Qui exécute une étape est déterminé au début : quelqu'un qui rejoint un rôle plus tard ne prend pas la relève d'une étape en cours. Le flux affiche le rôle, comme dans *Testeurs : Piet Jansen*, jusqu'à ce que l'étape soit réattribuée.

Les étapes qui n'attendent rien commencent immédiatement ; les autres sont **en attente**. Une étape en attente n'a personne assigné pour le moment (le panneau affiche qui est *planifié*), est omise des listes de tickets, *Mes tickets*, des files d'attente des groupes et du tableau, et ne peut pas être déplacée dans le workflow : ses boutons sont grisés avec un **?** qui indique les étapes dont elle attend. Vous pouvez y ajouter des commentaires. Dans la recherche, **Plus → État de l'étape du processus** permet de trouver les étapes par état, y compris celles en attente.

Lorsqu'il est temps pour une étape, son utilisateur ou groupe est assigné *par le processus* et ils reçoivent le courriel *C'est votre tour*. La page de l'étape indique *Partie du processus … — consulter le flux*.

### Terminé, rejeté, escaladé {#done-rejected-escalated}

Une étape est **terminée** lorsque son ticket est résolu avec une **résolution qui compte comme terminée** (par défaut *Done* et *Fixed* ; les administrateurs modifient cela dans **Administration → Résolutions**). Les étapes qui attendent ensuite commencent. Toute autre résolution, telle que *Won't Fix*, **rejette** l'étape. Une étape avec un cas d'essai est terminée lorsque le test passe ; sa sous-tâche est alors résolue comme *Done*.

Une étape rejetée, un test échoué ou une date d'échéance dépassée **escalade** le processus à son initiateur : le processus et l'étape affichent un bandeau rouge, l'étape est rouge dans le flux, et l'initiateur reçoit le courriel *Processus escaladé*. Une étape en retard reste avec son assigné, qui peut continuer.

Le panneau **Processus** sur le ticket de processus affiche le flux avec l'état de chaque étape, qui la fait, sa date d'échéance et son escalade. Les étapes cachées que vous ne pouvez pas voir apparaissent comme *Étape 3 : pas de droits d'accès*.

### Modifier un processus en cours {#changing-a-running-process}

Seul l'**initiateur** peut modifier un processus en cours, via le menu **⋯** d'une étape ou les boutons
situés en dessous du flux (pour les autres, ils sont grisés avec un **?**) :

- **Réouvrir** une étape escaladée : le ticket d'une étape rejetée est réouvert ;
- **Réattribuer** une étape à un autre utilisateur ou groupe, également pendant qu'elle attend ;
- **Ignorer** une étape, en indiquant une raison : les étapes qui attendent celle-ci continuent comme si elle avait été accomplie, et son
  ticket est fermé ;
- **Modifier la date limite**, ou la supprimer ; une date limite ultérieure met fin à une escalade en retard ;
- **Ajouter une étape**, en attente des étapes du processus, pour un utilisateur, un groupe, un rôle de projet (résolu
  immédiatement, comme au début) ou l'initiateur ;
- **Arrêter le processus** : les étapes ouvertes et le ticket du processus sont fermés avec *Won't Fix*.

Lorsque l'initiateur est désactivé, les administrateurs du projet prennent le relais pour ces actions et les
emails d'escalade. Lorsque toutes les étapes sont accomplies ou ignorées, le processus est **terminé** et l'initiateur reçoit l'email *Processus terminé*. Les étapes et le processus ne peuvent pas être transférés vers un autre
projet, changer leur type, ou quitter le processus.

### Exportation et importation {#export-and-import}

Une définition de processus peut être écrite dans un fichier et lue à nouveau, afin de la modifier dans un éditeur de texte, de la conserver dans un contrôle de version, ou de l'utiliser dans un autre projet ou installation. Le fichier est au format YAML et ne contient aucun identifiant de registre : les étapes se réfèrent les unes aux autres par leur **clé**, les personnes et les groupes par leur nom d'utilisateur et leur nom de groupe, les cas d'essai par leur nom.

Chaque étape a une **clé**, affichée à côté de son résumé dans l'éditeur : lettres minuscules, chiffres et `-`, au maximum 50 caractères, uniques dans la définition. Laissez-la vide et BuggyWuggy en crée une à partir du résumé (*Préparer l'ordinateur* devient `prepare-the-laptop` ; une deuxième `prepare-the-laptop-2`). La clé reste la même même si le résumé change, donc l'import sait qu'une étape a été modifiée plutôt que remplacée.

Dans le menu **⋯** d'une définition :

- **Exportation en tant que YAML** télécharge `<name>.process.yaml` (les personnes avec *Créateur de processus* dans le projet, également dans un projet archivé) ;
- **Importer sur ça...** remplace les étapes, la description et la résolution automatique de cette définition par un fichier ; son nom reste le même ;
- **Enregistrer comme modèle** ajoute la définition à la [bibliothèque](#process-templates) (uniquement les administrateurs).

**Importer...** à côté de **Nouveau processus** crée une nouvelle définition à partir d'un fichier. Dans la boîte de dialogue d'importation, choisissez un fichier ou collez le YAML et cliquez sur **Vérifier**. Rien ne change encore : la boîte de dialogue liste chaque problème avec sa ligne dans le fichier, ou ce que l'importation ferait : étapes ajoutées, supprimées et modifiées (avec les champs modifiés) et combien de processus en cours d'exécution il y a ; ceux-ci conservent leurs propres étapes. **Importer** (ou **Remplacer**) n'est disponible qu'après une vérification réussie.

Un fichier d'une autre installation nomme souvent des personnes, des groupes, des rôles ou des cas d'essai qui n'existent pas ici, et alors l'importation est refusée. Cochez **Demander les utilisateurs, groupes et rôles manquants au début** pour
transformer ces étapes en *choisissez au début* à la place ; un cas d'essai manquant est alors omis dans son étape. La vérification liste les étapes concernées.

Le fichier :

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

| Champ | |
|---|---|
| `format`, `version` | Toujours `buggywuggy-process` et `1`. |
| `name`, `description`, `autoResolve` | Comme dans l'éditeur. `name` est uniquement utilisé pour une nouvelle définition et ne doit pas être utilisé encore dans le projet. |
| `steps` | 1 à 100 étapes, dans l'ordre de l'éditeur. |
| `key` | Optionnel ; créé à partir du résumé s'il est omis. |
| `summary`, `description` | Obligatoires et optionnels, Markdown. |
| `assignee` | `{ user: <username> }`, `{ group: <group name> }`, `{ role: <role name> }`, `initiator` ou `chosen-at-start`. |
| `after` | Les clés des étapes pour lesquelles il attend ; `[]` ou omis : il commence immédiatement. |
| `duration` | Optionnel : `<n>h` ou `<n>d` ; une journée est 24 heures de temps calendaire. |
| `test` | Optionnel : le nom d'un cas d'essai du projet. |
| `hidden` | `true` pour une étape cachée ; par défaut `false`. |

Un champ inconnu (une erreur de frappe telle que `afer`) est un problème, pas ignoré. Pour la sécurité, BuggyWuggy refuse les fichiers plus grands que 1 Mo, plus d'un document, les ancrages et alias YAML, et les balises telles que
`!!java…`.

### Modèles de processus {#process-templates}

**De modèle...** à côté de **Nouveau processus** ouvre la **bibliothèque** : des exemples qui viennent avec
BuggyWuggy (*Nouvel employé*, *Départ d'un employé*, *Publication*, *Demande de changement*, *Demande d'achat*)
dans la langue de votre profil, ainsi que les modèles que vos administrateurs ont ajoutés. En choisissant un, une boîte de dialogue d'import s'ouvre avec le modèle, afin que vous puissiez l'examiner et le modifier avant l'import. Les exemples donnent des étapes à *qui que ce soit qui démarre le processus*, à un rôle de projet (*Publication* et *Demande de changement* : *Développeurs*, *Testeurs*, *Propriétaires de processus* ; *Demande d'achat* : *Directeurs budgétaires*) ou les laisser *choisis au début*, afin qu'ils fonctionnent dans chaque projet dès le départ : un rôle que personne n'a encore est demandé au début. *Nouvel employé* et *Départ d'un employé* demandent au début, car ce travail ne correspond à aucun rôle standard. Les rôles sont trouvés par nom : lorsque votre installation a renommé un, la vérification le signale. Après l'import, la définition existe par elle-même : modifier le modèle plus tard ne le modifie pas. 

Les administrateurs gèrent la bibliothèque dans **Administration → Modèles de processus** ; voir le
[Guide d'installation](installation.md#process-templates).

## Recherche de tickets {#searching-for-issues}

Ouvrez **Tickets** dans la barre supérieure. La page affiche une liste de tickets et, au-dessus, les conditions de recherche. Chaque ticket affiche son *urgence* de TaskWarrior (voir [TaskWarrior urgency](taskwarrior.md)). Chaque modification est appliquée immédiatement.

| Condition | |
|---|---|
| **Texte** | Mots à rechercher dans le résumé, la désignation des marchandises et les commentaires. Chaque mot doit apparaître ; les mots correspondent également au début d'un mot plus long (`migr` trouve *migration*). Une clé de ticket telle que `BUG-12` trouve ce ticket. |
| **Projet, Type, État, Priorité** | Choisissez une ou plusieurs valeurs. Le filtre d'état inclut les états personnalisés des projets sélectionnés, ou de tous les projets auxquels vous pouvez accéder si aucun n'est sélectionné. Un état personnalisé est étiqueté avec la clé du projet. |
| **Assigné à** | **Utilisateur actuel** (celui qui utilise la recherche), **Non assigné**, ou des personnes nommées. |
| **Résolution** | **Non résolu** (travail toujours ouvert), **Résolu**, ou tout. |
| **Étiquettes** | Une ou plusieurs étiquettes ; les tickets avec l'une d'entre elles correspondent. |
| **Plus** | **Auteur du ticket**, **Groupe assigné** (**Dans mes groupes**, **Pas de groupe** ou l'un de vos groupes), et plages de dates pour **Créé** et **Mise à jour**. |

Dans une seule condition, les valeurs sont des alternatives (état *Ouvert* **ou** *Reouvert*). Les différentes conditions doivent toutes correspondre (état … **et** assigné à …).

**Trier par** choisit l'ordre : pertinence (lors de la recherche de texte), mise à jour, création, clé, priorité, état, date d'échéance ou urgence. Le bouton à côté bascule entre croissant et décroissant.
**Conditions claires** supprime toutes les conditions.

Les conditions de recherche font partie de l'adresse de la page, donc vous pouvez ajouter un marqueur de recherche ou envoyer son lien à un collègue. Ils verront la même recherche, limitée aux projets auxquels ils ont accès.

Vous ne trouvez des tickets que dans les projets auxquels vous pouvez accéder, et parmi les [tickets restreints](#restricted-issues), uniquement ceux auxquels vous pouvez accéder.

## Le conseil {#the-board}

Chaque projet a un **conseil** kanban : ouvrez-le avec **Conseil** dans la liste des projets ou sur la page du projet. Le conseil affiche les tickets non résolus du projet, ainsi que les tickets résolus au cours des 14 derniers jours (l'administrateur peut modifier ce nombre), dans des **colonnes**. Chaque colonne affiche les tickets avec un ou plusieurs états, par exemple *À faire* (Ouvert, Réouvert), *En cours* et *Terminé* (Résolu, Fermé). Le chiffre à côté du nom d'une colonne indique le nombre de tickets qu'elle contient ; passez le curseur sur le nom pour voir ses états.

Une carte affiche le type de ticket, la clé, le résumé, la priorité, l'assigné, l'**épopée** et
[la priorité de TaskWarrior](taskwarrior.md). Cliquez sur une carte pour ouvrir le ticket.

Les **nageurs** divisent le conseil en voies horizontales : **Aucune**, ou une voie par **Assigné à**,
**Épopée** ou **Priorité**. L'administrateur définit celle avec laquelle le conseil commence ; le choix que vous faites au-dessus du conseil est mémorisé dans votre navigateur, par projet. Les sous-tâches se trouvent dans la voie de l'épopée de leur ticket parent, et une épopée se trouve dans sa propre voie. Avec les voies **Assigné à**, chaque groupe de files d'attente avec des tickets en attente a sa propre voie (*Support de file d'attente*) ; un ticket pris est dans la voie du membre qui l'a pris.

**Faites glisser une carte** pour la modifier :

- **Vers une autre colonne** : le ticket passe par la transition de workflow vers un état de cette colonne, comme avec les boutons de transition sur la page du ticket. Lorsque plusieurs transitions mènent vers la colonne, ou que la colonne signifie *terminé*, BuggyWuggy demande quelle transition et quelle résolution utiliser. Lorsqu'aucune transition ne mène à partir de l'état du ticket, la carte revient.
- **Vers une autre voie** : le champ de la voie change : l'assigné (vers *Non assigné* le supprime et le groupe assigné ; vers une file d'attente de groupe place le ticket dans cette file d'attente, sans assigné), l'épopée (vers *Aucune épopée* la supprime), ou la priorité. Seuls les tickets standards peuvent se déplacer vers une autre épopée ; une sous-tâche suit son ticket parent.
- **Vers le haut ou le bas** : l'ordre des tickets sur le conseil. L'ordre est le même dans chaque voie et colonne : un ticket que vous déplacez en haut de *À faire* reste au-dessus des autres lorsqu'il se déplace.

Un seul glissement peut effectuer les trois actions à la fois. Chaque modification apparaît dans l'**Historique** du ticket, comme la même modification effectuée sur la page du ticket ; un nouveau lieu dans l'ordre apparaît comme *Classement : classé plus haut* ou *Classé plus bas*. Personne n'est informé par e-mail d'un nouvel ordre.

Vous pouvez également déplacer une carte avec le clavier : utilisez Tab pour la sélectionner, appuyez sur Espace, déplacez-la avec les touches de direction et appuyez à nouveau sur Espace (Echap annule).

Vous avez besoin des mêmes autorisations que pour la même modification sur la page du ticket : *transition* pour une autre colonne, *assigner* pour un autre assigné, et *éditer* pour une autre épopée, priorité ou place. Sans l'une de ces autorisations, le conseil est en lecture seule. Les tickets avec un état qui n'est dans aucune colonne ne sont pas affichés ; le conseil indique alors quels sont ces états.

Les administrateurs de projet définissent les colonnes du conseil sous
[Paramètres du projet → Conseil](#project-settings).

### Statuts personnalisés {#custom-statuses}

Sous **Paramètres du projet → Conseil**, choisissez **Ajouter un statut** pour définir une étape telle que *En revue* ou *Prêt pour les tests*. Choisissez-le dans le champ **Statuts** d'une colonne et enregistrez. Vous pouvez le placer dans sa propre colonne ou le partager avec d'autres statuts dans une colonne.

Le premier statut personnalisé donne au projet sa propre copie du schéma de workflow partagé. Les statuts personnalisés sont incomplets et appartiennent uniquement à ce projet. Ils apparaissent dans les paramètres du tableau, les transitions des tickets et le [filtre de recherche des tickets](#searching-for-issues). À partir d'un statut *Terminé*, rouvrez le ticket avant de le déplacer vers un statut personnalisé.

La suppression d'une colonne laisse ses statuts dans le workflow. Si vous supprimez un statut personnalisé que des tickets utilisent encore, choisissez un statut incomplet restant mappé à une colonne ; ces tickets sont réaffectés et le changement est enregistré dans leur historique. Pour restaurer le tableau par défaut, supprimez d'abord les statuts personnalisés et enregistrez. Le projet conserve son propre schéma de workflow.

Lorsqu'un ticket dans un statut personnalisé [se déplace vers un autre projet](#moving-an-issue-to-another-project), il prend le statut de départ du workflow de destination.

## Filtres enregistrés {#saved-filters}

Un **filtre** est une recherche enregistrée.

- **Enregistrer une recherche** : définissez les conditions, choisissez **Enregistrer le filtre**, entrez un nom, choisissez
  qui peut l'utiliser, puis choisissez **Enregistrer** :
  - **Seulement moi**
  - **Tous les utilisateurs connectés**
  - **Membres d'un projet** : tout le monde qui peut voir le projet choisi.
- **Utiliser un filtre** : ouvrez le menu **Filtres**. Il liste *Mes filtres* et les filtres partagés avec vous.
- **Modifier un filtre** : ouvrez-le et modifiez les conditions. Le titre affiche *Modifié*.
  - **Enregistrer les modifications** stocke les nouvelles conditions dans votre filtre.
  - **Eliminer les modifications** restaure les conditions enregistrées.
  - **Enregistrer comme...** stocke les conditions comme un nouveau filtre. Cela fonctionne également pour les filtres partagés par quelqu'un d'autre.
- **Renommer, partager ou supprimer** votre propre filtre avec le menu **⋯** à côté de son titre.

Un filtre avec **Assigné à : utilisateur actuel** affiche à chaque personne ses propres tickets. Un filtre partagé tel que *Mes tickets ouverts* fonctionne donc pour tout le monde.

## Exportation et impression {#exporting-and-printing}

BuggyWuggy génère des rapports au format **PDF** ou **ODT**. Un PDF est destiné à l'impression et à l'envoi ; un ODT s'ouvre dans LibreOffice, Word et autres logiciels de traitement de texte, donc vous pouvez le modifier avant l'impression.

| Rapport | Où | Ce qu'il contient |
|---|---|---|
| **Script de test** | Onglet *Tests* d'un projet → **⋯** à côté d'un cas d'essai → **Print test script** | Les étapes avec des cases vides à cocher *Passed* ou *Failed*, de la place pour les notes, et des champs pour le testeur, la date, l'environnement et la signature. À remplir sur papier. |
| **Rapport de test** | Une exécution de test → **Export** | Les étapes de l'exécution avec leurs résultats, les notes, et qui les a définis quand. |
| **Vue d'ensemble des tests** | Un projet → **Reports** → **Test overview** | Toutes les exécutions de tests, éventuellement d'une version de correction ou d'un processus : totaux, le dernier résultat par cas d'essai, et chaque exécution. |
| **Liste de tickets** | **Issues** → **Export** | Les tickets du résultat de la recherche actuelle, avec les colonnes que vous avez choisies. |
| **Ticket** | Un ticket → **Export** | Ses champs, sa désignation des marchandises, ses sous-tâches, ses liens et ses commentaires, et si vous le souhaitez, son historique. |
| **Rapport de temps** | Un projet → **Reports** → **Time report** | Les heures enregistrées pendant une période, par personne, par ticket et par jour ou par semaine. |
| **Notes de version** | Un projet → **Reports** → **Release notes** | Les tickets d'une version de correction, groupés par type. |

Chaque exportation ouvre une boîte de dialogue avec les options du rapport et :

- **Format** : PDF ou ODT.
- **PDF/A pour l'archivage** : un PDF qui restera le même dans de nombreuses années ; uniquement pour
  PDF.

Un rapport ne contient que ce que vous pouvez voir dans BuggyWuggy :

- Les tickets restreints que vous ne pouvez pas voir sont exclus de tous les rapports.
- **Les coûts** dans le rapport de temps ne sont visibles que par les directeurs budgétaires du projet ; pour tout le monde d'autre
  l'option est désactivée. Les heures sont visibles par tous.
- **Les notes de version** excluent par défaut les tickets restreints (*Seuls les tickets visibles par tout le monde*), donc
  vous pouvez les partager avec les clients.

Chaque page a le logo et le nom de l'organisation en haut, et en bas qui a généré le
rapport quand, le numéro de page, et qu'il a été généré avec BuggyWuggy.

Les images dans les désignations des marchandises et les commentaires sont incluses lorsqu'elles sont des pièces jointes du ticket.
Les listes de tickets et les rapports de temps très volumineux sont refusés ; restreignez la recherche ou la période. L'
administrateur définit le nom de l'organisation, le logo et la taille du papier ; voir *Reports* dans le
[Guide d'installation](installation.md#reports).

## Votre profil {#your-profile}

Choisissez **Profil** dans le menu sous votre nom pour modifier :

- votre **nom complet** et **adresse e-mail** ;
- votre **langue** : la langue de l'interface web et des e-mails que vous recevez. Laissez-la
  vide pour suivre la langue de votre navigateur (les e-mails utilisent alors la langue par défaut de l'
  installation). L'interface change dès que vous enregistrez ;
- votre **fuseau horaire** (enregistré pour une utilisation ultérieure ; l'interface web affiche les heures dans le fuseau horaire
  de votre navigateur) ;
- vos **notifications par e-mail** : voir ci-dessous ;
- votre **mot de passe** : saisissez l'actuel et le nouveau (au moins 12 caractères) deux fois.
  Vous restez connecté dans ce navigateur ; vos autres sessions sont déconnectées.

Votre nom d'utilisateur ne peut pas être modifié.

### Jetons API {#api-tokens}

Les scripts et autres programmes peuvent utiliser BuggyWuggy via son API avec un **jeton API personnel**.
Sur votre profil, sous **Jetons API**, choisissez **Nouveau jeton API** et lui donnez :

- un **nom** qui indique à quoi il sert, par exemple "Script de sauvegarde" ;
- **Lire seulement** : le jeton peut consulter des informations mais ne peut pas apporter de modifications (activé par défaut) ;
- éventuellement une **dernière date** ; sans date, le jeton fonctionne jusqu'à ce que vous le supprimiez.

Le jeton (il commence par `bw_`) est affiché **une seule fois** : copiez-le immédiatement. BuggyWuggy conserve uniquement une empreinte digitale de celui-ci, donc il ne peut plus l'afficher ; si vous le perdez, supprimez-le et en créez un nouveau. Le programme l'envoie avec chaque demande comme `Authorization: Bearer <token>`.

Un jeton fonctionne avec vos **droits** et n'a besoin ni de mot de passe ni d'authentification à deux facteurs, donc gardez-le aussi sécurisé qu'un mot de passe. **Supprimez** un jeton que vous n'utilisez plus ou qui pourrait avoir fuité : il cesse immédiatement de fonctionner. La liste indique quand chaque jeton a été utilisé pour la dernière fois. Le compte de démonstration partagé ne peut pas créer de jetons.

## Notifications par e-mail {#e-mail-notifications}

BuggyWuggy vous envoie un e-mail lorsqu’un changement survient sur un ticket que vous **suivez**, que vous avez **créé** ou qui vous est **assigné** : lorsqu’il est créé, modifié, assigné, déplacé vers un autre état, qu’il reçoit un commentaire ou une pièce jointe, ou qu’il est supprimé. Lorsqu’un ticket est assigné à quelqu’un d’autre, l’assigné précédent reçoit également un e-mail. Tant qu’un ticket attend dans la file d’attente d’un [groupe](#assigning-to-a-group), tous les membres du groupe reçoivent ses e-mails ; une fois que quelqu’un l’a pris, seuls les assignés reçoivent des e-mails. Les [processus](#processes) envoient leurs propres e-mails : *C’est votre tour* lorsqu’une étape devient la vôtre, et *Processus escaladé* et *Processus terminé* à l’initiateur. Ils sont envoyés immédiatement.

- **Un seul e-mail par série de changements.** Lorsqu’une personne apporte plusieurs changements à un ticket en peu de temps, par exemple l’édite puis y ajoute un commentaire, vous recevez un seul e-mail contenant tous ces changements, environ une minute après le dernier changement.
- **Pas concernant vos propres changements**, sauf si vous activez *M’envoyer des e-mails concernant mes propres changements* dans votre profil.
- **Seulement ce que vous pouvez voir.** Si vous perdez l’accès à un projet, vous ne recevez plus d’e-mails concernant ses tickets.
- **Désactiver les e-mails :** dans votre [profil](#your-profile), désactivez *M’envoyer des e-mails concernant les tickets*. Chaque e-mail contient un lien vers votre profil. Pour arrêter les e-mails concernant un seul ticket, choisissez **Arrêter le suivi** sur ce ticket.

Les e-mails sont dans la langue de votre profil. Les administrateurs peuvent modifier le texte des e-mails ; consultez le [Guide d’installation](installation.md#mail-templates).

## Paramètres du projet {#project-settings}

Les administrateurs de projet (par défaut le rôle *Administrateurs* du projet) voient un bouton **Paramètres du projet** sur la page du projet. Les paramètres ont six onglets ; l'onglet **Budget** est décrit sous [Budgets et taux de coût](#budgets-and-cost-rates).

**Détails** : nom, description, responsable du projet et **assigné par défaut** (à qui sont attribués les nouveaux tickets lorsque l'auteur du ticket choisit personne : personne, ou le responsable du projet). Les administrateurs de BuggyWuggy peuvent également modifier ici la **clé du projet** (les anciennes clés de tickets continuent de fonctionner), et **archiver**, **restaurer** ou **supprimer** le projet :

- Un projet archivé est caché de la liste des projets (les administrateurs peuvent l'afficher avec *Afficher les projets archivés*) et est en lecture seule : ses tickets peuvent être consultés, mais pas modifiés ou commentés.
- La suppression d'un projet supprime tous ses tickets, commentaires, pièces jointes et historique. Pour confirmer, vous devez taper la clé du projet.

**Composantes** : des parties du produit, telles que *Backend* ou *Documentation*. Une composante peut avoir un responsable et son propre assigné par défaut : le par défaut du projet, le responsable de la composante, le responsable du projet, ou personne. La suppression d'une composante la supprime de tous les tickets.

**Versions** : les versions du produit. Utilisez les flèches pour modifier leur ordre ; cet ordre est utilisé partout où les versions sont proposées. Avec le menu **⋯**, vous pouvez modifier une version, la marquer comme publiée, l'archiver ou la supprimer (ce qui la supprime de tous les tickets).

**Personnes et rôles** : qui a quel rôle dans ce projet. Ajoutez des groupes (par exemple `users`) ou des personnes individuelles à un rôle, tel que *Utilisateurs*, *Développeurs*, *Administrateurs* ou *Directeurs budgétaires*. Chaque carte indique ce que le rôle peut faire dans ce projet. Les rôles que personne n'a encore dans le projet sont repliés sous **Plus de rôles**. Les modifications prennent effet immédiatement.

Pour rendre quelqu'un directeur budgétaire sans lui donner le reste des paramètres : ouvrez **Plus de rôles**, et sur la carte *Directeurs budgétaires* choisissez-le sous *Ajouter un utilisateur…*. *Testeurs*, *Auditeurs* et *Propriétaires de processus* fonctionnent de la même manière pour les cas d'essai, les tickets restreints et les processus.

**Vérifier une personne**, en bas de l'onglet, répond à *pourquoi ne peut-elle pas… ?* : choisissez une personne, et voyez toutes les autorisations qu'elle a dans le projet et d'où elles proviennent (*rôle Développeurs, en tant que membre du groupe support*), ou quels rôles donneraient une autorisation qu'elle manque.

Les administrateurs de BuggyWuggy choisissent également ici le **régime d'autorisation** du projet ; voir [Régimes d'autorisation](#permission-schemes).

**Conseil** : les colonnes du [conseil](#the-board) du projet. Un projet commence avec le conseil par défaut de l'administrateur de BuggyWuggy. Donnez à chaque colonne un nom et les états qu'elle affiche, et utilisez les flèches pour modifier leur ordre ; un état ne peut être dans qu'une seule colonne, et les états qui ne sont dans aucune colonne sont listés en dessous des colonnes, car leurs tickets ne sont pas affichés. Choisissez également les nageurs avec lesquels le conseil commence et le nombre de jours pendant lesquels les tickets résolus restent sur le conseil (0 : ils quittent le conseil immédiatement). **Enregistrer** donne au projet ces colonnes comme les siennes : les modifications du conseil par défaut ne s'appliquent plus à celui-ci. **Utiliser le conseil par défaut** annule cela.

## Autorisations : pourquoi ne puis-je pas… ? {#permissions-why-cant-i}

Ce que vous pouvez faire dépend de votre rôle dans chaque projet. La plupart des boutons pour des actions que vous ne pouvez pas effectuer ne sont pas affichés ; certains, comme **Move**, sont affichés en gris avec un **?** qui explique pourquoi. Avec les paramètres par défaut :

| Vous souhaitez… | Qui peut |
|---|---|
| Voir un projet et ses tickets, créer des tickets, commenter, joindre des fichiers, supprimer vos propres pièces jointes | Tout le monde dans le rôle *Users* du projet (par défaut tous les utilisateurs) |
| Modifier, assigner, transiter et lier des tickets ; être assigné à des tickets ; gérer les personnes qui suivent | *Developers* et *Administrators* du projet |
| Prendre un ticket depuis la file d'attente d'un groupe | Les membres de ce groupe qui peuvent être assignés à des tickets dans le projet |
| Voir chaque ticket restreint ; restreindre des tickets et choisir leurs affichages | *Administrators* et *Auditors* du projet (autorisation *View restricted issues*) |
| Créer, modifier, archiver et supprimer des cas d'essai | *Administrators* et *Testers* du projet (autorisation *Test creator*) |
| Exécuter un test | Tout le monde qui peut créer des tickets dans le projet |
| Enregistrer les résultats d'un test | L'assigné de l'exécution et l'auteur du ticket, ainsi que ceux qui peuvent modifier des tickets |
| Créer, modifier, archiver et supprimer des définitions de processus | *Administrators* et *Process owners* du projet (autorisation *Process creator*) |
| Démarrer un processus | Tout le monde qui peut créer des tickets dans le projet |
| Revenir en arrière, réassigner, sauter ou ajouter des étapes, modifier les délais, arrêter un processus | Son initiateur (les administrateurs du projet lorsque l'initiateur est désactivé) |
| Supprimer des tickets ; déplacer des tickets vers un autre projet (où vous pouvez créer des tickets) ; modifier ou supprimer les commentaires et les pièces jointes d'autres personnes ; modifier les paramètres du projet | *Administrators* du projet |
| Voir et définir les budgets, les taux de coût et *Temps requis* ; corriger le temps de tout commentaire | *Administrators* et *Budget managers* du projet (autorisation *Budget manager*) |
| Créer des projets ; archiver, supprimer ou réattribuer des projets ; gérer les utilisateurs, les groupes, les rôles de projet et les régimes d'autorisation | Les administrateurs de BuggyWuggy |

Si vous souhaitez faire plus dans un projet, demandez à un administrateur de projet de vous ajouter au rôle qui vous donne ces droits ; le **?** à côté d'un bouton gris indique ces rôles. Un administrateur de projet peut voir exactement ce que vous pouvez faire avec **Check a person** sous *Project settings → People and roles*.

Un projet ou un ticket auquel vous n'avez pas accès ressemble exactement à un projet ou un ticket qui n'existe pas (*Not found*). Cela est intentionnel : cela ne révèle pas ce qui existe.

### Régimes d'autorisation {#permission-schemes}

Le tableau ci-dessus décrit les paramètres par défaut. Ce que vous pouvez faire dans un projet est décidé en trois étapes :

1. **Le projet utilise un régime d'autorisation.** Chaque projet en a exactement un ; les nouveaux projets utilisent le régime par défaut. Un administrateur de BuggyWuggy le choisit.
2. **Le régime donne chaque autorisation aux détenteurs**, généralement des rôles : *Directeur budgétaire* va au rôle *Directeurs budgétaires*. Le régime est le même pour chaque projet qui l'utilise.
3. **Le projet met des personnes dans des rôles.** Un administrateur de projet ajoute des personnes ou des groupes aux rôles de leur projet sous *Paramètres du projet → Personnes et rôles*.

Ainsi, un régime est lié aux projets, jamais à une personne ou un groupe directement : quelqu'un qui est directeur budgétaire dans un projet n'en est pas dans un autre, sauf s'il a ce rôle là-bas aussi. Un régime peut donner une autorisation directement à un groupe ou à un utilisateur, mais cela s'applique alors à **tous** les projets utilisant ce régime ; les rôles sont la méthode habituelle.

Les **autorisation mondiales** sont séparées : *Administrer BuggyWuggy*, *Créer des projets* et *Consulter les utilisateurs* vont aux groupes sous **Administration → Autorisations mondiales**, et s'appliquent à tout BuggyWuggy, pas par projet.

Les administrateurs de BuggyWuggy gèrent les régimes et les rôles :

- **Administration → Régimes d'autorisation** liste les régimes et les projets qui les utilisent.
  Ouvrez-en un pour voir un tableau de toutes les autorisations de projet contre les rôles ; cochez une case pour accorder une autorisation, décochez-la pour la retirer. Le changement s'applique immédiatement à chaque projet utilisant le régime. En plus des rôles, une autorisation peut aller au *responsable du projet*, à *toute personne connectée*, ou (avec **Afficher la colonne**) à un groupe ou un utilisateur unique.
- **Nouveau régime** commence vide ; **Copier** commence à partir d'un existant, pour les projets qui ont besoin d'autres règles. Choisissez le régime d'un projet sous ses *Paramètres du projet → Personnes et rôles*.
  **Faire par défaut** donne ce régime aux nouveaux projets. Un régime ne peut pas être supprimé s'il est le régime par défaut ou si des projets l'utilisent.
- Au moins un détenteur de *Gérer le projet* doit rester dans chaque régime ; BuggyWuggy refuse un changement qui bloquerait tout le monde. Les administrateurs de BuggyWuggy peuvent toujours modifier les paramètres de chaque projet.
- **Administration → Rôles du projet** liste les rôles, qui existent dans chaque projet : créer, renommer, décrire et supprimer. La suppression d'un rôle supprime ses membres dans chaque projet et ses autorisations dans chaque régime. *Administrateurs* ne peuvent pas être renommés ou supprimés, car de nouveaux projets le donnent à leur responsable. Un rôle qui reçoit des étapes à partir de définitions de processus ne peut pas être supprimé ; le message indique ces définitions.
- Chaque régime et rôle montre qui l'a modifié en dernier et quand.

## Envoyer des commentaires aux développeurs {#sending-feedback-to-the-developers}

**Aide → Envoyer des commentaires** envoie un compliment, un rapport de bug ou une demande de fonctionnalité directement aux
développeurs de BuggyWuggy (feedback@buggywuggy.org). C'est une manière de remercier les organisations qui
soutiennent BuggyWuggy par un don annuel : tant que votre installation possède un code de don valide,
chaque utilisateur peut envoyer des commentaires. Sans un tel code, le formulaire est affiché mais désactivé, avec la raison.
Les bugs et les souhaits peuvent toujours être signalés publiquement dans le dépôt de code source (voir
**Aide → À propos de BuggyWuggy**).

Choisissez le type de commentaire, écrivez un sujet et un message (avec
[Markdown](#formatting-text-with-markdown)), et choisissez **Envoyer des commentaires**. Le courriel contient
votre nom, votre nom d'utilisateur et votre adresse e-mail, afin que les développeurs puissent vous répondre directement, l'adresse et la version de ce BuggyWuggy, ainsi que le don de votre organisation.

Les développeurs ne peuvent pas promettre d'agir dans la journée, mais les commentaires des donateurs arrivent en tête
de leur liste de tâches. Lorsque ce BuggyWuggy ne peut pas encore envoyer d'e-mail, la page affiche le courriel, afin de l'envoyer avec votre propre programme de messagerie.

## Support and training {#support-and-training}

**Aide → Support et formation** demande à Coderial BV, la partie commerciale derrière BuggyWuggy, des
services payants (installation, mise à niveau, migration, configuration de BuggyWuggy) ou de la formation (pour les utilisateurs
ou les administrateurs, en ligne ou sur site). Il est ouvert à tout utilisateur, que votre
organisation fasse des dons ou non : les dons et les services payants sont séparés.

Choisissez *Demande de service* ou *Demande de formation*, écrivez un objet et un message (avec
[Markdown](#formatting-text-with-markdown)); l'organisation et le téléphone sont optionnels. Le courriel est envoyé
à sales@coderial.com avec votre nom, votre nom d'utilisateur et votre adresse e-mail, afin que Coderial puisse vous répondre
directement, ainsi que l'adresse et la version de ce BuggyWuggy. Lorsque ce BuggyWuggy ne peut pas encore envoyer
des e-mails, la page affiche le courriel, afin de l'envoyer avec votre propre programme de messagerie.

## Pas disponible pour le moment {#not-available-yet}

Ces fonctionnalités sont prévues mais pas disponibles dans la version actuelle :

- Tableaux Scrum avec des sprints et un backlog, tableaux de bord et rapports
- Un langage de requête textuelle comme le JQL de Jira
