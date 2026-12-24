# อายุของข้อมูลในแคชและ TTL

[English](../../en/concepts/cache-ttl.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การแคชรายงาน

## รายงานรายเดือนที่เก็บในแคชอยู่ได้นานเท่าไร?

อายุการใช้งาน หรือ TTL กำหนดอายุการใช้งานให้กับค่าที่บันทึกไว้ สำหรับรายงานที่เขียนที่ 09:00 ด้วยค่าเริ่มต้นของ Redis รายการจะหมดอายุที่ 15:00 เว้นแต่จะถูกแทนที่หรือลบก่อน การหมดอายุทำให้การอ่านครั้งถัดไปมีหน้าที่ในการโหลดรายงานอีกครั้ง

```mermaid
flowchart TD
    N0["เขียนรายงานเวลา 09:00"] --> N1["อายุการใช้งานหกชั่วโมง"] --> N2["หมดอายุเวลา 15:00"] --> N3["การอ่านถัดไป Miss"] --> N4["Recalculate"]
    N5["รีเฟรชเวลาเที่ยง"] --> N6["อายุการใช้งานใหม่จากเที่ยง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L155–158](../../../backend/src/main/resources/application.yml#L155-L158)

```yaml
cache:
  # Report cache (monthly summaries): memory = per instance, redis = shared (needs spring.data.redis.*).
  store: ${CACHE_STORE:memory}
  ttl: ${CACHE_TTL:PT6H}
```

ส่วนหลังกำหนดค่า `PT6H` ซึ่งเป็นระยะเวลา ISO 8601 หกชั่วโมง นี่คือค่าการตั้งค่าแคชรายงาน การทดสอบการผสานรวม [ครอบทับด้วย `PT10M`](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L42-L49) อธิบายว่าทำไมการยืนยันจึงใช้ขอบเขตบน 600 วินาที

[CacheConfig.java · L48–55](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L48-L55)

```java
@Bean
@ConditionalOnProperty(name = "wallet.cache.store", havingValue = "redis")
CacheManager redisCacheManager(
        RedisConnectionFactory connectionFactory, @Value("${wallet.cache.ttl:PT6H}") Duration ttl) {
    RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
            .prefixCacheNameWith("wallet:cache:")
            .entryTtl(ttl)
            .disableCachingNullValues();
```

ผู้จัดการ Redis ใช้ `entryTtl` กับงานเขียน การกำหนดค่านี้ไม่ได้เลือกที่จะขยายอายุการใช้งานในการอ่านทุกครั้ง [memory manager](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L67-L71) ใช้ map แบบพร้อมกันและไม่มีอายุเทียบเท่าที่นี่

## วิธีตรวจสอบ

เปรียบเทียบการเข้าถึงปกติกับ [การคำนวณใหม่ การล้างแคช และการหมดอายุ](cache-invalidation.md) จากนั้นเปรียบเทียบ [การใช้ Lua แบบอะตอมมิกและอายุของ Bucket](redis-lua.md) ซึ่งถูกรีเซ็ตในการตรวจสอบอัตราทุกครั้งที่หกชั่วโมงและสองนาทีอยู่ในข้อมูล Redis ที่แตกต่างกัน

---

ก่อนหน้า · [การอ่านข้อมูลแบบ Cache-Aside](cache-aside.md) · ถัดไป · [ความเสี่ยงจาก Cache Stampede](cache-stampede.md)
