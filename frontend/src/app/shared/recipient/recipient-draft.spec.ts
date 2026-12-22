import { describe, expect, it } from 'vitest';
import { formatPlaceholder, formatRecipientValue, toRecipientInput } from './recipient-draft';

describe('recipient-draft formatting and digit cap', () => {
  it('formats 10-digit Thai commercial bank accounts as xxx-x-xxxxx-x and caps extra digits', () => {
    expect(formatRecipientValue('BANK_ACCOUNT', '004', '1234567890', 10)).toBe('123-4-56789-0');
    expect(formatRecipientValue('BANK_ACCOUNT', '014', '12345678901234', 10)).toBe('123-4-56789-0');
    expect(formatRecipientValue('BANK_ACCOUNT', '004', '123-4-56789-0', 10)).toBe('123-4-56789-0');
    expect(formatPlaceholder('BANK_ACCOUNT', '004')).toBe('xxx-x-xxxxx-x');
  });

  it('formats 12-digit and 15-digit Thai specialized banks according to bank code', () => {
    // GSB (030): 4-4-4 or 4-4-4-3
    expect(formatRecipientValue('BANK_ACCOUNT', '030', '020123456789', 15)).toBe('0201-2345-6789');
    expect(formatRecipientValue('BANK_ACCOUNT', '030', '02012345678901299', 15)).toBe(
      '0201-2345-6789-012',
    );
    // GHB (033): 3-2-6-1
    expect(formatRecipientValue('BANK_ACCOUNT', '033', '08711006306499', 12)).toBe(
      '087-11-006306-4',
    );
    // BAAC (034): 3-1-5-3
    expect(formatRecipientValue('BANK_ACCOUNT', '034', '01031228983499', 12)).toBe(
      '010-3-12289-834',
    );
  });

  it('formats PromptPay mobile numbers as 08x-xxx-xxxx and normalizes +66', () => {
    expect(formatRecipientValue('PROMPTPAY_PHONE', null, '081234567899', 10)).toBe('081-234-5678');
    expect(formatRecipientValue('PROMPTPAY_PHONE', null, '+66812345678', 10)).toBe('081-234-5678');
    expect(formatPlaceholder('PROMPTPAY_PHONE', null)).toBe('08x-xxx-xxxx');
  });

  it('strips dashes when converting formatted draft to RecipientInput', () => {
    expect(
      toRecipientInput({ type: 'BANK_ACCOUNT', bankCode: '014', value: '123-4-56789-0' }),
    ).toEqual({ type: 'BANK_ACCOUNT', bankCode: '014', value: '1234567890' });
  });
});
