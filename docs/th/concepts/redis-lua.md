# การใช้ Lua แบบอะตอมมิกและอายุของ Bucket

[English](../../en/concepts/redis-lua.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การจำกัดคำขอร่วมกันหลายอินสแตนซ์

## อะไรป้องกันเซิร์ฟเวอร์สองเครื่องใช้ Token สุดท้ายพร้อมกัน?

หากเซิร์ฟเวอร์สองเครื่องอ่าน token ที่เหลือแยกกัน ทั้งคู่อาจเชื่อว่าสามารถใช้มันได้ Wallet ถาม Redis ให้อ่าน refill ตัดสินใจและเขียนในสคริปต์เดียว Redis รันสคริปต์โดยไม่มีการแทรกแซงจาก client อื่นระหว่างปฏิบัติการเหล่านั้น

```mermaid
flowchart TD
    N0["กุญแจเดียว"] --> N1["นาฬิกา Redis และ hash"] --> N2["เติมเต็มจนเต็มความจุ"]
    N2 --> N3["โทเค็นพร้อมใช้งาน"] --> N4["ลบหนึ่งออก"] --> N5["บันทึกและหมดอายุ"]
    N2 --> N6["น้อยเกินไป"] --> N7["คำนวณเวลารอ"] --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RedisRateLimiter.java · L41–51](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L41-L51)

```java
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
```

Hash เก็บ tokens และ ts `TIME` จัดหาเวลาเดียวให้ทุกอินสแตนซ์ สคริปต์แปลง timestamp เป็นไมโครวินาที เริ่ม bucket ที่ว่างเต็มและเพิ่มเศษส่วนของความจุต่อวินาทีสำหรับเวลาที่ผ่านไป Cap ป้องกัน bucket ที่ไม่ใช้งานสะสมเครดิตไม่จำกัด

[RedisRateLimiter.java · L52–60](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L52-L60)

```java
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

Request ที่สำเร็จสิ้นเปลือง token หนึ่งตัวและคืนค่าเป็นศูนย์ มิฉะนั้นสคริปต์ปัดเศษเวลา wait เป็นวินาที ทั้งสองเส้นทางเขียนสถานะที่อัปเดตและต่ออายุ expiry 120,000 ms ซึ่งลบ key ที่ไม่ใช้งานหลังจากสองนาที แยกจากเวลาที่สั้นกว่ามากจนกว่าจะถึง token ถัดไป

## วิธีตรวจสอบ

สำหรับคำขอ 3 ครั้งต่อนาที โทเค็นหนึ่งตัวใช้เวลาเติมประมาณ 20 วินาที [การทดสอบ Redis](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterTest.java#L51-L62) ตรวจสอบค่ารอที่ส่งกลับมาและยืนยันอายุคีย์ที่เป็นบวก การรอสองนาทีไม่จำเป็นสำหรับการลองใหม่ปกติ

---

ก่อนหน้า · [การใช้โควตาคำขอร่วมกันหลายอินสแตนซ์](distributed-rate-limiting.md) · ถัดไป · [การจำกัดคำขอเฉพาะอินสแตนซ์เมื่อ Redis ล่ม](rate-limit-fallback.md)
