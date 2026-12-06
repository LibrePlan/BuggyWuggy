// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { createBrowserRouter, Navigate } from 'react-router';
import { AppLayout } from './components/AppLayout';
import { RequireAuth } from './components/RequireAuth';
import { RouteError } from './components/RouteError';
import { BoardPage } from './pages/BoardPage';
import { IssuePage } from './pages/IssuePage';
import { LoginPage } from './pages/LoginPage';
import { AdminBoardPage } from './pages/admin/AdminBoardPage';
import { AdminGroupPage } from './pages/admin/AdminGroupPage';
import { AdminGroupsPage } from './pages/admin/AdminGroupsPage';
import { AdminLayout } from './pages/admin/AdminLayout';
import { AdminUserPage } from './pages/admin/AdminUserPage';
import { AdminUsersPage } from './pages/admin/AdminUsersPage';
import { BackupPage } from './pages/admin/BackupPage';
import { StoragePage } from './pages/admin/StoragePage';
import { ProcessTemplatesPage } from './pages/admin/ProcessTemplatesPage';
import { GlobalPermissionsPage } from './pages/admin/GlobalPermissionsPage';
import { PermissionSchemePage } from './pages/admin/PermissionSchemePage';
import { PermissionSchemesPage } from './pages/admin/PermissionSchemesPage';
import { ProjectRolesPage } from './pages/admin/ProjectRolesPage';
import { ImportJobPage } from './pages/admin/ImportJobPage';
import { ImportPage } from './pages/admin/ImportPage';
import { LicensePage } from './pages/admin/LicensePage';
import { MailSettingsPage } from './pages/admin/MailSettingsPage';
import { MailTemplatePage } from './pages/admin/MailTemplatePage';
import { RepositoryImportPage } from './pages/admin/RepositoryImportPage';
import { MigrationPage, NewMigrationPage } from './pages/admin/ServerMigrations';
import { TimeTrackingPage } from './pages/admin/TimeTrackingPage';
import { ReportsPage } from './pages/admin/ReportsPage';
import { AiServerPage } from './pages/admin/AiServerPage';
import { ResolutionsPage } from './pages/admin/ResolutionsPage';
import { WebhookPage, WebhooksPage } from './pages/admin/WebhooksPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { ProfilePage } from './pages/ProfilePage';
import { ProjectPage } from './pages/ProjectPage';
import { ProjectSettingsPage } from './pages/ProjectSettingsPage';
import { ProjectsPage } from './pages/ProjectsPage';
import { SearchPage } from './pages/SearchPage';
import { SetupPage } from './pages/SetupPage';
import { FeedbackPage } from './pages/FeedbackPage';
import { SupportPage } from './pages/SupportPage';
import { AboutPage, HelpPage } from './pages/HelpPages';

export const router = createBrowserRouter([
  { path: '/setup', element: <SetupPage />, errorElement: <RouteError /> },
  { path: '/login', element: <LoginPage />, errorElement: <RouteError /> },
  // Help pages that need no login: the license (AGPL) and About.
  { path: '/help/about', element: <AboutPage />, errorElement: <RouteError /> },
  { path: '/help/license', element: <HelpPage page="license" />, errorElement: <RouteError /> },
  {
    element: <RequireAuth />,
    errorElement: <RouteError />,
    children: [
      { path: '/help/feedback', element: <FeedbackPage /> },
      { path: '/help/support', element: <SupportPage /> },
      { path: '/help/:page', element: <HelpPage /> },
      {
        element: <AppLayout />,
        children: [
          { index: true, element: <Navigate to="/projects" replace /> },
          { path: '/projects', element: <ProjectsPage /> },
          { path: '/projects/:projectKey', element: <ProjectPage /> },
          { path: '/projects/:projectKey/settings', element: <ProjectSettingsPage /> },
          { path: '/projects/:projectKey/board', element: <BoardPage /> },
          { path: '/profile', element: <ProfilePage /> },
          {
            path: '/admin',
            element: <AdminLayout />,
            children: [
              { index: true, element: <Navigate to="/admin/users" replace /> },
              { path: 'users', element: <AdminUsersPage /> },
              { path: 'users/:userId', element: <AdminUserPage /> },
              { path: 'groups', element: <AdminGroupsPage /> },
              { path: 'groups/:groupId', element: <AdminGroupPage /> },
              { path: 'permissions', element: <GlobalPermissionsPage /> },
              { path: 'permission-schemes', element: <PermissionSchemesPage /> },
              { path: 'permission-schemes/:schemeId', element: <PermissionSchemePage /> },
              { path: 'roles', element: <ProjectRolesPage /> },
              { path: 'board', element: <AdminBoardPage /> },
              { path: 'resolutions', element: <ResolutionsPage /> },
              { path: 'time-tracking', element: <TimeTrackingPage /> },
              { path: 'reports', element: <ReportsPage /> },
              { path: 'ai-server', element: <AiServerPage /> },
              { path: 'donation', element: <LicensePage /> },
              { path: 'license', element: <Navigate to="/admin/donation" replace /> },
              { path: 'email', element: <MailSettingsPage /> },
              { path: 'email/templates/:templateKey/:language', element: <MailTemplatePage /> },
              { path: 'import', element: <ImportPage /> },
              { path: 'import/bugzilla', element: <RepositoryImportPage key="bugzilla" kind="bugzilla" /> },
              { path: 'import/forgejo', element: <RepositoryImportPage key="forgejo" kind="forgejo" /> },
              { path: 'import/github', element: <RepositoryImportPage key="github" kind="github" /> },
              { path: 'import/gitlab', element: <RepositoryImportPage key="gitlab" kind="gitlab" /> },
              { path: 'import/jira', element: <RepositoryImportPage key="jira" kind="jira" /> },
              { path: 'import/mantis', element: <RepositoryImportPage key="mantis" kind="mantis" /> },
              { path: 'import/redmine', element: <RepositoryImportPage key="redmine" kind="redmine" /> },
              { path: 'import/trac', element: <RepositoryImportPage key="trac" kind="trac" /> },
              { path: 'import/jobs/:jobId', element: <ImportJobPage /> },
              { path: 'import/migrations/new', element: <NewMigrationPage /> },
              { path: 'import/migrations/:migrationId', element: <MigrationPage /> },
              { path: 'process-templates', element: <ProcessTemplatesPage /> },
              { path: 'storage', element: <StoragePage /> },
              { path: 'backup', element: <BackupPage /> },
              { path: 'webhooks', element: <WebhooksPage /> },
              { path: 'webhooks/new', element: <WebhookPage /> },
              { path: 'webhooks/:webhookId', element: <WebhookPage /> },
            ],
          },
          { path: '/browse/:issueKey', element: <IssuePage /> },
          { path: '/issues', element: <SearchPage /> },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
    ],
  },
]);
