# ลำดับ Filter ใน Spring Security

[English](../../en/concepts/security-filter-chain.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · คำขอและข้อผิดพลาด

## ระบบจำกัดการโอนต่อผู้ใช้ก่อนเรียก Controller ได้อย่างไร?

Spring Security จัดเรียงตัวกรองในโซ่ ตัวกรองอาจเสริมคำขอ ส่งต่อ หรือจบการตอบสนองเร็วขึ้น สำหรับขีดจำกัดต่อผู้ใช้ตัวตนต้องพร้อมก่อนเลือกงบประมาณ

```mermaid
flowchart TD
    N0["คำขอถึงตัวกรอง JWT"] --> N1["อ่านตัวตนผู้ถือบัตร"] --> N2["ตัวกรองจำกัดอัตรา"]
    N2 --> N3["งบประมาณหมด"] --> N4["HTTP 429"]
    N2 --> N5["Allowed"] --> N6["การตรวจสอบความปลอดภัยที่เหลืออยู่"] --> N7["ตัวควบคุมหากได้รับอนุญาต"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[SecurityConfig.java · L105–109](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L105-L109)

```java
.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
// After JWT parsing so per-user budgets can use the authenticated principal.
.addFilterAfter(
        new RateLimitFilter(rateLimiter, rateLimitProperties, meterRegistry),
        JwtAuthenticationFilter.class);
```

คลาสตัวกรองชื่อผู้ใช้และรหัสผ่านให้จุดอ้างอิงลำดับ การกำหนดค่าวางการแยกวิเคราะห์ JWT ก่อนตำแหน่งนั้นและการตรวจสอบงบประมาณหลังจากการแยกวิเคราะห์ JWT ซึ่งทำให้ตัวจำกัดอ่านผู้หลักที่ได้รับการยืนยันตัวตนเมื่อมีพร้อม

[RateLimitFilter.java · L47–59](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L47-L59)

```java
Rule rule = ruleFor(request.getRequestURI());
if (rule != null) {
    String key = rule.name + ':' + (rule.perUser ? userKey(request) : "ip:" + request.getRemoteAddr());
    long retryAfter = limiter.tryConsume(key, rule.perMinute);
    if (retryAfter > 0) {
        meterRegistry
                .counter("wallet.ratelimit.rejected", "rule", rule.name)
                .increment();
        writeTooManyRequests(request, response, retryAfter);
        return;
    }
}
filterChain.doFilter(request, response);
```

กฎการจับคู่เลือกคีย์และใช้งบประมาณ เวลาหน่วงเชิงบวกเพิ่มตัวชี้วัดการปฏิเสธและเขียนการตอบสนองทันที การกลับมาที่นี่ป้องกันไม่ให้ตัวควบคุมจัดการคำขอนี้ การผ่านตัวจำกัดยังคงมีการตรวจสอบสิทธิ์

## วิธีตรวจสอบ

เปรียบเทียบกฎการเข้าสู่ระบบและการโอนเงินใน [ตัวกรอง](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java) ปฏิบัติตามการปฏิเสธใน [`RateLimitIntegrationTest`](../../../backend/src/test/java/com/example/wallet/RateLimitIntegrationTest.java) การตอบสนองนี้เกิดขึ้นก่อน MVC [Controller Advice และการจัดการข้อยกเว้น](exception-handling.md)

---

ก่อนหน้า · [Servlet Filter และบริบทของคำขอ](servlet-filters.md) · ถัดไป · [การจับคู่คำขอใน Spring MVC](spring-mvc.md)
