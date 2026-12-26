# กฎ Rollback เมื่อเข้าสู่ระบบไม่สำเร็จ

[English](../../en/concepts/transaction-rollback.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเรียกเมธอดและธุรกรรม

## ทำไมการเข้าสู่ระบบที่ล้มเหลวจึงยังต้องบันทึกข้อมูล?

รหัสผ่านที่ถูกปฏิเสธยังคงเป็นประวัติบัญชีที่สำคัญ หากตัวนับความล้มเหลวถูก Rollback ทุกครั้งที่ลูกค้าได้รับข้อผิดพลาด รหัสผ่านที่ผิดซ้ำๆ ก็อาจไม่เคยถึงเกณฑ์การ Lock

```mermaid
flowchart TD
    N0["ผู้ใช้ที่รู้จักพร้อมรหัสผ่านที่ผิด"] --> N1["บันทึกการพยายามและตรวจสอบ"] --> N2["โยนข้อยกเว้นการเข้าสู่ระบบ"] --> N3["กฎเลื่อนกลับอนุญาตให้คอมมิท"] --> N4["ส่งคืนข้อผิดพลาดการเข้าสู่ระบบ"]
    N5["ผู้ใช้ที่ไม่รู้จัก"] --> N6["ปฏิเสธก่อนอัปเดตตัวนับ"]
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

Spring โดยปกติจะ Rollback เมื่อเกิด unchecked exception วิธีนี้ระบุชื่อ 2 exception ที่ไม่ควรกระตุ้นการกระทำตามค่าเริ่มต้น สำหรับบัญชีที่ทราบแล้ว ความไม่ตรงกันของรหัสผ่านจะส่งไปยังตัวจัดการความล้มเหลว อีเมลที่ไม่ทราบจะออกก่อนการอัปเดตนั้น หลังจากเปรียบเทียบรหัสที่ใช้เวลาเท่ากับของจริง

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

ตัวจัดการจะบันทึกความล้มเหลวและเขียนรายการตรวจสอบ การถึงเกณฑ์จะเพิ่มเหตุการณ์ Lock และส่ง `AccountLockedException` มิฉะนั้นจะส่ง `InvalidCredentialsException` กฎนี้ยอมให้เขียนเหล่านี้ Commit หากธุรกรรมนั้นแข็งแรงอยู่ดี

## วิธีตรวจสอบ

อ่าน [การทดสอบการล็อกเอาท์](../../../backend/src/test/java/com/example/wallet/AccountSecurityIntegrationTest.java#L41-L75) ตรวจสอบคำขอถัดไปพร้อมรหัสผ่านที่ถูกต้องหลังจากความล้มเหลว 5 ครั้ง พฤติกรรมที่สังเกตได้ขึ้นอยู่กับสถานะที่รอดำเนินการจากคำขอที่ถูกปฏิเสธก่อนหน้านี้

---

ก่อนหน้า · [การใช้ธุรกรรมร่วมกันด้วย Transaction Propagation](transaction-propagation.md) · ถัดไป · [Callback เมื่อธุรกรรมสิ้นสุด](transaction-callbacks.md)
