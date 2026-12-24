# รหัส TOTP และรหัสกู้คืนบัญชี

[English](../../en/concepts/totp.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## ทำไมรหัสที่เพิ่งใช้ได้เมื่อครู่จึงถูกปฏิเสธ?

แอปยืนยันตัวตนสร้างรหัสใช้ครั้งเดียวตามเวลา หรือ TOTP นอกจากตรวจว่ารหัสอยู่ในช่วงเวลาที่ยอมรับได้ ระบบยังบันทึกว่าผู้ใช้คนนี้เคยผ่านการยืนยันด้วยรหัสของช่วงเวลานั้นไปแล้วหรือยัง

```mermaid
flowchart TD
    N0["รหัสที่ส่งแล้ว"] --> N1["เลือกตัวตรวจสอบ"]
    N1 --> N2["หกหลัก"] --> N3["ค้นหาขั้นตอนเวลาตรงกัน"] --> N4["ทำเครื่องหมายขั้นตอนที่ใช้แล้วแบบอะตอมมิก"]
    N1 --> N5["รหัสกู้คืน"] --> N6["ปรับมาตรฐานและบริโภคการจับคู่ที่เก็บไว้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[MfaVerifier.java · L47–53](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/MfaVerifier.java#L47-L53)

```java
    if (trimmed.matches("\\d{6}")) {
        return verifyTotp(totp, trimmed);
    }
    String normalized = normalizeRecoveryCode(trimmed);
    return !normalized.isEmpty()
            && mfaRepository.useRecoveryCode(userId, RequestHashUtil.sha256Hex(normalized), Instant.now(clock));
}
```

Verifier ส่งทางเข้าหกหลักไปยัง TOTP ทางเข้าอื่นใช้เส้นทางรหัสกู้คืน มันทำให้รหัสกู้คืนเป็นมาตรฐานก่อนค้นหาแฮชและบันทึกการใช้งาน

[MfaVerifier.java · L64–70](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/MfaVerifier.java#L64-L70)

```java
private boolean verifyTotp(UserTotp totp, String code) {
    byte[] secret = secretCipher.decrypt(totp.secretCiphertext());
    long currentStep = Totp.stepAt(Instant.now(clock).getEpochSecond());
    OptionalLong step = Totp.matchingStep(secret, code, currentStep, DRIFT_STEPS);
    // markStepUsed is atomic: a code seen twice (replay, double submit) is accepted only once.
    return step.isPresent() && mfaRepository.markStepUsed(totp.userId(), step.getAsLong());
}
```

เซิร์ฟเวอร์ถอดรหัสความลับที่ลงทะเบียนและรับขั้นตอนปัจจุบันจากนาฬิกาของมัน ฟังก์ชันที่ตรงกันอนุญาตให้ลอยตามค่าที่กำหนด แม้รหัสจะตรงกัน ฐานข้อมูลต้องทำเครื่องหมายขั้นตอนที่ใช้สำเร็จ การส่งสองครั้งของขั้นตอนเดียวกันไม่สามารถอ้างสิทธิ์ได้ทั้งคู่

## วิธีตรวจสอบ

อ่าน [สถานการณ์ MFA](../../../backend/src/test/java/com/example/wallet/MfaIntegrationTest.java) เมื่อทดสอบการเข้าสู่ระบบและการอนุมัติการโอนทันทีด้วยบัญชีเดียวกัน ให้แยกขั้นตอนที่บริโภคไปแล้วจากคำท้าทายการโอนที่หมดอายุ

---

ก่อนหน้า · [การเข้าสู่ระบบด้วยการยืนยันตัวตนหลายปัจจัย](mfa.md) · ถัดไป · [การใช้ JWT เป็น Access Token](jwt.md)
