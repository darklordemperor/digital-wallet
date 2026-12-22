import {
  AliasType,
  BankEntity,
  RecipientInput,
} from '../../domain/entities/recipient/recipient.entity';

/** What the user is typing; digits may still contain spaces or dashes. */
export interface RecipientDraft {
  type: AliasType;
  bankCode: string | null;
  value: string;
}

export const EMPTY_RECIPIENT: RecipientDraft = { type: 'BANK_ACCOUNT', bankCode: null, value: '' };

export function digitsOnly(value: string): string {
  return value.replace(/[\s-]/g, '');
}

/** Extracts digits only, normalizing a leading +66 to 0 for PromptPay phone numbers. */
export function extractDigits(type: AliasType, value: string): string {
  const trimmed = value.trim();
  if (type === 'PROMPTPAY_PHONE' && trimmed.startsWith('+66')) {
    return '0' + trimmed.slice(3).replace(/\D/g, '');
  }
  return trimmed.replace(/\D/g, '');
}

/** Standard dash groupings for Thai bank accounts and PromptPay mobile numbers. */
export function dashGroupsFor(type: AliasType, bankCode: string | null): number[] {
  if (type === 'PROMPTPAY_PHONE') {
    return [3, 3, 4]; // 08x-xxx-xxxx
  }
  switch (bankCode) {
    case '030': // GSB (12 or 15 digits)
      return [4, 4, 4, 3];
    case '033': // GHB (12 digits)
      return [3, 2, 6, 1];
    case '034': // BAAC (12 digits)
      return [3, 1, 5, 3];
    default: // Standard 10-digit Thai commercial banks
      return [3, 1, 5, 1];
  }
}

export function formatPlaceholder(type: AliasType, bankCode: string | null): string {
  if (type === 'PROMPTPAY_PHONE') {
    return '08x-xxx-xxxx';
  }
  const groups = bankCode === '030' ? [4, 4, 4] : dashGroupsFor(type, bankCode);
  return groups.map((len) => 'x'.repeat(len)).join('-');
}

/** Caps digits to maxDigits and inserts dashes using the bank's standard grouping. */
export function formatRecipientValue(
  type: AliasType,
  bankCode: string | null,
  rawValue: string,
  maxDigits: number,
): string {
  const digits = extractDigits(type, rawValue).slice(0, maxDigits);
  if (!digits) {
    return '';
  }
  const groups = dashGroupsFor(type, bankCode);
  const parts: string[] = [];
  let cursor = 0;
  for (const size of groups) {
    if (cursor >= digits.length) {
      break;
    }
    parts.push(digits.slice(cursor, cursor + size));
    cursor += size;
  }
  if (cursor < digits.length) {
    parts.push(digits.slice(cursor));
  }
  return parts.join('-');
}

/** Same rules as the backend RecipientDirectory; returns an error message or null when valid. */
export function validateRecipient(
  draft: RecipientDraft,
  banks: readonly BankEntity[],
): string | null {
  let digits = digitsOnly(draft.value);
  if (draft.type === 'PROMPTPAY_PHONE') {
    if (digits.startsWith('+66')) {
      digits = '0' + digits.slice(3);
    }
    return /^0[689]\d{8}$/.test(digits)
      ? null
      : 'Enter a 10-digit Thai mobile number starting with 06, 08 or 09.';
  }
  const bank = banks.find((b) => b.code === draft.bankCode);
  if (!bank) {
    return 'Select the recipient’s bank.';
  }
  if (!/^\d+$/.test(digits)) {
    return 'Account numbers contain digits only.';
  }
  if (!bank.accountLengths.includes(digits.length)) {
    return `${bank.shortName} account numbers have ${bank.accountLengths.join(' or ')} digits.`;
  }
  return null;
}

export function toRecipientInput(draft: RecipientDraft): RecipientInput {
  return draft.type === 'BANK_ACCOUNT'
    ? { type: 'BANK_ACCOUNT', bankCode: draft.bankCode, value: digitsOnly(draft.value) }
    : { type: 'PROMPTPAY_PHONE', value: digitsOnly(draft.value) };
}
