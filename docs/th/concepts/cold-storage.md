# การย้าย audit log เก่าไป object storage

[English](../../en/concepts/cold-storage.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การปกป้องข้อมูลและความถูกต้อง

## จะย้าย audit log เก่าออกจากฐานข้อมูลอย่างไรไม่ให้ใครแอบแก้ได้?

audit log มีแต่โตขึ้น แถวที่ไม่มีใครอ่านทำให้ backup ใหญ่ขึ้นทุกครั้ง งานตามเวลาจึงเขียนทั้งเดือนเป็นไฟล์ใน object storage แล้วลบ partition ทิ้ง ตัว storage ไม่ยอมให้ลบไฟล์ก่อนครบหลายปี และฐานข้อมูลเก็บลายนิ้วมือของไฟล์ไว้

```mermaid
flowchart TD
    N0["เดือนเก่ากว่ากำหนด"] --> N1["ตรวจทุกแถว"] --> N2["เขียนไฟล์"] --> N3["อ่านกลับมาเทียบ"]
    N3 --> N4["ตรงกัน"] --> N5["ลบ partition"]
    N3 --> N6["ไม่ตรง"] --> N7["เก็บเดือนนั้นไว้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[AuditArchiveUseCase.java · L93–123](../../../backend/src/main/java/com/example/wallet/audit/application/usecase/AuditArchiveUseCase.java#L93-L123)

```java
private boolean move(YearMonth month) throws IOException {
    if (repository.countUnsealed(month) > 0) {
        log.warn("Audit rows of {} are not sealed yet; the month stays in the database", month);
        return false;
    }
    Path file = Files.createTempFile("audit-" + month, ".ndjson.gz");
    try {
        ArchivedMonth archive = write(month, file);
        if (archive == null) {
            repository.dropEmptyPartition(month);
            return false;
        }
        store.put(
                archive.objectKey(),
                file,
                Instant.now(clock).atOffset(ZoneOffset.UTC).plus(retention).toInstant());
        if (!check(archive, row -> {})) {
            throw new IOException("The archive of " + month + " is not what was uploaded");
        }
        repository.replacePartition(archive, seals.seal(archive));
        log.info(
                "Moved {} audit rows of {} to {} ({} bytes)",
                archive.rows(),
                month,
                archive.objectKey(),
                archive.sizeBytes());
        return true;
    } finally {
        Files.deleteIfExists(file);
    }
}
```

ลำดับคือหัวใจ partition ถูกลบหลังจากอ่านไฟล์กลับมาเทียบแล้วเท่านั้น ถ้าพลาดก่อนหน้านั้น ข้อมูลยังอยู่ทั้งสองที่ และรอบถัดไปทำซ้ำได้

[AuditArchiveUseCase.java · L131–145](../../../backend/src/main/java/com/example/wallet/audit/application/usecase/AuditArchiveUseCase.java#L131-L145)

```java
    while (!(batch = repository.findOfMonth(month, after, BATCH_SIZE)).isEmpty()) {
        for (AuditChainRow row : batch) {
            if (!segment.accept(row)) {
                // Archiving it would hide the damage: the original would be gone.
                throw new IOException("Audit row " + row.chainSeq() + " is damaged; " + month + " stays");
            }
            writer.write(row);
        }
        after = batch.getLast().chainSeq();
    }
}
if (segment.rows() == 0) {
    return null;
}
String sha256 = writer.sha256Hex();
```

ทุกแถวถูกตรวจกับ hash chain ระหว่างเขียน เพราะถ้าย้ายแถวที่เสียหายไป ความเสียหายจะถูกซ่อน เนื่องจากต้นฉบับหายไปแล้ว ชื่อไฟล์มีค่า SHA-256 ของไฟล์อยู่ด้วย

## วิธีตรวจสอบ

เปิด Compose พร้อม docker-compose.archive.yml แล้วทำตาม[คู่มือดูแลระบบ](../../operations.md) ลองแก้ไฟล์ที่ดาวน์โหลดมาหนึ่งไบต์แล้วเทียบกับลายนิ้วมือ การลบ partition คืนพื้นที่ดิสก์ทันที ต่างจากการลบทีละแถว

---

ก่อนหน้า · [Passkey (WebAuthn)](passkeys.md) · ถัดไป · [GitOps ด้วย Argo CD](gitops.md)
