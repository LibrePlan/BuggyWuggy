// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Anchor, Group, Modal, Text } from '@mantine/core';
import { useDisclosure } from '@mantine/hooks';
import { IconAlertTriangle, IconHourglass, IconRoute } from '@tabler/icons-react';
import type { TFunction } from 'i18next';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import type { ProcessInfo } from '../../api/types';
import { formatDateTime } from '../../lib/format';
import { ProcessPanel } from './ProcessPanel';

/**
 * Why the workflow buttons of a process step are disabled, or null when they are not: the step
 * waits, was rejected (only the initiator reopens it), or the process finished it.
 */
export function processTransitionBlock(process: ProcessInfo | null | undefined, t: TFunction): string | null {
  if (!process || process.run) return null;
  if (process.stepState === 'WAITING') {
    const steps = process.waitingFor.map((w) => w.key ?? t('process.stepNumber', { number: w.position }));
    return t('process.waitingBlock', { steps: steps.join(', ') });
  }
  if (process.runState === 'STOPPED' || process.runState === 'COMPLETED' || process.stepState === 'DONE'
      || process.stepState === 'SKIPPED') {
    return t('process.finishedBlock');
  }
  if (process.stepState === 'ESCALATED' && process.escalation === 'REJECTED') return t('process.rejectedBlock');
  return null;
}

/**
 * At the top of an issue that is part of a process: on a step "Part of process … — view the
 * flow" with what it waits for, and in red when it escalated; on the process issue a red banner
 * while it is escalated.
 */
export function ProcessBanner({ issueKey, process }: { issueKey: string; process: ProcessInfo }) {
  const { t, i18n } = useTranslation();
  const [flow, flowModal] = useDisclosure(false);
  if (process.run) {
    return process.runState === 'ESCALATED' ? (
      <Alert color="red" icon={<IconAlertTriangle size={16} />}>
        {t('process.runEscalated')}
      </Alert>
    ) : null;
  }
  const escalated = process.stepState === 'ESCALATED';
  return (
    <>
      <Alert
        color={escalated ? 'red' : process.stepState === 'WAITING' ? 'gray' : 'blue'}
        icon={escalated ? <IconAlertTriangle size={16} /> : process.stepState === 'WAITING' ? <IconHourglass size={16} /> : <IconRoute size={16} />}
        data-testid="process-banner"
      >
        <Group gap={6}>
          <Text size="sm">
            {t('process.partOf')}{' '}
            <Anchor component={Link} to={`/browse/${process.runKey}`} inherit fw={500}>
              {process.processName}
            </Anchor>
          </Text>
          <Text size="sm">—</Text>
          <Anchor component="button" size="sm" onClick={flowModal.open}>
            {t('process.viewFlow')}
          </Anchor>
        </Group>
        {process.stepState === 'WAITING' && (
          <Text size="sm" mt={4}>
            {t('process.waitingFor')}{' '}
            {process.waitingFor.map((w, i) => (
              <span key={w.position}>
                {i > 0 && ', '}
                {w.key ? (
                  <Anchor component={Link} to={`/browse/${w.key}`} inherit>
                    {w.key}
                  </Anchor>
                ) : (
                  t('process.noAccess', { number: w.position })
                )}
                {w.summary ? ` ${w.summary}` : ''}
              </span>
            ))}
          </Text>
        )}
        {escalated && (
          <Text size="sm" mt={4} fw={600}>
            {t('process.escalatedStep', { reason: t(`process.escalation.${process.escalation ?? 'REJECTED'}`) })}
          </Text>
        )}
        {process.dueAt && process.stepState !== 'DONE' && process.stepState !== 'SKIPPED' && (
          <Text size="sm" mt={4}>
            {t('process.due', { when: formatDateTime(process.dueAt, i18n.language) })}
          </Text>
        )}
      </Alert>
      <Modal opened={flow} onClose={flowModal.close} title={process.processName} size="xl">
        <ProcessPanel issueKey={issueKey} highlight={issueKey} />
      </Modal>
    </>
  );
}
