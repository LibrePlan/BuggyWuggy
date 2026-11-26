// BuggyWuggy — open source, self-hosted issue tracker
// Copyright (C) 2026 The BuggyWuggy contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

/**
 * Time spent as people type it: `15h`, `13m`, `4d`, `1d 2h 30m`, `2h30m`, `1.5h`, `0,5d`, a bare
 * number (hours) or `0`. The same rules as the server (TimeSpent.java); both are tested against
 * server/src/test/resources/time-spent-cases.json.
 */

/** 999 hours: the most one comment can book. */
export const MAX_MINUTES = 999 * 60;

export type TimeSpentError =
  | 'time.empty'
  | 'time.negative'
  | 'time.invalid'
  | 'time.no-number'
  | 'time.missing-unit'
  | 'time.unknown-unit'
  | 'time.decimal-minutes'
  | 'time.duplicate-unit'
  | 'time.too-large';

export type ParsedTimeSpent =
  | { minutes: number; error?: undefined; argument?: undefined }
  | { minutes?: undefined; error: TimeSpentError; argument?: string };

const BARE = /^\d+(\.\d+)?$/;
const PART = /\s*(?:(\d+(?:\.\d+)?)\s*(\p{L}*)|(\p{L}+))\s*/uy;

/** A decimal number as an exact fraction: numerator over 10^scale. */
function decimal(text: string): { numerator: bigint; scale: number } {
  const [whole, fraction = ''] = text.split('.');
  return { numerator: BigInt(whole + fraction), scale: fraction.length };
}

/** Rounds numerator / 10^scale to the nearest whole number, halves up (as the server does). */
function round(numerator: bigint, scale: number): bigint {
  const denominator = 10n ** BigInt(scale);
  return (numerator * 2n + denominator) / (denominator * 2n);
}

function result(numerator: bigint, scale: number): ParsedTimeSpent {
  const minutes = round(numerator, scale);
  if (minutes > BigInt(MAX_MINUTES)) return { error: 'time.too-large' };
  return { minutes: Number(minutes) };
}

export function parseTimeSpent(text: string, hoursPerDay: number): ParsedTimeSpent {
  const input = text.trim().replaceAll(',', '.');
  if (input === '') return { error: 'time.empty' };
  if (input.startsWith('-')) return { error: 'time.negative' };
  if (BARE.test(input)) {
    const { numerator, scale } = decimal(input);
    return result(numerator * 60n, scale);
  }
  // The sum as an exact fraction over 10^scale.
  let total = 0n;
  let scale = 0;
  const units = new Set<string>();
  let at = 0;
  while (at < input.length) {
    PART.lastIndex = at;
    const part = PART.exec(input);
    if (!part || part[0].length === 0) return { error: 'time.invalid' };
    at = PART.lastIndex;
    const [, digits = '', unitText = '', bareUnit] = part;
    if (bareUnit !== undefined) return { error: 'time.no-number', argument: bareUnit };
    const unit = unitText.toLowerCase();
    if (unit === '') return { error: 'time.missing-unit', argument: digits };
    const perUnit = unit === 'd' ? BigInt(hoursPerDay * 60) : unit === 'h' ? 60n : unit === 'm' ? 1n : null;
    if (perUnit === null) return { error: 'time.unknown-unit', argument: unit };
    const number = decimal(digits);
    if (unit === 'm' && /\.\d*[1-9]/.test(digits)) return { error: 'time.decimal-minutes' };
    if (units.has(unit)) return { error: 'time.duplicate-unit', argument: unit };
    units.add(unit);
    // Bring both to the larger scale and add.
    const common = Math.max(scale, number.scale);
    total = total * 10n ** BigInt(common - scale) + number.numerator * perUnit * 10n ** BigInt(common - number.scale);
    scale = common;
  }
  return result(total, scale);
}

/** `32h`, `1h 30m`, `45m`, `0m`: hours and minutes, never days. */
export function formatTimeSpent(minutes: number): string {
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  if (hours === 0) return `${rest}m`;
  return rest === 0 ? `${hours}h` : `${hours}h ${rest}m`;
}
