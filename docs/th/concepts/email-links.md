# การตั้งรหัสผ่านใหม่และลิงก์ในอีเมล

[English](../../en/concepts/email-links.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## คนที่ลืมรหัสผ่านจะพิสูจน์ตัวเองได้อย่างไร?

พิสูจน์ด้วยการอ่านอีเมลของบัญชีได้ ระบบจึงส่งลิงก์สุ่มที่ใช้ได้ครั้งเดียวในเวลาสั้นๆ และหน้าเว็บไม่เคยบอกว่ามีบัญชีนั้นหรือไม่ เพราะคำตอบนั้นช่วยให้ผู้โจมตีเก็บรายชื่ออีเมลได้

```mermaid
flowchart TD
    N0["อีเมล"] --> N1["ตอบเหมือนกันเสมอ"] --> N2["ส่งลิงก์ทางอีเมล"] --> N3["ใช้ได้ครั้งเดียว"] --> N4["รหัสใหม่ ทุกเครื่องออกจากระบบ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[EmailLinks.java · L38–58](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/EmailLinks.java#L38-L58)

```java
/**
 * The address of the site is a setting. Taken from the request, a caller could make us send links that lead to
 * another site. The token is behind {@code #}, which browsers never send to a server, so it is in no access log.
 *
 * @return empty if the user got such a link a moment ago
 */
public Optional<String> create(UUID userId, EmailLinkPurpose purpose, String path) {
    Instant now = Instant.now(clock);
    if (repository.wasIssuedSince(userId, purpose, now.minus(PAUSE))) {
        return Optional.empty();
    }
    String token = tokenService.generateRefreshToken();
    repository.insert(userId, purpose, tokenService.hashRefreshToken(token), now.plus(purpose.validity()));
    return Optional.of(publicUrl + path + "#token=" + token);
}

public UUID redeem(String token, EmailLinkPurpose purpose) {
    return repository
            .redeem(tokenService.hashRefreshToken(token), purpose, Instant.now(clock))
            .orElseThrow(EmailLinkInvalidException::new);
}
```

ฐานข้อมูลเก็บแค่ค่าแฮชของ token ส่วนที่อยู่เว็บมาจากค่าตั้ง ถ้าเอาจากคำขอ ผู้โจมตีจะสั่งให้ระบบส่งลิงก์ไปเว็บอื่นได้ และ token อยู่หลังเครื่องหมาย # ซึ่งเบราว์เซอร์ไม่ส่งไปเซิร์ฟเวอร์

[ResetPasswordUseCase.java · L75–97](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/ResetPasswordUseCase.java#L75-L97)

```java
@Transactional
public void reset(String token, String newPassword, String requestId) {
    UUID userId = emailLinks.redeem(token, EmailLinkPurpose.RESET_PASSWORD);
    User user = userRepository.findById(userId).orElseThrow(EmailLinkInvalidException::new);
    Instant now = Instant.now(clock);

    userRepository.updatePasswordHash(userId, passwordHasher.hash(newPassword));
    // The link came by email, so this also proves the address. And whoever locked the account out, it was not the
    // owner of the new password.
    userRepository.markEmailVerified(userId, now);
    userRepository.resetFailedLogins(userId);
    emailLinks.cancelOpen(userId, EmailLinkPurpose.RESET_PASSWORD);
    int revoked = refreshTokenRepository.revokeAllActiveForUser(userId, now);

    emailSender.sendOutside(
            userId,
            user.email(),
            "Your password was changed",
            "The password of your Digital Wallet was changed, and all devices were signed out.\n\n"
                    + "If it was not you, somebody can read your emails. Change the password of your email account"
                    + " first, then ask for a new password here.");
    audit(userId, "PASSWORD_RESET", requestId, "{\"revokedTokens\":" + revoked + "}");
}
```

transaction เดียวใช้ลิงก์ให้หมดไป บันทึกรหัสผ่าน จบทุกเซสชัน และแจ้งเจ้าของทางอีเมล ถ้าเป็นฝีมือคนอื่น เจ้าของจะรู้จากอีเมลฉบับนี้

## วิธีตรวจสอบ

รัน [integration test](../../../backend/src/test/java/com/example/wallet/EmailLinksIntegrationTest.java) แล้วลองขอลิงก์ด้วยอีเมลที่ไม่มีบัญชี เทียบว่าคำตอบเหมือนกัน อีเมลเหล่านี้ไม่แสดงใน Mailbox ของแอป เพราะเครื่องที่ลงชื่อเข้าใช้ค้างไว้ต้องไม่พอสำหรับยึดบัญชี

---

ก่อนหน้า · [เซสชันที่ไม่มีการใช้งานและอุปกรณ์ที่ลงชื่อเข้าใช้](server-sessions.md) · ถัดไป · [Passkey (WebAuthn)](passkeys.md)
