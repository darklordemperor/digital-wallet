# การแบ่งหน้าด้วย Cursor

[English](../../en/concepts/cursor-pagination.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## เมื่อมีรายการใหม่เข้ามา ปุ่มโหลดเพิ่มหลีกเลี่ยงการแสดงรายการซ้ำได้อย่างไร?

Offset หมายถึงข้ามจำนวนแถว การชำระเงินใหม่ด้านบนเลื่อนตำแหน่งทุกตำแหน่ง ส่วนฟีดจำธุรกรรมสุดท้ายที่แสดงไว้โดยใช้ timestamp และ ID เป็นบุ๊กมาร์ก

```mermaid
flowchart TD
    N0["ขอ 10"] --> N1["อ่านสูงสุด 11"]
    N1 --> N2["สูงสุด 10"] --> N3["คืนโดยไม่ใช้เคอร์เซอร์"]
    N1 --> N4["11 found"] --> N5["แสดงผล 10 บรรทัดแรก"] --> N6["ทำเครื่องหมายแถวที่ 10"] --> N7["หน้าถัดไปเริ่มต้นที่ 11"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[GetTransactionHistoryUseCase.java · L63–71](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/GetTransactionHistoryUseCase.java#L63-L71)

```java
Wallet wallet = findWallet(userId);
List<HistoryEntry> rows =
        ledgerEntryRepository.findTransactionsBefore(wallet.id(), from, to, normalizedType, after, limit + 1);
if (rows.size() <= limit) {
    return new CursorPage<>(describer.describe(rows), null);
}
List<HistoryEntry> page = rows.subList(0, limit);
LedgerEntry last = page.get(limit - 1).entry();
return new CursorPage<>(describer.describe(page), new HistoryCursor(last.createdAt(), last.id()).encode());
```

แถวเพิ่มเติมตอบว่ายังมีหน้าอื่นหรือไม่ เคอร์เซอร์ใช้แถวที่แสดงล่าสุด การใช้แถวเพิ่มเติมเป็นบุ๊กมาร์กจะข้ามมันในคำขอถัดไป

[JdbcLedgerEntryRepository.java · L142–148](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcLedgerEntryRepository.java#L142-L148)

```java
    // Row comparison matches the index order, so Postgres seeks instead of skipping OFFSET rows.
    where.append(" AND (le.created_at, le.id) < (:afterTs, :afterId)");
    params.put("afterTs", OffsetDateTime.ofInstant(after.createdAt(), ZoneOffset.UTC));
    params.put("afterId", after.id());
}
JdbcClient.StatementSpec spec =
        jdbcClient.sql(HISTORY_SELECT + where + " ORDER BY le.created_at DESC, le.id DESC LIMIT :limit");
```

SQL เปรียบเทียบคู่ค่าในลำดับเดียวกับ sort แบบ descending เมื่อ timestamp ตรงกัน ID ที่ไม่ซ้ำกันตัดตาข่ายใหม่กว่าอยู่เหนือบุ๊กมาร์กและปรากฏเมื่อรีเฟรช

## วิธีตรวจสอบ

ดู [การทดสอบการผสานรวม feed](../../../backend/src/test/java/com/example/wallet/TransactionHistoryIntegrationTest.java#L96) ซึ่งทดสอบการเลื่อนอ่านทีละหน้าระหว่างที่มีแถวใหม่เข้ามา ข้อมูลเปลี่ยนได้ตลอดเวลา cursor จึงไม่ได้ตรึงข้อมูลทุกแถวไว้ ณ เวลาเริ่มอ่าน

---

ก่อนหน้า · [ปัญหา N+1 และการโหลดข้อมูลเป็นชุด](n-plus-one.md) · ถัดไป · [เครือข่ายของ Docker Compose](docker-compose.md)
