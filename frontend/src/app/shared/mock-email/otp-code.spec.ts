import { describe, expect, it } from 'vitest';
import { extractOtpCode } from './otp-code';

describe('extractOtpCode', () => {
  it('reads the 6-digit code from a mock OTP email', () => {
    expect(
      extractOtpCode('Your Digital Wallet one-time code is 482913.\nIt expires in 5 minutes.'),
    ).toBe('482913');
  });

  it('returns null when the body has no code', () => {
    expect(extractOtpCode('Money received from Bob.')).toBeNull();
  });

  it('ignores numbers that are not exactly six digits after the phrase', () => {
    expect(extractOtpCode('one-time code is 12345')).toBeNull();
  });
});
