# การแจ้งเตือนความเสี่ยงหลังโอนเงิน

[English](../../en/concepts/risk-alerts.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · เงื่อนไขการโอนและงานอัตโนมัติ

## ทำไมรายการที่สำเร็จแล้วจึงยังปรากฏในคิวตรวจสอบของผู้ดูแล?

กฎบางข้อประเมินรูปแบบของกิจกรรมหลังจากเงินเคลื่อนที่ กระเป๋าเงินบันทึกคำเตือนเพื่อตรวจสอบเมื่อการโอนถึงส่วนแบ่งขนาดใหญ่ของขีดจำกัดรายวันหรือมีการโอนหลายครั้งเกิดขึ้นใกล้กัน ธงเพียงอย่างเดียวไม่ได้ย้อนการชำระเงิน

```mermaid
flowchart TD
    N0["การโอนที่เสร็จสิ้นแล้ว"] --> N1["Kafka consumer"] --> N2["ตรวจสอบเอกลักษณ์เหตุการณ์"] --> N3["ประเมินกฎ"]
    N3 --> N4["ส่วนแบ่งขนาดใหญ่ของขีดจำกัด"] --> N5["ทบทวนคิว"]
    N3 --> N6["การโอนอย่างรวดเร็ว"] --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RiskAlertConsumer.java · L39–52](../../../backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java#L39-L52)

```java
@KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
@Transactional
public void onTransferCompleted(ConsumerRecord<String, String> record) {
    TransferCompletedEvent event = objectMapper.readValue(record.value(), TransferCompletedEvent.class);
    UUID eventId = EventIds.resolve(record, event.transferId());

    // At-least-once delivery: the dedup row and the alerts commit together, so a redelivery adds nothing.
    if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
        return;
    }
    Instant occurredAt = event.occurredAt() != null ? event.occurredAt() : Instant.now();
    riskAlertUseCase.evaluateTransfer(
            event.fromUserId(), event.fromWalletId(), event.transferId(), event.amount(), occurredAt);
}
```

Consumer แยกต่างหากประมวลผลเหตุการณ์ที่เสร็จสิ้นแล้ว เครื่องหมายเหตุการณ์ที่ประมวลผลและการประเมินความเสี่ยงแบ่งปันธุรกรรมเดียวกัน ดังนั้นการส่งซ้ำจึงสามารถออกก่อนการประเมินอีกครั้งหนึ่ง

[RiskAlertUseCase.java · L69–93](../../../backend/src/main/java/com/example/wallet/risk/application/usecase/RiskAlertUseCase.java#L69-L93)

```java
BigDecimal effectiveLimit =
        walletAccounts.findDailyTransferLimit(senderWalletId).orElse(defaultDailyLimit);
BigDecimal highThreshold = effectiveLimit.multiply(HIGH_AMOUNT_THRESHOLD);
if (amount.compareTo(highThreshold) >= 0) {
    riskAlertRepository.insert(
            senderUserId,
            senderWalletId,
            transferId,
            "HIGH_AMOUNT_RATIO",
            "HIGH",
            "Single transfer of " + amount.toPlainString() + " THB is >= 80% of daily limit ("
                    + effectiveLimit.toPlainString() + " THB).");
}

long recentCount =
        transferActivity.countSentBetween(senderWalletId, occurredAt.minus(VELOCITY_WINDOW), occurredAt);
if (recentCount >= VELOCITY_BURST_COUNT) {
    riskAlertRepository.insert(
            senderUserId,
            senderWalletId,
            transferId,
            "VELOCITY_BURST",
            "MEDIUM",
            recentCount + " outgoing transfers within 60 seconds.");
}
```

กฎการชำระเงินขนาดใหญ่เปรียบเทียบการชำระเงินหนึ่งครั้งกับ 80% ของขีดจำกัดรายวันที่มีผลจริง กฎความเร็วใช้ [การโอนเงินสามครั้งในหน้าต่าง 60 วินาที](../../../backend/src/main/java/com/example/wallet/risk/application/usecase/RiskAlertUseCase.java#L32-L34) การตรวจสอบเป็นอิสระต่อกัน ดังนั้นการโอนเดียวกันจึงสามารถผ่านเงื่อนไขทั้งสองได้

## วิธีตรวจสอบ

เปรียบเทียบการโอน 900 บาทกับขีดจำกัดรายวัน 1,000 บาทและการใช้จ่ายก่อนหน้าเป็นศูนย์ มันสามารถผ่านเกณฑ์การตรวจสอบขีดจำกัดและยังคงกระตุ้นการทบทวนได้ [การกระทำของผู้ดูแลระบบ](../../../backend/src/main/java/com/example/wallet/risk/application/usecase/RiskAlertUseCase.java#L120-L141) เป็นการตัดสินใจแยกกัน

---

ก่อนหน้า · [วงเงินโอนรายวัน](daily-limits.md) · ถัดไป · [การตั้งเวลาโอนเงินและการประสานงานระหว่าง Worker](scheduled-transfers.md)
