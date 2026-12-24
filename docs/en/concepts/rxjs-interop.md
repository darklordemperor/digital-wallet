# Converting Observables to Signals

**English** · [ภาษาไทย](../../th/concepts/rxjs-interop.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · RxJS and reactive state

## How does a stream of search results become a list the template can read?

The recipient autocomplete uses reactive form controls for input, RxJS to coordinate timing and a signal for the latest state. This keeps the timing decisions in the search function and the display decisions in the component.

```mermaid
flowchart TD
    N0["Query and bank controls"] --> N1["Observable search states"] --> N2["toSignal"] --> N3["Computed items"] --> N4["Visible list"]
```

## How the wallet implements it

[recipient-autocomplete.component.ts · L124–134](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L124-L134)

```typescript
protected readonly query = new FormControl('', { nonNullable: true });
protected readonly bank = new FormControl('', { nonNullable: true });

protected readonly state = toSignal(
  createRecipientSearch(
    this.query.valueChanges,
    this.bank.valueChanges.pipe(startWith('')),
    (q, b) => this.data.searchSaved(q, b),
  ),
  { initialValue: { status: 'idle' } as const },
);
```

The bank stream starts with an empty value so the customer can type before choosing a bank. The initial idle state also gives the template a usable value before any asynchronous result arrives.

[recipient-autocomplete.component.ts · L135–144](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L135-L144)

```typescript
protected readonly items = computed(() => {
  const s = this.state();
  return s.status === 'results' ? s.items : [];
});
protected readonly active = signal(-1);
private readonly dismissed = signal(false);
protected readonly open = computed(() => this.items().length > 0 && !this.dismissed());
protected readonly activeId = computed(() =>
  this.open() && this.active() >= 0 ? this.optionId(this.active()) : null,
);
```

The computed list exposes entries only in the results state. The component separately derives whether the list is open and which option is active. These small computations read signals instead of creating additional searches.

## What to check

Compare [the state type](../../../frontend/src/app/shared/recipient/recipient-search.ts#L17-L22) with the computed list. Idle, loading, error and empty all yield zero list items. The original state still distinguishes the messages the user should see.

---

Previous · [RxJS Observables and recipient search](rxjs.md) · Next · [Subscription cleanup with takeUntilDestroyed](subscription-cleanup.md)
