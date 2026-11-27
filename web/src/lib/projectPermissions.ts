// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import type { ProjectPermission } from '../api/types';

/** The project permissions in the order of the server's enum (ProjectPermission.java). */
export const PROJECT_PERMISSIONS: ProjectPermission[] = [
  'BROWSE_PROJECT',
  'CREATE_ISSUE',
  'EDIT_ISSUE',
  'DELETE_ISSUE',
  'ASSIGN_ISSUE',
  'ASSIGNABLE_USER',
  'TRANSITION_ISSUE',
  'ADD_COMMENT',
  'EDIT_ALL_COMMENTS',
  'EDIT_OWN_COMMENTS',
  'DELETE_ALL_COMMENTS',
  'DELETE_OWN_COMMENTS',
  'CREATE_ATTACHMENT',
  'DELETE_ALL_ATTACHMENTS',
  'DELETE_OWN_ATTACHMENTS',
  'LINK_ISSUE',
  'MANAGE_WATCHERS',
  'ADMINISTER_PROJECT',
  'MANAGE_BUDGET',
  'VIEW_RESTRICTED_ISSUES',
  'MANAGE_TESTS',
  'MANAGE_PROCESSES',
];
