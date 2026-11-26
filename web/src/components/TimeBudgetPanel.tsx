// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Anchor, Card, Group, Progress, Stack, Text, Title } from '@mantine/core';
import { IconAlertTriangle } from '@tabler/icons-react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { useIssueTime } from '../api/queries';
import type { BudgetResponse } from '../api/types';
import { formatTimeSpent } from '../lib/timeSpent';

/** Amounts in the language of the user and the currency of the installation. */
export function useMoney(currency: string | undefined) {
  const { i18n } = useTranslation();
  const format = new Intl.NumberFormat(i18n.language, { style: 'currency', currency: currency ?? 'EUR' });
  return (amount: number) => format.format(amount);
}

/** Orange from 90 %, red above 100 %. */
export function budgetColor(used: number, amount: number): string {
  if (amount <= 0) return used > 0 ? 'red' : 'blue';
  const share = used / amount;
  return share > 1 ? 'red' : share >= 0.9 ? 'orange' : 'blue';
}

/** The project budget: total, used, remaining, with a bar. Without a budget only what was used. */
export function BudgetSummary({ budget }: { budget: BudgetResponse }) {
  const { t } = useTranslation();
  const money = useMoney(budget.currency);
  return (
    <Stack gap={4}>
      {budget.amount == null ? (
        <>
          <Row label={t('budget.used')} value={money(budget.used)} />
          <Text size="xs" c="dimmed">
            {t('budget.noBudget')}
          </Text>
        </>
      ) : (
        <>
          <Row label={t('budget.budget')} value={money(budget.amount)} />
          <Row label={t('budget.used')} value={money(budget.used)} />
          <Progress
            value={budget.amount > 0 ? Math.min(100, (budget.used / budget.amount) * 100) : 100}
            color={budgetColor(budget.used, budget.amount)}
            size="sm"
            aria-label={t('budget.used')}
          />
          {budget.remaining != null && budget.remaining < 0 ? (
            <Text size="sm" c="red" fw={500}>
              {t('budget.over', { amount: money(-budget.remaining) })}
            </Text>
          ) : (
            <Row label={t('budget.remaining')} value={money(budget.remaining ?? 0)} />
          )}
        </>
      )}
    </Stack>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <Group justify="space-between" gap="xs" wrap="nowrap">
      <Text size="sm" c="dimmed">
        {label}
      </Text>
      <Text size="sm">{value}</Text>
    </Group>
  );
}

/** The panel "Time and budget" in the right column of an issue: for budget managers only. */
export function TimeBudgetPanel({ issueKey, projectKey }: { issueKey: string; projectKey: string }) {
  const { t } = useTranslation();
  const time = useIssueTime(issueKey, true);
  const money = useMoney(time.data?.project.currency);
  if (!time.data) return null;
  const d = time.data;
  return (
    <Card withBorder padding="md">
      <Stack gap="sm">
        <Title order={5}>{t('budget.panel')}</Title>
        <Stack gap={4}>
          <Text size="xs" fw={600} tt="uppercase" c="dimmed">
            {t('budget.thisIssue')}
          </Text>
          <Row label={formatTimeSpent(d.minutes)} value={money(d.cost)} />
          {d.hasSubTasks && (
            <Row
              label={`${t('budget.withSubTasks')}: ${formatTimeSpent(d.minutesWithSubTasks)}`}
              value={money(d.costWithSubTasks)}
            />
          )}
          {d.otherProjects.map((o) => (
            <Text key={o.projectKey} size="xs" c="dimmed">
              {t('budget.spentIn', { key: o.projectKey, time: formatTimeSpent(o.minutes), cost: money(o.cost) })}
            </Text>
          ))}
        </Stack>
        <Stack gap={4}>
          <Text size="xs" fw={600} tt="uppercase" c="dimmed">
            {t('budget.project', { key: projectKey })}
          </Text>
          <BudgetSummary budget={d.project} />
        </Stack>
        {d.minutesWithoutRate > 0 && (
          <Alert color="orange" p="xs" icon={<IconAlertTriangle size={16} />}>
            <Text size="sm">
              {t('budget.withoutRate', { time: formatTimeSpent(d.minutesWithoutRate) })}{' '}
              <Anchor component={Link} to={`/projects/${projectKey}/settings?tab=budget`} size="sm">
                {t('budget.rates')}
              </Anchor>
            </Text>
          </Alert>
        )}
        <Anchor component={Link} to={`/projects/${projectKey}/settings?tab=budget`} size="sm">
          {t('budget.settingsLink')}
        </Anchor>
      </Stack>
    </Card>
  );
}
