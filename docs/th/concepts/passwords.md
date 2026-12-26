# การแฮชรหัสผ่านด้วย BCrypt

[English](../../en/concepts/passwords.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## ระบบตรวจรหัสผ่านได้อย่างไรโดยไม่ต้องอ่านรหัสผ่านเดิม?

ลูกค้าเลือกรหัสผ่านตอนลงทะเบียน ต่อมาบริการล็อกอินต้องการการตัดสินใจใช่หรือไม่ใช่ กระเป๋าเงินเก็บตัวตรวจสอบที่เข้ารหัสแล้วและถามตัวเข้ารหัสรหัสผ่านให้เปรียบเทียบด้วยค่าที่ส่งมา

```mermaid
flowchart TD
    N0["รหัสผ่านลงทะเบียน"] --> N1["ตัวเข้ารหัส BCrypt"] --> N2["รหัสผ่านแฮชที่เก็บไว้"]
    N3["รหัสผ่านเข้าสู่ระบบ"] --> N4["ตัวเข้ารหัสตรงกัน"]
    N2 --> N4 --> N5["การตัดสินใจเข้าสู่ระบบ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[SecurityConfig.java · L140–143](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L140-L143)

```java
@Bean
PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

Spring จัดหาการนำไปใช้ BCrypt มอดูลตัวตนขึ้นอยู่กับอินเทอร์เฟซการแฮชรหัสผ่าน ดังนั้นกฎล็อกอินจึงไม่ต้องรู้รูปแบบของตัวตรวจสอบที่เก็บไว้

[BcryptPasswordHasher.java · L16–24](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/BcryptPasswordHasher.java#L16-L24)

```java
@Override
public String hash(String rawPassword) {
    return passwordEncoder.encode(rawPassword);
}

@Override
public boolean matches(String rawPassword, String encodedPassword) {
    return passwordEncoder.matches(rawPassword, encodedPassword);
}
```

การลงทะเบียนใช้การดำเนินการ encode การล็อกอินส่งทั้งรหัสผ่านที่ส่งมาและค่าที่เก็บไปยัง matches ตัวเข้ารหัสอ่านค่า salt และค่าการตั้งค่าการทำงานจากผลลัพธ์ที่เก็บไว้ การเปรียบเทียบสองสตริงที่สร้างอย่างอิสระจะให้ผลการทดสอบที่ผิด

## วิธีตรวจสอบ

เปิด [ขั้นตอนรหัสผ่าน](../../../backend/src/main/java/com/example/wallet/identity/application/usecase/LoginUseCase.java#L78-L100) ติดตามความไม่ตรงไปยังตัวจัดการความล้มเหลวที่พยายามแล้ว และติดตามความตรงไปยังปัจจัยที่สองแบบเลือกได้ ความตรงเพียงอย่างเดียวไม่ได้สร้างเซสชันเสมอไป

---

ก่อนหน้า · [กฎการแจ้งเตือนและ Alertmanager](alertmanager.md) · ถัดไป · [การล็อกบัญชีชั่วคราว](account-lockout.md)
