// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  Alert,
  Anchor,
  Badge,
  Button,
  Checkbox,
  Group,
  Modal,
  PasswordInput,
  Radio,
  Select,
  Stack,
  Table,
  Tabs,
  Text,
  TextInput,
  Title,
} from '@mantine/core';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate, useParams } from 'react-router';
import { del, post, put } from '../../api/client';
import { keys, useAllProjects, useIssueTypes, useMigration, useMigrationMapping, useMigrations } from '../../api/queries';
import type { Migration, MigrationMapping, MigrationProject } from '../../api/types';
import { AnyUserPicker } from '../../components/EntityPickers';
import { HelpHint } from '../../components/HelpHint';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { formatDateTime } from '../../lib/format';
import { notifyError } from '../../lib/notify';
import { PROJECT_KEY_PATTERN } from '../../lib/projectKey';
import { ImportProgress } from './ImportPage';
import { ruleOf, ruleValue, useRuleOptions } from './importRules';
import { REPOSITORY_SOURCES, type RepositorySource } from './RepositoryImportPage';

const BASE = '/api/v1/admin/import/migrations';
const GUIDE = 'a-whole-server';

const STATE_COLOR: Record<MigrationProject['state'], string> = {
  NOT_STARTED: 'gray',
  WAITING: 'violet',
  RUNNING: 'blue',
  DONE: 'green',
  DONE_WITH_WARNINGS: 'yellow',
  FAILED: 'red',
  SKIPPED: 'gray',
};

function sourceOf(kind: string): RepositorySource {
  return kind.toLowerCase() as RepositorySource;
}

/** The migrations on Administration → Import, with "New server migration". */
export function ServerMigrationsList() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const migrations = useMigrations();
  if (migrations.isPending) return <PageLoader />;
  if (migrations.isError) return <ErrorAlert error={migrations.error} />;
  return (
    <Stack>
      <Group justify="space-between">
        <Title order={4}>{t('admin.importer.migration.title')}</Title>
        <Group gap="xs">
          <Button onClick={() => navigate('/admin/import/migrations/new')}>{t('admin.importer.migration.new')}</Button>
          <HelpHint guide="admin-guide" anchor={GUIDE} label={t('admin.importer.migration.hint')} />
        </Group>
      </Group>
      <Text size="sm" c="dimmed">
        {t('admin.importer.migration.intro')}
      </Text>
      {migrations.data.length > 0 && (
        <Table.ScrollContainer minWidth={700}>
          <Table striped>
            <Table.Thead>
              <Table.Tr>
                <Table.Th>{t('admin.importer.migration.server')}</Table.Th>
                <Table.Th>{t('admin.importer.migration.projects')}</Table.Th>
                <Table.Th>{t('admin.importer.migration.lastActivity')}</Table.Th>
                <Table.Th>{t('admin.importer.statusColumn')}</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {migrations.data.map((m) => (
                <Table.Tr key={m.id}>
                  <Table.Td>
                    <Anchor component={Link} to={`/admin/import/migrations/${m.id}`} size="sm">
                      {m.name}
                    </Anchor>
                    <Text size="xs" c="dimmed">
                      {REPOSITORY_SOURCES[sourceOf(m.kind)]?.name ?? m.kind} · {m.baseUrl}
                    </Text>
                  </Table.Td>
                  <Table.Td>
                    <Text size="sm">{t('admin.importer.migration.totals', { ...m.totals })}</Text>
                  </Table.Td>
                  <Table.Td>
                    <Text size="sm">{m.lastActivity ? formatDateTime(m.lastActivity, i18n.language) : '—'}</Text>
                  </Table.Td>
                  <Table.Td>
                    <Badge color={m.status === 'FINISHED' ? 'gray' : 'blue'}>
                      {t(`admin.importer.migration.status.${m.status}`)}
                    </Badge>
                  </Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        </Table.ScrollContainer>
      )}
    </Stack>
  );
}

/** New server migration: the kind, the address and the token; then its page. */
export function NewMigrationPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [kind, setKind] = useState<RepositorySource | null>(null);
  const [url, setUrl] = useState('');
  const [user, setUser] = useState('');
  const [token, setToken] = useState('');
  const [createProjects, setCreateProjects] = useState(true);
  const source = kind ? REPOSITORY_SOURCES[kind] : null;
  const secret = source?.userField && user.trim() ? `${user.trim()}:${token}` : token;

  const connect = useMutation({
    mutationFn: () =>
      post<{ version: string; login?: string | null }>(`/api/v1/admin/import/${kind}/connection`, {
        url,
        token: secret || null,
      }),
  });
  const create = useMutation({
    mutationFn: () => post<Migration>(BASE, { kind, url, token: secret || null, createProjects }),
    onSuccess: (m) => {
      queryClient.invalidateQueries({ queryKey: keys.migrations });
      navigate(`/admin/import/migrations/${m.id}`);
    },
  });
  const reset = () => {
    connect.reset();
    create.reset();
  };

  return (
    <Stack maw={640}>
      <Group justify="space-between">
        <Title order={3}>{t('admin.importer.migration.new')}</Title>
        <Anchor component={Link} to="/admin/import" size="sm">
          {t('admin.importer.back')}
        </Anchor>
      </Group>
      <Text size="sm" c="dimmed">
        {t('admin.importer.migration.newIntro')}
      </Text>
      <Select
        label={t('admin.importer.migration.kind')}
        required
        data={Object.entries(REPOSITORY_SOURCES).map(([value, s]) => ({ value, label: s.name }))}
        value={kind}
        onChange={(v) => {
          setKind(v as RepositorySource | null);
          setUrl(v ? REPOSITORY_SOURCES[v as RepositorySource].url : '');
          reset();
        }}
      />
      {kind && source && (
        <>
          <TextInput
            label={t('admin.importer.wizard.url')}
            description={t(`admin.importer.source.${kind}.urlHelp`)}
            placeholder="https://"
            required
            value={url}
            onChange={(e) => {
              setUrl(e.currentTarget.value);
              reset();
            }}
          />
          {source.userField && (
            <TextInput
              label={t(`admin.importer.source.${kind}.user`, { defaultValue: t('admin.importer.wizard.user') })}
              description={t(`admin.importer.source.${kind}.userHelp`)}
              autoComplete="off"
              value={user}
              onChange={(e) => {
                setUser(e.currentTarget.value);
                reset();
              }}
            />
          )}
          <PasswordInput
            label={t('admin.importer.wizard.token')}
            required={source.tokenRequired}
            description={t('admin.importer.migration.tokenHelp', { source: source.name })}
            autoComplete="off"
            value={token}
            onChange={(e) => {
              setToken(e.currentTarget.value);
              reset();
            }}
          />
          <Checkbox
            label={t('admin.importer.migration.createProjects')}
            description={t('admin.importer.migration.createProjectsHelp')}
            checked={createProjects}
            onChange={(e) => setCreateProjects(e.currentTarget.checked)}
          />
          {connect.isError && <ErrorAlert error={connect.error} />}
          {create.isError && <ErrorAlert error={create.error} />}
          {connect.data && (
            <Alert color="green" title={t('admin.importer.wizard.connected')}>
              {connect.data.login
                ? t(`admin.importer.source.${kind}.connectedAs`, { version: connect.data.version, login: connect.data.login })
                : t(`admin.importer.source.${kind}.connectedAnonymous`, { version: connect.data.version })}
            </Alert>
          )}
          <Group>
            <Button
              variant="default"
              loading={connect.isPending}
              disabled={!url || (source.tokenRequired && !token)}
              onClick={() => connect.mutate()}
            >
              {t('admin.importer.wizard.test')}
            </Button>
            <Button disabled={!connect.data} loading={create.isPending} onClick={() => create.mutate()}>
              {t('admin.importer.migration.create')}
            </Button>
            {!connect.data && <HelpHint label={t('admin.importer.migration.testFirst')} />}
          </Group>
        </>
      )}
    </Stack>
  );
}

/** The page of one migration: its projects with their status, the token, the mapping. */
export function MigrationPage() {
  const { t, i18n } = useTranslation();
  const id = Number(useParams().migrationId);
  const migration = useMigration(id);
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [tab, setTab] = useState<string | null>('projects');

  const update = (m: Migration) => queryClient.setQueryData(keys.migration(id), m);
  const action = useMutation({
    mutationFn: ({ path, body, method = 'POST' }: { path: string; body?: unknown; method?: 'POST' | 'PUT' | 'DELETE' }) =>
      method === 'PUT' ? put<Migration>(`${BASE}/${id}${path}`, body) : method === 'DELETE'
        ? del<Migration>(`${BASE}/${id}${path}`) : post<Migration>(`${BASE}/${id}${path}`, body ?? {}),
    onSuccess: (m) => {
      if (m) update(m);
      queryClient.invalidateQueries({ queryKey: keys.migrations });
      queryClient.invalidateQueries({ queryKey: keys.importJobs });
    },
    onError: notifyError,
  });

  if (migration.isPending) return <PageLoader />;
  if (migration.isError) return <ErrorAlert error={migration.error} />;
  const m = migration.data;
  const source = REPOSITORY_SOURCES[sourceOf(m.kind)];
  const finished = m.status === 'FINISHED';
  const tokenMissing = m.withToken && !m.tokenAvailable;
  const relinkRunning = m.relinkJob?.status === 'RUNNING';
  const anyImported = m.projects.some((p) => p.targetProjectId != null);

  return (
    <Stack>
      <Group justify="space-between" align="start">
        <Stack gap={2}>
          <Group gap="xs">
            <Title order={3}>{m.name}</Title>
            {finished && <Badge color="gray">{t('admin.importer.migration.status.FINISHED')}</Badge>}
          </Group>
          <Text size="sm" c="dimmed">
            {source?.name ?? m.kind} · {m.url}
            {m.version && ` · ${m.version}`}
          </Text>
        </Stack>
        <Group gap="xs">
          <Anchor href={`/help/admin-guide#${GUIDE}`} target="_blank" rel="noopener" size="sm">
            {t('admin.importer.migration.help')}
          </Anchor>
          <Anchor component={Link} to="/admin/import" size="sm">
            {t('admin.importer.back')}
          </Anchor>
        </Group>
      </Group>

      {!finished && <TokenBox migration={m} onSaved={update} />}

      {!finished && (
        <Group gap="lg" align="end">
          <Checkbox
            label={t('admin.importer.migration.createProjects')}
            checked={m.createProjects}
            onChange={(e) => action.mutate({ path: '', method: 'PUT', body: { createProjects: e.currentTarget.checked } })}
          />
          <IssueTypeSelect migration={m} onChange={(issueTypeId) => action.mutate({ path: '', method: 'PUT', body: { issueTypeId } })} />
        </Group>
      )}

      <Group gap="xs">
        <Text size="sm" fw={500}>
          {t('admin.importer.migration.totals', { ...m.totals })}
        </Text>
        <Text size="sm" c="dimmed">
          · {t('admin.importer.migration.issuesImported', { n: m.totals.issuesImported })}
        </Text>
      </Group>

      {!finished && (
        <Group gap="xs">
          <Button
            variant="default"
            disabled={tokenMissing}
            loading={action.isPending && action.variables?.path === '/refresh'}
            onClick={() => action.mutate({ path: '/refresh' })}
          >
            {t('admin.importer.migration.refresh')}
          </Button>
          {tokenMissing && <HelpHint label={t('admin.importer.migration.needsToken')} />}
          <Button
            variant="default"
            disabled={tokenMissing || !anyImported || relinkRunning || m.totals.running > 0}
            onClick={() => action.mutate({ path: '/relink' })}
          >
            {t('admin.importer.migration.relink')}
          </Button>
          <HelpHint
            guide="admin-guide"
            anchor={GUIDE}
            label={
              tokenMissing
                ? t('admin.importer.migration.needsToken')
                : !anyImported
                  ? t('admin.importer.migration.relinkNothing')
                  : t('admin.importer.migration.relinkHint', { n: m.pendingLinks })
            }
          />
          {m.relinkJob && (
            <Anchor component={Link} to={`/admin/import/jobs/${m.relinkJob.id}`} size="sm">
              {t('admin.importer.migration.relinkLast', {
                status: t(`admin.importer.status.${m.relinkJob.status}`),
                time: formatDateTime(m.relinkJob.createdAt, i18n.language),
              })}
            </Anchor>
          )}
          <Button
            variant="default"
            disabled={m.totals.running + m.totals.waiting > 0}
            onClick={() => window.confirm(t('admin.importer.migration.finishConfirm')) && action.mutate({ path: '/finish' })}
          >
            {t('admin.importer.migration.finish')}
          </Button>
        </Group>
      )}
      <Group>
        <Button
          variant="subtle"
          color="red"
          size="xs"
          disabled={m.totals.running > 0}
          onClick={() =>
            window.confirm(t('admin.importer.migration.deleteConfirm')) &&
            del(`${BASE}/${id}`).then(() => {
              queryClient.invalidateQueries({ queryKey: keys.migrations });
              navigate('/admin/import');
            }, notifyError)
          }
        >
          {t('admin.importer.migration.delete')}
        </Button>
      </Group>

      <Tabs value={tab} onChange={setTab}>
        <Tabs.List>
          <Tabs.Tab value="projects">{t('admin.importer.migration.projectsTab', { n: m.projects.length })}</Tabs.Tab>
          <Tabs.Tab value="mapping">{t('admin.importer.migration.mappingTab')}</Tabs.Tab>
        </Tabs.List>
        <Tabs.Panel value="projects" pt="md">
          <ProjectsTable migration={m} onChanged={update} />
        </Tabs.Panel>
        <Tabs.Panel value="mapping" pt="md">
          {tab === 'mapping' && <MappingTab migration={m} />}
        </Tabs.Panel>
      </Tabs>
    </Stack>
  );
}

function IssueTypeSelect({ migration, onChange }: { migration: Migration; onChange: (id: number) => void }) {
  const { t } = useTranslation();
  const types = (useIssueTypes().data ?? []).filter((type) => type.hierarchyLevel === 0 && type.icon !== 'test');
  return (
    <Select
      size="sm"
      w={240}
      label={t('admin.importer.wizard.issueType')}
      data={types.map((type) => ({ value: String(type.id), label: type.name }))}
      value={migration.issueTypeId != null ? String(migration.issueTypeId) : null}
      onChange={(v) => v && onChange(Number(v))}
      allowDeselect={false}
    />
  );
}

/** The token: kept until …, or a field to give it again. */
function TokenBox({ migration: m, onSaved }: { migration: Migration; onSaved: (m: Migration) => void }) {
  const { t, i18n } = useTranslation();
  const source = REPOSITORY_SOURCES[sourceOf(m.kind)];
  const [user, setUser] = useState('');
  const [token, setToken] = useState('');
  const secret = source?.userField && user.trim() ? `${user.trim()}:${token}` : token;
  const save = useMutation({
    mutationFn: () => put<Migration>(`${BASE}/${m.id}/token`, { token: secret }),
    onSuccess: (saved) => {
      setToken('');
      onSaved(saved);
    },
  });
  const forget = useMutation({
    mutationFn: () => del<Migration>(`${BASE}/${m.id}/token`),
    onSuccess: onSaved,
    onError: notifyError,
  });
  if (!m.withToken) {
    return (
      <Text size="sm" c="dimmed">
        {t('admin.importer.migration.anonymous')}
      </Text>
    );
  }
  if (m.tokenAvailable) {
    return (
      <Group gap="xs">
        <Text size="sm" c="dimmed">
          {m.tokenExpiresAt &&
            t(m.tokenStored ? 'admin.importer.migration.tokenStored' : 'admin.importer.migration.tokenInMemory', {
              time: formatDateTime(m.tokenExpiresAt, i18n.language),
            })}
        </Text>
        <Button variant="subtle" size="xs" loading={forget.isPending} onClick={() => forget.mutate()}>
          {t('admin.importer.migration.forgetToken')}
        </Button>
      </Group>
    );
  }
  return (
    <Alert color="orange" title={t('admin.importer.migration.tokenGone')}>
      <Stack gap="xs" maw={520}>
        <Text size="sm">{t('admin.importer.migration.tokenGoneText')}</Text>
        {source?.userField && (
          <TextInput
            size="sm"
            label={t(`admin.importer.source.${sourceOf(m.kind)}.user`, { defaultValue: t('admin.importer.wizard.user') })}
            autoComplete="off"
            value={user}
            onChange={(e) => setUser(e.currentTarget.value)}
          />
        )}
        <PasswordInput
          size="sm"
          label={t('admin.importer.wizard.token')}
          autoComplete="off"
          value={token}
          onChange={(e) => {
            setToken(e.currentTarget.value);
            save.reset();
          }}
        />
        {save.isError && <ErrorAlert error={save.error} />}
        <Group>
          <Button size="sm" disabled={!token} loading={save.isPending} onClick={() => save.mutate()}>
            {t('admin.importer.migration.saveToken')}
          </Button>
        </Group>
      </Stack>
    </Alert>
  );
}

function ProjectsTable({ migration: m, onChanged }: { migration: Migration; onChanged: (m: Migration) => void }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [selected, setSelected] = useState<number[]>([]);
  const [filter, setFilter] = useState<string | null>(null);
  const [search, setSearch] = useState('');
  const [editing, setEditing] = useState<MigrationProject | null>(null);
  const finished = m.status === 'FINISHED';
  const tokenMissing = m.withToken && !m.tokenAvailable;

  const act = useMutation({
    mutationFn: ({ path, body, method = 'POST' }: { path: string; body?: unknown; method?: 'POST' | 'PUT' }) =>
      method === 'PUT' ? put<Migration>(`${BASE}/${m.id}${path}`, body) : post<Migration>(`${BASE}/${m.id}${path}`, body ?? {}),
    onSuccess: (saved) => {
      onChanged(saved);
      setSelected([]);
      queryClient.invalidateQueries({ queryKey: keys.importJobs });
    },
    onError: notifyError,
  });

  const shown = useMemo(() => {
    const q = search.trim().toLowerCase();
    return m.projects.filter(
      (p) =>
        (!filter || p.state === filter) &&
        (!q || p.name.toLowerCase().includes(q) || p.path.toLowerCase().includes(q) || (p.newKey ?? '').toLowerCase().includes(q)),
    );
  }, [m.projects, filter, search]);

  const importable = (p: MigrationProject) =>
    !finished && !tokenMissing && !p.skipped && !p.gone && p.state !== 'WAITING' && p.state !== 'RUNNING' &&
    (p.targetProjectId != null || m.createProjects);
  const why = (p: MigrationProject) =>
    finished ? t('admin.importer.migration.isFinished')
      : tokenMissing ? t('admin.importer.migration.needsToken')
        : p.gone ? t('admin.importer.migration.goneHint')
          : p.skipped ? t('admin.importer.migration.skippedHint')
            : p.state === 'WAITING' || p.state === 'RUNNING' ? t('admin.importer.migration.busyHint')
              : t('admin.importer.migration.targetHint');
  const selectable = shown.filter(importable);
  const allSelected = selectable.length > 0 && selectable.every((p) => selected.includes(p.id));

  return (
    <Stack>
      <Group gap="sm" align="end">
        <TextInput
          size="sm"
          w={240}
          label={t('admin.importer.wizard.search')}
          value={search}
          onChange={(e) => setSearch(e.currentTarget.value)}
        />
        <Select
          size="sm"
          w={220}
          label={t('admin.importer.statusColumn')}
          clearable
          placeholder={t('admin.importer.migration.allStates')}
          data={Object.keys(STATE_COLOR).map((s) => ({ value: s, label: t(`admin.importer.migration.state.${s}`) }))}
          value={filter}
          onChange={setFilter}
        />
        <Button
          disabled={selected.length === 0}
          loading={act.isPending && act.variables?.path === '/import'}
          onClick={() => act.mutate({ path: '/import', body: { projectIds: selected } })}
        >
          {t('admin.importer.migration.importSelected', { n: selected.length })}
        </Button>
        {selected.length === 0 && <HelpHint label={t('admin.importer.migration.selectHint')} />}
      </Group>
      <Table.ScrollContainer minWidth={900}>
        <Table verticalSpacing="xs">
          <Table.Thead>
            <Table.Tr>
              <Table.Th w={32}>
                <Checkbox
                  aria-label={t('admin.importer.migration.selectAll')}
                  checked={allSelected}
                  disabled={selectable.length === 0}
                  onChange={() => setSelected(allSelected ? [] : selectable.map((p) => p.id))}
                />
              </Table.Th>
              <Table.Th>{t('admin.importer.migration.sourceProject')}</Table.Th>
              <Table.Th>{t('admin.importer.migration.target')}</Table.Th>
              <Table.Th>{t('admin.importer.statusColumn')}</Table.Th>
              <Table.Th />
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {shown.map((p) => (
              <Table.Tr key={p.id} opacity={p.skipped || p.gone ? 0.6 : 1}>
                <Table.Td>
                  <Checkbox
                    aria-label={p.name}
                    disabled={!importable(p)}
                    checked={selected.includes(p.id)}
                    onChange={(e) =>
                      setSelected((s) => (e.currentTarget.checked ? [...s, p.id] : s.filter((x) => x !== p.id)))
                    }
                  />
                </Table.Td>
                <Table.Td>
                  <Group gap={6}>
                    {p.htmlUrl ? (
                      <Anchor href={p.htmlUrl} target="_blank" rel="noopener" size="sm">
                        {p.name}
                      </Anchor>
                    ) : (
                      <Text size="sm">{p.name}</Text>
                    )}
                    {p.sourcePrivate && (
                      <Badge size="xs" variant="light" color="gray">
                        {t('admin.importer.migration.private')}
                      </Badge>
                    )}
                    {p.gone && (
                      <Badge size="xs" variant="light" color="orange">
                        {t('admin.importer.migration.gone')}
                      </Badge>
                    )}
                  </Group>
                  {(p.path !== p.name || p.description) && (
                    <Text size="xs" c="dimmed" lineClamp={1}>
                      {[p.path !== p.name ? p.path : null, p.description].filter(Boolean).join(' · ')}
                    </Text>
                  )}
                </Table.Td>
                <Table.Td>
                  {p.targetProjectId != null && p.targetProjectKey ? (
                    <Anchor component={Link} to={`/projects/${p.targetProjectKey}`} size="sm">
                      {p.targetProjectKey} · {p.targetProjectName}
                    </Anchor>
                  ) : (
                    <Text size="sm">
                      {t('admin.importer.migration.newProject', { key: p.newKey ?? '?', name: p.newName ?? '' })}
                    </Text>
                  )}
                  <Text size="xs" c="dimmed">
                    {p.targetProjectId == null || p.restricted
                      ? t(p.restricted ? 'admin.importer.migration.accessOwn' : 'admin.importer.migration.accessEveryone')
                      : ''}
                  </Text>
                </Table.Td>
                <Table.Td w="26%">
                  <Group gap={6}>
                    <Badge color={STATE_COLOR[p.state]} variant="light">
                      {t(`admin.importer.migration.state.${p.state}`)}
                    </Badge>
                    {p.queuePosition != null && (
                      <Text size="xs" c="dimmed">
                        {t('admin.importer.migration.place', { place: p.queuePosition })}
                      </Text>
                    )}
                  </Group>
                  {p.lastJob && (
                    <Stack gap={2} mt={4}>
                      {p.lastJob.status === 'RUNNING' && <ImportProgress job={p.lastJob} />}
                      <Anchor component={Link} to={`/admin/import/jobs/${p.lastJob.id}`} size="xs">
                        {t('admin.importer.migration.jobCounters', {
                          done: p.lastJob.counters.issuesDone,
                          total: p.lastJob.counters.issuesTotal,
                          imported: p.lastJob.counters.issuesImported,
                          warnings: p.lastJob.counters.warnings,
                        })}
                      </Anchor>
                      {p.state === 'FAILED' && p.lastJob.message && (
                        <Text size="xs" c="red" lineClamp={2}>
                          {p.lastJob.message}
                        </Text>
                      )}
                    </Stack>
                  )}
                </Table.Td>
                <Table.Td>
                  <Group gap={4} wrap="nowrap" justify="end">
                    {p.state === 'WAITING' ? (
                      <Button size="xs" variant="default" onClick={() => act.mutate({ path: `/projects/${p.id}/dequeue` })}>
                        {t('admin.importer.migration.dequeue')}
                      </Button>
                    ) : (
                      <>
                        <Button
                          size="xs"
                          disabled={!importable(p)}
                          onClick={() => act.mutate({ path: '/import', body: { projectIds: [p.id] } })}
                        >
                          {t(
                            p.state === 'FAILED'
                              ? 'admin.importer.migration.retry'
                              : p.lastJob
                                ? 'admin.importer.migration.again'
                                : 'admin.importer.migration.import',
                          )}
                        </Button>
                        {!importable(p) && <HelpHint label={why(p)} />}
                      </>
                    )}
                    <Button
                      size="xs"
                      variant="default"
                      disabled={finished || p.state === 'WAITING' || p.state === 'RUNNING'}
                      onClick={() => setEditing(p)}
                    >
                      {t('admin.importer.migration.edit')}
                    </Button>
                    <Button
                      size="xs"
                      variant="subtle"
                      disabled={finished || p.state === 'WAITING' || p.state === 'RUNNING'}
                      onClick={() =>
                        act.mutate({ path: `/projects/${p.id}`, method: 'PUT', body: { targetProjectId: p.targetProjectId, skipped: !p.skipped } })
                      }
                    >
                      {t(p.skipped ? 'admin.importer.migration.unskip' : 'admin.importer.migration.skip')}
                    </Button>
                  </Group>
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      </Table.ScrollContainer>
      {editing && (
        <TargetModal
          migration={m}
          project={editing}
          onClose={() => setEditing(null)}
          onSaved={(saved) => {
            onChanged(saved);
            setEditing(null);
          }}
        />
      )}
    </Stack>
  );
}

/** Where a project goes: a new project (key, name, access) or an existing one. */
function TargetModal({
  migration: m,
  project: p,
  onClose,
  onSaved,
}: {
  migration: Migration;
  project: MigrationProject;
  onClose: () => void;
  onSaved: (m: Migration) => void;
}) {
  const { t } = useTranslation();
  const projects = useAllProjects().data ?? [];
  const [target, setTarget] = useState<'new' | 'existing'>(p.targetProjectId != null ? 'existing' : 'new');
  const [projectId, setProjectId] = useState<string | null>(p.targetProjectId != null ? String(p.targetProjectId) : null);
  const [key, setKey] = useState(p.newKey ?? '');
  const [name, setName] = useState(p.newName ?? '');
  const [restricted, setRestricted] = useState(p.restricted);
  const save = useMutation({
    mutationFn: () =>
      put<Migration>(`${BASE}/${m.id}/projects/${p.id}`, {
        targetProjectId: target === 'existing' ? Number(projectId) : null,
        newKey: key,
        newName: name,
        restricted,
      }),
    onSuccess: onSaved,
  });
  const imported = p.lastJob != null && p.targetProjectId != null;
  const valid = target === 'existing' ? projectId != null : PROJECT_KEY_PATTERN.test(key) && name.trim() !== '';
  return (
    <Modal opened onClose={onClose} title={t('admin.importer.migration.targetOf', { name: p.name })} size="lg">
      <Stack>
        {imported && (
          <Alert color="blue">{t('admin.importer.migration.targetImported')}</Alert>
        )}
        <Radio.Group value={target} onChange={(v) => setTarget(v as 'new' | 'existing')}>
          <Stack gap="xs">
            <Radio value="new" label={t('admin.importer.wizard.newProject')} />
            <Radio value="existing" label={t('admin.importer.wizard.existingProject')} />
          </Stack>
        </Radio.Group>
        {target === 'new' ? (
          <>
            <Group grow align="start">
              <TextInput
                label={t('admin.importer.wizard.projectKey')}
                value={key}
                onChange={(e) => setKey(e.currentTarget.value.toUpperCase())}
                error={key && !PROJECT_KEY_PATTERN.test(key) ? t('validation.projectKey') : undefined}
              />
              <TextInput
                label={t('admin.importer.wizard.projectName')}
                value={name}
                onChange={(e) => setName(e.currentTarget.value)}
              />
            </Group>
            <Radio.Group
              label={t('admin.importer.migration.access')}
              value={restricted ? 'own' : 'everyone'}
              onChange={(v) => setRestricted(v === 'own')}
            >
              <Stack gap="xs" mt={4}>
                <Radio value="everyone" label={t('admin.importer.migration.accessEveryone')} />
                <Radio
                  value="own"
                  label={t('admin.importer.migration.accessOwn')}
                  description={t('admin.importer.migration.accessOwnHelp')}
                />
              </Stack>
            </Radio.Group>
          </>
        ) : (
          <Select
            label={t('admin.importer.wizard.existingProject')}
            searchable
            data={projects.filter((x) => !x.archived).map((x) => ({ value: String(x.id), label: `${x.key} · ${x.name}` }))}
            value={projectId}
            onChange={setProjectId}
          />
        )}
        {save.isError && <ErrorAlert error={save.error} />}
        <Group justify="end">
          <Button variant="default" onClick={onClose}>
            {t('common.cancel')}
          </Button>
          <Button disabled={!valid} loading={save.isPending} onClick={() => save.mutate()}>
            {t('common.save')}
          </Button>
        </Group>
      </Stack>
    </Modal>
  );
}

/** The labels and people met so far, and what they become in the next imports. */
function MappingTab({ migration: m }: { migration: Migration }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const mapping = useMigrationMapping(m.id);
  const ruleOptions = useRuleOptions();
  const finished = m.status === 'FINISHED';
  const save = useMutation({
    mutationFn: (body: unknown) => put<MigrationMapping>(`${BASE}/${m.id}/mapping`, body),
    onSuccess: (saved) => queryClient.setQueryData(keys.migrationMapping(m.id), saved),
    onError: notifyError,
  });
  if (mapping.isPending) return <PageLoader />;
  if (mapping.isError) return <ErrorAlert error={mapping.error} />;
  const { labels, users } = mapping.data;
  return (
    <Stack>
      <Text size="sm" c="dimmed">
        {t('admin.importer.migration.mappingIntro')}
      </Text>
      <Checkbox
        label={t('admin.importer.wizard.matchUsernames')}
        checked={m.matchUsernames}
        disabled={finished}
        onChange={(e) =>
          put<Migration>(`${BASE}/${m.id}`, { matchUsernames: e.currentTarget.checked }).then(
            (saved) => queryClient.setQueryData(keys.migration(m.id), saved),
            notifyError,
          )
        }
      />
      <Title order={5}>{t('admin.importer.wizard.labels')}</Title>
      {labels.length === 0 ? (
        <Text size="sm" c="dimmed">
          {t('admin.importer.migration.noLabelsYet')}
        </Text>
      ) : (
        <Table maw={760}>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>{t('admin.importer.wizard.label')}</Table.Th>
              <Table.Th>{t('admin.importer.wizard.used')}</Table.Th>
              <Table.Th>{t('admin.importer.wizard.becomes')}</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {labels.map((l) => (
              <Table.Tr key={l.name}>
                <Table.Td>
                  <Text size="sm">{l.name}</Text>
                </Table.Td>
                <Table.Td>
                  <Text size="sm">{l.issues}</Text>
                </Table.Td>
                <Table.Td>
                  <Select
                    size="xs"
                    data={ruleOptions}
                    disabled={finished}
                    value={ruleValue(l.rule)}
                    onChange={(v) => v && save.mutate({ labels: { [l.name]: ruleOf(v) } })}
                    allowDeselect={false}
                  />
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
      <Title order={5}>{t('admin.importer.wizard.users')}</Title>
      {users.length === 0 ? (
        <Text size="sm" c="dimmed">
          {t('admin.importer.migration.noUsersYet')}
        </Text>
      ) : (
        <Table maw={760}>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>{t('admin.importer.wizard.sourceUser', { source: REPOSITORY_SOURCES[sourceOf(m.kind)]?.name ?? m.kind })}</Table.Th>
              <Table.Th>{t('admin.importer.wizard.account')}</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {users.map((u) => (
              <Table.Tr key={u.sourceId}>
                <Table.Td>
                  <Text size="sm">{u.login}</Text>
                  {u.name && (
                    <Text size="xs" c="dimmed">
                      {u.name}
                    </Text>
                  )}
                </Table.Td>
                <Table.Td>
                  <AnyUserPicker
                    size="xs"
                    disabled={finished}
                    placeholder={t('admin.importer.wizard.automatic')}
                    value={u.user ?? null}
                    onChange={(user) => save.mutate({ users: { [u.sourceId]: user?.id ?? null } })}
                  />
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
    </Stack>
  );
}
