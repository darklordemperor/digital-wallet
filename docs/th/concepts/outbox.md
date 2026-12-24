# การบันทึกเหตุการณ์ด้วย Transactional Outbox

[English](../../en/concepts/outbox.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · โครงสร้างพื้นฐานและการส่งข้อมูล

## ถ้า Kafka หยุดทำงาน ยังโอนเงินสำเร็จได้ไหม?

Backend เก็บข้อความไว้ในฐานข้อมูลของตัวเองระหว่างการชำระเงิน บันทึกที่ทนทานนั้นคือคำสัญญาที่จะประกาศการโอนในภายหลัง ผู้ส่งไม่ต้องรอให้ตัวกลางข้อความยืนยันการประกาศ

```mermaid
flowchart TD
    N0["เขียนโอน"] --> N1["แทรกในกล่องส่ง"] --> N2["ยืนยันทั้งสอง"] --> N3["แอปพลิเคชันส่งชุดรอ"]
    N2 --> N8["โหมด CDC อ่านการแทรกที่มีสิทธิ์จาก WAL"] --> N9["Debezium ส่งเหตุการณ์"]
    N3 --> N4["Confirmed"] --> N5["ทำเครื่องหมายว่าเผยแพร่แล้ว"]
    N3 --> N6["Unconfirmed"] --> N7["ลองใหม่ทีหลัง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferUseCase.java · L240](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L240)

```java
outboxEventRepository.insert("TRANSFER", transfer.id(), OUTBOX_EVENT_TYPE, outboxPayload);
```

เหตุการณ์ถูกเขียนผ่าน repository ภายในธุรกรรมเดียวกันกับการเคลื่อนไหวของเงิน การยกเลิกจะลบทั้งสองออก การเผยแพร่เกิดขึ้นแยกกัน ดังนั้นตัวกลางที่ช้าจึงไม่ต้องขยายเวลาการล็อกกระเป๋าเงิน

[OutboxEventPublisher.java · L77–91](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L77-L91)

```java
    for (int i = 0; i < confirmations.size(); i++) {
        current = batch.get(i);
        confirmations.get(i).get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        published.add(current.id());
    }
} catch (InterruptedException ex) {
    Thread.currentThread().interrupt();
} catch (ExecutionException | TimeoutException ex) {
    // The rest stays in the outbox for the next run.
    logFailure(current, ex);
}
if (!published.isEmpty()) {
    outboxEventRepository.markPublished(published);
}
return published.size();
```

ในโหมดแอปพลิเคชันเริ่มต้น ผู้รวบรวมจะรวบรวมการยืนยันจนถึงเส้นตายร่วมกัน มันจะระบุ ID ที่ได้รับการยืนยันร่วมกัน เหตุการณ์ที่ไม่ได้รับการยืนยันอาจถึง Kafka ก่อนเวลาหมดอายุ ดังนั้นการพยายามอีกครั้งอาจส่งซ้ำ

## วิธีตรวจสอบ

เปรียบเทียบ [การจับการเปลี่ยนแปลงข้อมูลด้วย Debezium](change-data-capture.md) และ [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](outbox-routing.md) ดู [การทดสอบผู้เผยแพร่](../../../backend/src/test/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisherTest.java) สถานการณ์ความล้มเหลวบางส่วนตรวจสอบว่า ID ใดสามารถระบุได้อย่างปลอดภัยก่อนการรันถัดไป

---

ก่อนหน้า · [เครือข่ายของ Docker Compose](docker-compose.md) · ถัดไป · [เหตุการณ์และกลุ่มผู้บริโภคใน Kafka](kafka.md)
