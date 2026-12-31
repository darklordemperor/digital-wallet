# NgRx DevTools and state masking

**English** · [ภาษาไทย](../../th/concepts/ngrx-devtools.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · RxJS and reactive state

## What information is visible while debugging wallet state?

Store DevTools can record a history of state transitions and actions. A wallet payload may include names, email addresses and balances. The application configures a development-only integration and masks selected fields before sending snapshots to the tools.

```mermaid
flowchart TD
    N0["NgRx store"] --> N1["Development mode"] --> N2["State sanitizer"] --> N3["DevTools history"]
    N4["Dispatched action"] --> N5["Action sanitizer"] --> N3
```

## How the wallet implements it

[app.config.ts · L47–56](../../../frontend/src/app/app.config.ts#L47-L56)

```typescript
// DevTools only in development, with personal data masked. The production build replaces ngDevMode with
// false, so it also leaves the DevTools code out of the bundle; isDevMode() would keep it.
ngDevMode
  ? provideStoreDevtools({
      maxAge: 25,
      connectInZone: true,
      stateSanitizer: maskWalletState,
      actionSanitizer: maskWalletAction,
    })
  : [],
```

The provider is registered only in development mode and retains up to 25 history entries through maxAge. State and action snapshots have separate sanitizers because either can carry a wallet object.

[devtools-sanitizers.ts · L6–21](../../../frontend/src/app/core/state/wallet/devtools-sanitizers.ts#L6-L21)

```typescript
function maskWallet(wallet: Masked | null | undefined): Masked | null {
  return wallet ? { ...wallet, email: '***', fullName: '***', balance: '***' } : null;
}

export function maskWalletState(state: unknown): unknown {
  const s = state as { wallet?: { wallet?: Masked | null } } | null;
  if (!s?.wallet) {
    return state;
  }
  return { ...s, wallet: { ...s.wallet, wallet: maskWallet(s.wallet.wallet) } };
}

export function maskWalletAction(action: Action): Action {
  const a = action as Action & { wallet?: Masked };
  return a.wallet ? ({ ...a, wallet: maskWallet(a.wallet) } as Action) : action;
}
```

The sanitizer returns shallow copies with selected wallet fields replaced by asterisks. Code that uses the original state can still display the actual balance. The masking targets the wallet paths shown here, without covering every possible field in the application.

## What to check

Review the sanitizer whenever a new action carries personal data. Check both the action payload and resulting state. Browser network responses, application logs and other tools have separate visibility rules.

---

Previous · [RxJS marble tests and virtual time](marble-tests.md) · Next · [Angular i18n and localized builds](angular-i18n.md)
