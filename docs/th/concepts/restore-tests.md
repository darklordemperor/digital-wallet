# การซ้อมสำรองและกู้คืนข้อมูล

[English](../../en/concepts/restore-tests.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบ Java

## จะรู้ได้อย่างไรว่าไฟล์สำรองฐานข้อมูลนำกลับมาใช้ได้จริง?

การสำรองข้อมูลเสร็จสิ้นเพียงยืนยันว่าไฟล์ถูกสร้าง การทดสอบนี้กู้คืนการสำรองข้อมูล PostgreSQL เข้าฐานข้อมูลทดสอบแยก เปรียบเทียบเนื้อหา และตรวจสอบกฎการเงินบนแถวที่กู้คืน

```mermaid
flowchart TD
    N0["ข้อมูลทดสอบ"] --> N1["ภาพนิ่งที่สอดคล้องกัน"] --> N2["การเทข้อมูลฐานข้อมูล"] --> N3["นำกลับมาใช้ใหม่ในฐานข้อมูลทดสอบ"]
    N1 --> N4["ลายนิ้วมือของแหล่งที่มา"]
    N3 --> N5["เปรียบเทียบลายนิ้วมือ"]
    N4 --> N5
    N3 --> N6["ตรวจสอบยอดรวมในบัญชีแยกประเภท"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[BackupRestoreDrillIntegrationTest.java · L62–68](../../../backend/src/test/java/com/example/wallet/BackupRestoreDrillIntegrationTest.java#L62-L68)

```java
Map<String, String> source;
try (Connection connection = connect(postgres.getDatabaseName())) {
    connection.setAutoCommit(false);
    try (Statement statement = connection.createStatement()) {
        statement.execute("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ");
        String snapshot = singleString(statement, "SELECT pg_export_snapshot()");
        source = fingerprint(connection);
```

การทดสอบใช้ธุรกรรมแบบอ่านซ้ำได้และส่งออกภาพนิ่งของมัน ดังนั้นลายนิ้วมือของแหล่งข้อมูลและข้อมูลสำรองจึงอธิบายช่วงเวลาเดียวกันได้ แม้ฐานข้อมูลเดิมจะเปลี่ยนแปลงในภายหลัง

[BackupRestoreDrillIntegrationTest.java · L88–103](../../../backend/src/test/java/com/example/wallet/BackupRestoreDrillIntegrationTest.java#L88-L103)

```java
try (Connection restored = connect(RESTORE_DB)) {
    assertThat(fingerprint(restored)).isEqualTo(source);
    assertThat(source)
            .containsKeys(
                    "ledger.wallets",
                    "ledger.ledger_entries",
                    "payment.topups",
                    "public.flyway_schema_history");
    try (Statement statement = restored.createStatement()) {
        // Every wallet balance must still equal the sum of its ledger entries.
        assertThat(singleLong(statement, """
                SELECT count(*) FROM ledger.wallets w
                WHERE w.balance <> COALESCE((SELECT SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amount
                                                            ELSE -l.amount END)
                                             FROM ledger.ledger_entries l WHERE l.wallet_id = w.id), 0)
                """)).isZero();
```

ข้อมูลที่กู้คืนถูกเปรียบเทียบกับแหล่งข้อมูล การตรวจสอบครั้งที่สองนับกระเป๋าเงินที่บันทึกยอดคงเหลือไม่ตรงกับผลรวมของเครดิตและเดบิตในบัญชีแยกประเภท จำนวนที่คาดหวังคือศูนย์

## วิธีตรวจสอบ

ดูที่ [อุปกรณ์ทดสอบ](../../../backend/src/test/java/com/example/wallet/BackupRestoreDrillIntegrationTest.java#L55-L61) การฝึกซ้อมครอบคลุมการสำรองข้อมูลและการกู้คืนข้อมูลแบบตรรกะในสภาพแวดล้อมทดสอบ เวลาการกู้คืน การเก็บรักษา และการกู้คืนตามจุดเวลาต้องการหลักฐานแยกต่างหาก

---

ก่อนหน้า · [การจำลองความขัดข้องและทดสอบการฟื้นตัว](chaos-testing.md) · ถัดไป · [การตรวจสอบกฎสถาปัตยกรรมด้วย ArchUnit](archunit.md)
