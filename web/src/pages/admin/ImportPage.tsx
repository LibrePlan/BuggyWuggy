// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Anchor, Badge, Button, Card, Group, Progress, SimpleGrid, Stack, Table, Text, Title } from '@mantine/core';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate } from 'react-router';
import { useImportJobs } from '../../api/queries';
import type { ImportJob } from '../../api/types';
import { ErrorAlert, PageLoader } from '../../components/QueryState';
import { formatDateTime } from '../../lib/format';
import { ExampleProjectsCard } from './ExampleProjectsCard';
import { ServerMigrationsList } from './ServerMigrations';

/** The trackers BuggyWuggy can import from, now or later. */
const SOURCES = [
  { kind: 'bugzilla', available: true, url: '' },
  { kind: 'forgejo', available: true, url: 'https://codeberg.org' },
  { kind: 'github', available: true, url: 'https://github.com' },
  { kind: 'gitlab', available: true, url: 'https://gitlab.com' },
  { kind: 'jira', available: true, url: 'https://your-site.atlassian.net' },
  { kind: 'mantis', available: true, url: '' },
  { kind: 'redmine', available: true, url: '' },
  { kind: 'trac', available: true, url: '' },
] as const;

const STATUS_COLOR: Record<ImportJob['status'], string> = {
  RUNNING: 'blue',
  SUCCEEDED: 'green',
  FAILED: 'red',
  CANCELLED: 'gray',
  INTERRUPTED: 'orange',
};

export function ImportStatusBadge({ status }: { status: ImportJob['status'] }) {
  const { t } = useTranslation();
  return <Badge color={STATUS_COLOR[status]}>{t(`admin.importer.status.${status}`)}</Badge>;
}

/** What a job imports: its source path, or "Update references" for that job of a server migration. */
export function jobSource(job: ImportJob, t: (key: string) => string): string {
  return job.sourcePath === '*' ? t('admin.importer.migration.relink') : job.sourcePath;
}

export function ImportProgress({ job }: { job: ImportJob }) {
  const { issuesDone, issuesTotal } = job.counters;
  const value = issuesTotal ? Math.round((issuesDone / issuesTotal) * 100) : job.status === 'RUNNING' ? 0 : 100;
  return <Progress value={value} animated={job.status === 'RUNNING'} size="sm" />;
}

/**
 * One line per running import, shown above every administration page: imports run in the
 * background, and may wait a long time for the rate limit of the source.
 */
export function ImportStatusLine() {
  const { t, i18n } = useTranslation();
  const running = (useImportJobs().data ?? []).filter((j) => j.status === 'RUNNING');
  if (running.length === 0) return null;
  return (
    <Stack gap={4}>
      {running.map((job) => (
        <Alert key={job.id} color={job.waitingUntil ? 'orange' : 'blue'} p="xs">
          <Group justify="space-between" wrap="nowrap" gap="sm">
            <Text size="sm" lineClamp={1}>
              {t('admin.importer.statusLine.running', {
                source: jobSource(job, t),
                done: job.counters.issuesDone,
                total: job.counters.issuesTotal,
              })}
              {job.statusText && ` · ${job.statusText}`}
              {job.waitingUntil &&
                ` ${t('admin.importer.statusLine.waitingUntil', { time: formatDateTime(job.waitingUntil, i18n.language) })}`}
            </Text>
            <Anchor component={Link} to={`/admin/import/jobs/${job.id}`} size="sm" style={{ flexShrink: 0 }}>
              {t('admin.importer.statusLine.open')}
            </Anchor>
          </Group>
        </Alert>
      ))}
    </Stack>
  );
}

export function ImportPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  return (
    <Stack gap="xl">
      <Stack>
        <Text c="dimmed">
          {t('admin.importer.intro')}{' '}
          {/* The administrator guide, in a tab of its own like the Help menu's pages. */}
          <Anchor href="/help/admin-guide#importing-from-other-trackers" target="_blank" rel="noopener">
            {t('admin.importer.help')}
          </Anchor>
        </Text>
        <SimpleGrid cols={{ base: 1, sm: 2, md: 3 }}>
          {SOURCES.map((s) => (
            <Card key={s.kind} withBorder padding="md">
              <Stack gap="xs" h="100%">
                <Group justify="space-between">
                  <Text fw={600}>{t(`admin.importer.source.${s.kind}.name`)}</Text>
                  {!s.available && <Badge variant="light">{t('admin.importer.comingLater')}</Badge>}
                </Group>
                <Text size="sm" c="dimmed" style={{ flex: 1 }}>
                  {t(`admin.importer.source.${s.kind}.description`)}
                </Text>
                {s.url && (
                  <Text size="xs" c="dimmed">
                    {t('admin.importer.defaultUrl', { url: s.url })}
                  </Text>
                )}
                <Button
                  variant={s.available ? 'filled' : 'default'}
                  disabled={!s.available}
                  onClick={() => navigate(`/admin/import/${s.kind}`)}
                >
                  {t('admin.importer.start')}
                </Button>
              </Stack>
            </Card>
          ))}
        </SimpleGrid>
      </Stack>
      <ServerMigrationsList />
      <ImportJobs />
      <ExampleProjectsCard />
    </Stack>
  );
}

function ImportJobs() {
  const { t, i18n } = useTranslation();
  const jobs = useImportJobs();
  if (jobs.isPending) return <PageLoader />;
  if (jobs.isError) return <ErrorAlert error={jobs.error} />;
  return (
    <Stack>
      <Title order={4}>{t('admin.importer.history')}</Title>
      {jobs.data.length === 0 ? (
        <Text c="dimmed" size="sm">
          {t('admin.importer.noJobs')}
        </Text>
      ) : (
        <Table.ScrollContainer minWidth={700}>
          <Table striped>
            <Table.Thead>
              <Table.Tr>
                <Table.Th>{t('admin.importer.started')}</Table.Th>
                <Table.Th>{t('admin.importer.sourceColumn')}</Table.Th>
                <Table.Th>{t('admin.importer.project')}</Table.Th>
                <Table.Th>{t('admin.importer.statusColumn')}</Table.Th>
                <Table.Th w="20%">{t('admin.importer.progress')}</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {jobs.data.map((job) => (
                <Table.Tr key={job.id}>
                  <Table.Td>
                    <Anchor component={Link} to={`/admin/import/jobs/${job.id}`} size="sm">
                      {formatDateTime(job.createdAt, i18n.language)}
                    </Anchor>
                  </Table.Td>
                  <Table.Td>
                    <Text size="sm">{jobSource(job, t)}</Text>
                    <Text size="xs" c="dimmed">
                      {job.baseUrl}
                    </Text>
                  </Table.Td>
                  <Table.Td>
                    {job.projectKey ? (
                      <Anchor component={Link} to={`/projects/${job.projectKey}`} size="sm">
                        {job.projectName}
                      </Anchor>
                    ) : (
                      '—'
                    )}
                  </Table.Td>
                  <Table.Td>
                    <ImportStatusBadge status={job.status} />
                  </Table.Td>
                  <Table.Td>
                    <ImportProgress job={job} />
                    <Text size="xs" c="dimmed">
                      {t('admin.importer.issueCount', {
                        done: job.counters.issuesDone,
                        total: job.counters.issuesTotal,
                      })}
                    </Text>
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
