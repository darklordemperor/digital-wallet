# ปัญหา N+1 และการโหลดข้อมูลเป็นชุด

[English](../../en/concepts/n-plus-one.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## ทำไมการอ่านธุรกรรม 10 รายการอาจต้องส่งคำสั่ง SQL ถึง 21 ครั้ง?

คำสั่งสอบถามหน้าเดียวตามด้วยชื่อการค้นหาต่อแถวมีค่าใช้จ่าย 1 + N คำสั่งสอบถาม การดึงโน้ตแยกกันสำหรับแต่ละแถวเพิ่มอีก N ด้วยสิบการโอนรวมตัวอย่างกลายเป็น 21 การเดินทางรอบเครือข่ายสามารถโดดเด่นแม้ว่าการค้นหาแต่ละครั้งจะรวดเร็ว

```mermaid
flowchart TD
    N0["อ่านหน้าหนึ่ง"] --> N1["รวบรวม ID ที่ไม่ซ้ำกัน"]
    N1 --> N2["การค้นหาเจ้าของหนึ่งครั้ง"] --> N3["แผนที่ตาม ID"]
    N1 --> N4["การค้นหาโน้ตหนึ่งครั้ง"] --> N3
    N3 --> N5["จัดรูปแบบตามลำดับเดิม"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransactionDescriber.java · L33–52](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/TransactionDescriber.java#L33-L52)

```java
public List<TransactionItem> describe(List<HistoryEntry> entries) {
    Set<UUID> userIds = entries.stream()
            .map(HistoryEntry::counterpartyUserId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    Map<UUID, WalletOwner> owners = userIds.isEmpty() ? Map.of() : walletOwners.findOwners(userIds);
    // Ids are unique across all kinds of transfers (UUIDs), so one map is enough.
    Map<UUID, TransferNote> notes = new HashMap<>();
    for (TransferNotes source : transferNotes) {
        Set<UUID> ids = entries.stream()
                .map(HistoryEntry::entry)
                .filter(entry -> source.referenceTypes().contains(entry.referenceType()))
                .map(LedgerEntry::referenceId)
                .collect(Collectors.toSet());
        if (!ids.isEmpty()) {
            notes.putAll(source.findNotes(ids));
        }
    }
    return entries.stream().map(row -> describe(row, owners, notes)).toList();
}
```

ผู้บรรยายรวบรวม ID ผู้ใช้ที่ไม่ซ้ำกัน และ ID การโอนแยกตามชนิดของการโอนก่อน ชุดที่ไม่ใช่ค่าว่างแต่ละชุดได้รับหนึ่งการค้นหา การอ่านสุดท้ายของสตรีมอ่านแผนที่ในหน่วยความจำโดยรักษาลำดับเดิมแม้ว่าฐานข้อมูลจะส่งรายละเอียดในลำดับที่ต่างกัน

[JdbcTransferRepository.java · L174–178](../../../backend/src/main/java/com/example/wallet/transfer/adapter/out/persistence/JdbcTransferRepository.java#L174-L178)

```java
public Map<UUID, TransferNote> findNotes(Collection<UUID> transferIds) {
    Map<UUID, TransferNote> notes = new HashMap<>();
    jdbcClient
            .sql("SELECT id, note, recipient_display FROM transfer.transfers WHERE id IN (:ids)")
            .param("ids", transferIds)
```

ฐานข้อมูลโน้ตผูกคอลเลกชันกับ IN clause หน้าที่มีรายละเอียดทั้งสองประเภทต้องการสามการอ่านสำหรับหน้าและการเสริมนี้ไม่รวมการแก้ไขกระเป๋าเงินและการตรวจสอบความถูกต้อง ชุดว่างข้ามการค้นหาของพวกมัน

## วิธีตรวจสอบ

เปรียบเทียบจำนวน SQL สำหรับหนึ่งและสิบการโอนพร้อมคู่สัญญาและโน้ต คำกล่าวซ้ำสำหรับแต่ละแถวบ่งชี้การถดถอย การแบทช์ยังคงโอนข้อมูลมากขึ้นเมื่อหน้าขยายขนาดดังนั้นขนาดหน้าจึงสำคัญ

---

ก่อนหน้า · [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](idempotency.md) · ถัดไป · [การแบ่งหน้าด้วย Cursor](cursor-pagination.md)
