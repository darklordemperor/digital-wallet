# การแคชรายงานของเดือนที่สิ้นสุดแล้ว

[English](../../en/concepts/caching.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การแคชข้อมูล

## ทำไมการเปิดรายงานเดือนเดิมครั้งที่สองจึงใช้ทรัพยากรน้อยลง?

รายงานรายเดือนสรุปหลายรายการ กระเป๋าเงินสามารถนำยอดรวมของเดือนที่เสร็จสิ้นกลับมาใช้ใหม่ ยังคงแก้ไขกระเป๋าเงินของผู้เรียกและตรวจสอบเดือนที่ร้องขอก่อนมองในแคช การชำระเงินยังคงใช้ยอดคงเหลือของกระเป๋าเงินที่ถูกล็อก

```mermaid
flowchart TD
    N0["ผู้ใช้ที่ผ่านการยืนยันตัวตน"] --> N1["แก้ไขกระเป๋าเงินของตัวเอง"] --> N2["ตรวจสอบเดือนกรุงเทพฯ ที่ปิดแล้ว"] --> N3["คีย์กระเป๋าเงินและเดือน"]
    N3 --> N4["Hit"] --> N5["ส่งสรุปข้อมูล"]
    N3 --> N6["Miss"] --> N7["คำนวณจากบัญชีแยกประเภท"] --> N8["เก็บสรุปข้อมูล"] --> N5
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

ผู้ใช้ที่ผ่านการยืนยันกำหนด ID ของกระเป๋าเงิน [การตรวจสอบปิดเดือน](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryUseCase.java#L42-L48) ปฏิเสธเดือนปัจจุบันหรืออนาคตของกรุงเทพฯ ลูกค้าสองคนที่ยังต้องการเดือนปฏิทินเดียวกันจึงใช้คีย์แยกกัน

[MonthlySummaryCache.java · L31–35](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryCache.java#L31-L35)

```java
@Cacheable(cacheNames = CACHE, key = "#walletId + ':' + #month.month()")
@Transactional(readOnly = true)
public MonthlySummary get(UUID walletId, BangkokMonth month) {
    return MonthlySummary.of(walletId, month, ledgerTotals, clock.instant());
}
```

Spring ตัดสินใจเรียก bean ของแคช ในการเข้าถึงมันจะคืนสรุปที่บันทึกไว้ ในการพลาดวิธีการคำนวณจากยอดรวมของ ledger แยก bean ออกจากกรณีการใช้งานที่เรียกเพื่อให้แน่ใจว่าเรียกผ่าน Spring proxy

## วิธีตรวจสอบ

อ่าน [การทดสอบ wallet isolation](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L90) เมื่อพบข้อมูลด้วยวิธี [การอ่านข้อมูลแบบ Cache-Aside](cache-aside.md) ระบบไม่ต้องคำนวณยอดรวมใหม่แต่ยังตรวจเจ้าของกระเป๋าอยู่ ดู [อายุของข้อมูลในแคชและ TTL](cache-ttl.md) เพื่อเทียบการกำหนดอายุข้อมูลในหน่วยความจำกับ Redis ระบบไม่ใช้ยอดจากรายงานใน cache เป็นยอดเงินที่ใช้ได้ตอนตรวจ [คำขอพร้อมกันและ Race Condition](concurrency.md)

---

ก่อนหน้า · [การลองใหม่และ Dead Letter Topic ใน Kafka](dead-letter.md) · ถัดไป · [การคำนวณใหม่ การล้างแคช และการหมดอายุ](cache-invalidation.md)
