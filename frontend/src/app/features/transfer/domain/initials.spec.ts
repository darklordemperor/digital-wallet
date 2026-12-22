import { describe, expect, it } from 'vitest';
import { initials } from './initials';

describe('initials', () => {
  it('uses the first letters of the first two words', () => {
    expect(initials('alice somchai preecha')).toBe('AS');
  });

  it('uses one letter for a single word and ignores extra spaces', () => {
    expect(initials('  bob  ')).toBe('B');
  });

  it('falls back to U for an empty name', () => {
    expect(initials('   ')).toBe('U');
  });

  it('keeps masked names readable', () => {
    expect(initials('Bob N***')).toBe('BN');
  });
});
