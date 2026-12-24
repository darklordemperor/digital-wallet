# Functional route guards

**English** · [ภาษาไทย](../../th/concepts/route-guards.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular startup and routing

## Where does a signed-out visitor land after opening a receipt link?

A guard runs during navigation and returns permission to continue or a URL tree describing a redirect. The wallet uses separate decisions for sign-in, guest pages and account roles. A browser redirect improves navigation. The server independently authorizes requests.

```mermaid
flowchart TD
    N0["Protected route"] --> N1["Session known"]
    N1 --> N2["No"] --> N3["Login"]
    N1 --> N4["Yes"] --> N5["Check child role"]
    N5 --> N6["Allowed"] --> N7["Requested page"]
    N5 --> N8["Wrong role"] --> N9["Role home"]
```

## How the wallet implements it

[auth.guard.ts · L5–15](../../../frontend/src/app/core/guards/auth.guard.ts#L5-L15)

```typescript
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAuthenticated() ? true : router.createUrlTree(['/auth/login']);
};

export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAdmin() ? true : router.createUrlTree(['/dashboard']);
};
```

The shell checks for session information. The admin guard redirects a non-admin to Dashboard. Returning a URL tree lets the router manage the redirect as part of the navigation.

[auth.guard.ts · L17–31](../../../frontend/src/app/core/guards/auth.guard.ts#L17-L31)

```typescript
/** Customer-only routes: ADMIN accounts are monitoring-only and redirect to /admin. */
export const userOnlyGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAdmin() ? router.createUrlTree(['/admin']) : true;
};

export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.isAuthenticated()) {
    return true;
  }
  return router.createUrlTree([auth.isAdmin() ? '/admin' : '/dashboard']);
};
```

The customer-only guard redirects administrators to their area. The guest guard permits signed-out visitors and sends an already signed-in person to the appropriate home screen. The account page inherits the shell check without a customer-only guard.

## What to check

Read [the guard specs](../../../frontend/src/app/core/guards/auth.guard.spec.ts) and compare them with [server role rules](rbac.md). The guard can see remembered session metadata before a token is renewed. It cannot establish that an API request will succeed.

---

Previous · [Lazy routes and dynamic imports](lazy-loading.md) · Next · [Route parameters as component inputs](route-inputs.md)
