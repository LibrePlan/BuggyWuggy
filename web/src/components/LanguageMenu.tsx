// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Group, Select } from '@mantine/core';
import { IconLanguage } from '@tabler/icons-react';
import { useTranslation } from 'react-i18next';
import { useLanguages } from '../api/queries';
import { applyLanguage } from '../i18n';
import { CHOSEN_LANGUAGE_KEY, matchLanguage, writeStored } from '../lib/language';

/**
 * The language menu of the pages before logging in. The choice is kept in this browser; once
 * logged in, the profile language (if set) wins. Hidden when only one language is enabled.
 */
export function LanguageMenu() {
  const { t, i18n } = useTranslation();
  const languages = useLanguages().data ?? [];
  if (languages.length < 2) return null;
  const current = matchLanguage([i18n.language], languages.map((l) => l.code)) ?? null;
  return (
    <Group justify="center" mt="md">
      <Select
        aria-label={t('language.menu')}
        size="xs"
        w={180}
        leftSection={<IconLanguage size={14} />}
        allowDeselect={false}
        data={languages.map((l) => ({ value: l.code, label: l.name }))}
        value={current}
        onChange={(code) => {
          if (!code) return;
          writeStored(CHOSEN_LANGUAGE_KEY, code);
          void applyLanguage(code);
        }}
      />
    </Group>
  );
}
