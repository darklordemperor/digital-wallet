# การออกแบบคีย์ Redis และแยกข้อมูลกระเป๋า

[English](../../en/concepts/redis-keys.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#redis-and-caching) · [สารบัญ](../concepts.md#redis-and-caching) · การตั้งค่า Redis

## ทำไมลูกค้าสองคนขอรายงานเดือนเดียวกันแต่ได้คนละผลลัพธ์?

Cache key คือที่อยู่ของผลลัพธ์ที่บันทึกไว้ เดือนเพียงอย่างเดียวจะทำให้ลูกค้าทุกคนอยู่ในช่องเดียวกัน แอปพลิเคชันจะหา wallet ของผู้เรียกก่อน แล้วจึงรวม ID ของมันกับเดือน การตรวจสอบความเป็นเจ้าของยังคงทำงานแม้รายงานจะถูกแคชไว้แล้ว

```mermaid
flowchart TD
    N0["ผู้ใช้ที่ผ่านการยืนยันตัวตน"] --> N1["แก้ไข wallet ID"] --> N2["สร้างกุญแจรายงาน"]
    N3["ปิดเดือนกรุงเทพฯ"] --> N2 --> N4["ค้นหากระเป๋าเงินและเดือนนั้น"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[MonthlySummaryUseCase.java · L26–39](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryUseCase.java#L26-L39)

```java
public MonthlySummary get(UUID userId, YearMonth month) {
    return cache.get(ownWalletId(userId), closed(month));
}

public MonthlySummary refresh(UUID userId, YearMonth month) {
    return cache.refresh(ownWalletId(userId), closed(month));
}

/** The wallet always comes from the authenticated user, never from the request, before any cache access. */
private UUID ownWalletId(UUID userId) {
    return walletAccounts
            .findByUserId(userId)
            .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."))
            .id();
```

ทั้ง get และ refresh resolve wallet ผ่าน authenticated user Wallet ที่หายไปจะยกข้อผิดพลาดก่อนการค้นหาคาเช [การตรวจสอบช่วงเวลา](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryUseCase.java#L42-L48) ปฏิเสธเดือนปัจจุบันและอนาคตของกรุงเทพฯ

[MonthlySummaryCacheIntegrationTest.java · L97–102](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L97-L102)

```java
MonthlySummary first = useCase.get(alice.id(), month);
assertThat(first.totalIn()).isEqualByComparingTo("100.00");
assertThat(first.topups()).isEqualByComparingTo("100.00");
String key = "wallet:cache:monthlySummary::" + aliceWallet.id() + ":" + month;
assertThat(redis.hasKey(key)).isTrue();
assertThat(redis.getExpire(key)).isBetween(1L, 600L);
```

Full key รวม wallet cache prefix, `monthlySummary` cache name, wallet UUID และปี-เดือน Wallet ที่ต่างกันหรือช่วงเวลาต่างกันจะสร้าง entry ใหม่ การทดสอบยังตรวจสอบว่า Redis มอบ lifetime

## วิธีตรวจสอบ

Follow [ลูกค้าคนที่สองในการทดสอบ](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L110-L114) Bob ได้รับผลรวมเป็นศูนย์ของเขาเอง เปรียบเทียบ report key กับ backend `ratelimit:` prefix และ `notification:live` channel Channel คือปลายทางสำหรับ broadcasts ดังนั้นการค้นหาคีย์จึงไม่สามารถดึงข้อความในอดีตของมันได้

---

ก่อนหน้า · [บทบาทของ Redis ในสองบริการ](redis-roles.md) · ถัดไป · [การอ่านข้อมูลแบบ Cache-Aside](cache-aside.md)
