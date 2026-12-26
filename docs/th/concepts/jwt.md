# การใช้ JWT เป็น Access Token

[English](../../en/concepts/jwt.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## หลังเข้าสู่ระบบแล้ว API รู้ได้อย่างไรว่าใครส่งคำขอ?

Backend ออก JSON Web Token (JWT) ที่ลงลายเซ็นแล้ว Angular แนบ token ไปกับคำขอแบบ Bearer ก่อนที่ controller จะทำงานแทนลูกค้าได้ Backend จะตรวจลายเซ็นและอ่านตัวตนที่ระบุไว้ใน token

```mermaid
flowchart TD
    N0["Login"] --> N1["ลงนามคำร้องขอ"] --> N2["โทเค็นการยืนยันตัวตน"] --> N3["คำขอ Bearer"] --> N4["ยืนยันคำร้องขอที่ลงนามแล้ว"] --> N5["ผู้ใช้ที่ผ่านการยืนยันตัวตน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JwtTokenService.java · L51–66](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/JwtTokenService.java#L51-L66)

```java
public String generateAccessToken(User user, UUID sessionId) {
    Instant now = Instant.now(clock);
    Instant expiresAt = now.plusSeconds(properties.accessTokenTtlSeconds());
    return Jwts.builder()
            .header()
            .keyId(signingKey.id())
            .and()
            .subject(user.id().toString())
            .claim("email", user.email())
            .claim("role", user.role())
            .claim("sid", sessionId.toString())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiresAt))
            .signWith(signingKey.privateKey(), Jwts.SIG.RS256)
            .compact();
}
```

หัวข้อคือ ID ผู้ใช้ อีเมล บทบาท และ ID ของเซสชัน (`sid`) เป็นคำร้องเพิ่มเติม หัวข้อระบุคีย์การลงนาม และวันหมดอายุคำนวณจากอายุการใช้งานที่กำหนด การลงนามให้วิธีในการตรวจสอบคำร้อง โหลดยังคงอ่านได้ ดังนั้นโทเค็นเองต้องยังคงเป็นส่วนตัว

[JwtTokenService.java · L114–137](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/JwtTokenService.java#L114-L137)

```java
public Optional<AuthenticatedUser> parseAccessToken(String token) {
    try {
        Claims claims = Jwts.parser()
                // An unknown key id gives null, which rejects the token.
                .keyLocator(header -> publicKey(header.get("kid")))
                .clock(() -> Date.from(Instant.now(clock)))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        String email = claims.get("email", String.class);
        String role = claims.get("role", String.class);
        if (email == null || role == null) {
            return Optional.empty();
        }
        // Tokens of the previous version have no session.
        String sessionId = claims.get("sid", String.class);
        return Optional.of(
                new AuthenticatedUser(userId, email, role, sessionId == null ? null : UUID.fromString(sessionId)));
    } catch (JwtException | IllegalArgumentException ex) {
        return Optional.empty();
    }
}
```

ตัวแยกวิเคราะห์ค้นหาคีย์การตรวจสอบโดยใช้ ID คีย์และตรวจสอบคำร้องที่ลงนามเทียบกับนาฬิกาแอปพลิเคชัน โทเค็นที่ผิดปกติและฟิลด์ตัวตนที่จำเป็นที่ขาดหายไปผลิตผลลัพธ์ว่างเปล่า [ตัวกรองการตรวจสอบสิทธิ์](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/security/JwtAuthenticationFilter.java#L49-L65) ติดตั้งผู้หลักเพียงเมื่อสำเร็จ และเมื่อ[เซสชันของ token](server-sessions.md) ยังใช้งานได้

## วิธีตรวจสอบ

ติดตามผู้หลักไปยัง [TransferController](../../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java#L62-L69) ผู้ส่งมาจากการตรวจสอบความถูกต้อง แบบฟอร์มจัดเตรียมรายละเอียดการชำระเงิน สำหรับการต่ออายุเซสชัน ให้ติดตาม [การหมุนเวียน Refresh Token](refresh-tokens.md)

---

ก่อนหน้า · [รหัส TOTP และรหัสกู้คืนบัญชี](totp.md) · ถัดไป · [JWKS และการหมุนเวียนกุญแจลงนาม](jwks.md)
