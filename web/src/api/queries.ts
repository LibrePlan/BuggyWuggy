// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { ApiError } from '../lib/apiError';
import { get, post, seg } from './client';
import type { IssueQuery } from '../lib/issueQuery';
import type {
  ReportBranding,
  ReportLimits,
  SupportRequestStatus,
  StorageJobResponse,
  StorageStatus,
  BudgetResponse,
  CostRateResponse,
  IssueTimeResponse,
  TimeTrackingSettingsResponse,
  AiServerSettingsResponse,
  AiStatusResponse,
  HelpPage,
  SsoResponse,
  SsoIdentityResponse,
  BoardConfigResponse,
  LicenseCountry,
  LicenseQuote,
  DonationResponse,
  FeedbackStatus,
  BuildVersionResponse,
  LicenseStatus,
  BoardResponse,
  AttachmentResponse,
  AttachmentSettings,
  CommentResponse,
  FilterResponse,
  ExampleProjects,
  ImportJob,
  Migration,
  MigrationMapping,
  MigrationSummary,
  FailedMail,
  AccessResponse,
  AdminProjectRole,
  BackupStatus,
  ProcessRoleMembers,
  ProcessTemplate,
  ProjectRoleRef,
  GlobalPermissionResponse,
  PermissionScheme,
  PermissionSchemeSummary,
  AdminLanguageResponse,
  LanguageResponse,
  MailStatus,
  TemplateResponse,
  TemplateSummary,
  GroupPage,
  GroupRef,
  GroupResponse,
  RestrictionResponse,
  ProjectRef,
  TestCaseResponse,
  TestCaseSummary,
  ProcessDefinitionResponse,
  ProcessDefinitionSummary,
  ProcessView,
  TestRunResponse,
  TestStepResultResponse,
  ProjectRoleMembers,
  UserPage,
  UserResponse,
  SearchStatus,
  ComponentResponse,
  IssueLinkResponse,
  LinkTypeResponse,
  WatchersResponse,
  HistoryEntry,
  IssuePage,
  IssueResponse,
  IssueTypeResponse,
  HierarchyOptions,
  MoveOptions,
  MovePreview,
  MyselfResponse,
  PriorityResponse,
  ProjectPage,
  ProjectPermission,
  ProjectResponse,
  ResolutionResponse,
  TransitionResponse,
  UrgencyResponse,
  UserRef,
  VersionResponse,
  InboundMailStatus,
  MailSender,
} from './types';

/** Query keys, so mutations can invalidate exactly what they changed. */
export const keys = {
  setup: ['setup'] as const,
  myself: ['myself'] as const,
  projects: (query: string, page: number) => ['projects', query, page] as const,
  allProjects: ['projects'] as const,
  project: (key: string) => ['project', key] as const,
  projectPermissions: (key: string) => ['project', key, 'permissions'] as const,
  projectIssues: (key: string, page: number) => ['project', key, 'issues', page] as const,
  components: (key: string) => ['project', key, 'components'] as const,
  versions: (key: string) => ['project', key, 'versions'] as const,
  assignable: (key: string, query: string) => ['project', key, 'assignable', query] as const,
  assignableGroups: (key: string, query: string) => ['project', key, 'assignableGroups', query] as const,
  myGroups: ['myself', 'groups'] as const,
  issue: (key: string) => ['issue', key] as const,
  transitions: (key: string) => ['issue', key, 'transitions'] as const,
  history: (key: string) => ['issue', key, 'history'] as const,
  comments: (key: string) => ['issue', key, 'comments'] as const,
  links: (key: string) => ['issue', key, 'links'] as const,
  watchers: (key: string) => ['issue', key, 'watchers'] as const,
  attachments: (key: string) => ['issue', key, 'attachments'] as const,
  urgency: (key: string) => ['issue', key, 'urgency'] as const,
  moveOptions: (key: string) => ['issue', key, 'move'] as const,
  hierarchy: (key: string) => ['issue', key, 'hierarchy'] as const,
  movePreview: (key: string, project: string) => ['issue', key, 'move', project] as const,
  board: (key: string) => ['project', key, 'board'] as const,
  boardConfig: (key: string) => ['project', key, 'board', 'config'] as const,
  defaultBoard: ['admin', 'board'] as const,
  license: ['admin', 'license'] as const,
  donation: ['donation'] as const,
  feedback: ['feedback'] as const,
  support: ['support'] as const,
  version: ['version'] as const,
  budget: (key: string) => ['project', key, 'budget'] as const,
  costRates: (key: string) => ['project', key, 'budget', 'rates'] as const,
  issueTime: (key: string) => ['issue', key, 'time'] as const,
  restriction: (key: string) => ['issue', key, 'restriction'] as const,
  testSteps: (key: string) => ['issue', key, 'test-steps'] as const,
  testCases: (projectKey: string) => ['project', projectKey, 'test-cases'] as const,
  testCase: (projectKey: string, id: number) => ['project', projectKey, 'test-cases', id] as const,
  testStepResults: ['test-step-results'] as const,
  processDefinitions: (projectKey: string) => ['project', projectKey, 'process-definitions'] as const,
  processDefinition: (projectKey: string, id: number) => ['project', projectKey, 'process-definitions', id] as const,
  process: (issueKey: string) => ['issue', issueKey, 'process'] as const,
  timeTrackingSettings: ['admin', 'time-tracking'] as const,
  aiServerSettings: ['admin', 'ai'] as const,
  storageStatus: ['admin', 'storage'] as const,
  storageJob: (id: number) => ['admin', 'storage', 'job', id] as const,
  aiStatus: ['ai', 'status'] as const,
  sso: ['sso'] as const,
  help: (page: string, lang?: string) => ['help', page, lang ?? ''] as const,
  adminUserSso: (id: number) => ['admin', 'user', id, 'sso'] as const,
  projectRoles: (key: string) => ['project', key, 'roles'] as const,
  admin: ['admin'] as const,
  adminUsers: (query: string, page: number) => ['admin', 'users', query, page] as const,
  adminUser: (id: number) => ['admin', 'user', id] as const,
  adminGroups: (query: string, page: number) => ['admin', 'groups', query, page] as const,
  adminGroup: (id: number) => ['admin', 'group', id] as const,
  groupMembers: (id: number, page: number) => ['admin', 'group', id, 'members', page] as const,
  globalPermissions: ['admin', 'global-permissions'] as const,
  permissionSchemes: ['admin', 'permission-schemes'] as const,
  permissionScheme: (id: number) => ['admin', 'permission-schemes', id] as const,
  adminRoles: ['admin', 'project-roles'] as const,
  backupStatus: ['admin', 'backup'] as const,
  processTemplates: ['process-templates'] as const,
  projectRolesAll: ['project-roles'] as const,
  processRoleMembers: (projectKey: string, roleId: number) =>
    ['project', projectKey, 'process-roles', roleId] as const,
  accessCheck: (key: string, userId: number) => ['project', key, 'access', userId] as const,
  languages: ['languages'] as const,
  adminLanguages: ['admin', 'languages'] as const,
  mailStatus: ['admin', 'mail', 'status'] as const,
  inboundMail: ['admin', 'mail', 'inbound'] as const,
  mailSender: (key: string) => ['issue', key, 'mail-sender'] as const,
  failedMails: ['admin', 'mail', 'failed'] as const,
  mailTemplates: ['admin', 'mail', 'templates'] as const,
  mailTemplate: (key: string, language: string) => ['admin', 'mail', 'templates', key, language] as const,
  importJobs: ['admin', 'import', 'jobs'] as const,
  exampleProjects: ['admin', 'examples'] as const,
  importJob: (id: number) => ['admin', 'import', 'jobs', id] as const,
  migrations: ['admin', 'import', 'migrations'] as const,
  reportLimits: ['reports', 'limits'] as const,
  reportBranding: ['admin', 'reports'] as const,
  migration: (id: number) => ['admin', 'import', 'migrations', id] as const,
  migrationMapping: (id: number) => ['admin', 'import', 'migrations', id, 'mapping'] as const,
  search: (query: IssueQuery, page: number, size: number) => ['search', query, page, size] as const,
  allSearches: ['search'] as const,
  searchStatuses: ['lookup', 'search-statuses'] as const,
  filters: ['filters'] as const,
  filter: (id: number) => ['filters', id] as const,
};

const LOOKUP_STALE = 5 * 60_000;

export function useSetupStatus() {
  return useQuery({
    queryKey: keys.setup,
    queryFn: () => get<{ setupRequired: boolean }>('/api/v1/setup'),
    staleTime: Infinity,
  });
}

/** The logged-in user, or {@code null} when nobody is logged in. */
export function useMyself() {
  return useQuery({
    queryKey: keys.myself,
    queryFn: async () => {
      try {
        return await get<MyselfResponse>('/api/v1/myself');
      } catch (e) {
        if (e instanceof ApiError && e.status === 401) return null;
        throw e;
      }
    },
    staleTime: 60_000,
  });
}

/** Projects the user can see; archived ones only on request (administrators see them). */
export function useProjects(query: string, page: number, includeArchived = false) {
  return useQuery({
    queryKey: [...keys.projects(query, page), includeArchived],
    queryFn: () => get<ProjectPage>('/api/v1/projects', { query, page, size: 50, includeArchived }),
    placeholderData: keepPreviousData,
  });
}

export function useProject(key: string) {
  return useQuery({ queryKey: keys.project(key), queryFn: () => get<ProjectResponse>(`/api/v1/projects/${seg(key)}`) });
}

export function useProjectPermissions(key: string | undefined) {
  return useQuery({
    queryKey: keys.projectPermissions(key ?? ''),
    queryFn: async () => {
      const r = await get<{ permissions: ProjectPermission[]; rolesFor: Record<string, string[]> }>(
        `/api/v1/projects/${seg(key!)}/my-permissions`,
      );
      // A set of permissions, with per permission the roles that give it (for "ask to be added to …").
      return Object.assign(new Set(r.permissions), { rolesFor: r.rolesFor ?? {} });
    },
    enabled: !!key,
  });
}

export function useProjectIssues(key: string, page: number, size = 50) {
  return useQuery({
    queryKey: keys.projectIssues(key, page),
    queryFn: () => get<IssuePage>(`/api/v1/projects/${seg(key)}/issues`, { page, size }),
    placeholderData: keepPreviousData,
  });
}

export function useComponents(key: string | undefined) {
  return useQuery({
    queryKey: keys.components(key ?? ''),
    queryFn: () => get<ComponentResponse[]>(`/api/v1/projects/${seg(key!)}/components`),
    enabled: !!key,
  });
}

export function useVersions(key: string | undefined) {
  return useQuery({
    queryKey: keys.versions(key ?? ''),
    queryFn: () => get<VersionResponse[]>(`/api/v1/projects/${seg(key!)}/versions`),
    enabled: !!key,
  });
}

export function useAssignableUsers(key: string | undefined, query: string, enabled = true) {
  return useQuery({
    queryKey: keys.assignable(key ?? '', query),
    queryFn: () => get<UserRef[]>(`/api/v1/projects/${seg(key!)}/assignable-users`, { query, limit: 20 }),
    enabled: enabled && !!key,
    placeholderData: keepPreviousData,
  });
}

export function useAssignableGroups(key: string | undefined, query: string, enabled = true) {
  return useQuery({
    queryKey: keys.assignableGroups(key ?? '', query),
    queryFn: () => get<GroupRef[]>(`/api/v1/projects/${seg(key!)}/assignable-groups`, { query, limit: 20 }),
    enabled: enabled && !!key,
    placeholderData: keepPreviousData,
  });
}

/** The groups the current user is a member of. */
export function useMyGroups(enabled = true) {
  return useQuery({ queryKey: keys.myGroups, queryFn: () => get<GroupRef[]>('/api/v1/myself/groups'), enabled });
}

export function useIssue(key: string, enabled = true) {
  return useQuery({
    queryKey: keys.issue(key),
    queryFn: () => get<IssueResponse>(`/api/v1/issues/${seg(key)}`),
    enabled: enabled && key !== '',
    retry: false,
  });
}

export function useTransitions(key: string, enabled: boolean) {
  return useQuery({
    queryKey: keys.transitions(key),
    queryFn: () => get<TransitionResponse[]>(`/api/v1/issues/${seg(key)}/transitions`),
    enabled,
  });
}

/**
 * Whether the issue can be moved to another project, and where to. `version` and
 * `children`: the options depend on the issue, so a change of it fetches them again.
 */
export function useMoveOptions(key: string, version: number, children: number) {
  return useQuery({
    queryKey: [...keys.moveOptions(key), version, children],
    queryFn: () => get<MoveOptions>(`/api/v1/issues/${seg(key)}/move`),
  });
}

/** Which types the issue may get and whether its parent may change (docs/plan-issue-hierarchy-edit.md). */
export function useHierarchyOptions(key: string, enabled: boolean) {
  return useQuery({
    queryKey: keys.hierarchy(key),
    queryFn: () => get<HierarchyOptions>(`/api/v1/issues/${seg(key)}/hierarchy`),
    enabled,
    staleTime: 0,
  });
}

export function useMovePreview(key: string, project: string | null) {
  return useQuery({
    queryKey: keys.movePreview(key, project ?? ''),
    queryFn: () => get<MovePreview>(`/api/v1/issues/${seg(key)}/move/preview?project=${encodeURIComponent(project!)}`),
    enabled: project !== null,
  });
}

export function useHistory(key: string) {
  return useQuery({
    queryKey: keys.history(key),
    queryFn: () => get<HistoryEntry[]>(`/api/v1/issues/${seg(key)}/history`),
  });
}

export function useIssueTypes() {
  return useQuery({
    queryKey: ['lookup', 'issue-types'],
    queryFn: () => get<IssueTypeResponse[]>('/api/v1/issue-types'),
    staleTime: LOOKUP_STALE,
  });
}

export function usePriorities() {
  return useQuery({
    queryKey: ['lookup', 'priorities'],
    queryFn: () => get<PriorityResponse[]>('/api/v1/priorities'),
    staleTime: LOOKUP_STALE,
  });
}

export function useResolutions() {
  return useQuery({
    queryKey: ['lookup', 'resolutions'],
    queryFn: () => get<ResolutionResponse[]>('/api/v1/resolutions'),
    staleTime: LOOKUP_STALE,
  });
}

export function useComments(key: string) {
  return useQuery({
    queryKey: keys.comments(key),
    queryFn: () => get<CommentResponse[]>(`/api/v1/issues/${seg(key)}/comments`),
  });
}

/** TaskWarrior's urgency, with its calculation; {@code version} refetches it when the issue changed. */
export function useUrgency(key: string, version: string) {
  return useQuery({
    queryKey: [...keys.urgency(key), version],
    queryFn: () => get<UrgencyResponse>(`/api/v1/issues/${seg(key)}/urgency`),
  });
}

export function useLinks(key: string) {
  return useQuery({
    queryKey: keys.links(key),
    queryFn: () => get<IssueLinkResponse[]>(`/api/v1/issues/${seg(key)}/links`),
  });
}

export function useWatchers(key: string) {
  return useQuery({
    queryKey: keys.watchers(key),
    queryFn: () => get<WatchersResponse>(`/api/v1/issues/${seg(key)}/watchers`),
  });
}

export function useLinkTypes() {
  return useQuery({
    queryKey: ['lookup', 'link-types'],
    queryFn: () => get<LinkTypeResponse[]>('/api/v1/issue-link-types'),
    staleTime: LOOKUP_STALE,
  });
}

export function useSearchStatuses() {
  return useQuery({
    queryKey: keys.searchStatuses,
    queryFn: () => get<SearchStatus[]>('/api/v1/issues/search/statuses'),
    staleTime: LOOKUP_STALE,
  });
}

/** All projects the user can see, for pickers (up to 200). */
export function useAllProjects() {
  return useQuery({
    queryKey: ['projects', 'all'],
    queryFn: () => get<ProjectPage>('/api/v1/projects', { size: 200 }),
    select: (page) => page.items,
    staleTime: 60_000,
  });
}

export function useIssueSearch(query: IssueQuery, page: number, size = 50, enabled = true) {
  return useQuery({
    queryKey: keys.search(query, page, size),
    queryFn: () => post<IssuePage>(`/api/v1/issues/search?page=${page}&size=${size}`, query),
    placeholderData: keepPreviousData,
    enabled,
  });
}

export function useFilters() {
  return useQuery({ queryKey: keys.filters, queryFn: () => get<FilterResponse[]>('/api/v1/filters') });
}

export function useFilter(id: number | null) {
  return useQuery({
    queryKey: keys.filter(id ?? 0),
    queryFn: () => get<FilterResponse>(`/api/v1/filters/${id}`),
    enabled: id !== null,
  });
}

/** Users by name (needs the BROWSE_USERS permission; otherwise the query fails with 403). */
export function useUserSearch(query: string, enabled: boolean) {
  return useQuery({
    queryKey: ['users', 'picker', query],
    queryFn: () => get<UserRef[]>('/api/v1/users/picker', { query, limit: 20 }),
    enabled,
    placeholderData: keepPreviousData,
    retry: false,
  });
}

export function useUsersByIds(ids: number[]) {
  const sorted = [...ids].sort((a, b) => a - b);
  return useQuery({
    queryKey: ['users', 'ids', sorted],
    queryFn: () => get<UserRef[]>('/api/v1/users/picker', { ids: sorted.join(','), limit: 100 }),
    enabled: sorted.length > 0,
    staleTime: 5 * 60_000,
    retry: false,
  });
}

export function useLabelSuggestions(query: string, enabled: boolean) {
  return useQuery({
    queryKey: ['labels', query],
    queryFn: () => get<string[]>('/api/v1/labels', { query, limit: 20 }),
    enabled,
    placeholderData: keepPreviousData,
  });
}

/** The keys of the projects the user may see: issue keys in texts link only for these. */
export function useProjectKeys() {
  return useQuery({
    // Under 'projects', so creating or deleting a project refreshes it.
    queryKey: [...keys.allProjects, 'keys'] as const,
    queryFn: () => get<string[]>('/api/v1/projects/keys'),
    staleTime: 5 * 60_000,
  });
}

export function useAttachments(key: string) {
  return useQuery({
    queryKey: keys.attachments(key),
    queryFn: () => get<AttachmentResponse[]>(`/api/v1/issues/${seg(key)}/attachments`),
  });
}

export function useAttachmentSettings() {
  return useQuery({
    queryKey: ['lookup', 'attachment-settings'],
    queryFn: () => get<AttachmentSettings>('/api/v1/attachments/settings'),
    staleTime: Infinity,
  });
}

export function useProjectRoles(key: string) {
  return useQuery({
    queryKey: keys.projectRoles(key),
    queryFn: () => get<ProjectRoleMembers[]>(`/api/v1/projects/${seg(key)}/roles`),
  });
}

/** Groups by name (needs the BROWSE_USERS permission). */
export function useGroupSearch(query: string, enabled: boolean) {
  return useQuery({
    queryKey: ['groups', 'picker', query],
    queryFn: () => get<GroupRef[]>('/api/v1/groups/picker', { query, limit: 20 }),
    enabled,
    placeholderData: keepPreviousData,
    retry: false,
  });
}

// --- administration -----------------------------------------------------------------

export function useAdminUsers(query: string, page: number) {
  return useQuery({
    queryKey: keys.adminUsers(query, page),
    queryFn: () => get<UserPage>('/api/v1/admin/users', { query, page, size: 50 }),
    placeholderData: keepPreviousData,
  });
}

export function useAdminUser(id: number) {
  return useQuery({ queryKey: keys.adminUser(id), queryFn: () => get<UserResponse>(`/api/v1/admin/users/${id}`) });
}

export function useAdminGroups(query: string, page: number) {
  return useQuery({
    queryKey: keys.adminGroups(query, page),
    queryFn: () => get<GroupPage>('/api/v1/admin/groups', { query, page, size: 50 }),
    placeholderData: keepPreviousData,
  });
}

export function useAdminGroup(id: number) {
  return useQuery({ queryKey: keys.adminGroup(id), queryFn: () => get<GroupResponse>(`/api/v1/admin/groups/${id}`) });
}

export function useGroupMembers(id: number, page: number) {
  return useQuery({
    queryKey: keys.groupMembers(id, page),
    queryFn: () => get<UserPage>(`/api/v1/admin/groups/${id}/members`, { page, size: 50 }),
    placeholderData: keepPreviousData,
  });
}

export function usePermissionSchemes(enabled = true) {
  return useQuery({
    queryKey: keys.permissionSchemes,
    queryFn: () => get<PermissionSchemeSummary[]>('/api/v1/admin/permission-schemes'),
    enabled,
  });
}

export function usePermissionScheme(id: number) {
  return useQuery({
    queryKey: keys.permissionScheme(id),
    queryFn: () => get<PermissionScheme>(`/api/v1/admin/permission-schemes/${id}`),
  });
}

/** All project roles (names and descriptions), e.g. to give a process step to a role. */
export function useAllProjectRoles(enabled = true) {
  return useQuery({
    queryKey: keys.projectRolesAll,
    queryFn: () => get<ProjectRoleRef[]>('/api/v1/project-roles'),
    staleTime: LOOKUP_STALE,
    enabled,
  });
}

/** The members of a role in a project that can get a process step (docs/plan-process-roles.md). */
export function processRoleMembersQuery(projectKey: string, roleId: number) {
  return {
    queryKey: keys.processRoleMembers(projectKey, roleId),
    queryFn: () =>
      get<ProcessRoleMembers>(`/api/v1/projects/${seg(projectKey)}/process-roles/${roleId}/members`),
  };
}

export function useProcessRoleMembers(projectKey: string, roleId: number | null) {
  return useQuery({ ...processRoleMembersQuery(projectKey, roleId ?? 0), enabled: roleId != null });
}

export function useProcessTemplates(enabled = true) {
  return useQuery({
    queryKey: keys.processTemplates,
    queryFn: () => get<ProcessTemplate[]>('/api/v1/process-templates'),
    enabled,
  });
}

export function useBackupStatus() {
  return useQuery({ queryKey: keys.backupStatus, queryFn: () => get<BackupStatus>('/api/v1/admin/backup/status') });
}

export function useAdminRoles() {
  return useQuery({ queryKey: keys.adminRoles, queryFn: () => get<AdminProjectRole[]>('/api/v1/admin/project-roles') });
}

/** Why a person has, or lacks, each permission in a project (project administrators). */
export function useAccessCheck(key: string, userId: number | undefined) {
  return useQuery({
    queryKey: keys.accessCheck(key, userId ?? 0),
    queryFn: () => get<AccessResponse>(`/api/v1/projects/${seg(key)}/access/${userId}`),
    enabled: userId !== undefined,
  });
}

export function useGlobalPermissions() {
  return useQuery({
    queryKey: keys.globalPermissions,
    queryFn: () => get<GlobalPermissionResponse[]>('/api/v1/admin/global-permissions'),
  });
}

// --- languages and mail ---------------------------------------------------------------

/** Enabled languages, e.g. for the profile. */
export function useLanguages() {
  return useQuery({
    queryKey: keys.languages,
    queryFn: () => get<LanguageResponse[]>('/api/v1/languages'),
    staleTime: LOOKUP_STALE,
  });
}

export function useAdminLanguages() {
  return useQuery({ queryKey: keys.adminLanguages, queryFn: () => get<AdminLanguageResponse[]>('/api/v1/admin/languages') });
}

export function useMailStatus() {
  return useQuery({ queryKey: keys.mailStatus, queryFn: () => get<MailStatus>('/api/v1/admin/mail/status') });
}

/** The mailboxes BuggyWuggy reads, and what became of the last mails (refreshed every minute). */
export function useInboundMail() {
  return useQuery({
    queryKey: keys.inboundMail,
    queryFn: () => get<InboundMailStatus>('/api/v1/admin/mail/inbound'),
    refetchInterval: 60_000,
  });
}

/** Who external comments on an issue are mailed to: the sender of the mail it came from, if any. */
export function useMailSender(key: string) {
  return useQuery({
    queryKey: keys.mailSender(key),
    queryFn: () => get<MailSender>(`/api/v1/issues/${seg(key)}/mail-sender`),
    staleTime: 5 * 60_000,
  });
}

export function useFailedMails() {
  return useQuery({ queryKey: keys.failedMails, queryFn: () => get<FailedMail[]>('/api/v1/admin/mail/failed') });
}

export function useMailTemplates() {
  return useQuery({
    queryKey: keys.mailTemplates,
    queryFn: () => get<TemplateSummary[]>('/api/v1/admin/mail/templates'),
  });
}

export function useMailTemplate(key: string, language: string) {
  return useQuery({
    queryKey: keys.mailTemplate(key, language),
    queryFn: () => get<TemplateResponse>(`/api/v1/admin/mail/templates/${seg(key)}/${seg(language)}`),
  });
}

// --- import ---------------------------------------------------------------------------

/**
 * Refreshes every few seconds while an import runs, and now and then otherwise, so the
 * status line of the administration notices an import another administrator started.
 */
export function useImportJobs() {
  return useQuery({
    queryKey: keys.importJobs,
    queryFn: () => get<ImportJob[]>('/api/v1/admin/import/jobs'),
    refetchInterval: (query) => (query.state.data?.some((j) => j.status === 'RUNNING') ? 3000 : 30_000),
  });
}

export function useImportJob(id: number) {
  return useQuery({
    queryKey: keys.importJob(id),
    queryFn: () => get<ImportJob>(`/api/v1/admin/import/jobs/${id}`),
    refetchInterval: (query) => (query.state.data?.status === 'RUNNING' ? 1500 : false),
  });
}

export function useMigrations() {
  return useQuery({
    queryKey: keys.migrations,
    queryFn: () => get<MigrationSummary[]>('/api/v1/admin/import/migrations'),
    refetchInterval: (query) =>
      query.state.data?.some((m) => m.totals.waiting + m.totals.running > 0) ? 5000 : 60_000,
  });
}

/** Polled while something of it waits or runs, so a reload is never needed. */
export function useMigration(id: number) {
  return useQuery({
    queryKey: keys.migration(id),
    queryFn: () => get<Migration>(`/api/v1/admin/import/migrations/${id}`),
    refetchInterval: (query) => {
      const m = query.state.data;
      const busy = m && (m.totals.waiting + m.totals.running > 0 || m.relinkJob?.status === 'RUNNING');
      return busy ? 2000 : 30_000;
    },
  });
}

export function useMigrationMapping(id: number) {
  return useQuery({
    queryKey: keys.migrationMapping(id),
    queryFn: () => get<MigrationMapping>(`/api/v1/admin/import/migrations/${id}/mapping`),
  });
}

export function useBoard(key: string) {
  return useQuery({
    queryKey: keys.board(key),
    queryFn: () => get<BoardResponse>(`/api/v1/projects/${seg(key)}/board`),
  });
}

/** The columns of a project's board, for its administrators. */
export function useBoardConfig(key: string) {
  return useQuery({
    queryKey: keys.boardConfig(key),
    queryFn: () => get<BoardConfigResponse>(`/api/v1/projects/${seg(key)}/board/config`),
  });
}

/** The default board, for administrators. */
export function useDefaultBoardConfig() {
  return useQuery({ queryKey: keys.defaultBoard, queryFn: () => get<BoardConfigResponse>('/api/v1/admin/board') });
}

/** Whether this installation supports the project with a donation (no login needed). */
export function useDonation() {
  return useQuery({ queryKey: keys.donation, queryFn: () => get<DonationResponse>('/api/v1/donation') });
}

/** Where requests for services and training go (Help → Support and training). */
export function useSupportStatus() {
  return useQuery({ queryKey: keys.support, queryFn: () => get<SupportRequestStatus>('/api/v1/support') });
}

/** Whether the logged-in user may send feedback (Help → Send feedback). */
export function useFeedbackStatus() {
  return useQuery({ queryKey: keys.feedback, queryFn: () => get<FeedbackStatus>('/api/v1/feedback') });
}

/** Single sign-on providers and who may log in with a password (no login needed). */
export function useSso() {
  return useQuery({ queryKey: keys.sso, queryFn: () => get<SsoResponse>('/api/v1/auth/sso'), staleTime: Infinity });
}

/** A page of the Help menu: a guide or the license, as HTML. */
/** A help page; a guide in the language `lang` where it is translated (docs/plan-help-i18n.md). */
export function useHelpPage(page: string, lang?: string) {
  return useQuery({
    queryKey: keys.help(page, lang),
    queryFn: () => get<HelpPage>(`/api/v1/help/${seg(page)}${lang ? `?lang=${encodeURIComponent(lang)}` : ''}`),
    staleTime: Infinity,
  });
}

/** A user's identities at single sign-on providers (administration). */
export function useAdminUserSso(id: number) {
  return useQuery({
    queryKey: keys.adminUserSso(id),
    queryFn: () => get<SsoIdentityResponse[]>(`/api/v1/admin/users/${id}/sso-identities`),
  });
}

/** The version of BuggyWuggy and the commit it was built from (no login needed). */
export function useVersion() {
  return useQuery({
    queryKey: keys.version,
    queryFn: () => get<BuildVersionResponse>('/api/v1/version'),
    staleTime: Infinity,
  });
}

export function useLicenseStatus() {
  return useQuery({ queryKey: keys.license, queryFn: () => get<LicenseStatus>('/api/v1/admin/license') });
}

export function useLicenseCountries() {
  return useQuery({
    queryKey: ['admin', 'license', 'countries'],
    queryFn: () => get<LicenseCountry[]>('/api/v1/admin/license/countries'),
    staleTime: LOOKUP_STALE,
  });
}

export function useLicenseQuote(country: string | null, users: number | null) {
  return useQuery({
    queryKey: ['admin', 'license', 'quote', country, users],
    queryFn: () => get<LicenseQuote>('/api/v1/admin/license/quote', { country, users }),
    enabled: country !== null && users !== null && users >= 1,
    placeholderData: keepPreviousData,
  });
}

/** Budget of a project (budget managers only). */
export function useBudget(projectKey: string, enabled = true) {
  return useQuery({
    queryKey: keys.budget(projectKey),
    queryFn: () => get<BudgetResponse>(`/api/v1/projects/${seg(projectKey)}/budget`),
    enabled,
  });
}

export function useCostRates(projectKey: string) {
  return useQuery({
    queryKey: keys.costRates(projectKey),
    queryFn: () => get<CostRateResponse[]>(`/api/v1/projects/${seg(projectKey)}/cost-rates`),
  });
}

/** The test cases of a project; with {@code archived} also the archived ones. */
export function useTestCases(projectKey: string, archived = false, enabled = true) {
  return useQuery({
    queryKey: [...keys.testCases(projectKey), archived],
    queryFn: () => get<TestCaseSummary[]>(`/api/v1/projects/${seg(projectKey)}/test-cases`, { archived }),
    enabled,
  });
}

export function useTestCase(projectKey: string, id: number | null) {
  return useQuery({
    queryKey: keys.testCase(projectKey, id ?? 0),
    queryFn: () => get<TestCaseResponse>(`/api/v1/projects/${seg(projectKey)}/test-cases/${id}`),
    enabled: id != null,
  });
}

/** The steps of a test run with their results. */
export function useTestSteps(issueKey: string, enabled: boolean) {
  return useQuery({
    queryKey: keys.testSteps(issueKey),
    queryFn: () => get<TestRunResponse>(`/api/v1/issues/${seg(issueKey)}/test-steps`),
    enabled,
  });
}

/** The projects where the user may add test cases: where a copy of a test case can go. */
export function useTestCaseProjects(enabled: boolean) {
  return useQuery({
    queryKey: ['test-case-projects'],
    queryFn: () => get<ProjectRef[]>('/api/v1/test-case-projects'),
    enabled,
  });
}

/** The possible step results with their properties (final, fails the run). */
export function useTestStepResults() {
  return useQuery({
    queryKey: keys.testStepResults,
    queryFn: () => get<TestStepResultResponse[]>('/api/v1/test-step-results'),
    staleTime: Infinity,
  });
}

/** Whether the issue is restricted, and its viewers. */
export function useRestriction(issueKey: string, enabled = true) {
  return useQuery({
    queryKey: keys.restriction(issueKey),
    queryFn: () => get<RestrictionResponse>(`/api/v1/issues/${seg(issueKey)}/restriction`),
    enabled,
  });
}

/** Time and cost of an issue, for the panel "Time and budget" (budget managers only). */
export function useIssueTime(issueKey: string, enabled: boolean) {
  return useQuery({
    queryKey: keys.issueTime(issueKey),
    queryFn: () => get<IssueTimeResponse>(`/api/v1/issues/${seg(issueKey)}/time`),
    enabled,
  });
}

export function useTimeTrackingSettings() {
  return useQuery({
    queryKey: keys.timeTrackingSettings,
    queryFn: () => get<TimeTrackingSettingsResponse>('/api/v1/admin/time-tracking'),
  });
}

/** Whether there is an AI button, and whether it can be used now (cached by the server for 30 s). */
export function useAiStatus() {
  return useQuery({
    queryKey: keys.aiStatus,
    queryFn: () => get<AiStatusResponse>('/api/v1/ai/status'),
    staleTime: 30_000,
  });
}

/** Administration → Storage; polled while a job runs. */
export function useStorageStatus() {
  return useQuery({
    queryKey: keys.storageStatus,
    queryFn: () => get<StorageStatus>('/api/v1/admin/storage'),
    refetchInterval: (query) => (query.state.data?.job?.status === 'RUNNING' ? 1500 : false),
  });
}

/** A storage job with the problems it found; polled while it runs. */
export function useStorageJob(id: number | undefined) {
  return useQuery({
    queryKey: keys.storageJob(id ?? 0),
    queryFn: () => get<StorageJobResponse>(`/api/v1/admin/storage/jobs/${id}`),
    enabled: id !== undefined,
    refetchInterval: (query) => (query.state.data?.job.status === 'RUNNING' ? 1500 : false),
  });
}

export function useAiServerSettings() {
  return useQuery({
    queryKey: keys.aiServerSettings,
    queryFn: () => get<AiServerSettingsResponse>('/api/v1/admin/ai'),
  });
}

/** The process definitions of a project; with {@code archived} also the archived ones. */
export function useProcessDefinitions(projectKey: string, archived = false, enabled = true) {
  return useQuery({
    queryKey: [...keys.processDefinitions(projectKey), archived],
    queryFn: () =>
      get<ProcessDefinitionSummary[]>(`/api/v1/projects/${seg(projectKey)}/process-definitions`, { archived }),
    enabled,
  });
}

export function useProcessDefinition(projectKey: string, id: number | null) {
  return useQuery({
    queryKey: keys.processDefinition(projectKey, id ?? 0),
    queryFn: () => get<ProcessDefinitionResponse>(`/api/v1/projects/${seg(projectKey)}/process-definitions/${id}`),
    enabled: id != null,
  });
}

/** The flow of the process of an issue (the process issue or one of its steps). */
export function useProcess(issueKey: string, enabled = true) {
  return useQuery({
    queryKey: keys.process(issueKey),
    queryFn: () => get<ProcessView>(`/api/v1/issues/${seg(issueKey)}/process`),
    enabled,
  });
}

/** The example projects of a new installation (docs/plan-example-data.md). */
export function useExampleProjects() {
  return useQuery({
    queryKey: keys.exampleProjects,
    queryFn: () => get<ExampleProjects>('/api/v1/admin/examples'),
  });
}

/** The largest issue list and time report (docs/plan-reports.md). */
export function useReportLimits() {
  return useQuery({
    queryKey: keys.reportLimits,
    queryFn: () => get<ReportLimits>('/api/v1/reports/limits'),
    staleTime: 10 * 60_000,
  });
}

/** Administration → Reports: organisation, logo and paper. */
export function useReportBranding() {
  return useQuery({ queryKey: keys.reportBranding, queryFn: () => get<ReportBranding>('/api/v1/admin/reports') });
}
