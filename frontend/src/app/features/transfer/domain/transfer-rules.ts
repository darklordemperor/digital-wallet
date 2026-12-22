import {
  BankEntity,
  RecipientInput,
  RecipientType,
  SavedRecipientEntity,
} from '../../../domain/entities/recipient/recipient.entity';
import { TransferOtpEntity } from '../../../domain/entities/transfer/transfer.entity';

/** Shown when a transfer attempt may or may not have moved money (connection dropped mid-request). */
export const OUTCOME_UNKNOWN_MESSAGE =
  'We could not confirm whether this transfer went through because the connection dropped. ' +
  'Press "Check transfer status": it re-sends the same request, so you can never be charged twice.';

/**
 * A code is needed unless the server said NONE (per-transfer codes switched off and the amount below
 * the step-up threshold), or the server already rejected an attempt for a missing / wrong code.
 */
export function needsCode(otpInfo: TransferOtpEntity | null, otpRequired: boolean): boolean {
  const method = otpInfo?.method;
  return otpRequired || method === 'EMAIL' || method === 'TOTP';
}

/**
 * What to do with the OTP step after a rejected transfer:
 * `reopen` = ask for a (new) code in the modal, `resend` = the code expired, send a fresh one.
 */
export type OtpRecovery = 'reopen' | 'resend' | null;

export function otpRecoveryFor(code: string | null): OtpRecovery {
  if (code === 'MFA_REQUIRED' || code === 'MFA_INVALID' || code === 'OTP_REQUIRED') {
    return 'reopen';
  }
  if (code === 'OTP_EXPIRED') {
    return 'resend';
  }
  return null;
}

/** True when this exact recipient (type, bank, account / phone) is already in the saved list. */
export function isSavedRecipient(
  saved: readonly SavedRecipientEntity[],
  input: RecipientInput,
): boolean {
  return saved.some(
    (s) =>
      s.type === input.type &&
      (s.bankCode ?? null) === (input.bankCode ?? null) &&
      s.value === input.value,
  );
}

/** Longest valid number for the recipient: 10 for a PromptPay phone, else the bank's longest account. */
export function maxRecipientLength(
  banks: readonly BankEntity[],
  type: RecipientType,
  bankCode: string | null,
): number {
  if (type === 'PROMPTPAY_PHONE') {
    return 10;
  }
  return Math.max(...(banks.find((b) => b.code === bankCode)?.accountLengths ?? [10]));
}
