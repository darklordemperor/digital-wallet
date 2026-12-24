# การจำกัดคำขอเฉพาะอินสแตนซ์เมื่อ Redis ล่ม

[English](../../en/concepts/rate-limit-fallback.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การจำกัดคำขอร่วมกันหลายอินสแตนซ์

## ลูกค้ายังได้รับ HTTP 429 ระหว่างที่ Redis ล่มได้ไหม?

กระเป๋าเงินยังคงจำกัดคำขอเมื่อร้านค้าส่วนกลางไม่พร้อมใช้งาน แต่ละกระบวนการเก็บถังชั่วคราวของตัวเองไว้ เมื่อมีอินสแตนซ์สองตัว คำขอที่กระจายไปทั่วทั้งสองสามารถบริโภคมากกว่าโควตาของอินสแตนซ์เดียวได้ ขอบเขตส่วนกลางจะหย่อนยานลงจนกว่า Redis จะฟื้นตัว

```mermaid
flowchart TD
    N0["คำขอ"] --> N1["สามารถเรียก Redis ได้"]
    N1 --> N2["สำเร็จ"] --> N3["การตัดสินใจร่วมกัน"]
    N1 --> N4["เก็บข้อผิดพลาด"] --> N5["ถังเก็บข้อมูลท้องถิ่น"]
    N0 --> N6["วงจรเปิด"] --> N5
    N5 --> N7["อนุญาตหรือขอให้รอ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RedisRateLimiter.java · L122–135](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L122-L135)

```java
public long tryConsume(String key, int perMinute) {
    if (!shouldCallRedis()) {
        return useFallback(key, perMinute);
    }
    try {
        Long retryAfter = redis.execute(SCRIPT, List.of(KEY_PREFIX + key), Integer.toString(perMinute));
        onSuccess();
        return retryAfter == null ? 0 : retryAfter;
    } catch (DataAccessException ex) {
        errors.increment();
        onFailure(ex);
        return useFallback(key, perMinute);
    }
}
```

ข้อยกเว้นของร้านค้าจะเพิ่มตัวนับข้อผิดพลาดและส่งคำขอนี้ไปยังจุดสำรองทันที [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](circuit-breaker.md) ควบคุมว่าคำขอภายหลังควรพยายามเรียก Redis อีกครั้งหรือไม่ แม้การเรียกที่ล้มเหลวเพียงครั้งเดียวก็สามารถใช้ถังท้องถิ่นได้ก่อนที่เบรกเกอร์จะเปิด

[RedisRateLimiterCircuitTest.java · L94–104](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterCircuitTest.java#L94-L104)

```java
@Test
void fallbackStillLimitsWhileOpen() {
    redisDown();
    for (int i = 0; i < 3; i++) {
        limiter.tryConsume("warmup:" + i, 30);
    }

    assertThat(limiter.tryConsume("login:ip:1", 2)).isZero();
    assertThat(limiter.tryConsume("login:ip:1", 2)).isZero();
    assertThat(limiter.tryConsume("login:ip:1", 2)).isPositive();
}
```

การทดสอบเปิดวงจรและให้โทเค็นสองตัวกับอัตลักษณ์ท้องถิ่นหนึ่งตัว การเรียกสองครั้งสำเร็จและครั้งที่สามส่งกลับความหน่วงเชิงบวก ในช่วงการฟื้นตัวที่สำเร็จ [ฝั่งหลังรีเซ็ตการล้มเหลวสำรอง](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L157-L167) ดังนั้นถังท้องถิ่นที่ล้าสมัยจึงไม่ถูกพาเข้าสู่การหยุดทำงานครั้งต่อไป

## วิธีตรวจสอบ

เปรียบเทียบตัวนับข้อผิดพลาดของร้านค้ากับ [การตัดสินใจล้มเหลวสำรอง](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L107-L118) ในขณะที่วงจรเปิด คำขอสามารถยังคงใช้จุดสำรองได้โดยไม่สร้างข้อผิดพลาด Redis สำหรับแต่ละการเรียก ตรวจสอบเกจวงจรต่ออินสแตนซ์

---

ก่อนหน้า · [การใช้ Lua แบบอะตอมมิกและอายุของ Bucket](redis-lua.md) · ถัดไป · [การจำกัดคำขอในบริการแจ้งเตือน](notification-limits.md)
