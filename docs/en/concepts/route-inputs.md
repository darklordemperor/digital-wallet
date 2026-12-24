# Route parameters as component inputs

**English** · [ภาษาไทย](../../th/concepts/route-inputs.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular startup and routing

## How does a receipt page know which transfer to load?

A receipt link contains a transfer identifier. The route declares a segment named id. Angular passes that route value to the matching component input because component input binding is enabled in [app.config.ts](../../../frontend/src/app/app.config.ts#L30-L31).

```mermaid
flowchart TD
    N0["Receipt URL"] --> N1["Match id segment"] --> N2["Required id input"] --> N3["Receipt facade"] --> N4["Receipt or error"]
```

## How the wallet implements it

[app.routes.ts · L46–51](../../../frontend/src/app/app.routes.ts#L46-L51)

```typescript
{
  path: 'transfer/receipt/:id',
  canActivate: [userOnlyGuard],
  loadComponent: () =>
    import('./features/receipt/receipt.component').then((m) => m.ReceiptComponent),
},
```

The colon in the path marks a variable segment. For /transfer/receipt/abc the router supplies the string abc. The example illustrates matching only. A real receipt still requires a valid identifier and permission to view it.

[receipt.component.ts · L252–253](../../../frontend/src/app/features/receipt/receipt.component.ts#L252-L253)

```typescript
/** Route parameter (component input binding). */
readonly id = input.required<string>();
```

The component declares a required string signal input. Its [initialization code](../../../frontend/src/app/features/receipt/receipt.component.ts#L276-L285) reads the input with id(), requests the receipt and prepares the image after success. It also handles an unavailable receipt.

## What to check

Distinguish first entry from navigating between two IDs on the same route. The current fetch is inside ngOnInit. If the router reuses the component, changing the input alone does not rerun that hook. Verify this case before relying on automatic refetching.

---

Previous · [Functional route guards](route-guards.md) · Next · [Route-scoped dependency injection](route-providers.md)
