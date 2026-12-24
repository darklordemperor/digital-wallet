# การตั้งเวลาโอนเงินและการประสานงานระหว่าง Worker

[English](../../en/concepts/scheduled-transfers.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เงื่อนไขการโอนและงานอัตโนมัติ

## ถ้า Backend สองอินสแตนซ์พบรายการที่ถึงกำหนดพร้อมกันจะเกิดอะไรขึ้น?

คำสั่งตามกำหนดสามารถสร้างการชำระเงินได้หลายครั้งในช่วงเวลาหนึ่ง ตัวกำหนดเวลาต้องแยกแยะเหตุการณ์ของวันนี้จากเหตุการณ์ถัดไปโดยอนุญาตให้พนักงานหลายคนค้นหาตารางกำหนดเวลาครบกำหนด

```mermaid
flowchart TD
    N0["ผู้ทำงานสองคนพบ ID เดียวกัน"] --> N1["ลองล็อกเนื่องจากตารางเวลา"]
    N1 --> N2["ล็อกอยู่แล้ว"] --> N3["ข้ามแถวนี้"]
    N1 --> N4["Acquired"] --> N5["ดำเนินการเกิดขึ้น"] --> N6["ขยับตารางเวลา"] --> N7["บันทึกข้อมูลพร้อมกัน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcScheduledTransferRepository.java · L124–135](../../../backend/src/main/java/com/example/wallet/scheduling/adapter/out/persistence/JdbcScheduledTransferRepository.java#L124-L135)

```java
public Optional<ScheduledTransfer> lockIfDue(UUID id, Instant now) {
    return jdbcClient
            .sql("SELECT " + COLUMNS + """
                     FROM scheduling.scheduled_transfers
                    WHERE id = :id AND status = 'ACTIVE' AND next_run_at <= :now
                    FOR UPDATE SKIP LOCKED
                    """)
            .param("id", id)
            .param("now", utc(now))
            .query(this::map)
            .optional();
}
```

ฐานข้อมูลตรวจสอบ ID สถานะ active และเวลาครบกำหนดอีกครั้งขณะถือล็อก SKIP LOCKED ช่วยให้พนักงานอื่นดำเนินการต่อได้เมื่อแถวไม่ว่าง รายการผู้สมัครก่อนหน้าเพียงอย่างเดียวไม่ได้มอบความเป็นเจ้าของ

[RunDueScheduledTransfersUseCase.java · L99–116](../../../backend/src/main/java/com/example/wallet/scheduling/application/usecase/RunDueScheduledTransfersUseCase.java#L99-L116)

```java
        Instant occurrence = s.nextRunAt();
        transferExecution.execute(
                s.ownerUserId(),
                idempotencyKey(s, occurrence),
                s.recipient(),
                s.amount(),
                s.note(),
                "sched-" + s.id());
        advance(s, now, s.runCount() + 1, null);
        return Outcome.SUCCEEDED;
    });
    return outcome == null ? Outcome.SKIPPED : outcome;
} catch (DomainException rejected) {
    return recordFailure(id, now, rejected.getCode());
} catch (RuntimeException ex) {
    log.error("Scheduled transfer {} hit an infrastructure error; will retry next tick", id, ex);
    return Outcome.SKIPPED;
}
```

กุญแจการโอนขึ้นอยู่กับตารางกำหนดเวลาและเหตุการณ์ การชำระเงินที่สำเร็จจะก้าวหน้าตารางกำหนดเวลาในธุรกรรมเดียวกัน การปฏิเสธจากโดเมนจะไปที่การบันทึกความล้มเหลว และข้อยกเว้นของโครงสร้างพื้นฐานจะทิ้งเหตุการณ์ไว้สำหรับการพยายามในภายหลัง

## วิธีตรวจสอบ

เปรียบเทียบ [นโยบายความล้มเหลวของตัวกำหนดเวลา](../../../backend/src/main/java/com/example/wallet/scheduling/application/usecase/RunDueScheduledTransfersUseCase.java#L22-L33) กับ [การล็อกแถวก่อนแก้ไขข้อมูล](row-locks.md) พนักงานสามารถข้ามงานที่ไม่ว่างได้ การชำระเงินที่ต้องการยอดเงินเฉพาะต้องได้ล็อกกระเป๋าสอดคล้องกัน

---

ก่อนหน้า · [การแจ้งเตือนความเสี่ยงหลังโอนเงิน](risk-alerts.md) · ถัดไป · [JUnit และการทดสอบค่าขอบเขต](junit.md)
