# Lazy routes and dynamic imports

**English** · [ภาษาไทย](../../th/concepts/lazy-loading.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular startup and routing

## Does opening History also load every admin screen?

The route table can reference a function that imports a feature when the router needs it. This lets the browser defer work for pages the customer has not visited. The application uses separate patterns for individual screens and whole route groups.

```mermaid
flowchart TD
    N0["Router matches path"] --> N1["History"] --> N2["loadComponent"] --> N3["History component"]
    N0 --> N4["Admin"] --> N5["loadChildren"] --> N6["Admin routes"] --> N7["Admin component"]
```

## How the wallet implements it

[app.routes.ts · L40–51](../../../frontend/src/app/app.routes.ts#L40-L51)

```typescript
{
  path: 'history',
  canActivate: [userOnlyGuard],
  loadComponent: () =>
    import('./features/history/history.component').then((m) => m.HistoryComponent),
},
{
  path: 'transfer/receipt/:id',
  canActivate: [userOnlyGuard],
  loadComponent: () =>
    import('./features/receipt/receipt.component').then((m) => m.ReceiptComponent),
},
```

The History and Receipt routes each call a dynamic import and select a component from the returned module. A receipt can therefore be opened from a direct URL without first constructing the transfer screen.

[app.routes.ts · L63–67](../../../frontend/src/app/app.routes.ts#L63-L67)

```typescript
{
  path: 'admin',
  canActivate: [adminGuard],
  loadChildren: () => import('./admin.routes'),
},
```

The admin entry loads another route table. That table in turn [loads the admin component and its providers](../../../frontend/src/app/admin.routes.ts#L5-L11). A lazy component can still use state registered eagerly. For example, the root config registers the History reducer and effects.

## What to check

Inspect the browser Network panel on first navigation and on a repeat visit with caching enabled. Bundle splitting can share dependencies across routes. Avoid assuming a fixed number of downloaded files per page.

---

Previous · [Nested routes and router outlets](angular-routing.md) · Next · [Functional route guards](route-guards.md)
