# เซสชันที่ไม่มีการใช้งานและอุปกรณ์ที่ลงชื่อเข้าใช้

[English](../../en/concepts/server-sessions.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เซสชันในเบราว์เซอร์

## Access token มีอายุ 15 นาที แล้วใครเป็นคนจบเซสชันที่ไม่มีคนใช้?

หน้าเว็บต่ออายุ token เองอัตโนมัติ การต่ออายุจึงไม่ได้พิสูจน์ว่ายังมีคนอยู่หน้าจอ หน้าเว็บจึงต้องบอกว่าเมาส์และคีย์บอร์ดนิ่งมานานเท่าไร และเซิร์ฟเวอร์เก็บเวลาใช้งานล่าสุดไว้กับเซสชัน token ผูกอยู่กับเซสชัน เมื่อเซสชันจบ token ก็ใช้ไม่ได้ทันที

```mermaid
flowchart TD
    N0["หน้าเว็บต่ออายุ"] --> N1["บอกเวลาที่นิ่ง"] --> N2["เซิร์ฟเวอร์: ใช้งานล่าสุด"]
    N2 --> N3["ไม่ถึง 15 นาที"] --> N4["token ใหม่"]
    N2 --> N5["เกิน"] --> N6["จบเซสชัน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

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

กฎนี้เป็น record ธรรมดา ไม่ผูกกับ Spring เวลาใช้งานล่าสุดไม่ถอยหลัง และหน้าเว็บที่เงียบไปนานเป็นสองเท่าของกำหนด จะมาอ้างทีหลังว่าผู้ใช้กลับมาแล้วไม่ได้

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

Access token ระบุว่าเป็นของเซสชันไหน filter ค้นเซสชันนั้นทุกคำขอ แลกกับ query หนึ่งครั้ง การออกจากระบบจึงมีผลทันที แม้จะสั่งจากอุปกรณ์อื่น

## วิธีตรวจสอบ

ลงชื่อเข้าใช้จากสองเบราว์เซอร์แล้วเปิดหน้าบัญชี สั่งให้อีกเครื่องออกจากระบบ จากนั้นไปกดอะไรก็ได้ที่เครื่องนั้น จะถูกส่งไปหน้าลงชื่อเข้าใช้ ทั้งที่ token ยังเหลืออายุ ค่าที่หน้าเว็บรายงานนั้นตรวจสอบไม่ได้ กลไกนี้จึงกันกรณีลืมเครื่องทิ้งไว้ ไม่ได้กันคนขโมย token ซึ่งเป็นหน้าที่ของ[การตรวจ token ที่ถูกใช้ซ้ำ](refresh-reuse.md)

---

ถัดไป · [การตั้งรหัสผ่านใหม่และลิงก์ในอีเมล](email-links.md)
