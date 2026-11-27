// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  ActionIcon,
  Alert,
  Badge,
  Button,
  Group,
  Menu,
  Modal,
  Select,
  Stack,
  Table,
  Text,
  Textarea,
} from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconCopy, IconDots, IconEdit, IconEye, IconEyeOff, IconInfoCircle, IconPlus, IconTrash } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { del, post, put, seg } from '../../api/client';
import { keys, useLanguages, useProcessTemplates } from '../../api/queries';
import type { ProcessTemplate } from '../../api/types';
import { templateContent } from '../../components/processes/ProcessTemplatePicker';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { formatDateTime } from '../../lib/format';
import { notifyError } from '../../lib/notify';

const EXAMPLE = `format: buggywuggy-process
version: 1
name: ""
description: ""
autoResolve: false
steps:
  - key: first-step
    summary: ""
    assignee: initiator
    after: []
`;

type Editing = { id: string | null; yaml: string; language: string; readOnly: boolean; name?: string };

/**
 * Administration → Process templates (docs/plan-process-templates.md, "The library"): the
 * templates shipped with BuggyWuggy, which can be hidden or copied, and the installation's own.
 */
export function ProcessTemplatesPage() {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const templates = useProcessTemplates();
  const [editing, setEditing] = useState<Editing | null>(null);
  const refresh = () => void queryClient.invalidateQueries({ queryKey: keys.processTemplates });

  const visibility = useMutation({
    mutationFn: (x: ProcessTemplate) =>
      post(`/api/v1/admin/process-templates/shipped/${seg(x.id)}/${x.hidden ? 'show' : 'hide'}`),
    onSuccess: refresh,
    onError: notifyError,
  });
  const remove = useMutation({
    mutationFn: (x: ProcessTemplate) => del(`/api/v1/admin/process-templates/${seg(x.id)}`),
    onSuccess: (_, x) => {
      refresh();
      notifications.show({ color: 'green', message: t('processTemplates.deleted', { name: x.name }) });
    },
    onError: notifyError,
  });
  const open = (x: ProcessTemplate, copy: boolean) =>
    void templateContent(x)
      .then((c) =>
        setEditing({
          id: copy || x.source === 'SHIPPED' ? null : x.id,
          yaml: c.yaml,
          language: c.language,
          readOnly: !copy && x.source === 'SHIPPED',
          name: c.name,
        }),
      )
      .catch(notifyError);

  if (templates.isPending) return <PageLoader />;
  if (templates.isError) return <ErrorAlert error={templates.error} />;

  return (
    <Stack>
      <Alert icon={<IconInfoCircle />} color="blue" variant="light">
        {t('processTemplates.adminIntro')}
      </Alert>
      <Group justify="flex-end">
        <Button
          leftSection={<IconPlus size={16} />}
          onClick={() => setEditing({ id: null, yaml: EXAMPLE, language: i18n.language.split('-')[0]!, readOnly: false })}
        >
          {t('processTemplates.new')}
        </Button>
      </Group>
      <Table verticalSpacing="xs" highlightOnHover>
        <Table.Thead>
          <Table.Tr>
            <Table.Th>{t('processTemplates.name')}</Table.Th>
            <Table.Th w={90}>{t('processTemplates.language')}</Table.Th>
            <Table.Th w={140}>{t('processTemplates.source')}</Table.Th>
            <Table.Th w={70}>{t('process.steps')}</Table.Th>
            <Table.Th w={200}>{t('processTemplates.updated')}</Table.Th>
            <Table.Th w={50} />
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {templates.data.map((x) => (
            <Table.Tr key={`${x.source}-${x.id}`} opacity={x.hidden ? 0.55 : 1}>
              <Table.Td>
                <Text size="sm" fw={500}>
                  {x.name}
                  {x.hidden && (
                    <Badge ml="xs" size="xs" color="gray" variant="light">
                      {t('processTemplates.hidden')}
                    </Badge>
                  )}
                </Text>
                {x.description && (
                  <Text size="xs" c="dimmed" lineClamp={1}>
                    {x.description}
                  </Text>
                )}
              </Table.Td>
              <Table.Td>
                <Badge size="xs" variant="outline" color="gray">
                  {x.language}
                </Badge>
              </Table.Td>
              <Table.Td>
                <Text size="sm">{x.source === 'SHIPPED' ? t('processTemplates.shipped') : t('processTemplates.own')}</Text>
              </Table.Td>
              <Table.Td>
                <Text size="sm">{x.steps.length}</Text>
              </Table.Td>
              <Table.Td>
                <Text size="xs" c="dimmed">
                  {x.updatedAt ? `${formatDateTime(x.updatedAt, i18n.language)} · ${x.updatedBy ?? ''}` : '—'}
                </Text>
              </Table.Td>
              <Table.Td>
                <Menu position="bottom-end" withinPortal>
                  <Menu.Target>
                    <ActionIcon variant="subtle" color="gray" aria-label={t('processTemplates.actions', { name: x.name })}>
                      <IconDots size={16} />
                    </ActionIcon>
                  </Menu.Target>
                  <Menu.Dropdown>
                    <Menu.Item leftSection={x.source === 'OWN' ? <IconEdit size={14} /> : <IconEye size={14} />} onClick={() => open(x, false)}>
                      {x.source === 'OWN' ? t('common.edit') : t('processTemplates.view')}
                    </Menu.Item>
                    <Menu.Item leftSection={<IconCopy size={14} />} onClick={() => open(x, true)}>
                      {t('processTemplates.copy')}
                    </Menu.Item>
                    <Menu.Item
                      leftSection={x.hidden ? <IconEye size={14} /> : <IconEyeOff size={14} />}
                      disabled={x.source !== 'SHIPPED'}
                      onClick={() => visibility.mutate(x)}
                    >
                      {x.hidden ? t('processTemplates.show') : t('processTemplates.hide')}
                    </Menu.Item>
                    <Menu.Item
                      color="red"
                      leftSection={<IconTrash size={14} />}
                      disabled={x.source !== 'OWN'}
                      onClick={() => {
                        if (window.confirm(t('processTemplates.deleteConfirm', { name: x.name }))) remove.mutate(x);
                      }}
                    >
                      {t('common.delete')}
                      {x.source !== 'OWN' && (
                        <Text size="xs" c="dimmed">
                          {t('processTemplates.cannotDeleteShipped')}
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
      {editing && (
        <TemplateEditor
          editing={editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            refresh();
            setEditing(null);
          }}
        />
      )}
    </Stack>
  );
}

function TemplateEditor({ editing, onClose, onSaved }: { editing: Editing; onClose: () => void; onSaved: () => void }) {
  const { t } = useTranslation();
  const languages = useLanguages().data ?? [];
  const [yaml, setYaml] = useState(editing.yaml);
  const [language, setLanguage] = useState(editing.language);
  const save = useMutation({
    mutationFn: () =>
      editing.id == null
        ? post('/api/v1/admin/process-templates', { yaml, language })
        : put(`/api/v1/admin/process-templates/${seg(editing.id)}`, { yaml, language }),
    onSuccess: () => {
      notifications.show({ color: 'green', message: t('common.saved') });
      onSaved();
    },
    onError: notifyError,
  });
  const codes = new Set([...languages.map((l) => l.code), language]);
  return (
    <Modal
      opened
      onClose={onClose}
      size="xl"
      closeOnClickOutside={false}
      title={
        editing.readOnly
          ? editing.name
          : editing.id == null
            ? t('processTemplates.newTitle')
            : t('processTemplates.editTitle', { name: editing.name })
      }
    >
      <Stack>
        {editing.readOnly && (
          <Text size="sm" c="dimmed">
            {t('processTemplates.shippedReadOnly')}
          </Text>
        )}
        {!editing.readOnly && (
          <Select
            label={t('processTemplates.language')}
            description={t('processTemplates.languageHelp')}
            allowDeselect={false}
            data={[...codes].map((code) => ({
              value: code,
              label: languages.find((l) => l.code === code)?.name ?? code,
            }))}
            value={language}
            onChange={(v) => v && setLanguage(v)}
            w={260}
          />
        )}
        <Textarea
          aria-label={t('processImport.yaml')}
          value={yaml}
          onChange={(e) => setYaml(e.currentTarget.value)}
          readOnly={editing.readOnly}
          autosize
          minRows={14}
          maxRows={28}
          spellCheck={false}
          styles={{ input: { fontFamily: 'var(--mantine-font-family-monospace)', fontSize: 12 } }}
        />
        <Group justify="flex-end">
          <Button variant="default" onClick={onClose}>
            {editing.readOnly ? t('common.close') : t('common.cancel')}
          </Button>
          {!editing.readOnly && (
            <Button loading={save.isPending} onClick={() => save.mutate()}>
              {t('common.save')}
            </Button>
          )}
        </Group>
      </Stack>
    </Modal>
  );
}
