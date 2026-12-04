// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Anchor, Badge, Button, Checkbox, Group, Paper, PasswordInput, Progress, Stack, Switch, Table, Text, TextInput, Title } from '@mantine/core';
import { IconCircleCheck, IconCircleX, IconInfoCircle } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { del, post, put } from '../../api/client';
import { keys, useStorageJob, useStorageStatus } from '../../api/queries';
import type { StorageJob, StorageJobResponse, StorageStatus, StorageTestResult } from '../../api/types';
import { HelpHint } from '../../components/HelpHint';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { formatBytes, formatDateTime } from '../../lib/format';
import { notifyError, notifySaved } from '../../lib/notify';

type Field = 'bucket' | 'prefix' | 'endpoint' | 'region' | 'pathStyleAccess' | 'accessKeyId' | 'secretAccessKey';

const VARIABLES: Record<Field, string> = {
  bucket: 'BUGGYWUGGY_S3_BUCKET',
  prefix: 'BUGGYWUGGY_S3_PREFIX',
  endpoint: 'BUGGYWUGGY_S3_ENDPOINT',
  region: 'BUGGYWUGGY_S3_REGION',
  pathStyleAccess: 'BUGGYWUGGY_S3_PATH_STYLE_ACCESS',
  accessKeyId: 'BUGGYWUGGY_S3_ACCESS_KEY_ID',
  secretAccessKey: 'BUGGYWUGGY_S3_SECRET_ACCESS_KEY',
};

/** Administration → Storage: where the attachments are, a test, the S3 settings, moving and checking. */
export function StoragePage() {
  const status = useStorageStatus();
  if (status.isPending) return <PageLoader />;
  if (status.isError) return <ErrorAlert error={status.error} />;
  return <StorageView status={status.data} />;
}

function StorageView({ status }: { status: StorageStatus }) {
  const { t } = useTranslation();
  return (
    <Stack>
      <Text size="sm" c="dimmed">
        {t('storage.intro')}
      </Text>
      <Where status={status} />
      <TestPanel status={status} />
      <S3Form key={JSON.stringify(status.s3)} status={status} />
      <MovePanel status={status} />
      <CheckPanel status={status} />
      {status.job && <JobPanel jobId={status.job.id} />}
    </Stack>
  );
}

function Where({ status }: { status: StorageStatus }) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const running = status.job?.status === 'RUNNING';
  const removeOld = useJobStart(queryClient);
  return (
    <Paper withBorder p="md">
      <Stack gap="xs">
        <Title order={4}>{t('storage.whereTitle')}</Title>
        <Group gap="xs">
          <Badge variant="light">{t(`storage.type.${status.active}`)}</Badge>
          <Text size="sm" ff="monospace">
            {status.activeLocation}
          </Text>
        </Group>
        <Text size="sm">
          {t('storage.attachments', { n: status.attachmentCount, size: formatBytes(status.attachmentBytes, i18n.language) })}
          {status.fileFreeBytes !== null && ` · ${t('storage.free', { size: formatBytes(status.fileFreeBytes, i18n.language) })}`}
        </Text>
        {status.previous && (
          <Alert color="yellow" icon={<IconInfoCircle />}>
            <Stack gap="xs">
              <Text size="sm">{t('storage.previous', { location: status.previousLocation ?? t(`storage.type.${status.previous}`) })}</Text>
              <Group gap="xs">
                <Button
                  size="xs"
                  variant="light"
                  color="yellow"
                  disabled={running}
                  loading={removeOld.isPending}
                  onClick={() => removeOld.mutate({ kind: 'REMOVE_OLD', verifyChecksums: false })}
                >
                  {t('storage.removeOld')}
                </Button>
                {running && <HelpHint label={t('storage.jobRunning')} />}
              </Group>
            </Stack>
          </Alert>
        )}
      </Stack>
    </Paper>
  );
}

function TestPanel({ status }: { status: StorageStatus }) {
  const { t } = useTranslation();
  const [result, setResult] = useState<StorageTestResult | null>(null);
  const test = useMutation({
    mutationFn: (type: 'FILE' | 'S3') => post<StorageTestResult>('/api/v1/admin/storage/test', { type, s3: null }),
    onMutate: () => setResult(null),
    onSuccess: setResult,
    onError: notifyError,
  });
  const noBucket = !status.s3.bucket;
  return (
    <Paper withBorder p="md">
      <Stack gap="xs">
        <Title order={4}>{t('storage.testTitle')}</Title>
        <Text size="sm" c="dimmed">
          {t('storage.testHelp')}
        </Text>
        <Group gap="xs">
          <Button variant="light" loading={test.isPending && test.variables === 'FILE'} onClick={() => test.mutate('FILE')}>
            {t('storage.testFile')}
          </Button>
          <Button variant="light" disabled={noBucket} loading={test.isPending && test.variables === 'S3'} onClick={() => test.mutate('S3')}>
            {t('storage.testS3')}
          </Button>
          {noBucket && <HelpHint label={t('storage.noBucket')} />}
        </Group>
        {result && <TestResultView result={result} />}
      </Stack>
    </Paper>
  );
}

function TestResultView({ result }: { result: StorageTestResult }) {
  const { t } = useTranslation();
  return (
    <Alert color={result.ok ? 'green' : 'red'} icon={result.ok ? <IconCircleCheck /> : <IconCircleX />}>
      <Stack gap={4}>
        <Text size="sm" fw={500}>
          {t(result.ok ? 'storage.testOk' : 'storage.testFailed', { location: result.location })}
        </Text>
        {result.steps.map((s) => (
          <Text key={s.step} size="sm">
            {s.ok ? '✓' : '✗'} {t('storage.stepResult', { step: t(`storage.step.${s.step}`), ms: s.millis })}
            {s.error ? `: ${s.error}` : ''}
          </Text>
        ))}
      </Stack>
    </Alert>
  );
}

function S3Form({ status }: { status: StorageStatus }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const s3 = status.s3;
  const [values, setValues] = useState({
    bucket: s3.bucket ?? '',
    prefix: s3.prefix,
    endpoint: s3.endpoint ?? '',
    region: s3.region ?? '',
    accessKeyId: s3.accessKeyId ?? '',
  });
  const [pathStyleAccess, setPathStyleAccess] = useState(s3.pathStyleAccess);
  const [secret, setSecret] = useState('');
  const running = status.job?.status === 'RUNNING';
  const fixed = (f: Field) => s3.origins[f] === 'ENVIRONMENT' || s3.origins[f] === 'CONFIG_FILE';
  const fixedHint = (f: Field) =>
    s3.origins[f] === 'ENVIRONMENT' ? t('storage.origin.ENVIRONMENT', { variable: VARIABLES[f] }) : t('storage.origin.CONFIG_FILE');
  const secretFixed = fixed('secretAccessKey');
  const secretBlocked = secretFixed || !status.storageKeyAvailable;

  const onSaved = (saved: StorageStatus) => {
    queryClient.setQueryData(keys.storageStatus, saved);
    notifySaved();
  };
  const save = useMutation({
    mutationFn: () => put<StorageStatus>('/api/v1/admin/storage/s3', { ...values, pathStyleAccess, secretAccessKey: secret || null }),
    onSuccess: onSaved,
    onError: notifyError,
  });
  const removeSecret = useMutation({
    mutationFn: () => del<StorageStatus>('/api/v1/admin/storage/s3/secret'),
    onSuccess: onSaved,
    onError: notifyError,
  });
  const [result, setResult] = useState<StorageTestResult | null>(null);
  const test = useMutation({
    mutationFn: () =>
      post<StorageTestResult>('/api/v1/admin/storage/test', {
        type: 'S3',
        s3: { ...values, pathStyleAccess, secretAccessKey: secret || null },
      }),
    onMutate: () => setResult(null),
    onSuccess: setResult,
    onError: notifyError,
  });

  const text = (f: Exclude<Field, 'pathStyleAccess' | 'secretAccessKey'>, description?: string, placeholder?: string) => (
    <Group gap="xs" align="flex-end" wrap="nowrap">
      <TextInput
        style={{ flex: 1 }}
        label={t(`storage.field.${f}`)}
        description={description}
        placeholder={placeholder}
        disabled={fixed(f)}
        value={values[f]}
        onChange={(e) => {
          const value = e.currentTarget.value;
          setValues((v) => ({ ...v, [f]: value }));
        }}
      />
      {fixed(f) && <HelpHint label={fixedHint(f)} />}
    </Group>
  );

  return (
    <Paper withBorder p="md">
      <Stack gap="sm" maw={620}>
        <Title order={4}>{t('storage.s3Title')}</Title>
        <Text size="sm" c="dimmed">
          {t('storage.s3Help')}
        </Text>
        {text('bucket')}
        {text('prefix', t('storage.prefixHelp'))}
        {text('endpoint', t('storage.endpointHelp'), 'https://s3.example.org')}
        {text('region', t('storage.regionHelp'))}
        <Group gap="xs">
          <Switch
            label={t('storage.field.pathStyleAccess')}
            description={t('storage.pathStyleHelp')}
            disabled={fixed('pathStyleAccess')}
            checked={pathStyleAccess}
            onChange={(e) => setPathStyleAccess(e.currentTarget.checked)}
          />
          {fixed('pathStyleAccess') && <HelpHint label={fixedHint('pathStyleAccess')} />}
        </Group>
        {text('accessKeyId')}
        <Group gap="xs" align="flex-end" wrap="nowrap">
          <PasswordInput
            style={{ flex: 1 }}
            label={t('storage.field.secretAccessKey')}
            description={s3.secretSet ? t('storage.secretStored') : undefined}
            placeholder={s3.secretSet ? '••••••••••••' : undefined}
            autoComplete="new-password"
            disabled={secretBlocked}
            value={secret}
            onChange={(e) => setSecret(e.currentTarget.value)}
          />
          {secretFixed && <HelpHint label={fixedHint('secretAccessKey')} />}
          {!secretFixed && !status.storageKeyAvailable && <HelpHint label={t('storage.noKey')} />}
        </Group>
        <Group gap="xs">
          <Button loading={save.isPending} disabled={running || !values.bucket.trim()} onClick={() => save.mutate()}>
            {t('common.save')}
          </Button>
          <Button variant="light" loading={test.isPending} disabled={!values.bucket.trim()} onClick={() => test.mutate()}>
            {t('storage.testForm')}
          </Button>
          {s3.secretSet && s3.origins.secretAccessKey === 'PAGE' && (
            <Button variant="subtle" color="red" loading={removeSecret.isPending} disabled={running} onClick={() => removeSecret.mutate()}>
              {t('storage.removeSecret')}
            </Button>
          )}
          {running && <HelpHint label={t('storage.jobRunning')} />}
          {!running && !values.bucket.trim() && <HelpHint label={t('storage.noBucket')} />}
        </Group>
        <Text size="xs" c="dimmed">
          {t('storage.saveHelp')}
        </Text>
        {result && <TestResultView result={result} />}
      </Stack>
    </Paper>
  );
}

function useJobStart(queryClient: ReturnType<typeof useQueryClient>) {
  return useMutation({
    mutationFn: (request: { kind: StorageJob['kind']; verifyChecksums: boolean }) =>
      post<StorageJobResponse>('/api/v1/admin/storage/jobs', request),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: keys.storageStatus }),
    onError: notifyError,
  });
}

function MovePanel({ status }: { status: StorageStatus }) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const start = useJobStart(queryClient);
  const target = status.active === 'FILE' ? 'S3' : 'FILE';
  const running = status.job?.status === 'RUNNING';
  const noBucket = target === 'S3' && !status.s3.bucket;
  const reason = status.typeFixed ? t('storage.moveFixed') : running ? t('storage.jobRunning') : noBucket ? t('storage.noBucket') : null;
  return (
    <Paper withBorder p="md">
      <Stack gap="xs">
        <Title order={4}>{t('storage.moveTitle')}</Title>
        <Text size="sm" c="dimmed">
          {t('storage.moveHelp')}
        </Text>
        <Text size="sm">
          {t('storage.moveWhat', {
            n: status.attachmentCount,
            size: formatBytes(status.attachmentBytes, i18n.language),
            target: t(`storage.type.${target}`),
          })}
        </Text>
        <Group gap="xs">
          <Button disabled={reason !== null} loading={start.isPending} onClick={() => start.mutate({ kind: 'MOVE', verifyChecksums: true })}>
            {t(`storage.moveTo.${target}`)}
          </Button>
          {reason && <HelpHint label={reason} />}
        </Group>
        {status.typeFixed && (
          <Text size="xs" c="dimmed">
            <Anchor href="/help/admin-guide#moving-attachments-by-hand" target="_blank" rel="noopener" size="xs">
              {t('storage.moveByHand')}
            </Anchor>
          </Text>
        )}
      </Stack>
    </Paper>
  );
}

function CheckPanel({ status }: { status: StorageStatus }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const start = useJobStart(queryClient);
  const [verify, setVerify] = useState(false);
  const running = status.job?.status === 'RUNNING';
  return (
    <Paper withBorder p="md">
      <Stack gap="xs">
        <Title order={4}>{t('storage.checkTitle')}</Title>
        <Text size="sm" c="dimmed">
          {t('storage.checkHelp')}
        </Text>
        <Checkbox label={t('storage.verify')} checked={verify} onChange={(e) => setVerify(e.currentTarget.checked)} />
        <Group gap="xs">
          <Button variant="light" disabled={running} loading={start.isPending} onClick={() => start.mutate({ kind: 'CHECK', verifyChecksums: verify })}>
            {t('storage.check')}
          </Button>
          {running && <HelpHint label={t('storage.jobRunning')} />}
        </Group>
      </Stack>
    </Paper>
  );
}

function JobPanel({ jobId }: { jobId: number }) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const query = useStorageJob(jobId);
  const cancel = useMutation({
    mutationFn: () => post<StorageJobResponse>(`/api/v1/admin/storage/jobs/${jobId}/cancel`, {}),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: keys.storageStatus }),
    onError: notifyError,
  });
  const data = query.data;
  if (!data) return null;
  const job = data.job;
  const handled = job.done + job.skipped + job.failed;
  const running = job.status === 'RUNNING';
  const color = job.status === 'DONE' ? 'green' : job.status === 'RUNNING' ? 'blue' : job.status === 'CANCELLED' ? 'gray' : 'red';
  return (
    <Paper withBorder p="md">
      <Stack gap="xs">
        <Group gap="xs">
          <Title order={4}>{t(`storage.kind.${job.kind}`)}</Title>
          <Badge color={color} variant="light">
            {t(`storage.status.${job.status}`)}
          </Badge>
        </Group>
        <Text size="xs" c="dimmed">
          {t('storage.startedBy', { at: formatDateTime(job.startedAt, i18n.language), user: job.startedBy ?? '?' })}
        </Text>
        <Progress value={job.total > 0 ? (100 * handled) / job.total : 100} animated={running} />
        <Text size="sm">
          {t('storage.progress', { handled, total: job.total, done: job.done, skipped: job.skipped, failed: job.failed })}
        </Text>
        {job.message && (
          <Text size="sm" c="red">
            {job.message}
          </Text>
        )}
        {running && (
          <Group>
            <Button size="xs" variant="default" loading={cancel.isPending} onClick={() => cancel.mutate()}>
              {t('storage.cancel')}
            </Button>
          </Group>
        )}
        {data.problems.length > 0 && (
          <Table striped withTableBorder>
            <Table.Thead>
              <Table.Tr>
                <Table.Th>{t('storage.col.issue')}</Table.Th>
                <Table.Th>{t('storage.col.file')}</Table.Th>
                <Table.Th>{t('storage.col.problem')}</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {data.problems.map((p) => (
                <Table.Tr key={`${p.attachmentId}-${p.kind}`}>
                  <Table.Td>
                    <Anchor component={Link} to={`/browse/${p.issueKey}`} size="sm">
                      {p.issueKey}
                    </Anchor>
                  </Table.Td>
                  <Table.Td>{p.fileName}</Table.Td>
                  <Table.Td>
                    {t(`storage.problem.${p.kind}`)}
                    {p.detail ? `: ${p.detail}` : ''}
                  </Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        )}
      </Stack>
    </Paper>
  );
}
