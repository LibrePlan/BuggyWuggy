# Checklist: permissions

Manual test of [plan-permissions.md](../plan-permissions.md) with `scripts/try-branch.sh` (seed:
`scripts/seed/permissions.sh`). Passwords are in the output of the script; **admin** is the
BuggyWuggy administrator, **anna** the project administrator of TRY and OPS.

## Administration (admin)

- [ ] **Administration** has the tabs *Global permissions*, *Permission schemes* and *Project
      roles*; *Global permissions* works as the old tab *Permissions*.
- [ ] **Permission schemes** lists *Default Permission Scheme* (badge *Default*, projects TRY)
      and *Closed projects* (OPS), each with *Changed … by …* where the seed changed it.
- [ ] **Delete** is greyed out with a **?** for both. **New scheme** → *Empty test* → the matrix
      opens empty; back in the list, **Delete** of *Empty test* works after the confirmation.
- [ ] **Copy** of the default: the name *Copy of Default Permission Scheme*, the same ticks.
- [ ] Open *Closed projects*: rows are the 22 permissions with an explanation; columns the seven
      roles, *Project lead*, *Anyone logged in* and *Lies Peters (User)*. *Browse project* is not
      ticked for *Users*, but is for *Lies Peters*.
- [ ] **Show column → Group** *Support*: a new column appears. Tick a box: it stays after a
      reload (the column too, as it now has a grant). Untick it: after a reload the column is gone.
- [ ] In *Default Permission Scheme*, untick *Administer project* for *Administrators* (the only
      holder): the message *Nobody could administer the projects …*, and the box stays ticked.
- [ ] **Rename** the copy and change its description; **Make default** on the copy: the badge
      moves; make *Default Permission Scheme* the default again.
- [ ] **Project roles** lists seven roles with *… member(s) in … project(s)*. **New role**
      *Reviewers*: it appears, and in the matrix of every scheme as a column.
- [ ] **Edit** *Administrators*: the name is greyed out with the explanation; **Delete** is
      greyed out with a **?**. **Delete** *Reviewers* works after the confirmation, and its column
      is gone from the matrices.

## People and roles (anna in TRY)

- [ ] *Project settings → People and roles*: cards for *Administrators*, *Budget managers* (kees),
      *Auditors* (group Support), *Developers* and *Users*; each card says under *May do* what the
      role may do (*Budget managers*: Browse project · Budget manager).
- [ ] **More roles (2)** shows *Process owners* and *Testers*, with *Nobody*; **Fewer roles** folds
      them away again.
- [ ] Open **More roles**, add piet to *Testers*, then **Fewer roles**: *Testers* stays visible
      (it has a member now), *More roles (1)* holds *Process owners*.
- [ ] There is no choice of permission scheme for anna. **Check a person** → kees: ticks for
      *Browse project* (*role Budget managers*) and *Budget manager*; a cross for *Edit issues*
      with *Given by the roles Administrators, Developers*.
- [ ] **Check a person** → lies: *View restricted issues* *through role Auditors, as member of
      group Support*.

## As the people concerned

- [ ] **kees**: TRY → *Project settings* shows only the tab *Budget*; the budget can be set. On an
      issue he cannot edit fields. The tab **Tests** of TRY: **New test case** is greyed out and
      the **?** ends with *Ask a project administrator to add you to one of these roles:
      Administrators, Testers.*
- [ ] **lies**: sees restricted issues of TRY. She sees project OPS (direct grant in *Closed
      projects*); **jan** does not (the role *Users* may not browse there: *Not found*).
- [ ] **admin**: OPS → *Project settings → People and roles* shows **Permission scheme** *Closed
      projects* with *Edit scheme*; choose *Default Permission Scheme*: jan now sees OPS. Choose
      *Closed projects* again.

## API

- [ ] As anna (API token), `GET /api/v1/admin/permission-schemes` answers 403, and
      `PATCH /api/v1/projects/OPS` with `permissionSchemeId` answers 403
      `project.global-admin-required`.
