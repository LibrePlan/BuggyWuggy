# Voorbeelddata voor nieuwe installaties

Bij de eerste ingebruikname krijgt een nieuwe installatie drie voorbeeldprojecten (vinkje
*Add example projects* op de setuppagina, standaard aan). Een klant meldt per e-mail dat de
bevestiging van het contactformulier uitblijft. Het team reproduceert dat in een test en
gebruikt het resultaat bij de vrijgave van een nieuwe versie. Het procesproject laat daarnaast
de onboarding van een medewerker zien, met de afgewezen aankoop van een laptop, en een
afgeronde website-update.

Het verhaal speelt zich af in de twee weken vóór de installatie: elke handeling heeft haar eigen
datum en tijd, ook in de geschiedenis. Er wordt geen e-mail en geen webhook verstuurd. De teksten
zijn in de taal van de setuppagina (alle acht talen van de interface; een andere taal krijgt Engels). Onder
**Beheer → Importeren → Voorbeeldprojecten** kan de beheerder ze verwijderen en opnieuw toevoegen.

Technisch: het verhaal staat in `server/src/main/resources/example-data/<taal>/examples.yaml`,
het ontwerp in [plan-example-data.md](plan-example-data.md).

## Personen

Voorbeeldpersonen zonder wachtwoord (ze kunnen niet inloggen), met een `example.org`-adres en
rollen in alle drie de projecten:

| Persoon | Rol in het verhaal | Projectrollen |
|---|---|---|
| Robin Smit | support | Developers |
| Tess de Boer | tester | Developers, Testers |
| Daan Visser | ontwikkelaar | Developers |
| Bas Mulder | beheer | Developers |
| Hanna Bakker | HR | Developers |
| Ivo Jansen | IT | Developers |
| Lotte Meijer | teamleider en budgetbeheerder | Developers, Budget managers |
| Alex de Wit | nieuwe medewerker | Developers |
| Pim Kok | productverantwoordelijke | Developers |
| Mila Dekker | marketing | Developers |
| Eva Smits | redacteur website | Developers |

De klant Sam Peters (`sam@example.com`) ontstaat uit de mail, zoals bij een echte mailbox.
De beheerder die de installatie opzet, is projectleider van de drie projecten.

## Example project (EX)

| Issue | Status | Voorbeeldinhoud |
|---|---|---|
| `EX-1` Geen bevestigingsmail na inzending contactformulier | In uitvoering, Daan | Bug met hoge prioriteit, aangemaakt uit de mail van Sam. Inkomende en uitgaande berichten, een interne reactie en drie werkreacties van Daan met geboekte tijd. Gekoppeld aan de mislukte testuitvoering en aan `EX-4`. |
| `EX-2` Maak de navigatie toegankelijk met het toetsenbord | Open | Twee subtaken (`EX-5` tabvolgorde, `EX-6` zichtbare focusmarkering) en een analyse door Daan. |
| `EX-3` Werk de openingstijden bij | Afgerond | Een afsluitende reactie vermeldt welke pagina's zijn aangepast. |
| `EX-4` Controleer de tekst van de bevestigingsmail | Open | Gekoppeld aan `EX-1`, met een concepttekst die het team kan beoordelen. |

### Dialoog op EX-1

| Richting | Bericht |
|---|---|
| Inkomend · klant | Hallo, ik heb vanochtend het contactformulier ingevuld. De website zei dat het bericht was verzonden, maar ik heb geen bevestigingsmail gekregen. Is mijn aanvraag aangekomen? |
| Uitgaand · support | Hoi Sam, je aanvraag is binnen. Bedankt voor je melding. Wil je laten weten hoe laat je het formulier ongeveer hebt verstuurd en of de bevestiging misschien in je spammap staat? |
| Inkomend · klant | Rond 09.15 uur. Ik heb mijn spammap gecontroleerd. Daar staat ook niets. |
| Interne reactie · tester | Gereproduceerd met een testadres. De inzending wordt opgeslagen en de pagina toont een bevestiging. Er komt geen mail aan. Zie de mislukte testuitvoering in *Voorbeeld met tests*. |
| Uitgaand · support | Dank je, Sam. We hebben het probleem kunnen reproduceren. Je hoeft het formulier niet opnieuw in te vullen. We laten het weten zodra de bevestigingsmail weer werkt. |
| Interne reactie · ontwikkelaar | Oorzaak gevonden, oplossing klaar, en de kandidaatversie op de demoservers gezet (drie reacties met tijd). |

Het antwoord van Sam komt via de echte mailverwerking binnen en staat in dezelfde draad als de
uitgaande berichten. De uitgaande berichten zijn nooit verstuurd.

## Example with tests (TEST)

| Testcase | Stappen en verwacht resultaat | Voorbeeldresultaat |
|---|---|---|
| Geldige inzending | Vul alle verplichte velden geldig in en verstuur: er verschijnt een bevestiging. Kijk in de mailbox: er is precies één bevestigingsmail. | `TEST-1` **Mislukt** bij stap 2, met de notitie *zie EX-1*, en gekoppeld aan `EX-1`. |
| Ongeldig e-mailadres | Vul `naam@` in en probeer te versturen. Het veld toont een foutmelding en het formulier wordt niet verzonden. | `TEST-2` **Geslaagd.** |
| Bediening met het toetsenbord | Doorloop het formulier met Tab en verstuur met Enter. Alle velden zijn bereikbaar, de focus blijft zichtbaar en de volgorde is logisch. | `TEST-3` **Nog niet uitgevoerd.** De gebruiker kan zelf een resultaat vastleggen. |
| Bevestigingsmail na de oplossing | Verstuur het formulier op de demo-omgeving met een testadres. Op dat adres komt precies één bevestigingsmail aan. | Nog niet gebruikt in TEST; een kopie in PROC is de hertest in het releaseproces. |

## Example with processes (PROC)

Vier procesdefinities en vier lopende of afgeronde processen. Ze laten stappen naast elkaar zien
(een stap kan op meer stappen wachten), rollen als uitvoerder, een afwijzing met heropenen, een
escalatie en een overgeslagen stap. *Testers* is alleen Tess en *Budget managers* alleen Lotte,
dus een stap voor die rol gaat zonder vraag bij de start naar hen.

### Start van nieuwe medewerker Alex (proces *Nieuwe medewerker*)

Na de startdatum splitst het proces in twee takken die samenkomen bij de eerste werkdag.

| Stap | Uitvoerder | Na | Stand |
|---|---|---|---|
| Startdatum en begeleider bevestigen | Hanna | | Afgerond: Robin is de begeleider. |
| Accounts aanmaken | Ivo | startdatum | Afgerond. |
| Laptop klaarmaken | Ivo | accounts | Actief, met een termijn; wacht in het verhaal op de laptopaankoop. |
| Bureau, pas en sleutels regelen | Bas | startdatum | Afgerond. |
| Eerste werkdag plannen | Lotte | laptop **en** werkplek | Wacht. |
| Inloggen en de toegang controleren | Alex | eerste werkdag | Wacht. |
| Eerste week evalueren | Lotte | toegang | Wacht. |

### Laptop voor Alex (proces *Aanvraag voor een aankoop*)

| Stap | Uitvoerder | Stand |
|---|---|---|
| Offerte opvragen | initiatiefnemer (Ivo) | Afgerond: ontwikkellaptop van 2.450 euro. |
| Budget goedkeuren | rol *Budget managers* (Lotte) | **Afgewezen** (*Won't Fix*): te duur, vraag het standaardmodel. Het proces is geëscaleerd en wacht op Ivo. |
| Bestelling plaatsen | Ivo | Wacht. |
| Levering ontvangen en controleren | initiatiefnemer | Wacht. |

### Contactformulier vrijgeven en demonstreren (proces *Vrijgave en overdracht aan marketing*)

| Stap | Uitvoerder | Na | Stand |
|---|---|---|---|
| Release-inhoud vastleggen | initiatiefnemer (beheerder) | | Afgerond. |
| Acceptatietests uitvoeren | rol *Testers* (Tess) | inhoud | Eerst **afgewezen** vanwege `EX-1`; de beheerder licht toe en heropent; daarna geaccepteerd met `EX-1` als bekend probleem. |
| Releasepackages bouwen en vastleggen | Daan | acceptatie | Afgerond: 2.4.0-rc2. |
| Kandidaatversie op de demoservers installeren | Bas | packages | Afgerond. |
| Release notes schrijven | Pim | packages | Afgerond, naast de demo-installatie. |
| Installatie en klantdialoog op demo controleren | rol *Testers* (Tess) | demo-installatie | Actief, met de hertest *Bevestigingsmail na de oplossing* als testuitvoering op de stap. |
| Vrijgave goedkeuren | initiatiefnemer | democontrole **en** release notes | Wacht. |
| Aankondiging schrijven | Mila | goedkeuring | Wacht. |
| Demoscript en screenshots bijwerken | Pim | goedkeuring | Wacht, naast de aankondiging. |
| Aankondiging publiceren | Mila | aankondiging **en** demoscript | Wacht. |

### Publiceer de aangepaste openingstijden (proces *Website-update*)

Afgerond. Na de voorbereiding lopen de tekstreview (Robin) en de Engelse pagina (Hanna) naast
elkaar; Bas (beheer) publiceert als beide klaar zijn. *Gedrukte folder bijwerken* is door
Eva overgeslagen met de reden *Dit seizoen geen nieuwe folders*. De laatste reactie verwijst naar
`EX-3`.

## Budgetten en tijd

Lotte stelt als budgetbeheerder de budgetten en uurtarieven in. Tijd wordt geboekt bij reacties
en bij het afronden van processtappen.

| Project | Budget | Tijd verplicht | Uurtarieven | Geboekt |
|---|---|---|---|---|
| EX | € 2.500 | nee | Robin 65, Tess 75, Daan 90, Eva 60 | ruim 13 uur, € 1.129,58 (Daan het meest, aan `EX-1`) |
| TEST | € 1.200 | **ja** | Tess 75, Daan 90, beheerder 80 | 1 uur 20 minuten van Tess bij de testuitvoeringen |
| PROC | geen | nee | geen | bijna 20 uur bij de processtappen, zonder kosten (geen tarief) |

In TEST kan alleen wie een tarief heeft een reactie plaatsen. De budgetpagina toont de andere
voorbeeldpersonen als *geblokkeerd*. In PROC laat de tijd zien hoeveel werk een proces kost, ook
zonder budget.
