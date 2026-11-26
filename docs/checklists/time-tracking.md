# Checklist: time tracking

Manual test of [plan-time-tracking.md](../plan-time-tracking.md) with `scripts/try-branch.sh`
(seed: `scripts/seed/time-tracking.sh`). Passwords are in the output of the script.

## Entering time (admin)

- [ ] Open the issue *Build the new web site* in BUD. Below the comment editor is **Time
      spent** with a red asterisk; **Add comment** stays disabled until it is filled in.
- [ ] Type `1d 2h 30m`: the field shows *= 10h 30m*. Type `1u`: *Unknown unit 'u'*. Type `0`:
      *= 0m*, and the comment can be added.
- [ ] The comments show a clock with the time next to their date (*4h*, *1h 30m*).
- [ ] Edit a comment with **⋯ → Edit**: the time can be changed; clearing it is refused, `0`
      works. The **History** tab shows *Time spent 4h → 5h*.

## Time and budget panel (admin)

- [ ] The right column of *Build the new web site* has **Time and budget**: this issue 5h 30m
      (if not changed), including sub-tasks, and the project BUD with budget € 2,000.00, used,
      remaining and a bar.
- [ ] Piet's *Set up the server* (1h 30m) costs € 90.00 (rate 60 at booking), not € 97.50.
- [ ] Open the issue moved to TRY (*Contact form sends no mail*): the panel says *Spent in
      project BUD: 45m, € 60.00*; the budget of TRY does not count it.
- [ ] *Login page shows the wrong year* in TRY: *30m without a cost rate*, with a link.
- [ ] Set the BUD budget to 400: the bar turns orange (90 %) or red with *… over budget*.

## Project settings → Budget

- [ ] As admin: Project settings of BUD has the tab **Budget**, with the budget, **Require
      time with every comment**, an overview and the cost rates.
- [ ] Jan comes first, marked *No rate* and *Blocked*; the warning under the switch names him.
- [ ] Change a rate and save with ✓ or Enter; remove one with the bin (asks first).
- [ ] Log in as **anna** (project administrator, not a BuggyWuggy administrator): she sees all
      tabs, Budget included, and the **Project settings** button on the project page.

## Blocked and ordinary users

- [ ] Log in as **jan**: the comment editor in BUD is disabled, with a **?** that says *Ask a
      budget manager: Administrator, Anna de Vries*. In TRY he can comment, with or without time.
- [ ] Set a rate for jan as admin: after a reload jan can comment in BUD.
- [ ] As **piet** (developer, no budget manager): times are visible on comments, but there is
      no **Time and budget** panel, no Budget tab, and `/api/v1/projects/BUD/budget` gives 403.
- [ ] Piet can change the time of his own comment, not that of anna's.
- [ ] As admin, add piet to the role *Administrators* of BUD (Project settings → People and
      roles): after a reload piet sees the panel and the Budget tab. Remove him again: both are
      gone. (Budget rights without project administration need the permission scheme editor,
      see docs/proposal-permission-schemes.md.)

## Administration

- [ ] **Administration → Time tracking**: change the currency to USD: amounts are shown in $,
      without being converted. Set hours per day to 6: `1d` now reads as *= 6h*.

## Mail and webhook (optional)

- [ ] With mail configured: the comment mail shows *Time spent: 1h 30m* below the comment, no
      amounts.
- [ ] A webhook on BUD: `issue.commented` has `comment.timeSpentMinutes`; changing a time sends
      `issue.changed` with `time_spent`; no rates or costs in either.
