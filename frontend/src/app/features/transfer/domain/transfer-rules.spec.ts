import { describe, expect, it } from 'vitest';
import { Bank, SavedRecipient, TransferOtpRequest } from '../../../core/models/wallet.models';
import { isSavedRecipient, maxRecipientLength, needsCode, otpRecoveryFor } from './transfer-rules';

const otp = (method: TransferOtpRequest['method']) => ({ method }) as TransferOtpRequest;

describe('transfer rules', () => {
  it('needs a code for EMAIL / TOTP, or after the server asked for one', () => {
    expect(needsCode(otp('EMAIL'), false)).toBe(true);
    expect(needsCode(otp('TOTP'), false)).toBe(true);
    expect(needsCode(otp('NONE'), false)).toBe(false);
    expect(needsCode(null, false)).toBe(false);
    expect(needsCode(otp('NONE'), true)).toBe(true);
  });

  it('maps a rejected transfer to the OTP step to show next', () => {
    expect(otpRecoveryFor('MFA_REQUIRED')).toBe('reopen');
    expect(otpRecoveryFor('MFA_INVALID')).toBe('reopen');
    expect(otpRecoveryFor('OTP_REQUIRED')).toBe('reopen');
    expect(otpRecoveryFor('OTP_EXPIRED')).toBe('resend');
    expect(otpRecoveryFor('INSUFFICIENT_FUNDS')).toBeNull();
    expect(otpRecoveryFor(null)).toBeNull();
  });

  it('recognises a recipient that is already saved (bank code null and undefined are the same)', () => {
    const saved = [
      { type: 'BANK_ACCOUNT', bankCode: '014', value: '2222222222' },
      { type: 'PROMPTPAY_PHONE', bankCode: null, value: '0811111111' },
    ] as SavedRecipient[];
    expect(
      isSavedRecipient(saved, { type: 'BANK_ACCOUNT', bankCode: '014', value: '2222222222' }),
    ).toBe(true);
    expect(isSavedRecipient(saved, { type: 'PROMPTPAY_PHONE', value: '0811111111' })).toBe(true);
    expect(
      isSavedRecipient(saved, { type: 'BANK_ACCOUNT', bankCode: '004', value: '2222222222' }),
    ).toBe(false);
  });

  it('uses 10 digits for PromptPay and the longest account length of the bank', () => {
    const banks = [
      { code: '030', accountLengths: [12, 15] },
      { code: '014', accountLengths: [10] },
    ] as Bank[];
    expect(maxRecipientLength(banks, 'PROMPTPAY_PHONE', null)).toBe(10);
    expect(maxRecipientLength(banks, 'BANK_ACCOUNT', '030')).toBe(15);
    expect(maxRecipientLength(banks, 'BANK_ACCOUNT', '014')).toBe(10);
    expect(maxRecipientLength(banks, 'BANK_ACCOUNT', '999')).toBe(10);
  });
});
