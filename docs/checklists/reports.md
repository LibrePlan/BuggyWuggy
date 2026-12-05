# Checklist: reports as PDF and ODT

Manual test of [plan-reports.md](../plan-reports.md) with `scripts/try-branch.sh` (seed:
`scripts/seed/reports.sh`). Passwords and the keys of the seeded issues are in the output of
the script. Open every PDF in a PDF viewer and every ODT in LibreOffice.

## As admin: Administration → Reports

- [ ] The tab **Reports** is between *Time tracking* and *E-mail*.
- [ ] **Sample** → *PDF*: one page, the footer has *Made on … by …* and *Page 1 of 1*.
- [ ] Enter *Acme Testing* as organisation, **Save**, upload a PNG logo. The logo shows on
      the page; the sample now has the logo and the name at the top.
- [ ] Upload an SVG or a text file renamed to `.png`: refused with a message.
- [ ] **Remove logo**: the logo is gone; the button is disabled with a **?**.
- [ ] Paper *Letter*: the sample PDF is 8.5 × 11 inch. Back to *Automatic*.

## As anna (administrator of TRY, budget manager)

- [ ] *Tests* tab → **⋯** of *Log in and out* → **Print test script** → PDF: three steps, empty
      boxes *Passed* and *Failed*, room for notes, fields tester, date, environment and
      signature. Print it: the boxes are big enough to tick.
- [ ] The same as ODT: opens in LibreOffice; the boxes are drawn, the header row repeats on a
      second page if there is one.
- [ ] The failed run (*Test: Log in and out (Firefox)*) → **Export** → *Test report*: the
      failed step has its note, the totals say *Passed: 2 · failed: 1*.
- [ ] Same run, *Issue* with *Include the history*: fields, comments, a history table.
- [ ] Project page → **Reports** → **Test overview**: all runs; with *Fix version* or a process
      key only those.
- [ ] *Export issues — експорт завдань* → **Export** → PDF: the Ukrainian text is readable,
      the task list has ticked boxes, the table and the code block are there, the mock-up
      image is shown.
- [ ] **Issues** → search on TRY → **Export**: choose some columns, a title; the PDF is landscape
      with those columns and the filter on top. Untick all columns: *Download* is disabled with
      a **?**.
- [ ] **Reports** → **Time report**, period covering the last month, *Include costs* on: hours
      and costs per person, per issue and per week; *Price increase for 2027* is included.
      Switch to *Day*: totals per day.
- [ ] End date before start date: *Download* is disabled with a **?**.
- [ ] **Reports** → **Release notes**, version 1.0: grouped by type, *Price increase for 2027*
      left out; the open issues say *(not done yet)*. Untick *Only issues everyone may see*:
      it is included.
- [ ] Tick **PDF/A for archiving** for any report; it is disabled when ODT is chosen. Check the
      PDF with a validator (e.g. veraPDF) if one is at hand: PDF/A-2b.

## As piet (developer)

- [ ] Issue list, time report and release notes (also with *Only issues everyone may see*
      unticked) never contain *Price increase for 2027*.
- [ ] Time report: *Include costs* is disabled with a **?**.
- [ ] Opening `/api/v1/issues/<key of the restricted issue>/report?format=PDF` gives *Not found*.

## Language and paper

- [ ] Switch the profile to Dutch: the reports are in Dutch (*Testoverzicht*, *Pagina 1 van 1*).
- [ ] With the browser language `en-US` and paper *Automatic*, reports are Letter; with `nl` A4.
