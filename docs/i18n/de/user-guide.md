<!-- source: user-guide.md 5ffd7412706f16497213aa8cfad52d6eac2bca5e machine -->
# BuggyWuggy Benutzerhandbuch {#buggywuggy-user-guide}

BuggyWuggy ist ein Vorgangssystem: ein Ort, an dem ein Team Fehler, Aufgaben und andere Arbeiten aufzeichnet, bespricht und verfolgt. Wenn Sie bereits Jira verwendet haben, wird Ihnen vieles vertraut vorkommen.

> BuggyWuggy befindet sich in der frühen Entwicklung. Dieses Handbuch beschreibt, was heute funktioniert. Funktionen, die noch nicht vorhanden sind, sind am Ende der Liste.

## Inhaltsverzeichnis {#contents}

1. [Konzepte](#concepts)
2. [Anmeldung und Abmeldung](#logging-in-and-out)
3. [Erste Schritte](#finding-your-way-around)
4. [Projekte](#projects)
5. [Vorgang erstellen](#creating-an-issue)
6. [Vorgangsseite](#the-issue-page)
7. [Arbeiten an einem Vorgang](#working-on-an-issue)
8. [Unteraufgaben und Epics](#sub-tasks-and-epics)
9. [Anmerkungen](#comments)
10. [Zeiterfassung](#time-tracking)
11. [Textformatierung mit Markdown](#formatting-text-with-markdown)
12. [Anlagen](#attachments)
13. [Vorgänge verknüpfen](#linking-issues)
14. [Vorgänge beobachten](#watching-issues)
15. [Beschränkte Vorgänge](#restricted-issues)
16. [Tests](#tests)
17. [Prozesse](#processes)
18. [Vorgänge suchen](#searching-for-issues)
19. [Das Board](#the-board)
20. [Gespeicherte Filter](#saved-filters)
21. [Exportieren und Drucken](#exporting-and-printing)
22. [Ihr Profil](#your-profile)
23. [E-Mail-Benachrichtigungen](#e-mail-notifications)
24. [Projekteinstellungen](#project-settings)
25. [Berechtigungen: Warum kann ich… nicht?](#permissions-why-cant-i)
26. [Feedback an die Entwickler senden](#sending-feedback-to-the-developers)
27. [Noch nicht verfügbar](#not-available-yet)

## Konzepte {#concepts}

| Begriff | Bedeutung |
|---|---|
| **Projekt** | Eine Sammlung von Vorgängen, beispielsweise ein Produkt oder ein Team. Jedes Projekt hat einen kurzen **Schlüssel**, wie z. B. `BUG`. |
| **Vorgang** | Eine Einheit Arbeit: ein Fehler, eine Aufgabe, eine Geschichte… Jeder Vorgang hat einen **Schlüssel**, der aus dem Projekt-Schlüssel und einer Zahl besteht, beispielsweise `BUG-12`. |
| **Vorgangstyp** | Die Art des Vorgangs: **Epic**, **Story**, **Feature** (eine neue Funktion oder Verbesserung), **Aufgabe**, **Fehler** oder **Unteraufgabe**. |
| **Status** | Wo sich der Vorgang in seinem Leben befindet: **Offen**, **In Bearbeitung**, **Wieder geöffnet**, **Aufgelöst** oder **Geschlossen**. |
| **Lösung** | *Warum* ein Vorgang abgeschlossen ist: **Behoben**, **Wird nicht behoben**, **Doppelung**, **Kann nicht reproduziert werden** oder **Erledigt**. Ein Vorgang ohne Lösung ist *nicht gelöst*. |
| **Priorität** | Wie wichtig der Vorgang ist: **Höchste**, **Hoch**, **Mittel** (Standard), **Niedrig**, **Niedrigste**. |
| **Zugewiesen an** | Die Person, die an dem Vorgang arbeitet. |
| **Gemeldet von** | Die Person, die den Vorgang gemeldet hat (normalerweise die Person, die ihn erstellt hat). |
| **Beobachten** | Jemand, der einen Vorgang verfolgt. |
| **Projektrolle** | Eine Rolle wie *Entwickler* oder *Haushaltsverwalter*. Die Rollen sind in jedem Projekt gleich, aber wer eine Rolle hat, wird pro Projekt festgelegt. |
| **Genehmigungsregelung** | Gibt pro Genehmigung an, welche Rollen (oder Gruppen, Benutzer…) sie besitzen. Eine Regelung gehört zu einem **Projekt**, nicht zu einer Person: jedes Projekt verwendet eine Regelung, und mehrere Projekte können sie gemeinsam nutzen. |
| **Labels, Komponenten, Versionen** | Optionale Wege, um Vorgänge zu gruppieren. Labels sind freie Wörter; Komponenten (Teile des Produkts) und Versionen werden pro Projekt von den Administratoren definiert. |

## Anmeldung und Abmeldung {#logging-in-and-out}

Öffnen Sie BuggyWuggy in Ihrem Browser und melden Sie sich mit dem Benutzernamen und Passwort an, das Ihr Administrator Ihnen gegeben hat. Wenn Sie versuchen, eine Seite zu öffnen, während Sie nicht angemeldet sind, werden Sie direkt nach der Anmeldung zu dieser Seite weitergeleitet.

Um sich abzumelden, klicken Sie auf Ihren Namen in der rechten oberen Ecke und wählen Sie **Abmelden**. Eine Anmeldung bleibt für eine Anzahl von Stunden Inaktivität gültig (standardmäßig 8 Stunden); nach dieser Zeit werden Sie erneut zur Anmeldung aufgefordert.

Nach mehreren fehlgeschlagenen Anmeldeversuchen wird die Anmeldung für eine Weile blockiert. Warten Sie 15 Minuten oder bitten Sie Ihren Administrator, Ihr Passwort zurückzusetzen.

### Zwei-Faktor-Login {#two-factor-login}

Ihr Administrator kann BuggyWuggy so einrichten, dass er eine zweite Kennung verlangt: nach Ihrem Passwort eine 6-stellige
Code aus einer Authenticator-App auf Ihrem Telefon, wie z. B. Aegis, FreeOTP, Google Authenticator oder
Microsoft Authenticator.

Beim ersten Mal zeigt BuggyWuggy einen Assistenten:

1. **Scannen**: scannen Sie den QR-Code mit der App. Falls dies nicht möglich ist, geben Sie den Schlüssel darunter in die App ein.
2. **Überprüfung**: geben Sie den Code ein, den die App jetzt für BuggyWuggy anzeigt.
3. **Wiedereinziehungscodes**: sichern Sie die 10 Wiedereinziehungscodes (**Kopieren** oder **Herunterladen**) an einem sicheren Ort,
   nicht auf Ihrem Telefon. Jeder Code ermöglicht Ihnen ein Einloggen, wenn Sie Ihr Telefon nicht haben. Sie werden
   nur einmal angezeigt.

Danach fragt jedes Login nach dem aktuellen Code aus der App. Anstelle dessen können Sie einen
Wiedereinziehungscodes eingeben; BuggyWuggy teilt Ihnen dann mit, wie viele Sie noch haben. Verlorenes Telefon oder verbrauchte
Wiedereinziehungscodes? Wenden Sie sich an Ihren Administrator, um Ihr Zwei-Faktor-Login zurückzusetzen: Sie durchlaufen dann
wieder den Assistenten beim nächsten Login.

## Umhergehen {#finding-your-way-around}

Die Leiste am oberen Rand jeder Seite enthält:

- **BuggyWuggy** (das Logo): zurück zur Startseite.
- **Projekte**: alle Projekte, die Sie sehen können.
- **Vorgänge**: die Suchseite, geöffnet mit den Vorgängen, die Ihnen zugewiesen sind und noch nicht aufgelöst wurden.
- **Suchfeld**: geben Sie einen Vorgangsschlüssel wie `BUG-12` ein und drücken Sie Enter, um diesen Vorgang sofort zu öffnen. Geben Sie etwas anderes ein, um nach diesem zu suchen.
- **Verwaltung**: nur für BuggyWuggy-Administratoren; siehe die
  [Installationsanleitung](installation.md#administration).
- **Hilfe**: diese Benutzeranleitung, die Administratoranleitung (für Administratoren), die Lizenz von
  BuggyWuggy (GNU AGPL) und **Über BuggyWuggy**: die Version, wo Sie den Quellcode erhalten können, ob diese Installation das Projekt unterstützt, und
  [**Feedback senden**](#sending-feedback-to-the-developers) und
  [**Support und Schulung**](#support-and-training). Jeder Link öffnet sich in einem neuen Tab. Das
  Suchfeld oben (drücken Sie **/**, um dorthin zu springen) listet die Abschnitte auf, die alle eingegebenen Wörter enthalten und markiert jede Vorkommnis im Text; **Enter** und **Shift+Enter** wechseln zum nächsten und vorherigen Eintrag.
- **Ihr Name**: das Menü mit **Profil** und **Abmelden**.

Jeder Vorgang und jede Suche hat ihre eigene Adresse (URL). Sie können sie als Lesezeichen speichern oder an einen Kollegen senden.

## Projekte {#projects}

**Projekte** listet die Projekte auf, auf die Sie Zugriff haben. Verwenden Sie das Suchfeld, um ein Projekt nach
Namen oder Schlüssel zu finden, und klicken Sie auf ein Projekt, um es zu öffnen. **Board**, rechts neben jedem Projekt, öffnet dessen
[board](#the-board).

Eine Projektseite zeigt den Projektnamen, den Schlüssel, den Projektleiter und die Beschreibung sowie die Vorgänge des Projekts an, wobei die neuesten Vorgänge zuerst angezeigt werden. Von hier aus können Sie:

- **Vorgang erstellen**: einen neuen Vorgang in diesem Projekt erstellen.
- **Board**: das [board](#the-board) des Projekts öffnen.
- **Vorgänge suchen**: die Suchseite für dieses Projekt öffnen, die die ungeklärten Vorgänge anzeigt.
- **Projekteinstellungen**: nur für Projektleiter; siehe [Projekteinstellungen](#project-settings).

### Projekt erstellen {#creating-a-project}

Wenn Sie Projekte erstellen dürfen (standardmäßig nur Administratoren), hat die **Projekte**-Seite
einen **Projekt erstellen**-Button. Geben Sie ein:

- **Name**: z. B. *Customer Portal*.
- **Schlüssel**: 2–10 Zeichen; beginnt mit einem Buchstaben, gefolgt von Buchstaben, Ziffern oder `_`. BuggyWuggy schlägt einen Schlüssel aus dem Namen vor (*Customer Portal* → `CP`), den Sie ändern können. Der Schlüssel wird Teil jedes Vorgangsschlüssels, also halten Sie ihn kurz.
- **Beschreibung** (optional).

Sie werden zum Projektleiter.

## Vorgang erstellen {#creating-an-issue}

Wählen Sie **Vorgang erstellen** auf der Projektpage. Füllen Sie folgende Felder aus:

| Feld | |
|---|---|
| **Typ** | Erforderlich. Aufgaben ist standardmäßig ausgewählt. |
| **Epic** | Für eine Geschichte, Funktion, Aufgabe oder Fehler: das Epic, zu dem der Vorgang gehört. Optional; kann auch später festgelegt werden ([Typ oder Elternteil ändern](#changing-the-type-or-parent)). |
| **Zusammenfassung** | Erforderlich. Eine Zeile, die beschreibt, worum es im Vorgang geht. |
| **Beschreibung** | Details: Schritte zur Nachvollziehung, erwartetes und tatsächliches Verhalten, Hintergrund. |
| **Priorität** | Mittel, es sei denn, Sie wählen etwas anderes aus. |
| **Zugewiesen an** | Nur angezeigt, wenn Sie Vorgänge zuweisen können. Leer lassen, um den Vorgang nicht zuzuweisen. |
| **Labels** | Freie Wörter ohne Leerzeichen. Drücken Sie Enter, Leerzeichen oder Komma nach jedem Label. |
| **Komponenten**, **Korrekturversionen** | Nur angezeigt, wenn das Projekt sie hat. |
| **Fälligkeitsdatum** | Optional. |

Wählen Sie **Erstellen**. Der neue Vorgang wird geöffnet und hat den Status **Offen**. Sie und der Melder beobachten ihn automatisch.

## Die Vorgangsseite {#the-issue-page}

Eine Vorgangsseite zeigt Folgendes:

- **Breadcrumbs** oben: Projekt, der Elternteilvorgang (für Unteraufgaben und Vorgänge in einem Epic),
  und der Vorgangscode.
- Die **Zusammenfassung** als Titel.
- **Aktionsschaltflächen**: Bearbeiten, Workflow-Schritte wie *Start Progress*, Beobachten, Bewegen und mehr.
  Die meisten Schaltflächen werden nur angezeigt, wenn Sie sie verwenden können. **Bewegen** wird immer angezeigt; wenn es nicht
  verwendet werden kann, ist es grau, und das **?** neben ihm erklärt, warum.
- **Beschreibung**.
- **Unteraufgaben** oder **Vorgänge in diesem Epic**, wenn vorhanden.
- **Anlagen**.
- **Verknüpfte Vorgänge**.
- **Externe Links**, wie z. B. die Pull-Requests, die auf einen importierten Vorgang verweisen.
- **Anmerkungen** und **Geschichte**-Registerkarten.
- Auf der rechten Seite die **Details**: Status und Lösung, Typ, Priorität, Zugewiesen an, Gemeldet von,
  Labels, Komponenten, Versionen, Fälligkeitsdatum, der TaskWarrior *Urgency* (klicken Sie darauf, um zu sehen, wie es berechnet wird, siehe [TaskWarrior urgency](taskwarrior.md)), und wann der Vorgang erstellt, zuletzt aktualisiert und
  aufgelöst wurde. Für einen Vorgang, der aus einem anderen Tracker importiert wurde, *Imported from* zeigt an, woher
  er stammt, z. B. `forgejo/website#12`, mit einem Link zum Original.

Das **Geschichte**-Registerblatt listet jede Änderung, die jemals an dem Vorgang vorgenommen wurde: wer welches Feld geändert hat, wann,
von was zu was (alt → neu). Dies umfasst Statusänderungen, Links und Anlagen.
Für Labels, Komponenten und Versionen werden die hinzugefügten Werte (**+**, grün) und entfernten
Werte (**−**, rot) angezeigt. Verknüpfte Vorgänge, der Elternteil und Links zu anderen Trackern können geklickt werden; lange Texte
wie Beschreibungen werden nach ein paar Zeilen abgeschnitten, mit **Mehr anzeigen**, um alles zu lesen.
Geschichte kann nicht bearbeitet werden.

Vorgangsnummern funktionieren weiterhin, wenn sich der Projektschlüssel ändert: `OLD-12` führt dann zu `NEW-12`.

**Importierte Vorgänge** behalten ihre ursprünglichen Autoren und Daten sowie ihre Historie aus dem anderen
Tracker bei. Sie erhalten eine neue Nummer im Projekt; die ursprüngliche Nummer wird als *Imported from*
angezeigt und in der Historie. Personen, die in BuggyWuggy kein Konto haben, werden nach Namen angezeigt, von einem
*Platzhalter*-Konto, das sich nicht anmelden kann. Unter-Vorgänge aus GitHub werden zu Unteraufgaben (eine Ebene tief) oder *relates to*-Links.

## Beim Bearbeiten eines Vorgangs {#working-on-an-issue}

### Bearbeiten {#editing}

Wählen Sie **Bearbeiten**, um die Zusammenfassung, Beschreibung, Priorität, Etiketten, Komponenten, betroffene Versionen, Versionen zur Behebung und das Fälligkeitsdatum zu ändern. Wählen Sie **Speichern**. Nur die Felder, die Sie tatsächlich geändert haben, werden gespeichert und im Verlauf aufgezeichnet.

Wenn jemand anderes den Vorgang während Ihres Bearbeitens geändert hat, wird Ihre Änderung nicht gespeichert. Sie sehen die Nachricht *Von jemand anderem geändert*, und die Seite zeigt die neueste Version an. Ändern Sie Ihre Änderung erneut. Auf diese Weise wird versehentlich niemand die Arbeit eines anderen überschrieben.

### Zuweisen {#assigning}

Wenn Sie Vorgänge zuweisen dürfen, ist das Feld **Zugewiesen an** auf der rechten Seite ein Dropdown-Menü. Geben Sie einen Teil eines Namens ein, um zu suchen, und wählen Sie eine Person oder **Nicht zugewiesen**. Die Änderung wird sofort gespeichert. Nur Personen, die an Vorgängen im Projekt arbeiten dürfen (standardmäßig die *Entwickler* und *Administratoren* des Projekts), können zugewiesen werden.

### Zuweisen an eine Gruppe {#assigning-to-a-group}

Ein Vorgang kann auch einer **Gruppe**, wie *Support* oder *Second line*, zugewiesen werden, wenn es noch nicht klar ist, wer ihn übernimmt. Der Vorgang wartet dann in der **Warteschlange** der Gruppe, bis ein Mitglied ihn übernimmt. Wählen Sie die Gruppe im Feld **Zuständige Gruppe** auf der rechten Seite oder wenn Sie den Vorgang erstellen. Nur Gruppen, die mindestens ein Mitglied haben, das in diesem Projekt Vorgänge zugewiesen werden kann, können ausgewählt werden, und Sie benötigen die gleiche Genehmigung wie beim Zuweisen.

Ein Vorgang mit einer Gruppe kann in einem von drei Zuständen sein:

| Zugewiesen an | Zuständige Gruppe | Bedeutung |
|---|---|---|
| eine Person | — | Ein normaler zugewiesener Vorgang. |
| — | eine Gruppe | In der Warteschlange: jedes Mitglied der Gruppe sieht ihn unter **Warten in meinen Gruppen** und erhält E-Mails dazu. |
| eine Person | eine Gruppe | Übernommen: dieses Mitglied arbeitet daran; die Gruppe bleibt bestehen, sodass der Vorgang zurück in die Warteschlange gehen kann. |

- **Nehmen** (unter den Feldern auf der rechten Seite) macht Sie zum Zugewiesenen. Sie können einen Vorgang übernehmen, wenn Sie Mitglied der Gruppe sind *und* in diesem Projekt Vorgänge zugewiesen werden können. Andernfalls ist der Button ausgegraut, mit einem **?**, der den Grund beschreibt.
- **Zurück zu *Gruppe*** (Freigeben) entfernt den Zugewiesenen, sodass der Vorgang erneut in der Warteschlange wartet. Der Zugewiesene kann dies tun, sowie jeder, der Vorgänge zuweisen darf.
- Nehmen und Freigeben erscheinen in der **Geschichte** des Vorgangs, wie jede Änderung des Zugewiesenen.
- **Meine Vorgänge** (der **Vorgänge**-Link oben) zeigt die Vorgänge *Warten in meinen Gruppen* unter Ihren eigenen Vorgängen an. **Filter** bietet die gleiche Suche als Kurztaste.
- Wenn eine Gruppe gelöscht wird, verlassen ihre Vorgänge die Warteschlange (mit einem Eintrag in der Geschichte); ein Vorgang, den ein Mitglied bereits übernommen hat, bleibt bei diesem Mitglied. Ein Mitglied, das die Gruppe verlässt, behält die Vorgänge, die es übernommen hat.
- Wenn ein Vorgang in ein anderes Projekt wechselt, in dem niemand in der Gruppe Vorgänge zugewiesen werden kann, verlässt er die Warteschlange der Gruppe; der Wechsel-Dialog informiert Sie vorher.

### Durchlaufen des Arbeitsablaufs {#moving-through-the-workflow}

Die Schaltflächen des Arbeitsablaufs verschieben den Vorgang in einen anderen Status:

| Schaltfläche | Von | Zu |
|---|---|---|
| **Start Progress** | Open, Reopened | In Progress |
| **Stop Progress** | In Progress | Open |
| **Resolve Issue** | Open, In Progress, Reopened | Resolved |
| **Close Issue** | Open, In Progress, Reopened, Resolved | Closed |
| **Reopen Issue** | Resolved, Closed | Reopened |

Wenn Sie einen Vorgang lösen oder schließen, fragt BuggyWuggy nach der **Lösung** („Done“ ist vorausgewählt). Wenn ein Vorgang erneut geöffnet wird, wird seine Lösung gelöscht, sodass er erneut als ungeklärt gezählt wird. Gelöste Vorgänge werden in Vorganglisten mit ihrem Schlüssel durchgestrichen angezeigt.

### Vorgang in ein anderes Projekt verschieben {#moving-an-issue-to-another-project}

Wählen Sie **Bewegung**, um einen Vorgang in ein anderes Projekt zu verschieben, beispielsweise wenn er an der falschen Stelle gemeldet wurde. Wählen Sie das Projekt; das Dialogfenster zeigt an, was sich auf dem Weg ändert, und **Bewegung** verschiebt den Vorgang.

- Der Vorgang erhält eine **neue Schlüsselnummer** im anderen Projekt (`BUG-12` wird beispielsweise `SUP-48`). Er behält seine Anmerkungen, Anlagen, Historie, Links, Beobachter, Meldeperson und Priorität. Geteilte Status bleiben gleich. Ein [benutzerdefinierter Status](#custom-statuses) gehört zum Quellprojekt, also nimmt der Vorgang den Startstatus des Zielworkflow (normalerweise *Offen*). Das Dialogfenster zeigt die Änderung vor, und die Historie des Vorgangs protokolliert sie.
- An der alten Stelle bleibt ein **geschlossener Vorgang mit der alten Schlüsselnummer**, derselbe Zusammenfassung und Lösung *Verschoben*. Er hat einen Kommentar *Verschoben zu SUP-48.*, einen *verschoben zu*-Link und eine Meldung oben, sodass alte Links und Lesezeichen weiterhin auf den Vorgang führen. Dieser Vorgang ist endgültig geschlossen: Er kann nicht erneut geöffnet oder selbst verschoben werden. *Verschoben* wird nicht als Lösung angeboten, wenn Sie einen Vorgang selbst lösen.

- **Komponenten und Versionen** werden beibehalten, wenn das andere Projekt eine mit demselben Namen hat; andernfalls werden sie entfernt. Der **Zugewiesene** wird beibehalten, wenn er in dem anderen Projekt Vorgänge zugewiesen werden kann; andernfalls wird der Vorgang nicht zugewiesen. Ein Vorgang in einer **Epic** verlässt die Epic.

- Die Beobachter des Vorgangs erhalten eine Benachrichtigung über die Verschiebung.
- Für einen Vorgang, der **per E-Mail** hereingekommen ist, werden Antworten per E-Mail nun über den Postfach des neuen Projekts weitergeleitet; wenn das Projekt kein Postfach hat, werden sie weiterhin über das alte Postfach weitergeleitet. Antworten auf ältere E-Mails, mit der alten Schlüsselnummer in ihrem Betreff, erreichen den Vorgang weiterhin. Das Dialogfenster sagt an, welches Postfach verwendet wird.

Nicht jeder Vorgang kann verschoben werden. Die Schaltfläche **Bewegung** ist dann grau; zeigen Sie auf das **?** neben ihr, um zu erfahren, warum, oder klicken Sie darauf, um hierher zu gelangen:

- Ein Vorgang, der **bereits verschoben** wurde (der geschlossene Vorgang mit der alten Schlüsselnummer), kann nicht verschoben werden.
- **Epics** können nicht verschoben werden, noch **Unteraufgaben**, noch Vorgänge, die **Unteraufgaben** haben: Eltern und ihre Kinder sind immer im selben Projekt.
- Sie benötigen das Recht, **Vorgänge zu löschen** im Projekt, in dem sich der Vorgang befindet (standardmäßig *Projektadministratoren*), und das Recht, **Vorgänge zu erstellen** im Projekt, in das er geht. Nur solche Projekte werden angeboten.
- Vorgänge in einem **archivierten** Projekt können nicht verschoben werden, und archivierte Projekte werden nicht angeboten.

### Löschen {#deleting}

Wenn Sie Vorgänge löschen dürfen, hat das **⋯**-Menü neben den Aktionstasten **Löschen**. Das Löschen kann nicht rückgängig gemacht werden:

- Das Löschen eines Vorgangs löscht auch seine Unteraufgaben.
- Das Löschen eines Epics behält die Vorgänge in ihm bei; sie gehören nur nicht mehr zu einem Epic.

## Unteraufgaben und Epics {#sub-tasks-and-epics}

Vorgänge können in drei Ebenen organisiert werden:

```
Epic                  – a large piece of work
 └── Story, Feature, Task, Bug – a standard issue
      └── Sub-task    – a small step of a standard issue
```

- Bei einem **Standardvorgang** wählen Sie **Sub-Task erstellen**, um die Arbeit in Schritte aufzuteilen.
- Bei einem **Epic** wählen Sie **Vorgang zum Epic hinzufügen**, um eine Geschichte, Funktion, Aufgabe oder Fehler darin zu erstellen.

Die Kinder werden auf der Seite des Elternteils mit ihrem Status aufgelistet, und der Elternteil wird in
den Breadcrumbs jedes Kindes angezeigt.

Wenn Sie eine Geschichte, Funktion, Aufgabe oder Fehler mit **Vorgang erstellen** erstellen, können Sie deren
**Epic** sofort auswählen.

### Typ oder Elternteil ändern {#changing-the-type-or-parent}

Ein Vorgang, der ursprünglich eine Unteraufgabe oder Teil eines Epics sein sollte, kann später korrigiert werden. Wählen Sie **Typ oder Elternteil** auf dem Vorgang (oder den Bleistift neben seinem Typ, oder das kleine Baum-Symbol auf seiner Karte auf dem Board). Das Dialogfenster zeigt den **Typ** an und darunter das Feld, das dem Typ entspricht:

- **Epic** für eine Geschichte, Funktion, Aufgabe oder Fehler: das Epic, zu dem er gehört, oder leer, wenn keines vorhanden ist;
- **Elternteil** für eine Unteraufgabe: die Geschichte, Funktion, Aufgabe oder den Fehler, zu dem sie ein Schritt ist;
- nichts für ein Epic, das keinen Elternteil hat.

Beide Felder schlagen nur Vorgänge des gleichen Projekts vor, die passen. Eine Aufgabe wird zu einer Unteraufgabe, indem Sie *Unteraufgabe* und ihren Elternteil gleichzeitig wählen; eine Unteraufgabe wird zu einer Aufgabe, indem Sie *Aufgabe* (und ein Epic, wenn Sie möchten) wählen. Unter den Feldern sagt das Dialogfenster, was sich ändern wird. Beide Änderungen erscheinen im Vorgangshistorie.

Einige Typen können nicht gewählt werden; sie werden grau angezeigt mit dem Grund:

- ein Vorgang mit Unteraufgaben (oder ein Epic mit Vorgängen) behält seinen Level, solange er sie hat;
- ein Testlauf bleibt ein Testlauf, ein Prozess bleibt ein Prozess, und kein anderer Vorgang wird zu einem; ein Schritt eines Prozesses bleibt eine Unteraufgabe seines Prozesses;
- ein Typ, dessen Workflow den aktuellen Status des Vorgangs nicht hat.

Auf einem Epic bedeutet **Vorhandenen Vorgang hinzufügen**, eine Geschichte, Funktion, Aufgabe oder einen Fehler des Projekts in das Epic zu setzen; wenn er in einem anderen Epic ist, sagt das Dialogfenster das vor dem Verschieben. Das Ändern des Typs oder Elternteils benötigt die Genehmigung *Vorgänge bearbeiten*.

## Anmerkungen {#comments}

Der **Anmerkungen**-Reiter zeigt die Diskussion zu einem Vorgang, beginnend mit den ältesten.

- **Kommentar hinzufügen**: geben Sie im Feld unten Ihren Kommentar ein und wählen Sie **Kommentar hinzufügen**, oder drücken Sie **Strg+Umschalt+Enter** (**Cmd+Umschalt+Enter** auf einem Mac). Danach beobachten Sie den Vorgang automatisch.
- **Bearbeiten oder löschen** Sie Ihren eigenen Kommentar über das **⋯**-Menü neben dem Kommentar. Bearbeitete Kommentare sind mit *bearbeitet* markiert. Projektleiter können Kommentare beliebiger Benutzer bearbeiten oder löschen.

Anmerkungen, wie Beschreibungen, können mit Markdown formatiert werden: siehe den nächsten Abschnitt.

Ein Kommentar hinzufügen aktualisiert die *Aktualisiert*-Zeit des Vorgangs, stört aber niemanden, der den Vorgang gleichzeitig bearbeitet.

## Zeiterfassung {#time-tracking}

Unter jedem Kommentar-Editor befindet sich ein Feld **Zeitaufwand**: was die Arbeit gekostet hat. Geben Sie es in Tagen,
Stunden und Minuten ein, in beliebiger Reihenfolge, mit oder ohne Leerzeichen:

| Sie tippen | Es bedeutet |
|---|---|
| `15h`, `13m`, `1h 30m`, `2h30m` | Stunden und Minuten |
| `1.5h`, `0,5d` | Dezimalzahlen für Tage und Stunden |
| `4d` | 4 Tage à 8 Stunden (die Länge des Tages wird von Ihrem BuggyWuggy-Administrator festgelegt) |
| `2` | eine nackte Zahl sind Stunden |
| `0` | keine Zeit, absichtlich |

Das Feld zeigt an, was es gelesen hat, während Sie tippen (*= 32h*), oder was falsch ist. Zeiten werden in Minuten gespeichert,
maximal 999 Stunden pro Kommentar, und immer in Stunden und Minuten angezeigt: eine Uhr mit
*1h 30m* neben dem Datum des Kommentars. Jeder, der den Kommentar sieht, sieht auch seine Zeit.

- **Zeit ändern**: bearbeiten Sie den Kommentar mit dem **⋯**-Menü. Sie können auch eine Zeit zu einem
  älteren Kommentar hinzufügen. Jede Änderung einer Zeit wird im Vorgangshistorie gespeichert.
- **Erforderliche Zeit**: ein Projekt kann eine Zeit mit jedem Kommentar erfordern. Das Feld hat dann eine
  rote Stern, und **Kommentar hinzufügen** bleibt deaktiviert, bis sie ausgefüllt ist (`0` ist in Ordnung). Eine erforderliche Zeit
  kann auf `0` gesetzt werden, aber nicht entfernt.
- **Keine Kostensätze noch**: in einem Projekt, das Zeit erfordert, können Sie nur kommentieren, sobald ein Haushaltsverwalter Ihre Kostensätze festgelegt hat. Bis dahin ist der Editor deaktiviert, und das **?** neben ihm
  nennt die Haushaltsverwalter des Projekts.

Antworten per E-Mail und importierte Kommentare benötigen nie eine Zeit.

### Haushalt und Kostensätze {#budgets-and-cost-rates}

Haushaltsverwalter (standardmäßig die *Administratoren*-Rolle des Projekts, mit der Genehmigung *Haushaltsverwalter*) sehen, welche Zeitkosten anfallen. Niemand sonst sieht Kostensätze, Kosten oder Haushalte: nicht auf der Vorgangsseite, in E-Mails, über die API oder in Webhooks.

- **Projekteinstellungen → Haushalt**: der Haushalt des Projekts (leer für keinen Haushalt), ob Zeit erforderlich ist, und der **Kostensatz** (ein Betrag pro Stunde) jeder Person, die in dem Projekt Anmerkungen abgeben kann. Personen ohne Kostensatz werden zuerst angezeigt.
- **Wer ist ein Haushaltsverwalter**: Mitglieder der *Administratoren*-Rolle des Projekts. Um jemandem diese Rechte zu geben, fügen Sie ihn unter **Menschen und Rollen** zu dieser Rolle hinzu; um sie zu entziehen, entfernen Sie ihn. Die Verleihung dieser Rechte ohne Projektverwaltung ist im Webinterface noch nicht möglich.
- **Kostensätze sind bei Buchung festgelegt**: eine Zeit behält den Kostensatz des Moments, zu dem sie eingegeben wurde, sodass ein neuer Kostensatz erst für Zeit gilt, die ab diesem Zeitpunkt gebucht wird. Zeit, die ohne Kostensatz gebucht wurde, hat keine Kosten und wird als *Stunden ohne Kostensatz* angezeigt. Sobald diese Personen einen Kostensatz haben, **Aktuelle Kostensätze anwenden, wo nötig** (neben dieser Zeile in der *Übersicht*) weist dieser Zeit ihren aktuellen Kostensatz und ihre Kosten zu, nach einer Bestätigung. Zeit, die bereits einen Kostensatz hatte, behält diesen.
- **Zeit und Haushalt** in der rechten Säule eines Vorgangs: die Zeit und Kosten des Vorgangs (mit seinen Unteraufgaben, falls vorhanden) und der Haushalt des Projekts: genutzt und verbleibend, mit einer Leiste, die ab 90 % orange und über dem Haushalt rot wird.
- **Ein Vorgang in ein anderes Projekt verschieben** lässt seine Zeit und Kosten im Haushalt des Projekts, in dem die Arbeit durchgeführt wurde; das Panel zeigt es als *in Projekt ABC verbracht*.

## Text mit Markdown formatieren {#formatting-text-with-markdown}

Beschreibungen und Anmerkungen werden in **Markdown** geschrieben, dem Format, das GitHub und GitLab verwenden. Text ohne Formatierung bleibt einfach so, wie Sie ihn eingegeben haben: Jeder Zeilenumbruch wird beibehalten.

Während Sie tippen, zeigt ein **Vorschau** neben dem Text das Ergebnis; wenn wenig Platz vorhanden ist, wechseln Sie zwischen **Schreiben** und **Vorschau** über dem Text. Die Symbolleiste über dem Text fügt die Formatierung für Sie hinzu, um den ausgewählten Text oder den Cursor: fett, kursiv, durchgestrichen, Code, Link, Listen, eine Aufgabenliste, eine Zitat und einen Codeblock. **Strg+B**, **Strg+I** und **Strg+K** (**⌘** auf einem Mac) machen die Auswahl fett, kursiv oder einen Link; **Strg+Z** rückgängig macht.

| Sie tippen | Sie erhalten |
|---|---|
| `**bold**`, `_italic_`, `~~struck~~` | **fett**, *kursiv*, durchgestrichen |
| `` `code` `` | `code`, für Namen, Befehle und kurze Codeabschnitte |
| Eine Zeile mit drei Backticks, den Code und erneut drei Backticks | Ein Codeblock |
| `# Heading`, `## Smaller heading` | Überschriften |
| `- item` oder `1. item` am Anfang von Zeilen | Eine ungeordnete oder nummerierte Liste |
| `- [ ] to do` und `- [x] done` | Eine Aufgabenliste mit Häkchen |
| `> text` | Ein Zitat |
| `[text](https://example.org)` | Ein Link; eine nackte `https://…`-Adresse wird automatisch als Link dargestellt |
| `BUG-12` | Ein Link zum Vorgang BUG-12, wenn das Projekt BUG existiert |
| `![screenshot](attachment:screen.png)` | Das Bild `screen.png` aus den Anlagen des Vorgangs |
| Eine Tabelle mit `\|` zwischen den Spalten und einer Zeile `\|---\|---\|` unter dem Header | Eine Tabelle |

**Bilder** werden nur aus den eigenen Anlagen des Vorgangs angezeigt: Fügen Sie das Bild zuerst an, wählen Sie dann den Bild-Button in der Symbolleiste und wählen Sie es aus, oder tippen Sie `![description](attachment:file
name)`. Schreiben Sie einen Dateinamen mit Leerzeichen als `<attachment:my screen.png>`. Ein Bild von einer anderen Website wird als Link angezeigt, sodass das Lesen eines Vorgangs niemals einem anderen Server mitteilt, wer Sie sind. `[the log](attachment:server.log)` verlinkt auf eine Anlage, die kein Bild ist.

HTML im Text wird als Text angezeigt, nicht als HTML. E-Mail-Benachrichtigungen zeigen die gleiche Formatierung; Bilder erscheinen dort als Links.

## Anlagen {#attachments}

Fügen Sie Dateien wie Screenshots, Protokolle oder Dokumente in der *Anlagen* -Sektion eines Vorgangs hinzu:

- Wählen Sie **Anhängedateien** und wählen Sie eine oder mehrere Dateien aus, oder
- ziehen Sie Dateien von Ihrem Computer und legen Sie sie in die *Anlagen* -Sektion ab.

Bilder (PNG, JPEG, GIF und WebP) werden als Vorschaubilder angezeigt; klicken Sie auf eines, um es größer anzuzeigen. Andere
Dateien werden mit ihrer Größe, der Person, die sie hinzugefügt hat und wann, aufgelistet; klicken Sie auf einen Namen, um sie herunterzuladen.
Aus Sicherheitsgründen werden Dateien wie HTML-Seiten oder SVG-Zeichnungen immer heruntergeladen, nie innerhalb von
BuggyWuggy selbst geöffnet.

Es gibt eine maximale Dateigröße pro Datei (50 MB, es sei denn, Ihr Administrator hat sie geändert); die Sektion
zeigt den Grenzwert an, während sie leer ist.

Um eine Anlage zu löschen, wählen Sie das Mülleimer-Symbol neben ihr aus, oder in der Vorschau eines Bildes.
Das Hinzufügen und Löschen von Anlagen wird im Verlauf des Vorgangs protokolliert. Anlagen können nicht
zu Vorgängen von archivierten Projekten hinzugefügt werden.

## Vorgänge verknüpfen {#linking-issues}

Verknüpfungen zeigen, wie Vorgänge sich gegenseitig beeinflussen, auch über Projekte hinweg. Die verfügbaren Beziehungen sind:

| Beziehung | Aus Sicht des anderen Vorgangs |
|---|---|
| blockiert | wird blockiert von |
| verknüpft mit | verknüpft mit |
| dupliziert | wird dupliziert von |
| klonen | wird geklont von |

Um eine Verknüpfung hinzuzufügen, wählen Sie **Vorgang verknüpfen** im Abschnitt *Verknüpfte Vorgänge*:

1. Wählen Sie die Beziehung, wie sie aus Sicht dieses Vorgangs gesehen wird. Beispiel: *dieser Vorgang* **blockiert** …
2. Geben Sie in **Vorgang** den Schlüssel des anderen Vorgangs oder einige Wörter aus seiner Zusammenfassung ein und wählen Sie ihn aus den Vorschlägen aus.
3. Wählen Sie **Verknüpfen**.

Die Verknüpfung erscheint auf beiden Vorgängen, formuliert aus jeder Seite (*blockiert BUG-2* auf einem, *wird blockiert von BUG-1* auf dem anderen), und wird in der Historie beider Vorgänge gespeichert. Um eine Verknüpfung zu entfernen, klicken Sie auf das Symbol **✕** neben ihr.

Sie sehen nur Verknüpfungen zu Vorgängen, auf die Sie Zugriff haben.

## Beobachten von Vorgängen {#watching-issues}

Wählen Sie **Beobachten**, um einen Vorgang zu verfolgen, und **Nicht mehr beobachten**, um aufzuhören. Die Zahl neben
dem Button zeigt an, wie viele Personen den Vorgang beobachten. Wenn Sie Beobachter verwalten dürfen, zeigt das
Hovern über den Button deren Namen an.

Sie beobachten automatisch Vorgänge, die Sie erstellen, Vorgänge, bei denen Sie der Melder sind, und Vorgänge, bei
denen Sie Anmerkungen abgeben.

Beobachter erhalten [E-Mail-Benachrichtigungen](#e-mail-notifications) über Änderungen.

## Beschränkte Vorgänge {#restricted-issues}

Die meisten Vorgänge können von jedem gesehen werden, der das Projekt sehen darf. Ein **beschränkter** Vorgang, beispielsweise ein Sicherheitsproblem oder eine Angelegenheit, die sich auf eine Person bezieht, kann nur von folgenden Personen gesehen werden:

- seinem **Zugewiesenen** und den Mitgliedern seiner **Zuständigen Gruppe** (siehe
  [Zuweisen an eine Gruppe](#assigning-to-a-group));
- seinen **Zuschauern**: Personen und Gruppen, die für diesen Vorgang ausgewählt wurden;
- Personen mit der Projekterlaubnis *Beschränkte Vorgänge ansehen* (standardmäßig die *Administratoren* des Projekts).

Für alle anderen existiert der Vorgang nicht: er ist in Suchen, Filtern, Zählungen, dem Board,
*Meine Vorgänge* oder den Links und Unteraufgaben anderer Vorgänge nicht vorhanden, und ein direkter Link antwortet mit *Nicht gefunden*. Seine Anmerkungen, Anlagen und Historie sind auf die gleiche Weise verborgen. E-Mails dazu gehen nur an Personen, die ihn sehen dürfen, und Webhooks senden nur seinen Schlüssel und seinen Status.

Die rechte Säule der Vorgangsseite zeigt **Sichtbarkeit**: *Jeder im Projekt* oder **Beschränkt** mit den Zuschauern. **Ändern** öffnet ein Dialog mit einem Schalter **Beschränkt** und den Zuschauern, wo Sie Personen und Gruppen hinzufügen oder entfernen können. Nur Inhaber von *Beschränkte Vorgänge ansehen* können dies ändern; für andere ist der Button ausgegraut mit einem **?**. Jede Änderung erscheint in der Historie des Vorgangs.

Wichtige Punkte:

- **Der Melder ist nicht automatisch ein Zuschauer.** Fügen Sie ihn hinzu, wenn er den Vorgang weiterhin verfolgen soll.
- Ein beschränkter Vorgang in einer Liste zeigt ein **Schloss** vor seiner Zusammenfassung.
- Wenn ein Vorgangs **Elternteil** beschränkt ist und Sie ihn nicht sehen dürfen, zeigt der Vorgang
  *ein beschränkter Vorgang* an seiner Stelle. Ein Epik oder Vorgang erzählt, wie viele seiner beschränkten Unteraufgaben er weglässt.
- Der Zeitaufwand an einem beschränkten Vorgang zählt immer noch in den Projekthaushalt und in *mit Unteraufgaben* seines Elternteils, ohne den Haushaltsverwaltern zu sagen, welcher Vorgang es ist.
- Wenn ein beschränkter Vorgang in ein anderes Projekt wechselt, bleibt der geschlossene Vorgang mit dem alten Schlüssel, der zurückbleibt, für die gleichen Personen beschränkt.

## Tests {#tests}

Ein **Testfall** ist ein wiederverwendbarer Test: ein Name, eine Beschreibung und eine Liste von Schritten. Jeder Schritt hat eine **Aktion** (was zu tun ist) und optional ein **erwartetes Ergebnis**. Ein **Testlauf** ist ein Vorgang vom Typ **Test**, der einen Testfall ausführt: er erhält eine eigene Kopie der Schritte, und jeder Schritt erhält ein Ergebnis.

### Testfälle erstellen {#writing-test-cases}

Öffnen Sie ein Projekt und wählen Sie den Reiter **Tests**. Es werden die Testfälle mit der Anzahl der Schritte und der Anzahl der Durchläufe sowie dem Ergebnis und dem Datum des letzten vollständigen Durchlaufs aufgelistet. Klicken Sie auf einen Namen, um dessen Schritte anzuzeigen.

Personen mit der Projektrecht *Test creator* (standardmäßig die *Administratoren* des Projekts) verwenden **Neuer Testfall** und das **⋯**-Menü eines Testfalls für **Bearbeiten**, **Kopieren**, **Archivieren** und **Löschen**. Für andere sind diese Optionen grau und mit einem **?** gekennzeichnet. **Kopieren** fragt nach dem **Projekt** der Kopie: dieses Projekt oder ein anderes, in dem Sie ein Testcreator sind. In einem anderen Projekt behält die Kopie ihren Namen; im gleichen Projekt beginnt sie als *Kopie von …*. Im Editor:

- der Name muss im Projekt eindeutig sein; die Beschreibung, Aktionen und erwarteten Ergebnisse sind
  Markdown;
- **Einen Schritt hinzufügen** fügt einen Schritt am Ende hinzu; die Pfeile bewegen einen Schritt nach oben oder unten;
- *Automatisch den Durchlauf lösen, wenn er erfolgreich ist*: siehe unten.

Das Ändern eines Testfalls verändert nie bestehende Durchläufe: ein abgeschlossener Durchlauf zeigt immer an, was tatsächlich getestet wurde. Ein Testfall, der Durchläufe hat, kann nicht gelöscht werden; **archivieren** Sie ihn stattdessen. Ein archivierter Testfall kann nicht für einen neuen Durchlauf ausgewählt werden (schalten Sie *Archivierte Testfälle anzeigen* ein, um ihn anzuzeigen und wiederherzustellen).

### Test ausführen {#running-a-test}

Jeder, der in dem Projekt Vorgänge erstellen darf, kann einen Test ausführen: **Vorgang erstellen**, Typ **Test** auswählen und den **Testfall** wählen. Die Zusammenfassung wird zu *Test: <name>*, was Sie ändern können. Wenn das Projekt noch keine Testfälle hat, ist der Typ *Test* in der Liste grau hinterlegt.

Die Vorgangsseite zeigt dann das Panel **Testschritte**: den Testfall, eine Fortschrittsleiste (*5 / 7 ausgeführt, 1 fehlgeschlagen*) und pro Schritt die Aktion, das erwartete Ergebnis und die Schaltflächen **Passiert**, **Fehlgeschlagen** und **Nicht ausgeführt**. Wenn ein Schritt fehlschlägt, öffnet sich ein **Anmerkung**-Feld, um zu beschreiben, was schiefgelaufen ist. Jeder Schritt zeigt an, wer das Ergebnis gesetzt hat und wann. Die Schritte können in beliebiger Reihenfolge durchgeführt werden.

Ergebnisse können vom **Zugewiesenen** des Tests, dem **Gemeldeten** und Personen, die den Vorgang **bearbeiten** dürfen, gesetzt werden. Für andere Personen sind die Schaltflächen grau hinterlegt und haben ein **?**.

Wenn kein Schritt mehr *nicht ausgeführt* ist, ist der Testlauf **abgeschlossen**: *Passiert*, wenn alle Schritte erfolgreich waren, andernfalls *Fehlgeschlagen*. Ein Schritt, der wieder auf *nicht ausgeführt* gesetzt wird, macht den Testlauf erneut unvollständig. Das Abschließen eines Testlaufs verändert seinen Status nicht: lösen Sie ihn wie jeden anderen Vorgang auf. Ausnahme: wenn der Testfall **Den Testlauf automatisch beenden, wenn er erfolgreich ist** hat: ein Testlauf, der erfolgreich ist, wird dann als *Erledigt* gelöst, vorausgesetzt, die Person, die das letzte Ergebnis gesetzt hat, darf den Vorgang übergreifen. Ein Testlauf, der fehlschlägt, wird nie automatisch gelöst.

Jedes Ergebnis und die Abschlussmeldung erscheinen in der Historie des Vorgangs, und Beobachter erhalten sie in einer E-Mail mit dem Betreff *Vorgang aktualisiert*. Der Typ eines Testlaufs kann nicht geändert werden, und kein anderer Vorgang kann zu einem Testlauf werden. Wenn ein Testlauf in ein anderes Projekt verschoben wird, behält er seine Schritte und Ergebnisse bei.

### Suche nach Testläufen {#finding-runs}

Listen mit Vorgängen und das Board zeigen den Fortschritt eines Testlaufs als **5/7**: rot, wenn ein Schritt fehlgeschlagen ist, mit einem Haken oder einem Kreuz, wenn er abgeschlossen ist. In der Suche hat **Mehr** die Filter **Testfall** (wählen Sie zunächst ein Projekt aus) und **Testergebnis** (*Nicht abgeschlossen*, *Bestanden*, *Fehlgeschlagen*). Die Anzahl der Testläufe auf der Registerkarte *Tests* verlinkt zu den Testläufen dieses Testfalls.

## Prozesse {#processes}

Ein **Prozess** ist Arbeit, die mehrere Personen in einer festen Reihenfolge ausführen, wie beispielsweise die Onboarding-Phase eines neuen Kollegen: IT erstellt das Konto, dann bestellt Finance einen Laptop, während HR eine Hintergrundprüfung durchführt, und sobald beide Schritte abgeschlossen sind, findet der Manager eine Begrüßungssitzung statt. Eine **Prozessdefinition** beschreibt die Schritte einmalig; jedes Mal, wenn Sie den **Start** durchführen, erstellt BuggyWuggy einen Vorgang vom Typ **Prozess** mit einer **Unteraufgabe pro Schritt**. Ein Schritt wird erst zu Arbeit für jemanden, wenn die Schritte, auf die er **wartet**, abgeschlossen sind.

### Einen Prozess beschreiben {#describing-a-process}

Öffnen Sie ein Projekt und wählen Sie die Registerkarte **Prozesse**. Sie listet die Definitionen mit deren Anzahl an
Schritten, die noch laufenden Prozesse und alle Laufbahn auf. Klicken Sie auf einen Namen, um den Durchfluss anzuzeigen.

Personen mit der Projektgenehmigung *Prozess-Ersteller* (standardmäßig die *Administratoren* des Projekts) verwenden **Neuer Prozess**, und das **⋯**-Menü für **Bearbeiten**, **Kopieren**, **Archivieren** und **Löschen**. Für andere sind diese grau und mit einem **?** gekennzeichnet. Im Editor, pro Schritt:

- **Zusammenfassung** und **Beschreibung** (Markdown): sie werden zur Unteraufgabe des Schritts;
- **Wer macht es:** *ein Benutzer*, *eine Gruppe* (der Schritt wartet in der Gruppen-[Warteschlange](#assigning-to-a-group)), *eine Projektrolle*, *wer immer den Prozess startet*, oder *wird zum Start ausgewählt* (die Person, die den Prozess startet, wählt einen Benutzer oder eine Gruppe aus). Eine **Projektrolle** (z. B. *Testfallersteller*) macht eine Definition in jedem Projekt funktionieren: wenn der Prozess startet, geht der Schritt zu einem Mitglied der Rolle in diesem Projekt. Ein Mitglied ist ein Benutzer oder eine Gruppe als Ganzes (ihre Warteschlange); nur Mitglieder, die Vorgänge zugewiesen werden können, zählen. Wenn niemand zählt, sagt das Startdialogfenster, ob die Rolle im Projekt leer ist, oder ob sie Mitglieder hat, die Vorgänge nicht zugewiesen werden können (geben Sie der Rolle dann *Zugewiesener Benutzer* in ihrer Genehmigungsregelung, oder wählen Sie jemanden selbst);
- **Warten auf:** die Schritte, die zuerst ausgeführt werden müssen. Ein neuer Schritt wartet auf den vorherigen, also bleibt eine einfache Liste einfach; wählen Sie mehrere Schritte, um parallele Schritte zusammenzubringen, oder keine für einen Schritt, der sofort startet;
- **Dauer** (optional), in Tagen oder Stunden der Kalenderzeit: der Frist des Schritts, gezählt ab dem Zeitpunkt, an dem es jemandem an der Reihe ist;
- **Testfall** (optional): der Schritt ist ein [Testlauf](#tests) dieses Testfalls;
- **Versteckt:** nur die Person, die den Prozess gestartet hat, wer den Schritt ausführt und Personen mit *Eingeschränkte Vorgänge ansehen* können ihn sehen (siehe [Eingeschränkte Vorgänge](#restricted-issues)).

Der **Durchfluss** neben den Schritten zeigt das Ergebnis als Baum: jeder Schritt wird umso weiter eingerückt, wie viele Schritte vor ihm liegen, mit einer Pfeil für die Schritte, auf die er wartet. BuggyWuggy weigert sich, eine Definition ohne einen Schritt, der sofort startet, und eine **Schleife** (einen Schritt, der auf sich selbst wartet, auch über andere Schritte) zu akzeptieren. *Den Prozess automatisch lösen, wenn er abgeschlossen ist* löst den Prozessvorgang als *Erledigt*, wenn der letzte Schritt abgeschlossen ist.

Das Ändern einer Definition verändert niemals laufende Prozesse. Eine Definition, die bereits gestartet wurde, kann nicht gelöscht werden; **archivieren** Sie sie stattdessen.

### Prozess starten {#starting-a-process}

**Vorgang erstellen**, geben Sie **Prozess** ein und wählen Sie den **Prozess**. Wenn Schritte *zur Startzeit* gewählt werden, fragt das Dialogfenster, wer sie ausführt. Für einen Schritt, der einer **Projektrolle** zugewiesen wird, zeigt das Dialogfenster den einzigen Mitglied dieser Rolle an, oder ermöglicht die Auswahl eines Mitglieds, wenn es mehrere gibt; wenn niemand im Projekt diese Rolle hat, können Sie beliebige Personen auswählen, mit einer Notiz, die Rolle in *Projekteinstellungen → Personen und Rollen* zu füllen. Wenn das Projekt keine Prozesse hat, ist der Typ *Prozess* grau hinterlegt. Sie sind der **Initiator** des Prozesses.

Wer einen Schritt ausführt, wird zur Startzeit festgelegt: jemand, der später eine Rolle beitritt, übernimmt keinen laufenden Schritt. Der Ablauf zeigt die Rolle an, wie z. B. *Testen: Piet Jansen*, bis der Schritt neu zugewiesen wird.

Schritte, die auf nichts warten, starten sofort; die anderen sind **in der Wartezeit**. Ein Schritt in der Wartezeit hat noch niemanden zugewiesen (der Bereich zeigt an, wer *geplant* ist), wird in Vorganglisten, *Meine Vorgänge*, Gruppenwarteschlangen und dem Board nicht angezeigt und kann nicht über den Workflow bewegt werden: die Schaltflächen sind grau hinterlegt mit einem **?**, der die Schritte nennt, auf die er wartet. Sie können Anmerkungen dazu abgeben. In der Suche finden **Mehr → Zustand des Prozessschritts** Schritte nach Zustand, auch solche in der Wartezeit.

Wenn es an der Zeit für einen Schritt ist, wird die Person oder Gruppe, die ihn ausführt, *durch den Prozess* zugewiesen und erhält die E-Mail *Ihr Zugriff*. Die Schrittseite sagt *Teil des Prozesses … — Ablauf ansehen*.

### Erledigt, abgelehnt, eskaliert {#done-rejected-escalated}

Ein Schritt ist **erledigt**, wenn sein Vorgang mit einer Lösung gelöst wird, die **als erledigt gilt** (standardmäßig *Erledigt* und *Behoben*; Administrator:innen ändern dies in **Verwaltung → Entschließungen**). Die Schritte, die auf ihn warten, starten dann. Jede andere Lösung, wie z. B. *Wird nicht behoben*, **ablehnt** den Schritt. Ein Schritt mit einem Testfall ist erledigt, wenn der Test erfolgreich ist; seine Unteraufgabe wird dann als *Erledigt* gelöst.

Ein abgelehnter Schritt, ein fehlgeschlagener Test oder ein verpasstes Fälligkeitsdatum **eskaliert** den Prozess an seinen Initiator: der Prozess und der Schritt zeigen eine rote Banneranzeige, der Schritt ist in der Flussdarstellung rot, und der Initiator erhält die E-Mail *Prozess eskaliert*. Ein überfälliger Schritt bleibt bei seinem Zugewiesenen, der weitermachen kann.

Das **Prozess**-Panel im Prozessvorgang zeigt die Flussdarstellung mit dem Zustand jedes Schritts, wer ihn ausführt, sein Fälligkeitsdatum und die Eskalation. Versteckte Schritte, die Sie nicht sehen können, erscheinen als *Schritt 3: keine Zugriffsrechte*.

### Ändern eines laufenden Prozesses {#changing-a-running-process}

Nur der **Initiator** kann einen laufenden Prozess ändern, über das **⋯** Menü eines Schritts oder die Schaltflächen
unterhalb des Flusses (für andere sind sie grau und haben ein **?**):

- **Wiedereröffnen** eines eskalierten Schritts: der Vorgang eines abgelehnten Schritts wird erneut geöffnet;
- **Zuweisen** eines Schritts an einen anderen Benutzer oder eine Gruppe, auch während er wartet;
- **Überspringen** eines Schritts mit einem Grund: die Schritte, die auf ihn warten, gehen weiter, als wäre er abgeschlossen, und sein
  Vorgang wird geschlossen;
- **Frist ändern** oder sie entfernen; eine spätere Frist beendet eine überfällige Eskalation;
- **Schritt hinzufügen**, warten auf Schritte des Prozesses, für einen Benutzer, eine Gruppe, eine Projektrolle (sofort gelöst, wie am Anfang) oder den Initiator;
- **Prozess beenden**: offene Schritte und der Prozessvorgang werden mit *Won't Fix* geschlossen.

Wenn der Initiator deaktiviert ist, übernehmen die Projektadministratoren diese Aktionen und die
Eskalationsmails. Wenn jeder Schritt abgeschlossen oder übersprungen ist, ist der Prozess **abgeschlossen** und der
Initiator erhält die Mail *Prozess abgeschlossen*. Die Schritte und der Prozess können nicht in ein anderes
Projekt verschoben werden, ihren Typ ändern oder den Prozess verlassen.

### Export und Import {#export-and-import}

Eine Prozessdefinition kann in eine Datei geschrieben und wieder gelesen werden, um sie in einem Texteditor zu ändern, sie in der Versionskontrolle zu speichern oder sie in einem anderen Projekt oder einer anderen Installation zu verwenden. Die Datei ist YAML und enthält keine Datensätze: Schritte verweisen aufeinander über ihre **Schlüssel**, Personen und Gruppen über Benutzernamen und Gruppennamen, Testfälle über Namen.

Jeder Schritt hat einen **Schlüssel**, der neben seiner Zusammenfassung im Editor angezeigt wird: Kleinbuchstaben, Ziffern und `-`, maximal 50 Zeichen, eindeutig innerhalb der Definition. Lassen Sie ihn leer und BuggyWuggy erstellt einen aus der Zusammenfassung (*Vorbereiten des Laptops* wird `prepare-the-laptop`; ein zweiter wird `prepare-the-laptop-2`). Der Schlüssel bleibt bestehen, wenn sich die Zusammenfassung ändert, sodass ein Import weiß, dass ein Schritt geändert und nicht ersetzt wurde.

Im **⋯**-Menü einer Definition:

- **Export als YAML** lädt `<name>.process.yaml` herunter (Personen mit *Prozess-Ersteller* im Projekt, auch in einem archivierten Projekt);
- **Import über diese...** ersetzt die Schritte, Beschreibung und automatische Auflösung dieser Definition mit einer Datei; der Name bleibt;
- **Als Vorlage speichern** fügt die Definition in die [Bibliothek](#process-templates) hinzu (nur für Administratoren).

**Importieren...** neben **Neuer Prozess** erstellt eine neue Definition aus einer Datei. Im Importdialog können Sie eine Datei auswählen oder den YAML einfügen und auf **Überprüfen** klicken. Nichts ändert sich noch: der Dialog listet jedes Problem mit der Zeile in der Datei oder was der Import tun würde: Schritte, die hinzugefügt, entfernt und geändert werden (mit den Feldern, die sich ändern) und wie viele laufende Prozesse vorhanden sind; diese behalten ihre eigenen Schritte. **Importieren** (oder **Ersetzen**) wird erst nach einer erfolgreichen Überprüfung verfügbar.

Eine Datei aus einer anderen Installation benennt oft Personen, Gruppen, Rollen oder Testfälle, die hier nicht existieren, und der Import wird dann abgelehnt. Klicken Sie auf **Fehlende Benutzer, Gruppen und Rollen am Anfang anfragen**, um diese Schritte stattdessen in *zurückgegeben am Anfang* umzuwandeln; ein fehlender Testfall wird dann aus dem Schritt ausgelassen. Die Überprüfung listet auf, welche Schritte davon betroffen sind.

Die Datei:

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

| Feld | |
|---|---|
| `format`, `version` | Immer `buggywuggy-process` und `1`. |
| `name`, `description`, `autoResolve` | Wie im Editor. `name` wird nur für eine neue Definition verwendet und muss im Projekt frei sein. |
| `steps` | 1 bis 100 Schritte, in der Reihenfolge des Editors. |
| `key` | Optional; wird aus der Zusammenfassung erstellt, wenn sie weggelassen wird. |
| `summary`, `description` | Erforderlich und optional, Markdown. |
| `assignee` | `{ user: <username> }`, `{ group: <group name> }`, `{ role: <role name> }`, `initiator` oder `chosen-at-start`. |
| `after` | Die Schlüssel der Schritte, auf die gewartet wird; `[]` oder weggelassen: es startet sofort. |
| `duration` | Optional: `<n>h` oder `<n>d`; ein Tag sind 24 Stunden Kalenderzeit. |
| `test` | Optional: der Name eines Testfalls des Projekts. |
| `hidden` | `true` für einen versteckten Schritt; Standard `false`. |

Ein unbekanntes Feld (z. B. ein Tippfehler wie `afer`) ist ein Problem, nicht ignoriert. Aus Sicherheitsgründen lehnt BuggyWuggy Dateien ab, die größer als 1 MB sind, mehrere Dokumente enthalten, YAML-Anker und Aliase sowie Tags wie `!!java…`.

### Prozessvorlagen {#process-templates}

**Aus dem Template...** neben **Neuer Prozess** öffnet die **Bibliothek**: Beispiele, die mit
BuggyWuggy geliefert werden (*Neuer Mitarbeiter*, *Mitarbeiter verlässt*, *Release*, *Änderungsantrag*, *Kaufantrag*)
in der Sprache Ihres Profils, und die Vorlagen, die Ihre Administratoren hinzugefügt haben. Durch Auswahl einer Vorlage öffnet sich
das Importdialogfenster mit der Vorlage, damit Sie sie überprüfen und anpassen können, bevor Sie sie importieren. Die
Beispiele geben Schritte für *jemanden, der den Prozess startet*, zu einer Projektrolle (*Release* und *Änderungsantrag*: *Entwickler*, *Tester*, *Prozessbesitzer*; *Kaufantrag*: *Haushaltsverwalter*) oder
lassen sie *zur Startzeit ausgewählt* sein, sodass sie sofort in jedem Projekt funktionieren: eine Rolle, die noch niemand hat, wird zur Startzeit gefragt. *Neuer Mitarbeiter* und *Mitarbeiter verlässt* fragen zur Startzeit, da dies keine Standardrolle trifft. Rollen werden nach Namen gefunden: wenn Ihre Installation eine Rolle umbenannt hat, meldet die Prüfung dies. Nach dem Import steht die Definition eigenständig: spätere Änderungen an der Vorlage beeinflussen sie nicht.

Administratoren verwalten die Bibliothek in **Verwaltung → Prozessvorlagen**; siehe den
[Installationsleitfaden](installation.md#process-templates).

## Suche nach Vorgängen {#searching-for-issues}

Öffnen Sie **Vorgänge** in der oberen Leiste. Die Seite zeigt eine Liste von Vorgängen an und darüber die Suchbedingungen. Jeder Vorgang zeigt seine TaskWarrior *Urgency* an (siehe [TaskWarrior urgency](taskwarrior.md)). Jede Änderung wird sofort angewendet.

| Bedingung | |
|---|---|
| **Text** | Wörter, nach denen in der Zusammenfassung, Beschreibung und Anmerkungen gesucht werden. Jedes Wort muss vorkommen; Wörter übereinstimmen auch als Anfang eines längeren Wortes (`migr` findet *migration*). Ein Vorgangsschlüssel wie `BUG-12` findet diesen Vorgang. |
| **Projekt, Typ, Status, Priorität** | Wählen Sie einen oder mehrere Werte aus. Der Statusfilter umfasst benutzerdefinierte Status aus den ausgewählten Projekten oder aus allen Projekten, auf die Sie zugreifen können, wenn keine ausgewählt sind. Ein benutzerdefinierter Status wird mit dem Schlüssel seines Projekts gekennzeichnet. |
| **Zugewiesen an** | **Aktueller Nutzer** (wer auch immer die Suche durchführt), **Nicht zugewiesen** oder benannte Personen. |
| **Lösung** | **Ungelöst** (noch offene Arbeit), **Aufgelöst** oder jede. |
| **Labels** | Ein oder mehrere Labels; Vorgänge mit einem dieser Labels stimmen überein. |
| **Mehr** | **Gemeldet von**, **Zuständige Gruppe** (**In meinen Gruppen**, **Keine Gruppe** oder eine Ihrer Gruppen) und Datumsbereiche für **Geschaffen** und **Aktualisiert**. |

Innerhalb einer Bedingung sind die Werte Alternativen (Status *Offen* **oder** *Wiedereröffnet*). Verschiedene Bedingungen müssen alle übereinstimmen (Status … **und** Zugewiesener …).

**Sortieren nach** wählt die Reihenfolge: Relevanz (bei Textsuche), aktualisiert, erstellt, Schlüssel, Priorität, Status, Fälligkeitsdatum oder Urgency. Der Button neben ihm wechselt zwischen aufsteigend und absteigend.
**Klare Bedingungen** entfernt alle Bedingungen.

Die Suchbedingungen sind Teil der Seitenadresse, also können Sie eine Suche bookmarken oder den Link an einen Kollegen senden. Dieser wird die gleiche Suche sehen, begrenzt auf die Projekte, auf die er Zugriff hat.

Sie finden Vorgänge nur in Projekten, die Sie sehen können, und von den [beschränkten Vorgängen](#restricted-issues) nur die, die Sie sehen können.

## Das Board {#the-board}

Jedes Projekt hat ein **Kanban-Board**: öffnen Sie es mit **Board** in der Projektliste oder auf der Projektseite. Das Board zeigt die ungeklärten Vorgänge des Projekts sowie die Vorgänge, die in den letzten 14 Tagen aufgelöst wurden (der Administrator kann diese Zahl ändern), in **Säulen** an. Jede Säule zeigt die Vorgänge mit einem oder mehreren Status an, z. B. *To Do* (Offen, Wiedereröffnet), *In Progress* und *Done* (Aufgelöst, Geschlossen). Die Zahl neben dem Namen einer Säule gibt an, wie viele Vorgänge sich darin befinden; bewegen Sie den Mauszeiger über den Namen, um die zugehörigen Status anzuzeigen.

Eine Karte zeigt den Typ, die Kennung, die Zusammenfassung, die Priorität, den Zugewiesenen, das Epik und
[TaskWarrior urgency](taskwarrior.md) des Vorgangs an. Klicken Sie auf eine Karte, um den Vorgang zu öffnen.

**Swimlanes** teilen das Board in horizontale Lanes auf: **Keine**, oder eine Lane pro **Zugewiesen an**, **Epik** oder **Priorität**. Der Administrator legt fest, mit welcher Einstellung das Board startet; Ihre Wahl über dem Board wird in Ihrem Browser pro Projekt gespeichert. Unteraufgaben befinden sich in der Lane des Epiks ihres Elternteils, und ein Epik befindet sich in seiner eigenen Lane. Bei **Zugewiesen an**-Lanes hat jede Gruppenwarteschlange mit wartenden Vorgängen ihre eigene Lane (*Queue Support*); ein bearbeiteter Vorgang befindet sich in der Lane des Mitglieds, das ihn übernommen hat.

**Ziehen Sie eine Karte**, um sie zu ändern:

- **In eine andere Säule**: der Vorgang durchläuft den Workflow-Übergang zu einem Status der Säule, wie mit den Übergangsknöpfen auf der Vorgangsseite. Wenn mehrere Übergänge zu der Säule führen oder die Säule *Fertig* bedeutet, fragt BuggyWuggy, welchen Übergang und welche Lösung Sie verwenden sollen. Wenn kein Übergang von dem aktuellen Status des Vorgangs zu dieser Säule führt, geht die Karte zurück.
- **In eine andere Lane**: der Feldwert der Lane ändert sich: der Zugewiesene (zu *Unassigned* entfernt ihn und die Zugewiesene Gruppe; zu einer Gruppenwarteschlange legt den Vorgang in diese Warteschlange, ohne Zugewiesenen), das Epik (zu *Kein Epik* entfernt es), oder die Priorität. Nur Standardvorgänge können in ein anderes Epik verschoben werden; eine Unteraufgabe folgt ihrem Elternteil.
- **Nach oben oder unten**: die Reihenfolge der Vorgänge auf dem Board. Die Reihenfolge ist in jeder Lane und Säule gleich: ein Vorgang, den Sie an die Spitze von *To Do* setzen, bleibt oben, wenn er sich weiter bewegt.

Ein Ziehen kann alle drei Aktionen gleichzeitig ausführen. Jede Änderung erscheint in der **Geschichte** des Vorgangs, wie die gleiche Änderung, die auf der Vorgangsseite vorgenommen wird; eine neue Position in der Reihenfolge wird als *Rang: Höher rangiert* oder *Niedriger rangiert* angezeigt. Niemand wird per E-Mail über eine neue Reihenfolge informiert.

Sie können eine Karte auch mit der Tastatur verschieben: Wechseln Sie mit der Tab-Taste zu ihr, drücken Sie die Leertaste, bewegen Sie sie mit den Pfeiltasten und drücken Sie die Leertaste erneut (Escape abbrechen).

Sie benötigen die gleichen Genehmigungen wie für die gleiche Änderung auf der Vorgangsseite: *Übergang* für eine andere Säule, *Zuweisen* für einen anderen Zugewiesenen und *Bearbeiten* für ein anderes Epik, Priorität oder Ort. Ohne eine dieser Genehmigungen ist das Board schreibgeschützt. Vorgänge mit einem Status, der in keiner Säule enthalten ist, werden nicht angezeigt; das Board zeigt dann an, welche Status das sind.

Projektadministratoren legen die Säulen des Boards unter
[Projekteinstellungen → Board](#project-settings) fest.

### Custom statuses {#custom-statuses}

Under **Project settings → Board**, choose **Add status** to define a stage such as *In review*
or *Ready for testing*. Choose it in a column's **Statuses** field and save. You can put it in
its own column or share a column with other statuses.

The first custom status gives the project its own copy of the shared workflow scheme. Custom
statuses are unfinished and belong only to this project. They appear in its board settings,
issue transitions and the [issue search filter](#searching-for-issues). From a Done status,
reopen the issue before moving it to a custom status.

Removing a column leaves its statuses in the workflow. If you remove a custom status that
issues still use, choose a remaining unfinished status mapped to a column; those issues are
reassigned and the change is recorded in their history. To restore the default board, first
remove the custom statuses and save. The project keeps its own workflow scheme.

When an issue in a custom status [moves to another project](#moving-an-issue-to-another-project),
it takes the destination workflow's starting status.

## Gespeicherte Filter {#saved-filters}

Ein **Filter** ist eine gespeicherte Suche.

- **Eine Suche speichern**: Richten Sie die Bedingungen ein, wählen Sie **Filter speichern**, geben Sie einen Namen ein, wählen Sie
  wer ihn verwenden darf, und wählen Sie **Speichern**:
  - **Nur ich**
  - **Alle angemeldeten Benutzer**
  - **Mitglieder eines Projekts**: alle, die das ausgewählte Projekt sehen können.
- **Einen Filter verwenden**: Öffnen Sie das Menü **Filter**. Es listet *Meine Filter* und die Filter auf, die andere
  mit Ihnen geteilt haben.
- **Einen Filter ändern**: Öffnen Sie ihn und ändern Sie die Bedingungen. Der Titel zeigt *Geändert* an.
  - **Änderungen speichern** speichert die neuen Bedingungen in Ihrem Filter.
  - **Änderungen verwerfen** stellt die gespeicherten Bedingungen wieder her.
  - **Als... speichern** speichert die Bedingungen als neuen Filter. Dies funktioniert auch für Filter, die jemand
    anderer mit Ihnen geteilt hat.
- **Umbenennen, teilen oder löschen** Sie Ihren eigenen Filter mit dem Menü **⋯** neben seinem Titel.

Ein Filter mit **Zugewiesen an: Aktueller Benutzer** zeigt jedem Person ihre eigenen Vorgänge. Ein gemeinsamer Filter
wie *Meine offenen Vorgänge* funktioniert daher für alle.

## Exportieren und Drucken {#exporting-and-printing}

BuggyWuggy erstellt Berichte als **PDF** oder **ODT**. Ein PDF ist zum Drucken und Versenden geeignet; ein ODT öffnet sich in LibreOffice, Word und anderen Textverarbeitern, sodass Sie ihn vor dem Drucken bearbeiten können.

| Bericht | Wo | Was er enthält |
|---|---|---|
| **Testskript** | *Tests*-Registerkarte eines Projekts → **⋯** neben einem Testfall → **Testskript drucken** | Die Schritte mit leeren Feldern, um *Bestanden* oder *Nicht bestanden* anzukreuzen, Platz für Notizen und Felder für Tester, Datum, Umgebung und Unterschrift. Zum Ausfüllen auf Papier. |
| **Testbericht** | Ein Testlauf → **Exportieren** | Die Schritte des Laufs mit ihren Ergebnissen, Notizen und wer sie wann gesetzt hat. |
| **Testübersicht** | Ein Projekt → **Berichte** → **Testübersicht** | Alle Testläufe, optional eines Fix-Verzeichnisses oder eines Prozesses: Gesamtzahlen, das letzte Ergebnis pro Testfall und jeder Lauf. |
| **Vorgangliste** | **Vorgänge** → **Exportieren** | Die Vorgänge der aktuellen Suche, mit den Spalten, die Sie auswählen. |
| **Vorgang** | Ein Vorgang → **Exportieren** | Seine Felder, Beschreibung, Unteraufgaben, Links und Anmerkungen, und wenn Sie möchten, seine Historie. |
| **Zeitbericht** | Ein Projekt → **Berichte** → **Zeitbericht** | Stunden, die in einem Zeitraum gebucht wurden, pro Person, pro Vorgang und pro Tag oder Woche. |
| **Versionshinweise** | Ein Projekt → **Berichte** → **Versionshinweise** | Die Vorgänge eines Fix-Verzeichnisses, gruppiert nach Typ. |

Jeder Export öffnet ein Dialogfenster mit den Optionen des Berichts und:

- **Format**: PDF oder ODT.
- **PDF/A zur Archivierung**: ein PDF, das in vielen Jahren immer noch gleich aussieht; nur für
  PDF.

Ein Bericht enthält nur, was Sie in BuggyWuggy sehen können:

- Beschränkte Vorgänge, die Sie nicht sehen können, werden in jedem Bericht ausgelassen.
- **Kosten** im Zeitbericht sind nur für Haushaltsverwalter des Projekts sichtbar; für alle anderen
  ist die Option deaktiviert. Stunden sind für alle sichtbar.
- **Versionshinweise** lassen standardmäßig beschränkte Vorgänge aus (*Nur Vorgänge, die jeder sehen kann*), sodass
  Sie sie mit Kunden teilen können.

Jede Seite hat am oberen Rand das Logo und den Namen der Organisation und am unteren Rand, wer den
Bericht erstellt hat, wann, die Seitenzahl und dass er mit BuggyWuggy erstellt wurde.

Bilder in Beschreibungen und Anmerkungen werden eingefügt, wenn sie Anlagen des Vorgangs sind.
Sehr große Vorganglisten und Zeitberichte werden abgelehnt; verengen Sie die Suche oder den Zeitraum. Der
Administrator legt den Namen der Organisation, das Logo und die Papiergröße fest; siehe *Berichte* in der
[Installationsanleitung](installation.md#reports).

## Ihr Profil {#your-profile}

Wählen Sie **Profil** im Menü unter Ihrem Namen, um Folgendes zu ändern:

- Ihren **vollen Namen** und Ihre **E-Mail-Adresse**;
- Ihre **Sprache**: die Sprache der Web-Oberfläche und der E-Mails, die Sie erhalten. Lassen Sie das Feld leer, um die Sprache Ihres Browsers zu verwenden (die E-Mails verwenden dann die Standard-Sprache der Installation). Die Oberfläche wechselt sofort, sobald Sie die Änderung speichern;
- Ihre **Zeitzone** (wird für spätere Verwendung gespeichert; die Web-Oberfläche zeigt Zeiten in der Zeitzone Ihres Browsers an);
- Ihre **E-Mail-Benachrichtigungen**: siehe unten;
- Ihr **Passwort**: geben Sie das aktuelle und das neue Passwort (mindestens 12 Zeichen) zweimal ein. Sie bleiben in diesem Browser angemeldet; Ihre anderen Sitzungen werden abgemeldet.

Ihr Benutzername kann nicht geändert werden.

### API-Token {#api-tokens}

Skripte und andere Programme können BuggyWuggy über seine API mit einem **persönlichen API-Token** nutzen.
Auf Ihrem Profil unter **API-Token** wählen Sie **Neuer API-Token** und geben Sie ihm Folgendes:

- einen **Namen**, der beschreibt, wofür er verwendet wird, z. B. „Backup-Skript“;
- **Nur Lesen**: Der Token kann Dinge einsehen, aber nichts verändern (standardmäßig aktiviert);
- optional ein **Letztes Datum**; ohne ein Datum ist der Token bis zu Ihrem Entfernen gültig.

Der Token (er beginnt mit `bw_`) wird **einmal** angezeigt: kopieren Sie ihn sofort. BuggyWuggy speichert nur einen
Fingerprint davon, also kann er ihn nicht erneut anzeigen; wenn Sie ihn verlieren, entfernen Sie ihn und erstellen Sie einen neuen. Das
Programm sendet ihn mit jeder Anfrage als `Authorization: Bearer <token>`.

Ein Token funktioniert mit **Ihren** Rechten und benötigt weder ein Passwort noch einen zweiten Faktor, also behandeln Sie ihn so
sicher wie ein Passwort. **Entfernen** Sie einen Token, den Sie nicht mehr verwenden oder der möglicherweise geleakt ist: er funktioniert
sofort nicht mehr. Die Liste zeigt an, wann jeder Token zuletzt verwendet wurde. Das gemeinsam genutzte Demo-Konto
kann keine Token erstellen.

## E-Mail-Benachrichtigungen {#e-mail-notifications}

BuggyWuggy sendet Ihnen eine E-Mail, wenn sich etwas an einem Vorgang ändert, den Sie **beobachten**, **gemeldet** haben oder dem Sie **zugewiesen** sind: wenn er erstellt, geändert, zugewiesen, in einen anderen Status verschoben, mit Anmerkungen versehen oder eine Anlage erhält oder gelöscht wird. Wenn ein Vorgang einem anderen zugewiesen wird, erhält auch der vorherige Zugewiesene eine E-Mail. Während ein Vorgang in der Warteschlange einer [Gruppe](#assigning-to-a-group) wartet, erhalten alle Mitglieder der Gruppe dessen E-Mails; sobald jemand ihn übernimmt, erhält nur der Zugewiesene E-Mails. [Prozesse](#processes) senden ihre eigenen E-Mails: *An Ihre Reihe* wenn ein Schritt Ihnen zugewiesen wird, und *Prozess eskaliert* und *Prozess abgeschlossen* an den Initiator. Sie werden sofort gesendet.

- **Eine E-Mail pro Änderungsserie.** Wenn jemand innerhalb kurzer Zeit mehrere Änderungen an einem Vorgang vornimmt, beispielsweise ihn bearbeitet und dann kommentiert, erhalten Sie eine E-Mail mit allen Änderungen, etwa eine Minute nach der letzten Änderung.
- **Keine Benachrichtigungen über Ihre eigenen Änderungen**, es sei denn, Sie aktivieren *Auch über meine eigenen Änderungen* in Ihrem Profil.
- **Nur das, was Sie sehen dürfen.** Wenn Sie den Zugriff auf ein Projekt verlieren, erhalten Sie keine weiteren E-Mails über dessen Vorgänge.
- **E-Mails deaktivieren:** in Ihrem [Profil](#your-profile) deaktivieren Sie *E-Mail über Vorgänge senden*. Jede E-Mail enthält einen Link zu Ihrem Profil. Um E-Mails zu einem einzigen Vorgang zu stoppen, wählen Sie **Beobachten beenden** für diesen Vorgang.

E-Mails werden in der Sprache Ihres Profils gesendet. Administratoren können den Text der E-Mails ändern; siehe den [Installationsleitfaden](installation.md#mail-templates).

## Projekt-Einstellungen {#project-settings}

Projekt-Administratoren (standardmäßig die *Administratoren*-Rolle des Projekts) sehen auf der Projektseite einen **Projekt-Einstellungen**-Button. Die Einstellungen haben sechs Registerkarten; das Register **Budget** wird unter [Budgets und Kostensätze](#budgets-and-cost-rates) beschrieben.

**Details**: Name, Beschreibung, Projektleiter und **Standard-Zugewiesener** (auf wen neue Vorgänge zugewiesen werden, wenn der Melder niemanden auswählt: niemand oder der Projektleiter). BuggyWuggy-Administratoren können hier auch den Projekt-**Schlüssel** ändern (alte Vorgangs-Schlüssel funktionieren weiterhin), und das Projekt **archivieren**, **wiederherstellen** oder **löschen**:

- Ein archiviertes Projekt ist in der Projektliste verborgen (Administratoren können es mit *Archivierte Projekte anzeigen* einblenden) und ist schreibgeschützt: die Vorgänge können angesehen, aber nicht geändert oder kommentiert werden.
- Das Löschen eines Projekts löscht alle seine Vorgänge, Kommentare, Anlagen und Historie. Um dies zu bestätigen, müssen Sie den Projekt-Schlüssel eingeben.

**Komponenten**: Teile des Produkts, wie *Backend* oder *Dokumentation*. Eine Komponente kann einen Leiter und ihren eigenen Standard-Zugewiesenen haben: den Projekt-Standard, den Komponentenleiter, den Projektleiter oder niemanden. Das Löschen einer Komponente entfernt sie aus allen Vorgängen.

**Fassungen**: Produktfreigaben. Nutzen Sie die Pfeile, um ihre Reihenfolge zu ändern; diese Reihenfolge wird überall dort verwendet, wo Fassungen angeboten werden. Mit dem **⋯**-Menü können Sie eine Fassung bearbeiten, als freigegeben markieren, archivieren oder löschen (was sie aus allen Vorgängen entfernt).

**Menschen und Rollen**: Wer welche Rolle in diesem Projekt hat. Fügen Sie Gruppen (z. B. `users`) oder Einzelpersonen einer Rolle wie *Nutzer*, *Entwickler*, *Administratoren* oder *Haushaltsverwalter* hinzu. Jede Karte sagt, was die Rolle in diesem Projekt darf. Rollen, die niemand in diesem Projekt noch hat, sind unter **Weitere Rollen** zusammengeklappt. Änderungen werden sofort angewendet.

Um jemanden zum Haushaltsverwalter zu machen, ohne ihm die restlichen Einstellungen zu geben: Öffnen Sie **Weitere Rollen**, und auf der Karte *Haushaltsverwalter* wählen Sie ihn unter *Benutzer hinzufügen…*. *Testeur*, *Prüfer* und *Prozessbesitzer* funktionieren auf die gleiche Weise für Testfälle, eingeschränkte Vorgänge und Prozesse.

**Überprüfen Sie eine Person**, am unteren Ende des Registers, beantwortet *warum kann sie nicht…?*: wählen Sie eine Person und sehen Sie jede Berechtigung, die sie im Projekt hat, und woher sie kommt (*Rolle Entwickler, als Mitglied der Gruppe support*), oder welche Rollen eine Berechtigung vergeben würden, die sie nicht hat.

BuggyWuggy-Administratoren wählen hier auch die **Genehmigungsregelung** des Projekts; siehe [Genehmigungsregelungen](#permission-schemes).

**Board**: die Spalten des Projekts [Board](#the-board). Ein Projekt beginnt mit dem Standard-Board des BuggyWuggy-Administrators. Geben Sie jedem Spalten einen Namen und die Status, die sie anzeigt, und nutzen Sie die Pfeile, um ihre Reihenfolge zu ändern; ein Status kann nur in einer Spalte sein, und Status, die in keiner Spalte sind, werden unter den Spalten aufgelistet, da ihre Vorgänge nicht angezeigt werden. Wählen Sie auch die Schwimmlanen, mit denen das Board beginnt, und wie viele Tage aufgelöste Vorgänge auf ihm bleiben (0: sie verlassen das Board sofort). **Speichern** gibt dem Projekt diese Spalten: Änderungen am Standard-Board gelten dann nicht mehr für ihn. **Standard-Board verwenden** rückgängig macht das.

## Berechtigungen: Warum kann ich nicht…? {#permissions-why-cant-i}

Was Sie tun können, hängt von Ihrer Rolle in jedem Projekt ab. Die meisten Buttons für Dinge, die Sie nicht tun können, werden nicht angezeigt; einige, wie **Bewegung**, werden grau dargestellt mit einem **?**, das erklärt, warum. Mit den Standard-Einstellungen:

| Sie möchten… | Wer kann |
|---|---|
| Ein Projekt und seine Vorgänge sehen, Vorgänge erstellen, Anmerkungen abgeben, Dateien anhängen, Ihre eigenen Anlagen löschen | Jeder in der Projektrolle *Users* (standardmäßig alle Benutzer) |
| Vorgänge bearbeiten, zuweisen, übergreifen und verknüpfen; Vorgängen zugewiesen werden; Beobachter verwalten | *Entwickler* und *Administratoren* des Projekts |
| Einen Vorgang aus der Warteschlange einer Gruppe entnehmen | Mitglieder dieser Gruppe, die Vorgängen im Projekt zugewiesen werden können |
| Jeden beschränkten Vorgang sehen; Vorgänge beschränken und ihre Zuschauer wählen | *Administratoren* und *Audits* des Projekts (Berechtigung *Beschränkte Vorgänge ansehen*) |
| Testfälle erstellen, ändern, archivieren und löschen | *Administratoren* und *Tester* des Projekts (Berechtigung *Testfallersteller*) |
| Einen Test durchführen | Jeder, der Vorgänge im Projekt erstellen kann |
| Testergebnisse aufzeichnen | Der zugewiesene und der Melder des Testlaufs sowie diejenigen, die Vorgänge bearbeiten können |
| Prozessdefinitionen erstellen, ändern, archivieren und löschen | *Administratoren* und *Prozessbesitzer* des Projekts (Berechtigung *Prozessersteller*) |
| Einen Prozess starten | Jeder, der Vorgänge im Projekt erstellen kann |
| Einen Prozess erneut öffnen, neu zuweisen, Schritte überspringen oder hinzufügen, Fristen ändern, einen Prozess stoppen | Sein Initiator (die Projektadministratoren, wenn der Initiator deaktiviert ist) |
| Vorgänge löschen; Vorgänge in ein anderes Projekt bewegen (wo Sie Vorgänge erstellen können); Kommentare und Anlagen anderer Personen bearbeiten oder löschen; Projekt-Einstellungen ändern | *Administratoren* des Projekts |
| Budgets, Kostensätze und *Erforderliche Zeit* sehen und festlegen; die Zeit eines beliebigen Kommentars korrigieren | *Administratoren* und *Haushaltsverwalter* des Projekts (Berechtigung *Haushaltsverwalter*) |
| Projekte erstellen; Projekte archivieren, löschen oder erneut einrichten; Benutzer, Gruppen, Projektrollen und Genehmigungsregelungen verwalten | BuggyWuggy-Administratoren |

Wenn Sie in einem Projekt mehr tun möchten, bitten Sie einen Projektadministrator, Sie der Rolle hinzuzufügen, die dies ermöglicht; der **?** neben einem grau dargestellten Button nennt diese Rollen. Ein Projektadministrator kann genau sehen, was Sie tun können, mit **Überprüfe eine Person** unter *Projekteinstellungen → Personen und Rollen*.

Ein Projekt oder Vorgang, zu dem Sie keinen Zugriff haben, sieht genauso aus wie einer, der nicht existiert (*Nicht gefunden*). Dies ist absichtlich: Es verrät nicht, was existiert.

### Genehmigungsregelungen {#permission-schemes}

Die Tabelle oben beschreibt die Standard-Einstellungen. Was Sie in einem Projekt tun können, wird in drei Schritten entschieden:

1. **Das Projekt verwendet eine Genehmigungsregelung.** Jedes Projekt hat genau eine; neue Projekte erhalten die Standard-Regelung. Ein BuggyWuggy-Systemadministrator wählt sie aus.
2. **Die Regelung gibt jeder Genehmigung an Inhaber**, meist Rollen: *Haushaltsverwalter* geht an die Rolle *Haushaltsverwalter*. Die Regelung ist für jedes Projekt, das sie verwendet, gleich.
3. **Das Projekt stellt Personen in Rollen.** Ein Projektadministrator fügt Personen oder Gruppen unter *Projekteinstellungen → Personen und Rollen* den Rollen ihres Projekts hinzu.

Also ist eine Regelung mit Projekten verknüpft, nie direkt mit einer Person oder Gruppe: jemand, der in einem Projekt ein Haushaltsverwalter ist, ist es in einem anderen nicht, es sei denn, er hat dort diese Rolle ebenfalls. Eine Regelung kann eine Genehmigung direkt an eine Gruppe oder einen Benutzer geben, dies gilt dann aber in **jedem** Projekt mit dieser Regelung; Rollen sind die übliche Methode.

Die **globalen Genehmigungen** sind getrennt: *BuggyWuggy verwalten*, *Projekte erstellen* und *Benutzer durchsuchen* gehen an Gruppen unter **Verwaltung → Globale Genehmigungen** und gelten für alle von BuggyWuggy, nicht pro Projekt.

BuggyWuggy-Systemadministratoren verwalten die Regelungen und Rollen:

- **Verwaltung → Genehmigungsregelungen** listet die Regelungen und die Projekte auf, die sie verwenden. Öffnen Sie eine, um eine Tabelle aller Projektpflichten gegen die Rollen anzuzeigen; klicken Sie auf ein Kästchen, um eine Genehmigung zu erteilen, und auf ein Kästchen, um sie zu entziehen. Die Änderung gilt sofort für jedes Projekt, das die Regelung verwendet. Neben Rollen kann eine Genehmigung an *Projektleiter*, an *jeden angemeldeten Benutzer* oder (mit **Säule anzeigen**) an eine Gruppe oder einen einzelnen Benutzer gegeben werden.
- **Neue Regelung** startet leer; **Kopieren** beginnt von einer bestehenden, für Projekte, die andere Regeln benötigen. Wählen Sie die Regelung eines Projekts unter *Projekteinstellungen → Personen und Rollen* aus. **Als Standard festlegen** gibt diesem neuen Projekt diese Regelung. Eine Regelung kann nicht gelöscht werden, solange sie der Standard ist oder Projekte sie verwenden.
- Mindestens ein Inhaber von *Projekt verwalten* muss in jeder Regelung verbleiben; BuggyWuggy lehnt eine Änderung ab, die alle ausgeschlossen würde. BuggyWuggy-Systemadministratoren können immer die Einstellungen jedes Projekts ändern.
- **Verwaltung → Projektrollen** listet die Rollen auf, die in jedem Projekt existieren: erstellen, umbenennen, beschreiben und löschen Sie sie. Das Löschen einer Rolle entfernt ihre Mitglieder in jedem Projekt und ihre Genehmigungen in jeder Regelung. *Administratoren* können nicht umbenannt oder gelöscht werden, da neue Projekte sie ihrem Projektleiter geben. Eine Rolle, die Prozessdefinitionen Schritte zuweisen, kann nicht gelöscht werden; die Nachrichtenamen nennen diese Definitionen.
- Jede Regelung und Rolle zeigt an, wer sie zuletzt geändert hat und wann.

## Feedback an die Entwickler senden {#sending-feedback-to-the-developers}

**Hilfe → Feedback senden** sendet ein Kompliment, einen Fehlerbericht oder eine Funktionswünsche direkt an die
BuggyWuggy-Entwickler (feedback@buggywuggy.org). Dies ist eine Dankesbotschaft an Organisationen, die
BuggyWuggy mit einer jährlichen Spende unterstützen: solange Ihre Installation einen gültigen Spenden-Code hat,
kann jeder Benutzer Feedback senden. Ohne einen Code wird das Formular angezeigt, aber deaktiviert, mit dem Grund.
Fehler und Wünsche können immer öffentlich im Quellcode-Repository gemeldet werden (siehe
**Hilfe → Über BuggyWuggy**).

Wählen Sie die Art des Feedbacks, schreiben Sie ein Betreff und eine Nachricht (mit
[Markdown](#formatting-text-with-markdown)), und wählen Sie **Feedback senden**. Die E-Mail enthält
Ihr Name, Benutzername und E-Mail-Adresse, damit die Entwickler Sie direkt antworten können, die
Adresse und Version dieser BuggyWuggy, und die Spende Ihrer Organisation.

Die Entwickler können nicht versprechen, innerhalb eines Tages zu reagieren, aber Feedback von Spendern kommt an die Spitze
ihrer To-Do-Liste. Wenn diese BuggyWuggy noch keine E-Mails senden kann, zeigt die Seite die E-Mail an, um sie mit Ihrem eigenen E-Mail-Programm zu senden.

## Support und Schulung {#support-and-training}

**Hilfe → Support und Schulung** wendet sich an Coderial BV, das kommerzielle Unternehmen hinter BuggyWuggy, um bezahlte Dienstleistungen (Installation, Upgrade, Migration, Konfiguration von BuggyWuggy) oder Schulungen (für Benutzer oder Administratoren, online oder vor Ort) zu beantragen. Jeder Nutzer kann sich daraufhin bewerben, unabhängig davon, ob seine Organisation spendet oder nicht: Spenden und bezahlte Dienstleistungen sind getrennt.

Wählen Sie *Serviceanfrage* oder *Schulungsanfrage*, geben Sie ein Betreff- und eine Nachricht ein (mit
[Markdown](#formatting-text-with-markdown)); Organisation und Telefonnummer sind optional. Die E-Mail wird an sales@coderial.com gesendet, mit Ihrem Namen, Benutzernamen und E-Mail-Adresse, damit Coderial Sie direkt beantworten kann, sowie die Adresse und Version dieses BuggyWuggys. Wenn dieser BuggyWuggy noch keine E-Mails senden kann, zeigt die Seite die E-Mail an, um sie mit Ihrem eigenen E-Mail-Programm zu senden.

## Nicht verfügbar noch {#not-available-yet}

Diese Funktionen sind geplant, sind aber in der aktuellen Version nicht verfügbar:

- Scrum-Boards mit Sprints und einem Rückstau, Dashboards und Berichte
- Ein Textabfragesprache wie Jira's JQL
