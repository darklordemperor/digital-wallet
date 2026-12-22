import { describe, expect, it } from 'vitest';
import { parseDailyLimit, previousMonth, toggledWalletStatus } from './admin-rules';

describe('admin rules', () => {
  it('toggles between ACTIVE and FROZEN', () => {
    expect(toggledWalletStatus('ACTIVE')).toBe('FROZEN');
    expect(toggledWalletStatus('FROZEN')).toBe('ACTIVE');
  });

  it('reads an empty daily limit as "use the default"', () => {
    expect(parseDailyLimit(null)).toEqual({ ok: true, limit: null });
    expect(parseDailyLimit('')).toEqual({ ok: true, limit: null });
  });

  it('accepts a positive amount from a number or a string', () => {
    expect(parseDailyLimit(2000)).toEqual({ ok: true, limit: 2000 });
    expect(parseDailyLimit('150.50')).toEqual({ ok: true, limit: 150.5 });
  });

  it('rejects zero, negative and non-numeric limits', () => {
    for (const raw of [0, -5, 'abc', '0']) {
      expect(parseDailyLimit(raw)).toEqual({
        ok: false,
        error: 'Enter a positive amount or leave it empty.',
      });
    }
  });

  it('gives the previous month, across a year boundary', () => {
    expect(previousMonth(new Date(2026, 11, 20))).toBe('2026-11');
    expect(previousMonth(new Date(2027, 0, 5))).toBe('2026-12');
  });
});
