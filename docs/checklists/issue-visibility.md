# Checklist: restricted issues

Manual test of *Restricted issues* in [plan-processes.md](../plan-processes.md) with
`scripts/try-branch.sh` (seed: `scripts/seed/issue-visibility.sh`). Passwords are in the output
of the script; the keys of the seeded issues too. Everything happens in project TRY.

## As anna (project administrator, View restricted issues)

- [ ] *Session tokens are written to the access log* shows a red **Restricted** badge next to
      its title. The right column has **Visibility**: *Restricted*, *Visible to … Jan Bakker …*.
- [ ] In the issue list of TRY the restricted issues have a **lock** before their summary.
- [ ] **Change** on an ordinary issue: switch **Restricted** on, add piet and the group
      *Security*, **Save**. The badge appears; **History** shows *Restricted: Everyone in the
      project → Restricted* and *Viewers*.
- [ ] Open the dialog again: piet and Security are listed; remove piet, switch off, save. The
      issue is *Everyone in the project* again.

## As piet (developer)

- [ ] The issue list, search on *token*, the TRY board and the count above the list do not
      show *Session tokens…*, *Admin page reachable…*, *Replace the signing certificate* and
      *Fix the user enumeration…*.
- [ ] Opening the key of *Session tokens…* directly gives *Not found*.
- [ ] *Review the complaint about a colleague* (assigned to piet) is visible, with the badge;
      **Change** is greyed out with a **?** that leads to the user guide.
- [ ] *Announce the maintenance window*: in the breadcrumbs *a restricted issue* instead of the
      parent key.
- [ ] *Harden the login page*: no sub-tasks listed, but *1 restricted issue is not shown*; its
      links do not show *blocks* to the hidden issue.
- [ ] Watching: piet gets no mail about *Session tokens…* when anna comments on it (mail log
      of the try server).

## As jan and kees

- [ ] jan (viewer) sees *Session tokens…* with its comment, but not *Admin page reachable…*.
- [ ] kees (group Security) sees *Admin page reachable…*, not *Session tokens…*.

## Moving

- [ ] As anna, move *Session tokens…* to another project. The old key still leads jan to the
      new issue; for piet the old key gives *Not found*.
