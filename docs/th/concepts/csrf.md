# คุกกี้ HttpOnly และการป้องกัน CSRF

[English](../../en/concepts/csrf.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เซสชันในเบราว์เซอร์

## ทำไมการต่ออายุเซสชันจึงเกี่ยวข้องกับคุกกี้สองตัว?

เบราว์เซอร์ส่งคุกกี้ refresh อัตโนมัติในคำขอที่ตรงกัน กระเป๋าเงินยังขอให้ Angular ส่งค่าแยกต่างหากในหัวสำหรับสองการกระทำแบบใช้คุกกี้ นี่คือคำขอข้ามไซต์การปลอมแปลงของโครงการ

```mermaid
flowchart TD
    N0["เซิร์ฟเวอร์ตั้งค่าคุกกี้"] --> N1["คุกกี้ refresh แบบ HttpOnly"] --> N2["เบราว์เซอร์ส่งคุกกี้"]
    N0 --> N3["คุกกี้ XSRF ที่อ่านได้"] --> N4["Angular ส่งเฮดเดอร์"]
    N2 --> N5["ตรวจสอบ refresh หรือออกจากระบบ"]
    N4 --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RefreshTokenCookie.java · L46–55](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/web/RefreshTokenCookie.java#L46-L55)

```java
private String cookie(String value, Duration maxAge) {
    return ResponseCookie.from(NAME, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Strict")
            .path(PATH)
            .maxAge(maxAge)
            .build()
            .toString();
}
```

คุกกี้ refresh มี HttpOnly, SameSite Strict, ธง Secure ที่กำหนดค่าได้ และเส้นทางเฉพาะ auth JavaScript ไม่อ่านคุกกี้นี้ [ผู้เขียน cookie](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/web/RefreshTokenCookie.java#L36-L44) ยังสร้างค่า CSRF ใหม่เมื่อต่ออายุเซสชัน

[SecurityConfig.java · L65–70](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L65-L70)

```java
        .requireCsrfProtectionMatcher(new OrRequestMatcher(
                PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.POST, "/api/v1/auth/refresh"),
                PathPatternRequestMatcher.withDefaults()
                        .matcher(HttpMethod.POST, "/api/v1/auth/logout"))))
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
```

Spring matcher มุ่งเป้าคำขอ POST สำหรับ refresh และ logout คุกกี้ CSRF อ่านได้โดยเจตนาเพื่อให้ Angular สามารถคัดลอก XSRF-TOKEN ไปยัง X-XSRF-TOKEN การดำเนินการกระเป๋าเงินที่ป้องกันอื่นๆ ใช้ข้อมูลรับรอง bearer

## วิธีตรวจสอบ

เปรียบเทียบ [การตั้งค่า cookie CSRF](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L114-L125) กับคุกกี้ refresh ในเครื่องมือเบราว์เซอร์ท้องถิ่น ตรวจสอบชื่อและธงคุกกี้โดยไม่คัดลอกค่าลงในภาพหน้าจอหรือบันทึก

---

ก่อนหน้า · [การตรวจพบ Refresh Token ที่ถูกใช้ซ้ำ](refresh-reuse.md) · ถัดไป · [Interceptor สำหรับการยืนยันตัวตนใน Angular](auth-interceptor.md)
