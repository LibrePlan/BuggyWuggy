// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Loader, Select, type SelectProps } from '@mantine/core';
import { useDebouncedValue } from '@mantine/hooks';
import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAssignableGroups } from '../api/queries';
import type { GroupRef } from '../api/types';

const NO_GROUP = '';

interface Props extends Omit<SelectProps, 'data' | 'value' | 'onChange' | 'searchValue' | 'onSearchChange'> {
  projectKey: string;
  /** The current group; shown even when not in the search results. */
  value: GroupRef | null;
  onChange: (group: GroupRef | null) => void;
}

/**
 * Picks an assignee group: only groups with at least one member who may be assigned issues in
 * the project are offered (the server checks this too).
 */
export function GroupPicker({ projectKey, value, onChange, ...props }: Props) {
  const { t } = useTranslation();
  const [search, setSearch] = useState('');
  const [opened, setOpened] = useState(false);
  const [debounced] = useDebouncedValue(search, 250);
  const query = value && debounced === value.name ? '' : debounced;
  const groups = useAssignableGroups(projectKey, query, opened);

  const byId = useMemo(() => {
    const map = new Map<string, GroupRef>();
    if (value) map.set(String(value.id), value);
    for (const g of groups.data ?? []) map.set(String(g.id), g);
    return map;
  }, [groups.data, value]);

  const data = [
    { value: NO_GROUP, label: t('issue.noGroup') },
    ...[...byId.values()].map((g) => ({ value: String(g.id), label: g.name })),
  ];

  return (
    <Select
      searchable
      data={data}
      value={value ? String(value.id) : NO_GROUP}
      onChange={(id) => onChange(id ? (byId.get(id) ?? null) : null)}
      searchValue={search}
      onSearchChange={setSearch}
      onDropdownOpen={() => setOpened(true)}
      filter={({ options }) => options}
      nothingFoundMessage={groups.isFetching ? undefined : t('common.nothingFound')}
      rightSection={groups.isFetching ? <Loader size="xs" /> : undefined}
      allowDeselect={false}
      comboboxProps={{ withinPortal: true }}
      {...props}
    />
  );
}
