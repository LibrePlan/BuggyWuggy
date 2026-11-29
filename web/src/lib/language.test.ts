// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import { describe, expect, it } from 'vitest';
import { matchLanguage, pickLanguage } from './language';

const enabled = [
  { code: 'en', isDefault: true },
  { code: 'nl', isDefault: false },
  { code: 'pt-br', isDefault: false },
];

describe('matchLanguage', () => {
  it('takes the exact code, then the base language, per wanted tag', () => {
    expect(matchLanguage(['nl-BE'], ['en', 'nl'])).toBe('nl');
    expect(matchLanguage(['pt_BR'], ['en', 'pt-br'])).toBe('pt-br');
    expect(matchLanguage(['fr-FR', 'fr', 'nl'], ['en', 'nl'])).toBe('nl');
    expect(matchLanguage(['*', '', null, undefined], ['en'])).toBeUndefined();
  });
});

describe('pickLanguage', () => {
  it('prefers the profile, then the login choice, then the browser, then the default', () => {
    expect(pickLanguage('nl', 'en', ['en-US'], enabled)).toBe('nl');
    expect(pickLanguage(null, 'nl', ['en-US'], enabled)).toBe('nl');
    expect(pickLanguage('', null, ['de-DE', 'nl-NL'], enabled)).toBe('nl');
    expect(pickLanguage(null, null, ['de-DE'], enabled)).toBe('en');
  });

  it('skips languages that are not enabled', () => {
    expect(pickLanguage('fr', 'de', ['es'], enabled)).toBe('en');
    expect(pickLanguage('fr', null, ['nl'], [{ code: 'nl', isDefault: true }])).toBe('nl');
  });

  it('falls back to English without enabled languages', () => {
    expect(pickLanguage('nl', null, [], [])).toBe('en');
  });
});
