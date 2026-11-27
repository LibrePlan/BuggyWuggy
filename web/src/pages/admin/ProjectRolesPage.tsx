// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Button, Group, Modal, Stack, Table, Text, TextInput, Textarea } from '@mantine/core';
import { IconInfoCircle, IconPencil, IconPlus, IconTrash } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { del, post, put } from '../../api/client';
import { keys, useAdminRoles } from '../../api/queries';
import type { AdminProjectRole } from '../../api/types';
import { HelpHint } from '../../components/HelpHint';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { notifyError } from '../../lib/notify';

/** Administration → Project roles: the roles that exist in every project. */
export function ProjectRolesPage() {
  const { t } = useTranslation();
  const roles = useAdminRoles();
  const queryClient = useQueryClient();
  const [editing, setEditing] = useState<AdminProjectRole | 'new' | null>(null);
  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: keys.adminRoles });
    void queryClient.invalidateQueries({ queryKey: keys.permissionSchemes });
    void queryClient.invalidateQueries({ queryKey: ['project'] });
  };
  const remove = useMutation({
    mutationFn: (id: number) => del(`/api/v1/admin/project-roles/${id}`),
    onSuccess: refresh,
    onError: notifyError,
  });

  if (roles.isPending) return <PageLoader />;
  if (roles.isError) return <ErrorAlert error={roles.error} />;

  return (
    <Stack>
      <Alert icon={<IconInfoCircle />} color="blue" variant="light">
        {t('admin.roles.intro')} {t('admin.roles.permissionsHelp')}
      </Alert>
      <Group>
        <Button leftSection={<IconPlus size={16} />} onClick={() => setEditing('new')}>
          {t('admin.roles.create')}
        </Button>
      </Group>
      <Table verticalSpacing="sm">
        <Table.Thead>
          <Table.Tr>
            <Table.Th>{t('admin.roles.name')}</Table.Th>
            <Table.Th>{t('admin.roles.usage')}</Table.Th>
            <Table.Th />
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {roles.data.map((r) => (
            <Table.Tr key={r.id}>
              <Table.Td>
                <Text fw={500}>{r.name}</Text>
                {r.description && (
                  <Text size="sm" c="dimmed">
                    {r.description}
                  </Text>
                )}
              </Table.Td>
              <Table.Td>
                <Text size="sm">{t('admin.roles.usageText', { members: r.members, projects: r.projects })}</Text>
              </Table.Td>
              <Table.Td>
                <Group gap={4} justify="flex-end" wrap="nowrap">
                  <Button
                    size="compact-sm"
                    variant="subtle"
                    leftSection={<IconPencil size={14} />}
                    onClick={() => setEditing(r)}
                  >
                    {t('admin.roles.edit')}
                  </Button>
                  <Button
                    size="compact-sm"
                    variant="subtle"
                    color="red"
                    leftSection={<IconTrash size={14} />}
                    disabled={r.builtIn}
                    onClick={() => window.confirm(t('admin.roles.deleteConfirm', { name: r.name })) && remove.mutate(r.id)}
                  >
                    {t('admin.roles.delete')}
                  </Button>
                  {r.builtIn && <HelpHint anchor="permission-schemes" label={t('admin.roles.builtIn')} />}
                </Group>
              </Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      {editing && (
        <RoleModal role={editing === 'new' ? null : editing} onClose={() => setEditing(null)} onSaved={refresh} />
      )}
    </Stack>
  );
}

function RoleModal({
  role,
  onClose,
  onSaved,
}: {
  role: AdminProjectRole | null;
  onClose: () => void;
  onSaved: () => void;
}) {
  const { t } = useTranslation();
  const [name, setName] = useState(role?.name ?? '');
  const [description, setDescription] = useState(role?.description ?? '');
  const save = useMutation({
    mutationFn: () =>
      role
        ? put(`/api/v1/admin/project-roles/${role.id}`, { name, description })
        : post('/api/v1/admin/project-roles', { name, description }),
    onSuccess: () => {
      onSaved();
      onClose();
    },
    onError: notifyError,
  });
  return (
    <Modal opened onClose={onClose} title={role ? t('admin.roles.edit') : t('admin.roles.create')}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          save.mutate();
        }}
      >
        <Stack>
          <TextInput
            label={t('admin.roles.name')}
            required
            data-autofocus
            disabled={role?.builtIn}
            description={role?.builtIn ? t('admin.roles.builtIn') : undefined}
            value={name}
            onChange={(e) => setName(e.currentTarget.value)}
          />
          <Textarea
            label={t('admin.roles.description')}
            autosize
            minRows={2}
            value={description}
            onChange={(e) => setDescription(e.currentTarget.value)}
          />
          <Group justify="flex-end">
            <Button variant="default" onClick={onClose}>
              {t('common.cancel')}
            </Button>
            <Button type="submit" loading={save.isPending} disabled={!name.trim()}>
              {t('common.save')}
            </Button>
          </Group>
        </Stack>
      </form>
    </Modal>
  );
}
