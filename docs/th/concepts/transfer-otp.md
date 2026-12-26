# OTP สำหรับอนุมัติการโอนเงิน

[English](../../en/concepts/transfer-otp.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## รหัสที่ส่งทางอีเมลใช้อนุมัติรายการใด?

การโอนอาจต้องการการยืนยันแม้ผู้ส่งจะลงชื่อเข้าใช้งานอยู่แล้ว เมื่อเปิดใช้งานการอนุมัติ ลูกค้าที่ลงทะเบียนแล้วใช้เส้นทาง authenticator ส่วนลูกค้าอื่นได้รับรหัสหกหลักผ่านกล่องจดหมายจำลอง การท้าทายทางอีเมลบันทึกว่ามีการเสนอการชำระเงินใด

```mermaid
flowchart TD
    N0["ขอการอนุมัติ"] --> N1["เลือกวิธีการ"]
    N1 --> N2["การอนุมัติถูกปิดใช้งาน"] --> N3["Continue"]
    N1 --> N4["บัญชีที่ลงทะเบียนแล้ว"] --> N5["การตรวจสอบตัวตรวจสอบความถูกต้อง"]
    N1 --> N6["อีเมลจำลอง"] --> N7["ตรวจสอบความท้าทายและรายละเอียดการชำระเงิน"] --> N8["ใช้ความท้าทาย"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferOtpService.java · L96–107](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferOtpService.java#L96-L107)

```java
if (!otpRequired) {
    return new OtpRequest(Method.NONE, null, null, null, 0);
}
if (mfaVerification.isEnabled(userId)) {
    return new OtpRequest(Method.TOTP, null, null, null, TTL.toSeconds());
}

UUID id = otpRepository.newId();
String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
String reference = reference();
Instant expiresAt = Instant.now(clock).plus(TTL);
otpRepository.insert(id, userId, codeHash(id, code), fingerprint(recipient, amount), reference, expiresAt);
```

เส้นทางอีเมลเก็บ challenge ID, code hash และลายนิ้วมือของผู้รับและจำนวนเงิน คลาสกำหนดอายุการใช้งานห้านาทีและขีดจำกัดห้าครั้งสำหรับคำท้าทายทางอีเมล ขีดจำกัดเหล่านี้บรรยายเส้นทางนี้ แยกจากขั้นตอนเวลาที่ใช้โดย authenticator

[TransferOtpService.java · L139–152](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferOtpService.java#L139-L152)

```java
Instant now = Instant.now(clock);
TransferOtpChallenge challenge = otpRepository
        .findForUpdate(challengeId, userId)
        .filter(c -> c.usable(now, MAX_ATTEMPTS))
        .orElseThrow(TransferOtpException::expired);
boolean sameTransfer = challenge.fingerprint().equals(fingerprint(recipient, amount));
boolean codeMatches = MessageDigest.isEqual(
        challenge.codeHash().getBytes(StandardCharsets.US_ASCII),
        codeHash(challengeId, otp.trim()).getBytes(StandardCharsets.US_ASCII));
if (!sameTransfer || !codeMatches) {
    otpRepository.incrementAttempts(challengeId);
    throw TransferOtpException.invalid();
}
otpRepository.consume(challengeId, now);
```

บริการล็อกคำท้าทายสำหรับผู้ใช้ปัจจุบันและตรวจสอบการใช้งาน การเปลี่ยนผู้รับหรือจำนวนเงินทำให้การเปรียบเทียบล้มเหลวแม้รหัสจะตรงกัน การเปรียบเทียบล้มเหลวถือเป็นหนึ่งครั้ง การเปรียบเทียบสำเร็จจะบริโภคคำท้าทาย

## วิธีตรวจสอบ

ดู [การทดสอบ OTP การโอนเงิน](../../../backend/src/test/java/com/example/wallet/TransferOtpIntegrationTest.java) ใน [การโอนเงินธุรการ](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L163-L200) การตรวจจับการเล่นซ้ำมาก่อนการอนุมัติ การลองซ้ำการชำระเงินที่เสร็จสมบูรณ์แล้วควรกลับผลลัพธ์โดยไม่ต้องบริโภคโค้ดอีก

---

ก่อนหน้า · [การกำหนดสิทธิ์ตามบทบาท](rbac.md) · ถัดไป · [การหมุนเวียน Refresh Token](refresh-tokens.md)
