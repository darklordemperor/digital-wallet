import { describe, expect, it } from 'vitest';
import { defaultStartLocal, localInputToIso } from './schedule-time';

describe('schedule time helpers', () => {
  it('rounds up to the next full hour in local time', () => {
    expect(defaultStartLocal(new Date(2027, 2, 1, 9, 30, 15))).toBe('2027-03-01T10:00');
    expect(defaultStartLocal(new Date(2027, 2, 1, 9, 0, 0))).toBe('2027-03-01T10:00');
  });

  it('rolls over to the next day', () => {
    expect(defaultStartLocal(new Date(2027, 11, 31, 23, 45))).toBe('2028-01-01T00:00');
  });

  it('converts a datetime-local value to a UTC instant', () => {
    expect(localInputToIso('2027-03-01T09:30')).toBe(new Date(2027, 2, 1, 9, 30).toISOString());
  });
});
