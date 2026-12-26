# Idle sessions and signed-in devices

**English** · [ภาษาไทย](../../th/concepts/server-sessions.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Browser sessions

## The access token is valid for 15 minutes. Who ends a session that nobody uses?

The page renews its token by itself, so a renewal does not prove that somebody is there. The page therefore reports how long mouse and keyboard were still, and the server keeps the time of the last activity with the session. A stolen token has the same session, so ending the session also ends the token.

```mermaid
flowchart TD
    N0["Page renews"] --> N1["reports idle time"] --> N2["Server: last activity"]
    N2 --> N3["under 15 min"] --> N4["new token"]
    N2 --> N5["over"] --> N6["session ended"]
```

## How the wallet implements it

[IdleLimit.java · L22–41](../../../backend/src/main/java/com/example/wallet/identity/domain/model/IdleLimit.java#L22-L41)

```java
        Instant reported = now.minus(reportedIdle.isNegative() ? Duration.ZERO : reportedIdle);
        return reported.isAfter(known) ? reported : known;
    }

    public boolean isOver(Instant lastActive, Instant now) {
        return lastActive.plus(limit).isBefore(now);
    }

    /**
     * Without any word from the page for this long, the session is over whatever the page says now. An open page
     * reports at least every ten minutes while the user is active, so twice the limit leaves room for a pause.
     */
    public boolean wasSilentTooLong(Instant known, Instant now) {
        return isOver(known.plus(limit), now);
    }
}
```

The limit is a plain record without Spring. Activity never moves backwards, and a page that was silent for twice the limit cannot claim that the user is back.

[JwtAuthenticationFilter.java · L49–72](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/security/JwtAuthenticationFilter.java#L49-L72)

```java
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (header != null && header.startsWith(BEARER_PREFIX)) {
        String token = header.substring(BEARER_PREFIX.length()).trim();
        Optional<AuthenticatedUser> found;
        try {
            found = tokenService.parseAccessToken(token).filter(this::sessionIsActive);
        } catch (DataAccessException ex) {
            // A filter runs before the exception handlers. Ask them, so an outage is a 503 here as well.
            exceptionResolver.resolveException(request, response, null, ex);
            return;
        }
        found.ifPresent(user -> {
            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.role()));
            var authentication = new UsernamePasswordAuthenticationToken(user, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        });
    }
    filterChain.doFilter(request, response);
}

/** Without this, a device that was signed out from another one could go on until its access token expires. */
private boolean sessionIsActive(AuthenticatedUser user) {
    return user.sessionId() == null || refreshTokenRepository.isSessionActive(user.sessionId(), Instant.now(clock));
}
```

The access token names its session. The filter looks that session up on every request, which costs one query and makes signing out take effect at once, also from another device.

## What to check

Sign in with two browsers and open the account page. Sign the other browser out, then click something there: it goes to the sign-in page although its token has minutes left. What the page reports cannot be verified, so this protects a forgotten device and not against a thief. Read [reuse detection](refresh-reuse.md) for that.

---

Next · [Password reset and email links](email-links.md)
