# การล้างแคชรายงานหลังการกู้คืนข้อมูล

[English](../../en/concepts/cache-eviction.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การแคชรายงาน

## ถ้ากู้ฐานข้อมูลย้อนหลังแต่ Redis ยังมีรายงานใหม่กว่าจะทำอย่างไร?

การกู้คืนฐานข้อมูลอาจเปลี่ยนแปลงยอดรวมทางประวัติศาสตร์หลายรายการพร้อมกัน การเข้าถึงแคชอาจยังส่งผลลัพธ์ที่คำนวณไว้ก่อนการกู้คืน ผู้ดูแลระบบมีวิธีทำให้แคชรายงานรายเดือนทั้งหมดหมดอายุเมื่อไม่ทราบคีย์ที่ได้รับผลกระทบ

```mermaid
flowchart TD
    N0["กู้คืนประวัติการเปลี่ยนแปลง"] --> N1["สรุปข้อมูลเก่าอาจยังคงอยู่"] --> N2["ผู้ดูแลระบบล้างแคชสรุปข้อมูล"] --> N3["การอ่านถัดไปเป็น Miss"] --> N4["สร้างใหม่จากบัญชีแยกประเภทที่กู้คืน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[AdminController.java · L103–108](../../../backend/src/main/java/com/example/wallet/admin/adapter/in/web/AdminController.java#L103-L108)

```java
@DeleteMapping("/caches/monthly-summary")
@ResponseStatus(HttpStatus.NO_CONTENT)
@Operation(summary = "Drop all cached monthly summaries (e.g. after a database restore)")
public void evictMonthlySummaries() {
    monthlySummaryEviction.evictAll();
}
```

จุดปลายทางทางบริหารจะมอบหมายงานไปยังส่วนต่อประสานการเคลียร์สรุปรายเดือน คำตอบปกติไม่มีเนื้อหา การดำเนินการนี้ครอบคลุมทุกกระเป๋าเงินและเดือนที่แคชอยู่ในแคชที่เลือก ไม่ล้างคีย์จำกัดอัตราที่ไม่เกี่ยวข้องหรือแก้ไขแถวในบัญชีแยกประเภท

[MonthlySummaryCache.java · L44–49](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryCache.java#L44-L49)

```java
@Override
// beforeInvocation: Spring then calls Cache.invalidate() (immediate) instead of clear(), which may be deferred.
@CacheEvict(cacheNames = CACHE, allEntries = true, beforeInvocation = true)
public void evictAll() {
    // annotation-only
}
```

หมายเหตุทำให้รายการทั้งหมดหมดอายุก่อนที่ตัวเมธอดว่างจะทำงาน ด้วยแคช Redis แบบแชร์ อินสแตนซ์จะชี้ไปที่รายการเดียวกัน ด้วยหน่วยความจำท้องถิ่น การล้างกระบวนการหนึ่งจะไม่ทำให้แผนที่ของกระบวนการอื่นหมดอายุ

## วิธีตรวจสอบ

เปรียบเทียบ [การคำนวณใหม่ การล้างแคช และการหมดอายุ](cache-invalidation.md) กับการเคลียร์ทั้งหมด ตรวจสอบ [ข้อผิดพลาด cache](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L86-L95) เพราะความล้มเหลวในการเคลียร์ที่จัดการแล้วอาจทิ้งค่าเก่าไว้ ตรวจสอบยอดรวมที่กู้คืนแล้วและอนุญาตให้คลื่นของ [ความเสี่ยงจาก Cache Stampede](cache-stampede.md) เกิดขึ้น

---

ก่อนหน้า · [ความเสี่ยงจาก Cache Stampede](cache-stampede.md) · ถัดไป · [ความเข้ากันได้ของออบเจ็กต์ในแคช](cache-serialization.md)
