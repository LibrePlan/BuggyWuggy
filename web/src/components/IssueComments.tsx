// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import {
  ActionIcon,
  Alert,
  Anchor,
  Avatar,
  Badge,
  Box,
  Button,
  Collapse,
  Group,
  Menu,
  Paper,
  SegmentedControl,
  Stack,
  Text,
  Tooltip,
} from '@mantine/core';
import { notifications } from '@mantine/notifications';
import {
  IconArrowsSplit2,
  IconChevronDown,
  IconChevronRight,
  IconClock,
  IconCornerDownRight,
  IconDots,
  IconMail,
  IconMailForward,
  IconPencil,
  IconTrash,
} from '@tabler/icons-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Fragment, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { del, patch, post, put, seg } from '../api/client';
import { keys, useAttachments, useComments, useMailSender } from '../api/queries';
import type { CommentResponse, CommentTimeInfo } from '../api/types';
import { ApiError } from '../lib/apiError';
import { formatDateTime } from '../lib/format';
import { formatTimeSpent } from '../lib/timeSpent';
import { AiDraftButton, type AiSuggestion, AiSuggestionLine } from './AiDraft';
import { HelpHint } from './HelpHint';
import { Markdown } from './Markdown';
import { MarkdownEditor } from './MarkdownEditor';
import { ErrorAlert, PageLoader } from './QueryState';
import { SplitAnswerModal } from './SplitAnswerModal';
import { timeText, TimeSpentInput, useTimeValue } from './TimeSpentInput';
import { initials } from './UserLabel';

const MAX_LENGTH = 100_000;

/** Comments of an issue, oldest first, with a form to add one at the bottom. */
export function IssueComments({
  issueKey,
  canAdd,
  timeTracking,
}: {
  issueKey: string;
  canAdd: boolean;
  timeTracking: CommentTimeInfo;
}) {
  const { t } = useTranslation();
  const comments = useComments(issueKey);
  const invalidate = useInvalidateComments(issueKey);
  const [draft, setDraft] = useState('');
  const [timeDraft, setTimeDraft] = useState('');
  const time = useTimeValue(timeDraft);
  // Time required and no cost rate: the editor is disabled, never hidden, with who can help.
  const blocked = !timeTracking.canComment;
  const timeMissing = !!time.error || (timeTracking.required && time.minutes == null);
  const canSubmit = !!draft.trim() && !blocked && !timeMissing;
  const attachments = useAttachments(issueKey).data;
  // Issues made from a mail: a comment can also be mailed to the sender. Internal is the default.
  const sender = useMailSender(issueKey).data;
  const [external, setExternal] = useState(false);
  const toSender = !!sender?.address && external;
  // A suggestion of the AI server in the box: its sources and so on, until the box is emptied.
  const [suggestion, setSuggestion] = useState<AiSuggestion | null>(null);
  const [suggesting, setSuggesting] = useState(false);

  const add = useMutation({
    mutationFn: (body: string) =>
      post<CommentResponse>(`/api/v1/issues/${seg(issueKey)}/comments`, {
        body,
        external: toSender,
        timeSpentMinutes: time.minutes ?? undefined,
      }),
    onSuccess: () => {
      setDraft('');
      setTimeDraft('');
      setExternal(false);
      setSuggestion(null);
      invalidate();
    },
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  if (comments.isPending) return <PageLoader />;
  if (comments.isError) return <ErrorAlert error={comments.error} />;

  // Answers by e-mail go right below the external comment they answer; the rest in order.
  const ids = new Set(comments.data.map((c) => c.id));
  const threaded = (c: CommentResponse) => c.received && c.replyToCommentId != null && ids.has(c.replyToCommentId);
  const answers = new Map<number, CommentResponse[]>();
  for (const c of comments.data) {
    if (threaded(c)) answers.set(c.replyToCommentId!, [...(answers.get(c.replyToCommentId!) ?? []), c]);
  }

  return (
    <Stack>
      {comments.data.length === 0 && (
        <Text c="dimmed" size="sm">
          {t('comment.empty')}
        </Text>
      )}
      {comments.data
        .filter((c) => !threaded(c))
        .map((comment) => (
          <Fragment key={comment.id}>
            <Comment issueKey={issueKey} comment={comment} timeRequired={timeTracking.required} />
            {answers.get(comment.id)?.map((answer) => (
              <Group key={answer.id} gap={6} wrap="nowrap" align="flex-start" pl={{ base: 8, sm: 24 }} mt={-6}>
                <IconCornerDownRight
                  size={20}
                  color="var(--mantine-color-blue-6)"
                  style={{ flexShrink: 0, marginTop: 12 }}
                  aria-label={t('comment.answerTo')}
                />
                <Box style={{ flex: 1, minWidth: 0 }}>
                  <Comment issueKey={issueKey} comment={answer} timeRequired={timeTracking.required} />
                </Box>
              </Group>
            ))}
          </Fragment>
        ))}
      {canAdd && (
        <Stack gap="xs">
          {sender?.address && (
            <SegmentedControl
              size="xs"
              color={external ? 'orange' : undefined}
              value={external ? 'external' : 'internal'}
              onChange={(v) => setExternal(v === 'external')}
              data={[
                { value: 'internal', label: t('comment.internal') },
                { value: 'external', label: t('comment.toSender', { address: sender.address }) },
              ]}
              style={{ alignSelf: 'flex-start', maxWidth: '100%' }}
            />
          )}
          {toSender && (
            <Alert color={sender.canSend ? 'orange' : 'red'} p="xs" icon={<IconMail size={16} />}>
              <Text size="sm">
                {sender.canSend
                  ? t('comment.toSenderHelp', { address: sender.address })
                  : t('comment.mailNotConfigured')}
              </Text>
            </Alert>
          )}
          {!toSender && !blocked && (
            <AiDraftButton
              issueKey={issueKey}
              draft={draft}
              onText={setDraft}
              onSuggestion={setSuggestion}
              onBusy={setSuggesting}
            />
          )}
          <MarkdownEditor
            placeholder={t('comment.placeholder')}
            aria-label={t('comment.add')}
            minRows={7}
            resizable
            maxLength={MAX_LENGTH}
            value={draft}
            onChange={(v) => {
              setDraft(v);
              if (!v.trim()) setSuggestion(null);
            }}
            attachments={attachments}
            previewSize="sm"
            disabled={blocked || suggesting}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && (e.ctrlKey || e.metaKey) && canSubmit && !(toSender && !sender.canSend))
                add.mutate(draft);
            }}
          />
          {suggestion && draft.trim() && !toSender && <AiSuggestionLine suggestion={suggestion} />}
          <TimeSpentInput
            value={timeDraft}
            onChange={setTimeDraft}
            required={timeTracking.required}
            disabled={blocked}
          />
          <Group justify="space-between">
            <Text size="xs" c="dimmed">
              {t('comment.shortcut')}
            </Text>
            <Group gap={6} wrap="nowrap">
              {blocked && (
                <HelpHint
                  anchor="time-tracking"
                  label={
                    timeTracking.budgetManagers.length > 0
                      ? t('time.blocked', { names: timeTracking.budgetManagers.map((m) => m.displayName).join(', ') })
                      : t('time.blockedNoManagers')
                  }
                />
              )}
              <Button
                size="xs"
                color={toSender ? 'orange' : undefined}
                leftSection={toSender ? <IconMail size={14} /> : undefined}
                disabled={!canSubmit || (toSender && !sender.canSend)}
                loading={add.isPending}
                onClick={() => add.mutate(draft)}
              >
                {toSender ? t('comment.send') : t('comment.add')}
              </Button>
            </Group>
          </Group>
        </Stack>
      )}
    </Stack>
  );
}

function useInvalidateComments(issueKey: string) {
  const queryClient = useQueryClient();
  return () => {
    void queryClient.invalidateQueries({ queryKey: keys.comments(issueKey) });
    void queryClient.invalidateQueries({ queryKey: keys.watchers(issueKey) });
    void queryClient.invalidateQueries({ queryKey: keys.issue(issueKey), exact: true });
    void queryClient.invalidateQueries({ queryKey: keys.issueTime(issueKey) });
    void queryClient.invalidateQueries({ queryKey: keys.history(issueKey) });
  };
}

function Comment({
  issueKey,
  comment,
  timeRequired,
}: {
  issueKey: string;
  comment: CommentResponse;
  timeRequired: boolean;
}) {
  const { t, i18n } = useTranslation();
  const invalidate = useInvalidateComments(issueKey);
  const attachments = useAttachments(issueKey).data;
  const [editing, setEditing] = useState<string | null>(null);
  // Budget managers may correct the time of any comment, without editing its text.
  const [editingTime, setEditingTime] = useState<string | null>(null);
  const time = useTimeValue(editingTime ?? '');
  const timeChanged = editingTime !== null && time.minutes !== (comment.timeSpentMinutes ?? null);
  const timeInvalid =
    editingTime !== null && (!!time.error || (timeRequired && time.minutes == null && comment.timeSpentMinutes != null));
  const [showQuoted, setShowQuoted] = useState(false);
  const [splitting, setSplitting] = useState(false);
  const canSplit = comment.received && !comment.splitIssueKey;
  const path = `/api/v1/issues/${seg(issueKey)}/comments/${comment.id}`;

  const save = useMutation({
    mutationFn: async (body: string | null) => {
      if (body !== null && body !== comment.body) await patch<CommentResponse>(path, { body, version: comment.version });
      if (timeChanged) await put<CommentResponse>(`${path}/time`, { timeSpentMinutes: time.minutes });
    },
    onSuccess: () => {
      setEditing(null);
      setEditingTime(null);
      invalidate();
    },
    onError: (e) => {
      const conflict = e instanceof ApiError && e.status === 409;
      notifications.show({
        color: conflict ? 'orange' : 'red',
        title: conflict ? t('issue.conflictTitle') : t('error.title'),
        message: conflict ? t('comment.conflict') : e.message,
      });
      if (conflict) invalidate();
    },
  });

  const remove = useMutation({
    mutationFn: () => del(path),
    onSuccess: invalidate,
    onError: (e) => notifications.show({ color: 'red', title: t('error.title'), message: e.message }),
  });

  const author = comment.author?.displayName ?? t('history.system');
  const edited = comment.updatedAt !== comment.createdAt;
  const startEditing = () => {
    if (comment.canEdit) setEditing(comment.body);
    if (comment.canEditTime) setEditingTime(timeText(comment.timeSpentMinutes));
  };
  const isEditing = editing !== null || editingTime !== null;
  const cancel = () => {
    setEditing(null);
    setEditingTime(null);
  };

  return (
    <Paper
      withBorder
      p="sm"
      radius="sm"
      style={comment.received ? { borderLeft: '3px solid var(--mantine-color-blue-5)' } : undefined}
    >
      {splitting && <SplitAnswerModal issueKey={issueKey} comment={comment} onClose={() => setSplitting(false)} />}
      <Group justify="space-between" wrap="nowrap" align="flex-start">
        <Group gap={8} wrap="nowrap">
          <Avatar size={26} radius="xl" color="blue">
            {initials(author)}
          </Avatar>
          <div>
            <Text size="sm" fw={500}>
              {author}
            </Text>
            <Text size="xs" c="dimmed" title={edited ? formatDateTime(comment.updatedAt, i18n.language) : undefined}>
              {formatDateTime(comment.createdAt, i18n.language)}
              {edited && ` · ${t('comment.edited')}`}
            </Text>
          </div>
          {comment.timeSpentMinutes != null && (
            <Tooltip label={t('time.spent', { time: formatTimeSpent(comment.timeSpentMinutes) })}>
              <Group gap={3} wrap="nowrap" c="dimmed" aria-label={t('time.spent', { time: formatTimeSpent(comment.timeSpentMinutes) })}>
                <IconClock size={14} />
                <Text size="xs">{formatTimeSpent(comment.timeSpentMinutes)}</Text>
              </Group>
            </Tooltip>
          )}
          {comment.received && (
            <Tooltip label={t('comment.receivedHelp')} multiline w={260}>
              <Badge size="sm" variant="light" color="blue" leftSection={<IconMailForward size={12} />}>
                {t('comment.received')}
              </Badge>
            </Tooltip>
          )}
          {comment.external && (
            <Tooltip label={t('comment.externalHelp')} multiline w={260}>
              <Badge size="sm" variant="light" color="orange" leftSection={<IconMail size={12} />}>
                {t('comment.external')}
              </Badge>
            </Tooltip>
          )}
        </Group>
        {(comment.canEdit || comment.canEditTime || comment.canDelete || canSplit) && !isEditing && (
          <Menu position="bottom-end">
            <Menu.Target>
              <ActionIcon variant="subtle" color="gray" aria-label={t('common.more')}>
                <IconDots size={16} />
              </ActionIcon>
            </Menu.Target>
            <Menu.Dropdown>
              {canSplit && (
                <Menu.Item leftSection={<IconArrowsSplit2 size={16} />} onClick={() => setSplitting(true)}>
                  {t('comment.split.action')}
                </Menu.Item>
              )}
              {comment.canEdit && (
                <Menu.Item leftSection={<IconPencil size={16} />} onClick={startEditing}>
                  {t('common.edit')}
                </Menu.Item>
              )}
              {!comment.canEdit && comment.canEditTime && (
                <Menu.Item leftSection={<IconClock size={16} />} onClick={startEditing}>
                  {t('time.change')}
                </Menu.Item>
              )}
              {comment.canDelete && (
                <Menu.Item
                  color="red"
                  leftSection={<IconTrash size={16} />}
                  onClick={() => {
                    if (window.confirm(t('comment.deleteConfirm'))) remove.mutate();
                  }}
                >
                  {t('common.delete')}
                </Menu.Item>
              )}
            </Menu.Dropdown>
          </Menu>
        )}
      </Group>
      {!isEditing ? (
        <Box mt="xs">
          <Markdown text={comment.body} attachments={attachments} size="sm" />
          {comment.quoted && (
            <>
              <Button
                variant="subtle"
                color="gray"
                size="compact-xs"
                mt={4}
                leftSection={showQuoted ? <IconChevronDown size={14} /> : <IconChevronRight size={14} />}
                onClick={() => setShowQuoted((v) => !v)}
              >
                {showQuoted ? t('comment.hideQuoted') : t('comment.showQuoted')}
              </Button>
              <Collapse expanded={showQuoted}>
                <Box mt={4} pl="sm" c="dimmed" style={{ borderLeft: '2px solid var(--mantine-color-gray-4)' }}>
                  <Markdown text={comment.quoted} size="sm" />
                </Box>
              </Collapse>
            </>
          )}
          {comment.splitIssueKey && (
            <Group gap={4} mt={6}>
              <IconArrowsSplit2 size={14} color="var(--mantine-color-dimmed)" />
              <Text size="xs" c="dimmed">
                {t('comment.split.splitInto')}{' '}
                <Anchor component={Link} to={`/browse/${comment.splitIssueKey}`} size="xs">
                  {comment.splitIssueKey}
                </Anchor>
              </Text>
            </Group>
          )}
        </Box>
      ) : (
        <Stack gap="xs" mt="xs">
          {editing !== null ? (
            <MarkdownEditor
              minRows={7}
              resizable
              maxLength={MAX_LENGTH}
              value={editing}
              onChange={setEditing}
              aria-label={t('common.edit')}
              attachments={attachments}
              previewSize="sm"
              autoFocus
            />
          ) : (
            <Markdown text={comment.body} attachments={attachments} size="sm" />
          )}
          {editingTime !== null && (
            <TimeSpentInput
              value={editingTime}
              onChange={setEditingTime}
              required={timeRequired && comment.timeSpentMinutes != null}
              onSubmit={() => !timeInvalid && save.mutate(editing)}
            />
          )}
          <Group justify="flex-end" gap="xs">
            <Button size="xs" variant="default" onClick={cancel}>
              {t('common.cancel')}
            </Button>
            <Button
              size="xs"
              disabled={(editing !== null && !editing.trim()) || timeInvalid}
              loading={save.isPending}
              onClick={() => save.mutate(editing)}
            >
              {t('common.save')}
            </Button>
          </Group>
        </Stack>
      )}
    </Paper>
  );
}
