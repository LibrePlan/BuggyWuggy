// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  Alert,
  Anchor,
  Button,
  Code,
  CopyButton,
  Group,
  NumberInput,
  Paper,
  Select,
  SimpleGrid,
  Stack,
  Table,
  Text,
  TextInput,
  Title,
} from '@mantine/core';
import { useDebouncedValue } from '@mantine/hooks';
import { IconCheck, IconCopy, IconHeart, IconInfoCircle } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router';
import { useTranslation } from 'react-i18next';
import { post } from '../../api/client';
import { keys, useLicenseCountries, useLicenseQuote, useLicenseStatus } from '../../api/queries';
import type { DonationRequest, DonationStart, LicenseCountry, LicenseQuote, LicenseStatus } from '../../api/types';
import { HelpHint } from '../../components/HelpHint';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { fieldErrorMap } from '../../lib/apiError';
import { formatDate, formatDateTime } from '../../lib/format';
import { notifyError } from '../../lib/notify';

export function formatMoney(amount: number, currency: string, language: string) {
  try {
    return new Intl.NumberFormat(language, { style: 'currency', currency }).format(amount);
  } catch {
    return `${amount} ${currency}`;
  }
}

/**
 * The annual donation of this installation, through Open Collective: the suggested contribution
 * per country (based on the Big Mac index), starting a donation (the browser goes to the donation
 * site and on to Open Collective), the return from it, the donations waiting for their code, and
 * entering a donation code by hand.
 */
export function LicensePage() {
  const { t } = useTranslation();
  const status = useLicenseStatus();
  if (status.isPending) return <PageLoader />;
  if (status.isError) return <ErrorAlert error={status.error} />;
  return (
    <Stack gap="xl">
      <ReturnFromOpenCollective />
      <LicenseState status={status.data} />
      <DonationForm status={status.data} />
      <Requests status={status.data} />
      <ActivateForm status={status.data} />
      <Text size="xs" c="dimmed">
        {t('license.attribution')}
      </Text>
    </Stack>
  );
}

/**
 * The browser came back from Open Collective (through the donation site) with ?ref=…: tells the
 * server, which logs everything in the address and fetches the code at once.
 */
function ReturnFromOpenCollective() {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const reference = params.get('ref');
  const [query] = useState(() => window.location.search.replace(/^\?/, ''));
  const back = useMutation({
    mutationFn: () => post<LicenseStatus>('/api/v1/admin/license/donations/return', { reference, query }),
    onSuccess: (result) => {
      queryClient.setQueryData(keys.license, result);
      void queryClient.invalidateQueries({ queryKey: keys.donation });
    },
  });
  const { mutate } = back;
  useEffect(() => {
    if (reference) {
      mutate();
      // The address stays clean: a reload does not report the return again.
      setParams({}, { replace: true });
    }
  }, [reference, mutate, setParams]);
  if (back.isIdle) return null;
  if (back.isError) return <ErrorAlert error={back.error} />;
  if (back.isPending) return <PageLoader />;
  return back.data?.licensed ? null : (
    <Alert color="green" icon={<IconHeart />} title={t('license.returned.title')}>
      {t('license.returned.text')}
    </Alert>
  );
}

function LicenseState({ status }: { status: LicenseStatus }) {
  const { t, i18n } = useTranslation();
  return status.licensed ? (
    <Alert color="green" icon={<IconHeart />} title={t('license.thanks')}>
      {t('license.validUntil', { date: formatDate(status.validUntil!, i18n.language) })}
      {status.companyName && ` ${t('license.supporter', { company: status.companyName })}`}
    </Alert>
  ) : (
    <Alert color="blue" icon={<IconHeart />} title={t('license.why')}>
      {t('license.whyText')}
    </Alert>
  );
}

function DonationForm({ status }: { status: LicenseStatus }) {
  const { t, i18n } = useTranslation();
  const countries = useLicenseCountries();
  const [country, setCountry] = useState<LicenseCountry | null>(null);
  const [users, setUsers] = useState<number | null>(Math.max(status.userCount, 1));
  const [debouncedUsers] = useDebouncedValue(users, 300);
  const quote = useLicenseQuote(country?.code ?? null, debouncedUsers);
  const [company, setCompany] = useState('');
  const [contact, setContact] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');

  const start = useMutation({
    mutationFn: (request: DonationRequest) => post<DonationStart>('/api/v1/admin/license/donations', request),
    // On to the donation site and Open Collective, in this tab: the way back leads here.
    onSuccess: (started) => window.location.assign(started.startUrl),
    onError: notifyError,
  });
  const errors = fieldErrorMap(start.error);

  function chooseCountry(code: string | null) {
    const chosen = countries.data?.find((c) => c.code === code) ?? null;
    // The country's dialling code, unless a number of another country was typed already.
    const previous = country?.dialCode ?? '';
    if (chosen && (phone.trim() === '' || phone.trim() === previous)) setPhone(`${chosen.dialCode} `);
    setCountry(chosen);
  }

  if (countries.isPending) return <PageLoader />;
  if (countries.isError) return <ErrorAlert error={countries.error} />;
  const emailValid = email.trim() === '' || /^\S+@\S+\.\S+$/.test(email.trim());
  const valid = country && users && users >= 1 && emailValid;
  const reason = !country ? t('license.donation.chooseCountry') : !emailValid ? t('license.donation.emailInvalid') : null;

  return (
    <Stack>
      <Title order={3}>{t('license.donation.title')}</Title>
      <Text size="sm" c="dimmed">
        {t('license.donation.intro')}
      </Text>
      <SimpleGrid cols={{ base: 1, sm: 2 }}>
        <Select
          label={t('license.quotation.country')}
          placeholder={t('license.quotation.countryPlaceholder')}
          data={countries.data.map((c) => ({ value: c.code, label: c.name }))}
          value={country?.code ?? null}
          onChange={chooseCountry}
          searchable
          nothingFoundMessage={t('common.nothingFound')}
          required
        />
        <NumberInput
          label={t('license.quotation.users')}
          description={t('license.quotation.usersHelp', { count: status.userCount })}
          value={users ?? ''}
          onChange={(v) => setUsers(typeof v === 'number' ? v : null)}
          min={1}
          max={1_000_000}
          allowDecimal={false}
          required
        />
      </SimpleGrid>
      {country && quote.data && <QuoteView quote={quote.data} language={i18n.language} />}
      {quote.isError && <ErrorAlert error={quote.error} />}
      <Text size="sm" c="dimmed">
        {t('license.donation.optional')}
      </Text>
      <SimpleGrid cols={{ base: 1, sm: 2 }}>
        <TextInput label={t('license.quotation.company')} description={t('license.donation.companyHelp')}
          value={company} onChange={(e) => setCompany(e.currentTarget.value)} error={errors.companyName} maxLength={200} />
        <TextInput label={t('license.quotation.contact')} value={contact}
          onChange={(e) => setContact(e.currentTarget.value)} error={errors.contactName} maxLength={200} />
        <TextInput label={t('license.quotation.email')} type="email" value={email}
          onChange={(e) => setEmail(e.currentTarget.value)} error={errors.contactEmail ?? (emailValid ? undefined : t('license.donation.emailInvalid'))}
          maxLength={254} />
        <TextInput label={t('license.quotation.phone')} type="tel" value={phone}
          onChange={(e) => setPhone(e.currentTarget.value)} error={errors.contactPhone} maxLength={50} />
      </SimpleGrid>
      <Group gap="xs">
        <Button
          disabled={!valid}
          loading={start.isPending}
          leftSection={<IconHeart size={16} />}
          onClick={() =>
            start.mutate({
              country: country!.code,
              users: users!,
              companyName: company.trim() || null,
              contactName: contact.trim() || null,
              contactEmail: email.trim() || null,
              contactPhone: phone.trim() === country!.dialCode || !phone.trim() ? null : phone.trim(),
            })
          }
        >
          {t('license.donation.start')}
        </Button>
        {reason && <HelpHint label={reason} />}
      </Group>
      <Text size="xs" c="dimmed">
        {t('license.donation.how', { site: status.donationSite })}
      </Text>
      {/* Open Collective asks before it sends the browser to a site that is not on its own list (TRUSTED_DOMAINS). */}
      <Alert color="blue" variant="light" icon={<IconInfoCircle size={18} />} py="xs">
        <Text size="sm">{t('license.donation.redirect', { host: hostOf(status.donationSite) })}</Text>
      </Alert>
    </Stack>
  );
}

function QuoteView({ quote, language }: { quote: LicenseQuote; language: string }) {
  const { t } = useTranslation();
  return (
    <Paper withBorder p="md">
      <Stack gap={4}>
        <Text size="sm">
          {t('license.quote.perUser', { price: formatMoney(quote.pricePerUserMonth, quote.currency, language) })}
        </Text>
        <Text fw={700} size="xl">
          {t('license.quote.yearly', {
            amount: formatMoney(quote.yearlyTotal, quote.currency, language),
            count: quote.users,
          })}
        </Text>
        <Text size="sm" c="dimmed">
          {quote.currencyName} ({quote.currency})
        </Text>
        {quote.currency !== quote.donationCurrency && (
          <Text size="sm">
            {t('license.quote.donation', { amount: formatMoney(quote.donationAmount, quote.donationCurrency, language) })}
          </Text>
        )}
        <Text size="xs" c="dimmed">
          {quote.bigMacPrice != null
            ? t('license.quote.calculation', {
                base: formatMoney(quote.basePricePerUserEur, 'EUR', language),
                bigMac: formatMoney(quote.bigMacPrice, quote.currency, language),
                reference: formatMoney(quote.referenceBigMacPrice!, 'EUR', language),
                country: quote.countryName,
                date: quote.indexDate,
              })
            : t('license.quote.noIndex', { base: formatMoney(quote.basePricePerUserEur, 'EUR', language) })}
        </Text>
      </Stack>
    </Paper>
  );
}

/** The host of an address, such as donate.buggywuggy.org; the address itself when it is not one. */
function hostOf(address: string) {
  try {
    return new URL(address).host;
  } catch {
    return address;
  }
}

/** The donations that were started and wait for their code, with what fetching it gave. */
function Requests({ status }: { status: LicenseStatus }) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const check = useMutation({
    mutationFn: () => post<LicenseStatus>('/api/v1/admin/license/donations/fetch', {}),
    onSuccess: (result) => {
      queryClient.setQueryData(keys.license, result);
      void queryClient.invalidateQueries({ queryKey: keys.donation });
    },
    onError: notifyError,
  });
  if (status.requests.length === 0) return null;
  const waiting = status.requests.some((r) => r.reference);
  return (
    <Stack>
      <Title order={3}>{t('license.requests.title')}</Title>
      <Text size="sm" c="dimmed">
        {status.codeFetch ? t('license.requests.intro') : t('license.requests.introNoFetch')}
      </Text>
      <Table verticalSpacing="xs">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>{t('license.requests.reference')}</Table.Th>
            <Table.Th>{t('license.requested')}</Table.Th>
            <Table.Th visibleFrom="sm">{t('license.quotation.company')}</Table.Th>
            <Table.Th ta="right">{t('license.yearlyTotal')}</Table.Th>
            <Table.Th>{t('license.requests.state')}</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {status.requests.map((r) => (
            <Table.Tr key={r.reference ?? r.challenge}>
              <Table.Td>
                <Group gap={4} wrap="nowrap">
                  <Code>{r.reference ?? r.challenge}</Code>
                  <CopyButton value={r.reference ?? r.challenge ?? ''}>
                    {({ copied, copy }) => (
                      <Button size="compact-xs" variant="subtle" onClick={copy} aria-label={t('license.copy')}>
                        {copied ? <IconCheck size={14} /> : <IconCopy size={14} />}
                      </Button>
                    )}
                  </CopyButton>
                </Group>
              </Table.Td>
              <Table.Td>{formatDateTime(r.createdAt, i18n.language)}</Table.Td>
              <Table.Td visibleFrom="sm">{r.companyName ?? '–'}</Table.Td>
              <Table.Td ta="right">
                {r.donationAmount != null && r.donationCurrency ? formatMoney(r.donationAmount, r.donationCurrency, i18n.language) : '–'}
              </Table.Td>
              <Table.Td>
                <Stack gap={2}>
                  <Text size="xs">
                    {!r.reference
                      ? t('license.requests.quotation')
                      : r.returnedAt
                        ? t('license.requests.returned', { date: formatDateTime(r.returnedAt, i18n.language) })
                        : t('license.requests.notReturned')}
                  </Text>
                  {r.lastFetchAt && (
                    <Text size="xs" c="dimmed">
                      {t('license.requests.lastFetch', {
                        date: formatDateTime(r.lastFetchAt, i18n.language),
                        result: r.lastFetchResult ?? '',
                      })}
                    </Text>
                  )}
                  {r.startUrl && (
                    <Anchor href={r.startUrl} size="xs">
                      {t('license.requests.again')}
                    </Anchor>
                  )}
                  {r.reference && (
                    <Anchor href={`${status.donationSite}/codes/${r.reference}`} target="_blank" rel="noopener noreferrer" size="xs">
                      {t('license.requests.codeLink')}
                    </Anchor>
                  )}
                </Stack>
              </Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      {waiting && (
        <Group gap="xs">
          <Button variant="light" disabled={!status.codeFetch} loading={check.isPending} onClick={() => check.mutate()}>
            {t('license.requests.check')}
          </Button>
          {!status.codeFetch && <HelpHint label={t('license.requests.fetchOff')} />}
        </Group>
      )}
      <Text size="xs" c="dimmed">
        {t('license.requests.manual', { site: status.donationSite, to: status.donationAddress })}
      </Text>
    </Stack>
  );
}

function ActivateForm({ status: _status }: { status: LicenseStatus }) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const [code, setCode] = useState('');
  const activate = useMutation({
    mutationFn: () => post<LicenseStatus>('/api/v1/admin/license', { code: code.trim() }),
    onSuccess: (result) => {
      queryClient.setQueryData(keys.license, result);
      void queryClient.invalidateQueries({ queryKey: keys.donation });
      setCode('');
    },
  });

  return (
    <Stack>
      <Title order={3}>{t('license.activate.title')}</Title>
      <Text size="sm" c="dimmed">
        {t('license.activate.intro')}
      </Text>
      {activate.isError && <ErrorAlert error={activate.error} />}
      {activate.isSuccess && (
        <Alert color="green">{t('license.validUntil', { date: formatDate(activate.data.validUntil!, i18n.language) })}</Alert>
      )}
      <Group align="flex-end">
        <TextInput
          label={t('license.activate.code')}
          placeholder="BWL2-…"
          value={code}
          onChange={(e) => setCode(e.currentTarget.value)}
          style={{ flex: 1 }}
          maw={640}
        />
        <Button disabled={!code.trim()} loading={activate.isPending} onClick={() => activate.mutate()}>
          {t('license.activate.submit')}
        </Button>
      </Group>
    </Stack>
  );
}
