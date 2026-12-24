# Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม

[English](../../en/concepts/circuit-breaker.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การรับมือเมื่อ API ขัดข้อง

## ทุกคำขอต้องรอ Redis ที่กำลังขัดข้องหรือไม่?

เมื่อ Redis rate limiting ล้มเหลว แอปพลิเคชันยังคงตัดสินใจโดยใช้ local token bucket หลังจากข้อผิดพลาดติดกัน มันจะหยุดเรียก Redis ชั่วคราว สิ่งนี้ปกป้อง latency ของคำขอในขณะที่การพึ่งพากู้คืน

```mermaid
flowchart TD
    N0["ปิดและใช้ Redis"] --> N1["ถึงเกณฑ์ความล้มเหลว"] --> N2["เปิดและใช้ bucket ท้องถิ่น"] --> N3["ช่วงพักเย็นสิ้นสุดลง"] --> N4["การตรวจสอบหนึ่งครั้ง"]
    N4 --> N5["สำเร็จ"] --> N0
    N4 --> N6["ล้มเหลว"] --> N2
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RedisRateLimiter.java · L122–134](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L122-L134)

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
```

เมื่อวงจรเปิด วิธีนี้จะใช้ local limiter ทันที ความล้มเหลวในการเข้าถึงข้อมูลยังกระตุ้น fallback นี้และบันทึกความล้มเหลว การตัดสินใจในท้องถิ่นไม่สามารถบังคับงบประมาณรวมเดียวผ่านเซิร์ฟเวอร์หลายเซิร์ฟเวอร์ได้

[RedisRateLimiter.java · L144–155](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L144-L155)

```java
    synchronized (lock) {
        if (state == CircuitState.CLOSED) {
            return true;
        }
        if (state == CircuitState.OPEN && nanoTime.getAsLong() - openedAtNanos >= openNanos) {
            // Let exactly one caller probe Redis; everyone else stays on the fallback meanwhile.
            state = CircuitState.HALF_OPEN;
            return true;
        }
        return false;
    }
}
```

การซิงโครไนซ์อนุญาตให้มีผู้เรียกเพียงคนเดียวเข้าสู่สถานะ half-open หลังจาก cooldown ผู้เรียกอื่นๆ ยังคงทำงานในท้องถิ่น [ค่าเริ่มต้นของ constructor](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L87-L89) คือความล้มเหลวติดกันสามครั้งและช่วงเวลาเปิด 30 วินาที การตั้งค่าการติดตั้งสามารถแทนที่สิ่งเหล่านี้ได้

## วิธีตรวจสอบ

อ่าน [การทดสอบวงจร](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterCircuitTest.java) เพื่อแยกความแตกต่างระหว่างข้อผิดพลาดเดียว วงจรเปิด การกู้คืนที่สำเร็จ และการ probe ที่ล้มเหลว [การจำกัดคำขอในบริการแจ้งเตือน](notification-limits.md) จะหยุดทำงานหลังจากความล้มเหลว Redis ครั้งแรกแรก รายงานรายเดือนของ cache มี [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](cache-fallback.md) ของตัวเอง

---

ก่อนหน้า · [Token Bucket และการใช้โควตาร่วมกัน](token-bucket.md) · ถัดไป · [Timeout และการเว้นช่วงก่อนส่ง HTTP ซ้ำ](http-retries.md)
