// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Button, Checkbox, Group, Modal, Radio, Select, SimpleGrid, Stack, Text, TextInput } from '@mantine/core';
import { useMutation } from '@tanstack/react-query';
import { type ReactNode, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { download, type Query, seg } from '../../api/client';
import { useVersions } from '../../api/queries';
import type { UserRef } from '../../api/types';
import type { IssueQuery } from '../../lib/issueQuery';
import { AnyUserPicker } from '../EntityPickers';
import { HelpHint } from '../HelpHint';
import { ErrorAlert } from '../QueryState';

export type ReportFormat = 'PDF' | 'ODT';

/** Where the help on reports is (user guide). */
const HELP = 'exporting-and-printing';

/**
 * The dialog of every export: the options of the report, the format (PDF or ODT) and, for PDF,
 * PDF/A for archiving. {@code blocked}: why the report cannot be made now (the download button
 * is disabled with a "?").
 */
export function ExportModal({
  opened,
  onClose,
  title,
  children,
  blocked,
  run,
}: {
  opened: boolean;
  onClose: () => void;
  title: string;
  children?: ReactNode;
  blocked?: string | null;
  run: (format: ReportFormat, pdfa: boolean) => Promise<void>;
}) {
  const { t } = useTranslation();
  const [format, setFormat] = useState<ReportFormat>('PDF');
  const [pdfa, setPdfa] = useState(false);
  const make = useMutation({ mutationFn: () => run(format, format === 'PDF' && pdfa), onSuccess: onClose });
  return (
    <Modal opened={opened} onClose={onClose} title={title} size="lg">
      <Stack>
        {children}
        <Radio.Group label={t('report.format')} value={format} onChange={(v) => setFormat(v as ReportFormat)}>
          <Group mt={4}>
            <Radio value="PDF" label={t('report.pdf')} />
            <Radio value="ODT" label={t('report.odt')} />
          </Group>
        </Radio.Group>
        <Group gap={4}>
          <Checkbox
            label={t('report.pdfa')}
            disabled={format !== 'PDF'}
            checked={format === 'PDF' && pdfa}
            onChange={(e) => setPdfa(e.currentTarget.checked)}
          />
          <HelpHint label={format === 'PDF' ? t('report.pdfaHelp') : t('report.pdfaOnlyPdf')} />
        </Group>
        {make.isError && <ErrorAlert error={make.error} />}
        <Group justify="space-between">
          <HelpHint anchor={HELP} label={t('report.help')} />
          <Group gap={4}>
            <Button variant="default" onClick={onClose}>
              {t('common.cancel')}
            </Button>
            <Button disabled={!!blocked} loading={make.isPending} onClick={() => make.mutate()}>
              {t('report.download')}
            </Button>
            {blocked && <HelpHint label={blocked} />}
          </Group>
        </Group>
      </Stack>
    </Modal>
  );
}

const q = (format: ReportFormat, pdfa: boolean, more: Query = {}): Query => ({ format, pdfa: pdfa || undefined, ...more });

/** 1. The blank test script of a test case. */
export function TestScriptExport({
  projectKey,
  testCase,
  onClose,
}: {
  projectKey: string;
  testCase: { id: number; name: string };
  onClose: () => void;
}) {
  const { t } = useTranslation();
  return (
    <ExportModal
      opened
      onClose={onClose}
      title={t('report.script.title', { name: testCase.name })}
      run={(format, pdfa) =>
        download(`/api/v1/projects/${seg(projectKey)}/test-cases/${testCase.id}/report`, { query: q(format, pdfa) })
      }
    >
      <Text size="sm">{t('report.script.intro')}</Text>
    </ExportModal>
  );
}

/** 2 and 5. An issue; a test run gets its test report, or the issue report. */
export function IssueExport({ issueKey, testRun, onClose }: { issueKey: string; testRun: boolean; onClose: () => void }) {
  const { t } = useTranslation();
  const [kind, setKind] = useState<'test' | 'issue'>(testRun ? 'test' : 'issue');
  const [history, setHistory] = useState(false);
  return (
    <ExportModal
      opened
      onClose={onClose}
      title={t('report.issue.title', { key: issueKey })}
      run={(format, pdfa) =>
        download(`/api/v1/issues/${seg(issueKey)}/report`, {
          query: q(format, pdfa, { kind, history: kind === 'issue' && history ? true : undefined }),
        })
      }
    >
      {testRun && (
        <Radio.Group value={kind} onChange={(v) => setKind(v as 'test' | 'issue')}>
          <Stack gap="xs">
            <Radio value="test" label={t('report.issue.test')} description={t('report.issue.testHelp')} />
            <Radio value="issue" label={t('report.issue.issue')} description={t('report.issue.issueHelp')} />
          </Stack>
        </Radio.Group>
      )}
      {!testRun && <Text size="sm">{t('report.issue.issueHelp')}</Text>}
      <Group gap={4}>
        <Checkbox
          label={t('report.issue.history')}
          disabled={kind !== 'issue'}
          checked={kind === 'issue' && history}
          onChange={(e) => setHistory(e.currentTarget.checked)}
        />
        {kind !== 'issue' && <HelpHint label={t('report.issue.historyOnlyIssue')} />}
      </Group>
    </ExportModal>
  );
}

function VersionSelect({
  projectKey,
  value,
  onChange,
  label,
  required = false,
}: {
  projectKey: string;
  value: string | null;
  onChange: (v: string | null) => void;
  label: string;
  required?: boolean;
}) {
  const { t } = useTranslation();
  const versions = useVersions(projectKey).data ?? [];
  return (
    <Select
      label={label}
      required={required}
      clearable={!required}
      placeholder={required ? undefined : t('report.allVersions')}
      data={versions.map((v) => ({ value: String(v.id), label: v.name }))}
      value={value}
      onChange={onChange}
      nothingFoundMessage={t('report.noVersions')}
    />
  );
}

/** 3. The test runs of a project, optionally of one fix version or one process. */
export function TestOverviewExport({ projectKey, onClose }: { projectKey: string; onClose: () => void }) {
  const { t } = useTranslation();
  const [version, setVersion] = useState<string | null>(null);
  const [process, setProcess] = useState('');
  return (
    <ExportModal
      opened
      onClose={onClose}
      title={t('report.overview.title')}
      run={(format, pdfa) =>
        download(`/api/v1/projects/${seg(projectKey)}/reports/tests`, {
          query: q(format, pdfa, { version, process: process.trim() || undefined }),
        })
      }
    >
      <Text size="sm">{t('report.overview.intro')}</Text>
      <VersionSelect projectKey={projectKey} value={version} onChange={setVersion} label={t('report.overview.version')} />
      <TextInput
        label={t('report.overview.process')}
        description={t('report.overview.processHelp')}
        placeholder={`${projectKey}-12`}
        value={process}
        onChange={(e) => setProcess(e.currentTarget.value.toUpperCase())}
      />
    </ExportModal>
  );
}

export const LIST_COLUMNS = [
  'KEY',
  'TYPE',
  'SUMMARY',
  'PROJECT',
  'STATUS',
  'PRIORITY',
  'RESOLUTION',
  'ASSIGNEE',
  'CREATED',
  'UPDATED',
  'URGENCY',
] as const;
type ListColumn = (typeof LIST_COLUMNS)[number];
const DEFAULT_COLUMNS: ListColumn[] = ['KEY', 'SUMMARY', 'PROJECT', 'STATUS', 'PRIORITY', 'ASSIGNEE', 'UPDATED'];

/** 4. The issues of the current search, with columns to choose. */
export function IssueListExport({
  query,
  total,
  maxIssues,
  title: initialTitle,
  filterText,
  onClose,
}: {
  query: IssueQuery;
  total: number;
  maxIssues: number | undefined;
  title?: string;
  filterText?: string;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const [columns, setColumns] = useState<ListColumn[]>(DEFAULT_COLUMNS);
  const [title, setTitle] = useState(initialTitle ?? '');
  const tooMany = maxIssues !== undefined && total > maxIssues;
  return (
    <ExportModal
      opened
      onClose={onClose}
      title={t('report.list.title')}
      blocked={
        tooMany
          ? t('report.list.tooMany', { total, max: maxIssues })
          : columns.length === 0
            ? t('report.list.noColumns')
            : null
      }
      run={(format, pdfa) =>
        download('/api/v1/issues/search/report', {
          query: q(format, pdfa),
          body: { query, columns, title: title.trim() || null, filterText: filterText || null },
        })
      }
    >
      <Text size="sm">{t('report.list.count', { total })}</Text>
      <TextInput label={t('report.list.reportTitle')} placeholder={t('report.list.defaultTitle')} value={title}
        onChange={(e) => setTitle(e.currentTarget.value)} maxLength={200} />
      <Checkbox.Group label={t('report.list.columns')} value={columns} onChange={(v) => setColumns(v as ListColumn[])}>
        <SimpleGrid cols={{ base: 2, sm: 3 }} mt={4} spacing="xs">
          {LIST_COLUMNS.map((c) => (
            <Checkbox key={c} value={c} label={t(`report.column.${c}`)} />
          ))}
        </SimpleGrid>
      </Checkbox.Group>
    </ExportModal>
  );
}

function monthBounds(): [string, string] {
  const now = new Date();
  const first = new Date(now.getFullYear(), now.getMonth() - 1, 1);
  const last = new Date(now.getFullYear(), now.getMonth(), 0);
  const iso = (d: Date) =>
    `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  return [iso(first), iso(last)];
}

/** 6. The time booked in a period; costs only for budget managers. */
export function TimeExport({
  projectKey,
  budgetManager,
  onClose,
}: {
  projectKey: string;
  budgetManager: boolean;
  onClose: () => void;
}) {
  const { t } = useTranslation();
  const [lastMonthFrom, lastMonthTo] = monthBounds();
  const [from, setFrom] = useState(lastMonthFrom);
  const [to, setTo] = useState(lastMonthTo);
  const [person, setPerson] = useState<UserRef | null>(null);
  const [per, setPer] = useState<'DAY' | 'WEEK'>('WEEK');
  const [costs, setCosts] = useState(false);
  const invalid = !from || !to || to < from;
  return (
    <ExportModal
      opened
      onClose={onClose}
      title={t('report.time.title')}
      blocked={invalid ? t('report.time.periodInvalid') : null}
      run={(format, pdfa) =>
        download(`/api/v1/projects/${seg(projectKey)}/reports/time`, {
          query: q(format, pdfa, { from, to, user: person?.id, per, costs: costs || undefined }),
        })
      }
    >
      <Text size="sm">{t('report.time.intro')}</Text>
      <Group grow>
        <TextInput type="date" label={t('report.time.from')} value={from} onChange={(e) => setFrom(e.currentTarget.value)} />
        <TextInput type="date" label={t('report.time.to')} value={to} onChange={(e) => setTo(e.currentTarget.value)} />
      </Group>
      <AnyUserPicker
        label={t('report.time.person')}
        placeholder={t('report.time.everyone')}
        value={person}
        onChange={setPerson}
      />
      <Radio.Group label={t('report.time.per')} value={per} onChange={(v) => setPer(v as 'DAY' | 'WEEK')}>
        <Group mt={4}>
          <Radio value="WEEK" label={t('report.time.perWeek')} />
          <Radio value="DAY" label={t('report.time.perDay')} />
        </Group>
      </Radio.Group>
      <Group gap={4}>
        <Checkbox
          label={t('report.time.costs')}
          disabled={!budgetManager}
          checked={budgetManager && costs}
          onChange={(e) => setCosts(e.currentTarget.checked)}
        />
        {!budgetManager && <HelpHint anchor={HELP} label={t('report.time.costsOnlyManagers')} />}
      </Group>
    </ExportModal>
  );
}

/** 7. The release notes of a version. */
export function ReleaseNotesExport({ projectKey, onClose }: { projectKey: string; onClose: () => void }) {
  const { t } = useTranslation();
  const [version, setVersion] = useState<string | null>(null);
  const [onlyPublic, setOnlyPublic] = useState(true);
  const [descriptions, setDescriptions] = useState(false);
  return (
    <ExportModal
      opened
      onClose={onClose}
      title={t('report.notes.title')}
      blocked={version ? null : t('report.notes.chooseVersion')}
      run={(format, pdfa) =>
        download(`/api/v1/projects/${seg(projectKey)}/versions/${version}/release-notes`, {
          query: q(format, pdfa, { public: onlyPublic, descriptions: descriptions || undefined }),
        })
      }
    >
      <VersionSelect projectKey={projectKey} value={version} onChange={setVersion} label={t('report.notes.version')} required />
      <Checkbox
        label={t('report.notes.onlyPublic')}
        description={t('report.notes.onlyPublicHelp')}
        checked={onlyPublic}
        onChange={(e) => setOnlyPublic(e.currentTarget.checked)}
      />
      <Checkbox
        label={t('report.notes.descriptions')}
        checked={descriptions}
        onChange={(e) => setDescriptions(e.currentTarget.checked)}
      />
    </ExportModal>
  );
}
