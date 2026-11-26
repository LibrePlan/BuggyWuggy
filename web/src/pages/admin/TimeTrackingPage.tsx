// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Button, Group, NumberInput, Paper, Select, Stack, Text } from '@mantine/core';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { put } from '../../api/client';
import { keys, useTimeTrackingSettings } from '../../api/queries';
import type { TimeTrackingSettingsResponse } from '../../api/types';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { notifyError, notifySaved } from '../../lib/notify';

/** The ISO 4217 codes the browser knows, with the current one in any case. */
function currencies(current: string): string[] {
  const known = typeof Intl.supportedValuesOf === 'function' ? Intl.supportedValuesOf('currency') : [];
  return [...new Set([current, ...known])].sort();
}

/** Admin → Time tracking: the currency and the day length, system-wide. */
export function TimeTrackingPage() {
  const settings = useTimeTrackingSettings();
  if (settings.isPending) return <PageLoader />;
  if (settings.isError) return <ErrorAlert error={settings.error} />;
  return <TimeTrackingForm key={`${settings.data.currency}:${settings.data.hoursPerDay}`} settings={settings.data} />;
}

function TimeTrackingForm({ settings }: { settings: TimeTrackingSettingsResponse }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [currency, setCurrency] = useState(settings.currency);
  const [hoursPerDay, setHoursPerDay] = useState<number | string>(settings.hoursPerDay);
  const save = useMutation({
    mutationFn: () =>
      put<TimeTrackingSettingsResponse>('/api/v1/admin/time-tracking', { currency, hoursPerDay: Number(hoursPerDay) }),
    onSuccess: (saved) => {
      queryClient.setQueryData(keys.timeTrackingSettings, saved);
      // The parser of the web interface reads the day length from the version.
      void queryClient.invalidateQueries({ queryKey: keys.version });
      void queryClient.invalidateQueries({ queryKey: ['project'] });
      notifySaved();
    },
    onError: notifyError,
  });
  return (
    <Stack>
      <Text size="sm" c="dimmed">
        {t('budget.adminIntro')}
      </Text>
      <Paper withBorder p="md">
        <Stack gap="sm" maw={520}>
          <Select
            label={t('budget.currency')}
            description={t('budget.currencyHelp')}
            data={currencies(settings.currency)}
            searchable
            allowDeselect={false}
            value={currency}
            onChange={(v) => v && setCurrency(v)}
            w={200}
          />
          <NumberInput
            label={t('budget.hoursPerDay')}
            description={t('budget.hoursPerDayHelp')}
            min={1}
            max={24}
            allowDecimal={false}
            value={hoursPerDay}
            onChange={setHoursPerDay}
            w={200}
          />
          <Group>
            <Button loading={save.isPending} disabled={hoursPerDay === ''} onClick={() => save.mutate()}>
              {t('common.save')}
            </Button>
          </Group>
        </Stack>
      </Paper>
    </Stack>
  );
}
