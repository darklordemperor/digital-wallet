# JdbcClient และการผูกพารามิเตอร์ SQL

[English](../../en/concepts/jdbc.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การค้นหาและการเชื่อมต่อ PostgreSQL

## ระบบขอยอดรวมจาก PostgreSQL เพื่อตรวจวงเงินรายวันอย่างไร?

Repository แปลคำถามทางธุรกิจเป็น SQL Wallet ใช้ Spring JdbcClient พร้อมพารามิเตอร์ที่มีชื่อ Sender ID และจุดเริ่มต้นของวันธุรกิจถูกส่งแยกจากข้อความ SQL

```mermaid
flowchart TD
    N0["นโยบายขีดจำกัดรายวัน"] --> N1["วิธีการเก็บข้อมูล"] --> N2["Bind wallet ID and timestamp"] --> N3["ผลรวม PostgreSQL"] --> N4["ผลลัพธ์ BigDecimal"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcTransferRepository.java · L127–139](../../../backend/src/main/java/com/example/wallet/transfer/adapter/out/persistence/JdbcTransferRepository.java#L127-L139)

```java
public BigDecimal sumOutgoingSince(UUID fromWalletId, Instant since) {
    // Reversed transfers gave the money back, so they no longer use up the sender's daily limit.
    return jdbcClient
            .sql("""
                    SELECT COALESCE(SUM(amount), 0)
                    FROM transfer.transfers
                    WHERE from_wallet_id = :fromWalletId AND created_at >= :since AND status = 'COMPLETED'
                    """)
            .param("fromWalletId", fromWalletId)
            .param("since", OffsetDateTime.ofInstant(since, ZoneOffset.UTC))
            .query(BigDecimal.class)
            .single();
}
```

คำสั่งกรองตามผู้ส่ง เวลา และสถานะที่เสร็จสิ้น COALESCE ให้ผลรวมเริ่มต้นเป็นศูนย์สำหรับการโอนเงินแรกของวัน ผลลัพธ์เป็นจำนวนเงินแบบทศนิยมที่นโยบายสามารถเปรียบเทียบกับการอนุญาตที่เหลือได้

[V6__daily_transfer_limit.sql · L4–10](../../../backend/src/main/resources/db/migration/V6__daily_transfer_limit.sql#L4-L10)

```sql
ALTER TABLE wallets
    ADD COLUMN daily_transfer_limit NUMERIC(19, 2) NULL,
    ADD CONSTRAINT wallets_daily_transfer_limit_positive_check
        CHECK (daily_transfer_limit IS NULL OR daily_transfer_limit > 0);

-- Sum of today's outgoing transfers per sender, evaluated on every transfer.
CREATE INDEX idx_transfers_from_wallet_created ON transfers (from_wallet_id, created_at);
```

การย้ายข้อมูลจะบันทึกขีดจำกัดเฉพาะกระเป๋าเงินแบบเลือกได้และเพิ่มดัชนีประกอบสำหรับผู้ส่งและเวลาสร้าง ดัชนีนี้ช่วยจำกัดแถวสำหรับกระเป๋าเงินและช่วงเวลา การรวมยังคงต้องการจำนวนที่ตรงกัน

## วิธีตรวจสอบ

เปรียบเทียบ [การคำนวณวันธุรกิจ](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicy.java#L52-L63) กับขอบเขตเวลา (timestamp) การเปลี่ยนขอบเขตวันที่กำหนดสามารถเปลี่ยนผลรวมได้แม้ว่า SQL จะเหมือนกัน

---

ก่อนหน้า · [ดัชนีเฉพาะส่วนสำหรับงานที่รอดำเนินการ](partial-indexes.md) · ถัดไป · [JSONB และข้อมูลกำกับเหตุการณ์](jsonb.md)
