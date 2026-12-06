# Checklist: custom statuses per project

Manual test of [plan-board-statuses.md](../plan-board-statuses.md) with `scripts/try-branch.sh`
(seed: `scripts/seed/board-statuses.sh`). Passwords and keys are in the output of the script.

## As anna (administrator of TRY and OTHER)

- [ ] TRY → **Board**: a column *Review* with the bug in *In review* and the task in *Ready for
      testing*. Drag a card from *To Do* to *Review*: it gets one of the two statuses.
- [ ] **Project settings → Board**: the text about the project's own workflow scheme, the
      custom statuses with **Add status**. **Use the default board** is not offered while TRY has
      custom statuses.
- [ ] Rename *Ready for testing* to *Ready for QA*, save: the board, the issue and its history
      show the new name.
- [ ] Add *Blocked*, put it in the column *In Progress*, save; an issue can now go to *Blocked*
      from *Open* and from *In Progress*, but a resolved issue cannot (reopen first).
- [ ] Remove *In review* while the bug is in it: a replacement is asked; choose *In Progress*.
      The bug is in *In Progress*; its history says so.
- [ ] **Issues**: the status filter shows *Ready for QA (TRY)*; with only project OTHER chosen
      it does not.
- [ ] Move the task in *Ready for QA* to OTHER: the dialog says the status becomes *Open*; after
      the move it is *Open* in OTHER, with a history entry.
- [ ] OTHER → **Project settings → Board**: no custom statuses; its issues have no transition to
      the statuses of TRY.

- [ ] Save a filter with status *Ready for QA*, then remove that status (replacement *In
      Progress*). Open the saved filter: the status field shows *Unknown status*, which can be
      removed with its ×.

## As piet (developer)

- [ ] TRY board: piet can drag cards into the custom statuses; **Project settings** is not
      available.

## Administration

- [ ] **Administration → Board** (the default board) has no **Add status**.
- [ ] **Administration → Backup**: download a backup and restore it; TRY still has its custom
      statuses and board.

## Example projects (fresh installation)

- [ ] A new installation with the example projects: the EX board has a column *Review* before
      *Done*; EX-1 is in *Ready for testing*, Robin's task about the e-mail text in *In review*.
      The description of EX mentions both. In Dutch: column *Controle*, *Klaar voor test* and
      *Ter beoordeling*.
- [ ] **Administration → Import → Remove the example projects**: no error; adding them again
      gives the same board.
