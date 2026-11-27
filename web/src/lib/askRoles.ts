// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { useTranslation } from 'react-i18next';
import { useProjectPermissions } from '../api/queries';
import type { ProjectPermission } from '../api/types';

/**
 * For the text of a disabled action: " Ask a project administrator to add you to one of these
 * roles: …", naming the roles that give the permission in this project (empty when none do).
 */
export function useAskRoles(projectKey: string | undefined, permission: ProjectPermission): string {
  const { t } = useTranslation();
  const roles = useProjectPermissions(projectKey).data?.rolesFor[permission] ?? [];
  return roles.length === 0 ? '' : ' ' + t('projectPermission.askRoles', { roles: roles.join(', ') });
}
