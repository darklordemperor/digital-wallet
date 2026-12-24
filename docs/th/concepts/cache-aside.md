# การอ่านข้อมูลแบบ Cache-Aside

[English](../../en/concepts/cache-aside.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การแคชรายงาน

## เปิดรายงานซ้ำแล้วระบบข้ามงานส่วนไหนได้บ้าง?

เมื่อเกิด Cache miss แอปพลิเคชันจะโหลดรายงานจาก ledger และบันทึกผลลัพธ์ไว้สำหรับภายหลัง เมื่อเกิด Hit Spring สามารถคืนผลลัพธ์นั้นได้โดยไม่ต้องคำนวณซ้ำ ข้อมูลต้นทางยังคงอยู่ใน PostgreSQL รูปแบบนี้เรียกว่า cache-aside

```mermaid
flowchart TD
    N0["ตรวจสอบเจ้าของและช่วงเวลา"] --> N1["ค้นหาสรุป"]
    N1 --> N2["Hit"] --> N3["รายงานที่บันทึกไว้"]
    N1 --> N4["Miss"] --> N5["รวมบัญชีแยกประเภท"] --> N6["เก็บผลลัพธ์"] --> N7["ส่งรายงานที่คำนวณแล้ว"]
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

Spring ตัดสินการเรียกไปยัง bean แยกนี้ เมื่อเกิด miss วิธีจะสร้างรายงานโดยใช้ [ยอดรวม ledger](../../../backend/src/main/java/com/example/wallet/reporting/domain/model/MonthlySummary.java#L26-L30) เมื่อเกิด Hit ร่างของวิธีที่ถูกตัดสามารถข้ามได้ การเรียกวิธีที่ถูกแคชโดยตรงภายในคลาสของมันเองจะข้าม [Spring Proxy และการเรียกเมธอดในคลาสเดียวกัน](spring-proxies.md)

[MonthlySummaryCacheIntegrationTest.java · L104–108](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L104-L108)

```java
// A row added behind the cache's back is not seen until a refresh: proof the second read was a hit.
topupInMonth(alice, "50.00", previous);
assertThat(useCase.get(alice.id(), month).totalIn()).isEqualByComparingTo("100.00");
assertThat(useCase.refresh(alice.id(), month).totalIn()).isEqualByComparingTo("150.00");
assertThat(useCase.get(alice.id(), month).totalIn()).isEqualByComparingTo("150.00");
```

การทดสอบเริ่มต้นด้วยรายงาน 100 บาทที่แคชแล้ว เพิ่ม 50 บาทไปยัง ledger ทางประวัติศาสตร์ด้านหลังแคช การอ่านปกติยังคงคืน 100 การรีเฟรชแบบชัดเจนคำนวณใหม่เป็น 150 และการอ่านถัดไปคืนค่าที่อัปเดตแล้ว

## วิธีตรวจสอบ

เปรียบเทียบ [การออกแบบคีย์ Redis และแยกข้อมูลกระเป๋า](redis-keys.md) กับ Aggregation Cache hit ช่วยประหยัดส่วนหนึ่งของงาน กรณีการใช้งานการโอนยังคงอ่านและล็อกยอดเงินในกระเป๋าเงินจริงก่อนจะใช้จ่ายเงิน

---

ก่อนหน้า · [การออกแบบคีย์ Redis และแยกข้อมูลกระเป๋า](redis-keys.md) · ถัดไป · [อายุของข้อมูลในแคชและ TTL](cache-ttl.md)
