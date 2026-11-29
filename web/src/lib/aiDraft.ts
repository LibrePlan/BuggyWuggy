// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { CSRF_HEADER, csrfToken, seg } from '../api/client';
import i18n from '../i18n';
import { ApiError, toApiError } from './apiError';

export interface AiSource {
  issueId: number;
  issueKey: string;
  summary: string;
  status?: string;
  resolution?: string | null;
  relevance?: number;
}

export interface AiConfidence {
  level: 'HIGH' | 'MEDIUM' | 'LOW' | 'NONE' | string;
  signals?: string[];
}

export type AiDraftEvent =
  | { type: 'sources'; sources: AiSource[] }
  | { type: 'queued'; position: number }
  | { type: 'delta'; text: string }
  | { type: 'done'; answerId: string; confidence?: AiConfidence }
  | { type: 'error'; code: string };

/** Splits a Server-Sent Events stream into its events (name and data). */
export function parseSse(buffer: string): { events: { event: string; data: string }[]; rest: string } {
  const events: { event: string; data: string }[] = [];
  const blocks = buffer.replace(/\r\n/g, '\n').split('\n\n');
  const rest = blocks.pop() ?? '';
  for (const block of blocks) {
    let event = 'message';
    const data: string[] = [];
    for (const line of block.split('\n')) {
      if (line.startsWith('event:')) event = line.slice(6).trim();
      else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''));
    }
    if (data.length) events.push({ event, data: data.join('\n') });
  }
  return { events, rest };
}

function toEvent(event: string, data: string): AiDraftEvent | null {
  let d: Record<string, unknown>;
  try {
    d = JSON.parse(data) as Record<string, unknown>;
  } catch {
    return null;
  }
  switch (event) {
    case 'sources':
      return { type: 'sources', sources: Array.isArray(d.sources) ? (d.sources as AiSource[]) : [] };
    case 'queued':
      return { type: 'queued', position: Number(d.position) || 0 };
    case 'delta':
      return typeof d.text === 'string' ? { type: 'delta', text: d.text } : null;
    case 'done':
      return { type: 'done', answerId: String(d.answerId ?? ''), confidence: d.confidence as AiConfidence | undefined };
    case 'error':
      return { type: 'error', code: typeof d.code === 'string' ? d.code : 'ai.unavailable' };
    default:
      return null;
  }
}

/**
 * Asks BuggyWuggy for a suggested internal comment on an issue and calls onEvent for each event
 * as it streams in. A refusal before the stream starts is thrown as ApiError.
 */
export async function streamDraft(
  issueKey: string,
  language: string,
  onEvent: (e: AiDraftEvent) => void,
  signal?: AbortSignal,
): Promise<void> {
  let response: Response;
  try {
    response = await fetch(`/api/v1/issues/${seg(issueKey)}/ai/draft-comment`, {
      method: 'POST',
      credentials: 'same-origin',
      signal,
      headers: {
        Accept: 'text/event-stream, application/problem+json, application/json',
        'Accept-Language': i18n.language,
        'Content-Type': 'application/json',
        [CSRF_HEADER]: await csrfToken(),
      },
      body: JSON.stringify({ language }),
    });
  } catch (e) {
    if (signal?.aborted) return;
    throw new ApiError(0, String(e), 'network');
  }
  if (!response.ok || !(response.headers.get('Content-Type') ?? '').includes('event-stream')) {
    throw toApiError(response.status, await response.json().catch(() => undefined));
  }
  const reader = response.body!.pipeThrough(new TextDecoderStream()).getReader();
  let buffer = '';
  for (;;) {
    const { value, done } = await reader.read();
    if (done) break;
    const parsed = parseSse(buffer + value);
    buffer = parsed.rest;
    for (const e of parsed.events) {
      const event = toEvent(e.event, e.data);
      if (event) onEvent(event);
    }
  }
}
