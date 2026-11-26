// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Anchor, Badge, Button, Group, Paper, Progress, Stack, Text, Textarea, Tooltip } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconCheck, IconX } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { put, seg } from '../../api/client';
import { keys, useTestStepResults, useTestSteps } from '../../api/queries';
import type { SetStepResultRequest, TestProgress, TestRunResponse, TestRunStep } from '../../api/types';
import { formatDateTime } from '../../lib/format';
import { HelpHint } from '../HelpHint';
import { Markdown } from '../Markdown';
import { ErrorAlert, PageLoader } from '../QueryState';

const RESULT_COLORS: Record<string, string> = { PASSED: 'green', FAILED: 'red', NOT_RUN: 'gray' };

/** "Passed" or "Failed" for a complete run. */
export function TestOutcomeBadge({ outcome }: { outcome: string }) {
  const { t } = useTranslation();
  const passed = outcome === 'PASSED';
  return (
    <Badge
      size="sm"
      color={passed ? 'green' : 'red'}
      variant="light"
      leftSection={passed ? <IconCheck size={12} /> : <IconX size={12} />}
    >
      {t(`tests.outcome.${outcome}`, { defaultValue: outcome })}
    </Badge>
  );
}

/** "5/7" for a run in lists and on the board: red when a step failed, with a mark when complete. */
export function TestProgressIndicator({ progress }: { progress: TestProgress }) {
  const { t } = useTranslation();
  const color = progress.failed > 0 ? 'red' : progress.outcome === 'PASSED' ? 'green' : 'gray';
  return (
    <Tooltip
      label={t('tests.progressLabel', { run: progress.run, total: progress.total, failed: progress.failed })}
      withinPortal
    >
      <Badge
        size="xs"
        color={color}
        variant="light"
        tt="none"
        leftSection={
          progress.outcome === 'PASSED' ? (
            <IconCheck size={10} />
          ) : progress.outcome === 'FAILED' ? (
            <IconX size={10} />
          ) : undefined
        }
      >
        {progress.run}/{progress.total}
      </Badge>
    </Tooltip>
  );
}

/**
 * The panel Test steps of a test run: per step the action, the expected result, the result
 * buttons, a note and who set it; above them the progress and, when complete, the outcome.
 */
export function TestRunPanel({ issueKey, projectKey }: { issueKey: string; projectKey: string }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const run = useTestSteps(issueKey, true);
  const results = useTestStepResults().data;

  const save = useMutation({
    mutationFn: ({ stepId, request }: { stepId: number; request: SetStepResultRequest }) =>
      put<TestRunResponse>(`/api/v1/issues/${seg(issueKey)}/test-steps/${stepId}`, request),
    onSuccess: (updated) => {
      queryClient.setQueryData(keys.testSteps(issueKey), updated);
      void queryClient.invalidateQueries({ queryKey: keys.issue(issueKey) });
      void queryClient.invalidateQueries({ queryKey: keys.history(issueKey) });
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  if (run.isPending) return <PageLoader />;
  if (run.isError) return <ErrorAlert error={run.error} />;
  const r = run.data;
  const finals = new Set((results ?? []).filter((x) => x.isFinal).map((x) => x.name));
  const failing = new Set((results ?? []).filter((x) => x.failsRun).map((x) => x.name));
  const done = r.steps.filter((s) => finals.has(s.result)).length;
  const failed = r.steps.filter((s) => failing.has(s.result)).length;
  const order = (results ?? []).map((x) => x.name).filter((n) => n !== 'NOT_RUN');

  return (
    <Stack gap="sm">
      <Group justify="space-between">
        <Group gap="xs">
          <Text size="sm" c="dimmed">
            {t('tests.testCase')}:
          </Text>
          {r.testCaseId != null ? (
            <Anchor component={Link} to={`/projects/${projectKey}?tab=tests`} size="sm">
              {r.testCaseName}
            </Anchor>
          ) : (
            <Text size="sm">{r.testCaseName}</Text>
          )}
        </Group>
        {r.outcome && <TestOutcomeBadge outcome={r.outcome} />}
      </Group>
      <div>
        <Progress.Root size="lg">
          <Progress.Section value={(100 * (done - failed)) / Math.max(1, r.steps.length)} color="green" />
          <Progress.Section value={(100 * failed) / Math.max(1, r.steps.length)} color="red" />
        </Progress.Root>
        <Text size="xs" c="dimmed" mt={4}>
          {t('tests.progressLabel', { run: done, total: r.steps.length, failed })}
        </Text>
      </div>
      {r.steps.map((step) => (
        <StepRow
          key={step.id}
          step={step}
          order={order}
          canRecord={r.canRecord}
          saving={save.isPending && save.variables?.stepId === step.id}
          onSave={(request) => save.mutate({ stepId: step.id, request })}
        />
      ))}
    </Stack>
  );
}

function StepRow({
  step,
  order,
  canRecord,
  saving,
  onSave,
}: {
  step: TestRunStep;
  order: string[];
  canRecord: boolean;
  saving: boolean;
  onSave: (request: SetStepResultRequest) => void;
}) {
  const { t, i18n } = useTranslation();
  const [note, setNote] = useState(step.note ?? '');
  useEffect(() => setNote(step.note ?? ''), [step.note]);
  const showNote = step.result === 'FAILED' || !!step.note;
  const label = (name: string) => t(`tests.result.${name}`, { defaultValue: name });

  return (
    <Paper withBorder p="sm" style={{ borderLeft: `4px solid var(--mantine-color-${RESULT_COLORS[step.result] ?? 'gray'}-5)` }}>
      <Group justify="space-between" align="flex-start" wrap="nowrap">
        <Stack gap={4} style={{ flex: 1, minWidth: 0 }}>
          <Text size="xs" c="dimmed" fw={600}>
            {t('tests.stepNumber', { number: step.position })}
          </Text>
          <Markdown text={step.action} size="sm" />
          {step.expectedResult && (
            <>
              <Text size="xs" c="dimmed" fw={600}>
                {t('tests.expectedResult')}
              </Text>
              <Markdown text={step.expectedResult} size="sm" />
            </>
          )}
        </Stack>
        <Stack gap={4} align="flex-end">
          <Group gap={4} wrap="nowrap">
            {order.map((name) => (
              <Button
                key={name}
                size="compact-xs"
                color={RESULT_COLORS[name] ?? 'blue'}
                variant={step.result === name ? 'filled' : 'default'}
                disabled={!canRecord}
                loading={saving && step.result !== name}
                onClick={() => onSave({ result: name, note: note || undefined })}
              >
                {label(name)}
              </Button>
            ))}
            <Button
              size="compact-xs"
              variant="subtle"
              color="gray"
              disabled={!canRecord || step.result === 'NOT_RUN'}
              onClick={() => onSave({ result: 'NOT_RUN' })}
            >
              {label('NOT_RUN')}
            </Button>
            {!canRecord && <HelpHint anchor="tests" label={t('tests.cannotRecord')} />}
          </Group>
          {step.resultBy && (
            <Text size="xs" c="dimmed">
              {t('tests.resultBy', {
                name: step.resultBy.displayName,
                when: formatDateTime(step.resultAt, i18n.language),
              })}
            </Text>
          )}
        </Stack>
      </Group>
      {showNote && (
        <Textarea
          mt="xs"
          size="xs"
          label={t('tests.note')}
          placeholder={t('tests.notePlaceholder')}
          autosize
          minRows={2}
          value={note}
          disabled={!canRecord}
          onChange={(e) => setNote(e.currentTarget.value)}
          onBlur={() => {
            if (note !== (step.note ?? '') && step.result !== 'NOT_RUN') onSave({ result: step.result, note });
          }}
        />
      )}
    </Paper>
  );
}
