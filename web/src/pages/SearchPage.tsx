// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { ActionIcon, Badge, Button, Group, Menu, Modal, Pagination, Select, Stack, Text, TextInput, Title } from '@mantine/core';
import { useForm } from '@mantine/form';
import { useDisclosure } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import { IconDeviceFloppy, IconDots, IconPencil, IconPrinter, IconTrash } from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { useNavigate, useSearchParams } from 'react-router';
import { del, patch } from '../api/client';
import { keys, useAllProjects, useFilter, useIssueSearch, useMyGroups, useReportLimits } from '../api/queries';
import type { FilterResponse, SharedWith, UpdateFilterRequest } from '../api/types';
import { FilterBar } from '../components/FilterBar';
import { FiltersMenu } from '../components/FiltersMenu';
import { HelpHint } from '../components/HelpHint';
import { IssueListExport } from '../components/reports/ExportModals';
import { IssueTable } from '../components/IssueTable';
import { ErrorAlert, PageLoader } from '../components/QueryState';
import { SaveFilterModal, ShareSelect } from '../components/SaveFilterModal';
import { fieldErrorMap } from '../lib/apiError';
import {
  MY_ISSUES,
  normalizeQuery,
  paramsToQuery,
  queryToParams,
  sameQuery,
  WAITING_IN_MY_GROUPS,
  type IssueQuery,
} from '../lib/issueQuery';

const PAGE_SIZE = 50;

/**
 * Issue search with filters in the URL (/issues?q=…&status=…), and saved filters (&filter=ID).
 * Every issue shows its TaskWarrior urgency.
 */
export function SearchPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const query = useMemo(() => paramsToQuery(params), [params]);
  const page = Math.max(0, Number(params.get('page') ?? '1') - 1) || 0;
  const filterId = /^\d+$/.test(params.get('filter') ?? '') ? Number(params.get('filter')) : null;
  const filter = useFilter(filterId);
  const results = useIssueSearch(normalizeQuery(query), page, PAGE_SIZE);
  const limits = useReportLimits().data;
  const [exporting, exportModal] = useDisclosure(false);
  const [saving, saveModal] = useDisclosure(false);
  const [editing, editModal] = useDisclosure(false);

  const changed = filter.data ? !sameQuery(filter.data.query, query) : false;

  function show(next: IssueQuery, nextFilterId: number | null = filterId, nextPage = 0) {
    const p = queryToParams(next);
    if (nextFilterId !== null) p.set('filter', String(nextFilterId));
    if (nextPage > 0) p.set('page', String(nextPage + 1));
    setParams(p);
  }

  function open(f: FilterResponse) {
    show(f.query, f.id);
  }

  const update = useMutation({
    mutationFn: (request: UpdateFilterRequest) => patch<FilterResponse>(`/api/v1/filters/${filterId}`, request),
    onSuccess: (f) => {
      queryClient.setQueryData(keys.filter(f.id), f);
      void queryClient.invalidateQueries({ queryKey: keys.filters, exact: true });
      notifications.show({ color: 'green', message: t('filter.saved', { name: f.name }) });
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  const remove = useMutation({
    mutationFn: () => del(`/api/v1/filters/${filterId}`),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: keys.filters });
      notifications.show({ color: 'green', message: t('filter.deleted', { name: filter.data?.name }) });
      show(query, null);
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  const data = results.data;
  return (
    <Stack>
      <Group justify="space-between" align="flex-start">
        <Group gap="sm" align="center">
          <Title order={2}>{filter.data?.name ?? t('search.title')}</Title>
          {filter.data && changed && (
            <Badge color="orange" variant="light">
              {t('filter.modified')}
            </Badge>
          )}
          {filter.data?.mine && (
            <Menu position="bottom-start" withinPortal>
              <Menu.Target>
                <ActionIcon variant="subtle" color="gray" aria-label={t('common.more')}>
                  <IconDots size={16} />
                </ActionIcon>
              </Menu.Target>
              <Menu.Dropdown>
                <Menu.Item leftSection={<IconPencil size={16} />} onClick={editModal.open}>
                  {t('filter.edit')}
                </Menu.Item>
                <Menu.Item
                  color="red"
                  leftSection={<IconTrash size={16} />}
                  onClick={() => {
                    if (window.confirm(t('filter.deleteConfirm', { name: filter.data!.name }))) remove.mutate();
                  }}
                >
                  {t('filter.delete')}
                </Menu.Item>
              </Menu.Dropdown>
            </Menu>
          )}
        </Group>
        <Group gap="xs">
          <Group gap={4} wrap="nowrap">
            <Button
              variant="default"
              leftSection={<IconPrinter size={16} />}
              disabled={!results.data || results.data.total === 0}
              onClick={exportModal.open}
            >
              {t('report.export')}
            </Button>
            {results.data?.total === 0 && <HelpHint label={t('report.list.empty')} />}
          </Group>
          <FiltersMenu onSelect={open} onQuery={(q) => show(q, null)} />
          {filter.data?.mine && changed && (
            <>
              <Button variant="subtle" color="gray" onClick={() => show(filter.data!.query)}>
                {t('filter.discard')}
              </Button>
              <Button
                leftSection={<IconDeviceFloppy size={16} />}
                loading={update.isPending}
                onClick={() => update.mutate({ query: normalizeQuery(query) })}
              >
                {t('filter.saveChanges')}
              </Button>
            </>
          )}
          <Button variant={filter.data?.mine && changed ? 'default' : 'filled'} onClick={saveModal.open}>
            {filter.data ? t('filter.saveAs') : t('filter.save')}
          </Button>
        </Group>
      </Group>
      {filter.data?.description && (
        <Text size="sm" c="dimmed" className="bw-pre-wrap">
          {filter.data.description}
        </Text>
      )}
      {filter.isError && <ErrorAlert error={filter.error} />}

      <FilterBar query={query} onChange={(q) => show(q)} />

      {results.isPending ? (
        <PageLoader />
      ) : results.isError ? (
        <ErrorAlert error={results.error} />
      ) : data!.items.length === 0 ? (
        <Text c="dimmed" py="md">
          {t('search.noResults')}
        </Text>
      ) : (
        <>
          <IssueTable issues={data!.items} showProject showUrgency />
          <Group justify="space-between">
            <Text size="sm" c="dimmed">
              {t('project.issueCount', { count: data!.total })}
            </Text>
            {data!.total > data!.size && (
              <Pagination
                total={Math.ceil(data!.total / data!.size)}
                value={page + 1}
                onChange={(n) => show(query, filterId, n - 1)}
              />
            )}
          </Group>
        </>
      )}

      {filterId === null && sameQuery(query, MY_ISSUES) && (
        <WaitingInMyGroups onShowAll={() => show(WAITING_IN_MY_GROUPS, null)} />
      )}

      <SaveFilterModal
        query={query}
        opened={saving}
        onClose={saveModal.close}
        onSaved={(f) => {
          notifications.show({ color: 'green', message: t('filter.saved', { name: f.name }) });
          navigate(`/issues?${new URLSearchParams([...queryToParams(f.query), ['filter', String(f.id)]])}`);
        }}
      />
      {filter.data?.mine && (
        <EditFilterModal
          key={`${filter.data.id}-${filter.data.updatedAt}`}
          filter={filter.data}
          opened={editing}
          onClose={editModal.close}
        />
      )}
      {exporting && results.data && (
        <IssueListExport
          query={normalizeQuery(query)}
          total={results.data.total}
          maxIssues={limits?.maxIssues}
          title={filter.data?.name}
          onClose={exportModal.close}
        />
      )}
    </Stack>
  );
}

/** Name, description and sharing of an own filter. */
function EditFilterModal({ filter, opened, onClose }: { filter: FilterResponse; opened: boolean; onClose: () => void }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const projects = useAllProjects().data ?? [];
  const form = useForm({
    initialValues: {
      name: filter.name,
      description: filter.description ?? '',
      sharedWith: filter.sharedWith as SharedWith,
      projectId: filter.project ? String(filter.project.id) : (null as string | null),
    },
    validate: {
      name: (v) => (v.trim() ? null : t('validation.required')),
      projectId: (v, values) => (values.sharedWith === 'PROJECT' && !v ? t('validation.required') : null),
    },
  });
  const save = useMutation({
    mutationFn: (request: UpdateFilterRequest) => patch<FilterResponse>(`/api/v1/filters/${filter.id}`, request),
    onSuccess: (f) => {
      queryClient.setQueryData(keys.filter(f.id), f);
      void queryClient.invalidateQueries({ queryKey: keys.filters, exact: true });
      onClose();
    },
    onError: (e) => form.setErrors({ ...fieldErrorMap(e), name: fieldErrorMap(e).name ?? e.message }),
  });

  return (
    <Modal opened={opened} onClose={onClose} title={t('filter.edit')}>
      <form
        onSubmit={form.onSubmit((v) =>
          save.mutate({
            name: v.name.trim(),
            description: v.description,
            sharedWith: v.sharedWith,
            projectId: v.sharedWith === 'PROJECT' && v.projectId ? Number(v.projectId) : undefined,
          }),
        )}
      >
        <Stack>
          <TextInput label={t('filter.name')} required maxLength={255} {...form.getInputProps('name')} />
          <TextInput label={t('project.description')} {...form.getInputProps('description')} />
          <ShareSelect value={form.values.sharedWith} onChange={(v) => form.setFieldValue('sharedWith', v)} />
          {form.values.sharedWith === 'PROJECT' && (
            <Select
              label={t('issue.project')}
              required
              searchable
              data={projects.map((p) => ({ value: String(p.id), label: p.name }))}
              {...form.getInputProps('projectId')}
            />
          )}
          <Group justify="flex-end">
            <Button variant="default" onClick={onClose}>
              {t('common.cancel')}
            </Button>
            <Button type="submit" loading={save.isPending}>
              {t('common.save')}
            </Button>
          </Group>
        </Stack>
      </form>
    </Modal>
  );
}

const WAITING_SHOWN = 10;

/** On My issues: the issues waiting in the queues of the user's groups, for one of them to take. */
function WaitingInMyGroups({ onShowAll }: { onShowAll: () => void }) {
  const { t } = useTranslation();
  const inGroups = (useMyGroups().data ?? []).length > 0;
  const waiting = useIssueSearch(normalizeQuery(WAITING_IN_MY_GROUPS), 0, WAITING_SHOWN, inGroups);
  const data = waiting.data;
  if (!inGroups || !data || data.items.length === 0) return null;
  return (
    <Stack gap="xs" mt="md">
      <Title order={4}>{t('queue.waiting')}</Title>
      <IssueTable issues={data.items} showProject showUrgency />
      {data.total > WAITING_SHOWN && (
        <Group>
          <Button variant="subtle" size="compact-sm" onClick={onShowAll}>
            {t('queue.showAll', { count: data.total })}
          </Button>
        </Group>
      )}
    </Stack>
  );
}
