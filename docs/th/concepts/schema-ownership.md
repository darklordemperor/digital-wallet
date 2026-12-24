# การแยก PostgreSQL Schema ตามโมดูล

[English](../../en/concepts/schema-ownership.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · โครงสร้างฐานข้อมูลและการย้ายข้อมูล

## ทำไมคำสั่งอ่านยอดเงินจึงระบุตารางว่า ledger.wallets?

โครงสร้างเป็นชื่อพื้นที่ภายในฐานข้อมูล แบ็กเอนด์กระเป๋าดูแลหลายโมดูลในฐานข้อมูล PostgreSQL เดียวและใช้ชื่อโครงสร้างเพื่อแสดงว่าใครเป็นเจ้าของตารางแต่ละตาราง การโอนยังสามารถอัปเดตบัญชีแยกประเภทและเขียนเหตุการณ์ outbox ในธุรกรรมเดียวได้

```mermaid
flowchart TD
    N0["ฐานข้อมูลฝั่งหลังบ้าน"] --> N1["โครงสร้างข้อมูลบัญชีแยกประเภท"] --> N2["กระเป๋าเงินและรายการ"]
    N0 --> N3["โครงสร้างข้อมูลตัวตน"] --> N4["ผู้ใช้และโทเค็นรีเฟรช"]
    N0 --> N5["โครงสร้างข้อมูลส่วนแบ่ง"] --> N6["กล่องขาออกและเหตุการณ์ที่ประมวลผลแล้ว"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[V20__schema_per_module.sql · L7–21](../../../backend/src/main/resources/db/migration/V20__schema_per_module.sql#L7-L21)

```sql
CREATE SCHEMA shared;
ALTER TABLE public.outbox_events SET SCHEMA shared;
ALTER TABLE public.processed_events SET SCHEMA shared;

CREATE SCHEMA audit;
ALTER TABLE public.audit_logs SET SCHEMA audit;
ALTER FUNCTION public.audit_logs_guard() SET SCHEMA audit;

CREATE SCHEMA ledger;
ALTER TABLE public.wallets SET SCHEMA ledger;
ALTER TABLE public.ledger_entries SET SCHEMA ledger;

CREATE SCHEMA identity;
ALTER TABLE public.users SET SCHEMA identity;
ALTER TABLE public.refresh_tokens SET SCHEMA identity;
```

V20 ย้ายตารางที่มีอยู่จาก public ข้อมูลและข้อจำกัดย้ายไปกับพวกมัน ประวัติ Flyway และข้อมูลเมตา Spring Batch ยังคงอยู่ใน public ดังนั้น SQL ที่ระบุโครงสร้างในปัจจุบันจึงดูแตกต่างจากคำจำกัดความตาราง V1 เดิม

[FlywaySchemaMigrationTest.java · L24–41](../../../backend/src/test/java/com/example/wallet/FlywaySchemaMigrationTest.java#L24-L41)

```java
void everyModuleShouldHaveItsTablesInItsOwnSchema() {
    Map<String, Set<String>> tables = new HashMap<>();
    jdbcClient
            // Without the monthly partitions: they belong to their parent table.
            .sql("SELECT n.nspname, c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace"
                    + " WHERE c.relkind IN ('r', 'p') AND NOT c.relispartition"
                    + " AND n.nspname NOT IN ('pg_catalog', 'information_schema', 'public')"
                    + " AND n.nspname NOT LIKE 'pg_toast%' AND n.nspname NOT LIKE 'pg_temp%'")
            .query((rs, rowNum) -> tables.computeIfAbsent(rs.getString(1), key -> new HashSet<>())
                    .add(rs.getString(2)))
            .list();

    // Still here for the notification service, which adopts them with their rows.
    assertThat(tables)
            .as("V23 drops the empty tables of the notification service")
            .doesNotContainKey("notification");
    assertThat(tables).isEqualTo(TableOwnershipTest.OWNED_TABLES);
}
```

การทดสอบการผสานรวมนี้อ่านแคตาล็อก PostgreSQL จริงหลังจากการย้ายและเปรียบเทียบผลลัพธ์กับแผนที่ความเป็นเจ้าของที่ประกาศ การติดตั้งที่สะอาดคาดว่าจะไม่มีโครงสร้าง notification ในฐานข้อมูลแบ็กเอนด์

## วิธีตรวจสอบ

เปรียบเทียบการตรวจสอบแคตาล็อกนี้กับ [การทดสอบขอบเขตความเป็นเจ้าของตาราง](table-ownership.md) โครงสร้างบอกเราว่าตารางอาศัยอยู่ที่ไหน กฎความเป็นเจ้าของตรวจสอบว่าโมดูล Java ไหนอ้างอิงมัน

---

ก่อนหน้า · [การย้ายข้อมูลด้วย Java](java-migrations.md) · ถัดไป · [ฐานข้อมูลแยกสำหรับบริการแจ้งเตือน](database-per-service.md)
