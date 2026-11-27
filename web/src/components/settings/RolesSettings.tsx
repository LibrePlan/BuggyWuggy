// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  Anchor,
  Badge,
  Button,
  CloseButton,
  Group,
  Paper,
  Select,
  SimpleGrid,
  Stack,
  Table,
  Text,
  Title,
} from '@mantine/core';
import { IconCheck, IconChevronDown, IconChevronUp, IconUser, IconUsersGroup, IconX } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { del, patch, put, seg } from '../../api/client';
import { keys, useAccessCheck, useMyself, usePermissionSchemes, useProject, useProjectRoles } from '../../api/queries';
import type { AccessSource, ProjectRoleMembers, UserRef } from '../../api/types';
import { notifyError } from '../../lib/notify';
import { AnyUserPicker, GroupPicker } from '../EntityPickers';
import { HelpHint } from '../HelpHint';
import { ErrorAlert, PageLoader } from '../QueryState';

type Change = { role: ProjectRoleMembers; kind: 'users' | 'groups'; id: number; add: boolean };

/**
 * Who has which role in the project, and what each role may do under the project's permission
 * scheme. Roles nobody has yet are under "More roles"; "Check a person" explains someone's access.
 */
export function RolesSettings({ projectKey, readOnly }: { projectKey: string; readOnly: boolean }) {
  const { t } = useTranslation();
  const roles = useProjectRoles(projectKey);
  const queryClient = useQueryClient();
  const [showAll, setShowAll] = useState(false);
  const change = useMutation({
    mutationFn: ({ role, kind, id, add }: Change) => {
      const path = `/api/v1/projects/${seg(projectKey)}/roles/${role.id}/${kind}/${id}`;
      return add ? put(path) : del(path);
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: keys.projectRoles(projectKey) });
      // Roles decide permissions, also those of the current user.
      void queryClient.invalidateQueries({ queryKey: ['project', projectKey] });
    },
    onError: notifyError,
  });

  if (roles.isPending) return <PageLoader />;
  if (roles.isError) return <ErrorAlert error={roles.error} />;

  const used = roles.data.filter((r) => r.users.length > 0 || r.groups.length > 0);
  const unused = roles.data.filter((r) => r.users.length === 0 && r.groups.length === 0);
  const shown = showAll ? roles.data : used;

  return (
    <Stack>
      <Text size="sm" c="dimmed">
        {t('settings.rolesIntro')}
      </Text>
      <SchemeLine projectKey={projectKey} />
      <SimpleGrid cols={{ base: 1, md: 3 }}>
        {shown.map((role) => (
          <RoleCard key={role.id} role={role} readOnly={readOnly} onChange={(c) => change.mutate(c)} />
        ))}
      </SimpleGrid>
      {unused.length > 0 && (
        <Group gap="xs">
          <Button
            variant="subtle"
            size="compact-sm"
            leftSection={showAll ? <IconChevronUp size={14} /> : <IconChevronDown size={14} />}
            onClick={() => setShowAll((v) => !v)}
          >
            {showAll ? t('settings.role.fewerRoles') : t('settings.role.moreRoles', { count: unused.length })}
          </Button>
          {!showAll && (
            <Text size="xs" c="dimmed">
              {t('settings.role.moreRolesHelp')} {unused.map((r) => r.name).join(', ')}
            </Text>
          )}
        </Group>
      )}
      <AccessCheck projectKey={projectKey} />
    </Stack>
  );
}

function RoleCard({
  role,
  readOnly,
  onChange,
}: {
  role: ProjectRoleMembers;
  readOnly: boolean;
  onChange: (change: Change) => void;
}) {
  const { t } = useTranslation();
  return (
    <Paper withBorder p="md" aria-label={role.name}>
      <Stack gap="sm">
        <div>
          <Title order={5}>{role.name}</Title>
          {role.description && (
            <Text size="sm" c="dimmed">
              {role.description}
            </Text>
          )}
        </div>
        <Group gap={6}>
          {role.groups.length === 0 && role.users.length === 0 && (
            <Text size="sm" c="dimmed">
              {t('settings.role.empty')}
            </Text>
          )}
          {role.groups.map((g) => (
            <Member
              key={`g${g.id}`}
              icon={<IconUsersGroup size={12} />}
              label={g.name}
              readOnly={readOnly}
              onRemove={() => onChange({ role, kind: 'groups', id: g.id, add: false })}
            />
          ))}
          {role.users.map((u) => (
            <Member
              key={`u${u.id}`}
              icon={<IconUser size={12} />}
              label={u.displayName}
              readOnly={readOnly}
              onRemove={() => onChange({ role, kind: 'users', id: u.id, add: false })}
            />
          ))}
        </Group>
        {!readOnly && (
          <>
            <GroupPicker
              size="xs"
              placeholder={t('settings.role.addGroup')}
              aria-label={`${t('settings.role.addGroup')} ${role.name}`}
              exclude={role.groups.map((g) => g.id)}
              onChange={(g) => g && onChange({ role, kind: 'groups', id: g.id, add: true })}
            />
            <AnyUserPicker
              size="xs"
              placeholder={t('settings.role.addUser')}
              aria-label={`${t('settings.role.addUser')} ${role.name}`}
              exclude={role.users.map((u) => u.id)}
              onChange={(u) => u && onChange({ role, kind: 'users', id: u.id, add: true })}
            />
          </>
        )}
        <div>
          <Text size="xs" fw={500} c="dimmed" tt="uppercase">
            {t('settings.role.mayDo')}
          </Text>
          {role.permissions.length === 0 ? (
            <Text size="xs" c="dimmed">
              {t('settings.role.nothing')}
            </Text>
          ) : (
            <Text size="xs">{role.permissions.map((p) => t(`projectPermission.name.${p}`)).join(' · ')}</Text>
          )}
        </div>
      </Stack>
    </Paper>
  );
}

/** The project's permission scheme: a choice for BuggyWuggy administrators, a name otherwise. */
function SchemeLine({ projectKey }: { projectKey: string }) {
  const { t } = useTranslation();
  const admin = useMyself().data?.globalPermissions.includes('ADMINISTER') ?? false;
  const project = useProject(projectKey).data;
  const schemes = usePermissionSchemes(admin);
  const queryClient = useQueryClient();
  const choose = useMutation({
    mutationFn: (id: number) => patch(`/api/v1/projects/${seg(projectKey)}`, { permissionSchemeId: id }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['project', projectKey] });
      void queryClient.invalidateQueries({ queryKey: keys.permissionSchemes });
    },
    onError: notifyError,
  });
  if (!admin) {
    return null;
  }
  const current = project?.permissionSchemeId;
  return (
    <Group gap="xs" align="flex-end">
      <Select
        size="xs"
        w={280}
        label={t('settings.role.scheme')}
        allowDeselect={false}
        data={(schemes.data ?? []).map((s) => ({ value: String(s.id), label: s.name }))}
        value={current === undefined ? null : String(current)}
        onChange={(v) => v && Number(v) !== current && choose.mutate(Number(v))}
      />
      {current !== undefined && (
        <Anchor component={Link} to={`/admin/permission-schemes/${current}`} size="sm" mb={4}>
          {t('settings.role.editScheme')}
        </Anchor>
      )}
      <HelpHint anchor="permission-schemes" label={t('settings.role.schemeHelp')} />
    </Group>
  );
}

/** "Check a person": every permission of someone in the project, and where it comes from. */
function AccessCheck({ projectKey }: { projectKey: string }) {
  const { t } = useTranslation();
  const [person, setPerson] = useState<UserRef | null>(null);
  const access = useAccessCheck(projectKey, person?.id);
  const source = (s: AccessSource) =>
    s.kind === 'ROLE' && s.group
      ? t('projectPermission.source.ROLE_GROUP', { role: s.role, group: s.group })
      : t(`projectPermission.source.${s.kind}`, { role: s.role, group: s.group });

  return (
    <Paper withBorder p="md">
      <Stack gap="sm">
        <div>
          <Title order={5}>{t('settings.role.check')}</Title>
          <Text size="sm" c="dimmed">
            {t('settings.role.checkHelp')}
          </Text>
        </div>
        <AnyUserPicker
          size="xs"
          w={280}
          value={person}
          placeholder={t('settings.role.checkPlaceholder')}
          aria-label={t('settings.role.check')}
          onChange={setPerson}
        />
        {person && access.isPending && <PageLoader />}
        {access.isError && <ErrorAlert error={access.error} />}
        {access.data && !access.data.active && (
          <Text size="sm" c="orange">
            {t('settings.role.checkInactive')}
          </Text>
        )}
        {access.data && (
          <Table verticalSpacing={4} fz="sm" aria-label={t('settings.role.check')}>
            <Table.Tbody>
              {access.data.permissions.map((p) => (
                <Table.Tr key={p.permission}>
                  <Table.Td w={28}>
                    {p.granted ? (
                      <IconCheck size={16} color="var(--mantine-color-green-7)" aria-label={t('settings.role.checkHas')} />
                    ) : (
                      <IconX size={16} color="var(--mantine-color-gray-6)" aria-label={t('settings.role.checkHasNot')} />
                    )}
                  </Table.Td>
                  <Table.Td>{t(`projectPermission.name.${p.permission}`)}</Table.Td>
                  <Table.Td c="dimmed">
                    {p.granted
                      ? `${t('settings.role.checkVia')} ${p.sources.map(source).join('; ')}`
                      : p.rolesThatGive.length > 0
                        ? `${t('settings.role.checkGivenBy')} ${p.rolesThatGive.join(', ')}`
                        : ''}
                  </Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        )}
      </Stack>
    </Paper>
  );
}

function Member({
  icon,
  label,
  readOnly,
  onRemove,
}: {
  icon: React.ReactNode;
  label: string;
  readOnly: boolean;
  onRemove: () => void;
}) {
  const { t } = useTranslation();
  return (
    <Badge
      variant="light"
      size="lg"
      tt="none"
      leftSection={icon}
      pr={readOnly ? undefined : 4}
      rightSection={
        readOnly ? undefined : (
          <CloseButton size="xs" aria-label={t('settings.role.remove', { name: label })} onClick={onRemove} />
        )
      }
    >
      {label}
    </Badge>
  );
}
