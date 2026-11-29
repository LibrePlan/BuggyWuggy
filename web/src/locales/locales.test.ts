// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

// Every shipped translation of the web interface is complete, and the interface has no texts
// outside the translations (docs/plan-i18n.md, section 5). The server's texts are checked by
// server/src/test/java/org/buggywuggy/language/TranslationsTest.java.

import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';
// The parser of Vite's bundler (oxc): it finds the JSX texts. TypeScript 7 has no JavaScript API.
import { parseSync } from 'rolldown/utils';
import { describe, expect, it } from 'vitest';

const LOCALES = new URL('.', import.meta.url).pathname;
const SRC = new URL('..', import.meta.url).pathname;
const PLURAL = /_(zero|one|two|few|many|other)$/;

type Tree = { [key: string]: string | Tree };

function flatten(tree: Tree, prefix = '', out: Record<string, string> = {}): Record<string, string> {
  for (const [key, value] of Object.entries(tree)) {
    const path = prefix ? `${prefix}.${key}` : key;
    if (typeof value === 'string') out[path] = value;
    else flatten(value, path, out);
  }
  return out;
}

const read = (code: string) => flatten(JSON.parse(readFileSync(join(LOCALES, `${code}.json`), 'utf8')) as Tree);
const placeholders = (text: string) => [...new Set([...text.matchAll(/\{\{\s*([\w.]+)[^}]*\}\}/g)].map((m) => m[1]))].sort();

/** The keys a language needs: plural keys get the forms of that language (Intl.PluralRules). */
function expectedKeys(english: Record<string, string>, code: string): string[] {
  const forms = new Intl.PluralRules(code).resolvedOptions().pluralCategories;
  const keys = new Set<string>();
  for (const key of Object.keys(english)) {
    if (PLURAL.test(key)) for (const form of forms) keys.add(key.replace(PLURAL, `_${form}`));
    else keys.add(key);
  }
  return [...keys].sort();
}

const translations = readdirSync(LOCALES)
  .filter((f) => f.endsWith('.json') && f !== 'en.json')
  .map((f) => f.slice(0, -'.json'.length));

describe('translations', () => {
  const english = read('en');

  it('include Dutch', () => {
    expect(translations).toContain('nl');
  });

  it.each(translations)('%s has every text, and no others', (code) => {
    expect(Object.keys(read(code)).sort()).toEqual(expectedKeys(english, code));
  });

  it.each(translations)('%s uses the same placeholders', (code) => {
    const translated = read(code);
    const wrong: string[] = [];
    for (const [key, text] of Object.entries(translated)) {
      const source = english[key] ?? english[key.replace(PLURAL, '_other')];
      if (source === undefined) continue;
      // A singular form may leave out {{count}} ("one issue").
      const want = placeholders(source).filter((p) => !(p === 'count' && PLURAL.test(key)));
      const have = placeholders(text).filter((p) => !(p === 'count' && PLURAL.test(key)));
      if (want.join() !== have.join()) wrong.push(`${key}: ${have.join()} instead of ${want.join()}`);
    }
    expect(wrong).toEqual([]);
  });
});

// --- texts outside the translations ------------------------------------------------------

function sources(dir: string): string[] {
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    if (statSync(path).isDirectory()) return sources(path);
    return path.endsWith('.tsx') && !path.endsWith('.test.tsx') ? [path] : [];
  });
}

/** Attributes that people read or hear; a literal text in them needs a translation as well. */
const TEXT_ATTRIBUTES = new Set(['label', 'title', 'placeholder', 'description', 'aria-label', 'alt', 'error']);

/**
 * Literal texts in JSX (between tags, or in a text attribute) with a word of at least two lower
 * case letters: abbreviations such as HTML or SHA-256 and example addresses need no translation.
 */
function literalTexts(file: string, code: string): string[] {
  const found: string[] = [];
  const add = (raw: unknown) => {
    const text = typeof raw === 'string' ? raw.replace(/\s+/g, ' ').trim() : '';
    if (/\p{Ll}{2,}/u.test(text) && !/^https?:\/\//.test(text) && !ALLOWED.has(text)) found.push(text);
  };
  const visit = (node: unknown): void => {
    if (Array.isArray(node)) return node.forEach(visit);
    if (!node || typeof node !== 'object') return;
    const n = node as { type?: string; value?: unknown; name?: { name?: unknown } };
    if (n.type === 'JSXText') add(n.value);
    if (n.type === 'JSXAttribute' && TEXT_ATTRIBUTES.has(String(n.name?.name))) {
      const value = n.value as { type?: string; value?: unknown } | null;
      if (value?.type === 'Literal') add(value.value);
    }
    for (const child of Object.values(node)) if (child && typeof child === 'object') visit(child);
  };
  const result = parseSync(file, code);
  if (result.errors.length) throw new Error(`${file}: ${result.errors[0]!.message}`);
  visit(result.program);
  return found;
}

/** Names that are the same in every language. */
const ALLOWED = new Set(['BuggyWuggy', 'AGPL', 'Markdown', 'YAML', 'TaskWarrior', 'OpenAPI', 'API']);

describe('the interface', () => {
  it('has no texts outside the translations', () => {
    const found = sources(SRC).flatMap((file) =>
      literalTexts(file, readFileSync(file, 'utf8')).map((text) => `${file.slice(SRC.length)}: ${text}`),
    );
    expect(found).toEqual([]);
  });
});
