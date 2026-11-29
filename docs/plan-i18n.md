# Plan: the web interface and e-mails in the user's language

Status: proposal (2026-11-29), decisions open. Branch: `plan/i18n`.

## Why

BuggyWuggy already speaks two languages, but not in the same places. A Dutch user picks
*Nederlands* in their profile and gets Dutch e-mails, while the web interface stays English. If
their browser happens to ask for Dutch, they also get Dutch error messages inside that English
interface. The profile even says so: *"Language of the e-mails you get. The web interface is in
English for now."* The goal is **one language per user, used everywhere they read BuggyWuggy
texts**: the web interface, the messages the server sends back, and the e-mails. Adding a
language should also be a matter of adding translation files, without touching code.

## What exists today

| part | where | language comes from |
|---|---|---|
| Web interface | `web/src/i18n.ts`, i18next + react-i18next, `web/src/locales/en.json` (~1,760 texts, 32 plural forms) | fixed `lng: 'en'` |
| Dates, numbers, money in the web | `web/src/lib/format.ts`, `Intl.*` with `i18n.language` | follows the web language (so English now) |
| Server messages (errors, validation, process template texts, import status) | `i18n/messages.properties` (416 keys), `messages_nl.properties` (231 keys, so ~185 missing) | `LocaleContextHolder`: Spring's default `AcceptHeaderLocaleResolver`, so the **browser** |
| E-mail notifications | `mail-templates/{en,nl}/*.html` (11 each), admin overrides in `mail_template`, `MailTemplateService.effective` | the **profile** (`user_account.locale`), resolved by `LanguageService.resolve` (exact → base language → default language) |
| Languages | `language` table (V12): `en` (default), `nl`; admin can add languages, enable/disable them and pick the default | — |
| Help (user guide, admin guide) | `docs/user-guide.md` and similar, rendered by the server | English only |
| Installation data (issue types, priorities, statuses, roles, …) | seeded in English (V9 and later) | not translated (earlier decision: installation data is not translated) |

Mails to external contacts (`ExternalReplies`) contain only the comment, the author and the issue
key, with no fixed text, so nothing to translate there. The feedback mail goes to the BuggyWuggy
project and stays English.

## Proposal

### 1. One language, picked in this order

For **a logged-in user**:

1. the language in their profile, if that language is enabled;
2. otherwise the first of the browser's languages (`navigator.languages` /
   `Accept-Language`) that is enabled, exact match first, then the base language (`nl-BE` → `nl`);
3. otherwise the installation's default language.

**Before logging in** (the login page, the password reset page) steps 2 and 3 apply. A small
language menu on the login page lets someone pick another language; that choice is kept in the
browser (`localStorage`) and is ignored once a profile language is set.

**E-mails** have no browser, so they use step 1 and then step 3, as today (decision 2).

The profile field becomes *"Language: the language of the web interface and of your e-mails.
Empty: the language of your browser (web) or the default language (e-mails)."* Changing it
switches the interface right away, without reloading.

### 2. The server uses the same language

A `UserLocaleResolver` (Spring `LocaleResolver`) replaces the default one and follows the same
order: profile language → `Accept-Language` → default language, limited to the enabled languages.
So error and validation messages always match the interface, including for API tokens
(the token's user's profile). The web sends `Accept-Language: <current language>` on every API
request, so the not-logged-in pages also get messages in the language the user picked on the
login page.

`LanguageService.resolve` gets a variant that takes a list of language tags (for
`Accept-Language`), so the resolver and the mails share one matching rule.

### 3. The web loads translations as needed

- `i18n.ts` finds every `locales/*.json` by itself (`import.meta.glob`, lazy): one chunk per
  language, only the current one is downloaded. English stays in the main bundle, as fallback
  (`fallbackLng: 'en'`: a text missing in a translation shows in English, never as a key).
- On start the app asks the server for the enabled languages (`GET /api/v1/languages`, already
  there) and the user's profile, picks the language (section 1) and calls
  `i18n.changeLanguage`.
- `<html lang="…">` follows the language (screen readers, hyphenation, spelling checks).
- Formats follow automatically: `format.ts`, currency in `TimeBudgetPanel` and `LicensePage`
  already use `i18n.language`. The due date input is checked to use the language for month and
  day names.

### 4. Dutch complete

- `web/src/locales/nl.json`: all ~1,760 texts translated, plural forms included.
- `messages_nl.properties`: the ~185 missing keys added.
- The existing Dutch terms are kept: *issue*, *project*, *sjabloon*, *toegewezene*, *reactie*,
  *bijlage*, `je` (not `u`). A short glossary goes into `docs/translating.md` (section 7), so
  later texts and other translators use the same words (decision 3).

### 5. A check that keeps translations complete

`scripts/ci/check-translations.sh` (called from `ci.yml` and `scripts/ci-local.sh`), fails when,
for a **shipped** language (now `nl`):

- a key in `en.json` or `messages.properties` is missing from the translation, or the
  translation has a key English does not have (left over after a rename);
- the placeholders differ (`{{name}}` in i18next, `{0}` in properties);
- a plural key misses a form the language needs (`_one`/`_other` for Dutch);
- a built-in mail template exists in `mail-templates/en/` but not in the language's directory,
  or uses other keywords.

The web lint also fails on texts in TSX that are not translated: an ESLint rule
(`i18next/no-literal-string`, JSX text only) in `web/`, with an allow list for things like `·` and
`BuggyWuggy`. The rule is turned on after a one-time sweep for the few literal texts that exist.

### 6. Admin → Languages shows what is translated

Per language: *web interface 100 %*, *server messages 100 %*, *mail templates 11 of 11*,
computed from the files at startup. A language without a web translation can still be enabled
(for mails written by the admin), with the note *The web interface is shown in English for this
language*: the admin sees why, instead of wondering (in line with "disabled, not hidden").

### 7. Adding a language: documentation

`docs/translating.md` (linked from `CONTRIBUTING.md`): copy `en.json` to `xx.json`,
`messages.properties` to `messages_xx.properties`, `mail-templates/en/` to `mail-templates/xx/`;
run the check; add the language under Admin → Languages (or in a migration, if it is to be
shipped). Plus the glossary of section 4.

### Not in this plan

- **Translating installation data** (issue type, status, priority and role names, process
  definitions): these are the installation's own words and stay as the admin typed them, as
  decided earlier for roles.
- **The help guides** in Dutch (decision 4).
- Right-to-left languages.

## Steps

1. **Server**: `UserLocaleResolver`, `LanguageService.resolve(List<String>)`, profile help text
   in `messages*`; tests: a user with `nl` gets Dutch errors whatever the browser sends, without a
   profile language `Accept-Language` decides, a disabled language falls back to the default.
2. **Web**: lazy `locales/*.json`, language choice of section 1, `Accept-Language` header on API
   calls, `<html lang>`, language menu on the login page, instant switch from the profile.
3. **Dutch**: `nl.json` complete, `messages_nl.properties` complete.
4. **Check**: `check-translations.sh` in CI and ci-local, ESLint rule plus the sweep.
5. **Admin → Languages**: coverage per language and the note.
6. **Docs**: `docs/translating.md`, `CONTRIBUTING.md`, user guide (profile language).
7. **Try**: `scripts/seed/i18n.sh` (users *anna* with `nl`, *piet* with no language, *jan* with
   `en`; a few issues with comments so mails and plurals show) and `docs/checklists/i18n.md`.

## Open decisions

1. **Browser language when the profile is empty**: follow the browser (proposed), or always the
   installation default? Following the browser is what most users expect; the default is more
   predictable for an organisation that wants one language.
2. **Mails when the profile is empty**: the default language (proposed), or remember the browser
   language of the last login and use that? Remembering is friendlier, but a mail's language then
   changes silently with the browser someone last used.
3. **Dutch terms**: keep *issue* (proposed, as in the current Dutch mails) or switch to
   *melding* / *bevinding*? And `je` (as now) or `u`?
4. **Help guides**: stay English with a note *"The guides are in English."* (proposed), or
   translate the user guide to Dutch as well (large, and needs to be kept up to date with every
   feature)?
5. **New installations**: keep seeding issue types and priorities in English (proposed), or seed
   them in the language chosen as default at first start?
