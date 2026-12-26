# การล็อกบัญชีชั่วคราว

[English](../../en/concepts/account-lockout.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## ทำไมลูกค้าจำรหัสผ่านได้แล้วแต่ยังเข้าสู่ระบบไม่ได้?

ระบบนับจำนวนครั้งที่เข้าสู่บัญชีไม่สำเร็จ เมื่อถึงเกณฑ์จะบันทึกเวลาที่ปลดล็อกบัญชีได้อีกครั้ง การนับนี้แยกจากการจำกัดจำนวนคำขอที่มาจากที่อยู่เดียวกัน

```mermaid
flowchart TD
    N0["Login"] --> N1["ตรวจสอบเวลาล็อค"]
    N1 --> N2["Locked"] --> N3["หยุดก่อนตรวจสอบรหัสผ่าน"]
    N1 --> N4["Available"] --> N5["ตรวจสอบรหัสผ่าน"] --> N6["ล้มเหลว"] --> N7["อัปเดตตัวนับบัญชี"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[LoginUseCase.java · L76–91](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L76-L91)

```java
// noRollbackFor: the failed-attempt counter, the lock and their audit rows must commit although we answer 401/423.
@Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
public LoginOutcome execute(String email, String rawPassword, String userAgent, String requestId) {
    String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
    User user = userRepository.findByEmail(normalizedEmail).orElse(null);
    if (user == null) {
        // As slow as a wrong password. Otherwise the time would tell which emails have an account.
        passwordHasher.matches(rawPassword, unknownUserHash);
        throw new InvalidCredentialsException();
    }
    Instant now = Instant.now(clock);
    requireNotLocked(user, now);

    if (!passwordHasher.matches(rawPassword, user.passwordHash())) {
        handleFailedAttempt(user, now, requestId);
    }
```

กรณีการใช้งานตรวจสอบการล็อกก่อน ธุรกรรมของมันเป็นไปอย่างชัดเจนเพื่อรักษาตัวนับและการเปลี่ยนแปลงการตรวจสอบเมื่อตอบสนองด้วยข้อผิดพลาด invalid-credentials หรือ locked-account การ rollback ที่นี่จะลืมความพยายามที่ล้มเหลว

[LoginUseCase.java · L141–155](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L141-L155)

```java
private void handleFailedAttempt(User user, Instant now, String requestId) {
    Instant lockUntil = lockUntil(now);
    boolean lockedNow = userRepository.recordFailedLogin(user.id(), maxFailedAttempts, lockUntil);
    auditTrail.record(new AuditLog(user.id(), "LOGIN_FAILED", "USER", user.id(), requestId, null));
    if (lockedNow) {
        auditTrail.record(new AuditLog(
                user.id(),
                "ACCOUNT_LOCKED",
                "USER",
                user.id(),
                requestId,
                "{\"lockedUntil\":\"" + lockUntil + "\"}"));
        throw new AccountLockedException(lockUntil);
    }
    throw new InvalidCredentialsException();
```

ฐานข้อมูลรายงานว่าการพยายามครั้งนี้กระตุ้นการล็อกหรือไม่ กรณีการใช้งานบันทึกการเข้าสู่ระบบที่ล้มเหลวและเมื่อเหมาะสมเหตุการณ์การล็อก ความล้มเหลวทั่วไปและบัญชีที่ถูกล็อกใหม่ปฏิบัติตามเส้นทางข้อยกเว้นแยกกัน

## วิธีตรวจสอบ

ติดตาม [ปัจจัยที่สอง](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L119-L130) รหัสที่ไม่ถูกต้องยังนับสู่การล็อกเอาท์ สำหรับลูกค้าที่มี MFA ขั้นตอนรหัสผ่านที่สำเร็จเพียงอย่างเดียวไม่ได้รีเซ็ตตัวนับ

---

ก่อนหน้า · [การแฮชรหัสผ่านด้วย BCrypt](passwords.md) · ถัดไป · [การเข้าสู่ระบบด้วยการยืนยันตัวตนหลายปัจจัย](mfa.md)
