# Checklist: processes

Manual test of [plan-processes.md](../plan-processes.md) with `scripts/try-branch.sh` (seed:
`scripts/seed/processes.sh`). Passwords and the keys of the seeded runs are in the output of the
script. Everything happens in project TRY. Mails go to the try server's mail log or catcher.

## Definitions (anna)

- [ ] Project TRY has the tab **Processes**: *Onboarding a new employee* (badge *auto-resolve*,
      4 steps) and *Release check* (2 steps). *Old approval* only appears with **Show archived**.
- [ ] Click *Onboarding a new employee*: the flow shows step 1, steps 2 and 3 indented under it
      with an arrow, and step 4 *Welcome meeting* further indented, *Waits for step 2, 3*.
- [ ] **New process**: a new step waits for the previous one (see the Flow on the right). Remove
      the waits of step 1 of a two-step process and let step 1 wait for step 2: saving shows the
      loop error. Saving without a step that starts right away is refused too.
- [ ] Choose *a group* without a group, or a user who may not be assigned (jan): the error.
- [ ] Save a correct process; **⋯ → Copy** and **⋯ → Edit** work; **⋯ → Delete** of
      *Onboarding a new employee* is greyed out (*Used by … runs*); deleting your new one works.
- [ ] As **piet**, **New process** and the **⋯** actions are greyed out with a **?**.

## Starting (anna)

- [ ] **Create issue**, type **Process**: the field **Process** appears, required; *Old approval*
      is not offered. With *Release check*, the dialog asks *Who does these steps?* for
      *Publish the release*; creating without choosing is refused.
- [ ] Start *Onboarding a new employee*: the process issue gets the panel **Process**; step 1 is
      *Active* and assigned to piet, the others *Waiting* with *Planned: …*. piet gets *Your turn*.
- [ ] Changing the type of the process issue or of a step, or moving a step to another parent,
      is refused.

## Steps (piet, lies, kees)

- [ ] As piet, open a waiting step: the banner *Part of the process … — view the flow* with
      *Waits for: …*, the workflow buttons greyed out with a **?**. A comment is possible.
      **view the flow** opens the flow.
- [ ] Waiting steps are not in the issue list of TRY, not on the board and not in *My issues*;
      search **More → Process step state: Waiting** finds them.
- [ ] Resolve step 1 as *Done*: steps 2 (queue of Finance) and 3 (kees) become active; lies and
      kees get *Your turn*. The history of the step shows *The process* as author.
- [ ] As piet, the hidden step 3 shows as *Step 3: no access rights*; as kees and anna its
      summary *Background check* is visible.
- [ ] Take step 2 as lies and resolve both steps 2 and 3 as *Done*: step 4 activates for anna.
      Resolve it: the process is *Completed*, the issue is resolved (auto-resolve), anna gets
      *Process completed*.

## Escalations and the initiator (anna)

- [ ] The seeded run with a rejected step 1 shows the red banner on the process and the step;
      the panel says *Rejected*. **⋯ → Reopen** on the step: the issue is reopened, the banner
      gone.
- [ ] The seeded *Release check* run escalates within a minute: *The deadline passed*, anna gets
      *Process escalated*. **⋯ → Change deadline** to tomorrow ends the escalation.
- [ ] Resolve a step with a test case when its test failed: *Test failed*. Pass the test: the
      step is resolved as *Done* and the process goes on.
- [ ] **⋯ → Reassign** a waiting step to another user; **⋯ → Skip** with a reason: the next steps
      start; **Add step** waiting for an existing step; **Stop process**: open steps and the
      process issue are closed with *Won't Fix*.
- [ ] As piet, these actions are greyed out with a **?**.
- [ ] Deactivate anna (as admin): the project administrators may act on her processes.

## Administration (admin)

- [ ] **Administration → Resolutions**: *Done* and *Fixed* count as done. Switch off *Fixed*,
      resolve a step as *Fixed*: it is rejected. Switch it back on.
- [ ] **Administration → E-mail** has the templates *Your turn*, *Process escalated* and
      *Process completed* in English and Dutch, with the process keywords.
- [ ] A webhook with the events `process.*` receives *step_activated*, *escalated* and
      *completed*.
