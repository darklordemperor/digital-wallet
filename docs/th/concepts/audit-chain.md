# การตรวจสอบความถูกต้องของบันทึก Audit

[English](../../en/concepts/audit-chain.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การปกป้องและตรวจสอบความถูกต้องของข้อมูล

## เจ้าหน้าที่จะตรวจพบการแก้ไขบันทึกย้อนหลังได้อย่างไร?

บันทึกปกติบันทึกการกระทำแต่ละครั้ง กระเป๋าเงินนี้ยังผนึกแถวการตรวจสอบตามลำดับ แต่ละแถวที่ผนึกประกอบด้วยหมายเลขลำดับและลิงก์ไปยังแถวก่อนหน้าเพื่อให้การตรวจสอบในภายหลังสามารถตรวจจับความไม่สอดคล้องกันได้

```mermaid
flowchart TD
    N0["แถวตรวจสอบที่ไม่ได้ปิดผนึก"] --> N1["มอบหมายลำดับ"] --> N2["รวมแถวกับแฮชก่อนหน้า"] --> N3["เก็บผนึก"] --> N4["แถวถัดไป"]
    N5["Verification"] --> N6["ตรวจสอบลิงก์และแฮชแถว"] --> N7["รายงานความไม่ตรงกันครั้งแรก"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[AuditChainUseCase.java · L73–83](../../../backend/src/main/java/com/example/wallet/audit/application/usecase/AuditChainUseCase.java#L73-L83)

```java
List<AuditChainRow> batch = repository.findUnsealed(Math.min(BATCH_SIZE, maxRows - sealed));
if (batch.isEmpty()) {
    break;
}
for (AuditChainRow row : batch) {
    seq++;
    byte[] hash = hasher.hash(prev, row.canonical(seq));
    repository.seal(row, seq, prev, hash);
    prev = hash;
    sealed++;
}
```

กระบวนการผนึกอ่านชุดที่มีขอบเขต สำหรับแต่ละแถวมันเพิ่มหมายเลขลำดับ คำนวณแฮชที่มีคีย์จากค่าก่อนหน้าและการแสดงออกที่สอดคล้องกันของแถวปัจจุบัน และบันทึกลิงก์ที่เกิดขึ้น แถวที่เขียนใหม่สามารถรอการผนึกได้

[AuditChainUseCase.java · L124–135](../../../backend/src/main/java/com/example/wallet/audit/application/usecase/AuditChainUseCase.java#L124-L135)

```java
if (!MessageDigest.isEqual(prev, row.prevHash())) {
    brokenAt = expectedSeq;
    reason = "PREV_HASH_MISMATCH";
    break outer;
}
byte[] expected = hasher.hash(prev, row.canonical(expectedSeq));
if (!MessageDigest.isEqual(expected, row.rowHash())) {
    brokenAt = expectedSeq;
    reason = "HASH_MISMATCH";
    break outer;
}
prev = row.rowHash();
```

การตรวจสอบตรวจสอบลิงก์ก่อนหน้าและคำนวณค่าที่คาดหวังของแถวปัจจุบันใหม่อย่างอิสระ เหตุผลความล้มเหลวและลำดับบอกผู้ปฏิบัติงานว่าควรเริ่มตรวจสอบที่ใด การตรวจสอบรายงานปัญหาโดยไม่เขียนประวัติใหม่

## วิธีตรวจสอบ

เปรียบเทียบ [AuditChainBroken](../../observability/runbook.md#auditchainbroken) กับ [AuditChainSealingStalled](../../observability/runbook.md#auditchainsealingstalled) ลิงก์ที่ไม่ถูกต้องและคิวรอการปิดผนึกแถวต้องการการตรวจสอบที่แตกต่างกัน

---

ก่อนหน้า · [การเข้ารหัสข้อมูลส่วนบุคคลและดัชนีค้นหา](personal-data.md) · ถัดไป · [การกระทบยอดบัญชีและ Snapshot](reconciliation.md)
