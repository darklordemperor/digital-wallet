import { messageForCode } from './error-messages';

describe('messageForCode', () => {
  it('returns friendly text for catalogued codes', () => {
    expect(messageForCode('INSUFFICIENT_BALANCE')).toBe('Your balance is too low for this amount.');
    expect(messageForCode('DATABASE_BUSY')).toContain('Nothing was changed');
  });

  it('returns null for unknown or missing codes so the server detail is shown', () => {
    expect(messageForCode('WALLET_NOT_FOUND')).toBeNull();
    expect(messageForCode('SOMETHING_NEW')).toBeNull();
    expect(messageForCode(null)).toBeNull();
  });
});
