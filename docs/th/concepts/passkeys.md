# Passkey (WebAuthn)

[English](../../en/concepts/passkeys.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## ทำไมเว็บปลอมจึงขโมย passkey ไม่ได้?

อุปกรณ์ลงลายเซ็นบนค่าสุ่มที่เซิร์ฟเวอร์ให้มา ด้วยกุญแจส่วนตัวที่ไม่เคยออกจากเครื่อง และเบราว์เซอร์ใส่ที่อยู่ของหน้าเว็บลงในสิ่งที่ลงลายเซ็นด้วย เว็บปลอมมีที่อยู่คนละอัน ลายเซ็นนั้นจึงใช้ที่นี่ไม่ได้ เซิร์ฟเวอร์เก็บเพียงกุญแจสาธารณะ

```mermaid
flowchart TD
    N0["เซิร์ฟเวอร์: ค่าสุ่ม"] --> N1["ปลดล็อกอุปกรณ์"] --> N2["ลงลายเซ็นค่าสุ่มและที่อยู่เว็บ"] --> N3["เซิร์ฟเวอร์: กุญแจสาธารณะ"]
    N3 --> N4["ตรง"] --> N5["เปิดเซสชัน"]
    N3 --> N6["ไม่ตรง"] --> N7["ปฏิเสธ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[WebAuthnPasskeyVerifier.java · L90–117](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/WebAuthnPasskeyVerifier.java#L90-L117)

```java
@Override
public Use verifyUse(String credentialJson, Predicate<byte[]> challenge, Function<byte[], Optional<Passkey>> find) {
    try {
        AuthenticationData data = parse(webAuthn::parseAuthenticationResponseJSON, credentialJson);
        ServerProperty server = server(data.getCollectedClientData(), challenge);
        Passkey passkey = find.apply(data.getCredentialId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown passkey"));
        requireOwner(data.getUserHandle(), passkey.userId());
        var stored = new CredentialRecordImpl(
                null,
                null,
                null,
                null,
                passkey.signCount(),
                keys.convert(passkey.publicKey()),
                null,
                null,
                null,
                null);
        webAuthn.verify(data, new AuthenticationParameters(server, stored, null, USER_VERIFICATION_REQUIRED));
        return new Use(
                passkey,
                data.getAuthenticatorData().getSignCount(),
                data.getAuthenticatorData().isFlagBS());
    } catch (VerificationException | IllegalArgumentException ex) {
        throw rejected(ex);
    }
}
```

ไลบรารีตรวจลายเซ็น ที่อยู่เว็บ โดเมน ตัวนับ และตรวจว่าผู้ใช้ปลดล็อกอุปกรณ์แล้ว การปลดล็อกคือปัจจัยที่สอง จึงไม่ต้องขอรหัสอีก

[WebAuthnPasskeyVerifier.java · L129–135](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/WebAuthnPasskeyVerifier.java#L129-L135)

```java
private ServerProperty server(CollectedClientData page, Predicate<byte[]> challenge) {
    Challenge signed = page == null ? null : page.getChallenge();
    if (signed == null || !challenge.test(signed.getValue())) {
        throw new IllegalArgumentException("Unknown, expired or used challenge");
    }
    return new ServerProperty(origins, domain, new DefaultChallenge(signed.getValue()));
}
```

ค่าสุ่มมาจากคำตอบที่ลงลายเซ็น แล้วถูกค้นและใช้ให้หมดไป คำตอบที่ถูกดักไว้จึงใช้ครั้งที่สองไม่ได้

## วิธีตรวจสอบ

อ่านการโจมตีแต่ละแบบใน [test](../../../backend/src/test/java/com/example/wallet/PasskeyIntegrationTest.java): เว็บอื่น คำตอบซ้ำ กุญแจที่ถูกคัดลอก และกุญแจของคนอื่น passkey ผูกกับโดเมน ถ้าเปลี่ยนโดเมน ทุกคนต้องสร้างใหม่

---

ก่อนหน้า · [การตั้งรหัสผ่านใหม่และลิงก์ในอีเมล](email-links.md) · ถัดไป · [การย้าย audit log เก่าไป object storage](cold-storage.md)
