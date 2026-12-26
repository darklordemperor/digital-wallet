# Nested routes and router outlets

**English** · [ภาษาไทย](../../th/concepts/angular-routing.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular startup and routing

## Why does the navigation stay visible when Mali moves from Dashboard to History?

The router matches a URL to a tree of components. The root outlet can display the application shell. The shell contains a second outlet where the selected feature appears. Login and registration use a different branch.

```mermaid
flowchart TD
    N0["Root outlet"] --> N1["Auth branch"] --> N2["Login or registration"]
    N0 --> N3["Signed-in shell"] --> N4["Child outlet"]
    N4 --> N5["Dashboard"]
    N4 --> N6["History"]
```

## How the wallet implements it

[app.routes.ts · L41–51](../../../frontend/src/app/app.routes.ts#L41-L51)

```typescript
{
  path: '',
  component: AppShellComponent,
  canActivate: [authGuard],
  children: [
    {
      path: 'dashboard',
      canActivate: [userOnlyGuard],
      loadComponent: () =>
        import('./features/dashboard/dashboard.component').then((m) => m.DashboardComponent),
    },
```

The empty parent path adds no URL segment. It supplies AppShellComponent and requires the authentication guard. The dashboard child has its own role check. The [authentication branch](../../../frontend/src/app/app.routes.ts#L17-L39) sits outside this shell.

[app-shell.component.ts · L227–231](../../../frontend/src/app/layout/app-shell.component.ts#L227-L231)

```typescript
<main class="flex-1 pb-24 md:pb-10">
  <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-6 lg:py-8">
    <router-outlet />
  </div>
</main>
```

The child outlet sits inside the shared main area. Angular can leave the surrounding header and navigation in place while swapping the child. The [final routes](../../../frontend/src/app/app.routes.ts#L81-L90) handle the empty child URL and unmatched paths.

## What to check

Compare /history and /auth/login in [the route list](../../../frontend/src/app/app.routes.ts). A direct visit must first reach Angular through [the nginx fallback](spa-routing.md). A server 404 before Angular loads is a different problem from a guard redirect.

---

Previous · [Standalone components and bootstrap](angular-bootstrap.md) · Next · [Lazy routes and dynamic imports](lazy-loading.md)
