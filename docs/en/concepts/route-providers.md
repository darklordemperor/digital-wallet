# Route-scoped dependency injection

**English** · [ภาษาไทย](../../th/concepts/route-providers.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular startup and routing

## Why are admin services registered in a different file?

The wallet has general providers for ordinary customer features and a separate collection for back-office operations. Loading the admin route brings its registrations into the admin route tree. This keeps admin-specific wiring close to the screens that need it.

```mermaid
flowchart TD
    N0["Root providers"] --> N1["Admin route"] --> N2["Admin provider scope"]
    N2 --> N3["Admin repository binding"]
    N2 --> N4["Admin use cases"] --> N5["Admin component"]
```

## How the wallet implements it

[admin.routes.ts · L5–11](../../../frontend/src/app/admin.routes.ts#L5-L11)

```typescript
export default [
  {
    path: '',
    providers: provideAdminDomain(),
    loadComponent: () => import('./features/admin/admin.component').then((m) => m.AdminComponent),
  },
] satisfies Routes;
```

The nested route uses a providers array alongside its component loader. Components under this route can resolve those services. A sibling customer screen cannot rely on a provider registered only below the admin route.

[injection.admin.ts · L25–33](../../../frontend/src/app/injection.admin.ts#L25-L33)

```typescript
export function provideAdminDomain(): Provider[] {
  return [
    { provide: AdminRepository, useClass: AdminRepositoryImpl },
    useCase(ChangeDailyLimitUseCase, AdminRepository),
    useCase(ChangeWalletStatusUseCase, AdminRepository),
    useCase(DismissRiskAlertUseCase, AdminRepository),
    useCase(FreezeFromRiskAlertUseCase, AdminRepository),
    useCase(ListAdminTransactionsUseCase, AdminRepository),
    useCase(ListAdminWalletsUseCase, AdminRepository),
```

The factory binds AdminRepository to its implementation and registers use cases for limits, status changes and risk alerts. It uses the same constructor helper as [ordinary dependency injection](dependency-injection.md).

## What to check

Compare [the root registration](../../../frontend/src/app/app.config.ts#L34-L43) with the route registration. Provider visibility concerns which dependencies Angular can resolve. Admin permissions still depend on [the backend](rbac.md).

---

Previous · [Route parameters as component inputs](route-inputs.md) · Next · [Component lifecycle and cleanup](lifecycle.md)
