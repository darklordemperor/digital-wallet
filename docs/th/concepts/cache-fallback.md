# การอ่านฐานข้อมูลเมื่อแคชขัดข้อง

[English](../../en/concepts/cache-fallback.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การแคชข้อมูล

## ถ้า Redis ใช้งานไม่ได้ ลูกค้ายังเปิดรายงานได้ไหม?

แคชรายงานรายเดือนเป็นการเพิ่มประสิทธิภาพ ข้อมูลบัญชีแยกประเภทยังคงอยู่ใน PostgreSQL โครงการมองว่าการอ่านแคชล้มเหลวเป็นเหตุผลในการคำนวณจากฐานข้อมูลและบันทึกข้อผิดพลาดสำหรับผู้ดูแลระบบ

```mermaid
flowchart TD
    N0["คำขอรายงาน"] --> N1["ค้นหาใน Redis"]
    N1 --> N2["ข้อผิดพลาดของแคช"] --> N3["ข้อผิดพลาดในการนับ"] --> N4["ค้นหาบัญชีแยกประเภท"] --> N5["ส่งรายงาน"]
    N1 --> N6["Hit ในแคช"] --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[CacheConfig.java · L74–84](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L74-L84)

```java
public CacheErrorHandler errorHandler() {
    return new CacheErrorHandler() {
        @Override
        public void handleCacheGetError(RuntimeException ex, Cache cache, Object key) {
            record("get", cache, ex);
        }

        @Override
        public void handleCachePutError(RuntimeException ex, Cache cache, Object key, Object value) {
            record("put", cache, ex);
        }
```

ตัวจัดการข้อผิดพลาดจะบันทึกการดำเนินการแคชโดยไม่โยนข้อผิดพลาดการเข้าถึงแคชเหล่านี้ซ้ำ ทำให้การอ่านที่ไม่มีการแคชสามารถดำเนินต่อไปได้ การเขียนที่ล้มเหลวอาจทำให้การอ่านครั้งถัดไปทำงานเดิมอีกครั้ง ความล้มเหลวของฐานข้อมูลยังคงมีความสำคัญ

[MonthlySummaryCacheIntegrationTest.java · L151–161](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L151-L161)

```java
void redisOutageShouldFallBackToTheDatabase() {
    BangkokMonth previous = BangkokMonth.previous(clock);
    User carol = newUser("cache-carol");
    topupInMonth(carol, "42.00", previous);
    double errorsBefore = meterRegistry.get("wallet.cache.errors").counter().count();

    REDIS.stop();

    assertThat(useCase.get(carol.id(), previous.month()).totalIn()).isEqualByComparingTo("42.00");
    assertThat(meterRegistry.get("wallet.cache.errors").counter().count()).isGreaterThan(errorsBefore);
}
```

การทดสอบการผสานรวมสร้างการเติมเงินของเดือนที่ปิด หยุดคอนเทนเนอร์ Redis ของการทดสอบและขอสรุปรายงาน เป็นการตรวจสอบทั้งยอดรวม 42 บาทและเพิ่มขึ้นในเมตริกข้อผิดพลาดของแคช

## วิธีตรวจสอบ

เปรียบเทียบสิ่งนี้กับ [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](circuit-breaker.md) รายงานคำนวณข้อมูลที่เป็นทางการอีกครั้ง ตัวจำกัดสลับไปใช้สถานะแบบต่ออินสแตนซ์ การหยุดทำงานของ Redis ทั้งสองครั้งมีผลกระทบต่อการดำเนินงานที่แตกต่างกัน

---

ก่อนหน้า · [การคำนวณใหม่ การล้างแคช และการหมดอายุ](cache-invalidation.md) · ถัดไป · [การเข้ารหัสข้อมูลส่วนบุคคลและดัชนีค้นหา](personal-data.md)
