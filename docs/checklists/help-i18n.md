# Checklist: the help guides in the user's language

Manual test of [plan-help-i18n.md](../plan-help-i18n.md), on the try server of
`plan/help-i18n` (`scripts/try-branch.sh`, seed `scripts/seed/help-i18n.sh`). Passwords:
`buggywuggy-try` for the seeded users, `admin` / `buggywuggy-admin`. Use a private window per
user.

## A partly translated guide (anna, Dutch)

1. Log in as `anna` and open **Help → Gebruikershandleiding**. Above the guide: a switch
   *Nederlands | English* (Nederlands chosen) and a grey note *Deze handleiding is nog niet
   helemaal vertaald:* with one line, the first chapter of the user guide, *nog niet vertaald,
   getoond in het Engels*. The note's link jumps to the top of that chapter.
2. Scroll to (or click in the table of contents) **TaskWarrior-urgentie**: that chapter is
   Dutch, with Dutch headings (*Configuratie*, *De termen*) in the table of contents. The
   other chapters are English. No `{#…}` and no `source:` line are visible anywhere.
3. Click the links in the Dutch chapter: *Inhoud* items jump to the right headings; *de
   gebruikershandleiding* (under *Blokkeren*) jumps to *Linking issues*; *de
   installatiehandleiding* opens the administrator guide at *Configuration file* (anna gets
   "no access" there: she is no administrator, as before; try it as admin, step 9).
4. The address `/help/user-guide#taskwarrior--configuration` (as linked from the
   administrator guide) opens the Dutch chapter at *Configuratie*.
5. Search for `coëfficiënt`: the results are in the Dutch chapter. Search for `urgency`: the
   English chapter and the Dutch API section match.
6. Choose **English** in the switch: the address gets `?lang=en`, the whole guide is English,
   the note is gone. Reload: still English. Choose **Nederlands**: Dutch again, `?lang=` gone.

## Nothing translated (piet, German)

7. Log in as `piet` and open the user guide: the switch is absent, and the note says *Die
   Guides sind auf Englisch.* (as before this plan). Choosing nothing else is needed.

## English (jan)

8. Log in as `jan`: the user guide has no switch and no note.

## Administrator

9. Log in as `admin` (English), set the profile language to *Nederlands* and open **Help →
   Beheerdershandleiding**: the switch is absent (no file of it is translated) and the note
   says the guides are in English. Follow the link to *TaskWarrior urgency* in the
   installation guide: it opens the Dutch chapter. Set the profile language back to English.
10. **Administration → E-mail → Languages**: English *Help 4 of 4* (green), Nederlands
    *Help 1 of 4* (grey), the other languages *Help 0 of 4*.

## An outdated translation

11. Stop the try server, add a sentence to `docs/taskwarrior.md` (the English one) and start
    with `scripts/try-branch.sh --working-tree`.
12. As `anna`: the note on the user guide is yellow and also lists *TaskWarrior-urgentie*:
    *vertaald van een oudere Engelse versie…*, with a button *De Engelse versie lezen* that
    switches to English. The Dutch chapter is still shown.
13. As `admin`: Nederlands shows *Help 1 of 4, 1 outdated* (yellow).
14. Run `scripts/help-translation-status.sh`: `nl` lists `taskwarrior.md` as outdated with a
    command under *what changed*; running it shows your added sentence.
15. Undo the change: `git checkout docs/taskwarrior.md`.

## A machine translation

16. Add ` machine` to the first line of `docs/i18n/nl/taskwarrior.md`
    (`<!-- source: taskwarrior.md 1051537… machine -->`) and restart with `--working-tree`.
17. As `anna`: the note lists *TaskWarrior-urgentie: machinaal vertaald en nog niet door een
    mens nagekeken; verbeteringen zijn welkom*. `scripts/help-translation-status.sh nl` says
    *(machine translation, not yet read)*.
18. Undo the change: `git checkout docs/i18n/nl/taskwarrior.md`.
