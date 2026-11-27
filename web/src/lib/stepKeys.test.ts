import { describe, expect, it } from 'vitest';
import { stepKeyFromSummary, validStepKey } from './stepKeys';

describe('stepKeyFromSummary', () => {
  it('makes the same keys as the server', () => {
    expect(stepKeyFromSummary('Prepare the laptop')).toBe('prepare-the-laptop');
    expect(stepKeyFromSummary('Één review!')).toBe('een-review');
    expect(stepKeyFromSummary('???')).toBe('step');
    const long = stepKeyFromSummary('A very long summary that goes on and on and on and on and on');
    expect(long.length).toBeLessThanOrEqual(40);
    expect(validStepKey(long)).toBe(true);
  });

  it('checks keys', () => {
    expect(validStepKey('a-1')).toBe(true);
    expect(validStepKey('Bad_Key')).toBe(false);
    expect(validStepKey('-a')).toBe(false);
    expect(validStepKey('a'.repeat(51))).toBe(false);
  });
});
