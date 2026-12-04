// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Button, Group, Modal, Stack, Text } from '@mantine/core';
import { useDebouncedValue } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { patch, seg } from '../api/client';
import { keys, useIssue, useIssueTypes } from '../api/queries';
import type { IssueResponse } from '../api/types';
import { STANDARD } from '../lib/issueTypes';
import { notifyError } from '../lib/notify';
import { IssuePicker } from './IssuePicker';

/**
 * Puts an existing story, feature, task or bug of the project into this epic
 * (docs/plan-issue-hierarchy-edit.md). An issue that is in another epic moves; the dialog says
 * so before it happens.
 */
export function AddToEpicModal({ epic, opened, onClose }: { epic: IssueResponse; opened: boolean; onClose: () => void }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const standard = (useIssueTypes().data ?? []).filter((x) => x.hierarchyLevel === STANDARD).map((x) => x.id);
  const [value, setValue] = useState('');
  const [key] = useDebouncedValue(value.trim().toUpperCase(), 300);
  const chosen = useIssue(key);
  const issue = chosen.data?.key === key ? chosen.data : undefined;
  const fits = issue !== undefined && issue.issueType.hierarchyLevel === STANDARD && issue.project.id === epic.project.id;

  const add = useMutation({
    mutationFn: (target: IssueResponse) =>
      patch<IssueResponse>(`/api/v1/issues/${seg(target.key)}`, { parent: epic.key, version: target.version }),
    onSuccess: (updated, target) => {
      queryClient.setQueryData(keys.issue(updated.key), updated);
      void queryClient.invalidateQueries({ queryKey: keys.issue(epic.key) });
      if (target.parent) void queryClient.invalidateQueries({ queryKey: keys.issue(target.parent.key) });
      void queryClient.invalidateQueries({ queryKey: ['project', epic.project.key] });
      void queryClient.invalidateQueries({ queryKey: keys.allSearches });
      notifications.show({ color: 'green', message: t('issue.hierarchy.added', { key: updated.key, epic: epic.key }) });
      setValue('');
      onClose();
    },
    onError: (error) => notifyError(error),
  });

  const already = issue?.parent?.key === epic.key;
  const elsewhere = fits && issue.parent && !already ? issue.parent.key : null;
  return (
    <Modal opened={opened} onClose={onClose} title={t('issue.hierarchy.addTitle', { epic: epic.key })}>
      <Stack>
        <IssuePicker
          label={t('issue.hierarchy.issue')}
          placeholder={t('issue.hierarchy.parentPlaceholder')}
          value={value}
          onChange={setValue}
          exclude={epic.key}
          scope={{ projectIds: [epic.project.id], issueTypeIds: standard }}
          error={
            key && chosen.isError
              ? t('issue.hierarchy.notFound', { key })
              : issue && !fits
                ? t('issue.hierarchy.notStandard', { key })
                : undefined
          }
        />
        {already && <Text size="sm">{t('issue.hierarchy.alreadyIn', { key, epic: epic.key })}</Text>}
        {elsewhere && (
          <Alert color="orange">{t('issue.hierarchy.movesFrom', { key, from: elsewhere, epic: epic.key })}</Alert>
        )}
        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button disabled={!fits || already} loading={add.isPending} onClick={() => issue && add.mutate(issue)}>
            {t('issue.hierarchy.add')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}
