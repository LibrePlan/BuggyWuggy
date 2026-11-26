// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import type { components } from '../api/schema';

export type IssueQuery = components['schemas']['IssueQuery'];
export type SortField = NonNullable<IssueQuery['sort']>;
export type SortDirection = NonNullable<IssueQuery['direction']>;

export const SORT_FIELDS: SortField[] = ['RELEVANCE', 'UPDATED', 'CREATED', 'KEY', 'PRIORITY', 'STATUS', 'DUE_DATE', 'URGENCY'];
const RESOLUTIONS = ['UNRESOLVED', 'RESOLVED'] as const;
const USER_VALUE = /^(me|none|\d{1,18})$/;
const GROUP_VALUE = /^(mine|none|\d{1,18})$/;
const DATE = /^\d{4}-\d{2}-\d{2}$/;

type IdListKey = 'projectIds' | 'issueTypeIds' | 'statusIds' | 'priorityIds' | 'testCaseIds';
export type TestOutcome = NonNullable<IssueQuery['testOutcomes']>[number];
export const TEST_OUTCOMES: TestOutcome[] = ['INCOMPLETE', 'PASSED', 'FAILED'];
export type StepState = NonNullable<IssueQuery['processStepStates']>[number];
export const STEP_STATES: StepState[] = ['WAITING', 'ACTIVE', 'ESCALATED', 'DONE', 'SKIPPED'];
type StringListKey = 'assignees' | 'reporters' | 'labels' | 'assigneeGroups';
type DateKey = 'createdFrom' | 'createdTo' | 'updatedFrom' | 'updatedTo';

/** URL parameter names, short and readable: /issues?project=3&status=1,2&assignee=me */
const ID_PARAMS: [IdListKey, string][] = [
  ['projectIds', 'project'],
  ['issueTypeIds', 'type'],
  ['statusIds', 'status'],
  ['priorityIds', 'priority'],
  ['testCaseIds', 'testCase'],
];
const STRING_PARAMS: [StringListKey, string][] = [
  ['assignees', 'assignee'],
  ['reporters', 'reporter'],
  ['labels', 'label'],
  ['assigneeGroups', 'group'],
];
const DATE_PARAMS: DateKey[] = ['createdFrom', 'createdTo', 'updatedFrom', 'updatedTo'];

/** Reads a query from URL parameters, ignoring anything invalid. */
export function paramsToQuery(params: URLSearchParams): IssueQuery {
  const query: IssueQuery = {};
  const text = params.get('q')?.trim();
  if (text) query.text = text;
  for (const [key, name] of ID_PARAMS) {
    const ids = list(params.get(name))
      .filter((v) => /^\d{1,18}$/.test(v))
      .map(Number);
    if (ids.length) query[key] = ids;
  }
  for (const [key, name] of STRING_PARAMS) {
    const valid = key === 'assigneeGroups' ? GROUP_VALUE : key === 'labels' ? /./ : USER_VALUE;
    const values = list(params.get(name)).filter((v) => valid.test(v));
    if (values.length) query[key] = values;
  }
  const outcomes = list(params.get('testOutcome'))
    .map((v) => v.toUpperCase())
    .filter((v): v is TestOutcome => TEST_OUTCOMES.includes(v as TestOutcome));
  if (outcomes.length) query.testOutcomes = outcomes;
  const stepStates = list(params.get('stepState'))
    .map((v) => v.toUpperCase())
    .filter((v): v is StepState => STEP_STATES.includes(v as StepState));
  if (stepStates.length) query.processStepStates = stepStates;
  const resolution = params.get('resolution')?.toUpperCase();
  if (RESOLUTIONS.includes(resolution as (typeof RESOLUTIONS)[number])) {
    query.resolution = resolution as IssueQuery['resolution'];
  }
  for (const key of DATE_PARAMS) {
    const value = params.get(key);
    if (value && DATE.test(value)) query[key] = value;
  }
  const sort = params.get('sort')?.toUpperCase();
  if (SORT_FIELDS.includes(sort as SortField)) query.sort = sort as SortField;
  const dir = params.get('dir')?.toUpperCase();
  if (dir === 'ASC' || dir === 'DESC') query.direction = dir;
  return query;
}

/** Writes a query as URL parameters; the inverse of {@link paramsToQuery}. */
export function queryToParams(query: IssueQuery): URLSearchParams {
  const params = new URLSearchParams();
  if (query.text?.trim()) params.set('q', query.text.trim());
  for (const [key, name] of ID_PARAMS) {
    if (query[key]?.length) params.set(name, query[key]!.join(','));
  }
  for (const [key, name] of STRING_PARAMS) {
    if (query[key]?.length) params.set(name, query[key]!.join(','));
  }
  if (query.testOutcomes?.length) params.set('testOutcome', query.testOutcomes.join(',').toLowerCase());
  if (query.processStepStates?.length) params.set('stepState', query.processStepStates.join(',').toLowerCase());
  if (query.resolution) params.set('resolution', query.resolution.toLowerCase());
  for (const key of DATE_PARAMS) {
    if (query[key]) params.set(key, query[key]!);
  }
  if (query.sort) params.set('sort', query.sort.toLowerCase());
  if (query.direction) params.set('dir', query.direction.toLowerCase());
  return params;
}

/** Removes empty conditions and sorts lists, so equal queries compare equal. */
export function normalizeQuery(query: IssueQuery): IssueQuery {
  return paramsToQuery(queryToParams(sortLists(query)));
}

export function sameQuery(a: IssueQuery, b: IssueQuery): boolean {
  return queryToParams(normalizeQuery(a)).toString() === queryToParams(normalizeQuery(b)).toString();
}

/** My issues: unresolved and assigned to me (the Issues link at the top). */
export const MY_ISSUES: IssueQuery = { assignees: ['me'], resolution: 'UNRESOLVED' };

/** Unresolved issues waiting in the queue of one of my groups: nobody has taken them yet. */
export const WAITING_IN_MY_GROUPS: IssueQuery = { assigneeGroups: ['mine'], assignees: ['none'], resolution: 'UNRESOLVED' };

/** Whether the query has any condition (sorting does not count). */
export function hasConditions(query: IssueQuery): boolean {
  const { sort: _sort, direction: _direction, ...conditions } = normalizeQuery(query);
  return Object.keys(conditions).length > 0;
}

function sortLists(query: IssueQuery): IssueQuery {
  const copy: IssueQuery = { ...query };
  for (const [key] of ID_PARAMS) if (copy[key]) copy[key] = [...copy[key]!].sort((x, y) => x - y);
  for (const [key] of STRING_PARAMS) if (copy[key]) copy[key] = [...new Set(copy[key])].sort();
  return copy;
}

function list(value: string | null): string[] {
  return value ? value.split(',').map((v) => v.trim()).filter(Boolean) : [];
}
