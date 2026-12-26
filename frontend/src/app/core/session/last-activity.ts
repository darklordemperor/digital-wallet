export const LAST_ACTIVITY_KEY = 'digital_wallet_last_activity';

/** When the user last did something in any tab, or null if unknown. */
export function lastActivity(): number | null {
  const value = Number(localStorage.getItem(LAST_ACTIVITY_KEY));
  // A time in the future (the clock was changed) would switch the limit off.
  return value > 0 ? Math.min(value, Date.now()) : null;
}

/** For the server, which has an idle limit too and sees requests, not people. */
export function idleSeconds(): number {
  return Math.floor((Date.now() - (lastActivity() ?? Date.now())) / 1000);
}
