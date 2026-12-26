import type { components } from '../models/api-schema';

/**
 * Every code the backend can put in `ProblemDetail.code`, generated from the OpenAPI snapshot
 * (backend `ApiErrorCode` -> docs/openapi.json -> api-schema.d.ts). A misspelt or removed code below fails the build.
 */
export type ApiErrorCode = components['schemas']['ProblemDetail']['code'];

/**
 * User-facing text per code. Codes left out (mostly "not found" variants and admin-only states) show the
 * server's `detail`, which is already written for people. VALIDATION_ERROR always shows `detail`, which names the
 * field.
 */
const MESSAGES: Partial<Record<ApiErrorCode, string>> = {
  MISSING_HEADER: $localize`:@@err.MISSING_HEADER:The request was incomplete. Please try again.`,
  UNAUTHORIZED: $localize`:@@err.UNAUTHORIZED:Your session has ended. Please sign in again.`,
  INVALID_CREDENTIALS: $localize`:@@err.INVALID_CREDENTIALS:Email or password is incorrect.`,
  INVALID_REFRESH_TOKEN: $localize`:@@err.INVALID_REFRESH_TOKEN:Your session has ended. Please sign in again.`,
  INVALID_MFA_CHALLENGE: $localize`:@@err.INVALID_MFA_CHALLENGE:The sign-in step expired. Sign in again.`,
  PASSKEY_REJECTED: $localize`:@@err.PASSKEY_REJECTED:This passkey was not accepted. Use your password, or try again.`,
  FORBIDDEN: $localize`:@@err.FORBIDDEN:You do not have access to this action.`,
  MFA_REQUIRED: $localize`:@@err.MFA_REQUIRED:Enter the 6-digit code from your authenticator app.`,
  MFA_INVALID: $localize`:@@err.MFA_INVALID:That code is not valid. Use the current code from your app.`,
  INVALID_MFA_CODE: $localize`:@@err.INVALID_MFA_CODE:That code is not valid. Use the current code from your app.`,
  OTP_REQUIRED: $localize`:@@err.OTP_REQUIRED:Enter the one-time code we emailed you.`,
  OTP_INVALID: $localize`:@@err.OTP_INVALID:That one-time code is not valid.`,
  OTP_EXPIRED: $localize`:@@err.OTP_EXPIRED:That one-time code has expired. Request a new one.`,
  NOT_FOUND: $localize`:@@err.NOT_FOUND:This page or item could not be found.`,
  RECIPIENT_NOT_FOUND: $localize`:@@err.RECIPIENT_NOT_FOUND:No wallet is linked to that account or phone number.`,
  CONFLICT: $localize`:@@err.CONFLICT:Someone changed this at the same time. Refresh and try again.`,
  EMAIL_ALREADY_EXISTS: $localize`:@@err.EMAIL_ALREADY_EXISTS:An account with this email already exists.`,
  IDEMPOTENCY_KEY_CONFLICT: $localize`:@@err.IDEMPOTENCY_KEY_CONFLICT:This request was already sent with different details. Start again.`,
  TRANSFER_ALREADY_REVERSED: $localize`:@@err.TRANSFER_ALREADY_REVERSED:This transfer has already been reversed.`,
  INSUFFICIENT_BALANCE: $localize`:@@err.INSUFFICIENT_BALANCE:Your balance is too low for this amount.`,
  SELF_TRANSFER_NOT_ALLOWED: $localize`:@@err.SELF_TRANSFER_NOT_ALLOWED:You cannot transfer money to your own wallet.`,
  WALLET_FROZEN: $localize`:@@err.WALLET_FROZEN:This wallet is frozen. Contact support.`,
  CURRENT_PASSWORD_INCORRECT: $localize`:@@err.CURRENT_PASSWORD_INCORRECT:Your current password is incorrect.`,
  PASSWORD_UNCHANGED: $localize`:@@err.PASSWORD_UNCHANGED:Choose a password different from your current one.`,
  ACCOUNT_LOCKED: $localize`:@@err.ACCOUNT_LOCKED:Too many failed attempts. Your account is locked for a while.`,
  RATE_LIMITED: $localize`:@@err.RATE_LIMITED:Too many requests. Please wait a moment and try again.`,
  INTERNAL_ERROR: $localize`:@@err.INTERNAL_ERROR:Something went wrong on our side. Please try again.`,
  SERVICE_UNAVAILABLE: $localize`:@@err.SERVICE_UNAVAILABLE:The service is temporarily unavailable. Please try again shortly.`,
  DATABASE_BUSY: $localize`:@@err.DATABASE_BUSY:The system is busy. Nothing was changed; please try again.`,
};

export function messageForCode(code: string | null | undefined): string | null {
  return code ? (MESSAGES[code as ApiErrorCode] ?? null) : null;
}

export function isApiErrorCode(value: unknown): value is ApiErrorCode {
  return typeof value === 'string' && /^[A-Z][A-Z0-9_]+$/.test(value);
}
