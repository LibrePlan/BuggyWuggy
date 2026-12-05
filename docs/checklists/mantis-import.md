# Checklist: importing from MantisBT

Manual test of [plan-mantis-import.md](../plan-mantis-import.md) with `scripts/try-branch.sh`
(seed: `scripts/seed/mantis-import.sh`: the user alice, alice@example.org) and
`scripts/try-mantis.sh` (a throwaway MantisBT 2.29 with MySQL in Docker on 127.0.0.1:18095).
Log in as the administrator of the script's output. Run the commands from the root of the
checkout.

Start MantisBT first: `scripts/try-mantis.sh start`. It prints the API token of the MantisBT
administrator and the issue numbers. Then `scripts/try-branch.sh --working-tree`. MantisBT
itself: http://127.0.0.1:18095, login `administrator` / `root`.

## The wizard

- [ ] **Administration → Import** has a card *MantisBT*; also in Dutch and one other language.
- [ ] Address `http://127.0.0.1:18095/view.php?id=1` (a page, not the root), no token,
      **Test the connection**: *MantisBT 2.29.0*, connected without a token; the address is
      shortened to `http://127.0.0.1:18095`.
- [ ] The same with the token: connected as `administrator`.
- [ ] A wrong token: an error that names the token, not a stack trace.
- [ ] An address without MantisBT (e.g. `http://127.0.0.1:18095/nothing/`): the error says
      there is no REST API at `…/api/rest` and that MantisBT 1.x is not supported.
- [ ] The project list shows *Operations*, *Web Shop* and *Web Shop » Web Shop Mobile*
      (described as a subproject); searching `mobile` finds only the subproject.
- [ ] Choose *Web Shop*. The analysis: 3 issues, 1 open. Labels with suggestions:
      `type:bug` → Bug, `type:feature` → Feature, `priority/immediate` → Highest,
      `priority/normal` → Medium, `component/Backend` and `component/General` → component,
      `severity/crash`, `severity/minor` and `regression` → label.
- [ ] People: alice is matched to alice of BuggyWuggy (by e-mail address); bob and dave
      become new users or placeholders, as chosen.
- [ ] New project, key `SHOP`. Start: the status line counts up to 3 issues, then *Done*.
      The log has no warnings.

## The imported issues

- [ ] SHOP-1 *Crash on start of the shop*: type Bug, priority Highest, component Backend,
      labels `regression` and `severity/crash`, version 1.0, closed as Done, assignee dave,
      reporter alice. The origin links to `view.php?id=1` in MantisBT.
- [ ] Its description: the text with `*not bold*` shown literally (not bold), then
      *Steps to reproduce* (the two lines), *Additional information*, and a table with
      Platform PC, OS Linux, Reproducibility always.
- [ ] One comment, by bob: *Same here, see SHOP-2.* with SHOP-2 as a link, and 1h 30m time
      spent; the time also shows under time tracking of the issue. The private note
      *Only for insiders* is **not** there.
- [ ] Attachment `log.txt` (3 bytes), downloadable.
- [ ] Links: *is blocked by SHOP-2* (the child) and *is duplicated by SHOP-3*.
- [ ] History: assigned to Bob Builder; then in one entry by administrator: renamed, assignee
      Bob → Dave, version 1.0, Open → Closed, resolution Done.
- [ ] SHOP-2 *Show the basket*: type Feature, open, component General, no labels.
- [ ] SHOP-3 *Crashes too*: **restricted** (lock), viewer Bob Builder (the reporter),
      assignee dave; closed as Duplicate. Log in as a user who is not bob, dave nor an
      administrator (e.g. anna, after giving her access to SHOP): she does not see SHOP-3,
      not in lists, search or the board.
- [ ] Nothing of the subproject (*In the app*) or of Operations is in SHOP.

## Again, and the subproject

- [ ] **Import again** into SHOP (same MantisBT project): 3 issues, 0 imported, nothing
      duplicated.
- [ ] Import *Web Shop » Web Shop Mobile* into a new project: only *In the app*. The wizard
      proposes the name *Web Shop » Web Shop Mobile*.
- [ ] Without a token: *Web Shop Mobile* is private in MantisBT and not in the list.

## The other importers

Restricted instead of a label (decision 3). Their integration tests cover this; check the guide:

- [ ] `docs/installation.md`, *Importing from other trackers*: the parts Bugzilla, Jira, GitLab,
      Redmine and Trac say private issues become restricted issues with the reporter as viewer,
      and that imports before 3.6 used a label.
- [ ] If you have access to a Redmine, Jira, GitLab, Bugzilla or Trac with a private issue:
      import it and check the lock and the viewer.

## Clean up

- [ ] `scripts/try-branch.sh stop` and `scripts/try-mantis.sh stop`: `docker ps` shows no
      `bw-mantis` containers.
