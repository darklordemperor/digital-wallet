/**
 * One formatter for every THB amount on screen and in the PNG receipt (Canvas cannot use Angular pipes).
 *
 * Display only: amounts are never parsed back. Decimal strings are passed to Intl.NumberFormat as strings,
 * which formats them exactly, so a NUMERIC(19,2) value is not rounded through a float on the way.
 */
export type ThbDisplay = 'code' | 'symbol' | 'none';

export interface ThbFormatOptions {
  /** code: "1,500.00 THB" (default) · symbol: "฿1,500.00" · none: "1,500.00" (column already says THB) */
  display?: ThbDisplay;
  /** BCP 47 locale; Angular passes LOCALE_ID. */
  locale?: string;
}

export const EMPTY_AMOUNT = '—';

const DECIMAL = /^-?\d+(\.\d+)?$/;
const formatters = new Map<string, Intl.NumberFormat>();

function formatter(locale: string, symbol: boolean): Intl.NumberFormat {
  const key = `${locale}|${symbol}`;
  let nf = formatters.get(key);
  if (!nf) {
    nf = new Intl.NumberFormat(locale, {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
      ...(symbol ? { style: 'currency', currency: 'THB', currencyDisplay: 'narrowSymbol' } : {}),
    });
    formatters.set(key, nf);
  }
  return nf;
}

export function formatThb(
  value: number | string | null | undefined,
  { display = 'code', locale = 'en-US' }: ThbFormatOptions = {},
): string {
  if (value === null || value === undefined || value === '') {
    return EMPTY_AMOUNT;
  }
  let amount: number | string;
  if (typeof value === 'string') {
    const trimmed = value.trim();
    if (!DECIMAL.test(trimmed)) {
      return EMPTY_AMOUNT;
    }
    amount = trimmed;
  } else {
    if (!Number.isFinite(value)) {
      return EMPTY_AMOUNT;
    }
    amount = value;
  }
  // Intl.NumberFormat accepts decimal strings (ES2023) and keeps every digit; the lib typing lags behind.
  const nf = formatter(locale, display === 'symbol');
  const text = nf.format(amount as unknown as number);
  return display === 'code' ? `${text} THB` : text;
}
