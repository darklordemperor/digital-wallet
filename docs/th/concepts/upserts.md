# การใช้ UPSERT กับยอดสรุปรายวัน

[English](../../en/concepts/upserts.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การค้นหาและการเชื่อมต่อ PostgreSQL

## ถ้าสองรายการโอนอัปเดตรายงานรายวันเดียวกันพร้อมกันจะเกิดอะไรขึ้น?

ลูกค้าสามารถมีรายการโอนเงินได้หลายรายการแต่มีสรุปผลเพียงรายการเดียวต่อวัน คำสั่ง upsert ช่วยให้ PostgreSQL สร้างสรุปผลจากชำระเงินรายการแรกและเพิ่มค่าในแถวเดิมสำหรับชำระเงินทีหลัง สรุปผลเป็นมุมมองการรายงานของกิจกรรมและอาจล้าหลังจากบัญชีแยกประเภท

```mermaid
flowchart TD
    N0["เหตุการณ์การชำระเงิน"] --> N1["คีย์กระเป๋าเงินและวันที่"]
    N1 --> N2["ไม่มีแถว"] --> N3["เพิ่มยอดรวมแรก"]
    N1 --> N4["แถวที่มีอยู่แล้ว"] --> N5["เพิ่มจำนวนลงในยอดรวมที่บันทึกไว้"]
    N3 --> N6["สรุปประจำวัน"]
    N5 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[V2__phase2_kafka.sql · L10–21](../../../backend/src/main/resources/db/migration/V2__phase2_kafka.sql#L10-L21)

```sql
CREATE TABLE daily_wallet_summaries (
    wallet_id      UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    summary_date   DATE           NOT NULL,
    total_in       NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    total_out      NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    transfer_count INTEGER        NOT NULL DEFAULT 0,
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    PRIMARY KEY (wallet_id, summary_date),
    CONSTRAINT daily_wallet_summaries_total_in_non_negative CHECK (total_in >= 0),
    CONSTRAINT daily_wallet_summaries_total_out_non_negative CHECK (total_out >= 0),
    CONSTRAINT daily_wallet_summaries_count_non_negative CHECK (transfer_count >= 0)
);
```

กุญแจหลักจับคู่กระเป๋ากับวันที่ ตารางเก็บยอดรวมขาเข้าและขาออกและจำนวนธุรกรรม การย้ายฐานข้อมูลเดิมแสดงตารางก่อนย้ายไปยังสคีมาการรายงาน

[JdbcDailySummaryRepository.java · L24–40](../../../backend/src/main/java/com/example/wallet/reporting/adapter/out/persistence/JdbcDailySummaryRepository.java#L24-L40)

```java
public void recordTransferOut(UUID walletId, LocalDate date, BigDecimal amount) {
    jdbcClient
            .sql("""
                    INSERT INTO reporting.daily_wallet_summaries
                        (wallet_id, summary_date, total_out, transfer_count)
                    VALUES (:walletId, :summaryDate, :amount, 1)
                    ON CONFLICT (wallet_id, summary_date)
                    DO UPDATE SET
                        total_out = daily_wallet_summaries.total_out + EXCLUDED.total_out,
                        transfer_count = daily_wallet_summaries.transfer_count + 1,
                        updated_at = NOW()
                    """)
            .param("walletId", walletId)
            .param("summaryDate", date)
            .param("amount", amount)
            .update();
}
```

เมื่อเกิดข้อขัดแย้งคำสั่งจะเพิ่มค่าขาเข้าจาก EXCLUDED เข้ากับยอดรวมที่เก็บไว้แล้ว ดังนั้นการชำระเงินขาออกจริงสองรายการมูลค่า 70 และ 30 บาทจึงสามารถสร้างยอดรวม 100 บาทได้โดยไม่ต้องอ่านจากแอปพลิเคชันแล้วตามด้วยเขียน

## วิธีตรวจสอบ

การเพิ่มเหตุการณ์เดียวกันสองครั้งจะยังคงทำให้ยอดรวมสูงเกินจริง [การป้องกัน Consumer ประมวลผลซ้ำ](deduplication.md) ป้องกันขอบเขตที่แตกต่างกัน เปรียบเทียบ [การทดสอบการรวมสรุป](../../../backend/src/test/java/com/example/wallet/KafkaOutboxAndConsumersIntegrationTest.java#L70) ในส่วนหลังบ้าน

---

ก่อนหน้า · [JSONB และข้อมูลกำกับเหตุการณ์](jsonb.md) · ถัดไป · [การใช้ Connection Pool ของ HikariCP](connection-pooling.md)
