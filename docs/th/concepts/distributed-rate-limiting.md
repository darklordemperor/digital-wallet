# การใช้โควตาคำขอร่วมกันหลายอินสแตนซ์

[English](../../en/concepts/distributed-rate-limiting.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การจำกัดคำขอร่วมกันหลายอินสแตนซ์

## เพิ่ม Backend อีกหนึ่งอินสแตนซ์แล้วโควตาลูกค้าจะเพิ่มเป็นสองเท่าไหม?

เมื่อ load balancer ส่งคำขอสองคำขอไปยัง backends ที่ต่างกัน ทั้งคู่ต้องการจำนวนที่เหมือนกันสำหรับกฎร่วมกัน Redis limiter ใช้คีย์ร่วมกัน ลูกค้าคนเดียวกันสามารถใช้จ่ายความจุที่มีอยู่ผ่านเซิร์ฟเวอร์ใดก็ได้ แต่คำขอแต่ละคำขอจะบริโภคจากยอดคงเหลือของ token นั้นเพียงหนึ่งเดียว

```mermaid
flowchart TD
    N0["Backend A"] --> N1["Bucket Redis เดียวกัน"]
    N2["Backend B"] --> N1
    N1 --> N3["โทเค็นพร้อมใช้งาน"] --> N4["อนุญาตคำขอ"]
    N1 --> N5["ไม่มีข้อมูล"] --> N6["ทำใหม่หลังจากเติมเต็ม"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RateLimitFilter.java · L62–69](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L62-L69)

```java
private Rule ruleFor(String path) {
    return switch (path) {
        case "/api/v1/auth/login", "/api/v1/auth/register" -> new Rule("auth", properties.authPerMinute(), false);
        case "/api/v1/auth/refresh", "/api/v1/auth/logout" ->
            new Rule("refresh", properties.refreshPerMinute(), false);
        case "/api/v1/transfers" -> new Rule("transfer", properties.transferPerMinute(), true);
        case "/api/v1/topups" -> new Rule("topup", properties.topupPerMinute(), true);
        case "/api/v1/auth/login/mfa" -> new Rule("auth", properties.authPerMinute(), false);
```

เส้นทางเลือกกฎ การเข้าสู่ระบบและการลงทะเบียนแบ่งปันงบประมาณ IP ในขณะที่การโอนและการเติมเงินใช้กฎแยกตามผู้ใช้ [ผู้สร้างคีย์](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L47-L50) รวมกฎกับตัวตนผู้เรียกก่อนที่ limiter จะเพิ่มคำนำหน้า

[RedisRateLimiterTest.java · L76–96](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterTest.java#L76-L96)

```java
void concurrentCallersFromSeveralInstancesShouldShareOneBudget() throws Exception {
    // Two limiter objects stand in for two backend instances using the same Redis.
    RedisRateLimiter first = limiter(template, new SimpleMeterRegistry());
    RedisRateLimiter second = limiter(template, new SimpleMeterRegistry());
    String key = "transfer:user:" + UUID.randomUUID();
    List<Callable<Long>> calls = new ArrayList<>();
    for (int i = 0; i < 40; i++) {
        RedisRateLimiter limiter = i % 2 == 0 ? first : second;
        calls.add(() -> limiter.tryConsume(key, 10));
    }

    ExecutorService pool = Executors.newFixedThreadPool(8);
    try {
        long allowed = 0;
        for (Future<Long> result : pool.invokeAll(calls)) {
            if (result.get() == 0) {
                allowed++;
            }
        }
        // Exactly the budget passes (the refill during this short test is well under one token).
        assertThat(allowed).isEqualTo(10);
```

วัตถุ limiter สองวัตถุแสดงถึงอินสแตนซ์ backend แยกกันที่แบ่งปัน Redis การทดสอบแบ่งคำขอพร้อมกัน 40 คำขอระหว่างพวกมัน ด้วยคีย์เดียวและความจุสิบพอดีสิบคำขอผ่านในช่วงเวลาสั้นๆ ก่อนที่ token อีกตัวจะเติมใหม่

## วิธีตรวจสอบ

เปรียบเทียบ [การทดสอบคีย์อิสระ](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterTest.java#L64-L73) การใช้จ่าย token สุดท้ายสำหรับตัวตนหนึ่งจะทิ้งคีย์อีกตัวไว้ untouched ในช่วง [การจำกัดคำขอเฉพาะอินสแตนซ์เมื่อ Redis ล่ม](rate-limit-fallback.md) คีย์เดียวกันสามารถมีงบประมาณแยกกันในกระบวนการที่แตกต่างกันแทน

---

ก่อนหน้า · [ความเข้ากันได้ของออบเจ็กต์ในแคช](cache-serialization.md) · ถัดไป · [การใช้ Lua แบบอะตอมมิกและอายุของ Bucket](redis-lua.md)
