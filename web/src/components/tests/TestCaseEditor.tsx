// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { ActionIcon, Button, Checkbox, Group, Modal, Paper, Select, Stack, Text, TextInput } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconArrowDown, IconArrowUp, IconPlus, IconTrash } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { post, put, seg } from '../../api/client';
import { keys, useTestCase, useTestCaseProjects } from '../../api/queries';
import type { TestCaseRequest, TestCaseResponse } from '../../api/types';
import { Markdown } from '../Markdown';
import { MarkdownEditor } from '../MarkdownEditor';
import { PageLoader } from '../QueryState';

interface Step {
  key: number;
  action: string;
  expectedResult: string;
}

let nextKey = 1;
const step = (action = '', expectedResult = ''): Step => ({ key: nextKey++, action, expectedResult });

/**
 * Creates, edits or copies a test case: name, description, auto-resolve and its steps, each
 * with an action and an optional expected result. Without {@code editable} it only shows them.
 */
export function TestCaseEditor({
  projectKey,
  testCaseId,
  copy,
  editable,
  onClose,
}: {
  projectKey: string;
  /** The test case to edit or show; null for a new one. */
  testCaseId: number | null;
  /** Save as a new test case, starting from {@code testCaseId}. */
  copy?: boolean;
  editable: boolean;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const existing = useTestCase(projectKey, testCaseId);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [autoResolve, setAutoResolve] = useState(false);
  const [steps, setSteps] = useState<Step[]>(() => [step()]);
  const [tried, setTried] = useState(false);
  // A copy can go to another project where the user is a test creator.
  const [target, setTarget] = useState(projectKey);
  const targets = useTestCaseProjects(!!copy).data;

  useEffect(() => {
    const tc = existing.data;
    if (!tc) return;
    setName(copy ? t('tests.copyName', { name: tc.name }) : tc.name);
    setDescription(tc.description ?? '');
    setAutoResolve(tc.autoResolve);
    setSteps(tc.steps.map((s) => step(s.action, s.expectedResult ?? '')));
  }, [existing.data, copy, t]);

  const save = useMutation({
    mutationFn: (request: TestCaseRequest) =>
      testCaseId != null && !copy
        ? put<TestCaseResponse>(`/api/v1/projects/${seg(projectKey)}/test-cases/${testCaseId}`, request)
        : post<TestCaseResponse>(`/api/v1/projects/${seg(copy ? target : projectKey)}/test-cases`, request),
    onSuccess: (saved) => {
      const savedIn = copy ? target : projectKey;
      void queryClient.invalidateQueries({ queryKey: keys.testCases(savedIn) });
      queryClient.setQueryData(keys.testCase(savedIn, saved.id), saved);
      const other = targets?.find((p) => p.key === savedIn);
      notifications.show({
        color: 'green',
        message:
          savedIn !== projectKey && other
            ? t('tests.copiedTo', { name: saved.name, project: other.name })
            : t('tests.saved', { name: saved.name }),
      });
      onClose();
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  const title = !editable
    ? (existing.data?.name ?? '')
    : testCaseId == null
      ? t('tests.new')
      : copy
        ? t('tests.copyTitle')
        : t('tests.editTitle');

  if (testCaseId != null && existing.isPending) {
    return (
      <Modal opened onClose={onClose} title={title} size="xl">
        <PageLoader />
      </Modal>
    );
  }

  if (!editable) {
    const tc = existing.data;
    return (
      <Modal opened onClose={onClose} title={title} size="xl">
        <Stack>
          {tc?.description && <Markdown text={tc.description} size="sm" />}
          {tc?.autoResolve && (
            <Text size="sm" c="dimmed">
              {t('tests.autoResolve')}
            </Text>
          )}
          {tc?.steps.map((s, i) => (
            <Paper key={s.id ?? i} withBorder p="sm">
              <Text size="xs" c="dimmed" fw={600}>
                {t('tests.stepNumber', { number: i + 1 })}
              </Text>
              <Markdown text={s.action} size="sm" />
              {s.expectedResult && (
                <>
                  <Text size="xs" c="dimmed" fw={600} mt="xs">
                    {t('tests.expectedResult')}
                  </Text>
                  <Markdown text={s.expectedResult} size="sm" />
                </>
              )}
            </Paper>
          ))}
        </Stack>
      </Modal>
    );
  }

  const nameMissing = name.trim() === '';
  const actionMissing = steps.some((s) => s.action.trim() === '');
  const update = (index: number, change: Partial<Step>) =>
    setSteps(steps.map((s, i) => (i === index ? { ...s, ...change } : s)));
  const move = (index: number, by: number) => {
    const next = [...steps];
    next.splice(index + by, 0, ...next.splice(index, 1));
    setSteps(next);
  };

  return (
    <Modal opened onClose={onClose} title={title} size="xl" closeOnClickOutside={false}>
      <Stack>
        {copy && (
          <Select
            label={t('tests.copyProject')}
            description={t('tests.copyProjectHelp')}
            required
            allowDeselect={false}
            searchable
            data={(targets ?? []).map((p) => ({ value: p.key, label: `${p.name} (${p.key})` }))}
            value={target}
            onChange={(key) => {
              if (!key) return;
              // In another project the copy keeps the name; in the same project it needs another one.
              const original = existing.data?.name ?? '';
              const copyName = t('tests.copyName', { name: original });
              if (key !== projectKey && name === copyName) setName(original);
              if (key === projectKey && name === original) setName(copyName);
              setTarget(key);
            }}
          />
        )}
        <TextInput
          label={t('tests.name')}
          required
          maxLength={255}
          value={name}
          onChange={(e) => setName(e.currentTarget.value)}
          error={tried && nameMissing ? t('tests.nameRequired') : undefined}
          data-autofocus
        />
        <MarkdownEditor
          label={t('tests.description')}
          value={description}
          onChange={setDescription}
          minRows={3}
          previewSize="sm"
        />
        <Checkbox
          label={t('tests.autoResolve')}
          description={t('tests.autoResolveHelp')}
          checked={autoResolve}
          onChange={(e) => setAutoResolve(e.currentTarget.checked)}
        />
        <Text fw={600} size="sm">
          {t('tests.steps')}
        </Text>
        {steps.map((s, index) => (
          <Paper key={s.key} withBorder p="sm">
            <Group justify="space-between" mb={4}>
              <Text size="xs" c="dimmed" fw={600}>
                {t('tests.stepNumber', { number: index + 1 })}
              </Text>
              <Group gap={2}>
                <ActionIcon
                  variant="subtle"
                  color="gray"
                  size="sm"
                  disabled={index === 0}
                  aria-label={t('tests.moveUp', { number: index + 1 })}
                  onClick={() => move(index, -1)}
                >
                  <IconArrowUp size={14} />
                </ActionIcon>
                <ActionIcon
                  variant="subtle"
                  color="gray"
                  size="sm"
                  disabled={index === steps.length - 1}
                  aria-label={t('tests.moveDown', { number: index + 1 })}
                  onClick={() => move(index, 1)}
                >
                  <IconArrowDown size={14} />
                </ActionIcon>
                <ActionIcon
                  variant="subtle"
                  color="red"
                  size="sm"
                  disabled={steps.length === 1}
                  aria-label={t('tests.removeStep', { number: index + 1 })}
                  onClick={() => setSteps(steps.filter((_, i) => i !== index))}
                >
                  <IconTrash size={14} />
                </ActionIcon>
              </Group>
            </Group>
            <Stack gap="xs">
              <MarkdownEditor
                label={t('tests.action')}
                required
                value={s.action}
                onChange={(action) => update(index, { action })}
                minRows={2}
                previewSize="sm"
                error={tried && s.action.trim() === '' ? t('tests.actionRequired') : undefined}
              />
              <MarkdownEditor
                label={t('tests.expectedResult')}
                value={s.expectedResult}
                onChange={(expectedResult) => update(index, { expectedResult })}
                minRows={2}
                previewSize="sm"
              />
            </Stack>
          </Paper>
        ))}
        <Group>
          <Button variant="default" leftSection={<IconPlus size={16} />} onClick={() => setSteps([...steps, step()])}>
            {t('tests.addStep')}
          </Button>
        </Group>
        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button
            loading={save.isPending}
            onClick={() => {
              setTried(true);
              if (nameMissing || actionMissing) return;
              save.mutate({
                name: name.trim(),
                description: description.trim() || undefined,
                autoResolve,
                steps: steps.map((s) => ({
                  action: s.action.trim(),
                  expectedResult: s.expectedResult.trim() || undefined,
                })),
              });
            }}
          >
            {t('common.save')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}
