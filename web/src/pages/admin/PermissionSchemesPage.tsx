// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Anchor, Badge, Button, Group, Modal, Stack, Table, Text, TextInput, Textarea } from '@mantine/core';
import { IconCopy, IconInfoCircle, IconPlus, IconTrash } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate } from 'react-router';
import { del, post } from '../../api/client';
import { keys, usePermissionSchemes } from '../../api/queries';
import type { PermissionScheme, PermissionSchemeSummary } from '../../api/types';
import { HelpHint } from '../../components/HelpHint';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { formatDateTime } from '../../lib/format';
import { notifyError } from '../../lib/notify';

/** Administration → Permission schemes: the list, with new, copy and delete. */
export function PermissionSchemesPage() {
  const { t, i18n } = useTranslation();
  const schemes = usePermissionSchemes();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [creating, setCreating] = useState<{ copyOf: PermissionSchemeSummary | null } | null>(null);
  const remove = useMutation({
    mutationFn: (id: number) => del(`/api/v1/admin/permission-schemes/${id}`),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: keys.permissionSchemes }),
    onError: notifyError,
  });

  if (schemes.isPending) return <PageLoader />;
  if (schemes.isError) return <ErrorAlert error={schemes.error} />;

  return (
    <Stack>
      <Alert icon={<IconInfoCircle />} color="blue" variant="light">
        {t('admin.schemes.intro')}
      </Alert>
      <Group>
        <Button leftSection={<IconPlus size={16} />} onClick={() => setCreating({ copyOf: null })}>
          {t('admin.schemes.create')}
        </Button>
      </Group>
      <Table verticalSpacing="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>{t('admin.schemes.name')}</Table.Th>
            <Table.Th>{t('admin.schemes.projects')}</Table.Th>
            <Table.Th />
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {schemes.data.map((s) => {
            const deletable = !s.isDefault && s.projects.length === 0;
            return (
              <Table.Tr key={s.id}>
                <Table.Td valign="top">
                  <Group gap="xs">
                    <Anchor component={Link} to={`/admin/permission-schemes/${s.id}`} fw={500}>
                      {s.name}
                    </Anchor>
                    {s.isDefault && (
                      <Badge size="sm" variant="light" title={t('admin.schemes.defaultHelp')}>
                        {t('admin.schemes.default')}
                      </Badge>
                    )}
                  </Group>
                  {s.description && (
                    <Text size="sm" c="dimmed">
                      {s.description}
                    </Text>
                  )}
                  {s.updatedAt && (
                    <Text size="xs" c="dimmed">
                      {t('admin.schemes.updated', {
                        date: formatDateTime(s.updatedAt, i18n.language),
                        name: s.updatedBy?.displayName ?? '—',
                      })}
                    </Text>
                  )}
                </Table.Td>
                <Table.Td valign="top">
                  {s.projects.length === 0 ? (
                    <Text size="sm" c="dimmed">
                      {t('admin.schemes.noProjects')}
                    </Text>
                  ) : (
                    <Group gap={4}>
                      {s.projects.map((p) => (
                        <Badge key={p.id} variant="outline" tt="none" title={p.name}>
                          {p.key}
                        </Badge>
                      ))}
                    </Group>
                  )}
                </Table.Td>
                <Table.Td valign="top">
                  <Group gap={4} justify="flex-end" wrap="nowrap">
                    <Button
                      size="compact-sm"
                      variant="subtle"
                      leftSection={<IconCopy size={14} />}
                      onClick={() => setCreating({ copyOf: s })}
                    >
                      {t('admin.schemes.copy')}
                    </Button>
                    <Button
                      size="compact-sm"
                      variant="subtle"
                      color="red"
                      leftSection={<IconTrash size={14} />}
                      disabled={!deletable}
                      onClick={() =>
                        window.confirm(t('admin.schemes.deleteConfirm', { name: s.name })) && remove.mutate(s.id)
                      }
                    >
                      {t('admin.schemes.delete')}
                    </Button>
                    {!deletable && <HelpHint anchor="permission-schemes" label={t('admin.schemes.cannotDelete')} />}
                  </Group>
                </Table.Td>
              </Table.Tr>
            );
          })}
        </Table.Tbody>
      </Table>
      {creating && (
        <CreateSchemeModal
          copyOf={creating.copyOf}
          onClose={() => setCreating(null)}
          onCreated={(s) => {
            void queryClient.invalidateQueries({ queryKey: keys.permissionSchemes });
            navigate(`/admin/permission-schemes/${s.id}`);
          }}
        />
      )}
    </Stack>
  );
}

function CreateSchemeModal({
  copyOf,
  onClose,
  onCreated,
}: {
  copyOf: PermissionSchemeSummary | null;
  onClose: () => void;
  onCreated: (scheme: PermissionScheme) => void;
}) {
  const { t } = useTranslation();
  const [name, setName] = useState(copyOf ? t('admin.schemes.copyName', { name: copyOf.name }) : '');
  const [description, setDescription] = useState(copyOf?.description ?? '');
  const create = useMutation({
    mutationFn: () =>
      post<PermissionScheme>('/api/v1/admin/permission-schemes', {
        name,
        description,
        copyOfId: copyOf?.id ?? null,
      }),
    onSuccess: onCreated,
    onError: notifyError,
  });
  return (
    <Modal opened onClose={onClose} title={copyOf ? t('admin.schemes.copy') : t('admin.schemes.create')}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          create.mutate();
        }}
      >
        <Stack>
          <TextInput
            label={t('admin.schemes.name')}
            required
            data-autofocus
            value={name}
            onChange={(e) => setName(e.currentTarget.value)}
          />
          <Textarea
            label={t('admin.schemes.description')}
            autosize
            minRows={2}
            value={description}
            onChange={(e) => setDescription(e.currentTarget.value)}
          />
          <Group justify="flex-end">
            <Button variant="default" onClick={onClose}>
              {t('common.cancel')}
            </Button>
            <Button type="submit" loading={create.isPending} disabled={!name.trim()}>
              {t('common.save')}
            </Button>
          </Group>
        </Stack>
      </form>
    </Modal>
  );
}
