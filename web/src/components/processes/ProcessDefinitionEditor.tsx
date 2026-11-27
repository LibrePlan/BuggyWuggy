// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  ActionIcon,
  Alert,
  Badge,
  Button,
  Checkbox,
  Grid,
  Group,
  Modal,
  MultiSelect,
  NumberInput,
  Paper,
  Select,
  Stack,
  Text,
  TextInput,
} from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconArrowDown, IconArrowUp, IconEyeOff, IconFlask, IconPlus, IconTrash } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import type { TFunction } from 'i18next';
import { useTranslation } from 'react-i18next';
import { post, put, seg } from '../../api/client';
import { keys, useAllProjectRoles, useProcessDefinition, useTestCases } from '../../api/queries';
import type {
  AssigneeKind,
  GroupRef,
  ProcessDefinitionRequest,
  ProcessDefinitionResponse,
  ProjectRoleRef,
  UserRef,
} from '../../api/types';
import { GroupPicker } from '../GroupPicker';
import { Markdown } from '../Markdown';
import { MarkdownEditor } from '../MarkdownEditor';
import { PageLoader } from '../QueryState';
import { UserPicker } from '../UserPicker';
import { stepKeyFromSummary, validStepKey } from '../../lib/stepKeys';
import { ProcessFlow } from './ProcessFlow';

interface Step {
  /** Identity in this editor only. */
  key: number;
  /** The step key (docs/plan-process-templates.md); empty: made from the summary by the server. */
  stepKey: string;
  summary: string;
  description: string;
  kind: AssigneeKind;
  user: UserRef | null;
  group: GroupRef | null;
  role: ProjectRoleRef | null;
  hidden: boolean;
  duration: number | '';
  unit: 'h' | 'd';
  testCaseId: string | null;
  /** The keys of the steps it waits for. */
  waitsFor: number[];
}

let nextKey = 1;
const newStep = (waitsFor: number[] = []): Step => ({
  key: nextKey++,
  stepKey: '',
  summary: '',
  description: '',
  kind: 'INITIATOR',
  user: null,
  group: null,
  role: null,
  hidden: false,
  duration: '',
  unit: 'd',
  testCaseId: null,
  waitsFor,
});

const KINDS: AssigneeKind[] = ['USER', 'GROUP', 'ROLE', 'INITIATOR', 'CHOSEN_AT_START'];

/** The text of who does a step, for the flow. */
export function whoLabel(
  t: TFunction,
  kind: AssigneeKind,
  user: UserRef | null | undefined,
  group: GroupRef | null | undefined,
  role?: { name: string } | null,
) {
  if (kind === 'USER') return user?.displayName ?? t('process.kind.USER');
  if (kind === 'GROUP') return group ? t('process.groupQueue', { name: group.name }) : t('process.kind.GROUP');
  if (kind === 'ROLE') return role ? t('processRoles.roleLabel', { role: role.name }) : t('process.kind.ROLE');
  return t(`process.kind.${kind}`);
}

/**
 * Creates, edits or copies a process definition: name, description, auto-resolve and its
 * steps, each with who does it, the steps it waits for, hidden, duration and test case, with a
 * live preview of the flow. Without {@code editable} it only shows the definition.
 */
export function ProcessDefinitionEditor({
  projectKey,
  definitionId,
  copy,
  editable,
  onClose,
}: {
  projectKey: string;
  /** The definition to edit or show; null for a new one. */
  definitionId: number | null;
  /** Save as a new definition, starting from {@code definitionId}. */
  copy?: boolean;
  editable: boolean;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const existing = useProcessDefinition(projectKey, definitionId);
  const testCases = useTestCases(projectKey, false, editable).data;
  const roles = useAllProjectRoles(editable).data;
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [autoResolve, setAutoResolve] = useState(false);
  const [steps, setSteps] = useState<Step[]>(() => [newStep()]);
  const [tried, setTried] = useState(false);

  useEffect(() => {
    const d = existing.data;
    if (!d) return;
    setName(copy ? t('process.copyName', { name: d.name }) : d.name);
    setDescription(d.description ?? '');
    setAutoResolve(d.autoResolve);
    const loaded = d.steps.map((s) => {
      const days = s.durationHours != null && s.durationHours % 24 === 0;
      return {
        ...newStep(),
        stepKey: s.key,
        summary: s.summary,
        description: s.description ?? '',
        kind: s.assigneeKind,
        user: s.user ?? null,
        group: s.group ?? null,
        role: s.role ? { id: s.role.id, name: s.role.name, description: null } : null,
        hidden: s.hidden,
        duration: s.durationHours == null ? ('' as const) : days ? s.durationHours / 24 : s.durationHours,
        unit: days || s.durationHours == null ? ('d' as const) : ('h' as const),
        testCaseId: s.testCase ? String(s.testCase.id) : null,
      };
    });
    d.steps.forEach((s, i) => (loaded[i]!.waitsFor = s.waitsFor.map((index) => loaded[index]!.key)));
    setSteps(loaded);
  }, [existing.data, copy, t]);

  const save = useMutation({
    mutationFn: (request: ProcessDefinitionRequest) =>
      definitionId != null && !copy
        ? put<ProcessDefinitionResponse>(
            `/api/v1/projects/${seg(projectKey)}/process-definitions/${definitionId}`,
            request,
          )
        : post<ProcessDefinitionResponse>(`/api/v1/projects/${seg(projectKey)}/process-definitions`, request),
    onSuccess: (saved) => {
      void queryClient.invalidateQueries({ queryKey: keys.processDefinitions(projectKey) });
      queryClient.setQueryData(keys.processDefinition(projectKey, saved.id), saved);
      notifications.show({ color: 'green', message: t('process.saved', { name: saved.name }) });
      onClose();
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  const title = !editable
    ? (existing.data?.name ?? '')
    : definitionId == null
      ? t('process.new')
      : copy
        ? t('process.copyTitle')
        : t('process.editTitle');

  if (definitionId != null && existing.isPending) {
    return (
      <Modal opened onClose={onClose} title={title} size="xl">
        <PageLoader />
      </Modal>
    );
  }

  const position = (key: number) => steps.findIndex((s) => s.key === key) + 1;
  const flow = (
    <ProcessFlow
      nodes={steps.map((s, i) => ({
        position: i + 1,
        waitsFor: s.waitsFor.map(position).filter((p) => p > 0),
        color: s.hidden ? 'grape' : 'blue',
        content: (
          <Group gap={6} wrap="nowrap">
            <Text size="sm" fw={500} truncate>
              {s.summary || t('process.untitledStep')}
            </Text>
            <Text size="xs" c="dimmed" truncate>
              {whoLabel(t, s.kind, s.user, s.group, s.role)}
            </Text>
            {s.hidden && <IconEyeOff size={14} aria-label={t('process.hidden')} />}
            {s.testCaseId && <IconFlask size={14} aria-label={t('process.testCase')} />}
            {s.duration !== '' && (
              <Badge size="xs" variant="light" color="gray" tt="none">
                {s.duration}
                {s.unit === 'd' ? t('process.daysShort') : t('process.hoursShort')}
              </Badge>
            )}
          </Group>
        ),
      }))}
    />
  );

  if (!editable) {
    const d = existing.data;
    return (
      <Modal opened onClose={onClose} title={title} size="xl">
        <Stack>
          {d?.description && <Markdown text={d.description} size="sm" />}
          {d?.autoResolve && (
            <Text size="sm" c="dimmed">
              {t('process.autoResolve')}
            </Text>
          )}
          {flow}
        </Stack>
      </Modal>
    );
  }

  const keyError = (s: Step) => {
    const k = s.stepKey.trim();
    if (k === '') return undefined;
    if (!validStepKey(k)) return t('process.keyInvalid');
    if (steps.some((o) => o.key !== s.key && o.stepKey.trim() === k)) return t('process.keyDuplicate');
    return undefined;
  };
  const missing = (s: Step) =>
    s.summary.trim() === '' || (s.kind === 'USER' && !s.user) || (s.kind === 'GROUP' && !s.group) || (s.kind === 'ROLE' && !s.role) ||
    !!keyError(s);
  const noStart = steps.every((s) => s.waitsFor.length > 0);
  const update = (index: number, change: Partial<Step>) =>
    setSteps(steps.map((s, i) => (i === index ? { ...s, ...change } : s)));
  const move = (index: number, by: number) => {
    const next = [...steps];
    next.splice(index + by, 0, ...next.splice(index, 1));
    setSteps(next);
  };
  const remove = (index: number) => {
    const gone = steps[index]!.key;
    setSteps(steps.filter((_, i) => i !== index).map((s) => ({ ...s, waitsFor: s.waitsFor.filter((k) => k !== gone) })));
  };

  return (
    <Modal opened onClose={onClose} title={title} size="90rem" closeOnClickOutside={false}>
      <Grid gap="xl">
        <Grid.Col span={{ base: 12, md: 7 }}>
          <Stack>
            <TextInput
              label={t('process.name')}
              required
              maxLength={255}
              value={name}
              onChange={(e) => setName(e.currentTarget.value)}
              error={tried && name.trim() === '' ? t('validation.required') : undefined}
              data-autofocus
            />
            <MarkdownEditor
              label={t('process.description')}
              value={description}
              onChange={setDescription}
              minRows={2}
              previewSize="sm"
            />
            <Checkbox
              label={t('process.autoResolve')}
              description={t('process.autoResolveHelp')}
              checked={autoResolve}
              onChange={(e) => setAutoResolve(e.currentTarget.checked)}
            />
            <Text fw={600} size="sm">
              {t('process.steps')}
            </Text>
            {tried && noStart && <Alert color="red">{t('process.noStart')}</Alert>}
            {steps.map((s, index) => (
              <Paper key={s.key} withBorder p="sm" data-testid={`definition-step-${index + 1}`}>
                <Group justify="space-between" mb={4}>
                  <Text size="xs" c="dimmed" fw={600}>
                    {t('process.stepNumber', { number: index + 1 })}
                  </Text>
                  <Group gap={2}>
                    <ActionIcon
                      variant="subtle"
                      color="gray"
                      size="sm"
                      disabled={index === 0}
                      aria-label={t('process.moveUp', { number: index + 1 })}
                      onClick={() => move(index, -1)}
                    >
                      <IconArrowUp size={14} />
                    </ActionIcon>
                    <ActionIcon
                      variant="subtle"
                      color="gray"
                      size="sm"
                      disabled={index === steps.length - 1}
                      aria-label={t('process.moveDown', { number: index + 1 })}
                      onClick={() => move(index, 1)}
                    >
                      <IconArrowDown size={14} />
                    </ActionIcon>
                    <ActionIcon
                      variant="subtle"
                      color="red"
                      size="sm"
                      disabled={steps.length === 1}
                      aria-label={t('process.removeStep', { number: index + 1 })}
                      onClick={() => remove(index)}
                    >
                      <IconTrash size={14} />
                    </ActionIcon>
                  </Group>
                </Group>
                <Stack gap="xs">
                  <Group grow align="flex-start" preventGrowOverflow={false}>
                    <TextInput
                      label={t('process.stepSummary')}
                      required
                      maxLength={255}
                      value={s.summary}
                      onChange={(e) => update(index, { summary: e.currentTarget.value })}
                      error={tried && s.summary.trim() === '' ? t('validation.required') : undefined}
                      style={{ flexGrow: 3 }}
                    />
                    <TextInput
                      label={t('process.stepKey')}
                      description={t('process.stepKeyHelp')}
                      maxLength={50}
                      placeholder={stepKeyFromSummary(s.summary)}
                      value={s.stepKey}
                      onChange={(e) => update(index, { stepKey: e.currentTarget.value.toLowerCase() })}
                      error={keyError(s)}
                      styles={{ input: { fontFamily: 'var(--mantine-font-family-monospace)' } }}
                    />
                  </Group>
                  <MarkdownEditor
                    label={t('process.stepDescription')}
                    value={s.description}
                    onChange={(value) => update(index, { description: value })}
                    minRows={2}
                    previewSize="sm"
                  />
                  <Group grow align="flex-start">
                    <Select
                      label={t('process.who')}
                      allowDeselect={false}
                      data={KINDS.map((k) => ({ value: k, label: t(`process.kind.${k}`) }))}
                      value={s.kind}
                      onChange={(k) => k && update(index, { kind: k as AssigneeKind })}
                    />
                    {s.kind === 'USER' && (
                      <UserPicker
                        label={t('process.user')}
                        required
                        projectKey={projectKey}
                        allowUnassigned={false}
                        value={s.user}
                        onChange={(user) => update(index, { user })}
                        error={tried && !s.user ? t('validation.required') : undefined}
                      />
                    )}
                    {s.kind === 'GROUP' && (
                      <GroupPicker
                        label={t('process.group')}
                        required
                        projectKey={projectKey}
                        value={s.group}
                        onChange={(group) => update(index, { group })}
                        error={tried && !s.group ? t('validation.required') : undefined}
                      />
                    )}
                    {s.kind === 'ROLE' && (
                      <Select
                        label={t('process.role')}
                        description={t('processRoles.roleHelp')}
                        required
                        searchable
                        data={(roles ?? []).map((r) => ({ value: String(r.id), label: r.name }))}
                        value={s.role ? String(s.role.id) : null}
                        onChange={(v) => update(index, { role: (roles ?? []).find((r) => String(r.id) === v) ?? null })}
                        error={tried && !s.role ? t('validation.required') : undefined}
                        comboboxProps={{ withinPortal: true }}
                      />
                    )}
                  </Group>
                  <MultiSelect
                    label={t('process.waitsFor')}
                    description={t('process.waitsForHelp')}
                    placeholder={s.waitsFor.length === 0 ? t('process.startsRightAway') : undefined}
                    data={steps
                      .filter((o) => o.key !== s.key)
                      .map((o) => ({
                        value: String(o.key),
                        label: `${position(o.key)}. ${o.summary || t('process.untitledStep')}`,
                      }))}
                    value={s.waitsFor.map(String)}
                    onChange={(v) => update(index, { waitsFor: v.map(Number) })}
                    comboboxProps={{ withinPortal: true }}
                  />
                  <Group grow align="flex-end">
                    <NumberInput
                      label={t('process.duration')}
                      description={t('process.durationHelp')}
                      min={1}
                      max={s.unit === 'd' ? 366 : 8784}
                      allowDecimal={false}
                      value={s.duration}
                      onChange={(v) => update(index, { duration: v === '' ? '' : Number(v) })}
                    />
                    <Select
                      aria-label={t('process.durationUnit')}
                      allowDeselect={false}
                      data={[
                        { value: 'd', label: t('process.days') },
                        { value: 'h', label: t('process.hours') },
                      ]}
                      value={s.unit}
                      onChange={(u) => u && update(index, { unit: u as 'h' | 'd' })}
                    />
                    <Select
                      label={t('process.testCase')}
                      description={t('process.testCaseHelp')}
                      clearable
                      data={(testCases ?? []).map((tc) => ({ value: String(tc.id), label: tc.name }))}
                      value={s.testCaseId}
                      onChange={(v) => update(index, { testCaseId: v })}
                    />
                  </Group>
                  <Checkbox
                    label={t('process.hidden')}
                    description={t('process.hiddenHelp')}
                    checked={s.hidden}
                    onChange={(e) => update(index, { hidden: e.currentTarget.checked })}
                  />
                </Stack>
              </Paper>
            ))}
            <Group>
              <Button
                variant="default"
                leftSection={<IconPlus size={16} />}
                onClick={() => setSteps([...steps, newStep(steps.length > 0 ? [steps[steps.length - 1]!.key] : [])])}
              >
                {t('process.addStep')}
              </Button>
            </Group>
          </Stack>
        </Grid.Col>
        <Grid.Col span={{ base: 12, md: 5 }}>
          <Stack gap="xs" pos="sticky" top={0}>
            <Text fw={600} size="sm">
              {t('process.preview')}
            </Text>
            {flow}
          </Stack>
        </Grid.Col>
      </Grid>
      <Group justify="flex-end" mt="md">
        <Button variant="default" onClick={onClose}>
          {t('common.cancel')}
        </Button>
        <Button
          loading={save.isPending}
          onClick={() => {
            setTried(true);
            if (name.trim() === '' || steps.some(missing) || noStart) return;
            save.mutate({
              name: name.trim(),
              description: description.trim() || undefined,
              autoResolve,
              steps: steps.map((s) => ({
                key: s.stepKey.trim() || undefined,
                summary: s.summary.trim(),
                description: s.description.trim() || undefined,
                assigneeKind: s.kind,
                userId: s.kind === 'USER' ? s.user?.id : undefined,
                groupId: s.kind === 'GROUP' ? s.group?.id : undefined,
                roleId: s.kind === 'ROLE' ? s.role?.id : undefined,
                hidden: s.hidden,
                durationHours: s.duration === '' ? undefined : s.duration * (s.unit === 'd' ? 24 : 1),
                testCaseId: s.testCaseId ? Number(s.testCaseId) : undefined,
                waitsFor: s.waitsFor.map((k) => position(k) - 1).filter((i) => i >= 0),
              })),
            });
          }}
        >
          {t('common.save')}
        </Button>
      </Group>
    </Modal>
  );
}
