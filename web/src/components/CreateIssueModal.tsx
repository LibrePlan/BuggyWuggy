// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Button, Group, Modal, Paper, Select, Stack, Text, TextInput } from '@mantine/core';
import { useForm } from '@mantine/form';
import { useMutation, useQueries, useQueryClient } from '@tanstack/react-query';
import { useEffect, useMemo, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import { post } from '../api/client';
import {
  keys,
  processRoleMembersQuery,
  useIssueTypes,
  useMyself,
  usePriorities,
  useProcessDefinition,
  useProcessDefinitions,
  useProject,
  useProjectPermissions,
  useTestCases,
} from '../api/queries';
import type { CreateIssueRequest, GroupRef, IssueResponse, UserRef } from '../api/types';
import { fieldErrorMap } from '../lib/apiError';
import { childTypes, EPIC, STANDARD, topLevelTypes } from '../lib/issueTypes';
import {
  ComponentsSelect,
  DueDateInput,
  IssueTypeSelect,
  LabelsInput,
  PrioritySelect,
  VersionsSelect,
  toIds,
} from './IssueFormFields';
import { IssuePicker } from './IssuePicker';
import { MarkdownEditor } from './MarkdownEditor';
import { GroupPicker } from './GroupPicker';
import { UserPicker } from './UserPicker';
import { RoleAssignee, roleNeedsChoice } from './processes/RoleAssignee';

interface Props {
  projectKey: string;
  /** When given, the new issue becomes a child of this issue (a sub-task, or an issue in an epic). */
  parent?: { key: string; hierarchyLevel: number };
  opened: boolean;
  onClose: () => void;
  onCreated?: (issue: IssueResponse) => void;
}

interface Values {
  issueTypeId: string | null;
  /** The epic of a new story, feature, task or bug at the top level (docs/plan-issue-hierarchy-edit.md). */
  epic: string;
  summary: string;
  description: string;
  priorityId: string | null;
  assignee: UserRef | null;
  assigneeGroup: GroupRef | null;
  labels: string[];
  componentIds: string[];
  fixVersionIds: string[];
  dueDate: string;
  testCaseId: string | null;
  processDefinitionId: string | null;
  /** Who does the steps chosen at the start, by definition step id. */
  processAssignees: Record<number, { user: UserRef | null; group: GroupRef | null }>;
}

export function CreateIssueModal({ projectKey, parent, opened, onClose, onCreated }: Props) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const allTypes = useIssueTypes().data;
  const priorities = usePriorities().data;
  const permissions = useProjectPermissions(projectKey).data;
  const canAssign = permissions?.has('ASSIGN_ISSUE') ?? false;
  // Only someone who may be assigned issues in this project can be the default assignee.
  const assignableMyself = permissions?.has('ASSIGNABLE_USER') ?? false;
  const myself = useMyself().data;
  // The assignee is filled in once per opening, so clearing it is not undone.
  const assigneeDefaulted = useRef(false);

  const types = useMemo(
    () => (allTypes ? (parent ? childTypes(allTypes, parent.hierarchyLevel) : topLevelTypes(allTypes)) : []),
    [allTypes, parent],
  );

  // Tests (docs/plan-test-runs.md): type Test needs a test case; without any, it cannot be chosen.
  const testCases = useTestCases(projectKey, false, opened).data;
  const testType = types.find((type) => type.icon === 'test');
  const testTypeId = testType ? String(testType.id) : null;
  // Processes (docs/plan-processes.md): type Process needs a definition; without any, it cannot be chosen.
  const definitions = useProcessDefinitions(projectKey, false, opened).data;
  const processType = types.find((type) => type.icon === 'process');
  const processTypeId = processType ? String(processType.id) : null;
  const unavailable = useMemo(() => {
    const map = new Map<number, string>();
    if (testType && testCases && testCases.length === 0) map.set(testType.id, t('tests.noTestCasesYet'));
    if (processType && definitions && definitions.length === 0) map.set(processType.id, t('process.noDefinitionsYet'));
    return map.size > 0 ? map : undefined;
  }, [testType, testCases, processType, definitions, t]);

  const form = useForm<Values>({
    initialValues: {
      issueTypeId: null,
      epic: '',
      summary: '',
      description: '',
      priorityId: null,
      assignee: null,
      assigneeGroup: null,
      labels: [],
      componentIds: [],
      fixVersionIds: [],
      dueDate: '',
      testCaseId: null,
      processDefinitionId: null,
      processAssignees: {},
    },
    validate: {
      issueTypeId: (v) => (v ? null : t('validation.required')),
      testCaseId: (v, values) => (values.issueTypeId === testTypeId && !v ? t('validation.required') : null),
      processDefinitionId: (v, values) =>
        values.issueTypeId === processTypeId && !v ? t('validation.required') : null,
      summary: (v) => (v.trim() ? null : t('validation.required')),
    },
  });

  // Defaults once the lookups are there: a "Task"-like type and the default priority.
  useEffect(() => {
    if (!opened) return;
    if (!form.values.issueTypeId && types.length > 0) {
      const preferred = types.find((type) => type.icon === 'task') ?? types[0]!;
      form.setFieldValue('issueTypeId', String(preferred.id));
    }
    if (!form.values.priorityId && priorities) {
      const preferred = priorities.find((p) => p.isDefault);
      if (preferred) form.setFieldValue('priorityId', String(preferred.id));
    }
    // The person creating the issue; it can be changed or cleared (then the project's default
    // assignee rules decide).
    if (!assigneeDefaulted.current && canAssign && assignableMyself && myself) {
      assigneeDefaulted.current = true;
      form.setFieldValue('assignee', { id: myself.id, username: myself.username, displayName: myself.displayName });
    }
  }, [opened, types, priorities, canAssign, assignableMyself, myself]);

  const create = useMutation({
    mutationFn: (request: CreateIssueRequest) => post<IssueResponse>('/api/v1/issues', request),
    onSuccess: (issue) => {
      void queryClient.invalidateQueries({ queryKey: keys.project(projectKey) });
      if (parent) void queryClient.invalidateQueries({ queryKey: keys.issue(parent.key) });
      close();
      onCreated?.(issue);
    },
    onError: (e) => form.setErrors(fieldErrorMap(e)),
  });

  function close() {
    form.reset();
    assigneeDefaulted.current = false;
    create.reset();
    onClose();
  }

  const isProcess = !!processTypeId && form.values.issueTypeId === processTypeId;
  const project = useProject(projectKey).data;
  const chosenType = allTypes?.find((x) => String(x.id) === form.values.issueTypeId);
  const isStandard = chosenType?.hierarchyLevel === STANDARD && !isProcess && form.values.issueTypeId !== testTypeId;
  const epicTypeIds = (allTypes ?? []).filter((x) => x.hierarchyLevel === EPIC).map((x) => x.id);
  const definition = useProcessDefinition(
    projectKey,
    isProcess && form.values.processDefinitionId ? Number(form.values.processDefinitionId) : null,
  ).data;
  const roleSteps = (definition?.steps ?? []).filter((s) => s.assigneeKind === 'ROLE' && s.role);
  const roleIds = [...new Set(roleSteps.map((s) => s.role!.id))];
  const roleMembers = useQueries({ queries: roleIds.map((id) => processRoleMembersQuery(projectKey, id)) });
  const membersOf = (roleId: number) => roleMembers[roleIds.indexOf(roleId)]?.data;
  // Chosen at the start, and role steps whose role has several members or none.
  const chosenSteps = (definition?.steps ?? []).filter(
    (s) => s.assigneeKind === 'CHOSEN_AT_START' || (s.role && roleNeedsChoice(membersOf(s.role.id))),
  );
  const askedSteps = (definition?.steps ?? []).filter(
    (s) => s.assigneeKind === 'CHOSEN_AT_START' || s.assigneeKind === 'ROLE',
  );

  function submit(v: Values) {
    if (isProcess && chosenSteps.some((s) => !v.processAssignees[s.id]?.user && !v.processAssignees[s.id]?.group)) {
      form.setFieldError('processAssignees', t('process.chooseAssignees'));
      return;
    }
    create.mutate({
      project: projectKey,
      parent: parent?.key ?? (isStandard && v.epic.trim() ? v.epic.trim().toUpperCase() : undefined),
      issueTypeId: Number(v.issueTypeId),
      summary: v.summary.trim(),
      description: v.description.trim() || undefined,
      priorityId: v.priorityId ? Number(v.priorityId) : undefined,
      assigneeId: v.assignee?.id,
      assigneeGroupId: v.assigneeGroup?.id,
      labels: v.labels,
      componentIds: toIds(v.componentIds),
      fixVersionIds: toIds(v.fixVersionIds),
      dueDate: v.dueDate || undefined,
      testCaseId: v.issueTypeId === testTypeId && v.testCaseId ? Number(v.testCaseId) : undefined,
      processDefinitionId: isProcess && v.processDefinitionId ? Number(v.processDefinitionId) : undefined,
      processAssignees: isProcess
        ? chosenSteps.map((s) => ({
            definitionStepId: s.id,
            userId: v.processAssignees[s.id]?.user?.id,
            groupId: v.processAssignees[s.id]?.user ? undefined : v.processAssignees[s.id]?.group?.id,
          }))
        : undefined,
    });
  }

  const title = parent ? t('issue.createChild', { parent: parent.key }) : t('issue.create');

  return (
    <Modal opened={opened} onClose={close} title={title} size="70rem">
      <form onSubmit={form.onSubmit(submit)}>
        <Stack>
          {create.isError && Object.keys(fieldErrorMap(create.error)).length === 0 && (
            <Alert color="red">{create.error.message}</Alert>
          )}
          <IssueTypeSelect
            types={types}
            value={form.values.issueTypeId}
            onChange={(v) => form.setFieldValue('issueTypeId', v)}
            error={form.errors.issueTypeId}
            unavailable={unavailable}
          />
          {!parent && isStandard && project && (
            <IssuePicker
              label={t('issue.hierarchy.epic')}
              placeholder={t('issue.hierarchy.epicPlaceholder')}
              value={form.values.epic}
              onChange={(v) => form.setFieldValue('epic', v)}
              scope={{ projectIds: [project.id], issueTypeIds: epicTypeIds }}
              autoFocus={false}
            />
          )}
          {testTypeId && form.values.issueTypeId === testTypeId && (
            <Select
              label={t('tests.testCase')}
              description={t('tests.testCaseHelp')}
              required
              searchable
              data={(testCases ?? []).map((tc) => ({ value: String(tc.id), label: tc.name }))}
              value={form.values.testCaseId}
              error={form.errors.testCaseId}
              onChange={(id) => {
                const previous = (testCases ?? []).find((tc) => String(tc.id) === form.values.testCaseId);
                const chosen = (testCases ?? []).find((tc) => String(tc.id) === id);
                form.setFieldValue('testCaseId', id);
                // Prefill the summary, unless the user wrote their own.
                const summary = form.values.summary.trim();
                if (chosen && (!summary || (previous && summary === t('tests.runSummary', { name: previous.name })))) {
                  form.setFieldValue('summary', t('tests.runSummary', { name: chosen.name }));
                }
              }}
            />
          )}
          {isProcess && (
            <Select
              label={t('process.field')}
              description={t('process.fieldHelp')}
              required
              searchable
              data={(definitions ?? []).map((d) => ({ value: String(d.id), label: d.name }))}
              value={form.values.processDefinitionId}
              error={form.errors.processDefinitionId}
              onChange={(id) => {
                const previous = (definitions ?? []).find((d) => String(d.id) === form.values.processDefinitionId);
                const chosen = (definitions ?? []).find((d) => String(d.id) === id);
                form.setFieldValue('processDefinitionId', id);
                form.setFieldValue('processAssignees', {});
                const summary = form.values.summary.trim();
                if (chosen && (!summary || (previous && summary === previous.name))) {
                  form.setFieldValue('summary', chosen.name);
                }
              }}
            />
          )}
          {isProcess && askedSteps.length > 0 && (
            <Paper withBorder p="sm">
              <Stack gap="xs">
                <Text size="sm" fw={600}>
                  {t('process.chosenAtStart')}
                </Text>
                {form.errors.processAssignees && (
                  <Text size="xs" c="red">
                    {form.errors.processAssignees}
                  </Text>
                )}
                {askedSteps.map((s) => {
                  const current = form.values.processAssignees[s.id] ?? { user: null, group: null };
                  const set = (next: { user: UserRef | null; group: GroupRef | null }) =>
                    form.setFieldValue('processAssignees', { ...form.values.processAssignees, [s.id]: next });
                  if (s.role) {
                    return (
                      <RoleAssignee
                        key={s.id}
                        projectKey={projectKey}
                        label={s.summary}
                        members={membersOf(s.role.id)}
                        value={current}
                        onChange={set}
                      />
                    );
                  }
                  return (
                    <Group key={s.id} grow align="flex-end">
                      <UserPicker
                        label={s.summary}
                        projectKey={projectKey}
                        allowUnassigned={false}
                        placeholder={t('process.user')}
                        value={current.user}
                        onChange={(user) => set({ user, group: user ? null : current.group })}
                      />
                      <GroupPicker
                        aria-label={t('process.groupFor', { step: s.summary })}
                        projectKey={projectKey}
                        placeholder={t('process.group')}
                        value={current.group}
                        onChange={(group) => set({ user: group ? null : current.user, group })}
                      />
                    </Group>
                  );
                })}
              </Stack>
            </Paper>
          )}
          <TextInput label={t('issue.summary')} required data-autofocus maxLength={255} {...form.getInputProps('summary')} />
          <MarkdownEditor label={t('issue.description')} minRows={6} maxRows={20} {...form.getInputProps('description')} />
          <PrioritySelect value={form.values.priorityId} onChange={(v) => form.setFieldValue('priorityId', v)} />
          {canAssign && (
            <UserPicker
              label={t('issue.assignee')}
              projectKey={projectKey}
              value={form.values.assignee}
              onChange={(u) => form.setFieldValue('assignee', u)}
            />
          )}
          {canAssign && (
            <GroupPicker
              label={t('issue.assigneeGroup')}
              description={t('queue.createHelp')}
              projectKey={projectKey}
              value={form.values.assigneeGroup}
              onChange={(g) => {
                form.setFieldValue('assigneeGroup', g);
                // For a group, the issue goes into its queue: nobody has taken it yet.
                if (g) form.setFieldValue('assignee', null);
              }}
            />
          )}
          <LabelsInput value={form.values.labels} onChange={(v) => form.setFieldValue('labels', v)} />
          <ComponentsSelect
            projectKey={projectKey}
            value={form.values.componentIds}
            onChange={(v) => form.setFieldValue('componentIds', v)}
          />
          <VersionsSelect
            projectKey={projectKey}
            label={t('issue.fixVersions')}
            value={form.values.fixVersionIds}
            onChange={(v) => form.setFieldValue('fixVersionIds', v)}
          />
          <DueDateInput value={form.values.dueDate} onChange={(v) => form.setFieldValue('dueDate', v)} />
          <Group justify="flex-end">
            <Button variant="default" onClick={close}>
              {t('common.cancel')}
            </Button>
            <Button type="submit" loading={create.isPending}>
              {t('common.create')}
            </Button>
          </Group>
        </Stack>
      </form>
    </Modal>
  );
}
