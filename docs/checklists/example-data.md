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
- [ ] PROC-1 *Start of new employee Alex*: the **Process** panel shows two steps done, *Plan the
      first working day* active for Lotte Meijer, two waiting.
- [ ] The release run: four steps done, *Check installation and customer dialogue on demo*
      active for Tess with the steps of the retest on its issue; the rest waiting.
- [ ] *Publish the new opening hours*: all three steps done, the process issue resolved.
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
