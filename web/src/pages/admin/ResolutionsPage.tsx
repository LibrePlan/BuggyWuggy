// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Paper, Stack, Switch, Table, Text } from '@mantine/core';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { put } from '../../api/client';
import { useResolutions } from '../../api/queries';
import type { ResolutionResponse } from '../../api/types';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { notifyError, notifySaved } from '../../lib/notify';

/**
 * Admin → Resolutions: whether a resolution counts as done for a process step, or as a
 * rejection that escalates the step (docs/plan-processes.md).
 */
export function ResolutionsPage() {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const resolutions = useResolutions();
  const save = useMutation({
    mutationFn: ({ id, successful }: { id: number; successful: boolean }) =>
      put<ResolutionResponse[]>(`/api/v1/admin/resolutions/${id}`, { successful }),
    onSuccess: (all) => {
      queryClient.setQueryData(['lookup', 'resolutions'], all);
      notifySaved();
    },
    onError: notifyError,
  });
  if (resolutions.isPending) return <PageLoader />;
  if (resolutions.isError) return <ErrorAlert error={resolutions.error} />;
  return (
    <Stack>
      <Text size="sm" c="dimmed">
        {t('admin.resolutionsIntro')}
      </Text>
      <Paper withBorder>
        <Table verticalSpacing="xs">
          <Table.Thead>
            <Table.Tr>
              <Table.Th>{t('admin.resolution')}</Table.Th>
              <Table.Th w={200}>{t('admin.resolutionSuccessful')}</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {resolutions.data.map((r) => (
              <Table.Tr key={r.id}>
                <Table.Td>
                  <Text size="sm" fw={500}>
                    {r.name}
                  </Text>
                  {r.description && (
                    <Text size="xs" c="dimmed">
                      {r.description}
                    </Text>
                  )}
                </Table.Td>
                <Table.Td>
                  <Switch
                    aria-label={t('admin.resolutionSuccessfulFor', { name: r.name })}
                    checked={r.successful}
                    disabled={save.isPending}
                    onChange={(e) => save.mutate({ id: r.id, successful: e.currentTarget.checked })}
                    label={r.successful ? t('admin.resolutionDone') : t('admin.resolutionRejected')}
                  />
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      </Paper>
    </Stack>
  );
}
