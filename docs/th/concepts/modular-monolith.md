# การแบ่งโมดูลใน Modular Monolith

[English](../../en/concepts/modular-monolith.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · สถาปัตยกรรม

## หลายทีมดูแลการโอนรายการเดียวกันได้อย่างไรโดยไม่ต้องแยกเซิร์ฟเวอร์?

โมดูลการโอนประสานคำขอ บัญชีแยกประเภทเป็นเจ้าของยอดคงเหลือ ทั้งคู่ทำงานภายในส่วนหลังและสามารถเข้าร่วมในธุรกรรม PostgreSQL เดียวได้ บริการการแจ้งเตือนมีกระบวนการและฐานข้อมูลของตัวเอง

```mermaid
flowchart TD
    N0["Transfer use case"] --> N1["API บัญชีแยกประเภท"] --> N2["การนำไปใช้ของบัญชีแยกประเภท"] --> N3["ตารางบัญชีแยกประเภท"]
    N0 --> N4["คลังข้อมูลการโอน"] --> N5["ตารางการโอน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[ModuleArchitectureTest.java · L37](../../../backend/src/test/java/com/example/wallet/ModuleArchitectureTest.java#L37)

```java
entry("transfer", List.of("shared", "audit", "ledger", "identity", "notification", "recipient")),
```

นี่คือรายการโอนในรายการอนุญาตการพึ่งพา โมดูลที่อนุญาตรวมถึง identity สำหรับข้อมูลผู้ใช้และ ledger สำหรับการเคลื่อนย้ายเงิน การอยู่ในรายการนี้ไม่ได้ให้สิทธิ์เข้าถึงตารางของโมดูลอื่นโดยตรง

[ModuleArchitectureTest.java · L97–105](../../../backend/src/test/java/com/example/wallet/ModuleArchitectureTest.java#L97-L105)

```java
void moduleShouldOnlyBeUsedThroughItsApi(String module) {
    noClasses()
            .that()
            .resideOutsideOfPackages(ROOT + module + "..", CONFIG)
            .should()
            .dependOnClassesThat(
                    resideInAPackage(ROOT + module + "..").and(not(resideInAPackage(ROOT + module + ".api.."))))
            .check(importedClasses);
}
```

การทดสอบสถาปัตยกรรมจำกัดการอ้างอิงที่เข้ามาไปยัง API สาธารณะของโมดูล ผู้เรียกสามารถใช้ LedgerPosting ในขณะที่ทีมบัญชีแยกประเภทเปลี่ยนคลาสการคงอยู่ โครงสร้างพื้นฐานร่วมกันและการต่อสายประกอบมีกฎของตัวเอง

## วิธีตรวจสอบ

ดูที่ [แผนที่โมดูล](../../architecture/spring-boot.svg) แล้วเปรียบเทียบการพึ่งพาการโอนกับ allowlist การนำเข้า ledger JDBC adapter โดยตรงจาก transfer จะข้ามขอบเขตนั้น

---

ก่อนหน้า · [Dependency Injection ใน Angular](dependency-injection.md) · ถัดไป · [การจัดการสถานะด้วย Angular Signals](signals.md)
