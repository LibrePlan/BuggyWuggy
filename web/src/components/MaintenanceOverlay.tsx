// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Button, Center, Overlay, Paper, Progress, Stack, Text, Title } from '@mantine/core';
import { IconAlertTriangle, IconCheck, IconDatabaseImport } from '@tabler/icons-react';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { MAINTENANCE_EVENT } from '../api/client';
import type { MaintenanceState } from '../api/types';

/** Shows the restore overlay: from the backup page after starting a restore. */
export function watchMaintenance() {
  window.dispatchEvent(new Event(MAINTENANCE_EVENT));
}

/**
 * While a backup is restored the API answers 503 (docs/plan-backup-restore.md). The first such
 * answer, or {@link watchMaintenance}, covers the page with the progress, until the restore is
 * done; then everyone logs in again, as the sessions were emptied.
 */
export function MaintenanceOverlay() {
  const { t } = useTranslation();
  const [watching, setWatching] = useState(false);
  const [state, setState] = useState<MaintenanceState | null>(null);

  useEffect(() => {
    const start = () => setWatching(true);
    window.addEventListener(MAINTENANCE_EVENT, start);
    return () => window.removeEventListener(MAINTENANCE_EVENT, start);
  }, []);

  useEffect(() => {
    if (!watching) return;
    let stopped = false;
    const poll = async () => {
      try {
        const response = await fetch('/api/v1/maintenance', { credentials: 'same-origin' });
        if (response.ok) {
          const next = (await response.json()) as MaintenanceState;
          if (stopped) return;
          setState(next);
          if (!next.restoring) return;
        }
      } catch {
        // The server may be restarting: try again.
      }
      if (!stopped) window.setTimeout(poll, 1000);
    };
    void poll();
    return () => {
      stopped = true;
    };
  }, [watching]);

  if (!watching) return null;
  const restoring = state === null || state.restoring;
  const phase = state?.phase;
  const percent = state && state.total > 0 ? Math.round((100 * state.current) / state.total) : undefined;

  return (
    <Overlay fixed blur={2} zIndex={1000} backgroundOpacity={0.4}>
      <Center h="100vh">
        <Paper withBorder shadow="lg" p="xl" maw={520} w="90%" role="alertdialog" aria-label={t('maintenance.title')}>
          <Stack>
            <Title order={3}>
              <IconDatabaseImport size={22} style={{ verticalAlign: 'text-bottom' }} /> {t('maintenance.title')}
            </Title>
            {restoring && (
              <>
                <Text size="sm">{t('maintenance.wait')}</Text>
                <Text size="sm" fw={500}>
                  {phase ? t(`maintenance.phase.${phase}`, { item: state?.item ?? '', current: state?.current, total: state?.total }) : '…'}
                </Text>
                <Progress value={percent ?? 100} animated striped={percent === undefined} />
              </>
            )}
            {!restoring && phase === 'DONE' && (
              <Alert color="green" icon={<IconCheck />} title={t('maintenance.done')}>
                {t('maintenance.doneText')}
              </Alert>
            )}
            {!restoring && phase === 'FAILED' && (
              <Alert color="red" icon={<IconAlertTriangle />} title={t('maintenance.failed')}>
                {t('maintenance.failedText')}
                <Text size="xs" mt="xs" ff="monospace">
                  {state?.error}
                </Text>
              </Alert>
            )}
            {!restoring && (
              <Button onClick={() => window.location.assign(phase === 'DONE' ? '/login' : window.location.pathname)}>
                {phase === 'DONE' ? t('maintenance.login') : t('maintenance.continue')}
              </Button>
            )}
          </Stack>
        </Paper>
      </Center>
    </Overlay>
  );
}
