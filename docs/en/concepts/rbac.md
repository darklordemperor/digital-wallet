# Role-based access control

**English** · [ภาษาไทย](../../th/concepts/rbac.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Identity and access

## Can an administrator use the customer transfer screen?

The wallet separates customer actions from administrative work. The interface directs users toward the right screens, and the API applies the permission decision to each protected request.

```mermaid
flowchart TD
    N0["Known role"] --> N1["Angular guard"] --> N2["Choose screen"]
    N3["Signed role"] --> N4["Spring authority"] --> N5["Endpoint rule"]
    N5 --> N6["ADMIN area"]
    N5 --> N7["USER money routes"]
```

## How the wallet implements it

[auth.guard.ts · L11–22](../../../frontend/src/app/core/guards/auth.guard.ts#L11-L22)

```typescript
export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAdmin() ? true : router.createUrlTree(['/dashboard']);
};

/** Customer-only routes: ADMIN accounts are monitoring-only and redirect to /admin. */
export const userOnlyGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAdmin() ? router.createUrlTree(['/admin']) : true;
};
```

The admin guard redirects a non-admin to the dashboard. The customer guard redirects administrators to their area. These checks make navigation predictable, but they run in the browser.

[SecurityConfig.java · L89–103](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L89-L103)

```java
auth.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");
// Retail money endpoints are strictly for customer accounts (USER); ADMIN is monitoring-only.
auth.requestMatchers(
                "/api/v1/wallets/**",
                "/api/v1/topups/**",
                "/api/v1/transfers/**",
                "/api/v1/bank-transfers/**",
                "/api/v1/transactions/**",
                "/api/v1/scheduled-transfers/**",
                "/api/v1/favorites/**",
                "/api/v1/cards/**",
                "/api/v1/summaries/**",
                "/api/v1/recipients/**",
                "/api/v1/me/aliases/**")
        .hasRole("USER");
```

Spring checks the role on the server. The admin route group requires ADMIN and the listed customer routes require USER. The [JWT filter](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/security/JwtAuthenticationFilter.java#L60-L64) converts the signed role into the Spring authority used here.

## What to check

Compare an unauthenticated request with one from a signed-in user who lacks the required role. Authentication answers who is calling. Authorization decides whether that person can use this endpoint.

---

Previous · [JWKS and signing key rotation](jwks.md) · Next · [Transfer OTP and payment approval](transfer-otp.md)
