# Checklist: example projects

Manual test of [plan-example-data.md](../plan-example-data.md) with `scripts/try-branch.sh`
(seed: `scripts/seed/example-data.sh`, which adds the examples in English). Log in as the
administrator of the script's output.

## The story

- [ ] **Projects** lists *Example project* (EX), *Example with tests* (TEST) and *Example with
      processes* (PROC), with the administrator as lead.
- [ ] EX-1 *No confirmation e-mail after sending the contact form*: Bug, High, *In progress*,
      assigned to Daan Visser, reporter Sam Peters. Created about ten days ago, not today.
- [ ] The comments of EX-1, in order: Robin's answer to the customer (external), Sam's reply
      (received by mail), Tess's internal comment, Robin's second answer (external). The dates
      lie between ten and nine days ago.
- [ ] EX-2 has two sub-tasks; EX-3 *Update the opening hours* is done; EX-4 links to EX-1.
- [ ] TEST: the tab **Tests** has four test cases. The run *Valid submission on release
      candidate 2.4* failed at step 2 with the note *See EX-1*, and links to EX-1. The keyboard
      run is not started.
- [ ] *Start of new employee Alex*: the **Process** panel shows two branches after the start
      date: *Create the accounts* (done) → *Prepare the laptop* (active, Ivo, with a deadline in
      a few days), and *Arrange a desk, badge and keys* (done). *Plan the first working day*
      waits for both.
- [ ] *Laptop for Alex* (Purchase request): *Approve the budget* went to Lotte through the role
      *Budget managers*, was rejected (*Won't Fix*) and the process is escalated, waiting for Ivo
      to reopen or change it.
- [ ] The release run: *Run the acceptance tests* (role *Testers*: Tess) was rejected, the
      administrator commented and reopened it, Tess finished it. *Install on demo* and *Write the
      release notes* ran side by side; *Check installation and customer dialogue on demo* is
      active with the retest steps on its issue; *Approve the release* waits for it and the
      release notes. After approval, announcement and demo script go side by side.
- [ ] *Publish the new opening hours*: review and English page side by side, *Update the
      printed flyer* skipped with its reason, the process issue resolved.
- [ ] **EX → Budget** (as administrator): budget 2,500, about 13 hours booked for 1,129.58, the
      cost rates of Robin, Tess, Daan and Eva. The time is on the comments of EX-1, EX-2 and EX-3.
- [ ] **TEST → Budget**: *time required*; Tess, Daan and the administrator have a rate, the other
      example people are listed as blocked. Commenting on TEST-1 as administrator asks for a time.
- [ ] The process steps show booked time without cost (PROC has no budget and no rates).
- [ ] **Activity** and the issue history show the past dates, not today.
- [ ] Administration → E-mail → outbox (or the mail log): no mail was sent or queued for the
      examples. No webhook delivery for them.
- [ ] Administration → Users: the example people (ex.robin, …) and Sam Peters exist; logging in
      as ex.robin fails (no password).

## Remove and add

- [ ] Administration → Import → **Example projects** says which projects are present.
      **Remove example projects** asks for confirmation; after it the three projects and the
      example people are gone, your own projects and users remain.
- [ ] **Add example projects** adds them again. With the interface in Dutch, they are in Dutch
      (*Voorbeeldproject*); in German, in English.
- [ ] Create a project with key `TEST` after removing the examples: **Add example projects** is
      greyed out, and the circled "?" says that `TEST` is in use.

## Setup page

The try script sets up without examples. To see the checkbox, stop the script and start
BuggyWuggy with an empty database (or run the e2e setup): **Add example projects** is on by
default; with it on, the projects are there after the first login; with it off, there are none.

## Demo mode

- [ ] A demo build (`./mvnw -Ddemo package`) with an administrator present adds the examples at
      start-up, next to `DEMO`, when they are not there and their keys are free.
