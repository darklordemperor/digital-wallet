# การตรวจพบ Refresh Token ที่ถูกใช้ซ้ำ

[English](../../en/concepts/refresh-reuse.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เซสชันในเบราว์เซอร์

## ถ้าสองแท็บขอต่ออายุพร้อมกันจะเกิดอะไรขึ้น?

คำขอสองคำขอสามารถออกจากเบราว์เซอร์ก่อนที่ทั้งคู่จะได้รับคุกกี้ทดแทน โปรเจกต์นี้ยอมให้ทับซ้อนสั้นๆ การพบข้อมูลรับรองที่ถูกเพิกถอนนอกเหนือจากการจัดการนั้นจะกระตุ้นการตัดสินใจที่ต่างกัน

```mermaid
flowchart TD
    N0["ข้อมูลรับรองที่นำเสนอ"] --> N1["บันทึกการล็อก"]
    N1 --> N2["การหมุนเวียนล่าสุด"] --> N3["ติดตามการแทนที่"] --> N4["ตรวจสอบบันทึกผลลัพธ์"]
    N1 --> N5["Otherwise"] --> N4
    N4 --> N6["Revoked"] --> N7["ยกเลิกบันทึกการรีเฟรชที่ใช้งานอยู่"]
    N4 --> N8["ใช้งานและไม่หมดอายุ"] --> N9["Rotate"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RefreshTokenUseCase.java · L50–66](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCase.java#L50-L66)

```java
/** @param idle how long the page says the user has done nothing; see {@link IdleLimit} */
// noRollbackFor: on reuse detection and for an idle session, the revocation and its audit row must commit although
// we answer 401.
@Transactional(noRollbackFor = InvalidRefreshTokenException.class)
public RefreshResult execute(String rawRefreshToken, Duration idle, String requestId) {
    Instant now = Instant.now(clock);
    String tokenHash = tokenService.hashRefreshToken(rawRefreshToken);

    RefreshToken stored = refreshTokenRepository
            .findByTokenHashForUpdate(tokenHash)
            .orElseThrow(InvalidRefreshTokenException::new);

    while (stored.wasRotatedSince(now.minus(ROTATION_GRACE))) {
        stored = refreshTokenRepository
                .findByIdForUpdate(stored.replacedBy())
                .orElseThrow(InvalidRefreshTokenException::new);
    }
```

แฮชโทเค็นเลือกรายการเพื่ออัปเดต กรณีการใช้งานตามลิงก์ทดแทนสำหรับการหมุนเวียนล่าสุด [ค่าคงที่ grace](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCase.java#L26) คือสิบวินาที กิ่งนี้สามารถพัฒนาโซ่ได้อีก ดังนั้นการต่ออายุสองครั้งสำเร็จจึงไม่จำเป็นต้องคืนข้อมูลรับรองที่เหมือนกัน

[RefreshTokenUseCase.java · L67–87](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCase.java#L67-L87)

```java
if (stored.wasRotated()) {
    // A rotated token is being presented again: assume it was stolen and end every session.
    int revoked = refreshTokenRepository.revokeAllActiveForUser(stored.userId(), now);
    auditTrail.record(new AuditLog(
            stored.userId(),
            "REFRESH_TOKEN_REUSE_DETECTED",
            "REFRESH_TOKEN",
            stored.id(),
            requestId,
            "{\"revokedTokens\":" + revoked + "}"));
    throw new InvalidRefreshTokenException();
}
// Signed out here or from another device, or the password was changed. That device may still ask: no theft.
if (stored.isRevoked()) {
    throw new InvalidRefreshTokenException();
}
Instant newExpiresAt = tokenService.refreshTokenExpiry(stored.sessionStartedAt(), now);
// The second check is for a session that began before the limit was introduced or made shorter.
if (stored.isExpired(now) || !newExpiresAt.isAfter(now)) {
    throw new InvalidRefreshTokenException();
}
```

หากรายการนั้นถูกแทนที่ด้วยรายการใหม่ไปแล้ว use case จะถือว่าถูกขโมย จึงเพิกถอน refresh token ที่ยังใช้งานได้ของผู้ใช้รายนี้ทั้งหมดและบันทึกเหตุการณ์ ส่วนรายการที่ถูกเพิกถอนด้วยเหตุอื่น เช่น ออกจากระบบเองหรือถูกสั่งจากอุปกรณ์อื่น จะถูกปฏิเสธเฉยๆ การเปลี่ยนแปลงนี้ยังคงอยู่แม้จะตอบกลับด้วยข้อผิดพลาด ระบบปฏิเสธรายการที่หมดอายุเช่นกัน access token ที่ออกไปแล้วก็หยุดใช้ได้ด้วย เพราะเซิร์ฟเวอร์[ตรวจเซสชันของมัน](server-sessions.md)ทุกคำขอ

## วิธีตรวจสอบ

เปรียบเทียบกรณีเวลาใน [RefreshTokenUseCaseTest](../../../backend/src/test/java/com/example/wallet/identity/application/usecase/RefreshTokenUseCaseTest.java) เบราว์เซอร์ยัง [การประสานคำขอ Refresh ระหว่างแท็บ](refresh-coordination.md) เพื่อลดคำขอที่ทับซ้อนกัน

---

ก่อนหน้า · [การหมุนเวียน Refresh Token](refresh-tokens.md) · ถัดไป · [คุกกี้ HttpOnly และการป้องกัน CSRF](csrf.md)
