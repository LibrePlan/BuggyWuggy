// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { Alert, Anchor, Button, Group, Stack, Text } from '@mantine/core';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { del, put, seg } from '../../api/client';
import { keys, useBoardConfig } from '../../api/queries';
import type { BoardConfigRequest, BoardConfigResponse } from '../../api/types';
import { notifyError, notifySaved } from '../../lib/notify';
import { BoardConfigEditor } from '../BoardConfigEditor';
import { HelpHint } from '../HelpHint';
import { ErrorAlert, PageLoader } from '../QueryState';

/** The columns of the project's board: the default board, or columns of its own. */
export function BoardSettings({ projectKey, readOnly }: { projectKey: string; readOnly: boolean }) {
  const { t } = useTranslation();
  const config = useBoardConfig(projectKey);
  const queryClient = useQueryClient();
  const base = `/api/v1/projects/${seg(projectKey)}/board/config`;
  const done = (saved: BoardConfigResponse) => {
    queryClient.setQueryData(keys.boardConfig(projectKey), saved);
    void queryClient.invalidateQueries({ queryKey: keys.board(projectKey), exact: true });
    if (saved.customStatusIds.length || config.data?.customStatusIds.length) {
      void queryClient.invalidateQueries({
        predicate: ({ queryKey }) =>
          (queryKey[0] === 'issue' && typeof queryKey[1] === 'string'
            && queryKey[1].startsWith(`${projectKey}-`))
          || (queryKey[0] === 'project' && queryKey[1] === projectKey && queryKey[2] === 'issues'),
      });
      void queryClient.invalidateQueries({ queryKey: keys.allSearches });
      void queryClient.invalidateQueries({ queryKey: keys.searchStatuses });
    }
    notifySaved();
  };
  const save = useMutation({
    mutationFn: (request: BoardConfigRequest) => put<BoardConfigResponse>(base, request),
    onSuccess: done,
    onError: notifyError,
  });
  const reset = useMutation({ mutationFn: () => del<BoardConfigResponse>(base), onSuccess: done, onError: notifyError });

  if (config.isPending) return <PageLoader />;
  if (config.isError) return <ErrorAlert error={config.error} />;
  const c = config.data;

  return (
    <Stack>
      <Text size="sm" c="dimmed">
        {t('board.config.projectIntro')}{' '}
        <Anchor component={Link} to={`/projects/${projectKey}/board`} size="sm">
          {t('board.open')}
        </Anchor>
      </Text>
      {!c.own && (
        <Alert color="blue" variant="light">
          {t('board.config.usesDefault')}
        </Alert>
      )}
      <Text size="sm" c="dimmed">{t('board.config.customWorkflow')}</Text>
      <BoardConfigEditor
        key={`${c.own}-${c.columns.map((x) => x.id).join(',')}`}
        config={c}
        allowCustomStatuses
        saving={save.isPending}
        readOnly={readOnly}
        onSave={(request) => save.mutate(request)}
        extraActions={
          c.own && (
            <Group gap={4}>
              <Button
                variant="subtle"
                color="gray"
                disabled={c.customStatusIds.length > 0}
                loading={reset.isPending}
                onClick={() => reset.mutate()}
              >
                {t('board.config.useDefault')}
              </Button>
              {c.customStatusIds.length > 0 && (
                <HelpHint anchor="custom-statuses" label={t('board.config.useDefaultCustom')} />
              )}
            </Group>
          )
        }
      />
    </Stack>
  );
}
