// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  ActionIcon,
  Alert,
  Anchor,
  Badge,
  Button,
  Checkbox,
  Group,
  Menu,
  Modal,
  MultiSelect,
  NumberInput,
  Select,
  Stack,
  Text,
  TextInput,
  Textarea,
} from '@mantine/core';
import { notifications } from '@mantine/notifications';
import {
  IconAlertTriangle,
  IconCalendarTime,
  IconDots,
  IconEyeOff,
  IconFlask,
  IconPlayerSkipForward,
  IconPlayerStop,
  IconPlus,
  IconRotate,
  IconUserShare,
} from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { post, seg } from '../../api/client';
import { keys, useAllProjectRoles, useProcess, useProcessRoleMembers } from '../../api/queries';
import type { AssigneeKind, GroupRef, ProcessAddStepRequest, ProcessStepView, ProcessView, UserRef } from '../../api/types';
import { formatDateTime } from '../../lib/format';
import { GroupPicker } from '../GroupPicker';
import { HelpHint } from '../HelpHint';
import { ErrorAlert, PageLoader } from '../QueryState';
import { UserPicker } from '../UserPicker';
import { ProcessFlow } from './ProcessFlow';
import { RoleAssignee, roleNeedsChoice } from './RoleAssignee';

/** The colour of a step's state in the flow. */
export const STEP_COLORS: Record<string, string> = {
  WAITING: 'gray',
  ACTIVE: 'blue',
  DONE: 'green',
  SKIPPED: 'yellow',
  ESCALATED: 'red',
};

const RUN_COLORS: Record<string, string> = { RUNNING: 'blue', ESCALATED: 'red', COMPLETED: 'green', STOPPED: 'gray' };

export function StepStateBadge({ state }: { state: string }) {
  const { t } = useTranslation();
  return (
    <Badge size="xs" variant="light" color={STEP_COLORS[state] ?? 'gray'}>
      {t(`process.state.${state}`, { defaultValue: state })}
    </Badge>
  );
}

export function RunStateBadge({ state }: { state: string }) {
  const { t } = useTranslation();
  return (
    <Badge size="sm" variant="light" color={RUN_COLORS[state] ?? 'gray'}>
      {t(`process.runState.${state}`, { defaultValue: state })}
    </Badge>
  );
}

type Dialog =
  | { kind: 'reassign'; step: ProcessStepView }
  | { kind: 'skip'; step: ProcessStepView }
  | { kind: 'deadline'; step: ProcessStepView }
  | { kind: 'add' }
  | null;

/**
 * The panel Process: the flow of the run as a tree, each step with its state, who does it
 * (planned while it waits), its deadline and escalation; the initiator's actions, disabled
 * with a "?" for everyone else. {@code highlight}: the key of a step to mark.
 */
export function ProcessPanel({ issueKey, highlight }: { issueKey: string; highlight?: string }) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const process = useProcess(issueKey);
  const [dialog, setDialog] = useState<Dialog>(null);

  const act = useMutation({
    mutationFn: ({ path, body }: { path: string; body?: unknown }) =>
      post<ProcessView>(`/api/v1/issues/${seg(issueKey)}/process${path}`, body),
    onSuccess: (view) => {
      queryClient.setQueryData(keys.process(issueKey), view);
      // Steps and the process issue change with it.
      void queryClient.invalidateQueries({ queryKey: ['issue'] });
      void queryClient.invalidateQueries({ queryKey: ['search'] });
      setDialog(null);
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  if (process.isPending) return <PageLoader />;
  if (process.isError) return <ErrorAlert error={process.error} />;
  const p = process.data;
  const open = p.state === 'RUNNING' || p.state === 'ESCALATED';
  const manage = p.canManage;
  const why = !open ? t('process.finished') : t('process.onlyInitiator');
  const escalated = p.steps.filter((s) => s.state === 'ESCALATED');
  const step = (s: ProcessStepView) => `/steps/${seg(s.key ?? '')}`;

  return (
    <Stack gap="sm">
      <Group justify="space-between">
        <Group gap="xs">
          <Text size="sm" fw={600}>
            {p.name}
          </Text>
          <RunStateBadge state={p.state} />
          {p.autoResolve && (
            <Badge size="xs" color="teal" variant="light" tt="none">
              {t('process.autoResolveShort')}
            </Badge>
          )}
        </Group>
        <Text size="xs" c="dimmed">
          {t('process.initiator')}: {p.initiator?.displayName ?? '—'}
        </Text>
      </Group>
      {!p.initiatorActive && open && <Alert color="yellow">{t('process.initiatorDeactivated')}</Alert>}
      {escalated.length > 0 && (
        <Alert color="red" icon={<IconAlertTriangle size={16} />} title={t('process.escalatedTitle')}>
          <Stack gap={2}>
            {escalated.map((s) => (
              <Text size="sm" key={s.position}>
                {t('process.stepNumber', { number: s.position })}
                {s.summary ? `: ${s.summary}` : ''} — {t(`process.escalation.${s.escalation ?? 'REJECTED'}`)}
              </Text>
            ))}
          </Stack>
        </Alert>
      )}

      <ProcessFlow
        nodes={p.steps.map((s) => ({
          position: s.position,
          waitsFor: s.waitsFor,
          color: STEP_COLORS[s.state],
          highlighted: !!highlight && s.key === highlight,
          content: !s.accessible ? (
            <Group gap="xs">
              <Text size="sm" c="dimmed" fs="italic">
                {t('process.noAccess', { number: s.position })}
              </Text>
              <StepStateBadge state={s.state} />
            </Group>
          ) : (
            <Group justify="space-between" wrap="nowrap" align="flex-start">
              <Stack gap={2} style={{ minWidth: 0 }}>
                <Group gap={6} wrap="nowrap">
                  <Anchor component={Link} to={`/browse/${s.key}`} size="sm" fw={500}>
                    {s.key}
                  </Anchor>
                  <Text size="sm" truncate>
                    {s.summary}
                  </Text>
                  {s.hidden && <IconEyeOff size={14} aria-label={t('process.hidden')} />}
                  {s.testRun && <IconFlask size={14} aria-label={t('process.testCase')} />}
                </Group>
                <Group gap={6}>
                  <StepStateBadge state={s.state} />
                  {s.escalation && (
                    <Badge size="xs" color="red" variant="filled">
                      {t(`process.escalation.${s.escalation}`)}
                    </Badge>
                  )}
                  <Text size="xs" c="dimmed">
                    {s.planned ? `${t('process.planned')}: ` : ''}
                    {s.role ? `${s.role.name}: ` : ''}
                    {s.assignee?.displayName ??
                      (s.group ? t('process.groupQueue', { name: s.group.name }) : t('issue.unassigned'))}
                  </Text>
                  {s.dueAt && (
                    <Text size="xs" c={s.escalation === 'OVERDUE' ? 'red' : 'dimmed'}>
                      {t('process.due', { when: formatDateTime(s.dueAt, i18n.language) })}
                    </Text>
                  )}
                </Group>
              </Stack>
              <StepActions
                step={s}
                manage={manage && open}
                why={why}
                busy={act.isPending}
                onReopen={() => act.mutate({ path: `${step(s)}/reopen` })}
                onDialog={(kind) => setDialog({ kind, step: s })}
              />
            </Group>
          ),
        }))}
      />

      <Group gap="xs">
        <Button
          size="xs"
          variant="default"
          leftSection={<IconPlus size={14} />}
          disabled={!manage || !open}
          onClick={() => setDialog({ kind: 'add' })}
        >
          {t('process.addStep')}
        </Button>
        <Button
          size="xs"
          variant="default"
          color="red"
          leftSection={<IconPlayerStop size={14} />}
          disabled={!manage || !open}
          loading={act.isPending && act.variables?.path === '/stop'}
          onClick={() => {
            if (window.confirm(t('process.stopConfirm'))) act.mutate({ path: '/stop' });
          }}
        >
          {t('process.stop')}
        </Button>
        {(!manage || !open) && <HelpHint anchor="processes" label={why} />}
      </Group>

      {dialog?.kind === 'reassign' && (
        <ReassignDialog
          projectKey={p.key.split('-')[0]!}
          step={dialog.step}
          busy={act.isPending}
          onClose={() => setDialog(null)}
          onSave={(body) => act.mutate({ path: `${step(dialog.step)}/reassign`, body })}
        />
      )}
      {dialog?.kind === 'skip' && (
        <SkipDialog
          step={dialog.step}
          busy={act.isPending}
          onClose={() => setDialog(null)}
          onSave={(reason) => act.mutate({ path: `${step(dialog.step)}/skip`, body: { reason } })}
        />
      )}
      {dialog?.kind === 'deadline' && (
        <DeadlineDialog
          step={dialog.step}
          busy={act.isPending}
          onClose={() => setDialog(null)}
          onSave={(dueAt) => act.mutate({ path: `${step(dialog.step)}/deadline`, body: { dueAt } })}
        />
      )}
      {dialog?.kind === 'add' && (
        <AddStepDialog
          projectKey={p.key.split('-')[0]!}
          steps={p.steps}
          busy={act.isPending}
          onClose={() => setDialog(null)}
          onSave={(body) => act.mutate({ path: '/steps', body })}
        />
      )}
    </Stack>
  );
}

function StepActions({
  step,
  manage,
  why,
  busy,
  onReopen,
  onDialog,
}: {
  step: ProcessStepView;
  manage: boolean;
  why: string;
  busy: boolean;
  onReopen: () => void;
  onDialog: (kind: 'reassign' | 'skip' | 'deadline') => void;
}) {
  const { t } = useTranslation();
  const finished = step.state === 'DONE' || step.state === 'SKIPPED';
  return (
    <Group gap={2} wrap="nowrap">
      <Menu position="bottom-end" withinPortal>
        <Menu.Target>
          <ActionIcon
            variant="subtle"
            color="gray"
            disabled={busy}
            aria-label={t('process.stepActions', { number: step.position })}
          >
            <IconDots size={16} />
          </ActionIcon>
        </Menu.Target>
        <Menu.Dropdown>
          {!manage && <Menu.Label>{why}</Menu.Label>}
          <Menu.Item
            leftSection={<IconRotate size={14} />}
            disabled={!manage || step.state !== 'ESCALATED'}
            onClick={onReopen}
          >
            {t('process.reopen')}
          </Menu.Item>
          <Menu.Item
            leftSection={<IconUserShare size={14} />}
            disabled={!manage || finished}
            onClick={() => onDialog('reassign')}
          >
            {t('process.reassign')}
          </Menu.Item>
          <Menu.Item
            leftSection={<IconPlayerSkipForward size={14} />}
            disabled={!manage || finished}
            onClick={() => onDialog('skip')}
          >
            {t('process.skip')}
          </Menu.Item>
          <Menu.Item
            leftSection={<IconCalendarTime size={14} />}
            disabled={!manage || finished}
            onClick={() => onDialog('deadline')}
          >
            {t('process.deadline')}
          </Menu.Item>
        </Menu.Dropdown>
      </Menu>
    </Group>
  );
}

function ReassignDialog({
  projectKey,
  step,
  busy,
  onClose,
  onSave,
}: {
  projectKey: string;
  step: ProcessStepView;
  busy: boolean;
  onClose: () => void;
  onSave: (body: { userId?: number; groupId?: number }) => void;
}) {
  const { t } = useTranslation();
  const [user, setUser] = useState<UserRef | null>(null);
  const [group, setGroup] = useState<GroupRef | null>(null);
  return (
    <Modal opened onClose={onClose} title={t('process.reassignTitle', { number: step.position })}>
      <Stack>
        <UserPicker
          label={t('process.user')}
          projectKey={projectKey}
          allowUnassigned={false}
          value={user}
          onChange={(u) => {
            setUser(u);
            if (u) setGroup(null);
          }}
        />
        <GroupPicker
          label={t('process.group')}
          projectKey={projectKey}
          value={group}
          onChange={(g) => {
            setGroup(g);
            if (g) setUser(null);
          }}
        />
        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button
            loading={busy}
            disabled={!user && !group}
            onClick={() => onSave(user ? { userId: user.id } : { groupId: group!.id })}
          >
            {t('common.save')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}

function SkipDialog({
  step,
  busy,
  onClose,
  onSave,
}: {
  step: ProcessStepView;
  busy: boolean;
  onClose: () => void;
  onSave: (reason: string) => void;
}) {
  const { t } = useTranslation();
  const [reason, setReason] = useState('');
  return (
    <Modal opened onClose={onClose} title={t('process.skipTitle', { number: step.position })}>
      <Stack>
        <Text size="sm">{t('process.skipHelp')}</Text>
        <Textarea label={t('process.reason')} autosize minRows={2} maxLength={1000} value={reason}
          onChange={(e) => setReason(e.currentTarget.value)} data-autofocus />
        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button loading={busy} onClick={() => onSave(reason.trim())}>
            {t('process.skip')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}

/** A local date and time as the value of an input of type datetime-local. */
function toLocalInput(iso: string | null): string {
  if (!iso) return '';
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function DeadlineDialog({
  step,
  busy,
  onClose,
  onSave,
}: {
  step: ProcessStepView;
  busy: boolean;
  onClose: () => void;
  onSave: (dueAt: string | null) => void;
}) {
  const { t } = useTranslation();
  const [value, setValue] = useState(toLocalInput(step.dueAt));
  return (
    <Modal opened onClose={onClose} title={t('process.deadlineTitle', { number: step.position })}>
      <Stack>
        <TextInput
          type="datetime-local"
          label={t('process.dueAt')}
          description={t('process.dueAtHelp')}
          value={value}
          onChange={(e) => setValue(e.currentTarget.value)}
          data-autofocus
        />
        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button loading={busy} onClick={() => onSave(value ? new Date(value).toISOString() : null)}>
            {t('common.save')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}

function AddStepDialog({
  projectKey,
  steps,
  busy,
  onClose,
  onSave,
}: {
  projectKey: string;
  steps: ProcessStepView[];
  busy: boolean;
  onClose: () => void;
  onSave: (body: ProcessAddStepRequest) => void;
}) {
  const { t } = useTranslation();
  const last = steps.filter((s) => s.key).at(-1);
  const [summary, setSummary] = useState('');
  const [kind, setKind] = useState<AssigneeKind>('INITIATOR');
  const [user, setUser] = useState<UserRef | null>(null);
  const [group, setGroup] = useState<GroupRef | null>(null);
  const [role, setRole] = useState<string | null>(null);
  const roles = useAllProjectRoles().data;
  const members = useProcessRoleMembers(projectKey, role ? Number(role) : null).data;
  const [waitsFor, setWaitsFor] = useState<string[]>(last?.key ? [last.key] : []);
  const [hidden, setHidden] = useState(false);
  const [days, setDays] = useState<number | ''>('');
  const ready =
    summary.trim() !== '' &&
    (kind !== 'USER' || user) &&
    (kind !== 'GROUP' || group) &&
    (kind !== 'ROLE' || (members && (!roleNeedsChoice(members) || user || group)));
  return (
    <Modal opened onClose={onClose} title={t('process.addStepTitle')} size="lg">
      <Stack>
        <TextInput label={t('process.stepSummary')} required maxLength={255} value={summary}
          onChange={(e) => setSummary(e.currentTarget.value)} data-autofocus />
        <Select
          label={t('process.who')}
          allowDeselect={false}
          data={(['USER', 'GROUP', 'ROLE', 'INITIATOR'] as AssigneeKind[]).map((k) => ({
            value: k,
            label: t(`process.kind.${k}`),
          }))}
          value={kind}
          onChange={(k) => {
            if (!k) return;
            setKind(k as AssigneeKind);
            setUser(null);
            setGroup(null);
          }}
        />
        {kind === 'USER' && (
          <UserPicker label={t('process.user')} required projectKey={projectKey} allowUnassigned={false}
            value={user} onChange={setUser} />
        )}
        {kind === 'GROUP' && (
          <GroupPicker label={t('process.group')} required projectKey={projectKey} value={group} onChange={setGroup} />
        )}
        {kind === 'ROLE' && (
          <>
            <Select
              label={t('process.role')}
              required
              searchable
              data={(roles ?? []).map((r) => ({ value: String(r.id), label: r.name }))}
              value={role}
              onChange={(v) => {
                setRole(v);
                setUser(null);
                setGroup(null);
              }}
              comboboxProps={{ withinPortal: true }}
            />
            {role && (
              <RoleAssignee
                projectKey={projectKey}
                label={t('processRoles.member')}
                members={members}
                value={{ user, group }}
                onChange={(v) => {
                  setUser(v.user);
                  setGroup(v.group);
                }}
              />
            )}
          </>
        )}
        <MultiSelect
          label={t('process.waitsFor')}
          data={steps.filter((s) => s.key).map((s) => ({ value: s.key!, label: `${s.position}. ${s.summary}` }))}
          value={waitsFor}
          onChange={setWaitsFor}
          comboboxProps={{ withinPortal: true }}
        />
        <NumberInput label={t('process.durationDays')} min={1} max={366} allowDecimal={false} value={days}
          onChange={(v) => setDays(v === '' ? '' : Number(v))} maw={220} />
        <Checkbox label={t('process.hidden')} checked={hidden} onChange={(e) => setHidden(e.currentTarget.checked)} />
        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button
            loading={busy}
            disabled={!ready}
            onClick={() =>
              onSave({
                summary: summary.trim(),
                assigneeKind: kind,
                userId: kind === 'USER' || kind === 'ROLE' ? (user?.id ?? undefined) : undefined,
                groupId: kind === 'GROUP' || kind === 'ROLE' ? (group?.id ?? undefined) : undefined,
                roleId: kind === 'ROLE' && role ? Number(role) : undefined,
                hidden,
                durationHours: days === '' ? undefined : days * 24,
                waitsFor,
              })
            }
          >
            {t('process.addStep')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}
