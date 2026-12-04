# Plan: the help guides in the user's language

Status: decided and built (2026-12-03), to be tried. Follows [plan-i18n.md](plan-i18n.md), section *Next*.
Branch: `plan/help-i18n`.

## Why

The web interface, the messages and the mails are translated, but the guides under **Help**
are English only; a non-English user sees the note *"The guides are in English."* This plan
makes it possible to ship translated guides. It does not translate them: that is the work of
translators, file by file. The Dutch `taskwarrior.md` is the first, as an example.

## What exists today

- `HelpDocs` renders the guides from `docs/*.md`, which the build copies into the jar at
  `help/`. The user guide is `user-guide.md` + `taskwarrior.md`, the administrator guide
  `installation.md` + `single-sign-on.md`.
- Heading anchors are made from the heading's text (`#formatting-text-with-markdown`); headings
  of the second and later files of a guide get the file name as prefix
  (`#taskwarrior--configuration`). The web links to these anchors (`HelpHint`, the importer
  pages, the Markdown editor), and the guides link to each other's anchors.
- The help search searches the page as loaded.

## Decisions

1. **Storage:** `docs/i18n/<language>/<file>.md`, e.g. `docs/i18n/nl/taskwarrior.md`. Relative
   links between guides keep working, in BuggyWuggy and when browsing the repository.
2. **Fallback per file:** a guide is put together per file: the translation when there is one,
   otherwise the English file. The language falls back as everywhere: `nl-be` → `nl` → `en`.
3. **Fixed anchors:** a translated heading can carry the English anchor:
   `## Configuratie {#configuration}`. The `{#…}` is removed from the text and becomes the
   heading's id (with the file prefix, as before). A heading without it gets an id from its
   translated text. Every anchor that the web or a guide links to must exist in every
   translation that is up to date (test).
4. **Outdated translations:** the first line of a translation names the English version it was
   made from: `<!-- source: taskwarrior.md 3f2a9c1e -->`, the git blob id of the English file
   (`git hash-object docs/taskwarrior.md`, at least 7 characters). The server calculates the
   same id; when they differ the translation is *outdated*: it is still shown, with a note and
   a link to the English version. The build does not fail on it.
   `git cat-file -p <old> | diff -u - docs/<file>` shows what changed in English.
5. **Example:** only `taskwarrior.md` is translated (Dutch), as a working example.
6. **Machine translations** (2026-12-03): the other guides are translated by a local model
   outside this repository. Such a file ends its source line with `machine`
   (`<!-- source: x.md <id> machine -->`); `HelpPart.machine` and a line in the help page's
   note (*machine-translated and not yet checked by a person; corrections are welcome*) say
   so, until a person who has read it removes the word.

## Design

- **API:** `GET /api/v1/help/{page}?lang=<code>`. Without `lang` the user's language (as for
  the rest of the interface); `lang=en` always gives the English guide. `HelpPage` gets
  `language` and `parts`: per file its `file`, `title` (first heading), `anchor` (its id),
  `language` and `outdated`. Each file's `<section>` gets `lang`.
- **Web:** the help page asks for the language of the interface, or English with `?lang=en` in
  the address. A switch *Nederlands | English* (the language's own name) above the guide when
  the interface is not English. Notes: all parts English → *"The guides are in English."* as
  before; otherwise one note listing the parts that are not translated or are outdated, each a
  link to its place, and for outdated ones the way to the English version.
- **Links:** in a translation, a link to another guide file (`user-guide.md#linking-issues`)
  leads to that guide in the same language; a link to another file of the repository is
  resolved from the translation's own directory (`../../domain-model.md`), as the repository
  does.
- **Coverage:** Administration → E-mail → Languages shows per language *Help n of 4* (and how
  many are outdated). `scripts/help-translation-status.sh` lists per language the missing and
  outdated files, with the command that shows what changed in English for each outdated one.
- **Docs:** `docs/translating.md` gets the guides; `docs/plan-i18n.md` points here.

## Tests

- `HelpDocsTest`: fallback per file, `{#…}` anchors, links in a translation, outdated
  detection, the source line not shown; the link check of every guide in every language.
- `HelpTranslationsTest`: every translation belongs to a guide file, has a valid source line, and
  (when up to date) has every anchor that the web and the guides link to.
- `HelpIntegrationTest`: `lang`, the user's language; `UserLocaleIntegrationTest`: coverage in
  the admin language list.
- Web: `lib/helpLanguage.test.ts`, which files get a note, and the language names.

## Trying it

`scripts/try-branch.sh` with `scripts/seed/help-i18n.sh` (users *anna* in Dutch, *piet* in
German, *jan* in English) and the checklist `docs/checklists/help-i18n.md`.
