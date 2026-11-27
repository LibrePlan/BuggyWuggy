// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

/** Keys of process steps, as the server makes them (StepKeys.java, docs/plan-process-templates.md). */
export const STEP_KEY_MAX = 50;
export const STEP_KEY_PATTERN = /^[a-z0-9]+(-[a-z0-9]+)*$/;

/** "Prepare the laptop" → "prepare-the-laptop"; accents are dropped ("Één" → "een"). */
export function stepKeyFromSummary(summary: string): string {
  let key = summary
    .normalize('NFD')
    .replace(/\p{M}+/gu, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '');
  if (key.length > 40) key = key.substring(0, 40).replace(/-+$/, '');
  return key === '' ? 'step' : key;
}

export function validStepKey(key: string): boolean {
  return key.length <= STEP_KEY_MAX && STEP_KEY_PATTERN.test(key);
}
