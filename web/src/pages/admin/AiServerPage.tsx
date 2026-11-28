// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Button, Code, Group, List, NumberInput, Paper, PasswordInput, Stack, Switch, Text, TextInput, Title } from '@mantine/core';
import { IconAlertTriangle, IconCircleCheck, IconCircleX } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import type { TFunction } from 'i18next';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { post, put } from '../../api/client';
import { keys, useAiServerSettings } from '../../api/queries';
import type { AiServerSettingsResponse, AiServerTestResult } from '../../api/types';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { notifyError, notifySaved } from '../../lib/notify';

/** Admin → AI server: where the AI server is, its API key, and a connection test. */
export function AiServerPage() {
  const settings = useAiServerSettings();
  if (settings.isPending) return <PageLoader />;
  if (settings.isError) return <ErrorAlert error={settings.error} />;
  return <AiServerForm key={JSON.stringify(settings.data)} settings={settings.data} />;
}

function AiServerForm({ settings }: { settings: AiServerSettingsResponse }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [url, setUrl] = useState(settings.url ?? '');
  const [apiKey, setApiKey] = useState('');
  const [timeout, setTimeoutSeconds] = useState<number | string>(settings.timeoutSeconds);
  const [enabled, setEnabled] = useState(settings.enabled);
  const [result, setResult] = useState<AiServerTestResult | null>(null);

  const save = useMutation({
    mutationFn: () =>
      put<AiServerSettingsResponse>('/api/v1/admin/ai', {
        url,
        apiKey: apiKey || null,
        timeoutSeconds: Number(timeout),
        enabled,
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(keys.aiServerSettings, saved);
      notifySaved();
    },
    onError: notifyError,
  });
  const test = useMutation({
    mutationFn: () =>
      post<AiServerTestResult>('/api/v1/admin/ai/test', { url, apiKey: apiKey || null, timeoutSeconds: Number(timeout) }),
    onMutate: () => setResult(null),
    onSuccess: setResult,
    onError: notifyError,
  });

  return (
    <Stack>
      <Text size="sm" c="dimmed">
        {t('aiServer.intro')}
      </Text>
      <Paper withBorder p="md">
        <Stack gap="sm" maw={620}>
          <TextInput
            label={t('aiServer.url')}
            description={t('aiServer.urlHelp')}
            placeholder="https://ai.example.lan:8090"
            value={url}
            onChange={(e) => setUrl(e.currentTarget.value)}
          />
          <PasswordInput
            label={t('aiServer.apiKey')}
            description={settings.apiKeySet ? t('aiServer.apiKeyStored') : t('aiServer.apiKeyHelp')}
            placeholder={settings.apiKeySet ? '••••••••••••' : undefined}
            autoComplete="new-password"
            value={apiKey}
            onChange={(e) => setApiKey(e.currentTarget.value)}
          />
          <NumberInput label={t('aiServer.timeout')} min={1} max={120} allowDecimal={false} w={200} value={timeout} onChange={setTimeoutSeconds} />
          <Switch
            label={t('aiServer.enabled')}
            description={t('aiServer.enabledHelp')}
            checked={enabled}
            onChange={(e) => setEnabled(e.currentTarget.checked)}
          />
          <Group>
            <Button loading={save.isPending} disabled={timeout === ''} onClick={() => save.mutate()}>
              {t('common.save')}
            </Button>
            <Button
              variant="light"
              loading={test.isPending}
              disabled={!url.trim() || timeout === '' || (!apiKey && !settings.apiKeySet)}
              onClick={() => test.mutate()}
            >
              {t('aiServer.test')}
            </Button>
          </Group>
          <Text size="xs" c="dimmed">
            {t('aiServer.testHelp')}
          </Text>
        </Stack>
      </Paper>
      {result && <TestResultView result={result} />}
      <DatabaseAccount settings={settings} />
    </Stack>
  );
}

const ROLE_NAME = /^[a-z_][a-z0-9_]{0,62}$/;

/** The statements that give the AI server's own database account read access to ai_read, and nothing else. */
export function grantStatements(account: string, database: string, owner: string) {
  return [
    `create role ${account} login password 'choose-a-long-random-password';`,
    `alter role ${account} set default_transaction_read_only = on;`,
    `alter role ${account} set statement_timeout = '30s';`,
    `grant connect on database ${database} to ${account};`,
    `grant usage on schema ai_read to ${account};`,
    `grant select on all tables in schema ai_read to ${account};`,
    `grant execute on all functions in schema ai_read to ${account};`,
    `alter default privileges for role ${owner} in schema ai_read grant select on tables to ${account};`,
    `alter default privileges for role ${owner} in schema ai_read grant execute on functions to ${account};`,
  ].join('\n');
}

function DatabaseAccount({ settings }: { settings: AiServerSettingsResponse }) {
  const { t } = useTranslation();
  const [account, setAccount] = useState('buggywuggy_ai');
  const valid = ROLE_NAME.test(account);
  return (
    <Paper withBorder p="md">
      <Stack gap="sm">
        <Title order={4}>{t('aiServer.dbTitle')}</Title>
        <Text size="sm">{t('aiServer.dbIntro')}</Text>
        <TextInput
          label={t('aiServer.dbAccount')}
          maw={320}
          value={account}
          onChange={(e) => setAccount(e.currentTarget.value.trim())}
          error={valid ? undefined : t('aiServer.dbAccountInvalid')}
        />
        {valid && (
          <Code block>{grantStatements(account, settings.databaseName, settings.databaseOwner)}</Code>
        )}
        <Text size="xs" c="dimmed">
          {t('aiServer.dbHelp')}
        </Text>
      </Stack>
    </Paper>
  );
}

/** The parts of the AI server's status that are shown; it comes from another program, so all optional. */
type StatusShape = {
  serverVersion?: string;
  index?: { issues?: number; state?: string; progress?: { done?: number; total?: number } };
  details?: {
    hardware?: {
      host?: string;
      cpu?: string;
      cpuThreads?: number;
      memoryTotalMb?: number;
      gpus?: { name?: string; memoryTotalMb?: number; memoryUsedMb?: number; driver?: string; cuda?: string }[];
      gpuError?: string;
    };
    ollama?: { reachable?: boolean; version?: string };
    models?: { role?: string; name?: string; available?: boolean; loaded?: boolean; onGpuPercent?: number }[];
    license?: { valid?: boolean; holder?: string; validUntil?: string; reason?: string; users?: number; usersInUse?: number };
    database?: { configured?: boolean; connected?: boolean; error?: string };
    tls?: boolean;
    dataLeavesServer?: boolean;
    warnings?: string[];
  };
};

/** A message key of BuggyWuggy or of the AI server, translated; unknown keys are shown as they are. */
export function reasonText(t: TFunction, code: string, detail?: string | null) {
  return t(`aiServer.reason.${code.replaceAll('.', '_')}`, { defaultValue: code, detail: detail ?? '' });
}

const gb = (mb?: number) => (mb === undefined ? '?' : (mb / 1024).toFixed(1).replace(/\.0$/, ''));

function TestResultView({ result }: { result: AiServerTestResult }) {
  const { t } = useTranslation();
  const color = result.state === 'CONNECTED' ? 'green' : result.state === 'NOT_READY' ? 'orange' : 'red';
  const icon =
    result.state === 'CONNECTED' ? <IconCircleCheck /> : result.state === 'NOT_READY' ? <IconAlertTriangle /> : <IconCircleX />;
  const title = t(result.state === 'CONNECTED' ? 'aiServer.connected' : result.state === 'NOT_READY' ? 'aiServer.notReady' : 'aiServer.failed');
  const status = result.status as StatusShape | null | undefined;
  const details = status?.details;
  const hw = details?.hardware;
  return (
    <Alert color={color} icon={icon} title={title} variant="light" maw={820}>
      <Stack gap={6}>
        {result.code && <Text size="sm">{reasonText(t, result.code, result.detail)}</Text>}
        {status && (
          <>
            {hw && (
              <Text size="sm" fw={500}>
                {t('aiServer.server', { host: hw.host ?? '?' })}
              </Text>
            )}
            <List size="sm" spacing={2}>
              {(hw?.gpus ?? []).map((g, i) => (
                <List.Item key={i}>
                  {t('aiServer.gpu', {
                    name: g.name ?? '?',
                    total: gb(g.memoryTotalMb),
                    used: gb(g.memoryUsedMb),
                    driver: g.driver ?? '?',
                    cuda: g.cuda ?? '?',
                  })}
                </List.Item>
              ))}
              {hw && !hw.gpus?.length && <List.Item>{t('aiServer.noGpu', { why: hw.gpuError ? ` (${hw.gpuError})` : '' })}</List.Item>}
              {hw?.cpu && (
                <List.Item>{t('aiServer.cpu', { cpu: hw.cpu, threads: hw.cpuThreads ?? '?', memory: gb(hw.memoryTotalMb) })}</List.Item>
              )}
              {details?.ollama && (
                <List.Item>
                  {details.ollama.reachable ? t('aiServer.ollama', { version: details.ollama.version ?? '?' }) : t('aiServer.ollamaDown')}
                </List.Item>
              )}
              {(details?.models ?? []).map((m, i) => (
                <List.Item key={`m${i}`}>
                  {t('aiServer.modelLine', {
                    name: m.name ?? '?',
                    role: t(`aiServer.role_${m.role ?? 'generation'}`, { defaultValue: m.role ?? '' }),
                    state: m.loaded
                      ? t('aiServer.modelLoaded', { gpu: m.onGpuPercent ?? 0 })
                      : m.available
                        ? t('aiServer.modelAvailable')
                        : details?.ollama?.reachable === false
                          ? t('aiServer.modelUnknown')
                          : t('aiServer.modelMissing'),
                  })}
                </List.Item>
              ))}
              {status.index && (
                <List.Item>
                  {status.index.progress
                    ? t('aiServer.indexProgress', { done: status.index.progress.done ?? 0, total: status.index.progress.total ?? '?' })
                    : t('aiServer.index', { issues: status.index.issues ?? 0, state: status.index.state ?? '?' })}
                </List.Item>
              )}
              {details?.database?.error && <List.Item>{t('aiServer.indexError', { error: details.database.error })}</List.Item>}
              {details?.license && (
                <List.Item>
                  {details.license.valid
                    ? t('aiServer.license', { holder: details.license.holder ?? '?', until: details.license.validUntil ?? '?' })
                    : t('aiServer.licenseInvalid', { reason: reasonText(t, details.license.reason ?? 'ai.license.invalid') })}
                </List.Item>
              )}
              {details?.license?.users != null && (
                <List.Item>
                  {t('aiServer.licenseUsers', { inUse: details.license.usersInUse ?? '?', users: details.license.users })}
                </List.Item>
              )}
              <List.Item>
                {t('aiServer.version', {
                  version: status.serverVersion ?? '?',
                  ms: result.responseTimeMs,
                  tls: t(details?.tls ? 'aiServer.tlsOn' : 'aiServer.tlsOff'),
                })}
              </List.Item>
              {details && <List.Item>{t(details.dataLeavesServer ? 'aiServer.dataLeaves' : 'aiServer.dataStays')}</List.Item>}
            </List>
            {!!details?.warnings?.length && (
              <>
                <Text size="sm" fw={500}>
                  {t('aiServer.warnings')}
                </Text>
                <List size="sm" spacing={2}>
                  {details.warnings.map((w) => (
                    <List.Item key={w}>{reasonText(t, w)}</List.Item>
                  ))}
                </List>
              </>
            )}
          </>
        )}
      </Stack>
    </Alert>
  );
}
