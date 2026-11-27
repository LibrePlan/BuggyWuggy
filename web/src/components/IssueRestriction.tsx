// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Badge, Button, CloseButton, Group, Modal, Stack, Switch, Text } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconLock, IconUsers } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAskRoles } from '../lib/askRoles';
import { put, seg } from '../api/client';
import { keys, useRestriction } from '../api/queries';
import type { GroupRef, IssueResponse, RestrictionRequest, RestrictionResponse, UserRef } from '../api/types';
import { AnyUserPicker, GroupPicker } from './EntityPickers';
import { HelpHint } from './HelpHint';

/** "Restricted" next to an issue's title or summary. */
export function RestrictedBadge({ size = 'sm' }: { size?: 'xs' | 'sm' }) {
  const { t } = useTranslation();
  return (
    <Badge color="red" variant="light" size={size} leftSection={<IconLock size={12} />}>
      {t('restriction.restricted')}
    </Badge>
  );
}

/**
 * The field Visibility on the issue page: everyone in the project, or restricted with its
 * viewers. Holders of View restricted issues can change it; others see the button disabled.
 */
export function RestrictionField({ issue }: { issue: IssueResponse }) {
  const { t } = useTranslation();
  const { restricted, canRestrict } = issue.restriction;
  const askRoles = useAskRoles(issue.project.key, 'VIEW_RESTRICTED_ISSUES');
  const viewers = useRestriction(issue.key, restricted).data;
  const [editing, setEditing] = useState(false);
  const names = viewers ? [...viewers.users.map((u) => u.displayName), ...viewers.groups.map((g) => g.name)] : [];

  return (
    <Stack gap={4}>
      <Group gap={6} wrap="nowrap" justify="space-between">
        {restricted ? <RestrictedBadge /> : <Text size="sm">{t('restriction.everyone')}</Text>}
        <Group gap={4} wrap="nowrap">
          <Button size="compact-xs" variant="subtle" disabled={!canRestrict} onClick={() => setEditing(true)}>
            {t('restriction.change')}
          </Button>
          {!canRestrict && <HelpHint anchor="restricted-issues" label={t('restriction.cannotChange') + askRoles} />}
        </Group>
      </Group>
      {restricted && (
        <Text size="xs" c="dimmed">
          {names.length > 0 ? t('restriction.alsoVisibleTo', { names: names.join(', ') }) : t('restriction.onlyRoles')}
        </Text>
      )}
      {editing && <RestrictionModal issue={issue} current={viewers} onClose={() => setEditing(false)} />}
    </Stack>
  );
}

function RestrictionModal({
  issue,
  current,
  onClose,
}: {
  issue: IssueResponse;
  current: RestrictionResponse | undefined;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [restricted, setRestricted] = useState(issue.restriction.restricted);
  const [users, setUsers] = useState<UserRef[]>(current?.users ?? []);
  const [groups, setGroups] = useState<GroupRef[]>(current?.groups ?? []);
  // The viewers arrive later when the issue was not restricted yet.
  useEffect(() => {
    if (current) {
      setUsers(current.users);
      setGroups(current.groups);
    }
  }, [current]);

  const save = useMutation({
    mutationFn: (request: RestrictionRequest) =>
      put<RestrictionResponse>(`/api/v1/issues/${seg(issue.key)}/restriction`, request),
    onSuccess: (result) => {
      queryClient.setQueryData(keys.restriction(issue.key), result);
      void queryClient.invalidateQueries({ queryKey: keys.issue(issue.key) });
      void queryClient.invalidateQueries({ queryKey: keys.history(issue.key) });
      notifications.show({
        color: 'green',
        message: t(result.restricted ? 'restriction.savedRestricted' : 'restriction.savedOpen', { key: issue.key }),
      });
      onClose();
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  return (
    <Modal opened onClose={onClose} title={t('restriction.title', { key: issue.key })} size="lg">
      <Stack>
        <Switch
          label={t('restriction.switch')}
          description={t('restriction.switchHelp')}
          checked={restricted}
          onChange={(e) => setRestricted(e.currentTarget.checked)}
        />
        <Text size="sm" fw={500}>
          {t('restriction.viewers')}
        </Text>
        <Text size="xs" c="dimmed" mt={-12}>
          {t('restriction.viewersHelp')}
        </Text>
        <Group gap={6}>
          {users.map((u) => (
            <Badge
              key={`u${u.id}`}
              variant="outline"
              tt="none"
              rightSection={
                <CloseButton
                  size="xs"
                  aria-label={t('restriction.remove', { name: u.displayName })}
                  onClick={() => setUsers(users.filter((x) => x.id !== u.id))}
                />
              }
            >
              {u.displayName}
            </Badge>
          ))}
          {groups.map((g) => (
            <Badge
              key={`g${g.id}`}
              variant="outline"
              color="grape"
              tt="none"
              leftSection={<IconUsers size={12} />}
              rightSection={
                <CloseButton
                  size="xs"
                  aria-label={t('restriction.remove', { name: g.name })}
                  onClick={() => setGroups(groups.filter((x) => x.id !== g.id))}
                />
              }
            >
              {g.name}
            </Badge>
          ))}
          {users.length + groups.length === 0 && (
            <Text size="sm" c="dimmed">
              {t('restriction.noViewers')}
            </Text>
          )}
        </Group>
        <Group grow>
          <AnyUserPicker
            label={t('restriction.addUser')}
            exclude={users.map((u) => u.id)}
            onChange={(u) => u && setUsers([...users, u])}
          />
          <GroupPicker
            label={t('restriction.addGroup')}
            exclude={groups.map((g) => g.id)}
            onChange={(g) => g && setGroups([...groups, g])}
          />
        </Group>
        {restricted && (
          <Alert color="gray" icon={<IconLock size={16} />}>
            {t('restriction.whoSees')}
          </Alert>
        )}
        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button
            loading={save.isPending}
            onClick={() =>
              save.mutate({ restricted, userIds: users.map((u) => u.id), groupIds: groups.map((g) => g.id) })
            }
          >
            {t('common.save')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}
