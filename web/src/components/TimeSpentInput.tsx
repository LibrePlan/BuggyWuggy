// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Group, Text, TextInput } from '@mantine/core';
import { IconClock } from '@tabler/icons-react';
import { useTranslation } from 'react-i18next';
import { useVersion } from '../api/queries';
import { formatTimeSpent, parseTimeSpent } from '../lib/timeSpent';

/**
 * What the field holds: {@code minutes} null when it is empty, {@code error} the translated
 * message when it cannot be read.
 */
export interface TimeValue {
  minutes: number | null;
  error: string | null;
}

/** The day length of the installation, for reading `4d`. */
export function useHoursPerDay(): number {
  return useVersion().data?.timeTracking.hoursPerDay ?? 8;
}

export function useTimeValue(text: string): TimeValue {
  const { t } = useTranslation();
  const hoursPerDay = useHoursPerDay();
  if (!text.trim()) return { minutes: null, error: null };
  const parsed = parseTimeSpent(text, hoursPerDay);
  if (parsed.error) return { minutes: null, error: t(parsed.error, { argument: parsed.argument }) };
  return { minutes: parsed.minutes, error: null };
}

/** The text to start editing a time with. */
export function timeText(minutes: number | null | undefined): string {
  return minutes == null ? '' : formatTimeSpent(minutes);
}

/** "Time spent" below a comment editor, read as you type ("= 32h"). */
export function TimeSpentInput({
  value,
  onChange,
  required,
  disabled,
  onSubmit,
}: {
  value: string;
  onChange: (text: string) => void;
  required: boolean;
  disabled?: boolean;
  onSubmit?: () => void;
}) {
  const { t } = useTranslation();
  const hoursPerDay = useHoursPerDay();
  const time = useTimeValue(value);
  return (
    <Group gap="xs" align="flex-start" wrap="nowrap">
      <TextInput
        size="xs"
        w={160}
        label={t('time.label')}
        placeholder={t('time.placeholder')}
        title={t('time.help', { hours: hoursPerDay })}
        leftSection={<IconClock size={14} />}
        withAsterisk={required}
        disabled={disabled}
        value={value}
        error={time.error ?? undefined}
        onChange={(e) => onChange(e.currentTarget.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && onSubmit) {
            e.preventDefault();
            onSubmit();
          }
        }}
      />
      <Text size="xs" c="dimmed" mt={26}>
        {time.minutes != null ? t('time.result', { time: formatTimeSpent(time.minutes) }) : required && t('time.requiredHelp')}
      </Text>
    </Group>
  );
}
