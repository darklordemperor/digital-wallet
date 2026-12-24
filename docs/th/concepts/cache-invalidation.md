# การคำนวณใหม่ การล้างแคช และการหมดอายุ

[English](../../en/concepts/cache-invalidation.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การแคชข้อมูล

## เมื่อแก้ข้อมูลย้อนหลังแล้วจะคำนวณรายงานใหม่ได้อย่างไร?

เดือนก่อนหน้าปกติจะคงที่ การซ่อมข้อมูลภายนอกแอปพลิเคชันอาจยังคงเปลี่ยนแปลงบัญชีแยกประเภท โครงการเสนอการรีเฟรชแบบเจาะจงสำหรับกระเป๋าเงินและเดือนหนึ่งและการเคลียร์ข้อมูลแบบกว้างสำหรับแคชสรุปรายงาน

```mermaid
flowchart TD
    N0["รายงานที่แก้ไขแล้วหนึ่งฉบับ"] --> N1["รีเฟรชคีย์หนึ่งคีย์"] --> N2["คำนวณและแทนที่"]
    N3["รายงานที่ได้รับผลกระทบหลายฉบับ"] --> N4["ขับออกสรุปข้อมูลทั้งหมด"] --> N5["การอ่านถัดไปคำนวณใหม่"]
    N6["TTL ของ Redis หมดอายุ"] --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[MonthlySummaryCache.java · L37–49](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryCache.java#L37-L49)

```java
/** Recomputes from the ledger and overwrites the cached entry. */
@CachePut(cacheNames = CACHE, key = "#walletId + ':' + #month.month()")
@Transactional(readOnly = true)
public MonthlySummary refresh(UUID walletId, BangkokMonth month) {
    return MonthlySummary.of(walletId, month, ledgerTotals, clock.instant());
}

@Override
// beforeInvocation: Spring then calls Cache.invalidate() (immediate) instead of clear(), which may be deferred.
@CacheEvict(cacheNames = CACHE, allEntries = true, beforeInvocation = true)
public void evictAll() {
    // annotation-only
}
```

CachePut ทำงานการคำนวณและแทนที่ค่าหนึ่งแม้คีย์นั้นจะมีอยู่แล้ว CacheEvict พร้อม allEntries จะล้างแคชที่มีชื่อก่อนการเรียกใช้ การอ่านธรรมดาถัดไปจะเติมประชากรเฉพาะรายการที่ขอ

[CacheConfig.java · L50–59](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L50-L59)

```java
CacheManager redisCacheManager(
        RedisConnectionFactory connectionFactory, @Value("${wallet.cache.ttl:PT6H}") Duration ttl) {
    RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
            .prefixCacheNameWith("wallet:cache:")
            .entryTtl(ttl)
            .disableCachingNullValues();
    // Lettuce writes in the background by default: a read right after a refresh could still see the old entry,
    // and a failed write would never reach errorHandler().
    RedisCacheWriter writer = RedisCacheWriter.create(
            connectionFactory, RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);
```

คีย์ Redis ใช้พรีฟิกซ์และกำหนดอายุการใช้งานไว้ โดยค่าเริ่มต้นใน bean นี้คือหกชั่วโมง ผู้เขียนขอเขียนทันทีเพื่อให้การรีเฟรชปรากฏในการอ่านครั้งถัดไป ส่วน [in-memory manager](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L67-L71) ใช้แผนที่แยกและไม่สืบทอด TTL ของ Redis

## วิธีตรวจสอบ

เปรียบเทียบเวลาประทับของอ่านซ้ำปกติกับการรีเฟรชแบบชัดเจนใน [การทดสอบ cache](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java) ส่วน [การล้างแคชรายงานหลังการกู้คืนข้อมูล](cache-eviction.md) สามารถเพิ่มงานฐานข้อมูลได้ หากหลายคำขอพลาดคีย์เดียวกันพร้อมกัน [ความเสี่ยงจาก Cache Stampede](cache-stampede.md) จะแสดงว่าทำไมพวกเขาจึงคำนวณซ้ำได้

---

ก่อนหน้า · [การแคชรายงานของเดือนที่สิ้นสุดแล้ว](caching.md) · ถัดไป · [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](cache-fallback.md)
