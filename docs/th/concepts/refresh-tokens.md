# การหมุนเวียน Refresh Token

[English](../../en/concepts/refresh-tokens.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เซสชันในเบราว์เซอร์

## ลูกค้าใช้งานต่อได้อย่างไรเมื่อ Access Token หมดอายุ?

เบราว์เซอร์สามารถขอโทเค็นเข้าถึงใหม่โดยใช้ข้อมูลสุ่มที่เก็บไว้ในคุกกี้แยกต่างหาก เบ้าหลังเก็บบันทึกข้อมูลนั้นไว้เพื่อให้อายุสั้น เปลี่ยน หรือเพิกถอนได้ แต่ละครั้งที่มีการต่ออายุสำเร็จจะสร้างคู่ใหม่

```mermaid
flowchart TD
    N0["คุกกี้การรีเฟรช"] --> N1["Hash และล็อกบันทึกที่บันทึกไว้"] --> N2["ตรวจสอบความถูกต้อง"] --> N3["สร้างคู่ถัดไป"] --> N4["บันทึก hash การแทนที่"] --> N5["ยกเลิกบันทึกก่อนหน้า"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JwtTokenService.java · L79–94](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/JwtTokenService.java#L79-L94)

```java
public String generateRefreshToken() {
    byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
    secureRandom.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
}

@Override
public String hashRefreshToken(String rawRefreshToken) {
    try {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hashed = digest.digest(rawRefreshToken.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hashed);
    } catch (NoSuchAlgorithmException ex) {
        throw new IllegalStateException("SHA-256 algorithm not available", ex);
    }
}
```

ข้อมูลเครดิตรีเฟรชเป็นข้อมูลสุ่มที่เข้ารหัสสำหรับการขนส่ง เบ้าหลังคำนวณแฮช SHA-256 เพื่อค้นหา ต่างจากโทเค็นเข้าถึงที่ลงนาม ข้อมูลเครดิตนี้ไม่พกข้อมูลบทบาทหรือบัญชีของผู้ใช้

[RefreshTokenUseCase.java · L98–113](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCase.java#L98-L113)

```java
User user = userRepository.findById(stored.userId()).orElseThrow(InvalidRefreshTokenException::new);

String newAccessToken = tokenService.generateAccessToken(user, stored.sessionId());
String newRawRefreshToken = tokenService.generateRefreshToken();
String newRefreshTokenHash = tokenService.hashRefreshToken(newRawRefreshToken);
RefreshToken replacement = refreshTokenRepository.insert(new NewRefreshToken(
        user.id(),
        newRefreshTokenHash,
        newExpiresAt,
        stored.sessionId(),
        stored.sessionStartedAt(),
        lastActiveAt,
        stored.userAgent()));
refreshTokenRepository.rotate(stored.id(), replacement.id(), now);

return new RefreshResult(newAccessToken, newRawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds());
```

กรณีการใช้งานโหลดผู้ใช้ใหม่ ออกโทเค็นเข้าถึงใหม่ และแทรกแฮชรีเฟรชแทนที่ รายการใหม่คงเซสชันเดิม เวลาเริ่ม และเวลาใช้งานล่าสุดไว้ และรายการเก่าถูกโยงกับรายการใหม่ใน transaction เดียวกัน เบราว์เซอร์ได้รับสิ่งที่แทนที่ผ่าน [ผู้เขียน cookie](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/web/RefreshTokenCookie.java#L36-L39)

## วิธีตรวจสอบ

ติดตาม [การทดสอบการรวมการหมุนเวียน](../../../backend/src/test/java/com/example/wallet/AuthAndWalletIntegrationTest.java#L101) โทเค็นเข้าถึงที่หมดอายุและข้อมูลเครดิตที่ถูกเพิกถอนต้องการการตอบสนองที่แตกต่างกัน อ่าน [การตรวจพบ Refresh Token ที่ถูกใช้ซ้ำ](refresh-reuse.md) สำหรับแท็บเบราว์เซอร์พร้อมกัน

---

ก่อนหน้า · [OTP สำหรับอนุมัติการโอนเงิน](transfer-otp.md) · ถัดไป · [การตรวจพบ Refresh Token ที่ถูกใช้ซ้ำ](refresh-reuse.md)
