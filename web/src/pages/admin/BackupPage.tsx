// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  Alert,
  Badge,
  Button,
  Checkbox,
  FileButton,
  Group,
  List,
  Paper,
  PasswordInput,
  Progress,
  SimpleGrid,
  Stack,
  Table,
  Text,
  TextInput,
  Title,
} from '@mantine/core';
import { IconAlertTriangle, IconDatabaseExport, IconDatabaseImport, IconInfoCircle } from '@tabler/icons-react';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { CSRF_HEADER, csrfToken, del, post } from '../../api/client';
import { useBackupStatus } from '../../api/queries';
import i18n from '../../i18n';
import type { BackupStatus, RestoreCheck } from '../../api/types';
import { HelpHint } from '../../components/HelpHint';
import { watchMaintenance } from '../../components/MaintenanceOverlay';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { ApiError, toApiError } from '../../lib/apiError';
import { formatBytes, formatDateTime } from '../../lib/format';
import { notifyError } from '../../lib/notify';

const CONFIRMATION = 'RESTORE';

/** Administration → Backup: a backup zip of everything, and restoring one (docs/plan-backup-restore.md). */
export function BackupPage() {
  const { t, i18n } = useTranslation();
  const status = useBackupStatus();
  if (status.isPending) return <PageLoader />;
  if (status.isError) return <ErrorAlert error={status.error} />;
  const last = status.data.lastRestore ? (JSON.parse(status.data.lastRestore) as Record<string, string>) : null;

  return (
    <Stack>
      <Alert icon={<IconInfoCircle />} color="blue" variant="light">
        {t('admin.backup.intro')}
      </Alert>
      <SimpleGrid cols={{ base: 1, md: 2 }}>
        <Paper withBorder p="md">
          <Stack>
            <Title order={4}>{t('admin.backup.backupTitle')}</Title>
            <Text size="sm">{t('admin.backup.backupText')}</Text>
            <Text size="sm" c="dimmed">
              {t('admin.backup.backupSecrets')}
            </Text>
            <Group>
              <Button component="a" href="/api/v1/admin/backup" download leftSection={<IconDatabaseExport size={16} />}>
                {t('admin.backup.backup')}
              </Button>
            </Group>
            <KeySources keys={status.data.keys} />
          </Stack>
        </Paper>
        <Paper withBorder p="md">
          <Restore passwordRequired={status.data.passwordRequired} codeRequired={status.data.codeRequired}
            recentLoginMinutes={status.data.recentLoginMinutes} />
        </Paper>
      </SimpleGrid>
      {last && (
        <Text size="sm" c="dimmed">
          {t('admin.backup.lastRestore', {
            date: formatDateTime(last.restoredAt, i18n.language),
            name: last.restoredBy,
            backupDate: formatDateTime(last.backupCreatedAt, i18n.language),
            version: last.backupVersion,
          })}
          {last.attachmentsRepaired !== undefined &&
            ' ' + t('admin.backup.lastRestoreVerified', { count: Number(last.attachmentsRepaired) })}
        </Text>
      )}
    </Stack>
  );
}

/** Where each key for secrets comes from (docs/plan-env-config.md); never the key itself. */
function KeySources({ keys }: { keys: BackupStatus['keys'] }) {
  const { t } = useTranslation();
  return (
    <Stack gap={4}>
      <Text size="sm" fw={500}>
        {t('admin.backup.keysTitle')}
      </Text>
      <Table fz="sm" verticalSpacing={4} aria-label={t('admin.backup.keysTitle')}>
        <Table.Tbody>
          {keys.map((k) => (
            <Table.Tr key={k.name}>
              <Table.Td>{t(`admin.backup.keyName.${k.name}`)}</Table.Td>
              <Table.Td>
                <Badge variant="light" color={k.source === 'DIRECTORY' ? 'gray' : 'blue'}>
                  {t(`admin.backup.keySource.${k.source}`)}
                </Badge>
              </Table.Td>
              <Table.Td>
                <Text size="xs" c="dimmed" ff="monospace" style={{ wordBreak: 'break-all' }}>
                  {k.where}
                </Text>
              </Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      <Text size="xs" c="dimmed">
        {t('admin.backup.keysHelp')}
      </Text>
    </Stack>
  );
}

function Restore({
  passwordRequired,
  codeRequired,
  recentLoginMinutes,
}: {
  passwordRequired: boolean;
  codeRequired: boolean;
  recentLoginMinutes: number;
}) {
  const { t, i18n } = useTranslation();
  const [uploading, setUploading] = useState<number | null>(null);
  const [check, setCheck] = useState<RestoreCheck | null>(null);
  const [confirmation, setConfirmation] = useState('');
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [verifyAttachments, setVerifyAttachments] = useState(false);
  const [starting, setStarting] = useState(false);

  const upload = async (file: File | null) => {
    if (!file) return;
    setCheck(null);
    setUploading(0);
    try {
      setCheck(await uploadWithProgress(file, setUploading));
    } catch (e) {
      notifyError(e);
    } finally {
      setUploading(null);
    }
  };
  const cancel = async () => {
    if (check) await del(`/api/v1/admin/restore/${check.id}`).catch(() => undefined);
    setCheck(null);
    setConfirmation('');
    setPassword('');
    setCode('');
  };
  const start = async () => {
    if (!check) return;
    setStarting(true);
    try {
      await post(`/api/v1/admin/restore/${check.id}/start`, { confirmation, password, code, verifyAttachments });
      watchMaintenance();
    } catch (e) {
      notifyError(e);
    } finally {
      setStarting(false);
    }
  };

  const s = check?.summary;
  return (
    <Stack>
      <Title order={4}>{t('admin.backup.restoreTitle')}</Title>
      <Text size="sm">{t('admin.backup.restoreText')}</Text>
      {!check && (
        <Group>
          <FileButton onChange={(f) => void upload(f)} accept=".zip,application/zip">
            {(props) => (
              <Button {...props} variant="default" color="red" loading={uploading !== null}
                leftSection={<IconDatabaseImport size={16} />}>
                {t('admin.backup.restore')}
              </Button>
            )}
          </FileButton>
        </Group>
      )}
      {uploading !== null && (
        <Stack gap={4}>
          <Text size="xs" c="dimmed">
            {uploading < 100 ? t('admin.backup.uploading', { percent: uploading }) : t('admin.backup.checking')}
          </Text>
          <Progress value={uploading} animated={uploading >= 100} striped={uploading >= 100} />
        </Stack>
      )}

      {check && !check.restorable && (
        <Alert color="red" icon={<IconAlertTriangle />} title={t('admin.backup.notRestorable')}>
          <List size="sm">
            {check.problems.map((p) => (
              <List.Item key={p.code + p.message}>{p.message}</List.Item>
            ))}
          </List>
        </Alert>
      )}

      {check && s && (
        <Table fz="sm" verticalSpacing={4} aria-label={t('admin.backup.contents')}>
          <Table.Tbody>
            <Row label={t('admin.backup.made')}>
              {t('admin.backup.madeText', {
                date: formatDateTime(s.createdAt, i18n.language),
                name: s.createdBy,
                version: s.applicationVersion,
              })}
              {s.olderVersion && (
                <Badge ml="xs" size="sm" variant="light">
                  {t('admin.backup.older')}
                </Badge>
              )}
            </Row>
            <Row label={t('admin.backup.holds')}>
              {t('admin.backup.holdsText', { projects: s.projects, issues: s.issues, users: s.users })}
            </Row>
            <Row label={t('admin.backup.attachments')}>
              {t('admin.backup.attachmentsText', { count: s.attachments, size: formatBytes(s.attachmentBytes, i18n.language) })}
              {s.missingAttachments > 0 && ` ${t('admin.backup.missing', { count: s.missingAttachments })}`}
            </Row>
            <Row label={t('admin.backup.twoFactor')}>
              <Text span size="sm" c={s.twoFactor === 'KEPT' ? undefined : 'orange'}>
                {s.twoFactor === 'KEPT'
                  ? t('admin.backup.twoFactorKept')
                  : t('admin.backup.twoFactorReset', { count: s.twoFactorUsers })}
              </Text>
            </Row>
            <Row label={t('admin.backup.webhooks')}>
              <Text span size="sm" c={s.webhooks === 'KEPT' ? undefined : 'orange'}>
                {s.webhooks === 'KEPT'
                  ? t('admin.backup.webhooksKept')
                  : t('admin.backup.webhooksReset', { count: s.webhookCount })}
              </Text>
            </Row>
          </Table.Tbody>
        </Table>
      )}

      {check?.restorable && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void start();
          }}
        >
          <Stack gap="sm">
            <Alert color="red" icon={<IconAlertTriangle />}>
              {t('admin.backup.warning')}
            </Alert>
            <Checkbox
              label={t('admin.backup.verifyAttachments')}
              description={t('admin.backup.verifyAttachmentsHelp')}
              checked={verifyAttachments}
              onChange={(e) => setVerifyAttachments(e.currentTarget.checked)}
            />
            <TextInput
              label={t('admin.backup.confirmLabel', { word: CONFIRMATION })}
              value={confirmation}
              onChange={(e) => setConfirmation(e.currentTarget.value)}
              autoComplete="off"
            />
            {passwordRequired ? (
              <PasswordInput
                label={t('admin.backup.password')}
                value={password}
                onChange={(e) => setPassword(e.currentTarget.value)}
                autoComplete="current-password"
              />
            ) : (
              <Text size="xs" c="dimmed">
                {t('admin.backup.recentLogin', { minutes: recentLoginMinutes })}
              </Text>
            )}
            {codeRequired && (
              <TextInput
                label={t('admin.backup.code')}
                value={code}
                onChange={(e) => setCode(e.currentTarget.value)}
                autoComplete="one-time-code"
              />
            )}
            <Group justify="flex-end">
              <Button variant="default" onClick={() => void cancel()}>
                {t('common.cancel')}
              </Button>
              <Button type="submit" color="red" loading={starting} disabled={confirmation !== CONFIRMATION}>
                {t('admin.backup.restoreNow')}
              </Button>
              {confirmation !== CONFIRMATION && (
                <HelpHint label={t('admin.backup.restoreNowDisabled', { word: CONFIRMATION })} />
              )}
            </Group>
          </Stack>
        </form>
      )}
      {check && !check.restorable && (
        <Group>
          <Button variant="default" onClick={() => void cancel()}>
            {t('admin.backup.another')}
          </Button>
        </Group>
      )}
    </Stack>
  );
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <Table.Tr>
      <Table.Td w={130} c="dimmed" valign="top">
        {label}
      </Table.Td>
      <Table.Td>{children}</Table.Td>
    </Table.Tr>
  );
}

/** Uploads the zip as the request body, with progress (fetch cannot report upload progress). */
async function uploadWithProgress(file: File, onProgress: (percent: number) => void): Promise<RestoreCheck> {
  const token = await csrfToken();
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', '/api/v1/admin/restore');
    xhr.setRequestHeader('Content-Type', 'application/zip');
    xhr.setRequestHeader('Accept', 'application/json');
    xhr.setRequestHeader(CSRF_HEADER, token);
    xhr.upload.onprogress = (e) => e.lengthComputable && onProgress(Math.round((100 * e.loaded) / e.total));
    xhr.onload = () => {
      let body: unknown;
      try {
        body = JSON.parse(xhr.responseText);
      } catch {
        body = undefined;
      }
      if (xhr.status >= 200 && xhr.status < 300) resolve(body as RestoreCheck);
      else reject(toApiError(xhr.status, body));
    };
    xhr.onerror = () => reject(new ApiError(0, i18n.t('error.network'), 'network'));
    xhr.send(file);
  });
}
