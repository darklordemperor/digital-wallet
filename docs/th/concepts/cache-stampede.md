# ความเสี่ยงจาก Cache Stampede

[English](../../en/concepts/cache-stampede.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การแคชรายงาน

## แปดคำขอพร้อมกันทำให้คำนวณรายงานเดียวกันแปดครั้งได้ไหม?

หากหลายคำขอค้นหา key เดียวกันแล้วไม่พบข้อมูลก่อนที่คำขอแรกจะบันทึกผล ทุกคำขออาจคำนวณข้อมูลชุดเดิมพร้อมกัน ปัญหานี้เรียกว่า cache stampede ในโปรเจกต์นี้ต้องเป็นกระเป๋าเดียวกันและเดือนเดียวกัน เช่น ลูกค้าคนเดียวเปิดหลายแท็บหรือกดซ้ำ ลูกค้าคนละคนมักใช้ key ต่างกัน

```mermaid
flowchart TD
    N0["กระเป๋าเงินเย็นและเดือน"] --> N1["คำขอ A Miss"] --> N2["การคำนวณบัญชีแยกประเภท A"] --> N3["เขียนรายงาน"]
    N0 --> N4["คำขอ B Miss"] --> N5["การคำนวณบัญชีแยกประเภท B"] --> N3
    N3 --> N6["Hit ในภายหลัง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[MonthlySummaryCache.java · L31–35](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryCache.java#L31-L35)

```java
@Cacheable(cacheNames = CACHE, key = "#walletId + ':' + #month.month()")
@Transactional(readOnly = true)
public MonthlySummary get(UUID walletId, BangkokMonth month) {
    return MonthlySummary.of(walletId, month, ledgerTotals, clock.instant());
}
```

วิธีการใช้การดู `@Cacheable` ทั่วไป ไม่มีตัวเลือกโหลดแบบซิงโครไนซ์บนแอโนเทชันและไม่มีประสานงานแบบ per-key ในวิธีการนี้ ผู้เรียกพร้อมกันแต่ละคนสามารถเข้าถึงบัญชีแยกประเภทก่อนที่ผลลัพธ์จะปรากฏ

[CacheConfig.java · L56–64](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L56-L64)

```java
// Lettuce writes in the background by default: a read right after a refresh could still see the old entry,
// and a failed write would never reach errorHandler().
RedisCacheWriter writer = RedisCacheWriter.create(
        connectionFactory, RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);
return RedisCacheManager.builder(writer)
        .cacheDefaults(defaults)
        .initialCacheNames(Set.of(MonthlySummaryEviction.CACHE))
        .enableStatistics()
        .build();
```

การเขียนทันทีให้ผู้เรียกสังเกตการเขียนที่เสร็จสมบูรณ์หรือจัดการข้อผิดพลาดในการเขียนได้ พวกเขาไม่สามารถรวมการคำนวณที่กำลังดำเนินการอยู่ได้ ผู้จัดการ Redis ที่แบ่งปันให้อินสแตนซ์นำกลับมาใช้ค่าที่เสร็จสิ้นได้แต่ไม่ได้ให้วิธีการโหลดเดียวข้ามอินสแตนซ์

## วิธีตรวจสอบ

ในการทดสอบแยกโดยใช้ cache bean ของโปรเจกต์ Redis 8 และ `LedgerTotals` จำลองที่ตั้งใจให้ตอบช้าเพื่อให้คำขอซ้อนกัน เมื่ออ่าน key เดียวกันที่ยังไม่มีใน cache พร้อมกันแปดครั้ง ระบบโหลดข้อมูลแปดครั้ง เมื่ออ่านซ้ำขณะที่มีข้อมูลใน cache ยอดโหลดไม่เพิ่ม เมื่ออ่านหลัง TTL ที่ตั้งไว้สามวินาทีหมดลง ยอดโหลดเพิ่มอีกหนึ่งครั้ง การทดลองนี้ไม่ได้วัด throughput ใน production แนวทางหนึ่งที่อาจนำมาปรับใช้คือรวมงานโหลดที่ใช้ key เดียวกันเข้าด้วยกัน หากต้องการยืนยันว่าป้องกันได้ทั้งคลัสเตอร์ต้องทดสอบหลาย instance เพิ่มด้วย

---

ก่อนหน้า · [อายุของข้อมูลในแคชและ TTL](cache-ttl.md) · ถัดไป · [การล้างแคชรายงานหลังการกู้คืนข้อมูล](cache-eviction.md)
