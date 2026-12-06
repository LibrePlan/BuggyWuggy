# Plan: reports as PDF and ODT

Status: built (2026-12-05) on `plan/reports`, not merged yet. See *As built* at the end.
Branch: `plan/reports`.

## Why

Some things are better on paper or in a file than on a screen. A tester wants the steps of a
test printed as a list to make notes on while testing. A filled-in test run is evidence to hand
over or to archive. A meeting goes through a list of issues. A customer wants the hours of last
month, or the release notes of a version, in a document they can edit and send on.

BuggyWuggy has no export apart from the import side. The browser's print function gives poor
results for long lists and none for an editable document.

## Decisions (2026-12-05)

1. **All seven reports** below, not a first selection.
2. **Logo and organisation name** in the page header: now, set under Administration.
3. **PDF/A** is a choice in the export dialog (off by default).
4. **Rights as on the screen:** a report contains only what its user may see there. Where the
   data itself is not visible, the export button is not there either (the issue or page is not
   shown at all); where the data is visible but the report is not allowed, the button is
   disabled with a circled "?" (see *UI* below).

Also proposed by me, and part of this plan unless the user says otherwise:

5. Reports are made **in the server**, on request, and not stored.
6. **One document model, two writers:** a report builds a simple document (headings,
   paragraphs, tables, check boxes, images); an ODT writer and a PDF writer turn it into a file.
7. **No separate Reports menu** for now: an *Export* button where the data is. A page that
   lists all reports can come later.
8. **No templates of the user's own** (an ODT with fields such as `{issue.key}`) in this plan.
   They fit on the same engine later.

## The reports

| # | Report | From | Contents | Rights |
|---|---|---|---|---|
| 1 | **Test script** (blank) | a test case | Name, description; per step the action and the expected result, and empty columns ☐ passed ☐ failed and *Notes*. At the top fields to fill in: tester, date, version or environment; at the bottom: outcome ☐ passed ☐ failed, signature. | browse the project |
| 2 | **Test report** (filled in) | a test run (issue of type Test) | Issue key and summary, test case name, outcome, completed at; per step action, expected, result, note, by whom and when. | view the issue |
| 3 | **Test overview** | a project, optionally one version (*fix version*) or one process | All test runs with outcome, completed at and assignee; totals passed / failed / not complete; per test case the last outcome. | browse the project; only visible issues |
| 4 | **Issue list** | the Issues list with its current filter | The columns as chosen in the list, in its order; landscape. The filter is printed at the top. | as the list itself |
| 5 | **Issue** | an issue | All fields, description, sub-tasks, links, comments with time spent; optionally the history. Images of its own attachments are included. | view the issue |
| 6 | **Time** | a project, period, optionally one person | Hours per issue and per person, per day or per week; with costs and budget (total, used, remaining) only for budget managers. | browse the project; costs need *Budget manager* (`MANAGE_BUDGET`) |
| 7 | **Release notes** | a version of a project | The issues with that fix version, grouped by issue type, with key and summary; optionally the description. Option *only issues everyone in the project may see* (default on), because release notes usually go to outsiders. | browse the project |

Reports 2 and 5 are the same button on an issue: an issue of type Test gets the test report,
with the issue report as a second choice.

## What a report looks like

- **Every page:** a header with the logo and organisation name (when set) and the project; a
  footer with *page x of y* and *made on … by …*.
- **First page:** the title of the report and what it covers (project, filter, period, version).
- **Language, dates, numbers, money** of the user who makes it, as in the mails
  ([plan-i18n.md](plan-i18n.md)). The texts of reports are server texts (`report.*` in
  `i18n/messages*.properties`): English and Dutch now, the other languages fall back to
  English until the translations just before a release.
- **Paper:** A4, or Letter when the user's language is English (United States). An
  administrator can fix one size for everyone.
- **Markdown** in descriptions, steps, comments and notes is shown with its layout: bold,
  italic, code, lists, tables, links, quotes. Images only from the issue's own attachments, as
  on the screen; other images become their link.
- **Fonts:** Noto Sans and Noto Sans Mono are in the jar (SIL Open Font License) and embedded
  in every PDF, so Cyrillic (Ukrainian) and accented letters work everywhere. Chinese, Japanese
  and Korean are not covered; such characters become boxes in the PDF (the ODT uses the fonts
  of the reader). Noted as a limit, not solved in this plan.
- **Check boxes** are drawn (a bordered box), not a character, so they do not depend on a font.

## Formats

**ODT** (OpenDocument text, ODF 1.3): an own small writer, without a library. An ODT is a zip
with `mimetype` (first, uncompressed), `META-INF/manifest.xml`, `content.xml`, `styles.xml`,
`meta.xml` and the images under `Pictures/`. Paragraph, table and page styles are defined
once in `styles.xml`; headings use the standard *Heading 1…3* styles so the document has a
navigator and table of contents in LibreOffice. Opens in LibreOffice, Word and Google Docs.

**PDF:** the document model becomes HTML with a print stylesheet (`@page`, running header and
footer, page numbers), and **openhtmltopdf** (LGPL 2.1, on Apache PDFBox) turns it into PDF.
The licence fits AGPL; to be checked again when adding the dependency, also for its
transitive dependencies (CycloneDX SBOM).

**PDF/A** (choice in the export dialog): PDF/A-2b with the sRGB colour profile and all fonts
embedded. For archiving test evidence. Slightly larger files.

## API

All reports are `GET`, except the issue list (its filter is a body). Common parameters:
`format=pdf|odt` (required) and `pdfa=true` (PDF only). The answer is the file, with
`Content-Disposition: attachment; filename="…"`; the name has the project key, the report
and the date, e.g. `SHOP-tests-2026-12-05.pdf`.

```
GET  /api/v1/test-cases/{id}/report
GET  /api/v1/issues/{idOrKey}/report                    kind=issue|test, history=true
GET  /api/v1/projects/{idOrKey}/reports/tests           version=, process=
POST /api/v1/issues/search/report                       body: the query of /issues/search, columns
GET  /api/v1/projects/{idOrKey}/reports/time            from=, to=, user=, per=day|week
GET  /api/v1/projects/{idOrKey}/versions/{id}/release-notes   public=true, descriptions=true
```

Errors (as JSON, like elsewhere): `report.too-large` when a report would get more than
`buggywuggy.reports.max-issues` issues (default 2000) or `max-time-entries` (default 20000);
the user should narrow the filter or the period. A report runs within the request; there is no
queue in this plan.

## Branding (Administration → Reports)

A small new admin page *Reports*:

- **Organisation name** (text, optional).
- **Logo:** PNG or JPEG, at most 512 KB, shown at most 15 mm high. No SVG (risky to render,
  not supported in all ODT readers). Stored in the database (`report_branding`, one row,
  `bytea`), so it is in backups without the attachment storage.
- **Paper size:** *per language* (default), *A4* or *Letter*.
- A **sample** button: a one-page PDF and ODT with the header and footer.

Migration `V208__reports.sql`: the table `report_branding (id, organisation, logo, logo_type,
paper, updated_by, updated_at)` with a check that there is only one row.

## UI

- An **Export** button (menu: *PDF*, *ODT*) on: the test case page (1), the issue page (2 and 5),
  the project's Tests page (3), the Issues list (4), the project's time / budget view (6) and a
  version (7). The menu opens a small dialog with the options of that report (period, history,
  *only public issues*…) and the checkbox **PDF/A (for archiving)**, enabled only when PDF is
  chosen.
- Disabled, not hidden: when the report is not possible, the button is disabled
  with a circled "?": too many issues for the list (with the number and the limit), no test
  runs yet for the overview, no time booked in the period. Costs in the time report: the
  checkbox *with costs* is disabled with a "?" for people who are not budget manager.
- The download starts in the browser; while the server works the button shows a spinner.

## Built how (server)

- Package `org.buggywuggy.report`:
  - `ReportDocument`: the model (sections, headings, paragraphs with runs, tables with column
    widths and repeated header rows, check boxes, images, page breaks, orientation).
  - `MarkdownToReport`: commonmark (already used for mails) → the model.
  - `OdtWriter` and `PdfWriter` (`HtmlForPdf` + openhtmltopdf).
  - One class per report that reads through the existing services, so restricted issues,
    permissions and the issue search are exactly those of the screens: `TestScriptReport`,
    `TestRunReport`, `TestOverviewReport`, `IssueListReport`, `IssueReport`, `TimeReport`,
    `ReleaseNotesReport`.
  - `ReportController`, `ReportBranding` (+ admin controller).
- Config: `buggywuggy.reports.max-issues`, `buggywuggy.reports.max-time-entries`
  (`BUGGYWUGGY_REPORTS_MAX_ISSUES`, `…_MAX_TIME_ENTRIES`), documented in installation.md and the
  config template.
- The web: an `ExportMenu` component and the dialogs; `download()` in `api/client.ts` (fetch as
  blob, file name from the header).

## Tests

- **ODT:** the zip structure (`mimetype` first and stored), the manifest lists every file,
  `content.xml` and `styles.xml` are well-formed and valid against the ODF 1.3 RelaxNG schema
  (when its OASIS licence allows it in the test resources; otherwise a structural check), the
  texts are there.
- **PDF:** PDFBox reads the text back (title, steps, Cyrillic); page count of a long list;
  PDF/A: the output intent and embedded fonts are present (veraPDF only if its licence fits
  test scope).
- **Rights:** a restricted issue never appears in the list, overview, time or release notes of
  someone who cannot see it; costs only for budget managers; 403/404 as on the screens.
- **Limits:** `report.too-large` above the maximum.
- Each report once in Dutch and once in Ukrainian.
- Manual: `docs/checklists/reports.md` (open every report in LibreOffice and a PDF viewer,
  print one test script), seed data `scripts/seed/reports.sh` (a project with test cases,
  runs passed / failed / not complete, a restricted issue, time on two people, a released
  version, images in a description).

## Order of building

1. Engine: model, Markdown, ODT and PDF writers, fonts, branding page, sample.
2. Test script (1) and test report (2): forms with check boxes.
3. Issue list (4) and issue (5): long tables, images, history.
4. Test overview (3), time (6), release notes (7).
5. Docs (user guide: *Exporting and printing*; admin guide: *Reports*), checklist, seed.

Version: a new minor version when it is merged (3.8.0).

## Later

- Templates of the user's own (ODT with fields).
- A page *Reports* that lists all reports of a project.
- Large reports as a background job, with a link when done.
- Scheduled reports by mail (e.g. the hours every first of the month).
- Fonts for Chinese, Japanese and Korean.

## As built (2026-12-05)

Where the build differs from the plan above:

- **Issue list columns:** the Issues list has fixed columns, so there is nothing to copy. The
  export dialog lets the user tick the columns (key, type, summary, project, status, priority,
  resolution, assignee, created, updated, urgency); the default is the columns of the list.
- **Test script endpoint:** `GET /api/v1/projects/{projectKey}/test-cases/{id}/report`, like
  the other test case endpoints, not `/api/v1/test-cases/{id}/report`.
- **Format values** are upper case: `format=PDF|ODT`, `per=DAY|WEEK`.
- **Errors** are separate keys: `report.too-large` (issue list), `report.too-many-entries`
  (time), `report.costs-forbidden`, `report.period-invalid`, `report.not-a-test-run`.
- **Limits endpoint:** `GET /api/v1/reports/limits` gives `maxIssues` and `maxTimeEntries`, so
  the Issues list disables *Download* with a "?" before the server would refuse.
- **Paper *Automatic*:** from the country of the browser's `Accept-Language` (US and CA get
  Letter, everyone else A4), not from the language alone.
- **Logo** at most 10 mm high and 60 mm wide (15 mm made the header too tall). Uploaded with
  `POST /api/v1/admin/reports/logo` (multipart), like the other uploads.
- **Project reports** (test overview, time, release notes) are under a **Reports** menu on the
  project page; the test script is in the **⋯** menu of a test case on the *Tests* tab.
- Not built: disabling the overview when there are no runs, and the time report when nothing
  was booked. These reports say so in the document instead; finding out before would cost a
  query per page view.
- **Default branding (2026-12-06, user):** a new installation has the organisation name
  *BuggyWuggy* and the BuggyWuggy logo (`report/default-logo.png`, now the logo mark of the
  web). The logo is not copied into the database: `report_branding.logo_default` says to use
  the file of the server, so an update brings a newer logo. Upload or *Remove logo* switch it
  off; *Use the BuggyWuggy logo* (`POST /api/v1/admin/reports/logo/default`) switches it on.
- **Donation line in the footer (2026-12-06, user):** a second footer line, *Made with
  BuggyWuggy, open source software*, followed by *This organisation supports the project with a
  donation. Thank you!* while a donation code is valid, and by `buggywuggy.org` otherwise
  (also after a donation expired). Deliberately no "not a donor yet": reports go to customers,
  and blaming the organisation in front of them would make people avoid the reports.
