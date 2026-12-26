# การเข้าสู่ระบบด้วยการยืนยันตัวตนหลายปัจจัย

[English](../../en/concepts/mfa.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## ทำไมกรอกรหัสผ่านถูกแล้วบางครั้งยังมีอีกขั้นตอน?

หากบัญชีเปิดใช้การยืนยันตัวตนหลายปัจจัย ผู้ใช้ต้องแสดงหลักฐานเพิ่มก่อนที่ระบบจะออก session ให้ ระบบออก challenge ชั่วคราวเพื่อดำเนินการเข้าสู่ระบบครั้งนั้นต่อ แต่ใช้ challenge นี้อนุมัติการโอนเงินไม่ได้

```mermaid
flowchart TD
    N0["รหัสผ่านได้รับการยอมรับ"] --> N1["ตรวจสอบ MFA"]
    N1 --> N2["Disabled"] --> N3["ออกเซสชัน"]
    N1 --> N4["Enabled"] --> N5["ความท้าทายชั่วคราว"] --> N6["ยืนยันปัจจัยที่สอง"] --> N7["ใช้ความท้าทาย"] --> N3
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[LoginUseCase.java · L93–101](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L93-L101)

```java
    if (mfaVerifier.isEnabled(user.id())) {
        // The failed-attempt counter is cleared only after the second factor succeeds.
        String token = randomToken();
        mfaRepository.insertChallenge(user.id(), tokenService.hashRefreshToken(token), now.plus(MFA_CHALLENGE_TTL));
        return new LoginOutcome.MfaRequired(token, MFA_CHALLENGE_TTL.toSeconds());
    }
    userRepository.resetFailedLogins(user.id());
    return new LoginOutcome.Authenticated(sessionStarter.start(user, userAgent));
}
```

สาขาที่เปิดใช้งานจะคืนค่าสุ่มชั่วคราวและเก็บ hash พร้อมวันหมดอายุ สาขาอื่นสามารถเสร็จสิ้นได้ทันที Angular client สามารถใช้ประเภท response เพื่อตัดสินใจว่าจะถามรหัสหรือไม่

[LoginUseCase.java · L119–130](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L119-L130)

```java
if (!mfaVerifier.verify(user.id(), code)) {
    mfaRepository.incrementChallengeAttempts(challenge.id());
    auditTrail.record(new AuditLog(user.id(), "MFA_FAILED", "USER", user.id(), requestId, null));
    boolean lockedNow = userRepository.recordFailedLogin(user.id(), maxFailedAttempts, lockUntil(now));
    if (lockedNow) {
        throw new AccountLockedException(lockUntil(now));
    }
    throw new InvalidMfaChallengeException("The code is not valid. Try the current code from your app.");
}
mfaRepository.consumeChallenge(challenge.id(), now);
userRepository.resetFailedLogins(user.id());
return sessionStarter.start(user, userAgent);
```

การตรวจสอบที่ล้มเหลวจะเพิ่มทั้งจำนวนครั้งของ challenge attempt และจำนวนการเข้าสู่ระบบที่ล้มเหลว ความสำเร็จจะบริโภค challenge รีเซ็ตการเข้าสู่ระบบที่ล้มเหลว และออก session Challenge และรหัส authenticator มีหน้าที่ต่างกัน

## วิธีตรวจสอบ

เปรียบเทียบ [การทดสอบ MFA](../../../backend/src/test/java/com/example/wallet/MfaIntegrationTest.java) กับ [OTP สำหรับอนุมัติการโอนเงิน](transfer-otp.md) การลงชื่อพิสูจน์ว่าผู้ใดปรากฏอยู่ การโอนเงินในภายหลังอาจต้องการการอนุมัติเพิ่มเติม

---

ก่อนหน้า · [การล็อกบัญชีชั่วคราว](account-lockout.md) · ถัดไป · [รหัส TOTP และรหัสกู้คืนบัญชี](totp.md)
