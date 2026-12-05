# Checklist: importing a whole server

Manual test of [plan-server-import.md](../plan-server-import.md) with `scripts/try-branch.sh`
(seed: `scripts/seed/server-import.sh`: the user alice, alice@example.org) and
`scripts/try-mantis.sh start --projects 55` (a throwaway MantisBT with 58 projects: Operations,
Web Shop, its subproject Web Shop Mobile, and Team 1 … Team 55, every third one private; each
team has two issues, the second asks "Does #1 affect us?"). Log in as the administrator of the
script's output. Run the commands from the root of the checkout.

Start MantisBT first, then `scripts/try-branch.sh --working-tree`. The API token of the
MantisBT administrator is printed by try-mantis.sh.

## A new migration

- [ ] **Administration → Import** has a section *Server migrations* with *New server
      migration* and a circled "?" that opens the admin guide at *A whole server*.
- [ ] New server migration: kind *MantisBT*, address `http://127.0.0.1:18095`, the token.
      *Create* is disabled (with a "?") until **Test connection** succeeds.
- [ ] Create: the page of the migration lists 58 projects, all *Not started*. Private ones
      have a badge *private* and access *Own people only*; the others *Everyone*.
- [ ] Proposed keys: Operations → OPE, Web Shop → WS, Web Shop Mobile → WSM, Team 10 → T10
      (numbers stay whole); no two proposals are the same.
- [ ] The line under the header: *Token kept (encrypted) until …* (24 hours from now).
- [ ] **Target…** on Web Shop: change the key to `SHOP`; save; the row shows *New: SHOP · Web Shop*.
- [ ] **Skip** on Team 55: the row greys out, its *Import* is disabled with a "?"; **Include** undoes it.

## Importing

- [ ] *Select all*, **Import selected (58)**: one runs, the others are *Waiting* with their
      place in the queue; **Remove from queue** on one waiting row makes it *Not started*.
- [ ] Reload the page halfway: the same picture (the state comes from the server).
- [ ] While it runs, *Delete migration* and *Finish migration* are disabled.
- [ ] At the end: *58 of 58 done* (or 57 with the removed one), issues imported counted.
- [ ] A team project, e.g. T3 (private): the people in it (administrator, bob) have the role
      Users; the group *users* has no role. A public team: the default roles.
- [ ] Tab **Mapping**: the labels with what they became, the people (administrator, bob, alice)
      each once, matched to one account for the whole migration.

## Afterwards

- [ ] **Update references**: a job *Update references* (not "*") in the status line; after it,
      issue 2 of each team says *Does WS-1 affect us?* (SHOP-1 when renamed) instead of a link.
- [ ] **Again** on a done project: it imports again without duplicates.
- [ ] **Forget token**: the box asks for the token; Import and Refresh are disabled with a "?".
      Enter it again: it works again.
- [ ] **Finish migration** (confirm): the page is read-only, the token is gone, the list on
      Administration → Import shows it as *Finished*.
- [ ] The texts in Dutch and one other language.
- [ ] Backup and restore: after a restore the migration is still there, but asks for the token.
