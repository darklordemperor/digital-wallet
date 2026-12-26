# HttpOnly cookies and CSRF

**English** · [ภาษาไทย](../../th/concepts/csrf.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Browser sessions

## Why are there two cookies related to session renewal?

The browser sends a refresh cookie automatically on matching requests. The wallet also asks Angular to return a separate value in a header for two cookie-based actions. This is the project’s cross-site request forgery check.

```mermaid
flowchart TD
    N0["Server sets cookies"] --> N1["HttpOnly refresh cookie"] --> N2["Browser sends cookie"]
    N0 --> N3["Readable XSRF cookie"] --> N4["Angular sends header"]
    N2 --> N5["Refresh or logout check"]
    N4 --> N5
```

## How the wallet implements it

[RefreshTokenCookie.java · L46–55](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/web/RefreshTokenCookie.java#L46-L55)

```java
private String cookie(String value, Duration maxAge) {
    return ResponseCookie.from(NAME, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Strict")
            .path(PATH)
            .maxAge(maxAge)
            .build()
            .toString();
}
```

The refresh cookie has HttpOnly, SameSite Strict, a configurable Secure flag and an auth-specific path. JavaScript does not read this cookie. The [cookie writer](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/web/RefreshTokenCookie.java#L36-L44) also creates a new CSRF value when renewing the session.

[SecurityConfig.java · L67–72](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L67-L72)

```java
        .requireCsrfProtectionMatcher(new OrRequestMatcher(
                PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.POST, "/api/v1/auth/refresh"),
                PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.POST, "/api/v1/auth/logout"))))
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
```

The Spring matcher targets POST requests for refresh and logout. The CSRF cookie is deliberately readable so Angular can copy XSRF-TOKEN into X-XSRF-TOKEN. Other protected wallet operations use the bearer credential.

## What to check

Compare [the CSRF cookie configuration](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L119-L130) with the refresh cookie. In local browser tools, inspect cookie names and flags without copying their values into screenshots or logs.

---

Previous · [Refresh token reuse detection](refresh-reuse.md) · Next · [Angular authentication interceptor](auth-interceptor.md)
