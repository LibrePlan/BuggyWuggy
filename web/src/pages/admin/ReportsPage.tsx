// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Button, FileButton, Group, Image, Paper, Select, Stack, Text, TextInput, Title } from '@mantine/core';
import { IconDownload, IconRestore, IconTrash, IconUpload } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { del, download, post, put, upload } from '../../api/client';
import { keys, useReportBranding } from '../../api/queries';
import type { ReportBranding } from '../../api/types';
import { HelpHint } from '../../components/HelpHint';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { notifyError, notifySaved } from '../../lib/notify';

type Paper = ReportBranding['paper'];

/** Admin → Reports: the organisation and logo in the header of every report, and the paper. */
export function ReportsPage() {
  const branding = useReportBranding();
  if (branding.isPending) return <PageLoader />;
  if (branding.isError) return <ErrorAlert error={branding.error} />;
  return <ReportsForm key={branding.data.updatedAt ?? ''} branding={branding.data} />;
}

function ReportsForm({ branding }: { branding: ReportBranding }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [organisation, setOrganisation] = useState(branding.organisation ?? '');
  const [paper, setPaper] = useState<Paper>(branding.paper);
  // The logo is fetched again after every change (the URL is the same).
  const [logoVersion, setLogoVersion] = useState(0);
  const saved = (b: ReportBranding) => {
    queryClient.setQueryData(keys.reportBranding, b);
    setLogoVersion((v) => v + 1);
    notifySaved();
  };
  const save = useMutation({
    mutationFn: () =>
      put<ReportBranding>('/api/v1/admin/reports', { organisation: organisation.trim() || null, paper }),
    onSuccess: saved,
    onError: notifyError,
  });
  const setLogo = useMutation({
    mutationFn: (file: File) => upload<ReportBranding>('/api/v1/admin/reports/logo', [file]),
    onSuccess: saved,
    onError: notifyError,
  });
  const removeLogo = useMutation({
    mutationFn: () => del<ReportBranding>('/api/v1/admin/reports/logo'),
    onSuccess: saved,
    onError: notifyError,
  });
  const defaultLogo = useMutation({
    mutationFn: () => post<ReportBranding>('/api/v1/admin/reports/logo/default'),
    onSuccess: saved,
    onError: notifyError,
  });
  const sample = useMutation({
    mutationFn: (format: 'PDF' | 'ODT') => download('/api/v1/admin/reports/sample', { query: { format } }),
    onError: notifyError,
  });

  return (
    <Stack>
      <Group gap={4}>
        <Text size="sm" c="dimmed">
          {t('report.admin.intro')}
        </Text>
        <HelpHint anchor="reports" guide="admin-guide" label={t('report.help')} />
      </Group>
      <Paper withBorder p="md">
        <Stack gap="sm" maw={560}>
          <TextInput
            label={t('report.admin.organisation')}
            description={t('report.admin.organisationHelp')}
            maxLength={200}
            value={organisation}
            onChange={(e) => setOrganisation(e.currentTarget.value)}
          />
          <Select
            label={t('report.admin.paper')}
            description={t('report.admin.paperHelp')}
            allowDeselect={false}
            data={(['AUTO', 'A4', 'LETTER'] as const).map((p) => ({ value: p, label: t(`report.admin.paper${p}`) }))}
            value={paper}
            onChange={(v) => v && setPaper(v as Paper)}
          />
          <Group>
            <Button loading={save.isPending} onClick={() => save.mutate()}>
              {t('common.save')}
            </Button>
          </Group>
        </Stack>
      </Paper>
      <Paper withBorder p="md">
        <Stack gap="sm">
          <Title order={4}>{t('report.admin.logo')}</Title>
          <Text size="sm" c="dimmed">
            {t('report.admin.logoHelp')}
          </Text>
          {branding.logo ? (
            <Group gap="sm" align="center">
              <Image
                src={`/api/v1/admin/reports/logo?v=${logoVersion}`}
                alt={t('report.admin.logo')}
                h={60}
                w="auto"
                fit="contain"
              />
              {branding.logoDefault && (
                <Text size="sm" c="dimmed">
                  {t('report.admin.defaultLogo')}
                </Text>
              )}
            </Group>
          ) : (
            <Text size="sm">{t('report.admin.noLogo')}</Text>
          )}
          <Group gap="xs">
            <FileButton accept="image/png,image/jpeg" onChange={(f) => f && setLogo.mutate(f)}>
              {(props) => (
                <Button {...props} variant="default" leftSection={<IconUpload size={16} />} loading={setLogo.isPending}>
                  {branding.logo ? t('report.admin.replaceLogo') : t('report.admin.uploadLogo')}
                </Button>
              )}
            </FileButton>
            <Group gap={4}>
              <Button
                variant="default"
                color="red"
                leftSection={<IconTrash size={16} />}
                disabled={!branding.logo}
                loading={removeLogo.isPending}
                onClick={() => removeLogo.mutate()}
              >
                {t('report.admin.removeLogo')}
              </Button>
              {!branding.logo && <HelpHint label={t('report.admin.noLogo')} />}
            </Group>
            <Group gap={4}>
              <Button
                variant="default"
                leftSection={<IconRestore size={16} />}
                disabled={branding.logoDefault}
                loading={defaultLogo.isPending}
                onClick={() => defaultLogo.mutate()}
              >
                {t('report.admin.restoreLogo')}
              </Button>
              {branding.logoDefault && <HelpHint label={t('report.admin.isDefault')} />}
            </Group>
          </Group>
        </Stack>
      </Paper>
      <Paper withBorder p="md">
        <Stack gap="sm">
          <Title order={4}>{t('report.admin.sample')}</Title>
          <Text size="sm" c="dimmed">
            {t('report.admin.sampleHelp')}
          </Text>
          <Group gap="xs">
            {(['PDF', 'ODT'] as const).map((f) => (
              <Button
                key={f}
                variant="default"
                leftSection={<IconDownload size={16} />}
                loading={sample.isPending && sample.variables === f}
                onClick={() => sample.mutate(f)}
              >
                {t(f === 'PDF' ? 'report.pdf' : 'report.odt')}
              </Button>
            ))}
          </Group>
        </Stack>
      </Paper>
    </Stack>
  );
}
