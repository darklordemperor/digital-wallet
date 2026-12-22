import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ThbCurrencyPipe } from './thb-currency.pipe';
import { EMPTY_AMOUNT, formatThb } from './thb-format';

describe('formatThb', () => {
  it('formats code, symbol and plain modes', () => {
    expect(formatThb(1500)).toBe('1,500.00 THB');
    expect(formatThb(1500, { display: 'symbol' })).toBe('฿1,500.00');
    expect(formatThb(1500, { display: 'none' })).toBe('1,500.00');
  });

  it('handles zero, negatives and two-decimal rounding', () => {
    expect(formatThb(0)).toBe('0.00 THB');
    expect(formatThb(-25.5, { display: 'none' })).toBe('-25.50');
    expect(formatThb(0.005, { display: 'none' })).toBe('0.01');
  });

  it('keeps every digit of a NUMERIC(19,2) decimal string (no float rounding)', () => {
    expect(formatThb('12345678901234567.89', { display: 'none' })).toBe(
      '12,345,678,901,234,567.89',
    );
    // The same value through Number loses the cents.
    expect(Number('12345678901234567.89').toFixed(2)).not.toBe('12345678901234567.89');
  });

  it('shows a dash for empty or invalid input', () => {
    for (const value of [null, undefined, '', 'abc', '1e5', Number.NaN, Infinity]) {
      expect(formatThb(value as never)).toBe(EMPTY_AMOUNT);
    }
  });

  it('uses Thai conventions for the th locale', () => {
    expect(formatThb(1500, { locale: 'th-TH', display: 'symbol' })).toBe('฿1,500.00');
    expect(formatThb(1500, { locale: 'th-TH' })).toBe('1,500.00 THB');
  });
});

describe('ThbCurrencyPipe', () => {
  it('formats with the injected LOCALE_ID', () => {
    TestBed.configureTestingModule({ providers: [{ provide: LOCALE_ID, useValue: 'de-DE' }] });
    const pipe = TestBed.runInInjectionContext(() => new ThbCurrencyPipe());

    expect(pipe.transform(1500)).toBe('1.500,00 THB');
    expect(pipe.transform('42', 'none')).toBe('42,00');
    expect(pipe.transform(null)).toBe(EMPTY_AMOUNT);
  });
});
