import { LOCALE_ID, Pipe, PipeTransform, inject } from '@angular/core';
import { ThbDisplay, formatThb } from './thb-format';

/**
 * `{{ amount | thbCurrency }}` -> "1,500.00 THB", `| thbCurrency: 'symbol'` -> "฿1,500.00",
 * `| thbCurrency: 'none'` -> "1,500.00". null / undefined / invalid -> "—". Pure: re-runs only when the
 * value or the mode changes. Uses LOCALE_ID, so the Thai build (T15-09) formats with Thai conventions.
 */
@Pipe({ name: 'thbCurrency' })
export class ThbCurrencyPipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(value: number | string | null | undefined, display: ThbDisplay = 'code'): string {
    return formatThb(value, { display, locale: this.locale });
  }
}
