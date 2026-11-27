// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  Anchor,
  Badge,
  Button,
  Checkbox,
  Group,
  Modal,
  ScrollArea,
  Stack,
  Table,
  Text,
  TextInput,
  Textarea,
  Title,
  Tooltip,
} from '@mantine/core';
import { IconArrowLeft, IconPencil, IconStar } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams } from 'react-router';
import { del, patch, post } from '../../api/client';
import { keys, useAdminRoles, usePermissionScheme } from '../../api/queries';
import type { HolderType, PermissionGrant, PermissionScheme, ProjectPermission } from '../../api/types';
import { AnyUserPicker, GroupPicker } from '../../components/EntityPickers';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { formatDateTime } from '../../lib/format';
import { notifyError } from '../../lib/notify';
import { PROJECT_PERMISSIONS } from '../../lib/projectPermissions';

/** A column of the matrix: one holder. */
type Column = { type: HolderType; id: number | null; name: string; editable: boolean };

const columnKey = (type: HolderType, id: number | null) => `${type}:${id ?? ''}`;
const EDITABLE: HolderType[] = ['PROJECT_ROLE', 'GROUP', 'USER', 'PROJECT_LEAD', 'ANYONE_LOGGED_IN'];

/** Administration → Permission schemes → one scheme: who may do what, as a matrix of check boxes. */
export function PermissionSchemePage() {
  const { t, i18n } = useTranslation();
  const id = Number(useParams().schemeId);
  const scheme = usePermissionScheme(id);
  const roles = useAdminRoles();
  const queryClient = useQueryClient();
  const [extra, setExtra] = useState<Column[]>([]);
  const [renaming, setRenaming] = useState(false);

  const onSaved = (s: PermissionScheme) => {
    queryClient.setQueryData(keys.permissionScheme(id), s);
    void queryClient.invalidateQueries({ queryKey: keys.permissionSchemes, exact: true });
    // The permissions of projects with this scheme, also the current user's.
    void queryClient.invalidateQueries({ queryKey: ['project'] });
  };
  const toggle = useMutation({
    mutationFn: ({ permission, column, grant }: { permission: ProjectPermission; column: Column; grant?: PermissionGrant }) =>
      grant
        ? del<PermissionScheme>(`/api/v1/admin/permission-schemes/${id}/grants/${grant.id}`)
        : post<PermissionScheme>(`/api/v1/admin/permission-schemes/${id}/grants`, {
            permission,
            holderType: column.type,
            holderId: column.id,
          }),
    onSuccess: onSaved,
    onError: notifyError,
  });
  const makeDefault = useMutation({
    mutationFn: () => patch<PermissionScheme>(`/api/v1/admin/permission-schemes/${id}`, { makeDefault: true }),
    onSuccess: onSaved,
    onError: notifyError,
  });

  const columns = useMemo<Column[]>(() => {
    const result: Column[] = (roles.data ?? []).map((r) => ({ type: 'PROJECT_ROLE', id: r.id, name: r.name, editable: true }));
    result.push({ type: 'PROJECT_LEAD', id: null, name: t('projectPermission.holder.PROJECT_LEAD'), editable: true });
    result.push({ type: 'ANYONE_LOGGED_IN', id: null, name: t('projectPermission.holder.ANYONE_LOGGED_IN'), editable: true });
    const seen = new Set(result.map((c) => columnKey(c.type, c.id)));
    const add = (c: Column) => {
      if (!seen.has(columnKey(c.type, c.id))) {
        seen.add(columnKey(c.type, c.id));
        result.push(c);
      }
    };
    for (const g of scheme.data?.grants ?? []) {
      add({
        type: g.holderType,
        id: g.holderId,
        name: g.holderName ?? t(`projectPermission.holder.${g.holderType}`),
        editable: EDITABLE.includes(g.holderType),
      });
    }
    extra.forEach(add);
    return result;
  }, [roles.data, scheme.data, extra, t]);

  if (scheme.isPending || roles.isPending) return <PageLoader />;
  if (scheme.isError) return <ErrorAlert error={scheme.error} />;
  if (roles.isError) return <ErrorAlert error={roles.error} />;
  const s = scheme.data;
  const grantOf = new Map(s.grants.map((g) => [`${g.permission}|${columnKey(g.holderType, g.holderId)}`, g]));

  return (
    <Stack>
      <Anchor component={Link} to="/admin/permission-schemes" size="sm">
        <Group gap={4}>
          <IconArrowLeft size={14} />
          {t('admin.schemes.back')}
        </Group>
      </Anchor>
      <Group justify="space-between" align="flex-start">
        <div>
          <Group gap="xs">
            <Title order={3}>{s.name}</Title>
            {s.isDefault && (
              <Badge variant="light" title={t('admin.schemes.defaultHelp')}>
                {t('admin.schemes.default')}
              </Badge>
            )}
          </Group>
          {s.description && (
            <Text size="sm" c="dimmed">
              {s.description}
            </Text>
          )}
          <Text size="sm" mt={4}>
            {t('admin.schemes.projectsUsing')}:{' '}
            {s.projects.length === 0 ? t('admin.schemes.noProjects') : s.projects.map((p) => p.key).join(', ')}
          </Text>
          {s.updatedAt && (
            <Text size="xs" c="dimmed">
              {t('admin.schemes.updated', {
                date: formatDateTime(s.updatedAt, i18n.language),
                name: s.updatedBy?.displayName ?? '—',
              })}
            </Text>
          )}
        </div>
        <Group gap="xs">
          <Button variant="default" leftSection={<IconPencil size={16} />} onClick={() => setRenaming(true)}>
            {t('admin.schemes.rename')}
          </Button>
          <Button
            variant="default"
            leftSection={<IconStar size={16} />}
            disabled={s.isDefault}
            loading={makeDefault.isPending}
            onClick={() => makeDefault.mutate()}
          >
            {t('admin.schemes.makeDefault')}
          </Button>
        </Group>
      </Group>

      <Text size="sm" c="dimmed">
        {t('admin.schemes.matrixHelp')} {t('admin.schemes.lockOut')}
      </Text>
      <Group gap="xs">
        <GroupPicker
          size="xs"
          w={220}
          placeholder={`${t('admin.schemes.addColumn')} ${t('projectPermission.holder.GROUP')}`}
          aria-label={`${t('admin.schemes.addColumn')} ${t('projectPermission.holder.GROUP')}`}
          onChange={(g) => g && setExtra((e) => [...e, { type: 'GROUP', id: g.id, name: g.name, editable: true }])}
        />
        <AnyUserPicker
          size="xs"
          w={220}
          placeholder={`${t('admin.schemes.addColumn')} ${t('projectPermission.holder.USER')}`}
          aria-label={`${t('admin.schemes.addColumn')} ${t('projectPermission.holder.USER')}`}
          onChange={(u) => u && setExtra((e) => [...e, { type: 'USER', id: u.id, name: u.displayName, editable: true }])}
        />
      </Group>

      <ScrollArea type="auto">
        <Table withColumnBorders striped highlightOnHover stickyHeader aria-label={s.name}>
          <Table.Thead>
            <Table.Tr>
              <Table.Th miw={240}>{t('admin.schemes.permission')}</Table.Th>
              {columns.map((c) => (
                <Table.Th key={columnKey(c.type, c.id)} ta="center" miw={90} fz="xs">
                  <Tooltip label={c.editable ? t(`projectPermission.holder.${c.type}`) : t('admin.schemes.unsupported')}>
                    <span>
                      {c.name}
                      {(c.type === 'GROUP' || c.type === 'USER') && (
                        <Text span fz={10} c="dimmed" display="block">
                          {t(`projectPermission.holder.${c.type}`)}
                        </Text>
                      )}
                    </span>
                  </Tooltip>
                </Table.Th>
              ))}
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {PROJECT_PERMISSIONS.map((permission) => {
              const label = t(`projectPermission.name.${permission}`);
              return (
                <Table.Tr key={permission}>
                  <Table.Td>
                    <Text size="sm" fw={500}>
                      {label}
                    </Text>
                    <Text size="xs" c="dimmed">
                      {t(`projectPermission.help.${permission}`)}
                    </Text>
                  </Table.Td>
                  {columns.map((c) => {
                    const grant = grantOf.get(`${permission}|${columnKey(c.type, c.id)}`);
                    const text = t(grant ? 'admin.schemes.revoke' : 'admin.schemes.grant', {
                      permission: label,
                      holder: c.name,
                    });
                    return (
                      <Table.Td key={columnKey(c.type, c.id)} ta="center">
                        <Checkbox
                          display="inline-block"
                          aria-label={text}
                          title={text}
                          checked={!!grant}
                          disabled={toggle.isPending || (!grant && !c.editable)}
                          onChange={() => toggle.mutate({ permission, column: c, grant })}
                        />
                      </Table.Td>
                    );
                  })}
                </Table.Tr>
              );
            })}
          </Table.Tbody>
        </Table>
      </ScrollArea>
      {renaming && <RenameModal scheme={s} onClose={() => setRenaming(false)} onSaved={onSaved} />}
    </Stack>
  );
}

function RenameModal({
  scheme,
  onClose,
  onSaved,
}: {
  scheme: PermissionScheme;
  onClose: () => void;
  onSaved: (s: PermissionScheme) => void;
}) {
  const { t } = useTranslation();
  const [name, setName] = useState(scheme.name);
  const [description, setDescription] = useState(scheme.description ?? '');
  const save = useMutation({
    mutationFn: () => patch<PermissionScheme>(`/api/v1/admin/permission-schemes/${scheme.id}`, { name, description }),
    onSuccess: (s) => {
      onSaved(s);
      onClose();
    },
    onError: notifyError,
  });
  return (
    <Modal opened onClose={onClose} title={t('admin.schemes.rename')}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          save.mutate();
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
            <Button type="submit" loading={save.isPending} disabled={!name.trim()}>
              {t('common.save')}
            </Button>
          </Group>
        </Stack>
      </form>
    </Modal>
  );
}
