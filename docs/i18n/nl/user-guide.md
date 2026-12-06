<!-- source: user-guide.md 3df722c5cee389322e46abd3e2fc6c5418106c0c machine -->
# BuggyWuggy Gebruikershandleiding {#buggywuggy-user-guide}

BuggyWuggy is een issue tracker: een plek waar een team bugs, taken en andere werkzaamheden registreert, bespreekt en volgt. Als je al ervaring hebt met Jira, zal veel van dit je bekend voorkomen.

> BuggyWuggy is in vroege ontwikkeling. Deze handleiding beschrijft wat vandaag werkt. Features die nog niet beschikbaar zijn, staan aan het einde van deze handleiding.

## Inhoud {#contents}

1. [Concepten](#concepts)
2. [Inloggen en uitloggen](#logging-in-and-out)
3. [Rondkijken](#finding-your-way-around)
4. [Projecten](#projects)
5. [Een issue aanmaken](#creating-an-issue)
6. [De issue-pagina](#the-issue-page)
7. [Een issue verwerken](#working-on-an-issue)
8. [Sub-taken en epics](#sub-tasks-and-epics)
9. [Reacties](#comments)
10. [Tijdregistratie](#time-tracking)
11. [Tekst opmaken met Markdown](#formatting-text-with-markdown)
12. [Bijlagen](#attachments)
13. [Issues koppelen](#linking-issues)
14. [Issues volgen](#watching-issues)
15. [Afgeschermd issues](#restricted-issues)
16. [Tests](#tests)
17. [Processen](#processes)
18. [Issues zoeken](#searching-for-issues)
19. [Het bord](#the-board)
20. [Opgeslagen filters](#saved-filters)
21. [Exporteren en afdrukken](#exporting-and-printing)
22. [Je profiel](#your-profile)
23. [E-mailmeldingen](#e-mail-notifications)
24. [Projectinstellingen](#project-settings)
25. [Rechten: waarom kan ik… niet?](#permissions-why-cant-i)
26. [Feedback sturen naar de ontwikkelaars](#sending-feedback-to-the-developers)
27. [Niet beschikbaar nog](#not-available-yet)

## Concepten {#concepts}

| Term | Betekenis |
|---|---|
| **Project** | Een verzameling issues, bijvoorbeeld één product of team. Elk project heeft een korte **sleutel**, zoals `BUG`. |
| **Issue** | Één stuk werk: een bug, een taak, een verhaal… Elke issue heeft een **sleutel** gemaakt van de project sleutel en een nummer, bijvoorbeeld `BUG-12`. |
| **Issue type** | Het type issue: **Epic**, **Story**, **Feature** (een nieuwe functionaliteit of verbetering), **Task**, **Bug** of **Sub-task**. |
| **Status** | Waar de issue zich in zijn leven bevindt: **Open**, **In Progress**, **Reopened**, **Resolved** of **Closed**. |
| **Resolution** | *Waarom* een issue afgerond is: **Fixed**, **Won't Fix**, **Duplicate**, **Cannot Reproduce** of **Done**. Een issue zonder oplossing is *niet opgelost*. |
| **Priority** | Hoe belangrijk de issue is: **Highest**, **High**, **Medium** (de standaard), **Low**, **Lowest**. |
| **Assignee** | De persoon die werkt aan de issue. |
| **Reporter** | De persoon die de issue heeft gemeld (meestal wie het heeft aangemaakt). |
| **Watcher** | Iemand die een issue volgt. |
| **Project role** | Een rol zoals *Developers* of *Budget managers*. De rollen zijn hetzelfde in elk project, maar wie een rol heeft is per project ingesteld. |
| **Permission scheme** | Zegt per recht welke rollen (of groepen, gebruikers…) het hebben. Een schema behoort tot een **project**, niet tot een persoon: elk project gebruikt één schema, en meerdere projecten kunnen het delen. |
| **Labels, components, versions** | Optionele manieren om issues te groeperen. Labels zijn vrije woorden; components (delen van het product) en versies worden per project gedefinieerd door de beheerders. |

## Inloggen en uitloggen {#logging-in-and-out}

Open BuggyWuggy in je browser en log in met de gebruikersnaam en wachtwoord die je beheerder
je gaf. Als je probeert een pagina te openen terwijl je niet ingelogd bent, word je direct
naar die pagina gestuurd nadat je bent ingelogd.

Om uit te loggen, klik op je naam in de rechterbovenhoek en kies **Uitloggen**. Een inlogsessie
blijft geldig voor een aantal uren inactiviteit (standaard 8 uur); daarna word je opnieuw gevraagd
om in te loggen.

Na een aantal mislukte inlogpogingen, is het inloggen tijdelijk geblokkeerd. Wacht 15 minuten of
vraag je beheerder om je wachtwoord te resetten.

### Tweestapsverificatie {#two-factor-login}

Je beheerder kan BuggyWuggy instellen om een tweede factor te vragen: na je wachtwoord, een 6-cijferige
code van een authenticatorapp op je telefoon, zoals Aegis, FreeOTP, Google Authenticator of
Microsoft Authenticator.

De eerste keer toont BuggyWuggy een wizard:

1. **Scan**: scan de QR-code met de app. Als je dat niet kan, typ dan de sleutel eronder in de app.
2. **Controleren**: typ de code die de app nu toont voor BuggyWuggy.
3. **Herstelcodes**: bewaar de 10 herstelcodes (**Kopiëren** of **Downloaden**) ergens veilig,
   niet op je telefoon. Elke code logt je één keer in als je geen telefoon hebt. Ze worden
   alleen deze keer getoond.

Daarna vraagt elke login om de huidige code van de app. In plaats daarvan kun je een
herstelcode invoeren; BuggyWuggy vertelt je dan hoeveel je er nog hebt. Verloren telefoon of
gebruikte herstelcodes? Vraag je beheerder om je tweestapsverificatie opnieuw in te stellen: je gaat
dan opnieuw door de wizard bij de volgende login.

## Je weg vinden {#finding-your-way-around}

De balk bovenaan elke pagina bevat:

- **BuggyWuggy** (het logo): terug naar de startpagina.
- **Projecten**: alle projecten die je kunt zien.
- **Issues**: de zoekpagina, geopend met de issues die aan je zijn toegewezen en nog niet zijn opgelost.
- **Het zoekveld**: typ een issue-sleutel zoals `BUG-12` en druk op Enter om die issue direct te openen. Typ iets anders om het te zoeken.
- **Beheer**: alleen voor BuggyWuggy-beheerders; zie de
  [Installatiegids](installation.md#administration).
- **Help**: deze gebruikersgids, de beheerdersgids (voor beheerders), de licentie van
  BuggyWuggy (de GNU AGPL) en **Over BuggyWuggy**: de versie, waar je de broncode kunt krijgen, en of deze installatie het project ondersteunt, en
  [**Feedback versturen**](#sending-feedback-to-the-developers) en
  [**Support en training**](#support-and-training). Elke link opent in een nieuw tabblad. Het
  zoekveld bovenaan (druk op **/** om er direct naar te gaan) toont de secties die
  alle woorden bevatten die je typt en markeert elke voorkomende tekst; **Enter**
  en **Shift+Enter** gaan naar de volgende en vorige.
- **Jouw naam**: het menu met **Profiel** en **Uitloggen**.

Elk issue en elke zoekopdracht heeft zijn eigen adres (URL). Je kunt het als bladwijzer opslaan of het naar een collega sturen.

## Projecten {#projects}

**Projecten** toont de projecten waar je toegang toe hebt. Gebruik het zoekveld om een project te vinden op basis van
naam of sleutel, en klik op een project om het te openen. **Bord**, rechts van elk project, opent zijn
[Bord](#the-board).

Een projectpagina toont de naam, sleutel, projectleider en omschrijving van het project, en de issues van het project, met de
meest recent bijgewerkte eerst. Vanaf hier kun je:

- **Issue aanmaken**: een nieuw issue aanmaken in dit project.
- **Bord**: het [Bord](#the-board) van het project openen.
- **Issues zoeken**: de zoekpagina voor dit project openen, met de onopgeloste issues.
- **Projectinstellingen**: alleen beschikbaar voor projectbeheerders; zie [Projectinstellingen](#project-settings).

### Project aanmaken {#creating-a-project}

Als je toegestaan wordt projecten aan te maken (standaard alleen beheerders), heeft de **Projecten**-pagina een **Project aanmaken**-knop. Vul in:

- **Naam**: bijvoorbeeld *Customer Portal*.
- **Sleutel**: 2–10 tekens; begint met een letter, gevolgd door letters, cijfers of `_`. BuggyWuggy stelt een sleutel voor op basis van de naam (*Customer Portal* → `CP`), die je kunt wijzigen. De sleutel wordt onderdeel van elke issue-sleutel, dus houd het kort.
- **Omschrijving** (optioneel).

Je wordt de projectleider.

## Een issue aanmaken {#creating-an-issue}

Kies **Aanmaken** op een projectpagina. Vul in:

| Veld | |
|---|---|
| **Type** | Vereist. Taak is vooraf geselecteerd. |
| **Epic** | Voor een verhaal, functie, taak of fout: het epic waartoe het behoort. Optioneel; het kan ook later worden ingesteld ([Type of parent wijzigen](#changing-the-type-or-parent)). |
| **Samenvatting** | Vereist. Een regel die zegt wat het issue over is. |
| **Omschrijving** | Details: stappen om na te reconstrueren, verwachte en werkelijke gedrag, achtergrond. |
| **Prioriteit** | Midden tenzij je anders kiest. |
| **Toegewezen aan** | Alleen zichtbaar als je issues kunt toewijzen. Leeg laten om het issue ontoegewezen te laten blijven. |
| **Labels** | Vrije woorden zonder spaties. Druk op Enter, spatie of komma na elk label. |
| **Componenten**, **Opgelost in versies** | Alleen zichtbaar als het project ze heeft. |
| **Vervaldatum** | Optioneel. |

Kies **Aanmaken**. Het nieuwe issue wordt geopend, met status **Open**. Jij en de melder volgen het automatisch.

## De issuepagina {#the-issue-page}

Een issuepagina toont:

- **Breadcrumbs** bovenaan: project, het bovenliggende issue (voor subtaken en issues in een epic),
  en de issuekey.
- De **samenvatting** als titel.
- **Actieknoppen**: Bewerken, workflowstappen zoals *Start Progress*, Volgen, Verplaatsen, en meer.
  De meeste knoppen worden alleen getoond als je ze kunt gebruiken. **Verplaatsen** wordt altijd getoond; als het niet
  kan worden gebruikt is het grijs, en de **?** ernaast legt uit waarom.
- **Omschrijving**.
- **Subtaken** of **Issues in deze epic**, als er welke zijn.
- **Bijlagen**.
- **Gekoppelde issues**.
- **Externe links**, zoals de pull requests die naar een geïmporteerde issue verwijzen.
- **Reacties** en **Geschiedenis** tabs.
- Rechts, de **details**: status en oplossing, type, prioriteit, toegewezene, melder,
  labels, componenten, versies, vervaldatum, de TaskWarrior *urgency* (klik erop om te zien hoe het wordt
  berekend, zie [TaskWarrior urgency](taskwarrior.md)), en wanneer de issue is aangemaakt, voor het laatst bijgewerkt en
  opgelost. Voor een issue die is geïmporteerd vanuit een ander tracker, *Geïmporteerd van* toont waar
  het vandaan komt, zoals `forgejo/website#12`, met een link naar het origineel.

De **Geschiedenis** tab toont elke wijziging die ooit is gemaakt aan de issue: wie welk veld heeft gewijzigd, wanneer,
vanaf wat en naar wat (oude waarde → nieuwe waarde). Dit omvat statuswijzigingen, links en bijlagen.
Voor labels, componenten en versies toont het de toegevoegde waarden (**+**, groen) en verwijderde
waarden (**−**, rood). Gekoppelde issues, het bovenliggende issue en links naar andere trackers kunnen worden geklikt; lange teksten
zoals omschrijvingen worden na een paar regels afgekapt, met **Meer tonen** om alles te lezen.
Geschiedenis kan niet worden bewerkt.

Issuekeys blijven werken als de projectkey verandert: `OLD-12` leidt dan naar `NEW-12`.

**Geïmporteerde issues** behouden hun oorspronkelijke auteur en datums, en hun geschiedenis vanuit de andere
tracker. Ze krijgen een nieuw nummer in het project; het oorspronkelijke nummer wordt getoond als *Geïmporteerd van*
en in de geschiedenis. Personen die geen account hebben in BuggyWuggy worden getoond met hun naam, vanuit een
*placeholder* account dat niet kan inloggen. Subissues van GitHub worden subtaken (één niveau diep) of *relateert tot* links.

## Werken aan een issue {#working-on-an-issue}

### Bewerken {#editing}

Kies **Bewerken** om de samenvatting, omschrijving, prioriteit, labels, componenten, beïnvloede
versies, vaste versies en vervaldatum te wijzigen. Kies **Opslaan**. Alleen de velden die je daadwerkelijk hebt gewijzigd worden
opgeslagen en vastgelegd in de geschiedenis.

Als iemand anders het issue heeft gewijzigd terwijl jij het aan het bewerken was, wordt jouw wijziging niet opgeslagen. Je ziet
de boodschap *Gewijzigd door iemand anders*, en de pagina toont de nieuwste versie. Wijzig je wijziging
opnieuw. Op deze manier overschrijft niemand per ongeluk iemands werk.

### Toewijzen {#assigning}

Als je mag toewijzen, is het veld **Toegewezen aan** rechts een dropdown. Typ een deel van een
naam om te zoeken, en kies een persoon of **Niet toegewezen**. De wijziging wordt direct opgeslagen. Alleen
mensen die mag werken aan issues in het project (standaard de *Ontwikkelaars* en *Beheerders*
van het project) kunnen toegewezen worden.

### Toewijzen aan een groep {#assigning-to-a-group}

Een issue kan ook worden toegewezen aan een **groep**, zoals *Support* of *Second line*, wanneer het nog niet belangrijk is wie het oppakt. De issue wacht dan in de groep's **wachtrij** tot een van de leden het oppakt. Kies de groep in het veld **Toegewezen groep** aan de rechterkant, of wanneer je de issue aanmaakt. Alleen groepen met minstens één lid dat in het project issues kan worden toegewezen, kunnen worden gekozen, en je moet dezelfde rechten hebben als voor het toewijzen.

Een issue met een groep is in één van drie toestanden:

| Toegewezene | Toegewezen groep | Betekenis |
|---|---|---|
| een persoon | — | Een gewone toegewezen issue. |
| — | een groep | In de wachtrij: elk lid van de groep ziet het onder **Wachtend in mijn groepen** en krijgt de e-mails over het. |
| een persoon | een groep | Oppgenomen: dat lid werkt eraan; de groep blijft staan, dus het kan terug naar de wachtrij. |

- **Oppakken** (onder de velden aan de rechterkant) maakt jou de toegewezene. Je kunt een issue oppakken wanneer je lid bent van de groep *en* in het project issues kan worden toegewezen. Anders is de knop grijsgeworden, met een **?** die uitlegt waarom.
- **Terug naar *groep*** (Loslaten) verwijdert de toegewezene, dus de issue wacht weer in de wachtrij. De toegewezene kan dit doen, en iedereen die issues kan toewijzen.
- Oppakken en Loslaten verschijnen in de issue's **Geschiedenis**, net zoals elke wijziging van de toegewezene.
- **Mijn issues** (de **Issues** link bovenaan) toont de issues *Wachtend in mijn groepen* onder jouw eigen issues. **Filters** heeft dezelfde zoekfunctie als een snelkoppeling.
- Wanneer een groep wordt verwijderd, verlaten de issues de wachtrij (met een inschrijving in de geschiedenis); een issue die een lid al had oppgenomen blijft bij dat lid. Een lid dat de groep verlaat, houdt de issues die het had oppgenomen.
- Wanneer een issue naar een ander project gaat waar niemand in de groep issues kan worden toegewezen, verlaat het de groep's wachtrij; het dialoogvenster voor het verplaatsen vertelt je dit vooraf.

### Doorlopen van de workflow {#moving-through-the-workflow}

De workflow-knoppen verplaatsen het issue naar een ander status:

| Knop | Van | Naar |
|---|---|---|
| **Start Progress** | Open, Reopened | In Progress |
| **Stop Progress** | In Progress | Open |
| **Resolve Issue** | Open, In Progress, Reopened | Resolved |
| **Close Issue** | Open, In Progress, Reopened, Resolved | Closed |
| **Reopen Issue** | Resolved, Closed | Reopened |

Wanneer je een issue oplost of sluit, vraagt BuggyWuggy om de **oplossing** (Done is
vooraf geselecteerd). Wanneer een issue opnieuw wordt geopend, wordt de oplossing gewist, dus het wordt opnieuw onopgelost beschouwd.
Opgeloste issues worden in lijsten met issues getoond met hun sleutel doorgekruist.

### Verplaatsen van een issue naar een ander project {#moving-an-issue-to-another-project}

Kies **Verplaatsen** om een issue naar een ander project te nemen, bijvoorbeeld wanneer het in het
verkeerde project is gemeld. Kies het project; het dialoogvenster laat zien wat verandert op de
weg, en **Verplaatsen** verplaatst de issue.

- De issue krijgt een **nieuw sleutel** in het andere project (`BUG-12` wordt bijvoorbeeld `SUP-48`). Het behoudt
  zijn reacties, bijlagen, geschiedenis, koppelingen, volgers, melder en prioriteit. Gedeelde statussen
  blijven hetzelfde. Een [aangepaste status](#custom-statuses) behoort tot het bronproject, dus de issue
  neemt de beginstatus van het doelwerkstroom (meestal *Open*). Het dialoogvenster toont een voorbeeld
  van de verandering, en de geschiedenis van de issue registreert het.
- In zijn oude plek blijft een **gesloten issue met het oude sleutel**, dezelfde samenvatting en oplossing
  *Verplaatst*. Het heeft een reactie *Verplaatst naar SUP-48.*, een *verplaatst naar* koppeling, en een
  melding bovenaan, zodat oude koppelingen en bladwijzers nog steeds naar de issue leiden. Deze issue
  is voor altijd gesloten: het kan niet opnieuw worden geopend of zelf worden verplaatst. *Verplaatst*
  wordt niet aangeboden als oplossing wanneer je een issue zelf oplost.
- **Componenten en versies** worden behouden wanneer het andere project er een heeft met dezelfde naam;
  anders worden ze verwijderd. De **toegewezene** blijft behouden wanneer ze in het andere project
  issues kunnen worden toegewezen; anders wordt de issue ontoegewezene. Een issue in een **epic**
  verlaat de epic.
- De volgers van de issue krijgen een melding over de verplaatsing.
- Voor een issue die **via e-mail** is binnengekomen, antwoorden via e-mail gaan nu via de postvakken
  van het nieuwe project; wanneer dat project geen postvak heeft, blijven ze via het oude postvak. Antwoorden
  op oudere e-mails, met het oude sleutel in hun onderwerp, bereiken nog steeds de issue. Het dialoogvenster
  zegt welk postvak wordt gebruikt.

Niet elke issue kan worden verplaatst. De knop **Verplaatsen** is dan grijs; klik op de **?** naast
het om te zien waarom, of klik op de knop om hier te komen:

- Een issue die **al is verplaatst** (de gesloten issue met het oude sleutel) kan niet worden verplaatst.
- **Epics** kunnen niet worden verplaatst, noch **sub-taken**, noch issues die **sub-taken hebben**: een
  ouder en zijn kinderen zijn altijd in hetzelfde project.
- Je moet het recht hebben om **issues te verwijderen** in het project waar de issue in zit (standaard
  *Beheerders* van het project), en om **issues te maken** in het project waar het heen gaat. Alleen
  dergelijke projecten worden aangeboden.
- Issues in een **archief** project kunnen niet worden verplaatst, en archiefprojecten worden niet aangeboden.

### Verwijderen {#deleting}

Als je mag verwijderen, heeft het **⋯**-menu naast de actieknoppen **Verwijderen**. Verwijderen kan niet ongedaan worden:

- Verwijderen van een issue verwijdert ook zijn sub-taken.
- Verwijderen van een epic houdt de issues erin; ze behoren gewoon niet meer tot een epic.

## Sub-taken en epics {#sub-tasks-and-epics}

Issues kunnen worden georganiseerd in drie niveaus:

```
Epic                  – a large piece of work
 └── Story, Feature, Task, Bug – a standard issue
      └── Sub-task    – a small step of a standard issue
```

- Op een **standaard issue**, kies **Subtaak aanmaken** om de werkzaamheden in stappen op te delen.
- Op een **epic**, kies **Issue aan epic toevoegen** om een verhaal, functie, taak of fout in te maken.

De kinderen worden op de pagina van de ouder weergegeven met hun status, en de ouder wordt weergegeven in
de broodkruimels van elk kind.

Wanneer je een verhaal, functie, taak of fout maakt met **Issue aanmaken**, kun je direct de
**Epic** ervan kiezen.

### Het type of ouder wijzigen {#changing-the-type-or-parent}

Een issue die oorspronkelijk een subtaak had moeten zijn, of die in een epic had moeten staan, kan later worden gecorrigeerd. Kies **Type of ouder** op de issue (of de potloodpunt naast het type, of het kleine boomicoon op het kaartje op het bord). Het dialoogvenster toont het **Type**, en onder dat veld het veld dat past bij het type:

- **Epic** voor een verhaal, functie, taak of bug: de epic waartoe het behoort, of leeg als er er geen is;
- **Bovenliggende issue** voor een subtaak: het verhaal, de functie, de taak of de bug waarvan het een stap is;
- niets voor een epic, die geen ouder heeft.

Beide velden tonen alleen issues van hetzelfde project die passen. Een taak wordt een subtaak door *Subtaak* en de bovenliggende issue in één keer te kiezen; een subtaak wordt een taak door *Taak* te kiezen (en een epic, als je dat wil). Onder de velden zegt het dialoogvenster wat er verandert. Beide veranderingen verschijnen in de geschiedenis van de issue.

Sommige types kunnen niet worden gekozen; ze worden grijzig weergegeven met de reden:

- een issue met subtaken (of een epic met issues) behoudt zijn niveau zolang het die heeft;
- een testrun blijft een testrun, een proces blijft een proces, en geen andere issue wordt er een; een stap van een proces blijft een subtaak van het proces;
- een type waarvan het workflow geen huidige status van de issue heeft.

Op een epic, **Bestaande issue toevoegen** voegt een verhaal, functie, taak of bug van het project toe aan de epic; als het in een andere epic zit, zegt het dialoogvenster dat vooraf. Het wijzigen van het type of de ouder vereist het recht *Issues bewerken*.

## Reacties {#comments}

Het **Reacties** tabblad toont de discussie over een issue, van oud naar nieuw.

- **Reactie plaatsen**: typ in het vak aan de onderkant en kies **Reactie plaatsen**, of druk op
  **Ctrl+Enter** (**⌘+Enter** op een Mac). Je volgt dan automatisch het issue.
- **Bewerken of verwijderen** van je eigen reactie met het **⋯** menu op de reactie. Bewerkte reacties zijn
  gemarkeerd als *bewerkt*. Projectbeheerders kunnen reacties van iedereen bewerken en verwijderen.

Reacties, net zoals omschrijvingen, kunnen worden opgemaakt met Markdown: zie de volgende sectie.

Het toevoegen van een reactie aktualiseert de *Aangepast* tijd van het issue, maar stoor je nooit bij iemand die het issue op hetzelfde moment bewerkt.

## Bestedingstijd {#time-tracking}

Onder elk reactievenster staat een veld **Bestede tijd**: hoe lang de werkzaamheden duurden. Typ het in dagen,
uren en minuten, in elke volgorde, met of zonder spaties:

| Je typt | Wat het betekent |
|---|---|
| `15h`, `13m`, `1h 30m`, `2h30m` | uren en minuten |
| `1.5h`, `0,5d` | decimalen voor dagen en uren |
| `4d` | 4 dagen van 8 uur (de lengte van de dag is ingesteld door de BuggyWuggy beheerder) |
| `2` | een getal zonder eenheid is uren |
| `0` | geen tijd, opzet |

Het veld toont wat het gelezen heeft terwijl je typt (*= 32h*), of wat er mis is. Tijden worden opgeslagen
in minuten, maximaal 999 uur per reactie, en altijd weergegeven in uren en minuten: een klok met
*1h 30m* naast de datum van de reactie. Iedereen die de reactie kan zien ziet de tijd.

- **Tijd wijzigen**: bewerk de reactie met het **⋯** menu. Je kunt ook een tijd toevoegen aan een
  oudere reactie. Elke wijziging van een tijd staat in de geschiedenis van het issue.
- **Verplichte tijd**: een project kan vereisen dat er een tijd is bij elke reactie. Het veld heeft dan een
  rode asterisk, en **Reactie plaatsen** blijft uitgeschakeld totdat het is ingevuld (`0` is goed). Een vereiste tijd
  kan worden ingesteld op `0`, maar niet verwijderd.
- **Geen uurtarief nog**: in een project dat tijd vereist, kun je pas reageren als een budgetbeheerder jouw uurtarief heeft ingesteld. Tot die tijd is de editor uitgeschakeld, en de **?** naast het veld noemt de budgetbeheerders van het project.

Antwoorden per e-mail en geïmporteerde reacties hebben nooit een tijd nodig.

### Budgets en kostentarieven {#budgets-and-cost-rates}

Budgetbeheerders (standaard de *Beheerders* rol van het project, met het recht *Budgetbeheerder*) zien wat de tijdkosten zijn. Niemand anders ziet tarieven, kosten of budgetten: niet op de issuepagina, in e-mails, via de API of in webhooks.

- **Projectinstellingen → Budget**: het budget van het project (leeg voor geen budget), of tijd vereist is, en het **kostentarief** (een bedrag per uur) van elke persoon die in het project mag reageren. Personen zonder tarief komen als eerste.
- **Wie is een budgetbeheerder**: leden van de *Beheerders* rol van het project. Om iemand deze rechten te geven, voeg je hen toe aan die rol onder **Mensen en rollen**; om het te ontnemen, verwijder je hen. Het geven van deze rechten zonder projectbeheer is nog niet mogelijk via de webinterface.
- **Tarieven zijn vast bij boeking**: een tijd behoudt het tarief van het moment dat het is ingevoerd, dus een nieuw tarief geldt alleen voor tijd die vanaf dat moment wordt gerekend. Tijd die is gerekend zonder tarief heeft geen kosten en wordt weergegeven als *uren zonder kostentarief*. Zodra die personen een tarief hebben, **Toepassen van huidige tarieven waar nodig** (naast die regel in de *Overzicht*) geeft die tijd hun huidige tarief en de kosten, na bevestiging. Tijd die al een tarief had, behoudt dat.
- **Tijd en budget** in de rechterkolom van een issue: de tijd en kosten van het issue (met zijn sub-taken, indien aanwezig) en het budget van het project: gebruikt en overgebleven, met een balk die oranje wordt bij 90 % en rood als het budget overschreden is.
- **Een issue verplaatsen** naar een ander project laat zijn tijd en kosten in het budget van het project waar de werkzaamheden zijn uitgevoerd; het paneel toont het als *verkregen in project ABC*.

## Tekst opmaken met Markdown {#formatting-text-with-markdown}

Beschrijvingen en reacties worden opgemaakt in **Markdown**, het formaat dat GitHub en GitLab gebruiken. Ongeformateerde tekst blijft gewoon zoals je het hebt getypt: elke lijnbreak wordt behouden.

Terwijl je typt, toont een **voorbeeld** naast de tekst het resultaat; wanneer er weinig ruimte is, schakel je tussen **Schrijven** en **Voorbeeld** boven de tekst. De werkbalk boven de tekst voegt de opmaak toe, rond de geselecteerde tekst of bij de cursor: vet, cursief, doorstrepen, code, link, lijsten, een taaklijst, een citaat en een codeblok. **Ctrl+B**, **Ctrl+I** en **Ctrl+K** (**⌘** op een Mac) maken de geselecteerde tekst vet, cursief of een link; **Ctrl+Z** ongedeert het.

| Je typt | Je krijgt |
|---|---|
| `**bold**`, `_italic_`, `~~struck~~` | **vet**, *cursief*, doorgetrokken |
| `` `code` `` | `code`, voor namen, opdrachten en korte stukjes code |
| Een regel met drie backticks, de code, en weer drie backticks | Een blok code |
| `# Heading`, `## Smaller heading` | Kopteksten |
| `- item` of `1. item` aan het begin van regels | Een ongenummerde of genummerde lijst |
| `- [ ] to do` en `- [x] done` | Een taaklijst met keuzekaders |
| `> text` | Een citaat |
| `[text](https://example.org)` | Een link; een blote `https://…` adres wordt automatisch een link |
| `BUG-12` | Een link naar issue BUG-12, wanneer het project BUG bestaat |
| `![screenshot](attachment:screen.png)` | Het afbeelding `screen.png` uit de bijlagen van het issue |
| Een tabel met `\|` tussen de kolommen en een lijn `\|---\|---\|` onder de kop | Een tabel |

**Afbeeldingen** worden alleen getoond uit de eigen bijlagen van het issue: plak de afbeelding eerst, kies dan de afbeeldingsknop in de werkbalk en selecteer het bestand, of typ `![description](attachment:file
name)`. Schrijf een bestandsnaam met spaties als `<attachment:my screen.png>`. Een afbeelding van een andere website wordt getoond als een link, zodat het lezen van een issue nooit aan een andere server vertelt wie je bent. `[the log](attachment:server.log)` linkt naar een bijlage die geen afbeelding is.

HTML in de tekst wordt getoond als tekst, niet als HTML. E-mailmeldingen tonen dezelfde opmaak; afbeeldingen verschijnen daar als links.

## Bijlagen {#attachments}

Voeg bestanden zoals screenshots, logs of documenten toe in de *Bijlagen* sectie van een issue:

- Kies **Bestanden bijvoegen** en selecteer één of meer bestanden, of
- sleep bestanden van je computer en sleep ze op de *Bijlagen* sectie.

Afbeeldingen (PNG, JPEG, GIF en WebP) worden weergegeven als miniaturen; klik er op om ze groter te zien. Andere
bestanden worden weergegeven met hun grootte, wie ze toegevoegd heeft en wanneer; klik op een naam om het bestand te downloaden.
Voor veiligheid worden bestanden zoals HTML-pagina's of SVG-tekeningen altijd gedownload, nooit geopend in
BuggyWuggy zelf.

Er is een maximumgrootte per bestand (50 MB tenzij je beheerder dit heeft gewijzigd); de sectie
toont het limiet terwijl ze leeg is.

Om een bijlage te verwijderen, kies de prullenbak-icoon naast het bestand, of in de voorvertoning van een afbeelding.
Toevoegen en verwijderen van bijlagen wordt vastgelegd in de geschiedenis van het issue. Bijlagen kunnen niet worden
toegevoegd aan issues van archiverde projecten.

## Koppelingen tussen issues {#linking-issues}

Koppelingen laten zien hoe issues met elkaar in verband staan, ook tussen projecten. De beschikbare relaties zijn:

| Relatie | Zien vanuit het andere issue |
|---|---|
| blokkeert | wordt geblokkeerd door |
| is gerelateerd aan | is gerelateerd aan |
| duplicaat van | wordt gedupliceerd door |
| clone van | wordt gekloond door |

Om een koppeling toe te voegen, kies **Issue koppelen** in de sectie *Gekoppelde issues*:

1. Kies de relatie, zoals gezien vanuit deze issue. Bijvoorbeeld: *deze issue* **blokkeert** …
2. In **Issue**, typ de sleutel van het andere issue of enkele woorden uit zijn samenvatting, en kies het uit
   de suggesties.
3. Kies **Koppelen**.

De koppeling verschijnt op beide issues, geformuleerd vanuit elk van de kanten (*blokkeert BUG-2* op de ene, *wordt geblokkeerd door
BUG-1* op de andere), en wordt vastgelegd in de geschiedenis van beide. Verwijder een koppeling met de **✕**
naast het.

Je ziet alleen koppelingen naar issues waar je toegang toe hebt.

## Volgen van issues {#watching-issues}

Kies **Volgen** op een issue om het te volgen, en **Niet meer volgen** om het niet meer te volgen. Het getal naast
de knop toont hoeveel mensen de issue volgen. Als je bevoegd bent om volgers te beheren, dan verschijnen hun namen als je met de muis over de knop gaat.

Je volgt automatisch issues die je aanmaakt, issues waarvan jij de melder bent, en issues waarop je een reactie plaatst.

Volgers krijgen [e-mailmeldingen](#e-mail-notifications) over wijzigingen.

## Afgeschermd issues {#restricted-issues}

De meeste issues zijn zichtbaar voor iedereen die het project kan zien. Een **afgeschermd** issue, bijvoorbeeld een
veiligheidsprobleem of een zaak over één persoon, is alleen zichtbaar voor:

- zijn **toegewezene** en de leden van zijn **toegewezen groep** (zie
  [Toewijzen aan een groep](#assigning-to-a-group));
- zijn **kijkers**: personen en groepen die voor dit issue zijn gekozen;
- personen met het projectrecht *Afgeschermd issues bekijken* (standaard de project's
  *Beheerders*).

Voor iedereen anders bestaat het issue niet: het is niet in zoekresultaten, filters, tellers, het bord,
*My issues* of de koppelingen en sub-taken van andere issues, en een directe link antwoordt *Niet gevonden*.
Zijn reacties, bijlagen en geschiedenis zijn op dezelfde manier verborgen. Mails over het issue gaan alleen naar
personen die het kunnen zien, en webhooks sturen alleen zijn sleutel en status.

De rechterkolom van de issuepagina toont **Zichtbaarheid**: *Iedereen in het project* of
**Afgeschermd** met de kijkers. **Wijzigen** opent een dialoog met een schakelaar **Afgeschermd** en de
kijkers, waar je personen en groepen kunt toevoegen of verwijderen. Alleen houders van *Afgeschermd
issues bekijken* kunnen dit wijzigen; voor anderen is de knop grijs met een **?**. Elke wijziging verschijnt
in de geschiedenis van het issue.

Dingen om te weten:

- **De melder is niet automatisch een kijker.** Voeg hem toe als hij de issue moet blijven volgen.
- Een afgeschermd issue in een lijst toont een **slot** voor zijn samenvatting.
- Wanneer een issue's **bovenliggend issue** afgeschermd is en je het niet kunt zien, toont het issue
  *een afgeschermd issue* in zijn plaats. Een epic of issue vertelt hoeveel van zijn afgeschermd sub-taken
  het overslaat.
- De bestede tijd op een afgeschermd issue telt nog steeds mee in het projectbudget en in *met
  sub-taken* van zijn bovenliggend issue, zonder aan budgetbeheerders te vertellen welk issue het is.
- Wanneer een afgeschermd issue naar een ander project verplaatst wordt, blijft het gesloten issue met de oude sleutel
  afgeschermd voor dezelfde mensen.

## Tests {#tests}

Een **testcase** is een herbruikbare test: een naam, een omschrijving en een lijst met stappen. Elke stap heeft een
**actie** (wat je moet doen) en, optioneel, een **verwacht resultaat**. Een **testrun** is een issue van het type
**Test** die één testcase uitvoert: het krijgt zijn eigen kopie van de stappen, en elke stap krijgt een resultaat.

### Testcases schrijven {#writing-test-cases}

Open een project en kies het tabblad **Tests**. Het toont de testcases met het aantal stappen
en runs, en het resultaat en datum van de laatste volledige run. Klik op een naam om de stappen te lezen.

Personen met de projectrechten *Test creator* (standaard de projectbeheerders)
gebruiken **Nieuwe testcase**, en het **⋯** menu van een testcase voor **Bewerken**, **Kopiëren**, **Archiveren** en
**Verwijderen**. Voor anderen zijn deze grijs met een **?**. **Kopiëren** vraagt naar het **project** van de
kopie: dit project of een ander waarin je testcreator bent. In een ander project behoudt de kopie haar naam; in hetzelfde project begint het als *Kopie van …*. In de editor:

- de naam moet uniek zijn in het project; de omschrijving, acties en verwachte resultaten zijn
  Markdown;
- **Stap toevoegen** voegt er één aan het einde toe; de pijlen verplaatsen een stap omhoog of omlaag;
- *Automatisch oplossen wanneer de run geslaagd is*: zie hieronder.

Wijzigen van een testcase verandert nooit bestaande runs: een afgeronde run toont altijd wat daadwerkelijk getest is. Een testcase die runs heeft, kan niet worden verwijderd; **archiveren** is dan het alternatief. Een gearchiveerde testcase kan niet worden gekozen voor een nieuwe run (schakel *Gearchiveerde testcases tonen* aan om het te zien en terug te herstellen).

### Een test uitvoeren {#running-a-test}

Iedereen die in het project issues kan aanmaken, kan een test uitvoeren: **Issue aanmaken**, type **Test** en
kies **Testcase**. De samenvatting wordt *Test: <name>*, wat je kunt wijzigen. Wanneer het project nog geen testcases heeft, is het type *Test* grijs in de lijst.

De issuepagina toont dan het paneel **Teststappen**: de testcase, een voortgangsbalk
(*5 / 7 uitgevoerd, 1 mislukt*) en per stap de actie, het verwachte resultaat en de knoppen
**Geslaagd**, **Mislukt** en **Niet uitgevoerd**. Wanneer een stap mislukt, wordt er een **Opmerking**veld geopend voor wat er fout ging. Elke stap toont wie het resultaat heeft ingesteld en wanneer. Stappen kunnen in elke volgorde worden uitgevoerd.

Resultaten kunnen worden ingesteld door de **toegewezene** van de uitvoering, de **meldaar** en mensen die de issue kunnen **bewerken**. Voor anderen zijn de knoppen grijs met een **?**.

Wanneer geen stap meer *niet uitgevoerd* is, is de uitvoering **afgerond**: *Geslaagd* wanneer alle stappen geslaagd zijn, anders *Mislukt*. Een stap terugzetten naar *niet uitgevoerd* maakt het weer onvolledig. Afgewerkte uitvoeringen veranderen niet hun status: los ze op zoals elke andere issue. Uitzondering wanneer de testcase heeft
**De uitvoering automatisch oplossen wanneer deze geslaagd is**: een uitvoering die geslaagd is, wordt dan opgelost als *Afgerond*, mits de persoon die het laatste resultaat heeft ingesteld de overgang kan uitvoeren. Een uitvoering die mislukt is, wordt nooit automatisch opgelost.

Elk resultaat en de afwerking verschijnen in de geschiedenis van de issue, en volgers krijgen ze in één
*e-mail: issue bijgewerkt*. Het type van een uitvoering kan niet worden gewijzigd, en geen andere issue kan een uitvoering worden. Verplaatst naar een ander project, behoudt een uitvoering haar stappen en resultaten.

### Zoek runs {#finding-runs}

Lijsten met issues en het bord tonen de voortgang van een run aan als **5/7**: rood als een stap is mislukt, met een vinkje of kruisje als voltooid. In de zoekfunctie heeft **Meer** de filters **Testcase** (kies eerst een project) en **Testuitkomst** (*Niet voltooid*, *Geslaagd*, *Mislukt*). Het aantal runs op het tabblad Tests is een link naar de runs van die testcase.

## Processen {#processes}

Een **proces** is werk dat meerdere mensen in een vaste volgorde doen, zoals het onboarding van een nieuwe collega: IT maakt het account aan, dan Finance bestelt een laptop terwijl HR een achtergrondcheck uitvoert, en wanneer beide klaar zijn heeft de manager een welkomstbijeenkomst. Een **procesdefinitie** beschrijft de stappen één keer; elke keer dat je het **start**, maakt BuggyWuggy een issue van het type **Proces** met één **subtaak per stap**. Een stap wordt pas iemands werk wanneer de stappen die het **wacht op** zijn afgerond.

### Een proces beschrijven {#describing-a-process}

Open een project en kies het tabblad **Processen**. Het toont de definities met het aantal stappen, de processen die nog actief zijn en alle uitvoeringen. Klik op een naam om het verloop te zien.

Personen met het projectrecht *Procesauteur* (standaard de projectbeheerders) gebruiken **Nieuw proces**, en het **⋯** menu voor **Bewerken**, **Kopiëren**, **Archiveren** en **Verwijderen**. Voor anderen zijn deze grijze met een **?**. In de editor, per stap:

- **Samenvatting** en **Omschrijving** (Markdown): deze worden de subtaak van de stap;
- **Wie doet het:** *een gebruiker*, *een groep* (de stap wacht in de groeps-
  [wachtrij](#assigning-to-a-group)), *een projectrol*, *wie het proces start*, of *wordt gekozen bij het starten* (de persoon die het proces start kiest een gebruiker of groep). Een **projectrol** (zoals *Testers*) maakt één definitie werken in elk project: wanneer het proces start, gaat de stap naar de lid van de rol in dat project. Een lid is een gebruiker, of een groep als geheel (zijn wachtrij); alleen leden die issue's kunnen krijgen tellen. Wanneer niemand telt, zegt het startdialoog of de rol leeg is in het project, of heeft leden die geen issue's kunnen krijgen (dan geef de rol *Toegewezen gebruiker* in het rechtenschema, of kies iemand zelf);
- **Wacht op:** de stappen die eerst moeten worden gedaan. Een nieuwe stap wacht op de vorige, dus een eenvoudige lijst blijft eenvoudig; kies meerdere stappen om parallelle stappen samen te brengen, of geen stappen voor een stap die direct begint;
- **Duur** (optioneel), in dagen of uren van kalender tijd: de deadline van de stap, berekend vanaf het moment dat het de beurt is aan iemand;
- **Testcase** (optioneel): de stap is een [testuitvoering](#tests) van deze testcase;
- **Verborgen:** alleen de persoon die het proces heeft gestart, wie de stap uitvoert en mensen met *Beperkte issue's bekijken* kunnen het zien (zie [Beperkte issue's](#restricted-issues)).

Het **Verloop** naast de stappen toont het resultaat als een boom: elke stap ingedeeld op basis van het aantal stappen dat ervoor komt, met een pijl voor de stappen waarop het wacht. BuggyWuggy weigert een definitie zonder een stap die direct begint, en een **lus** (een stap die op zichzelf wacht, ook via andere stappen). *Automatisch oplossen wanneer het proces is voltooid* oplost het procesissue als *Klaar* wanneer de laatste stap is voltooid.

Wijzigen van een definitie verandert nooit processen die al actief zijn. Een definitie die is gestart kan niet worden verwijderd; **archiveren** is de juiste actie.

### Een proces starten {#starting-a-process}

**Issue aanmaken**, type **Process**, en kies het **Proces**. Wanneer stappen *bij de start worden gekozen*, vraagt het dialoogvenster wie elke stap doet. Voor een stap die wordt toegewezen aan een **projectrol** toont het dialoogvenster het enige lid van de rol, of laat je een lid kiezen wanneer er meerdere zijn; wanneer niemand in het project de rol heeft, kies je iemand willekeurig, met een opmerking om de rol in te vullen *Projectinstellingen → Personen en rollen*. Wanneer het project geen processen heeft, is het type *Process* grijs. Je bent de **initiator** van het proces.

Wie een stap doet, wordt vastgesteld bij de start: iemand die later lid wordt van een rol, neemt geen actieve stap over. De stroom toont de rol, zoals in *Testers: Piet Jansen*, totdat de stap wordt hertoegewezen.

Stappen die niets afwachten starten direct; de andere stappen zijn **in afwachting**. Een stap in afwachting heeft nog niemand toegewezen (het paneel toont wie *gepland* is), wordt uitgesloten van lijsten met issues, *Mijn issues*, groepswachtrijen en het bord, en kan niet worden verplaatst in het werkstroomproces: de knoppen zijn grijs met een **?** die de stappen aangeeft waarop het wacht. Je kunt erop reageren. In de zoekopdracht, **Meer → Status processtap** vindt je stappen op basis van hun status, ook die in afwachting. 

Wanneer het de beurt is aan een stap, wordt de gebruiker of groep *door het proces* toegewezen en ontvangen ze de e-mail *Het is jouw beurt*. De stappagina zegt *Deel van het proces … — bekijk de stroom*.

### Klaar, afgewezen, opgevoerd {#done-rejected-escalated}

Een stap is **klaar** wanneer het issue met een oplossing is opgelost die **telt als klaar** (standaard *Done* en *Fixed*; beheerders veranderen dit in **Beheer → Oplossingen**). De stappen die op deze stap wachten starten dan. Elke andere oplossing, zoals *Won't Fix*, **weigert** de stap. Een stap met een testcase is klaar wanneer de testcase slaagt; de subtaak wordt dan opgelost als *Done*.

Een afgewezen stap, een gefaalde testcase of een verstreken deadline **voert het proces op** naar de initiator: het proces en de stap tonen een rood banner, de stap is rood in de stroom, en de initiator ontvangt het e-mailbericht *Proces opgevoerd*. Een overdurende stap blijft bij de toegewezene, die verder kan gaan.

Het **Proces** paneel op het proces-issue toont de stroom met de staat van elke stap, wie het doet, de vervaldatum en opvoering. Verborgen stappen die je niet kunt zien worden weergegeven als *Stap 3: geen toegangsrechten*.

### Een lopend proces wijzigen {#changing-a-running-process}

Alleen de **initiator** kan een lopend proces wijzigen, via het **⋯** menu van een stap of de knoppen
onder de stroom (voor anderen zijn ze grijs met een **?**):

- **Heropenen** van een opgevoerde stap: het issue van een geweigerde stap wordt heropend;
- **Opnieuw toewijzen** van een stap aan een andere gebruiker of groep, ook terwijl het wacht;
- **Overslaan** van een stap, met een reden: de stappen die op het wachten staan, gaan verder alsof het gedaan was, en het
  issue wordt gesloten;
- **Deadline wijzigen**, of verwijderen; een latere deadline eindigt een verstreken escalatie;
- **Stap toevoegen**, wachtend op stappen van het proces, voor een gebruiker, een groep, een projectrol (opgelost
  direct, zoals aan het begin) of de initiator;
- **Proces stoppen**: open stappen en het procesissue worden gesloten met *Won't Fix*.

Wanneer de initiator is gedeactiveerd, nemen de projectbeheerders deze acties en de escalatie-mails over. Wanneer elke stap is voltooid of is overgeslagen, is het proces **afgerond** en ontvangt de initiator het e-mailbericht *Proces afgerond*. De stappen en het proces kunnen niet worden verplaatst naar een ander project, hun type veranderen of het proces verlaten.

### Exporteren en importeren {#export-and-import}

Een procesdefinitie kan worden geschreven naar een bestand en teruggelezen, om het te wijzigen in een teksteditor, het in versiebeheer te houden of het in een ander project of installatie te gebruiken. Het bestand is YAML en bevat geen record-ids: stappen verwijzen naar elkaar via hun **sleutel**, personen en groepen via gebruikersnaam en groepsnaam, testcases via naam.

Elke stap heeft een **sleutel**, die naast de samenvatting in de editor wordt getoond: kleine letters, cijfers en `-`, maximaal 50 tekens, uniek binnen de definitie. Laat het leeg en maakt BuggyWuggy er een van de samenvatting (*Prepare the laptop* wordt `prepare-the-laptop`; een tweede
`prepare-the-laptop-2`). De sleutel blijft behouden als de samenvatting verandert, zodat een import weet dat een stap gewijzigd is in plaats van vervangen.

In het **⋯** menu van een definitie:

- **Exporteren als YAML** downloadt `<name>.process.yaml` (personen met *Procesauteur* in het
  project, ook in een gearchiveerd project);
- **Hieroverheen importeren…** vervangt de stappen, omschrijving en automatisch oplossen van deze definitie met
  een bestand; de naam blijft hetzelfde;
- **Opslaan als sjabloon** voegt de definitie toe aan de [bibliotheek](#process-templates) (alleen voor beheerders).

**Importeren…** naast **Nieuw proces** maakt een nieuwe definitie vanuit een bestand. In het importdialoogvenster,
kies een bestand of plak de YAML en klik op **Controleren**. Er gebeurt nog niets: het dialoogvenster lijst elke
probleem op met zijn regel in het bestand, of wat de import zou doen: stappen toegevoegd, verwijderd en gewijzigd
(met de velden die veranderen) en hoeveel lopende processen er zijn; die behouden hun eigen
stappen. **Importeren** (of **Vervangen**) wordt pas beschikbaar na een succesvolle controle.

Een bestand van een andere installatie noemt vaak personen, groepen, rollen of testcases die hier niet
bestaan, en dan wordt de import geweigerd. Klik op **Vraag ontbrekende gebruikers, groepen en rollen aan het begin** om
die stappen in plaats daarvan te maken als *gekozen aan het begin*; een ontbrekende testcase wordt dan uit zijn
stap weggelaten. De controle lijst welke stappen dit beïnvloedt.

Het bestand:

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

| Veld | |
|---|---|
| `format`, `version` | Altijd `buggywuggy-process` en `1`. |
| `name`, `description`, `autoResolve` | Zoals in de editor. `name` wordt alleen gebruikt voor een nieuwe definitie en mag nog niet in gebruik zijn in het project. |
| `steps` | 1 tot 100 stappen, in de volgorde van de editor. |
| `key` | Optioneel; wordt gemaakt vanuit de samenvatting als het leeg is. |
| `summary`, `description` | Vereist en optioneel, Markdown. |
| `assignee` | `{ user: <username> }`, `{ group: <group name> }`, `{ role: <role name> }`, `initiator` of `chosen-at-start`. |
| `after` | De sleutels van de stappen waarvoor het wacht; `[]` of leeg gelaten: het begint direct. |
| `duration` | Optioneel: `<n>h` of `<n>d`; een dag is 24 uur kalender tijd. |
| `test` | Optioneel: de naam van een testcase van het project. |
| `hidden` | `true` voor een verborgen stap; standaard `false`. |

Een onbekend veld (zoals een typfout zoals `afer`) is een probleem, niet genegeerd. Voor veiligheid weigert BuggyWuggy bestanden groter dan 1 MB, meer dan één document, YAML-ankers en aliasen, en tags zoals
`!!java…`.

### Processjablonen {#process-templates}

**Uit sjabloon…** naast **Nieuw proces** opent het **bibliotheek**: voorbeelden die bij
BuggyWuggy zijn meegeleverd (*Nieuwe medewerker*, *Medewerker vertrekt*, *Release*, *Wijzigingsaanvraag*, *Aankoopaanvraag*)
in de taal van je profiel, en de sjablonen die je beheerders hebben toegevoegd. Kiezen er één opent
het importdialoogvenster met het sjabloon, zodat je het kunt controleren en aanpassen voor de import. De
voorbeelden geven stappen aan voor *wie het proces start*, naar een projectrol (*Release* en *Wijzigingsaanvraag*: *Ontwikkelaars*, *Testers*, *Proceseigenaars*; *Aankoopaanvraag*: *Budgetbeheerders*) of
laten ze *bij de start gekozen* zijn, zodat ze direct werken in elk project: een rol die niemand
nog heeft, wordt bij de start gevraagd. *Nieuwe medewerker* en *Medewerker vertrekt* vragen bij de start, aangezien dat
werk past bij geen standaardrol. Rollen worden gevonden op naam: wanneer je installatie er één heeft hernoemd, meldt de
controle dat. Na de import staat de definitie op zichzelf: het aanpassen van het sjabloon
later verandert het niet.

Beheerders beheren de bibliotheek in **Beheer → Processjablonen**; zie de
[Installatiegids](installation.md#process-templates).

## Zoeken naar issues {#searching-for-issues}

Open **Issues** in de bovenste balk. De pagina toont een lijst met issues en, erboven, de zoekvoorwaarden. Elke issue toont zijn TaskWarrior *urgency* (zie [TaskWarrior urgency](taskwarrior.md)). Elke wijziging wordt direct toegepast.

| Voorwaarde | |
|---|---|
| **Tekst** | Woorden om te zoeken in de samenvatting, omschrijving en reacties. Elk woord moet voorkomen; woorden passen ook als het begin is van een langere woord (`migr` vindt *migration*). Een issue-sleutel zoals `BUG-12` vindt dat issue. |
| **Project, Type, Status, Prioriteit** | Kies één of meer waarden. De statusfilter bevat aangepaste statuses van de geselecteerde projecten, of van alle projecten die je kunt bekijken als er er geen zijn geselecteerd. Een aangepaste status is gelabeld met de project-sleutel. |
| **Toegewezen aan** | **Huidige gebruiker** (wie de zoekopdracht gebruikt), **Niet toegewezen**, of genoemde personen. |
| **Oplossing** | **Niet opgelost** (nog openstaand werk), **Opgelost**, of elk. |
| **Labels** | Één of meer labels; issues met elk van deze labels voldoen. |
| **Meer** | **Melder**, **Toegewezen groep** (**In mijn groepen**, **Geen groep** of één van je groepen), en datumbereiken voor **Aangemaakt** en **Gewijzigd**. |

Binnen één voorwaarde zijn de waarden alternatieven (status *Open* **of** *Heropend*). Verschillende voorwaarden moeten allemaal overeenkomen (status … **en** toegewezen aan …).

**Sorteren op** kiest de volgorde: relevantie (bij het zoeken naar tekst), gewijzigd, aangemaakt, sleutel, prioriteit, status, vervaldatum of urgency. De knop naast deze optie schakelt tussen oplopend en aflopend.
**Voorwaarden wissen** verwijdert alle voorwaarden.

De zoekvoorwaarden zijn onderdeel van de paginabericht, dus je kunt een zoekopdracht als bladwijzer opslaan of de link naar een collega sturen. Die persoon ziet dezelfde zoekopdracht, beperkt tot de projecten waarop hij toegang heeft.

Je vindt alleen issues in projecten waar je toegang toe hebt, en van de [afgeschermd issues](#restricted-issues) alleen die waarop je toegang hebt.

## Het bord {#the-board}

Elk project heeft een **kanbanbord**: open het met **Bord** op de projectlijst of de projectpagina. Het bord toont de onopgeloste issues van het project, en de issues die in de afgelopen 14 dagen zijn opgelost (de beheerder kan dat aantal wijzigen), in **kolommen**. Elke kolom toont de issues met één of meer statussen, bijvoorbeeld *Te doen* (Open, Heropend), *In behandeling* en *Klaar* (Opgelost, Gesloten). Het getal naast de naam van een kolom geeft aan hoeveel issues in die kolom staan; houd de muis over de naam om de statussen te zien.

Een kaart toont het type, de sleutel, de samenvatting, de prioriteit, de toegewezen aan, de epic en de [TaskWarrior urgentie](taskwarrior.md). Klik op een kaart om het issue te openen.

**Banen** verdelen het bord in horizontale banen: **Geen**, of één baan per **Toegewezen aan**, **Epic** of **Prioriteit**. De beheerder bepaalt welke optie het bord standaard heeft; de keuze die je maakt boven het bord wordt opgeslagen in je browser, per project. Subtaken bevinden zich in de baan van de epic van hun bovenliggend issue, en een epic bevindt zich in zijn eigen baan. Met **Toegewezen aan**-banen heeft elke groep wachtrij met wachtende issues een eigen baan (*Wachtrij Ondersteuning*); een opgenomen issue bevindt zich in de baan van de lid die het heeft opgenomen.

**Sleep een kaart** om het te veranderen:

- **Naar een andere kolom**: het issue gaat door de workflowovergang naar een status van die kolom, zoals met de overgangsknoppen op de issuepagina. Wanneer meerdere overgangen leiden naar de kolom, of de kolom betekent *klaar*, vraagt BuggyWuggy welke overgang en welke oplossing je wilt gebruiken. Wanneer geen overgang leidt naar de kolom vanaf de status van het issue, gaat de kaart terug.
- **Naar een andere baan**: het veld van de baan verandert: de toegewezen aan (naar *Niet toegewezen* verwijdert het en de toegewezen groep; naar een groepswachtrij zet het issue in die wachtrij, zonder toegewezen aan), de epic (naar *Geen epic* verwijdert het), of de prioriteit. Alleen standaardissues kunnen naar een andere epic verhuizen; een subtaak volgt zijn bovenliggend issue.
- **Omhoog of omlaag**: de volgorde van de issues op het bord. De volgorde is hetzelfde in elke baan en kolom: een issue die je naar de top van *Te doen* brengt blijft boven de anderen als het verder op het bord komt.

Een enkele sleep kan alle drie tegelijkertijd doen. Elke verandering verschijnt in de **Geschiedenis** van het issue, net zoals dezelfde verandering die je doet op de issuepagina; een nieuwe plek in de volgorde toont als *Rang: Hoger gerangschikt* of *Lager gerangschikt*. Niemand wordt op de hoogte gebracht via e-mail van een nieuwe volgorde.

Je kunt ook een kaart verplaatsen met de toetsenbord: Tab naar de kaart, druk op Space, verplaats de kaart met de pijltjestoetsen en druk op Space opnieuw (Escape annuleert het).

Je hebt dezelfde rechten nodig als voor dezelfde verandering op de issuepagina: *overgang* voor een andere kolom, *toewijzen* voor een andere toegewezen aan, en *bewerken* voor een andere epic, prioriteit of plek. Zonder enkele van deze rechten is het bord alleen-lezen. Issues met een status die in geen enkele kolom staat worden niet getoond; het bord zegt dan welke statussen dat zijn.

Projectbeheerders stellen de kolommen van het bord in onder
[Projectinstellingen → Bord](#project-settings).

### Aangepaste statussen {#custom-statuses}

Bij **Projectinstellingen → Bord**, kies **Status toevoegen** om een fase zoals *In beoordeling*
of *Klaar voor testen* te definiëren. Kies deze in het **Statussen**veld van een kolom en sla op. Je kunt het in
zijn eigen kolom plaatsen of een kolom delen met andere statussen.

De eerste aangepaste status geeft het project zijn eigen kopie van het gedeelde workflow-schema. Aangepaste
statussen zijn onvolledig en behoren alleen tot dit project. Ze verschijnen in de bordinstellingen,
issue-overgangen en de [zoekfilter voor issues](#searching-for-issues). Vanuit een Done-status,
heropen het issue voordat je het verplaatst naar een aangepaste status.

Het verwijderen van een kolom laat zijn statussen in het workflow-schema achter. Als je een aangepaste status verwijdert die
issues nog steeds gebruiken, kies dan een overgebleven onvolledige status die is toegewezen aan een kolom; die issues worden
hertoegewezen en de wijziging wordt vastgelegd in hun geschiedenis. Om het standaardbord te herstellen, verwijder eerst
de aangepaste statussen en sla op. Het project behoudt zijn eigen workflow-schema.

Wanneer een issue in een aangepaste status [verplaatst wordt naar een ander project](#moving-an-issue-to-another-project),
neemt het de startstatus van het doelworkflow-schema over.

## Opgeslagen filters {#saved-filters}

Een **filter** is een opgeslagen zoekopdracht.

- **Een zoekopdracht opslaan**: stel de voorwaarden in, kies **Filter opslaan**, voer een naam in, kies
  wie het kan gebruiken, en kies **Opslaan**:
  - **Alleen ik**
  - **Alle ingelogde gebruikers**
  - **Leden van een project**: iedereen die het gekozen project kan zien.
- **Een filter gebruiken**: open het **Filters**-menu. Het toont *Mijn filters* en de filters die anderen
  met je gedeeld hebben.
- **Een filter wijzigen**: open het en wijzig de voorwaarden. De titel toont *Gewijzigd*.
  - **Wijzigingen opslaan** slaat de nieuwe voorwaarden op in je filter.
  - **Wijzigingen verwerpen** herstelt de opgeslagen voorwaarden.
  - **Opslaan als…** slaat de voorwaarden op als een nieuw filter. Dit werkt ook voor filters die iemand
    anders met je gedeeld heeft.
- **Hernoem, deel of verwijder** je eigen filter met het **⋯**-menu naast de titel.

Een filter met **Toegewezene: Huidige gebruiker** laat elk persoon zijn eigen issues zien. Een gedeeld filter
zoals *Mijn open issues* werkt daarom voor iedereen.

## Exporteren en afdrukken {#exporting-and-printing}

BuggyWuggy maakt rapporten als **PDF** of **ODT**. Een PDF is voor afdrukken en verzenden; een ODT opent
in LibreOffice, Word en andere tekstverwerkers, dus je kunt het aanpassen voor je het afdrukt.

| Rapport | Waar | Wat het bevat |
|---|---|---|
| **Testscript** | *Tests*-tabblad van een project → **⋯** naast een testcase → **Testscript afdrukken** | De stappen met lege vakken om *Geslaagd* of *Mislukt* aan te vinken, ruimte voor aantekeningen, en velden voor testeur, datum, omgeving en handtekening. Voor invullen op papier. |
| **Testrapport** | Een testrun → **Exporteren** | De stappen van de run met hun resultaten, aantekeningen, en wie ze heeft ingesteld wanneer. |
| **Testoverzicht** | Een project → **Rapporten** → **Testoverzicht** | Alle testruns, eventueel van één fixversie of één proces: totals, het laatste resultaat per testcase, en elke run. |
| **Issuelijst** | **Issues** → **Exporteren** | De issues van de huidige zoekopdracht, met de kolommen die je kiest. |
| **Issue** | Een issue → **Exporteren** | Zijn velden, omschrijving, subtaken, koppelingen en reacties, en indien gewenst zijn geschiedenis. |
| **Tijdrapport** | Een project → **Rapporten** → **Tijdrapport** | Uren die zijn ingeboekt in een periode, per persoon, per issue en per dag of week. |
| **Release notes** | Een project → **Rapporten** → **Release notes** | De issues van een fixversie, gegroepeerd per type. |

Elke export opent een dialoog met de opties van het rapport en:

- **Formaat**: PDF of ODT.
- **PDF/A voor archivering**: een PDF die ook in vele jaren nog hetzelfde zal tonen; alleen voor
  PDF.

Een rapport bevat alleen wat je in BuggyWuggy kunt zien:

- Afgeschermd issues die je niet kunt zien worden uit elke rapportage weggelaten.
- **Kosten** in het tijdrapport zijn alleen voor budgetbeheerders van het project; voor iedereen anders
  is de optie uitgeschakeld. Uren zijn zichtbaar voor iedereen.
- **Release notes** laten standaard afgeschermd issues weg (*Alleen issues die iedereen kan zien*), dus
  je kunt ze met klanten delen.

Elke pagina heeft aan de bovenkant het logo en de naam van de organisatie, en aan de onderkant wie het
rapport heeft gemaakt wanneer, de paginanummer, en dat het met BuggyWuggy is gemaakt.

Afbeeldingen in omschrijvingen en reacties worden opgenomen als ze bijlagen van het issue zijn.
Zeer grote issue lijsten en tijdrapporten worden geweigerd; verklein de zoekopdracht of de periode. De
beheerder stelt de organisatienaam, logo en papierformaat in; zie *Rapporten* in de
[Installatiegids](installation.md#reports).

## Je profiel {#your-profile}

Kies **Profiel** in het menu onder je naam om te wijzigen:

- je **volledige naam** en **e-mailadres**;
- je **taal**: de taal van de webinterface en van de e-mails die je ontvangt. Laat het leeg om de taal van je browser te volgen (de e-mails gebruiken dan de standaardtaal van de installatie). De interface verandert direct nadat je opslaat;
- je **tijdzone** (opgeslagen voor later gebruik; de webinterface toont tijden in de tijdzone van je browser);
- je **e-mailmeldingen**: zie hieronder;
- je **wachtwoord**: geef het huidige en het nieuwe wachtwoord (minimaal 12 tekens) tweemaal in.
  Je blijft ingelogd in deze browser; je andere sessies worden uitgelogd.

Je gebruikersnaam kan niet worden gewijzigd.

### API-tokens {#api-tokens}

Scripts en andere programma's kunnen BuggyWuggy gebruiken via de API met een **persoonlijke API-token**.
Op je profiel, onder **API-tokens**, kies **Nieuw API-token** en geef het:

- een **naam** die aangeeft wat het voor is, bijvoorbeeld "Backup script";
- **Alleen lezen**: de token kan dingen bekijken maar kan niets veranderen (standaard aan);
- optioneel een **laatste dag**; zonder deze wordt de token gebruikt totdat je hem verwijdert.

De token (die begint met `bw_`) wordt **één keer** getoond: kopieer het direct. BuggyWuggy bewaart alleen een
vingerafdruk van het, dus het kan het niet opnieuw tonen; als je het verliest, verwijder het en maak er een nieuw.
Het programma stuurt het met elke aanvraag als `Authorization: Bearer <token>`.

Een token werkt met **jouw** rechten en heeft geen wachtwoord en geen tweede factor nodig, dus houd het net zo
veilig als een wachtwoord. **Verwijder** een token die je niet meer gebruikt, of die mogelijk is gelekt: het werkt
direct niet meer. De lijst toont wanneer elke token voor het laatst is gebruikt. Het gedeelde demo-account
kan geen tokens maken.

## E-mailmeldingen {#e-mail-notifications}

BuggyWuggy stuurt je een e-mail wanneer er iets gebeurt met een issue die je **volgt**, **gemeld** hebt of **toegewezen** is: wanneer het aangemaakt, gewijzigd, toegewezen, naar een ander status verplaatst, een reactie of bijlage krijgt of verwijderd wordt. Wanneer een issue aan iemand anders wordt toegewezen, krijgt de vorige toegewezene ook een e-mail. Terwijl een issue in de wachtrij van een [groep](#assigning-to-a-group) staat, krijgen alle leden van de groep de e-mails; zodra iemand het heeft opgenomen, krijgt alleen de toegewezene de e-mails.
[Processen](#processes) sturen hun eigen e-mails: *Het is jouw beurt* wanneer een stap jouw is, en *Proces verhoogd* en *Proces voltooid* naar de initiator. Ze worden direct verstuurd.

- **Één e-mail per groep van wijzigingen.** Wanneer iemand meerdere wijzigingen aan een issue aanbrengt in een korte tijd, bijvoorbeeld het bewerkt en dan een reactie plaatst, krijg je één e-mail met alle wijzigingen, ongeveer een minuut na de laatste wijziging.
- **Geen meldingen over je eigen wijzigingen**, tenzij je *Ook over mijn eigen wijzigingen* aanzet in je profiel.
- **Alleen wat je mag zien.** Als je toegang verliest tot een project, krijg je geen e-mails meer over de issues van dat project.
- **E-mails uitschakelen:** in je [profiel](#your-profile), schakel *E-mail me over issues* uit.
  Elke e-mail heeft een link naar je profiel. Om e-mails over één issue alleen uit te schakelen, kies **Stoppen met volgen** op die issue.

E-mails zijn in de taal van je profiel. Beheerders kunnen de tekst van de e-mails wijzigen;
zie de [Installatiegids](installation.md#mail-templates).

## Project instellingen {#project-settings}

Projectbeheerders (standaard de *Beheerders* rol van het project) zien een **Project
instellingen** knop op de projectpagina. De instellingen hebben zes tabs; de tab **Budget** is
beschreven onder [Budgets en kostentarieven](#budgets-and-cost-rates).

**Details**: naam, omschrijving, projectleider en **standaardtoegewezene** (wie nieuwe issues worden
toegewezen wanneer de melder niemand kiest: niemand, of de projectleider). BuggyWuggy
beheerders kunnen hier ook de project **sleutel** wijzigen (oude issue sleutels werken nog steeds), en
**archiveren**, **herstellen** of **verwijderen** het project:

- Een gearchiveerd project is verborgen in de projectlijst (beheerders kunnen het tonen met
  *Gearchiveerde projecten tonen*) en is alleen-lezen: de issues kunnen worden bekeken, maar niet gewijzigd of
  er kan geen reactie op worden gegeven.
- Verwijderen van een project verwijdert alle issues, reacties, bijlagen en geschiedenis. Om te bevestigen,
  moet je de projectsleutel typen.

**Componenten**: onderdelen van het product, zoals *Backend* of *Documentatie*. Een component kan
een leidinggevende hebben en zijn eigen standaardtoegewezene: het project standaard, de component leidinggevende, de project
leider, of niemand. Verwijderen van een component verwijdert het uit alle issues.

**Versies**: releases van het product. Gebruik de pijltjes om hun volgorde te veranderen; die volgorde wordt
gebruikt waar ook versies worden aangeboden. Met het **⋯** menu kun je een versie bewerken, markeren als
uitgegeven, archiveren of verwijderen (wat het verwijdert uit alle issues).

**Mensen en rollen**: wie welke rol heeft in dit project. Voeg groepen (bijvoorbeeld `users`)
of individuele personen toe aan een rol, zoals *Gebruikers*, *Ontwikkelaars*, *Beheerders* of
*Budgetbeheerders*. Elke kaart zegt wat de rol mag doen in dit project. Rollen die niemand heeft in
het project zijn weggevouwen onder **Meer rollen**. Wijzigingen zijn direct van kracht.

Om iemand budgetbeheerder te maken zonder hun de rest van de instellingen te geven: open
**Meer rollen**, en op de kaart *Budgetbeheerders* kies je hen onder *Gebruiker toevoegen…*. *Testers*,
*Auditors* en *Proceseigenaren* werken op dezelfde manier voor testcases, afgeschermd issues en
processen.

**Iemand controleren**, aan het einde van de tab, beantwoordt *waarom kan ze niet…?*: kies een persoon, en
zie elke machtiging die ze hebben in het project en waar het vandaan komt (*rol Ontwikkelaars, als lid van groep support*), of welke rollen een machtiging zouden geven die ze misten.

BuggyWuggy beheerders kiezen ook hier de project **machtigingenschema**; zie
[Machtigingenschema's](#permission-schemes).

**Bord**: de kolommen van het project [bord](#the-board). Een project begint met het
standaardbord van de BuggyWuggy beheerder. Geef elke kolom een naam en de statussen die het toont, en gebruik de pijltjes om hun volgorde te veranderen; een status kan maar in één kolom staan, en statussen die in geen kolom staan worden vermeld onder de kolommen, omdat hun issues niet worden getoond. Kies ook de baan waar het bord mee begint en hoeveel dagen opgeloste issues erop blijven (0: ze verlaten het bord direct). **Opslaan** geeft het project deze kolommen als eigen: wijzigingen aan het standaardbord gelden dan niet meer voor het standaardbord. **Het standaardbord gebruiken** ongedoeft dat.

## Rechten: waarom kan ik niet…? {#permissions-why-cant-i}

Wat je kunt doen, hangt af van je rol in elk project. Meeste knoppen voor dingen die je niet kunt doen worden niet getoond; sommige, zoals **Verplaatsen**, worden grijs getoond met een **?** die uitlegt waarom. Met de standaardinstellingen:

| Je wilt… | Wie kan |
|---|---|
| Een project en zijn issues zien, issues aanmaken, reageren, bestanden bijvoegen, je eigen bijlagen verwijderen | Iedereen in de *Users*-rol van het project (standaard alle gebruikers) |
| Issues bewerken, toewijzen, overgangen maken en koppelen; issues worden toegewezen; volgers beheren | *Developers* en *Beheerders* van het project |
| Een issue uit de wachtrij van een groep nemen | Leden van die groep die issues in het project kunnen worden toegewezen |
| Elke afgeschermd issue zien; issues beperken en hun kijkers kiezen | *Beheerders* en *Auditors* van het project (recht *Afgeschermd issue bekijken*) |
| Testcases aanmaken, wijzigen, archiveren en verwijderen | *Beheerders* en *Testers* van het project (recht *Testcreator*) |
| Een test uitvoeren | Iedereen die in het project issues kan aanmaken |
| Testresultaten registreren | De toegewezene en melder van de testrun, en diegenen die issues kunnen bewerken |
| Processdefinities aanmaken, wijzigen, archiveren en verwijderen | *Beheerders* en *Proceseigenaren* van het project (recht *Procescreator*) |
| Een proces starten | Iedereen die in het project issues kan aanmaken |
| Een proces opnieuw openen, opnieuw toewijzen, stappen overslaan of toevoegen, deadlines wijzigen, een proces stoppen | De initiator (de projectbeheerders als de initiator is gedeactiveerd) |
| Issues verwijderen; issues verplaatsen naar een ander project (waar je issues kan aanmaken); andere mensen's reacties en bijlagen bewerken of verwijderen; projectinstellingen wijzigen | *Beheerders* van het project |
| Budgetten, kostentarieven en *Vereiste tijd* zien en instellen; de tijd van elke reactie corrigeren | *Beheerders* en *Budgetbeheerders* van het project (recht *Budgetbeheerder*) |
| Projecten aanmaken; projecten archiveren, verwijderen of opnieuw toekennen; gebruikers, groepen, projectrollen en rechtenschema's beheren | BuggyWuggy beheerders |

Als je meer wilt doen in een project, vraag dan een projectbeheerder je toe te voegen aan de rol die dat mogelijk maakt; de **?** naast een grijs gekleurde knop noemt die rollen. Een projectbeheerder kan precies zien wat je kunt doen met **Iemand controleren** onder *Projectinstellingen → Personen en rollen*.

Een project of issue waar je geen toegang tot hebt ziet er precies uit als een die niet bestaat (*Niet gevonden*). Dit is opzet: het laat niet zien wat er bestaat.

### Rechtenschema's {#permission-schemes}

De tabel hierboven beschrijft de standaardinstellingen. Wat je in een project mag doen, wordt bepaald in drie stappen:

1. **Het project gebruikt een rechtenschema.** Elk project heeft precies één; nieuwe projecten krijgen het standaardschema. Een BuggyWuggy-beheerder kiest het.
2. **Het schema geeft elk recht aan houders**, meestal rollen: *Budgetbeheerder* gaat naar de rol *Budgetbeheerders*. Het schema is hetzelfde voor elk project dat het gebruikt.
3. **Het project zet mensen in rollen.** Een projectbeheerder voegt mensen of groepen toe aan de rollen van hun project onder *Projectinstellingen → Personen en rollen*.

Dus een schema is gekoppeld aan projecten, nooit direct aan een persoon of groep: iemand die budgetbeheerder is in één project, is het niet in een ander, tenzij ze daar ook die rol hebben. Een schema kan een recht direct geven aan een groep of gebruiker, maar dat geldt dan in **elk** project met dat schema; rollen zijn de gebruikelijke manier.

De **globale rechten** zijn apart: *Beheer BuggyWuggy*, *Projecten aanmaken* en *Gebruikers bekijken* gaan naar groepen onder **Beheer → Globale rechten**, en gelden voor het hele BuggyWuggy, niet per project.

BuggyWuggy-beheerders beheren de schema's en rollen:

- **Beheer → Rechtenschema's** toont de schema's en de projecten die ze gebruiken. Open er een om een tabel te zien van alle projectrechten tegenover de rollen; kruis een vakje aan om een recht te geven, en kruis het weer af om het te verwijderen. De wijziging is meteen van kracht voor elk project dat het schema gebruikt. Bovendien rollen, een recht kan naar de *projectleider*, naar *iedereen die is ingelogd*, of (met **Kolom tonen**) naar een groep of een enkele gebruiker.
- **Nieuw schema** begint leeg; **Kopieren** begint vanuit een bestaand schema, voor projecten die andere regels nodig hebben. Kies het schema van een project onder *Projectinstellingen → Personen en rollen*. **Standaard maken** geeft dat schema aan nieuwe projecten. Een schema kan niet worden verwijderd als het het standaard is of als projecten het gebruiken.
- Er moet minstens één houder van *Project beheren* blijven in elk schema; BuggyWuggy weigert een wijziging die iedereen zou uitsluiten. BuggyWuggy-beheerders kunnen altijd de instellingen van elk project wijzigen.
- **Beheer → Projectrollen** toont de rollen, die in elk project bestaan: aanmaken, hernoemen, omschrijven en verwijderen. Verwijderen van een rol verwijdert de leden van die rol in elk project en de rechten in elk schema. *Beheerders* kunnen niet worden hernoemd of verwijderd, omdat nieuwe projecten deze rol geven aan hun leidinggevende. Een rol die procesdefinities stappen geven, kan niet worden verwijderd; de melding noemt die definities.
- Elke schema en rol toont wie het laatst heeft gewijzigd en wanneer.

## Feedback versturen aan de ontwikkelaars {#sending-feedback-to-the-developers}

**Help → Feedback versturen** stuurt een compliment, een foutmelding of een functieaanvraag direct naar de
BuggyWuggy-ontwikkelaars (feedback@buggywuggy.org). Dit is een dankbetuiging aan organisaties die
BuggyWuggy ondersteunen met een jaarlijkse donatie: zolang je installatie een geldige donatiecode heeft,
kan elke gebruiker feedback versturen. Zonder donatiecode wordt het formulier getoond, maar is het uitgeschakeld, met de reden.
Fouten en wensen kunnen altijd openbaar worden gemeld in de broncodeopslagplaats (zie
**Help → Over BuggyWuggy**).

Kies het type feedback, schrijf een onderwerp en een bericht (met
[Markdown](#formatting-text-with-markdown)), en kies **Feedback versturen**. Het e-mailbericht bevat
je naam, gebruikersnaam en e-mailadres, zodat de ontwikkelaars je direct kunnen antwoorden, het
adres en de versie van deze BuggyWuggy, en de donatie van je organisatie.

De ontwikkelaars kunnen niet beloven binnen een dag te reageren, maar feedback van donateurs komt bovenaan
hun todo-lijst. Wanneer deze BuggyWuggy nog geen e-mail kan versturen, toont de pagina het e-mailbericht, om het met je eigen e-mailprogramma te kunnen verzenden.

## Support en training {#support-and-training}

**Help → Support en training** vraagt Coderial BV, het commerciële bedrijf achter BuggyWuggy, om
betaalde diensten (installeren, upgraden, migreren, configureren van BuggyWuggy) of training (voor gebruikers
of beheerders, online of op locatie). Het is beschikbaar voor elke gebruiker, ongeacht of je
organisatie donaties doet: donaties en betaalde diensten zijn los van elkaar.

Kies *Service request* of *Training request*, schrijf een onderwerp en een bericht (met
[Markdown](#formatting-text-with-markdown)); organisatie en telefoonnummer zijn optioneel. Het e-mailbericht gaat
naar sales@coderial.com met je naam, gebruikersnaam en e-mailadres, zodat Coderial je kan antwoorden
direct, en het adres en de versie van deze BuggyWuggy. Wanneer deze BuggyWuggy nog geen
e-mail kan sturen, toont de pagina het e-mailbericht, om het te verzenden met je eigen e-mailprogramma.

## Niet beschikbaar nog {#not-available-yet}

Deze functies zijn gepland maar beschikbaar in de huidige versie niet:

- Scrum-boards met sprints en een backlog, dashboards en rapporten
- Een tekstquerytaal zoals Jira's JQL
