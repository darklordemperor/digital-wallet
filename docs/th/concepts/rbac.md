# การกำหนดสิทธิ์ตามบทบาท

[English](../../en/concepts/rbac.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## ผู้ดูแลระบบใช้หน้าโอนเงินของลูกค้าได้ไหม?

กระเป๋าเงินแยกการกระทำของลูกค้าออกจากงานบริหาร ส่วนต่อประสานผู้ใช้ชี้ไปยังหน้าจอที่ถูกต้อง และ API นำการตัดสินใจอนุญาตไปใช้กับแต่ละคำขอที่ป้องกัน

```mermaid
flowchart TD
    N0["บทบาทที่ทราบแล้ว"] --> N1[".guard ของ Angular"] --> N2["เลือกหน้าจอ"]
    N3["บทบาทที่ลงชื่อแล้ว"] --> N4["Spring authority"] --> N5["กฎของ endpoint"]
    N5 --> N6["พื้นที่ ADMIN"]
    N5 --> N7["เส้นทางเงินของ USER"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[auth.guard.ts · L11–22](../../../frontend/src/app/core/guards/auth.guard.ts#L11-L22)

```typescript
export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAdmin() ? true : router.createUrlTree(['/dashboard']);
};

/** Customer-only routes: ADMIN accounts are monitoring-only and redirect to /admin. */
export const userOnlyGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isAdmin() ? router.createUrlTree(['/admin']) : true;
};
```

ผู้พิทักษ์ผู้ดูแลระบบจะเปลี่ยนเส้นทางผู้ใช้ที่ไม่ใช่ผู้ดูแลระบบไปยังแดชบอร์ด ส่วนผู้พิทักษ์ลูกค้าจะเปลี่ยนเส้นทางผู้ดูแลระบบไปยังพื้นที่ของพวกเขา การตรวจสอบเหล่านี้ทำให้การนำทางมีความคาดเดาได้ แต่พวกมันทำงานในเบราว์เซอร์

[SecurityConfig.java · L89–103](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L89-L103)

```java
auth.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");
// Retail money endpoints are strictly for customer accounts (USER); ADMIN is monitoring-only.
auth.requestMatchers(
                "/api/v1/wallets/**",
                "/api/v1/topups/**",
                "/api/v1/transfers/**",
                "/api/v1/bank-transfers/**",
                "/api/v1/transactions/**",
                "/api/v1/scheduled-transfers/**",
                "/api/v1/favorites/**",
                "/api/v1/cards/**",
                "/api/v1/summaries/**",
                "/api/v1/recipients/**",
                "/api/v1/me/aliases/**")
        .hasRole("USER");
```

Spring ตรวจสอบบทบาทบนเซิร์ฟเวอร์ กลุ่มเส้นทางผู้ดูแลระบบต้องการ ADMIN และเส้นทางลูกค้าที่ระบุต้องการ USER [ตัวกรอง JWT](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/security/JwtAuthenticationFilter.java#L60-L64) แปลงบทบาทที่ลงนามเป็นอำนาจของ Spring ที่ใช้ที่นี่

## วิธีตรวจสอบ

เปรียบเทียบคำขอที่ไม่มีการตรวจสอบสิทธิ์กับคำขอจากผู้ใช้ที่ลงชื่อเข้าใช้ซึ่งขาดบทบาทที่จำเป็น การตรวจสอบสิทธิ์ตอบว่าใครกำลังโทร การอนุญาตตัดสินใจว่าบุคคลนั้นสามารถใช้ endpoint นี้ได้หรือไม่

---

ก่อนหน้า · [JWKS และการหมุนเวียนกุญแจลงนาม](jwks.md) · ถัดไป · [OTP สำหรับอนุมัติการโอนเงิน](transfer-otp.md)
