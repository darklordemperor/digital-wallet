export type CardBrand = 'VISA' | 'MASTERCARD' | 'JCB';

/** Card network from the first digits typed (IIN ranges); null until it is recognisable. */
export function detectCardBrand(digits: string): CardBrand | null {
  if (digits.startsWith('4')) {
    return 'VISA';
  }
  if (/^(5[1-5]|222[1-9]|22[3-9]|2[3-6]|27[01]|2720)/.test(digits)) {
    return 'MASTERCARD';
  }
  if (/^35(2[89]|[3-8])/.test(digits)) {
    return 'JCB';
  }
  return null;
}

/** Logo path for a card brand (case-insensitive), or null for an unknown brand. */
export function cardBrandIcon(brand: string | null | undefined): string | null {
  switch (brand?.toUpperCase()) {
    case 'VISA':
      return '/cards/visa.svg';
    case 'MASTERCARD':
      return '/cards/mastercard.svg';
    case 'JCB':
      return '/cards/jcb.svg';
    default:
      return null;
  }
}

/** "4242424242424242" -> "4242 4242 4242 4242". */
export function formatCardNumber(digits: string): string {
  return digits.replace(/(\d{4})(?=\d)/g, '$1 ').trim();
}

/** "1230" -> "12/30" (typed digits only, so "1" stays "1"). */
export function formatExpiry(digits: string): string {
  return digits.length > 2 ? `${digits.slice(0, 2)}/${digits.slice(2)}` : digits;
}
