// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later
import { describe, expect, it } from 'vitest';
import { guideState, languageName } from './helpLanguage';

const part = (file: string, language: string, outdated = false, machine = false) => ({
  file,
  language,
  outdated,
  machine,
});

describe('guideState', () => {
  it('sees a guide without translations as English only', () => {
    const s = guideState([part('user-guide.md', 'en'), part('taskwarrior.md', 'en')]);
    expect(s.translated).toBe(false);
    expect(s.untranslated).toHaveLength(2);
    expect(s.outdated).toHaveLength(0);
  });

  it('lists the files in English and the outdated translations', () => {
    const s = guideState([part('installation.md', 'nl', true), part('single-sign-on.md', 'en')]);
    expect(s.translated).toBe(true);
    expect(s.untranslated.map((p) => p.file)).toEqual(['single-sign-on.md']);
    expect(s.outdated.map((p) => p.file)).toEqual(['installation.md']);
  });

  it('needs no note for a complete, current translation', () => {
    const s = guideState([part('user-guide.md', 'nl'), part('taskwarrior.md', 'nl')]);
    expect(s).toEqual({ translated: true, untranslated: [], outdated: [], machine: [] });
  });

  it('lists machine translations, an outdated one only as outdated', () => {
    const s = guideState([part('user-guide.md', 'de', false, true), part('taskwarrior.md', 'de', true, true)]);
    expect(s.machine.map((p) => p.file)).toEqual(['user-guide.md']);
    expect(s.outdated.map((p) => p.file)).toEqual(['taskwarrior.md']);
  });
});

describe('languageName', () => {
  it('names a language in itself, with a capital', () => {
    expect(languageName('nl')).toBe('Nederlands');
    expect(languageName('en')).toBe('English');
    expect(languageName('uk')).toBe('Українська');
  });
});
