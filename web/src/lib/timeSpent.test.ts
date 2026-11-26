// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { formatTimeSpent, parseTimeSpent } from './timeSpent';

// The same examples as the server's TimeSpentTest.
const cases = JSON.parse(
  readFileSync(new URL('../../../server/src/test/resources/time-spent-cases.json', import.meta.url), 'utf8'),
) as {
  parse: { input: string; hoursPerDay: number; minutes?: number; error?: string; argument?: string }[];
  format: { minutes: number; text: string }[];
};

describe('parseTimeSpent', () => {
  it.each(cases.parse)("'$input' at $hoursPerDay hours per day", (c) => {
    const parsed = parseTimeSpent(c.input, c.hoursPerDay);
    if (c.minutes !== undefined) {
      expect(parsed).toEqual({ minutes: c.minutes });
    } else {
      expect(parsed.minutes).toBeUndefined();
      expect(parsed.error).toBe(c.error);
      expect(parsed.argument).toBe(c.argument);
    }
  });
});

describe('formatTimeSpent', () => {
  it.each(cases.format)('$minutes minutes', (c) => {
    expect(formatTimeSpent(c.minutes)).toBe(c.text);
  });
});
