# การทดสอบขอบเขตความเป็นเจ้าของตาราง

[English](../../en/concepts/table-ownership.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · สถาปัตยกรรมและสัญญาข้อมูล

## จะตรวจพบโมดูลที่เผลออ่านตารางของโมดูลอื่นได้อย่างไร?

สตริง SQL สามารถกล่าวถึงตารางของโมดูลอื่นโดยไม่นำเข้าคลาส Java จากโมดูลนั้น ชุดการทดสอบที่สองเปรียบเทียบการย้ายถิ่นความเป็นเจ้าของตารางและการอ้างอิง SQL ในไฟล์แหล่งที่มา

```mermaid
flowchart TD
    N0["นิยามตาราง Flyway"] --> N1["เปรียบเทียบกับการทำแผนที่เจ้าของ"]
    N2["แผนที่ความเป็นเจ้าของโมดูล"] --> N1
    N3["SQL โมดูล"] --> N4["ตรวจสอบการอ่านและการเขียน"]
    N2 --> N4
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TableOwnershipTest.java · L66–75](../../../backend/src/test/java/com/example/wallet/TableOwnershipTest.java#L66-L75)

```java
void everyTableShouldHaveExactlyOneOwner() {
    List<String> owned = OWNED_TABLES.values().stream().flatMap(Set::stream).toList();
    Set<String> created = files(MIGRATIONS, ".sql")
            .flatMap(file -> matches(CREATE_TABLE, read(file)))
            .filter(table -> !table.startsWith("batch_")) // Spring Batch's own tables
            .filter(table -> !HANDED_OVER.contains(table))
            .collect(Collectors.toSet());

    assertThat(owned).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(created);
}
```

การทดสอบจะรวบรวมตารางที่ประกาศและตรวจสอบว่ามีค่าซ้ำหรือเจ้าของที่ขาดหาย การเพิ่มตารางลงใน migration ยังต้องตัดสินใจว่าโมดูลใดเป็นเจ้าของตารางนั้น

[TableOwnershipTest.java · L108–116](../../../backend/src/test/java/com/example/wallet/TableOwnershipTest.java#L108-L116)

```java
@Test
void modulesShouldOnlyReadTheirOwnTables() {
    assertThat(foreignTables(READ, file -> file.endsWith(READ_MODEL))).isEmpty();
}

@Test
void everyQueryShouldNameTheSchemaOfItsTable() {
    Map<String, String> owners = new HashMap<>();
    OWNED_TABLES.forEach((module, tables) -> tables.forEach(table -> owners.put(table, module)));
```

การอ่านจะถูกตรวจสอบเทียบกับตารางของโมดูล โดยมีข้อยกเว้นชัดเจนสำหรับโมเดลการอ่านทางบริหาร กฎอีกข้อหนึ่งตรวจสอบการระบุ schema การเขียนมี [การตรวจสอบของตนเอง](../../../backend/src/test/java/com/example/wallet/TableOwnershipTest.java#L78-L80) โดยไม่มีข้อยกเว้นการอ่านนั้น

## วิธีตรวจสอบ

เปรียบเทียบการตรวจสอบแหล่งที่มานี้กับ [การตรวจสอบกฎสถาปัตยกรรมด้วย ArchUnit](archunit.md) การทดสอบจะจับเส้นทางความแตกต่างของ dependencies พวกมันไม่ได้ทำหน้าที่เป็นสิทธิ์การเข้าถึงฐานข้อมูลหรือพิสูจน์ว่าทุกคำสั่งที่ประกอบแบบไดนามิกถูกต้อง

---

ก่อนหน้า · [การตรวจสอบกฎสถาปัตยกรรมด้วย ArchUnit](archunit.md) · ถัดไป · [กฎ ESLint สำหรับสถาปัตยกรรม Angular](eslint-boundaries.md)
