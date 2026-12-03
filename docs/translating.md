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
