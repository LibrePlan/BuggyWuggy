# Checklist: a project role as who does a process step

Manual test of [plan-process-roles.md](../plan-process-roles.md), on the try server of
`plan/process-roles` (`scripts/try-branch.sh`, seed `scripts/seed/process-roles.sh`).
Passwords: `buggywuggy-try` for the seeded users, `admin` / `buggywuggy-admin`.

## The edit page

1. As `anna`, **TRY → Processes**, ⋯ of *Release with roles* → **Edit**. Every step shows
   *Who does it: A project role* with its role; the flow shows *Role: Testers* and so on.
2. Change a step to *A project role* without choosing a role: Save refuses it (*Required*).
   Cancel.

## Starting

3. **Create issue**, type *Process*, *Release with roles*. Under *Who does these steps?*:
   - *Test the release*: *Lies Peters*, greyed out, *The only member of the role Testers*;
   - *Approve the release*: *Queue of Support*, greyed out;
   - *Build the packages*: a choice between *Kees Smit* and *Piet Jansen*;
   - *Approve the costs*: a user and a group field, with the orange note that nobody has the
     role *Budget managers*;
   - *Review*: the same fields, but the note says the role *Reviewers* has 1 member who may not
     be assigned issues (jan has only *Users*), and points to the permission scheme.
4. Create without choosing: the dialog asks to choose. Choose *Piet Jansen* for *Build*, `anna`
   for *Approve the costs* and *Review*; create.
5. The **Process** panel shows *Testers: Lies Peters*, *Process owners: Queue of
   Support*, *Developers: Piet Jansen*, *Budget managers: Anna de Vries*.

## A running process

6. As `admin`, add `jan` to *Testers* in TRY (Project settings → People and roles). The running
   process still has *Lies Peters* for the test step.
7. Log in as `lies` (only a tester): she can resolve *Test the release* as *Done*; the next step
   becomes active.
8. As `anna`, ⋯ of *Build the packages* → **Reassign** to *Kees Smit*: the role is no longer
   shown for that step.
9. **Add step** → *Who does it: A project role*, *Developers*: choose a member; Add. With
   *Testers* (now lies and jan): choose one; with *Budget managers*: anyone.

## Files and templates

10. ⋯ → **Export as YAML**: `assignee:` with `role: Testers` and so on.
11. **OPS → Processes → Import…** with that file: valid, no questions; the definition uses the
    same roles. Change `role: Reviewers` into `role: Auditeurs`: *There is no project role
    "Auditeurs"*; with **Ask for missing users, groups and roles at the start** it becomes
    *chosen at the start*.
12. **OPS → From template… → Release** (English profile): `role: Developers`, `Testers`; import.
    Start it: the *Developers* steps go to `jan` without asking; *Testers* and *Process owners*
    are asked among everyone (nobody has those roles in OPS), with the note.
13. Profile language Dutch: *Release* in Dutch uses the same role names.

## Deleting a role

14. As `admin`, **Administration → Project roles → Reviewers → Delete**: refused, *The role
    Reviewers does steps of process definitions (TRY: Release with roles)*. Rename it to *Peer
    reviewers*: the next export says `role: Peer reviewers`.
