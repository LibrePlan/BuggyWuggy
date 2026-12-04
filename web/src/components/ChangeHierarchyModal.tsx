// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Button, Group, Loader, Modal, Select, Stack, Text } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { patch, seg } from '../api/client';
import { keys, useHierarchyOptions, useIssue, useIssueTypes } from '../api/queries';
import type { IssueResponse, UpdateIssueRequest } from '../api/types';
import { EPIC, parentLevel, SUBTASK } from '../lib/issueTypes';
import { notifyError } from '../lib/notify';
import { HelpHint } from './HelpHint';
import { IssueTypeIcon } from './IssueIcons';
import { IssuePicker } from './IssuePicker';

/**
 * Changes an issue's type and parent together (docs/plan-issue-hierarchy-edit.md): a task
 * becomes a sub-task only with a parent, a sub-task becomes a task only without one or with an
 * epic. The server says which types are allowed; the others stay in the list, disabled, with
 * the reason. Below the type the field that fits it: the epic of a standard issue, the parent
 * of a sub-task, nothing for an epic.
 */
export function ChangeHierarchyModal({
  issueKey,
  opened,
  onClose,
}: {
  issueKey: string;
  opened: boolean;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const issue = useIssue(issueKey).data;
  const options = useHierarchyOptions(issueKey, opened).data;
  const issueTypes = useIssueTypes().data ?? [];
  const [typeId, setTypeId] = useState<string | null>(null);
  const [parent, setParent] = useState('');

  // Start from the issue as it is, each time the dialog opens.
  useEffect(() => {
    if (opened && issue) {
      setTypeId(String(issue.issueType.id));
      setParent(issue.parent?.key ?? '');
    }
  }, [opened, issue?.key, issue?.version]);

  const type = issueTypes.find((x) => String(x.id) === typeId) ?? issue?.issueType;
  const level = type ? parentLevel(type.hierarchyLevel) : null;
  const parentTypeIds = useMemo(
    () => (level === null ? [] : issueTypes.filter((x) => x.hierarchyLevel === level).map((x) => x.id)),
    [issueTypes, level],
  );

  // Another type needs a parent of another level (an epic is no parent of a sub-task): the
  // current parent stays only while it fits.
  useEffect(() => {
    if (!issue || !type) return;
    setParent(level === parentLevel(issue.issueType.hierarchyLevel) ? (issue.parent?.key ?? '') : '');
  }, [typeId]);

  const save = useMutation({
    mutationFn: (request: UpdateIssueRequest) =>
      patch<IssueResponse>(`/api/v1/issues/${seg(issueKey)}`, request),
    onSuccess: (updated) => {
      queryClient.setQueryData(keys.issue(updated.key), updated);
      for (const key of [issue?.parent?.key, updated.parent?.key]) {
        if (key) void queryClient.invalidateQueries({ queryKey: keys.issue(key) });
      }
      void queryClient.invalidateQueries({ queryKey: keys.history(updated.key) });
      void queryClient.invalidateQueries({ queryKey: keys.hierarchy(updated.key) });
      void queryClient.invalidateQueries({ queryKey: ['project', updated.project.key] });
      void queryClient.invalidateQueries({ queryKey: keys.allSearches });
      notifications.show({ color: 'green', message: t('issue.hierarchy.done', { key: updated.key }) });
      onClose();
    },
    onError: (error) => notifyError(error),
  });

  if (!opened) return null;
  const loading = !issue || !options || !type;
  const parentKey = parent.trim().toUpperCase();
  const oldParent = issue?.parent?.key ?? '';
  const typeChanged = issue !== undefined && type !== undefined && type.id !== issue.issueType.id;
  const parentChanged = parentKey !== oldParent;
  const needsParent = type?.hierarchyLevel === SUBTASK && parentKey === '';
  const general = options && options.types.every((o) => !o.allowed) ? options.parentReason : null;

  function submit() {
    if (!issue) return;
    const request: UpdateIssueRequest = { version: issue.version };
    if (typeChanged) request.issueTypeId = type!.id;
    if (parentChanged) {
      if (parentKey === '') request.clearParent = true;
      else request.parent = parentKey;
    }
    save.mutate(request);
  }

  const effect: string[] = [];
  if (issue && type && typeChanged) {
    effect.push(t('issue.hierarchy.effectType', { from: issue.issueType.name, to: type.name }));
  }
  if (parentChanged) {
    effect.push(
      t('issue.hierarchy.effectParent', {
        from: oldParent || t('issue.hierarchy.none'),
        to: parentKey || t('issue.hierarchy.none'),
      }),
    );
  }

  return (
    <Modal opened onClose={onClose} title={t('issue.hierarchy.title', { key: issueKey })} size="lg">
      {loading ? (
        <Loader size="sm" />
      ) : (
        <Stack>
          {general && <Alert color="gray">{general}</Alert>}
          <Select
            label={t('issue.type')}
            value={typeId}
            onChange={(v) => v && setTypeId(v)}
            allowDeselect={false}
            disabled={general !== null}
            data={options.types.map((o) => ({
              value: String(o.type.id),
              label: o.type.name,
              disabled: !o.allowed,
            }))}
            renderOption={({ option }) => {
              const o = options.types.find((x) => String(x.type.id) === option.value)!;
              return (
                <Stack gap={0}>
                  <Group gap={6} wrap="nowrap">
                    <IssueTypeIcon type={o.type} size={16} />
                    <Text size="sm">{o.type.name}</Text>
                  </Group>
                  {!o.allowed && o.reason && general === null && (
                    <Text size="xs" c="dimmed">
                      {o.reason}
                    </Text>
                  )}
                </Stack>
              );
            }}
            comboboxProps={{ withinPortal: true }}
          />
          {type.hierarchyLevel === EPIC ? (
            <Text size="sm" c="dimmed">
              {t('issue.hierarchy.epicHasNoParent')}
            </Text>
          ) : (
            <IssuePicker
              label={type.hierarchyLevel === SUBTASK ? t('issue.hierarchy.parent') : t('issue.hierarchy.epic')}
              placeholder={
                type.hierarchyLevel === SUBTASK
                  ? t('issue.hierarchy.parentPlaceholder')
                  : t('issue.hierarchy.epicPlaceholder')
              }
              value={parent}
              onChange={setParent}
              exclude={issueKey}
              scope={{ projectIds: [issue.project.id], issueTypeIds: parentTypeIds }}
              disabled={!options.parentChangeable}
              autoFocus={false}
              error={needsParent && typeChanged ? t('issue.hierarchy.parentRequired') : undefined}
              rightSection={
                !options.parentChangeable && options.parentReason ? (
                  <HelpHint label={options.parentReason} />
                ) : undefined
              }
            />
          )}
          <Text size="sm" c={effect.length ? undefined : 'dimmed'}>
            {effect.length ? effect.join(' · ') : t('issue.hierarchy.nothing')}
          </Text>
          <Group justify="flex-end">
            <Button variant="default" onClick={onClose}>
              {t('common.cancel')}
            </Button>
            <Button
              onClick={submit}
              loading={save.isPending}
              disabled={effect.length === 0 || needsParent || general !== null}
            >
              {t('common.save')}
            </Button>
          </Group>
        </Stack>
      )}
    </Modal>
  );
}
