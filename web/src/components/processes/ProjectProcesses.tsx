// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { ActionIcon, Anchor, Badge, Button, Group, Menu, Stack, Switch, Table, Text } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import {
  IconArchive,
  IconArchiveOff,
  IconBooks,
  IconCopy,
  IconDots,
  IconDownload,
  IconEdit,
  IconFileImport,
  IconPlus,
  IconTemplate,
  IconTrash,
} from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAskRoles } from '../../lib/askRoles';
import { del, post, seg } from '../../api/client';
import { keys, useMyself, useProcessDefinitions } from '../../api/queries';
import type { ProcessDefinitionSummary } from '../../api/types';
import { HelpHint } from '../HelpHint';
import { ErrorAlert, PageLoader } from '../QueryState';
import { ProcessDefinitionEditor } from './ProcessDefinitionEditor';
import { ProcessImportDialog } from './ProcessImportDialog';
import { ProcessTemplatePicker } from './ProcessTemplatePicker';

type Editing = { id: number | null; copy?: boolean; editable: boolean };

/**
 * The tab Processes of a project: its process definitions with their steps and runs. Process
 * creators create, edit, copy, archive and delete them; others see them and their flow.
 */
export function ProjectProcesses({
  projectKey,
  canManage,
  archivedProject,
}: {
  projectKey: string;
  canManage: boolean;
  archivedProject: boolean;
}) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const me = useMyself().data;
  const admin = !!me && (me.systemAdmin || me.globalPermissions.includes('ADMINISTER'));
  const [importing, setImporting] = useState<{ id: number; name: string } | 'new' | null>(null);
  const [picking, setPicking] = useState(false);
  const [showArchived, setShowArchived] = useState(false);
  const definitions = useProcessDefinitions(projectKey, showArchived);
  const [editing, setEditing] = useState<Editing | null>(null);
  const manage = canManage && !archivedProject;
  const askRoles = useAskRoles(projectKey, 'MANAGE_PROCESSES');

  const action = useMutation({
    mutationFn: ({ d, what }: { d: ProcessDefinitionSummary; what: 'archive' | 'unarchive' | 'delete' }) => {
      const path = `/api/v1/projects/${seg(projectKey)}/process-definitions/${d.id}`;
      return what === 'delete' ? del(path) : post(`${path}/${what}`);
    },
    onSuccess: (_, { d, what }) => {
      void queryClient.invalidateQueries({ queryKey: keys.processDefinitions(projectKey) });
      notifications.show({ color: 'green', message: t(`process.done.${what}`, { name: d.name }) });
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  const saveAsTemplate = useMutation({
    mutationFn: (d: ProcessDefinitionSummary) =>
      post('/api/v1/admin/process-templates/from-definition', {
        projectKey,
        definitionId: d.id,
        language: i18n.language.split('-')[0],
      }),
    onSuccess: (_, d) => {
      void queryClient.invalidateQueries({ queryKey: keys.processTemplates });
      notifications.show({ color: 'green', message: t('processTemplates.saved', { name: d.name }) });
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  return (
    <Stack>
      <Group justify="space-between">
        <Switch
          size="sm"
          label={t('process.showArchived')}
          checked={showArchived}
          onChange={(e) => setShowArchived(e.currentTarget.checked)}
        />
        <Group gap={4}>
          <Button
            leftSection={<IconPlus size={16} />}
            disabled={!manage}
            onClick={() => setEditing({ id: null, editable: true })}
          >
            {t('process.new')}
          </Button>
          <Button
            variant="default"
            leftSection={<IconTemplate size={16} />}
            disabled={!manage}
            onClick={() => setPicking(true)}
          >
            {t('processTemplates.fromTemplate')}
          </Button>
          <Button
            variant="default"
            leftSection={<IconFileImport size={16} />}
            disabled={!manage}
            onClick={() => setImporting('new')}
          >
            {t('processImport.importButton')}
          </Button>
          {!manage && <HelpHint anchor="processes" label={t('process.cannotManage') + askRoles} />}
        </Group>
      </Group>

      {definitions.isPending ? (
        <PageLoader />
      ) : definitions.isError ? (
        <ErrorAlert error={definitions.error} />
      ) : definitions.data.length === 0 ? (
        <Text c="dimmed">{t('process.none')}</Text>
      ) : (
        <Table verticalSpacing="xs" highlightOnHover>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>{t('process.name')}</Table.Th>
              <Table.Th w={80}>{t('process.steps')}</Table.Th>
              <Table.Th w={110}>{t('process.running')}</Table.Th>
              <Table.Th w={80}>{t('process.runs')}</Table.Th>
              <Table.Th w={50} />
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {definitions.data.map((d) => (
              <Table.Tr key={d.id}>
                <Table.Td>
                  <Group gap="xs">
                    <Anchor component="button" size="sm" onClick={() => setEditing({ id: d.id, editable: false })}>
                      {d.name}
                    </Anchor>
                    {d.archived && (
                      <Badge size="xs" color="gray" variant="light">
                        {t('process.archived')}
                      </Badge>
                    )}
                    {d.autoResolve && (
                      <Badge size="xs" color="teal" variant="light" tt="none">
                        {t('process.autoResolveShort')}
                      </Badge>
                    )}
                  </Group>
                </Table.Td>
                <Table.Td>
                  <Text size="sm">{d.steps}</Text>
                </Table.Td>
                <Table.Td>
                  <Text size="sm">{d.activeRuns}</Text>
                </Table.Td>
                <Table.Td>
                  <Text size="sm">{d.runs}</Text>
                </Table.Td>
                <Table.Td>
                  <Menu position="bottom-end" withinPortal>
                    <Menu.Target>
                      <ActionIcon variant="subtle" color="gray" aria-label={t('process.actions', { name: d.name })}>
                        <IconDots size={16} />
                      </ActionIcon>
                    </Menu.Target>
                    <Menu.Dropdown>
                      <Menu.Item
                        leftSection={<IconEdit size={14} />}
                        disabled={!manage}
                        onClick={() => setEditing({ id: d.id, editable: true })}
                      >
                        {t('common.edit')}
                      </Menu.Item>
                      <Menu.Item
                        leftSection={<IconCopy size={14} />}
                        disabled={!manage}
                        onClick={() => setEditing({ id: d.id, copy: true, editable: true })}
                      >
                        {t('process.copy')}
                      </Menu.Item>
                      <Menu.Item
                        leftSection={<IconDownload size={14} />}
                        disabled={!canManage}
                        component="a"
                        href={`/api/v1/projects/${seg(projectKey)}/process-definitions/${d.id}/export`}
                        download
                      >
                        {t('processImport.export')}
                      </Menu.Item>
                      <Menu.Item
                        leftSection={<IconFileImport size={14} />}
                        disabled={!manage}
                        onClick={() => setImporting({ id: d.id, name: d.name })}
                      >
                        {t('processImport.importOver')}
                      </Menu.Item>
                      <Menu.Item
                        leftSection={<IconBooks size={14} />}
                        disabled={!canManage || !admin}
                        onClick={() => saveAsTemplate.mutate(d)}
                      >
                        {t('processTemplates.saveAsTemplate')}
                        {canManage && !admin && (
                          <Text size="xs" c="dimmed">
                            {t('processTemplates.saveAsTemplateAdmins')}
                          </Text>
                        )}
                      </Menu.Item>
                      <Menu.Item
                        leftSection={d.archived ? <IconArchiveOff size={14} /> : <IconArchive size={14} />}
                        disabled={!manage}
                        onClick={() => action.mutate({ d, what: d.archived ? 'unarchive' : 'archive' })}
                      >
                        {d.archived ? t('process.unarchive') : t('process.archive')}
                      </Menu.Item>
                      <Menu.Item
                        color="red"
                        leftSection={<IconTrash size={14} />}
                        disabled={!manage || d.runs > 0}
                        onClick={() => {
                          if (window.confirm(t('process.deleteConfirm', { name: d.name }))) {
                            action.mutate({ d, what: 'delete' });
                          }
                        }}
                      >
                        {t('common.delete')}
                        {d.runs > 0 && (
                          <Text size="xs" c="dimmed">
                            {t('process.cannotDelete', { count: d.runs })}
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
      {!manage && definitions.data && definitions.data.length > 0 && (
        <Text size="xs" c="dimmed">
          {t('process.cannotManage') + askRoles}
        </Text>
      )}

      {importing && (
        <ProcessImportDialog
          projectKey={projectKey}
          target={importing === 'new' ? undefined : importing}
          onClose={() => setImporting(null)}
        />
      )}
      {picking && <ProcessTemplatePicker projectKey={projectKey} onClose={() => setPicking(false)} />}

      {editing && (
        <ProcessDefinitionEditor
          projectKey={projectKey}
          definitionId={editing.id}
          copy={editing.copy}
          editable={editing.editable}
          onClose={() => setEditing(null)}
        />
      )}
    </Stack>
  );
}
