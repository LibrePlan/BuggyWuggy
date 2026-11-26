# Checklist: tests

Manual test of [plan-test-runs.md](../plan-test-runs.md) with `scripts/try-branch.sh` (seed:
`scripts/seed/tests.sh`). Passwords and the keys of the seeded runs are in the output of the
script. Everything happens in project TRY.

## Test cases (anna)

- [ ] Project TRY has the tabs **Issues** and **Tests**. Tests lists *Checkout with a voucher*
      (badge *auto-resolve*) and *Log in and out* with 3 steps, 2 runs, last run *Failed* or
      *Passed* with a date. *Old smoke test* only appears with **Show archived test cases**.
- [ ] Click *Log in and out*: the steps with their Markdown (bold *anna*).
- [ ] **New test case**: saving without a name or with an empty action shows the errors. Add
      three steps, move the last one up with the arrows, remove one, save: it is in the list.
- [ ] **⋯ → Copy** of *Log in and out*: the editor opens with **Project** *Try project*, the name
      *Copy of Log in and out* and the same steps; saved as a new test case.
- [ ] **⋯ → Copy** again and choose **Project** *Shop*: the name becomes *Log in and out*. Save:
      *copied to Shop*. The Tests tab of Shop has it, with the same steps and no runs.
- [ ] As **piet** (no test creator anywhere) **Copy** is greyed out.
- [ ] **⋯ → Delete** of *Log in and out* is greyed out and says *Used by 2 runs*. Delete the
      copy: it is gone. Archive *Checkout with a voucher* and restore it again.
- [ ] Click the number of runs of *Log in and out*: the search with the two runs, filter
      *Test case* filled in under **More**.

## Creating a run

- [ ] **Create issue**, type **Test**: the field **Test case** appears, required; it does not
      offer *Old smoke test*. Choosing a test case fills the summary with *Test: …*.
- [ ] In a project without test cases (create one as admin) the type *Test* is greyed out with
      the reason.

## Recording results

- [ ] Open the run that failed: panel **Test steps** with *Failed*, the progress bar
      *3 / 3 run, 1 failed*, the note of step 2, and who set each result.
- [ ] As **piet** on the open run (*Checkout with a voucher*): **Passed** on step 1; the bar
      moves. **Failed** on step 2: the **Note** field opens; type a note and click elsewhere: it is
      saved. The run is *Failed*, the issue stays open. Set step 2 to **Passed**: the run is
      *Passed* and resolved as *Done* (auto-resolve). The history shows the steps and
      *Test run: passed (2 of 2 steps passed)*.
- [ ] **Not run** on a step of a complete run: the run is incomplete again, the note is gone.
- [ ] As **jan** (reporter, may not transition): another run of *Checkout with a voucher* that
      jan creates and completes stays open, marked *Passed*.
- [ ] As **jan** on a run jan did not report (*Log in and out (Firefox)*): jan is neither
      assignee, reporter nor developer, so the buttons are greyed out with a **?**.

## Lists, board and search

- [ ] The issue list of TRY shows **3/3** with a check mark, **3/3** red with a cross, and
      **0/2** after the summaries of the runs.
- [ ] The TRY board shows the same indicator on the cards.
- [ ] Search, **More → Test outcome** *Failed*: only the failed run. *Not complete*: the open
      run.
