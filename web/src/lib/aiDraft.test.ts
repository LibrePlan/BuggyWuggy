// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { describe, expect, it } from 'vitest';
import { parseSse } from './aiDraft';

describe('parseSse', () => {
  it('splits complete events and keeps the rest for the next piece', () => {
    const { events, rest } = parseSse('event:sources\ndata:{"sources":[]}\n\nevent: delta\ndata: {"text":"Hi"}\n\nevent:del');
    expect(events).toEqual([
      { event: 'sources', data: '{"sources":[]}' },
      { event: 'delta', data: '{"text":"Hi"}' },
    ]);
    expect(rest).toBe('event:del');
  });

  it('joins data lines and accepts CRLF', () => {
    expect(parseSse('event:x\r\ndata:a\r\ndata:b\r\n\r\n').events).toEqual([{ event: 'x', data: 'a\nb' }]);
  });
});
