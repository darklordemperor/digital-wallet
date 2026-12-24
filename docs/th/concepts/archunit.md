# การตรวจสอบกฎสถาปัตยกรรมด้วย ArchUnit

[English](../../en/concepts/archunit.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · สถาปัตยกรรมและสัญญาข้อมูล

## โค้ดที่ผ่านการทดสอบการทำงานแล้วยังละเมิดกฎสถาปัตยกรรมได้ไหม?

การคำนวณอาจยังคงตอบคำตอบที่ถูกต้องหลังจากนำเข้าเว็บเฟรมเวิร์กเข้าไปในคลาสโดเมน ArchUnit ตรวจสอบความสัมพันธ์ระหว่างคลาสที่คอมไพล์แล้วเพื่อให้ทีมบังคับใช้กฎการพึ่งพาระหว่างการรันการทดสอบ

```mermaid
flowchart TD
    N0["แปลงภาษา Java"] --> N1["นำเข้าคลาสแอปพลิเคชัน"] --> N2["ประเมินกฎของเลเยอร์"]
    N2 --> N3["อนุญาตการพึ่งพา"] --> N4["Pass"]
    N2 --> N5["การพึ่งพาที่ห้าม"] --> N6["รายงานคลาสที่ผิด"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[ArchitectureTest.java · L16–21](../../../backend/src/test/java/com/example/wallet/ArchitectureTest.java#L16-L21)

```java
@BeforeAll
static void setUp() {
    importedClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.example.wallet");
}
```

ตัวนำเข้าอ่านแพ็กเกจกระเป๋าเงินเพียงครั้งเดียวสำหรับคลาสทดสอบนี้และยกเว้นการทดสอบ สิ่งนี้ให้มุมมองของ dependencies ในสภาพแวดล้อมการผลิตโดยไม่ถือว่า fixtures การทดสอบเป็นโค้ดแอปพลิเคชัน

[ArchitectureTest.java · L23–33](../../../backend/src/test/java/com/example/wallet/ArchitectureTest.java#L23-L33)

```java
@Test
void domainShouldNotDependOnSpringApplicationOrAdapter() {
    noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "..application..", "..adapter..", "..config..")
            .allowEmptyShould(true)
            .check(importedClasses);
}
```

คลาสโดเมนต้องไม่พึ่งพา Spring บริการแอปพลิเคชัน adapters หรือการตั้งค่า การละเมิดจะเปิดเผยความสัมพันธ์ที่ผิด [ModuleArchitectureTest](../../../backend/src/test/java/com/example/wallet/ModuleArchitectureTest.java#L94-L102) เพิ่มข้อจำกัดแยกต่างหากเกี่ยวกับแพ็กเกจที่โมดูลอื่นอาจใช้

## วิธีตรวจสอบ

จาก `backend/` รัน `.\mvnw.cmd "-Dtest=ArchitectureTest,ModuleArchitectureTest" test` เมื่อความล้มเหลวระบุคลาสสองคลาส ให้หาตัวเรียกใช้ก่อนและตรวจสอบว่าควรพึ่งพา API โมดูลสาธารณะหรือไม่

---

ก่อนหน้า · [การซ้อมสำรองและกู้คืนข้อมูล](restore-tests.md) · ถัดไป · [การทดสอบขอบเขตความเป็นเจ้าของตาราง](table-ownership.md)
