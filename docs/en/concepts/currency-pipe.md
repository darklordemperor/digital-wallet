# Custom pipes and THB formatting

**English** · [ภาษาไทย](../../th/concepts/currency-pipe.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Localization and presentation

## Why does the wallet show two decimal places even for a whole amount?

A display pipe gives templates one way to render a baht amount. It accepts values returned by the API and passes them to a formatting function. The text a customer sees should never be reused as the amount sent to the server.

```mermaid
flowchart TD
    N0["Amount and display mode"] --> N1["THB pipe"]
    N2["Active locale"] --> N1 --> N3["Cached number formatter"] --> N4["Display text"]
```

## How the wallet implements it

[thb-currency.pipe.ts · L9–16](../../../frontend/src/app/shared/money/thb-currency.pipe.ts#L9-L16)

```typescript
@Pipe({ name: 'thbCurrency' })
export class ThbCurrencyPipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(value: number | string | null | undefined, display: ThbDisplay = 'code'): string {
    return formatThb(value, { display, locale: this.locale });
  }
}
```

The pipe takes the current Angular locale from dependency injection. A template can request the usual THB code or a symbol. Keeping that display choice outside the data model lets different screens reuse the same amount.

[thb-format.ts · L21–33](../../../frontend/src/app/shared/money/thb-format.ts#L21-L33)

```typescript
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
```

The helper caches Intl.NumberFormat objects by locale and symbol mode. Both modes use two fraction digits. The [value conversion](../../../frontend/src/app/shared/money/thb-format.ts#L35-L59) checks invalid inputs and preserves decimal strings through formatting.

## What to check

Compare this display rule with [the database money rule](money.md). A formatted value can look correct even if the original calculation is wrong. Test missing inputs and decimal strings as well as ordinary numbers.

---

Previous · [Language selection and URL handling](language-switching.md) · Next · [Responsive navigation with Tailwind](responsive-layout.md)
