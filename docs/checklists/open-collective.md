# Checklist: donations through Open Collective, support and training apart

Manual test of plan/open-collective (the plan is in the internal repository,
`docs/plan-open-collective.md`) with `scripts/try-branch.sh` (seed:
`scripts/seed/open-collective.sh`: base.sh, no donation code) and `scripts/try-donate.sh` (a
stand-in for donate.buggywuggy.org and Open Collective, on 127.0.0.1:18091). Log in as the
administrator of the script's output. Run the commands from the root of the checkout.

Start the stand-in first, with `eval`, so that BuggyWuggy uses it:
`eval "$(scripts/try-donate.sh)"`, then `scripts/try-branch.sh --working-tree`. Keep a second
terminal with `tail -f target/try/server.log | grep org.buggywuggy.license.donation` (or the log
file the script names).

Signing codes needs the real private key and `bw-license` of the internal repository
(`internal/tools/license`, see its README).

## The login page and the menus

- [ ] The login page: *Not supporting yet*; the link under the title reads *Make a donation*
      (not *Request a quotation*). After logging in as a user without rights it asks for an
      administrator.
- [ ] **Help** has *Send feedback* and, below it, *Support and training*; the help pages have
      both links at the top.
- [ ] Administration shows the blue box *does not support the project yet* with the link
      *Make a donation*.

## Starting a donation

- [ ] **Administration → Donation**: the form *Donate through Open Collective*. Without a
      country the button is disabled with a "?" (*Choose a country first.*).
- [ ] Country Netherlands, 2 users: 168,00 € per year; no extra line in euros. Country Japan:
      the amount in yen and the line *On Open Collective: … € per year*.
- [ ] Company, contact, e-mail and phone are optional. A wrong e-mail address: the button is
      disabled with a "?".
- [ ] Netherlands, 2 users, company *Acme & Co*, **Donate through Open Collective**: the
      stand-in opens in the same tab and shows `ref` (D-XXXX-XXXX-XXXX-XXXX), `amount` 168.00,
      `currency` EUR, `interval` year, `return` http://localhost:18080/admin/donation, `name`
      Acme & Co.
- [ ] Below the button: the blue note that Open Collective may ask to confirm the way back to
      127.0.0.1:18091 (the stand-in), with *Continue*; also in Dutch (*Doorgaan*).
- [ ] The log shows *started by admin, challenge BW-XXXX-…* (only the first characters of the
      challenge), the amounts, *company given*, and the full start URL.

## Coming back and fetching the code

- [ ] **Pretend it is paid**: back on Administration → Donation, the address without `?ref=…`;
      the green box *Thank you for your donation!*.
- [ ] The log: *back from Open Collective (known reference), seen by admin; query: ref=…&
      orderId=TEST-…&status=PAID*, then *GET http://127.0.0.1:18091/codes/D-… -> 404 no code
      yet*. `scripts/try-donate.sh log` shows the same GET.
- [ ] *Started donations*: the reference with a copy button, the date, Acme & Co, 168,00 €,
      *Back from Open Collective on …*, *Last checked on …: 404 no code yet*, the links
      *Continue on Open Collective* and *Show the code on the donation site*. The challenge
      is nowhere on the page.
- [ ] Reload the page: no second *back from Open Collective* in the log.
- [ ] A code that is not for this installation:
      `scripts/try-donate.sh code <reference> "$(internal/tools/license/bw-license sign internal/keys/license-private.key D-0000-0000-0000-0000)"`
      (paths from the project root), **Check now**: *200 refused: not signed for this
      installation*; still not supporting.
- [ ] The right code: `scripts/try-donate.sh code <reference> "$(… sign … <reference>)"`,
      **Check now**: the green box *Thank you for supporting BuggyWuggy!* with *valid until*
      a year from today and *Supported by Acme & Co.*; the log *200 accepted*.
- [ ] Log out: the login page shows *Active supporter — Thank you, Acme & Co, for supporting
      BuggyWuggy!*, nothing that asks for a donation.
- [ ] Without **Check now**: start a second donation, pretend it is paid, put its code on the
      stand-in and wait: within 10 minutes the server fetches it by itself (the log).

## The manual route

- [ ] `scripts/try-branch.sh stop`, `export BUGGYWUGGY_DONATION_CODE_FETCH=false`,
      `scripts/try-branch.sh --working-tree` (a fresh database). Start a donation and pretend
      it is paid: no GET in the log or in `scripts/try-donate.sh log`. *Started donations*
      says that this installation does not fetch codes; **Check now** is disabled with a "?".
- [ ] Sign the reference with `bw-license` and paste the code under **Enter the donation
      code**: active. A code with a date in the past: refused.
- [ ] `unset BUGGYWUGGY_DONATION_CODE_FETCH` and restart.

## Feedback, support and training

- [ ] **Help → Send feedback** without a donation: disabled with the reason, as before. The
      kinds are only *Compliment*, *Bug report* and *Feature request*; the line below the
      intro links to *Support and training*.
- [ ] With an active donation: send a bug report. The mail (Administration → E-mail, or the
      manual text) has the challenge and the v2 code (`BWL2-…`) as proof.
- [ ] **Help → Support and training** without a donation: the grey box *Offered by Coderial
      BV* (sales@coderial.com, apart from donations). Send a *Training request* with
      organisation and phone: *Request sent*; the mail goes to sales@coderial.com with
      Reply-To the user, and nothing about donations. Without mail configured: the text to send
      by hand.
- [ ] Also in Dutch (*Support en training*, *Doneren via Open Collective*) and one other
      language.

## The reminder

- [ ] With an active donation: `update license set valid_until = current_date + 10` on the try
      database before 09:23 (the server's time, when the check runs each day): at 09:23 every
      administrator gets *Your BuggyWuggy donation ends on …* in their language, once (the log:
      *reminder mailed to … administrator(s)*).

Afterwards: `scripts/try-branch.sh stop` and `scripts/try-donate.sh stop`.
