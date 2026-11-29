// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Button, Code, CopyButton, Group, List, NumberInput, Paper, PasswordInput, Stack, Switch, Text, Textarea, TextInput, Title } from '@mantine/core';
import { IconAlertTriangle, IconCheck, IconCircleCheck, IconCircleX, IconCopy, IconLock, IconLockOpen } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import type { TFunction } from 'i18next';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { post, put } from '../../api/client';
import { keys, useAiServerSettings } from '../../api/queries';
import type { AiServerSettingsResponse, AiServerTestResult } from '../../api/types';
import { HelpHint } from '../../components/HelpHint';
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
  const [certificate, setCertificate] = useState(settings.certificate ?? '');
  const [result, setResult] = useState<AiServerTestResult | null>(null);
  // Only https:// (encrypted); an http:// address cannot be saved or tested.
  const plainHttp = /^\s*http:\/\//i.test(url);

  const save = useMutation({
    mutationFn: () =>
      put<AiServerSettingsResponse>('/api/v1/admin/ai', {
        url,
        apiKey: apiKey || null,
        timeoutSeconds: Number(timeout),
        enabled,
        certificate: certificate.trim() || null,
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(keys.aiServerSettings, saved);
      notifySaved();
    },
    onError: notifyError,
  });
  const test = useMutation({
    mutationFn: (pem?: string) =>
      post<AiServerTestResult>('/api/v1/admin/ai/test', {
        url,
        apiKey: apiKey || null,
        timeoutSeconds: Number(timeout),
        certificate: (pem ?? certificate).trim() || null,
      }),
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
            placeholder="https://ai-server.example.lan:8090"
            value={url}
            onChange={(e) => setUrl(e.currentTarget.value)}
            error={plainHttp ? t('aiServer.urlHttps') : undefined}
          />
          <PasswordInput
            label={t('aiServer.apiKey')}
            description={settings.apiKeySet ? t('aiServer.apiKeyStored') : t('aiServer.apiKeyHelp')}
            placeholder={settings.apiKeySet ? '••••••••••••' : undefined}
            autoComplete="new-password"
            value={apiKey}
            onChange={(e) => setApiKey(e.currentTarget.value)}
          />
          <Textarea
            label={t('aiServer.certificate')}
            description={t('aiServer.certificateHelp')}
            placeholder={'-----BEGIN CERTIFICATE-----\n…\n-----END CERTIFICATE-----'}
            autosize
            minRows={2}
            maxRows={8}
            styles={{ input: { fontFamily: 'var(--mantine-font-family-monospace)', fontSize: 12 } }}
            value={certificate}
            onChange={(e) => setCertificate(e.currentTarget.value)}
          />
          <NumberInput label={t('aiServer.timeout')} min={1} max={120} allowDecimal={false} w={200} value={timeout} onChange={setTimeoutSeconds} />
          <Switch
            label={t('aiServer.enabled')}
            description={t('aiServer.enabledHelp')}
            checked={enabled}
            onChange={(e) => setEnabled(e.currentTarget.checked)}
          />
          <Group>
            <Button loading={save.isPending} disabled={timeout === '' || plainHttp} onClick={() => save.mutate()}>
              {t('common.save')}
            </Button>
            <Button
              variant="light"
              loading={test.isPending}
              disabled={!url.trim() || timeout === '' || (!apiKey && !settings.apiKeySet) || plainHttp}
              onClick={() => test.mutate(undefined)}
            >
              {t('aiServer.test')}
            </Button>
            {plainHttp && <HelpHint label={t('aiServer.httpsOnly')} />}
          </Group>
          <Text size="xs" c="dimmed">
            {t('aiServer.testHelp')}
          </Text>
        </Stack>
      </Paper>
      {result && (
        <TestResultView
          result={result}
          onTrust={(pem) => {
            setCertificate(pem);
            test.mutate(pem);
          }}
        />
      )}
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
    license?: {
      valid?: boolean;
      holder?: string;
      validUntil?: string;
      reason?: string;
      users?: number;
      usersInUse?: number;
      challenge?: string;
    };
    database?: { configured?: boolean; connected?: boolean; error?: string };
    dataLeavesServer?: boolean;
    warnings?: string[];
  };
};

/** The challenge of the AI server's installation, which its license must be made for. */
function LicenseChallenge({ value }: { value: string }) {
  const { t } = useTranslation();
  return (
    <Group gap="xs" mt={2}>
      <Text size="sm">{t('aiServer.licenseChallenge')}</Text>
      <Code>{value}</Code>
      <CopyButton value={value}>
        {({ copied, copy }) => (
          <Button size="compact-xs" variant="subtle" onClick={copy} leftSection={copied ? <IconCheck size={14} /> : <IconCopy size={14} />}>
            {copied ? t('aiServer.copied') : t('aiServer.copy')}
          </Button>
        )}
      </CopyButton>
    </Group>
  );
}

/** A message key of BuggyWuggy or of the AI server, translated; unknown keys are shown as they are. */
export function reasonText(t: TFunction, code: string, detail?: string | null) {
  return t(`aiServer.reason.${code.replaceAll('.', '_')}`, { defaultValue: code, detail: detail ?? '' });
}

const gb = (mb?: number) => (mb === undefined ? '?' : (mb / 1024).toFixed(1).replace(/\.0$/, ''));

const DAY = 24 * 60 * 60 * 1000;

/** How BuggyWuggy itself found the connection: encrypted, with which certificate, trusted how. */
function TlsView({ result, onTrust }: { result: AiServerTestResult; onTrust: (pem: string) => void }) {
  const { t } = useTranslation();
  const tls = result.tls;
  const cert = tls?.certificate;
  if (!tls || !cert) return null;
  const until = cert.notAfter.slice(0, 10);
  const daysLeft = Math.floor((Date.parse(cert.notAfter) - Date.now()) / DAY);
  const names = cert.names.length ? cert.names.join(', ') : cert.subject;
  const certLine = t(cert.selfSigned ? 'aiServer.tlsCertSelfSigned' : 'aiServer.tlsCert', { names, until });
  if (tls.trustedBy) {
    return (
      <Stack gap={2}>
        <Group gap={6} wrap="nowrap">
          <IconLock size={16} color="var(--mantine-color-green-7)" />
          <Text size="sm" fw={500}>
            {t('aiServer.tlsEncrypted', { protocol: (tls.protocol ?? 'TLS').replace('TLSv', 'TLS ') })} ·{' '}
            {t(`aiServer.tlsTrusted_${tls.trustedBy}`)}
          </Text>
        </Group>
        <Text size="xs" c="dimmed" pl={22}>
          {certLine} · SHA-256 {cert.sha256.slice(0, 23)}…
        </Text>
        {daysLeft < 30 && (
          <Text size="sm" c="orange" pl={22}>
            {t('aiServer.tlsExpiresSoon', { days: Math.max(daysLeft, 0) })}
          </Text>
        )}
      </Stack>
    );
  }
  // Not trusted: show the certificate, so the administrator can check it and trust it.
  return (
    <Paper withBorder p="sm" bg="var(--mantine-color-body)">
      <Stack gap={6}>
        <Group gap={6} wrap="nowrap">
          <IconLockOpen size={16} color="var(--mantine-color-red-7)" />
          <Text size="sm" fw={500}>
            {t('aiServer.tlsUntrustedTitle')}
          </Text>
        </Group>
        <Text size="sm">{certLine}</Text>
        <Text size="xs" ff="monospace" style={{ wordBreak: 'break-all' }}>
          SHA-256 {cert.sha256}
        </Text>
        <Text size="xs" c="dimmed">
          {t('aiServer.tlsCompare')}
        </Text>
        <Group>
          <Button size="xs" leftSection={<IconLock size={14} />} onClick={() => onTrust(cert.pem)}>
            {t('aiServer.tlsTrust')}
          </Button>
        </Group>
      </Stack>
    </Paper>
  );
}

function TestResultView({ result, onTrust }: { result: AiServerTestResult; onTrust: (pem: string) => void }) {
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
        <TlsView result={result} onTrust={onTrust} />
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
                  {details.license.challenge && <LicenseChallenge value={details.license.challenge} />}
                </List.Item>
              )}
              {details?.license?.users != null && (
                <List.Item>
                  {t('aiServer.licenseUsers', { inUse: details.license.usersInUse ?? '?', users: details.license.users })}
                </List.Item>
              )}
              <List.Item>
                {t('aiServer.version', { version: status.serverVersion ?? '?', ms: result.responseTimeMs })}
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
