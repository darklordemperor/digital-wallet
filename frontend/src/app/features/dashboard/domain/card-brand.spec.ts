import { describe, expect, it } from 'vitest';
import { cardBrandIcon, detectCardBrand, formatCardNumber, formatExpiry } from './card-brand';

describe('card brand helpers', () => {
  it('detects the network from the leading digits', () => {
    expect(detectCardBrand('4242')).toBe('VISA');
    expect(detectCardBrand('5555')).toBe('MASTERCARD');
    expect(detectCardBrand('2221')).toBe('MASTERCARD');
    expect(detectCardBrand('3530')).toBe('JCB');
    expect(detectCardBrand('3400')).toBeNull();
    expect(detectCardBrand('')).toBeNull();
  });

  it('maps a brand to its logo, case-insensitively', () => {
    expect(cardBrandIcon('visa')).toBe('/cards/visa.svg');
    expect(cardBrandIcon('MASTERCARD')).toBe('/cards/mastercard.svg');
    expect(cardBrandIcon('Jcb')).toBe('/cards/jcb.svg');
    expect(cardBrandIcon('AMEX')).toBeNull();
    expect(cardBrandIcon(null)).toBeNull();
  });

  it('groups card digits by four and formats the expiry as MM/YY', () => {
    expect(formatCardNumber('4242424242424242')).toBe('4242 4242 4242 4242');
    expect(formatCardNumber('42424')).toBe('4242 4');
    expect(formatExpiry('1')).toBe('1');
    expect(formatExpiry('12')).toBe('12');
    expect(formatExpiry('1230')).toBe('12/30');
  });
});
