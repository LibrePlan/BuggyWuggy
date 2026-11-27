# Checklist: process export, import and templates

Manual test of [plan-process-templates.md](../plan-process-templates.md), on the try server of
`plan/process-templates` (`scripts/try-branch.sh`, seed `scripts/seed/process-templates.sh`).
Passwords: `buggywuggy-try` for the seeded users, `admin` / `buggywuggy-admin`.

## Step keys

1. As `anna`, open **TRY → Processes**, ⋯ of *New employee* → **Edit**. Every step shows a
   **Key**: `account`, `prepare-the-laptop` (made from the summary), `intro`, `check`.
2. Add a step with summary *Hand over the badge* and no key: the placeholder shows
   `hand-over-the-badge`. Type `Bad_Key` as key: *Lower case letters …*; type `intro`: *Another
   step has this key*; Save stays refused until it is fixed. Cancel.

## Export

3. ⋯ → **Export as YAML** downloads `new-employee.process.yaml`: no ids; `assignee: { group:
   Support }`, `{ user: piet }`, `chosen-at-start`, `initiator`; `duration: 8h` and `2d`;
   `test: Login of a new employee`; `hidden: true` on `check`; `after` with keys.
4. As `jan` (user in TRY): the export menu item is greyed out, and
   `/api/v1/projects/TRY/process-definitions/<id>/export` answers 403.

## Import over a definition

5. As `anna`, ⋯ → **Import over this…**, choose the exported file, **Check**: *can be imported*,
   *Nothing changes*, *1 running process(es) keep their own steps*.
6. In the text area change the summary of `intro`, move the step `check` to the top of the list
   and add a step `badge` after `check`. **Check**: `badge` added, `intro` changed (summary),
   `check` changed (position); no step removed. **Replace**.
7. Edit the definition: the new order, `badge` waits for *Check the access*. The running process
   `PT_RUN` (see the seed output) still has its four old steps.

## Problems

8. Import… (new) with this file pasted, **Check**: four problems, each with its line: unknown
   field `afer`, unknown key `nope` in `after`, a step waiting for itself, a wrong duration.

   ```yaml
   format: buggywuggy-process
   version: 1
   name: Broken
   steps:
     - key: a
       summary: A
       assignee: initiator
       afer: [b]
     - key: b
       summary: B
       assignee: initiator
       after: [nope, b]
       duration: 3 weeks
   ```

9. A file with `name: New employee` as new definition: *name is taken*. A file with
   `!!java.lang.Object` or an anchor `&a` / alias `*a`: refused, with the line.

## Another project

10. **OPS → Processes → Import…** with the export of step 3: refused, piet and Support cannot be
    assigned in OPS, and the test case does not exist there.
11. Change `user: piet` into `user: ghost`, `group: Support` into `group: Nobody`; tick **Ask
    for missing users and groups at the start**, **Check**: the steps `account` and
    `prepare-the-laptop` become *chosen at the start*, the test of `check` is left out.
    **Import**: the definition is created in OPS.

## Library

12. **TRY → Processes → From template…** as `anna` (profile English): *New employee*, *Employee
    leaving*, *Release*, *Change request* and the own *Server maintenance*; no *Purchase
    request* (hidden). Choose *Release*: the import dialog with its YAML; **Check**, **Import**.
13. Set anna's profile language to Dutch, reload: the shipped templates are Dutch (*Nieuwe
    medewerker*, …); *Server maintenance* stays English.
14. As `jan` (no process creator anywhere) `/api/v1/process-templates` answers 403, and the
    buttons in TRY are greyed out with a **?**.
15. As `admin`, **Administration → Process templates**: all templates, *Purchase request*
    dimmed with *hidden*. ⋯ → **Show again**; then it is offered in step 12.
16. ⋯ of a shipped template → **View**: read-only. **Copy as own template**: change the name,
    Save: listed as *Own*. **Delete** is greyed out for shipped templates.
17. **New template** with a broken file (e.g. `version: 2`): refused with the line. Edit
    *Server maintenance*: change a summary, Save.
18. As `admin` in TRY ⋯ → **Save as template** (as `anna`: greyed out, *Only administrators …*):
    the definition appears in the library in the admin's language.
