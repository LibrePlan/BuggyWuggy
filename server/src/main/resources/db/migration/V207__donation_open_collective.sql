-- Donations through Open Collective (docs/installation.md, "Donation").
--
-- A request is no longer a quotation mailed to sales: it starts a donation with a public
-- reference derived from the challenge, and BuggyWuggy fetches the signed code itself from the
-- donation site. Company, contact and e-mail become optional (the donation may be anonymous).
alter table license_request alter column company_name drop not null;
alter table license_request alter column contact_name drop not null;
alter table license_request alter column contact_email drop not null;

-- The public reference (D-XXXX-XXXX-XXXX-XXXX); null for quotation requests of before.
alter table license_request add column reference text;
alter table license_request add constraint license_request_reference_uk unique (reference);
-- The suggested yearly donation on Open Collective, in donation_currency.
alter table license_request add column donation_currency text;
alter table license_request add column donation_amount numeric;
-- When the browser came back from Open Collective (null: not yet, or the manual route).
alter table license_request add column returned_at timestamptz;
-- Fetching the code from the donation site: the last attempt and its outcome
-- (e.g. "404", "200 accepted", "200 refused: signature"), and until when to keep trying.
alter table license_request add column last_fetch_at timestamptz;
alter table license_request add column last_fetch_result text;
alter table license_request add column fetch_until timestamptz;

-- A renewal (a new code for the same reference) replaces code and valid_until of the license;
-- when it was fetched rather than entered by hand.
alter table license add column fetched_at timestamptz;
-- When the administrators were told that the donation is about to end.
alter table license add column admin_reminder_sent_at timestamptz;
