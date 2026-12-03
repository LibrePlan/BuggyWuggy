// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Button, Card, Group, Modal, Stack, Text } from '@mantine/core';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { del, post } from '../../api/client';
import { useExampleProjects } from '../../api/queries';
import { HelpHint } from '../../components/HelpHint';
import { ErrorAlert } from '../../components/QueryState';

/**
 * Adds the example projects of a new installation, or removes them again
 * (docs/plan-example-data.md). Add is disabled, with the reason, when their keys are taken.
 */
export function ExampleProjectsCard() {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const status = useExampleProjects();
  const [confirmRemove, setConfirmRemove] = useState(false);
  // Projects, issues and users change: refresh everything.
  const done = () => queryClient.invalidateQueries();
  const add = useMutation({ mutationFn: () => post('/api/v1/admin/examples'), onSuccess: done });
  const remove = useMutation({
    mutationFn: () => del('/api/v1/admin/examples'),
    onSuccess: () => {
      setConfirmRemove(false);
      return done();
    },
  });

  const data = status.data;
  const taken = data?.keysTaken ?? [];
  return (
    <Card withBorder padding="md">
      <Stack gap="xs">
        <Text fw={600}>{t('admin.examples.title')}</Text>
        <Text size="sm" c="dimmed">
          {data?.present
            ? t('admin.examples.present', { projects: data.projects.join(', ') })
            : t('admin.examples.description')}
        </Text>
        {status.isError && <ErrorAlert error={status.error} />}
        {add.isError && <ErrorAlert error={add.error} />}
        <Group gap="xs">
          {data?.present ? (
            <Button color="red" variant="light" onClick={() => setConfirmRemove(true)}>
              {t('admin.examples.remove')}
            </Button>
          ) : (
            <>
              <Button loading={add.isPending} disabled={!data || taken.length > 0} onClick={() => add.mutate()}>
                {t('admin.examples.add')}
              </Button>
              {taken.length > 0 && <HelpHint label={t('admin.examples.keysTaken', { keys: taken.join(', ') })} />}
            </>
          )}
        </Group>
      </Stack>
      <Modal opened={confirmRemove} onClose={() => setConfirmRemove(false)} title={t('admin.examples.remove')}>
        <Stack>
          <Text size="sm">{t('admin.examples.removeConfirm', { projects: data?.projects.join(', ') })}</Text>
          {remove.isError && <ErrorAlert error={remove.error} />}
          <Group justify="flex-end">
            <Button variant="default" onClick={() => setConfirmRemove(false)}>
              {t('common.cancel')}
            </Button>
            <Button color="red" loading={remove.isPending} onClick={() => remove.mutate()}>
              {t('admin.examples.remove')}
            </Button>
          </Group>
        </Stack>
      </Modal>
    </Card>
  );
}
