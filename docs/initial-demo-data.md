# Voorbeelddata voor nieuwe installaties

Bij de eerste ingebruikname krijgt een nieuwe installatie drie voorbeeldprojecten. Een klant meldt per e-mail dat de bevestiging van het contactformulier uitblijft. Het team reproduceert dat in een test en gebruikt het resultaat bij de beslissing om een softwareversie vrij te geven. Daarnaast bevat het procesproject voorbeelden van onboarding en een afgeronde website-update.

## Example project

| Issue | Status | Voorbeeldinhoud |
|---|---|---|
| `EX-1` Geen bevestigingsmail na inzending contactformulier | In uitvoering | Bug met hoge prioriteit, aangemaakt uit een e-mail van een klant. Het issue bevat inkomende en uitgaande berichten en een interne reactie. |
| `EX-2` Maak de navigatie toegankelijk met het toetsenbord | Open | Twee subtaken voor de tabvolgorde en een zichtbare focusmarkering. |
| `EX-3` Werk de openingstijden bij | Afgerond | Een afsluitende reactie vermeldt welke pagina’s zijn aangepast. |
| `EX-4` Controleer de tekst van de bevestigingsmail | Open | Gekoppeld aan `EX-1`, met een concepttekst die het team kan beoordelen. |

### Voorbeelddialoog op EX-1

| Richting | Bericht |
|---|---|
| Inkomend · klant | Hallo, ik heb vanochtend het contactformulier ingevuld. De website zei dat het bericht was verzonden, maar ik heb geen bevestigingsmail gekregen. Is mijn aanvraag aangekomen? |
| Uitgaand · support | Hoi Sam, je aanvraag is binnen. Bedankt voor je melding. Wil je laten weten hoe laat je het formulier ongeveer hebt verstuurd en of de bevestiging misschien in je spammap staat? |
| Inkomend · klant | Rond 09.15 uur. Ik heb mijn spammap gecontroleerd. Daar staat ook niets. |
| Interne reactie · tester | Gereproduceerd met een testadres. De inzending wordt opgeslagen en de pagina toont een bevestiging. Er komt geen mail aan. Zie de mislukte testuitvoering in *Example with tests*. |
| Uitgaand · support | Dank je, Sam. We hebben het probleem kunnen reproduceren. Je hoeft het formulier niet opnieuw in te vullen. We laten het weten zodra de bevestigingsmail weer werkt. |

De dialoog staat als voorbeeldgeschiedenis in de installatie, met het fictieve klantadres `sam@example.com`. Bij het aanmaken van de voorbeelddata wordt geen e-mail verstuurd.

## Example with tests

| Testcase | Stappen en verwacht resultaat | Voorbeeldresultaat |
|---|---|---|
| Geldige inzending | Vul alle verplichte velden geldig in en verstuur. Er verschijnt een bevestiging op het scherm en de afzender ontvangt één bevestigingsmail. | **Mislukt.** De schermbevestiging verschijnt, maar de mail ontbreekt. De bevinding verwijst naar `EX-1`. |
| Ongeldig e-mailadres | Vul `naam@` in en probeer te versturen. Het veld toont een foutmelding en het formulier wordt niet verzonden. | **Geslaagd.** |
| Bediening met het toetsenbord | Doorloop het formulier met Tab en verstuur met Enter. Alle velden zijn bereikbaar, de focus blijft zichtbaar en de volgorde is logisch. | **Nog niet uitgevoerd.** De gebruiker kan zelf een resultaat vastleggen. |
| Bevestigingsmail na de oplossing | Verstuur het formulier op de demo-omgeving met een testadres. Op dat adres komt precies één bevestigingsmail aan. | **Nog niet uitgevoerd.** De hertest is een voorwaarde voor vrijgave. |

## Example with processes

### Onboarding van een medewerker

**`PROC-1` · Start van nieuwe medewerker Alex**

| Stap | Verantwoordelijke | Resultaat in het voorbeeld |
|---|---|---|
| Startdatum en begeleider bevestigen | HR | Afgerond. De eerste werkdag en de begeleider zijn vastgelegd. |
| Laptop, account en toegangsrechten voorbereiden | IT | Afgerond. De apparatuur ligt klaar en de benodigde toegang is ingericht. |
| Eerste werkdag plannen | Teamleider | Actief. Kennismakingen en een korte productintroductie moeten nog worden ingepland. |
| Toegang controleren en introductie volgen | Medewerker en begeleider | Wacht op de eerste werkdag. |
| Eerste week evalueren | Teamleider | Gepland. Open punten krijgen een eigenaar en een vervolgdatum. |

### Een softwareproject afronden en overdragen aan marketing

**`PROC-2` · Contactformulier vrijgeven en demonstreren**

| Stap | Verantwoordelijke | Resultaat in het voorbeeld |
|---|---|---|
| Release-inhoud vastleggen | Projectleider | Afgerond. De lijst met wijzigingen en openstaande issues is beschikbaar. |
| Acceptatietests uitvoeren | Testteam | Afgerond met één open bevinding. `EX-1` verwijst naar de ontbrekende bevestigingsmail. |
| Releasepackages bouwen en vastleggen | Ontwikkeling | Afgerond voor de kandidaatversie. Versienummer, packages en buildresultaat staan bij het issue. |
| Kandidaatversie op de demoservers installeren | Beheer | Afgerond. De demo-URL’s en de geïnstalleerde versie zijn vastgelegd. |
| Installatie en klantdialoog op demo controleren | Testteam | Actief. Na de oplossing voert het team de bevestigingsmailtest opnieuw uit op de bijgewerkte kandidaatversie. |
| Vrijgave goedkeuren | Projectleider | Wacht op de hertest en de controle van de definitieve packages. |
| Release overdragen aan marketing | Productverantwoordelijke | Gepland. Marketing ontvangt de release notes, demo-URL’s, belangrijkste wijzigingen en bekende beperkingen. |
| Aankondiging en demo voorbereiden | Marketing | Gepland. Schrijf de aankondiging, maak screenshots en controleer of het demoscript past bij de vrijgegeven versie. |
| Aankondiging goedkeuren en publiceren | Marketing | Gepland. Laat de tekst beoordelen, plan publicatie en leg de gepubliceerde links vast. |

### Een website-update publiceren

**`PROC-3` · Publiceer de aangepaste openingstijden**

Dit proces is afgerond. De redacteur heeft de wijziging voorbereid, een collega heeft de tekst goedgekeurd en de beheerder heeft de update gepubliceerd en op de live pagina gecontroleerd. De afsluitende reactie verwijst naar `EX-3` en vermeldt wat er is gecontroleerd. De gebruiker kan de volledige geschiedenis van voorbereiding tot afsluiting bekijken.
