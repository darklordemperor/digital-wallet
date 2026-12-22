import { describe, expect, it } from 'vitest';
import { periodStart } from './period';

describe('periodStart', () => {
  const now = new Date(2026, 11, 20, 15, 45, 30);

  it('starts today, 7 / 30 days back or on the 1st, always at local midnight', () => {
    expect(periodStart('today', now)).toEqual(new Date(2026, 11, 20, 0, 0, 0, 0));
    expect(periodStart('7d', now)).toEqual(new Date(2026, 11, 13, 0, 0, 0, 0));
    expect(periodStart('30d', now)).toEqual(new Date(2026, 10, 20, 0, 0, 0, 0));
    expect(periodStart('month', now)).toEqual(new Date(2026, 11, 1, 0, 0, 0, 0));
  });

  it('crosses a year boundary', () => {
    expect(periodStart('7d', new Date(2027, 0, 3, 8, 0))).toEqual(new Date(2026, 11, 27));
  });

  it('has no start for all time or a custom range, and does not change now', () => {
    const before = now.getTime();
    expect(periodStart('', now)).toBeNull();
    expect(periodStart('custom', now)).toBeNull();
    periodStart('month', now);
    expect(now.getTime()).toBe(before);
  });
});
