// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { ActionIcon, Alert, Badge, Button, Group, NumberInput, Paper, Stack, Switch, Table, Text, Title, Tooltip } from '@mantine/core';
import { IconAlertTriangle, IconCheck, IconTrash } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { del, post, put, seg } from '../../api/client';
import { keys, useBudget, useCostRates } from '../../api/queries';
import type { ApplyRatesResponse, BudgetResponse, CostRateResponse, UpdateBudgetRequest } from '../../api/types';
import { notifyError, notifySaved } from '../../lib/notify';
import { formatTimeSpent } from '../../lib/timeSpent';
import { HelpHint } from '../HelpHint';
import { ErrorAlert, PageLoader } from '../QueryState';
import { BudgetSummary, useMoney } from '../TimeBudgetPanel';

/** Project settings → Budget: for budget managers (MANAGE_BUDGET) only. */
export function BudgetSettings({ projectKey, readOnly }: { projectKey: string; readOnly: boolean }) {
  const { t } = useTranslation();
  const budget = useBudget(projectKey);
  const rates = useCostRates(projectKey);
  if (budget.isPending || rates.isPending) return <PageLoader />;
  if (budget.isError) return <ErrorAlert error={budget.error} />;
  if (rates.isError) return <ErrorAlert error={rates.error} />;
  return (
    <Stack>
      <Text size="sm" c="dimmed">
        {t('budget.intro')}
      </Text>
      <BudgetForm key={`${budget.data.amount}:${budget.data.timeRequired}`} budget={budget.data} readOnly={readOnly} />
      <Paper withBorder p="md">
        <Title order={5} mb="xs">
          {t('budget.overview')}
        </Title>
        <Stack gap={4} maw={560}>
          <Group justify="space-between">
            <Text size="sm" c="dimmed">
              {t('budget.hoursBooked')}
            </Text>
            <Text size="sm">{formatTimeSpent(budget.data.minutesBooked)}</Text>
          </Group>
          <BudgetSummary budget={budget.data} />
          {budget.data.minutesWithoutRate > 0 && (
            <Group justify="space-between" gap="xs" wrap="nowrap">
              <Text size="sm" c="orange">
                {t('budget.withoutRate', { time: formatTimeSpent(budget.data.minutesWithoutRate) })}
              </Text>
              <ApplyRates
                projectKey={projectKey}
                rates={rates.data}
                currency={budget.data.currency}
                readOnly={readOnly}
              />
            </Group>
          )}
        </Stack>
      </Paper>
      <CostRates projectKey={projectKey} rates={rates.data} currency={budget.data.currency} readOnly={readOnly} />
    </Stack>
  );
}

/**
 * Gives time booked without a cost rate the current rate of its author, after a confirmation
 * that says whose time gets which cost. Disabled while none of them has a rate yet.
 */
function ApplyRates({
  projectKey,
  rates,
  currency,
  readOnly,
}: {
  projectKey: string;
  rates: CostRateResponse[];
  currency: string;
  readOnly: boolean;
}) {
  const { t } = useTranslation();
  const money = useMoney(currency);
  const queryClient = useQueryClient();
  const invalidate = useInvalidateBudget(projectKey);
  const waiting = rates.filter((r) => r.minutesWithoutRate > 0);
  const ready = waiting.filter((r) => r.hourlyRate != null);
  const still = waiting.filter((r) => r.hourlyRate == null);
  const apply = useMutation({
    mutationFn: () => post<ApplyRatesResponse>(`/api/v1/projects/${seg(projectKey)}/budget/apply-rates`),
    onSuccess: (result) => {
      void queryClient.invalidateQueries({ queryKey: keys.costRates(projectKey) });
      invalidate();
      notifySaved(t('budget.applyRatesDone', { time: formatTimeSpent(result.minutesApplied), cost: money(result.cost) }));
    },
    onError: notifyError,
  });
  const minutes = (list: CostRateResponse[]) => list.reduce((sum, r) => sum + r.minutesWithoutRate, 0);
  const names = (list: CostRateResponse[]) => list.map((r) => r.user.displayName).join(', ');
  const confirm = () => {
    const cost = ready.reduce((sum, r) => sum + (r.minutesWithoutRate * (r.hourlyRate ?? 0)) / 60, 0);
    let text = t('budget.applyRatesConfirm', { time: formatTimeSpent(minutes(ready)), names: names(ready), cost: money(cost) });
    if (still.length > 0) {
      text += `\n\n${t('budget.applyRatesStill', { time: formatTimeSpent(minutes(still)), names: names(still) })}`;
    }
    if (window.confirm(text)) apply.mutate();
  };
  const disabled = readOnly || ready.length === 0;
  return (
    <Group gap={4} wrap="nowrap">
      <Button size="xs" variant="light" disabled={disabled} loading={apply.isPending} onClick={confirm}>
        {t('budget.applyRates')}
      </Button>
      {disabled && (
        <HelpHint
          anchor="budgets-and-cost-rates"
          label={readOnly ? t('budget.applyRatesReadOnly') : t('budget.applyRatesNoRates')}
        />
      )}
    </Group>
  );
}

function useInvalidateBudget(projectKey: string) {
  const queryClient = useQueryClient();
  return () => {
    void queryClient.invalidateQueries({ queryKey: keys.budget(projectKey) });
    // The editor of every issue in the project may be blocked or free now.
    void queryClient.invalidateQueries({ queryKey: ['issue'] });
  };
}

function BudgetForm({ budget, readOnly }: { budget: BudgetResponse; readOnly: boolean }) {
  const { t } = useTranslation();
  const invalidate = useInvalidateBudget(budget.projectKey);
  const [amount, setAmount] = useState<number | string>(budget.amount ?? '');
  const [timeRequired, setTimeRequired] = useState(budget.timeRequired);
  const save = useMutation({
    mutationFn: (request: UpdateBudgetRequest) =>
      put<BudgetResponse>(`/api/v1/projects/${seg(budget.projectKey)}/budget`, request),
    onSuccess: () => {
      invalidate();
      notifySaved();
    },
    onError: notifyError,
  });
  const blocked = budget.blockedUsers;
  return (
    <Paper withBorder p="md">
      <Stack gap="sm" maw={520}>
        <NumberInput
          label={t('budget.amount')}
          description={t('budget.amountHelp', { currency: budget.currency })}
          min={0}
          decimalScale={2}
          thousandSeparator=" "
          value={amount}
          onChange={setAmount}
          disabled={readOnly}
          w={260}
        />
        <Switch
          label={t('budget.timeRequired')}
          description={t('budget.timeRequiredHelp')}
          checked={timeRequired}
          onChange={(e) => setTimeRequired(e.currentTarget.checked)}
          disabled={readOnly}
        />
        {timeRequired && blocked.length > 0 && (
          <Alert color="orange" p="xs" icon={<IconAlertTriangle size={16} />}>
            <Text size="sm">
              {t('budget.blockedWarning', { count: blocked.length, names: blocked.map((u) => u.displayName).join(', ') })}
            </Text>
          </Alert>
        )}
        <Group>
          <Button
            size="sm"
            disabled={readOnly}
            loading={save.isPending}
            onClick={() => save.mutate({ amount: amount === '' ? null : Number(amount), timeRequired })}
          >
            {t('common.save')}
          </Button>
        </Group>
      </Stack>
    </Paper>
  );
}

function CostRates({
  projectKey,
  rates,
  currency,
  readOnly,
}: {
  projectKey: string;
  rates: CostRateResponse[];
  currency: string;
  readOnly: boolean;
}) {
  const { t } = useTranslation();
  const money = useMoney(currency);
  return (
    <Paper withBorder p="md">
      <Title order={5}>{t('budget.rates')}</Title>
      <Text size="sm" c="dimmed" mb="sm">
        {t('budget.ratesIntro')}
      </Text>
      <Table>
        <Table.Thead>
          <Table.Tr>
            <Table.Th>{t('budget.person')}</Table.Th>
            <Table.Th>{t('budget.rate')}</Table.Th>
            <Table.Th ta="right">{t('budget.hours')}</Table.Th>
            <Table.Th ta="right">{t('budget.cost')}</Table.Th>
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {rates.map((r) => (
            <Table.Tr key={r.user.id}>
              <Table.Td>
                <Group gap={6}>
                  <Text size="sm">{r.user.displayName}</Text>
                  {r.hourlyRate == null && (
                    <Badge size="xs" color="gray" variant="light">
                      {t('budget.noRate')}
                    </Badge>
                  )}
                  {r.blocked && (
                    <Badge size="xs" color="red" variant="light">
                      {t('budget.blocked')}
                    </Badge>
                  )}
                </Group>
              </Table.Td>
              <Table.Td>
                <RateInput key={String(r.hourlyRate)} projectKey={projectKey} rate={r} readOnly={readOnly} />
              </Table.Td>
              <Table.Td ta="right">
                <Text size="sm">{formatTimeSpent(r.minutes)}</Text>
              </Table.Td>
              <Table.Td ta="right">
                <Text size="sm">{money(r.cost)}</Text>
              </Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
    </Paper>
  );
}

function RateInput({ projectKey, rate, readOnly }: { projectKey: string; rate: CostRateResponse; readOnly: boolean }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const invalidate = useInvalidateBudget(projectKey);
  const [value, setValue] = useState<number | string>(rate.hourlyRate ?? '');
  const path = `/api/v1/projects/${seg(projectKey)}/cost-rates/${rate.user.id}`;
  const done = () => {
    void queryClient.invalidateQueries({ queryKey: keys.costRates(projectKey) });
    invalidate();
    notifySaved();
  };
  const save = useMutation({
    mutationFn: () => put(path, { hourlyRate: Number(value) }),
    onSuccess: done,
    onError: notifyError,
  });
  const remove = useMutation({ mutationFn: () => del(path), onSuccess: done, onError: notifyError });
  const changed = value !== '' && Number(value) !== rate.hourlyRate;
  return (
    <Group gap={4} wrap="nowrap">
      <NumberInput
        size="xs"
        w={120}
        min={0}
        decimalScale={2}
        value={value}
        onChange={setValue}
        disabled={readOnly}
        aria-label={t('budget.rate')}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && changed) save.mutate();
        }}
      />
      <Tooltip label={t('common.save')}>
        <ActionIcon
          variant="subtle"
          aria-label={t('common.save')}
          disabled={readOnly || !changed}
          loading={save.isPending}
          onClick={() => save.mutate()}
        >
          <IconCheck size={16} />
        </ActionIcon>
      </Tooltip>
      <Tooltip label={t('budget.removeRate')}>
        <ActionIcon
          variant="subtle"
          color="red"
          aria-label={t('budget.removeRate')}
          disabled={readOnly || rate.hourlyRate == null}
          loading={remove.isPending}
          onClick={() => {
            if (window.confirm(t('budget.removeRateConfirm', { name: rate.user.displayName }))) remove.mutate();
          }}
        >
          <IconTrash size={16} />
        </ActionIcon>
      </Tooltip>
    </Group>
  );
}
