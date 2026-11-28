// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { ActionIcon, Anchor, Badge, Button, Group, Text, Tooltip } from '@mantine/core';
import { IconSparkles, IconThumbDown, IconThumbUp } from '@tabler/icons-react';
import { useMutation } from '@tanstack/react-query';
import { useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { post } from '../api/client';
import { useAiStatus } from '../api/queries';
import type { AiConfidence, AiSource } from '../lib/aiDraft';
import { streamDraft } from '../lib/aiDraft';
import { ApiError } from '../lib/apiError';
import { reasonText } from '../pages/admin/AiServerPage';
import { HelpHint } from './HelpHint';

/** The suggestion shown under the comment box: its sources, confidence and answer id. */
export interface AiSuggestion {
  sources: AiSource[];
  confidence?: AiConfidence;
  answerId?: string;
}

/**
 * The AI button above the box for a new internal comment: fills the empty box with a suggestion
 * of the AI server. Not there without an AI server or the permission Use AI; disabled, with a
 * "?" that says why, when the box has text or the AI server is not ready. Nothing is posted.
 */
export function AiDraftButton({
  issueKey,
  draft,
  onText,
  onSuggestion,
  onBusy,
}: {
  issueKey: string;
  draft: string;
  onText: (text: string) => void;
  onSuggestion: (s: AiSuggestion | null) => void;
  onBusy: (busy: boolean) => void;
}) {
  const { t, i18n } = useTranslation();
  const status = useAiStatus();
  const [busy, setBusy] = useState(false);
  const [queued, setQueued] = useState(0);
  const abort = useRef<AbortController | null>(null);
  if (!status.data?.enabled) return null;

  const why = !status.data.available
    ? t('ai.notReady', { reason: reasonText(t, status.data.reason ?? 'ai.unavailable') })
    : draft.trim()
      ? t('ai.onlyEmpty')
      : null;

  async function run() {
    const controller = new AbortController();
    abort.current = controller;
    setBusy(true);
    onBusy(true);
    onSuggestion(null);
    let text = '';
    let suggestion: AiSuggestion = { sources: [] };
    try {
      await streamDraft(
        issueKey,
        i18n.language?.slice(0, 2) || 'en',
        (e) => {
          if (e.type === 'sources') suggestion = { sources: e.sources };
          else if (e.type === 'queued') setQueued(e.position);
          else if (e.type === 'delta') {
            setQueued(0);
            text += e.text;
            onText(text);
          } else if (e.type === 'done') {
            suggestion = { ...suggestion, confidence: e.confidence, answerId: e.answerId };
            onSuggestion(suggestion);
          } else if (e.type === 'error') {
            throw new ApiError(503, reasonText(t, e.code), e.code);
          }
        },
        controller.signal,
      );
    } catch (e) {
      onText('');
      onSuggestion(null);
      if (controller.signal.aborted) return;
      const { notifications } = await import('@mantine/notifications');
      notifications.show({ color: 'red', title: t('ai.failed'), message: e instanceof Error ? e.message : String(e) });
    } finally {
      setBusy(false);
      setQueued(0);
      onBusy(false);
      abort.current = null;
    }
  }

  return (
    <Group gap={6} wrap="nowrap">
      <Button
        size="compact-xs"
        variant="light"
        leftSection={<IconSparkles size={14} />}
        loading={busy}
        disabled={!!why}
        onClick={run}
      >
        {t('ai.button')}
      </Button>
      {busy && (
        <Text size="xs" c="dimmed">
          {queued ? t('ai.queued', { position: queued }) : t('ai.writing')}
          {' · '}
          <Anchor component="button" type="button" size="xs" onClick={() => abort.current?.abort()}>
            {t('common.cancel')}
          </Anchor>
        </Text>
      )}
      {why && !busy && <HelpHint label={why} />}
    </Group>
  );
}

const LEVEL_COLOR: Record<string, string> = { HIGH: 'green', MEDIUM: 'yellow', LOW: 'orange', NONE: 'gray' };

/** Under the comment box after a suggestion: its sources as links, the confidence, 👍/👎. */
export function AiSuggestionLine({ suggestion }: { suggestion: AiSuggestion }) {
  const { t } = useTranslation();
  const [rated, setRated] = useState<'UP' | 'DOWN' | null>(null);
  const rate = useMutation({
    mutationFn: (rating: 'UP' | 'DOWN') => post(`/api/v1/ai/answers/${suggestion.answerId}/feedback`, { rating }),
    onSuccess: (_, rating) => setRated(rating),
  });
  const level = suggestion.confidence?.level ?? 'NONE';
  return (
    <Group gap={6} wrap="wrap">
      <IconSparkles size={14} color="var(--mantine-color-dimmed)" />
      <Text size="xs" c="dimmed">
        {suggestion.sources.length ? t('ai.basedOn') : t('ai.noSources')}
      </Text>
      {suggestion.sources.map((s, i) => (
        <Tooltip key={s.issueId} label={s.summary} multiline maw={320}>
          <Anchor component={Link} to={`/browse/${s.issueKey}`} size="xs" target="_blank">
            [{i + 1}] {s.issueKey}
          </Anchor>
        </Tooltip>
      ))}
      <Badge size="xs" variant="light" color={LEVEL_COLOR[level] ?? 'gray'}>
        {t(`ai.confidence.${level}`, { defaultValue: level })}
      </Badge>
      {suggestion.answerId && (
        <Group gap={2}>
          <Tooltip label={t('ai.good')}>
            <ActionIcon
              size="sm"
              variant={rated === 'UP' ? 'light' : 'subtle'}
              color={rated === 'UP' ? 'green' : 'gray'}
              aria-label={t('ai.good')}
              loading={rate.isPending && rate.variables === 'UP'}
              onClick={() => rate.mutate('UP')}
            >
              <IconThumbUp size={14} />
            </ActionIcon>
          </Tooltip>
          <Tooltip label={t('ai.bad')}>
            <ActionIcon
              size="sm"
              variant={rated === 'DOWN' ? 'light' : 'subtle'}
              color={rated === 'DOWN' ? 'red' : 'gray'}
              aria-label={t('ai.bad')}
              loading={rate.isPending && rate.variables === 'DOWN'}
              onClick={() => rate.mutate('DOWN')}
            >
              <IconThumbDown size={14} />
            </ActionIcon>
          </Tooltip>
        </Group>
      )}
    </Group>
  );
}
