# การจำกัดคำขอในบริการแจ้งเตือน

[English](../../en/concepts/notification-limits.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การจำกัดคำขอร่วมกันหลายอินสแตนซ์

## การเชื่อมต่อสตรีมใหม่จะใช้โควตาการเปิดกล่องแจ้งเตือนหรือไม่?

บริการการแจ้งเตือนมีตัวจำกัดของตัวเอง การเปิด event stream และเลือกข้อมูล API ทั่วไปแยกกันตามคีย์ per-user บริการจึงสามารถชะลอการเชื่อมต่อซ้ำๆ โดยไม่ใช้วงเงินคำขอทั่วไปของลูกค้า

```mermaid
flowchart TD
    N0["คำขอที่ผ่านการยืนยันตัวตน"] --> N1["เส้นทางสตรีม"] --> N2["กระบอกสตรีม"]
    N0 --> N3["เส้นทางอื่น"] --> N4["กระบอก API"]
    N2 --> N5["ตรวจสอบโควตา"]
    N4 --> N5
    N5 --> N6["รอเชิงบวก"] --> N7["HTTP 429"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RateLimitFilter.java · L38–49](../../../notification-service/src/main/java/com/example/notification/config/RateLimitFilter.java#L38-L49)

```java
Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
if (limits.enabled()
        && authentication != null
        && authentication.getPrincipal() instanceof AuthenticatedUser user) {
    boolean stream = request.getRequestURI().endsWith("/notifications/stream");
    String rule = stream ? "notification-stream" : "notification";
    long wait = limiter.tryConsume(
            rule + ":user:" + user.userId(), stream ? limits.streamPerMinute() : limits.requestsPerMinute());
    if (wait > 0) {
        meterRegistry.counter("wallet.ratelimit.rejected", "rule", rule).increment();
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(wait));
        problemWriter.write(
```

ตัวกรองเลือกกฎจาก URI และเพิ่ม User ID ที่ผ่านการรับรองแล้ว [ค่าเริ่มต้นที่กำหนดค่าไว้](../../../notification-service/src/main/resources/application.yml#L123-L127) คือคำขอ stream 30 ครั้งและคำขอทั่วไป 240 ครั้งต่อนาที ตัวกรองนับคำขอ HTTP ที่เปิด stream ไม่ใช้ token สำหรับแต่ละข้อความที่ส่งผ่าน

[RateLimiter.java · L74–92](../../../notification-service/src/main/java/com/example/notification/config/RateLimiter.java#L74-L92)

```java
/** Takes one token. Returns 0 when allowed, otherwise the seconds until the next token. */
public long tryConsume(String key, int perMinute) {
    Long failedAt = redisFailedAt;
    if (redisEnabled && (failedAt == null || nanoTime.getAsLong() - failedAt >= REDIS_PAUSE_NANOS)) {
        try {
            Long wait = redis.execute(TAKE, List.of(KEY_PREFIX + key), Integer.toString(perMinute));
            redisFailedAt = null;
            return wait == null ? 0 : wait;
        } catch (DataAccessException ex) {
            redisFailedAt = nanoTime.getAsLong();
            redisErrors.increment();
            log.warn(
                    "Redis failed ({}): this instance counts requests by itself for 30 s",
                    ex.getClass().getSimpleName());
        }
    }
    long now = nanoTime.getAsLong();
    return buckets.computeIfAbsent(key, k -> new Bucket(perMinute, now)).take(perMinute, now);
}
```

การเรียก Redis ล้มเหลวจะเริ่ม [การหยุดชั่วคราว 30 วินาที](../../../notification-service/src/main/java/com/example/notification/config/RateLimiter.java#L28-L31) บริการนี้นับแบบท้องถิ่นในช่วงพัก คำขอทีหลังสามารถลอง Redis อีกครั้ง ซึ่งต่างจากเกณฑ์ความล้มเหลวสามครั้งและ probe แบบเปิดครึ่งหนึ่งของ backend ของ wallet

## วิธีตรวจสอบ

ใน [การทดสอบการหยุดชะงัก](../../../notification-service/src/test/java/com/example/notification/config/RateLimiterTest.java#L39-L50) คำขอสองครั้งทันทีทำให้เกิดการเรียก Redis เพียงครั้งเดียว ย้ายนาฬิกาทดสอบไป 30 วินาทีและสังเกตการพยายามเรียก Redis ครั้งถัดไป ตรวจสอบว่าบริการใดส่งคืน 429 ก่อนปรับวงเงิน backend

---

ก่อนหน้า · [การจำกัดคำขอเฉพาะอินสแตนซ์เมื่อ Redis ล่ม](rate-limit-fallback.md) · ถัดไป · [การกระจายข้อความหลัง Commit และการป้องกันข้อมูลซ้ำ](pubsub-delivery.md)
