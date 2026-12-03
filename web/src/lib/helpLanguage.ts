// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

/** A file of a guide as the server shows it (HelpPart of the API). */
export interface GuidePart {
  file: string;
  language: string;
  outdated: boolean;
}

/**
 * Which files of a guide need a note for a reader in another language than English
 * (docs/plan-help-i18n.md): those shown in English, and translations of an older English
 * version. `translated` is false when no file is translated at all.
 */
export function guideState<P extends GuidePart>(parts: P[]) {
  const untranslated = parts.filter((p) => p.language === 'en');
  const outdated = parts.filter((p) => p.language !== 'en' && p.outdated);
  return { translated: untranslated.length < parts.length, untranslated, outdated };
}

/** A language's name in that language, with a capital: "Nederlands", "English". */
export function languageName(code: string): string {
  let name = code;
  try {
    name = new Intl.DisplayNames([code], { type: 'language' }).of(code) ?? code;
  } catch {
    // not a valid language tag: show the code
  }
  return name.charAt(0).toLocaleUpperCase(code) + name.slice(1);
}
