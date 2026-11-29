// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import { LAST_LANGUAGE_KEY, browserLanguages, matchLanguage, readStored, writeStored } from './lib/language';
import en from './locales/en.json';

// English is built in and is the fallback for texts a translation lacks. Every other
// locales/<code>.json is found here by itself and downloaded only when that language is used
// (docs/translating.md).
export const resources = { en: { translation: en } } as const;

type Messages = { default: Record<string, unknown> };
const loaders = new Map(
  Object.entries(import.meta.glob<Messages>(['./locales/*.json', '!./locales/en.json'])).map(([path, load]) => [
    path.slice('./locales/'.length, -'.json'.length).toLowerCase(),
    load,
  ]),
);

/** The languages the web interface has a translation for. */
export const translatedLanguages: readonly string[] = ['en', ...loaders.keys()];

void i18n.use(initReactI18next).init({
  resources,
  lng: 'en',
  fallbackLng: 'en',
  interpolation: { escapeValue: false }, // React escapes already
  returnNull: false,
});

let latestRequest = 0;

/** Whether the web interface is translated into {@code code} (or its base language). */
export function hasTranslation(code: string): boolean {
  return matchLanguage([code], translatedLanguages) !== undefined;
}

/**
 * Shows the interface in {@code code}: loads its translation if there is one (texts without one
 * stay English, dates and numbers still follow the language) and sets {@code <html lang>}.
 */
export async function applyLanguage(code: string): Promise<void> {
  // Only the last request counts: a slow download for an earlier choice (e.g. the browser's
  // language before the profile was known) must not switch back afterwards.
  const request = ++latestRequest;
  const file = matchLanguage([code], translatedLanguages);
  if (file && file !== 'en' && !i18n.hasResourceBundle(file, 'translation')) {
    try {
      const messages = await loaders.get(file)!();
      i18n.addResourceBundle(file, 'translation', messages.default, true, true);
    } catch {
      // A failed download (e.g. a new release replaced the files): keep English texts.
    }
  }
  if (request !== latestRequest) return;
  if (i18n.language !== code) await i18n.changeLanguage(code);
  document.documentElement.lang = code;
  writeStored(LAST_LANGUAGE_KEY, code);
}

/**
 * The language to start with, before the server said which languages are enabled and what the
 * profile says: the last one shown, otherwise the browser's if translated. LanguageSync corrects it.
 */
export function startLanguage(): string {
  return readStored(LAST_LANGUAGE_KEY) ?? matchLanguage(browserLanguages(), translatedLanguages) ?? 'en';
}

export default i18n;
