// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

/** The language picked on the login page, kept in the browser (docs/plan-i18n.md, section 1). */
export const CHOSEN_LANGUAGE_KEY = 'bw.language';
/** The language last shown, so the next start shows it right away instead of English first. */
export const LAST_LANGUAGE_KEY = 'bw.language.last';

export interface EnabledLanguage {
  code: string;
  isDefault: boolean;
}

function normalize(tag: string): string {
  return tag.trim().toLowerCase().replace(/_/g, '-');
}

/**
 * The first of {@code wanted} (most wanted first) that is in {@code codes}: per tag the exact
 * code, then its base language ({@code nl-BE} → {@code nl}), the same rule as the server's
 * LanguageService.match.
 */
export function matchLanguage(wanted: readonly (string | null | undefined)[], codes: readonly string[]): string | undefined {
  const available = codes.map(normalize);
  for (const raw of wanted) {
    if (!raw || !raw.trim() || raw.trim() === '*') continue;
    const tag = normalize(raw);
    const base = tag.split('-')[0] ?? tag;
    if (available.includes(tag)) return tag;
    if (available.includes(base)) return base;
  }
  return undefined;
}

/**
 * The language of the interface: the profile language, then the one chosen on the login page,
 * then the browser's languages, each only if enabled; otherwise the installation's default.
 */
export function pickLanguage(
  profile: string | null | undefined,
  chosen: string | null | undefined,
  browser: readonly string[],
  enabled: readonly EnabledLanguage[],
): string {
  const codes = enabled.map((l) => l.code);
  return (
    matchLanguage([profile], codes) ??
    matchLanguage([chosen], codes) ??
    matchLanguage(browser, codes) ??
    enabled.find((l) => l.isDefault)?.code ??
    'en'
  );
}

export function browserLanguages(): readonly string[] {
  if (typeof navigator === 'undefined') return [];
  return navigator.languages?.length ? navigator.languages : navigator.language ? [navigator.language] : [];
}

export function readStored(key: string): string | null {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}

export function writeStored(key: string, value: string | null): void {
  try {
    if (value) localStorage.setItem(key, value);
    else localStorage.removeItem(key);
  } catch {
    // Private mode or storage switched off: the choice just is not remembered.
  }
}
