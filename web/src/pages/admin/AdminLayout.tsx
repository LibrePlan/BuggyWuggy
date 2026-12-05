// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Anchor, Stack, Tabs, Text, Title } from '@mantine/core';
import { IconHeart } from '@tabler/icons-react';
import { useTranslation } from 'react-i18next';
import { Link, Outlet, useLocation, useNavigate } from 'react-router';
import { useDonation, useMyself } from '../../api/queries';
import { NotFoundPage } from '../NotFoundPage';
import { ImportStatusLine } from './ImportPage';

const SECTIONS = ['users', 'groups', 'permissions', 'permission-schemes', 'roles', 'board', 'resolutions', 'time-tracking', 'reports', 'email', 'import', 'webhooks', 'process-templates', 'ai-server', 'storage', 'backup', 'donation'] as const;

const TAB_LABELS: Partial<Record<(typeof SECTIONS)[number], string>> = {
  permissions: 'admin.permissions.title',
  'permission-schemes': 'admin.schemes.title',
  roles: 'admin.roles.title',
  backup: 'admin.backup.title',
  storage: 'storage.tab',
  'process-templates': 'processTemplates.title',
  'time-tracking': 'admin.timeTracking',
  reports: 'report.admin.tab',
  'ai-server': 'aiServer.tab',
};

/** Frame of the administration pages; only for users with the ADMINISTER permission. */
export function AdminLayout() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const location = useLocation();
  const myself = useMyself().data;
  const donation = useDonation().data;
  if (!myself?.globalPermissions.includes('ADMINISTER')) return <NotFoundPage />;
  const current = SECTIONS.find((s) => location.pathname.startsWith(`/admin/${s}`)) ?? 'users';

  return (
    <Stack>
      <Title order={2}>{t('admin.title')}</Title>
      <Tabs value={current} onChange={(v) => v && navigate(`/admin/${v}`)}>
        <Tabs.List>
          {SECTIONS.map((s) => (
            <Tabs.Tab key={s} value={s}>
              {t(TAB_LABELS[s] ?? `admin.${s}`)}
            </Tabs.Tab>
          ))}
        </Tabs.List>
      </Tabs>
      {donation?.show && current !== 'donation' && (
        <Alert
          color={donation.status === 'EXPIRED' ? 'orange' : 'blue'}
          variant="light"
          icon={<IconHeart />}
          title={t(donation.status === 'EXPIRED' ? 'license.expired' : 'license.unlicensed')}
        >
          <Text size="sm">
            {t(donation.status === 'EXPIRED' ? 'license.expiredText' : 'license.unlicensedText')}{' '}
            <Anchor component={Link} to="/admin/donation" size="sm">
              {t('license.requestQuotation')}
            </Anchor>
          </Text>
        </Alert>
      )}
      <ImportStatusLine />
      <Outlet />
    </Stack>
  );
}
