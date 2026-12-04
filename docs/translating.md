# Translating BuggyWuggy

BuggyWuggy is translated with files only: adding a language needs no change to the code. This
page says which files there are, how they are checked, and which words the Dutch translation
uses. How users get their language is in the
[Installation Guide](installation.md#languages).

## The files

| What | English (the source) | A translation, e.g. Dutch |
|---|---|---|
| Web interface | `web/src/locales/en.json` | `web/src/locales/nl.json` |
| Server messages (errors, validation, texts in mails) | `server/src/main/resources/i18n/messages.properties` | `messages_nl.properties` |
| Built-in mail templates | `server/src/main/resources/mail-templates/en/` | `mail-templates/nl/` |
| Built-in process templates | `server/src/main/resources/process-templates/en/` | `process-templates/nl/` |
| Help guides | `docs/user-guide.md`, `docs/taskwarrior.md`, `docs/installation.md`, `docs/single-sign-on.md` | `docs/i18n/nl/user-guide.md`, … |
| Example projects of a new installation | `server/src/main/resources/example-data/en/examples.yaml` | `example-data/nl/examples.yaml` |

A language code is lower case, such as `de` or `pt-br`; a properties file uses an underscore
there (`messages_pt_BR.properties`). A regional variant falls back to its base language
(`nl-BE` uses the Dutch files), and every text that a translation lacks is shown in English.

**Web interface:** the web finds every `locales/<code>.json` by itself and downloads only the
language in use. Texts are i18next JSON: `{{name}}` is a placeholder, keys ending in `_one`
and `_other` are plural forms (a language with other plural rules, such as Polish, also gets
`_few` and `_many`, as `Intl.PluralRules` names them), and tags like `<issue>…</issue>` mark a
link or bold text and stay as they are.

**Server messages** are Java `MessageFormat`: `{0}` is a placeholder, and in a message with a
placeholder a single quote is written twice (`''{0}''`). Save the file as UTF-8.

**Mail templates** are HTML with keywords between double braces; translate the text around
the keywords, never the keywords themselves.

**Example projects** tell a story in YAML. Translate only the texts (`name`, `description`,
`summary`, `text`, `subject`, `action`, `expected`, `note`); everything else (keys, people,
times, references) stays exactly as in English. Without a translation, a new installation in
that language gets the English examples.

## The state of every language

`scripts/translation-status.sh` prints one line per language: the interface (the web, and the
server's messages, mail templates and process templates), the help guides and the example
projects, each complete, missing or outdated. Outdated means that the English file changed in
a later commit than the translation. `scripts/translation-status.sh de nl` shows only those
languages, also one that has no translation yet.

## Adding a language

1. Copy the English files to the names of the new language (table above) and translate them.
2. Run the checks: `./mvnw -pl server -am test -Dtest=TranslationsTest` and, in `web/`,
   `npx vitest run src/locales`. They fail when a key, placeholder, plural form, mail template
   or process template is missing or different from English.
3. To ship the language, add it to the `language` table in a new database migration
   (`insert into language (code, name, enabled, is_default) values ('de', 'Deutsch', true, false)`).
   Administrators of an existing installation can also add it themselves under
   **Administration → E-mail → Languages**.

The checks run for every language that has a messages file, so a shipped translation stays
complete: whoever adds an English text adds the translations in the same change.

## The help guides

The guides under **Help** are long and change often, so they are translated per file and need
not be complete: a guide shows each file in the user's language when it is translated, and
in English otherwise. The checks above do not require them. Details are in
[plan-help-i18n.md](plan-help-i18n.md); the Dutch `docs/i18n/nl/taskwarrior.md` is an example.

- **The source line.** The first line of a translation says which English version it was made
  from, by its git blob id:

  ```
  <!-- source: taskwarrior.md 1051537f8ebe9ec5f0d11eda9219fe7569e804d6 -->
  ```

  `git hash-object docs/taskwarrior.md` gives the id. When the English file changes, the
  translation is *outdated*: it is still shown, with a note and a link to the English text.
- **Machine translations.** A translation made by a program ends its source line with
  `machine` (`<!-- source: taskwarrior.md 1051537… machine -->`); the help page then says it
  is machine-translated and not yet checked. Whoever has read and corrected the file removes
  the word.
- **Anchors.** Links in BuggyWuggy and between the guides point at headings by their English
  anchor. Keep it by ending the translated heading with `{#anchor}`:

  ```
  ## Configuratie {#configuration}
  ```

  The anchor is the English heading in lower case, with hyphens for spaces. Headings that
  nothing links to may go without; `HelpTranslationsTest` names every anchor that is missing
  in an up-to-date translation.
- **Links.** Links to another guide file stay as they are (`user-guide.md#linking-issues`)
  and lead to that guide in the same language. Other files of the repository are reached
  from `docs/i18n/<language>/`, so `../../domain-model.md` and `../../systemd/buggywuggy.env`.
- **Status.** `scripts/help-translation-status.sh [language]` lists per language which files
  are up to date, outdated or missing. For an outdated file it prints the command that shows
  what changed in English, and the new source line.
- **Checks.** `./mvnw -pl server -am test -Dtest='HelpDocsTest,HelpTranslationsTest'`.

## No texts outside the translation files

Every text a user reads comes from the files above. The web test
(`web/src/locales/locales.test.ts`) fails on text written straight in JSX, between tags or in
attributes such as `label`, `title`, `placeholder` and `aria-label`; use `t('…')` instead.
Abbreviations (`HTML`, `SHA-256`), example addresses and product names are allowed.

Names that administrators type (issue types, statuses, priorities, resolutions, project roles,
process definitions) are installation data and are not translated.

## Dutch words

The Dutch translation addresses the user with *je*, and keeps these terms:

| English | Dutch |
|---|---|
| issue | issue (*het issue*) |
| comment | reactie |
| assignee / assign | toegewezene / toewijzen |
| assignee group | toegewezen groep |
| reporter | melder |
| watcher / watch | volger / volgen |
| attachment | bijlage |
| link (between issues) | koppeling |
| summary / description | samenvatting / omschrijving |
| resolution / resolved | oplossing / opgelost |
| due date | vervaldatum |
| sub-task / parent | subtaak / bovenliggend issue |
| epic, component, label, status, workflow | epic, component, label, status, workflow |
| board / column / swimlane | bord / kolom / baan |
| transition | overgang |
| restricted / viewers | afgeschermd / kijkers |
| project lead | projectleider |
| project role / permission / permission scheme | projectrol / recht / rechtenschema |
| administrator / system administrator | beheerder / systeembeheerder |
| template | sjabloon |
| test case / test run / test step | testcase / testrun / teststap |
| process / step / initiator | proces / stap / initiator |
| time spent / cost rate / budget manager | bestede tijd / uurtarief / budgetbeheerder |
| two-factor login | tweestapsverificatie |
| recovery code | herstelcode |
| API token, webhook, single sign-on | API-token, webhook, single sign-on |
| open source software | open source software (never *gratis software*) |
