# Token Bucket และการใช้โควตาร่วมกัน

[English](../../en/concepts/token-bucket.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การรับมือเมื่อ API ขัดข้อง

## ทำไมลูกค้าส่งคำขอติดกันได้หลายครั้งทั้งที่มีการจำกัดจำนวน?

จินตนาการถึงถังที่มีความสามารถหกและอัตราการเติมหกโทเค่นต่อนาที การร้องขอหกครั้งทันทีสามารถบริโภคถังเต็มได้ การรอสิบวินาทีจะได้โทเค่นใหม่หนึ่งโทเค่น ตัวอย่างนี้ใช้ความสามารถสมมติ

```mermaid
flowchart TD
    N0["เวลาที่ผ่านไป"] --> N1["เติมเต็มจนเต็มความจุ"] --> N2["ตรวจสอบโทเค็นที่มีอยู่"]
    N2 --> N3["อย่างน้อยหนึ่ง"] --> N4["ตัดทอนหนึ่ง"] --> N5["Allow"]
    N2 --> N6["น้อยกว่าหนึ่ง"] --> N7["คำนวณเวลารอ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TokenBucketRateLimiter.java · L67–77](../../../backend/src/main/java/com/example/wallet/config/TokenBucketRateLimiter.java#L67-L77)

```java
synchronized long tryConsume(int capacity, long now) {
    double refill = (double) (now - lastRefillNanos) * capacity / NANOS_PER_MINUTE;
    tokens = Math.min(capacity, tokens + refill);
    lastRefillNanos = now;
    if (tokens >= 1.0) {
        tokens -= 1.0;
        return 0;
    }
    double secondsUntilToken = (1.0 - tokens) * 60.0 / capacity;
    return Math.max(1, (long) Math.ceil(secondsUntilToken));
}
```

การนำไปใช้แบบในหน่วยความจำจะซิงโครไนซ์ถังแต่ละถัง ใช้เวลาที่ใช้ไปเพื่อเพิ่มโทเค่นเศษส่วนและจำกัดผลลัพธ์ การปัดเศษการรอขึ้นจะหลีกเลี่ยงการบอกให้เรียกใช้เรียกก่อนที่โทเค่นเต็มจะพร้อม

[RedisRateLimiter.java · L41–60](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L41-L60)

```lua
local capacity = tonumber(ARGV[1])
local t = redis.call('TIME')
local now = tonumber(t[1]) * 1000000 + tonumber(t[2])
local data = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(data[1])
local ts = tonumber(data[2])
if tokens == nil or ts == nil then
  tokens = capacity
  ts = now
end
tokens = math.min(capacity, tokens + (now - ts) * capacity / 60000000)
local retry = 0
if tokens >= 1 then
  tokens = tokens - 1
else
  retry = math.max(1, math.ceil((1 - tokens) * 60 / capacity))
end
redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'ts', tostring(now))
redis.call('PEXPIRE', KEYS[1], 120000)
return retry
```

การนำไปใช้ Redis รันการคำนวณในสคริปต์ Lua เดียวโดยใช้เวลาของ Redis หลายอินสแตนซ์แบ็กเอนด์อัปเดตถังเดียวกันโดยไม่แบ่งการอ่านและการเขียนข้ามการเรียกแยกกัน ถังจะหมดอายุหลังจากสองนาทีที่ไม่ใช้งาน

## วิธีตรวจสอบ

เปรียบเทียบ [เส้นทาง Redis configuration](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L122-L134) กับวิธีการท้องถิ่น ถังท้องถิ่นสองถังที่อิสระสามารถใช้จ่ายความสามารถของตัวเองได้ กุญแจ Redis ที่แบ่งปันให้อินสแตนซ์หนึ่งงบประมาณในขณะที่ Redis พร้อมใช้งาน

---

ก่อนหน้า · [การจำกัดคำขอและ HTTP 429](rate-limiting.md) · ถัดไป · [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](circuit-breaker.md)
