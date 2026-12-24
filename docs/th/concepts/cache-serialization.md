# ความเข้ากันได้ของออบเจ็กต์ในแคช

[English](../../en/concepts/cache-serialization.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การแคชรายงาน

## ทำไมการเปิดรายงานครั้งแรกหลังอัปเกรดจึงอาจช้าลง?

แคชเก็บรายงาน Java ที่ซีเรียลไลซ์ไว้ ไบต์ของมันอาจมีชีวิตอยู่เกินกว่าเวอร์ชันของโค้ดที่เขียนมัน การย้ายคลาสรายงานอาจทิ้งรายการที่แอปพลิเคชันใหม่ไม่สามารถอ่านได้ แม้ Redis จะทำงานปกติ

```mermaid
flowchart TD
    N0["คลาสที่ซีเรียลไลซ์แล้วแบบเก่า"] --> N1["การอ่านล้มเหลว"] --> N2["บันทึกข้อผิดพลาดของแคช"] --> N3["โหลดจากบัญชีแยกประเภท"] --> N4["แทนที่รายการ"] --> N5["การอ่านถัดไปสำเร็จ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[MonthlySummary.java · L16–24](../../../backend/src/main/java/com/example/wallet/reporting/domain/model/MonthlySummary.java#L16-L24)

```java
public record MonthlySummary(
        UUID walletId,
        YearMonth month,
        BigDecimal totalIn,
        BigDecimal totalOut,
        BigDecimal topups,
        long entryCount,
        Instant computedAt)
        implements Serializable {
```

รายงานนำไปใช้ `Serializable` และรวมถึงกระเป๋าเงิน เดือน ยอดรวม จำนวนรายการ และเวลาการคำนวณ แคชเป็นแบบใช้แล้วทิ้งเพราะรายงานเดียวกันสามารถสร้างใหม่จากบัญชีแยกประเภทได้ การเปลี่ยนแปลงเอกลักษณ์คลาสที่เก็บไว้สามารถทำให้ไบต์เก่าใช้งานไม่ได้

[MonthlySummaryCacheIntegrationTest.java · L132–146](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L132-L146)

```java
byte[] key =
        ("wallet:cache:monthlySummary::" + walletId + ":" + previous.month()).getBytes(StandardCharsets.UTF_8);
byte[] oldEntry = serializedAs(current, "com.example.wallet.domain.model.MonthlySummary");
redis.execute((RedisCallback<Boolean>)
        connection -> connection.stringCommands().set(key, oldEntry));
double errorsBefore = meterRegistry.get("wallet.cache.errors").counter().count();

assertThat(useCase.get(dave.id(), previous.month()).totalIn()).isEqualByComparingTo("70.00");
double errorsAfterFirstRead =
        meterRegistry.get("wallet.cache.errors").counter().count();
assertThat(errorsAfterFirstRead).isGreaterThan(errorsBefore);

// The first read replaced the entry, so the next one is a normal hit.
assertThat(useCase.get(dave.id(), previous.month()).totalIn()).isEqualByComparingTo("70.00");
assertThat(meterRegistry.get("wallet.cache.errors").counter().count()).isEqualTo(errorsAfterFirstRead);
```

การทดสอบการผสานรวมเขียนรายการด้วยชื่อคลาส Java เดิม คำขอถัดไปกู้คืนยอดรวม 70 บาทและเพิ่มตัวนับข้อผิดพลาด การอ่านครั้งที่สองได้รับยอดรวมเดียวกันโดยไม่มีข้อผิดพลาดแคชครั้งที่สอง เป็นหลักฐานว่ารายการถูกแทนที่

## วิธีตรวจสอบ

เปรียบเทียบข้อผิดพลาดครั้งเดียวหลังการติดตั้งกับข้อผิดพลาดซ้ำๆ ในการอ่านทุกครั้งที่ [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](cache-fallback.md) สามารถคืนรายงานที่ถูกต้องแม้ว่าการเขียนแทนที่ล้มเหลว ตรวจสอบตัวนับข้อผิดพลาดและสถานะการตอบกลับด้วย

---

ก่อนหน้า · [การล้างแคชรายงานหลังการกู้คืนข้อมูล](cache-eviction.md) · ถัดไป · [การใช้โควตาคำขอร่วมกันหลายอินสแตนซ์](distributed-rate-limiting.md)
