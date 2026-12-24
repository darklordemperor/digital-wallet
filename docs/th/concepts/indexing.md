# ดัชนีหลายคอลัมน์สำหรับประวัติธุรกรรม

[English](../../en/concepts/indexing.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การค้นหาและการเชื่อมต่อ PostgreSQL

## ระบบค้นหาสิบรายการล่าสุดของกระเป๋าใบเดียวได้อย่างไร?

จินตนาการ ledger ที่ประกอบด้วยรายการหลายปีสำหรับลูกค้าหลายราย หน้าจอ History ถามเกี่ยวกับกระเป๋าเงินหนึ่งและบางครั้งประเภทธุรกรรมหนึ่ง ลำดับคอลัมน์ index ตามตัวกรองเหล่านี้และลำดับที่ใช้แสดงผลลัพธ์

```mermaid
flowchart TD
    N0["รหัสกระเป๋าเงิน"] --> N1["เลือกตัวกรองประวัติ"]
    N1 --> N2["ทุกประเภท"] --> N3["กระเป๋าเงินและเวลาตามลำดับจากมากไปน้อยพร้อมรหัส"]
    N1 --> N4["ประเภทเดียว"] --> N5["กระเป๋าเงินและประเภทและเวลาตามลำดับจากมากไปน้อยพร้อมรหัส"]
    N3 --> N6["หน้าแถว"]
    N5 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[V1__init.sql · L94–99](../../../backend/src/main/resources/db/migration/V1__init.sql#L94-L99)

```sql
CREATE INDEX idx_ledger_entries_wallet_created
    ON ledger_entries (wallet_id, created_at DESC, id DESC);
CREATE INDEX idx_ledger_entries_wallet_type_created
    ON ledger_entries (wallet_id, entry_type, created_at DESC, id DESC);
CREATE INDEX idx_ledger_entries_reference
    ON ledger_entries (reference_type, reference_id);
```

index แรกเริ่มด้วย wallet ID และเรียงรายการที่ตรงกันตามเวลาและ ID index ที่สองวางประเภท entry ก่อนคอลัมน์การเรียงลำดับ index ที่สามทำหน้าที่คำถามต่างกัน หา entry สำหรับ operation ที่อ้างอิง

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

การเปรียบเทียบ cursor ใช้คู่เวลาและ ID เดียวกับการเรียงลำดับ เมื่อ timestamp ตรงกัน ID ให้ลำดับที่เสถียร การจับคู่ index ให้แผนการวางแผนตัวเลือก แผนที่ถูกเลือกยังคงขึ้นอยู่กับ query ข้อมูลและสถิติ

## วิธีตรวจสอบ

เปรียบเทียบ [ตัวกรองประเภทแบบเลือกได้](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcLedgerEntryRepository.java#L198-L212) กับทั้ง index ทั้งคู่ ใช้ EXPLAIN บน query การพัฒนาตัวแทนก่อนอ้างว่ามีการปรับปรุงความเร็ว index เพิ่มเติมใช้พื้นที่และเพิ่มงานเมื่อเพิ่ม ledger entries

---

ก่อนหน้า · [คีย์หลัก คีย์นอก และข้อกำหนดของตาราง](relational-constraints.md) · ถัดไป · [ดัชนีเฉพาะส่วนสำหรับงานที่รอดำเนินการ](partial-indexes.md)
