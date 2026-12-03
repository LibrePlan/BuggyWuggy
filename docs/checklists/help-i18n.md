# Checklist: the help guides in the user's language

Manual test of [plan-help-i18n.md](../plan-help-i18n.md), on the try server of
`plan/help-i18n` (`scripts/try-branch.sh`, seed `scripts/seed/help-i18n.sh`). Passwords:
`buggywuggy-try` for the seeded users, `admin` / `buggywuggy-admin`. Use a private window per
user.

## The Dutch guides (anna)

All four files are in Dutch: `taskwarrior.md` read by a person, `user-guide.md`,
`installation.md` and `single-sign-on.md` machine translations not yet read (`machine` in their
first line).

1. Log in as `anna` and open **Help → Gebruikershandleiding**. Above the guide: a switch
   *Nederlands | English* (Nederlands chosen) and a grey note *Over de vertaling van deze
   handleiding:* with one line, *BuggyWuggy Gebruikershandleiding: machinaal vertaald en nog
   niet door een mens nagekeken; verbeteringen zijn welkom*. *TaskWarrior-urgentie* is not in
   the note. The note's link jumps to the top of that chapter.
2. Both chapters are Dutch, with Dutch headings in the table of contents (*Koppelingen tussen
   issues*, *Configuratie*, *De termen*). No `{#…}` and no `source:` line are visible anywhere.
3. Click the links in *TaskWarrior-urgentie*: *Inhoud* items jump to the right headings; *de
   gebruikershandleiding* (under *Blokkeren*) jumps to *Koppelingen tussen issues*; *de
   installatiehandleiding* opens the administrator guide at *Configuratiebestand* (anna gets
   "no access" there: she is no administrator, as before; try it as admin, step 9).
4. The address `/help/user-guide#taskwarrior--configuration` (as linked from the
   administrator guide) opens the Dutch chapter at *Configuratie*.
5. Search for `coëfficiënt`: the results are in *TaskWarrior-urgentie*. Search for
   `urgentie`: both chapters match.
6. Choose **English** in the switch: the address gets `?lang=en`, the whole guide is English,
   the note is gone. Reload: still English. Choose **Nederlands**: Dutch again, `?lang=` gone.

## German (piet)

7. Log in as `piet` and open the user guide: the switch *Deutsch | English* and a grey note
   *Zur Übersetzung dieses Handbuchs:* with two lines, *BuggyWuggy Benutzerhandbuch* and
   *TaskWarrior Dringlichkeit*, each *maschinell übersetzt und noch nicht von einem Menschen
   geprüft; Korrekturen sind willkommen*. Every language of the interface now has translated
   guides; the note *Die Guides sind auf Englisch.* for a language without them is covered by
   `HelpDocsTest` (with `fy`).

## English (jan)

8. Log in as `jan`: the user guide has no switch and no note.

## Administrator

9. Log in as `admin` (English), set the profile language to *Nederlands* and open **Help →
   Beheerdershandleiding**: the switch *Nederlands | English*, both chapters in Dutch
   (*Installatiehandleiding van BuggyWuggy*, *Single Sign-On (OpenID Connect)*), and the grey
   note lists both as machine translated. Follow the link to *TaskWarrior-urgentie* in the
   installation guide: it opens the Dutch chapter. Set the profile language back to English.
10. **Administration → E-mail → Languages**: every language, English included, shows
    *Help 4 of 4* (green).

## An outdated translation

11. Stop the try server, add a sentence to `docs/taskwarrior.md` (the English one) and start
    with `scripts/try-branch.sh --working-tree`.
12. As `anna`: the note on the user guide is yellow and now also lists *TaskWarrior-urgentie*:
    *vertaald van een oudere Engelse versie…*, with a button *De Engelse versie lezen* that
    switches to English. The Dutch chapter is still shown.
13. As `admin`: Nederlands shows *Help 4 of 4, 1 outdated* (yellow).
14. Run `scripts/help-translation-status.sh`: `nl` lists `taskwarrior.md` as outdated with a
    command under *what changed*; running it shows your added sentence.
15. Undo the change: `git checkout docs/taskwarrior.md`.

## A machine translation

16. Add ` machine` to the first line of `docs/i18n/nl/taskwarrior.md`
    (`<!-- source: taskwarrior.md 1051537… machine -->`) and restart with `--working-tree`.
17. As `anna`: the note now also lists *TaskWarrior-urgentie: machinaal vertaald en nog niet
    door een mens nagekeken; verbeteringen zijn welkom*. `scripts/help-translation-status.sh nl` says
    *(machine translation, not yet read)*.
18. Undo the change: `git checkout docs/i18n/nl/taskwarrior.md`.
