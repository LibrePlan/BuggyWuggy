// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { ActionIcon, Anchor, Badge, Button, Group, Menu, Stack, Switch, Table, Text } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import {
  IconCopy,
  IconDots,
  IconEdit,
  IconPlus,
  IconPrinter,
  IconArchive,
  IconArchiveOff,
  IconTrash,
} from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAskRoles } from '../../lib/askRoles';
import { Link } from 'react-router';
import { del, post, seg } from '../../api/client';
import { keys, useTestCases } from '../../api/queries';
import type { TestCaseSummary } from '../../api/types';
import { formatDateTime } from '../../lib/format';
import { HelpHint } from '../HelpHint';
import { ErrorAlert, PageLoader } from '../QueryState';
import { TestScriptExport } from '../reports/ExportModals';
import { TestCaseEditor } from './TestCaseEditor';
import { TestOutcomeBadge } from './TestRunPanel';

type Editing = { id: number | null; copy?: boolean; editable: boolean };

/**
 * The tab Tests of a project: its test cases with steps, runs and the last outcome. Test
 * creators create, edit, copy, archive and delete them; others see them and their steps.
 */
export function ProjectTests({
  projectKey,
  projectId,
  canManage,
  archivedProject,
}: {
  projectKey: string;
  projectId: number;
  canManage: boolean;
  archivedProject: boolean;
}) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const [showArchived, setShowArchived] = useState(false);
  const testCases = useTestCases(projectKey, showArchived);
  const [editing, setEditing] = useState<Editing | null>(null);
  const [printing, setPrinting] = useState<TestCaseSummary | null>(null);
  const manage = canManage && !archivedProject;
  const askRoles = useAskRoles(projectKey, 'MANAGE_TESTS');

  const action = useMutation({
    mutationFn: ({ tc, what }: { tc: TestCaseSummary; what: 'archive' | 'unarchive' | 'delete' }) => {
      const path = `/api/v1/projects/${seg(projectKey)}/test-cases/${tc.id}`;
      return what === 'delete' ? del(path) : post(`${path}/${what}`);
    },
    onSuccess: (_, { tc, what }) => {
      void queryClient.invalidateQueries({ queryKey: keys.testCases(projectKey) });
      notifications.show({ color: 'green', message: t(`tests.done.${what}`, { name: tc.name }) });
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  return (
    <Stack>
      <Group justify="space-between">
        <Switch
          size="sm"
          label={t('tests.showArchived')}
          checked={showArchived}
          onChange={(e) => setShowArchived(e.currentTarget.checked)}
        />
        <Group gap={4}>
          <Button
            leftSection={<IconPlus size={16} />}
            disabled={!manage}
            onClick={() => setEditing({ id: null, editable: true })}
          >
            {t('tests.new')}
          </Button>
          {!manage && <HelpHint anchor="tests" label={t('tests.cannotManage') + askRoles} />}
        </Group>
      </Group>

      {testCases.isPending ? (
        <PageLoader />
      ) : testCases.isError ? (
        <ErrorAlert error={testCases.error} />
      ) : testCases.data.length === 0 ? (
        <Text c="dimmed">{t('tests.none')}</Text>
      ) : (
        <Table verticalSpacing="xs" highlightOnHover>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>{t('tests.name')}</Table.Th>
              <Table.Th w={80}>{t('tests.steps')}</Table.Th>
              <Table.Th w={80}>{t('tests.runs')}</Table.Th>
              <Table.Th w={240}>{t('tests.lastRun')}</Table.Th>
              <Table.Th w={50} />
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {testCases.data.map((tc) => (
              <Table.Tr key={tc.id}>
                <Table.Td>
                  <Group gap="xs">
                    <Anchor
                      component="button"
                      size="sm"
                      onClick={() => setEditing({ id: tc.id, editable: false })}
                    >
                      {tc.name}
                    </Anchor>
                    {tc.archived && (
                      <Badge size="xs" color="gray" variant="light">
                        {t('tests.archived')}
                      </Badge>
                    )}
                    {tc.autoResolve && (
                      <Badge size="xs" color="teal" variant="light" tt="none">
                        {t('tests.autoResolveShort')}
                      </Badge>
                    )}
                  </Group>
                </Table.Td>
                <Table.Td>
                  <Text size="sm">{tc.steps}</Text>
                </Table.Td>
                <Table.Td>
                  {tc.runs > 0 ? (
                    <Anchor component={Link} to={`/issues?project=${projectId}&testCase=${tc.id}`} size="sm">
                      {tc.runs}
                    </Anchor>
                  ) : (
                    <Text size="sm">0</Text>
                  )}
                </Table.Td>
                <Table.Td>
                  {tc.lastOutcome ? (
                    <Group gap="xs" wrap="nowrap">
                      <TestOutcomeBadge outcome={tc.lastOutcome} />
                      <Text size="xs" c="dimmed">
                        {formatDateTime(tc.lastRunAt, i18n.language)}
                      </Text>
                    </Group>
                  ) : (
                    <Text size="sm" c="dimmed">
                      —
                    </Text>
                  )}
                </Table.Td>
                <Table.Td>
                  <Menu position="bottom-end" withinPortal>
                    <Menu.Target>
                      <ActionIcon variant="subtle" color="gray" aria-label={t('tests.actions', { name: tc.name })}>
                        <IconDots size={16} />
                      </ActionIcon>
                    </Menu.Target>
                    <Menu.Dropdown>
                      <Menu.Item leftSection={<IconPrinter size={14} />} onClick={() => setPrinting(tc)}>
                        {t('report.script.menu')}
                      </Menu.Item>
                      <Menu.Item
                        leftSection={<IconEdit size={14} />}
                        disabled={!manage}
                        onClick={() => setEditing({ id: tc.id, editable: true })}
                      >
                        {t('common.edit')}
                      </Menu.Item>
                      <Menu.Item
                        leftSection={<IconCopy size={14} />}
                        disabled={!manage}
                        onClick={() => setEditing({ id: tc.id, copy: true, editable: true })}
                      >
                        {t('tests.copy')}
                      </Menu.Item>
                      <Menu.Item
                        leftSection={tc.archived ? <IconArchiveOff size={14} /> : <IconArchive size={14} />}
                        disabled={!manage}
                        onClick={() => action.mutate({ tc, what: tc.archived ? 'unarchive' : 'archive' })}
                      >
                        {tc.archived ? t('tests.unarchive') : t('tests.archive')}
                      </Menu.Item>
                      <Menu.Item
                        color="red"
                        leftSection={<IconTrash size={14} />}
                        disabled={!manage || tc.runs > 0}
                        onClick={() => {
                          if (window.confirm(t('tests.deleteConfirm', { name: tc.name }))) {
                            action.mutate({ tc, what: 'delete' });
                          }
                        }}
                      >
                        {t('common.delete')}
                        {tc.runs > 0 && (
                          <Text size="xs" c="dimmed">
                            {t('tests.cannotDelete', { count: tc.runs })}
                          </Text>
                        )}
                      </Menu.Item>
                    </Menu.Dropdown>
                  </Menu>
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
      {!manage && testCases.data && testCases.data.length > 0 && (
        <Text size="xs" c="dimmed">
          {t('tests.cannotManage') + askRoles}
        </Text>
      )}

      {editing && (
        <TestCaseEditor
          projectKey={projectKey}
          testCaseId={editing.id}
          copy={editing.copy}
          editable={editing.editable}
          onClose={() => setEditing(null)}
        />
      )}
      {printing && (
        <TestScriptExport projectKey={projectKey} testCase={printing} onClose={() => setPrinting(null)} />
      )}
    </Stack>
  );
}
