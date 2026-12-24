# การเลือก Bean ตามเงื่อนไข

[English](../../en/concepts/conditional-beans.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเริ่มระบบและเชื่อมส่วนประกอบ

## ระบบเลือกใช้หน่วยความจำหรือ Redis ผ่าน Interface เดียวกันได้อย่างไร?

กระเป๋าเงินสามารถนับคำขอในกระบวนการนี้หรือใช้ร้านค้า Redis ที่แบ่งปัน ทั้งการนำไปใช้สอดคล้องกับ `RateLimiter` คุณสมบัติเริ่มต้นกำหนดว่าอันใดพร้อมใช้งานสำหรับการฉีด

```mermaid
flowchart TD
    N0["ร้านค้าจำกัดอัตรา"] --> N1["ขาดหายหรือความจำ"] --> N2["ถังเก็บข้อมูลท้องถิ่น"] --> N3["ความสัมพันธ์ RateLimiter"]
    N0 --> N4["Redis"] --> N5["ตัวจำกัด Redis"] --> N3
    N0 --> N6["ค่าที่ไม่ทราบ"] --> N7["เงื่อนไขใดไม่ตรง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TokenBucketRateLimiter.java · L17–19](../../../backend/src/main/java/com/example/wallet/config/TokenBucketRateLimiter.java#L17-L19)

```java
@Component
@ConditionalOnProperty(name = "wallet.rate-limit.store", havingValue = "memory", matchIfMissing = true)
public class TokenBucketRateLimiter implements RateLimiter {
```

การนำไปใช้หน่วยความจำเลือกเข้าร่วมเมื่อคุณสมบัติขาดหาย ตัวนับของมันอยู่ในอินสแตนซ์แอปพลิเคชันนี้ ดังนั้นการเพิ่มอินสแตนซ์อื่นสร้างชุดตัวนับท้องถิ่นอีกชุด

[RedisRateLimiter.java · L31–33](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L31-L33)

```java
@Component
@ConditionalOnProperty(name = "wallet.rate-limit.store", havingValue = "redis")
public class RedisRateLimiter implements RateLimiter {
```

การนำไปใช้ Redis ต้องการการจับคู่แบบชัดเจน การเลือกเป็นคำตัดสินเริ่มต้น การจัดการการหยุดชะงักของ Redis ขณะประมวลผลคำขอเป็นความกังวลแยกต่างหากที่ครอบคลุมโดย [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](circuit-breaker.md)

## วิธีตรวจสอบ

ตรวจสอบพารามิเตอร์ `RateLimiter` ใน [`SecurityConfig`](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java) หากชื่อร้านค้าไม่เป็นที่รู้จักและไม่มี bean อื่นๆ Spring จะไม่สามารถตอบสนองการพึ่งพาได้ ค่าที่สะกดผิดแตกต่างจากคุณสมบัติที่ขาดหายไป

---

ก่อนหน้า · [การผูกค่ากำหนดกับชนิดข้อมูล](spring-properties.md) · ถัดไป · [Spring Profile และงานเมื่อเริ่มระบบ](spring-profiles.md)
