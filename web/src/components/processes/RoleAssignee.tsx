// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Group, Loader, Select, Stack, Text, TextInput } from '@mantine/core';
import { useTranslation } from 'react-i18next';
import type { GroupRef, ProcessRoleMembers, UserRef } from '../../api/types';
import { GroupPicker } from '../GroupPicker';
import { UserPicker } from '../UserPicker';

export type Chosen = { user: UserRef | null; group: GroupRef | null };

/** How many members of a role can get a step; undefined while they load. */
export function memberCount(members: ProcessRoleMembers | undefined) {
  return members ? members.users.length + members.groups.length : undefined;
}

/** Whether a role step needs a choice: several members, or none (docs/plan-process-roles.md). */
export function roleNeedsChoice(members: ProcessRoleMembers | undefined) {
  const count = memberCount(members);
  return count !== undefined && count !== 1;
}

/**
 * Who does a step given to a project role: the only member, shown and not asked; one of
 * several members; or, when nobody in the role counts, anyone who may be assigned issues. The
 * note says whether the role is empty or its members may not be assigned issues.
 */
export function RoleAssignee({
  projectKey,
  label,
  members,
  value,
  onChange,
  error,
}: {
  projectKey: string;
  label: string;
  members: ProcessRoleMembers | undefined;
  value: Chosen;
  onChange: (value: Chosen) => void;
  error?: string;
}) {
  const { t } = useTranslation();
  if (!members) {
    return (
      <Group gap="xs">
        <Text size="sm">{label}</Text>
        <Loader size="xs" />
      </Group>
    );
  }
  const role = members.role.name;
  const count = memberCount(members);
  if (count === 1) {
    const only = members.users[0]?.displayName ?? t('process.groupQueue', { name: members.groups[0]!.name });
    return (
      <TextInput label={label} description={t('processRoles.onlyMember', { role })} value={only} readOnly disabled />
    );
  }
  if (count === 0) {
    return (
      <Stack gap={4}>
        <Group grow align="flex-end">
          <UserPicker
            label={label}
            projectKey={projectKey}
            allowUnassigned={false}
            placeholder={t('process.user')}
            value={value.user}
            onChange={(user) => onChange({ user, group: user ? null : value.group })}
            error={error}
          />
          <GroupPicker
            aria-label={t('process.groupFor', { step: label })}
            projectKey={projectKey}
            placeholder={t('process.group')}
            value={value.group}
            onChange={(group) => onChange({ user: group ? null : value.user, group })}
          />
        </Group>
        <Text size="xs" c="orange">
          {members.notAssignable > 0
            ? t('processRoles.notAssignable', { role, count: members.notAssignable })
            : t('processRoles.empty', { role })}
        </Text>
      </Stack>
    );
  }
  const options = [
    ...members.users.map((u) => ({ value: `u${u.id}`, label: u.displayName })),
    ...members.groups.map((g) => ({ value: `g${g.id}`, label: t('process.groupQueue', { name: g.name }) })),
  ];
  const selected = value.user ? `u${value.user.id}` : value.group ? `g${value.group.id}` : null;
  return (
    <Select
      label={label}
      description={t('processRoles.chooseMember', { role })}
      placeholder={t('processRoles.chooseMemberPlaceholder')}
      data={options}
      value={selected}
      error={error}
      onChange={(v) =>
        onChange({
          user: members.users.find((u) => `u${u.id}` === v) ?? null,
          group: members.groups.find((g) => `g${g.id}` === v) ?? null,
        })
      }
      comboboxProps={{ withinPortal: true }}
    />
  );
}
