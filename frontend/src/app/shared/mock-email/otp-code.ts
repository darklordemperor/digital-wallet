/**
 * Pulls the 6-digit code out of a (mock) OTP email body, e.g.
 * "Your Digital Wallet one-time code is 482913." -> "482913". Null when the body has no code.
 */
export function extractOtpCode(body: string): string | null {
  return /one-time code is (\d{6})/.exec(body)?.[1] ?? null;
}
