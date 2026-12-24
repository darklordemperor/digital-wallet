# การติดตามงานค้างของ Kafka Consumer

[English](../../en/concepts/consumer-lag.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การลองใหม่และการกู้คืน

## ถ้า Outbox ว่างแล้ว กล่องแจ้งเตือนยังล่าช้าได้ไหม?

ความล่าช้าของ Consumer อธิบายว่าความคืบหน้าที่ยืนยันของกลุ่มล้าหลังจากส่วนแบ่งสุดท้ายมากแค่ไหน ผู้เผยแพร่อาจเสร็จสิ้นไปแล้ว backlog 100 รายการอาจหมายถึงวินาทีหรือนาทีขึ้นอยู่กับว่าข้อมูลมาถึงเร็วแค่ไหนและกลุ่มประมวลผลได้เร็วแค่ไหน

```mermaid
flowchart TD
    N0["จุดสิ้นสุดบันทึก Kafka"] --> N1["เปรียบเทียบตำแหน่ง"]
    N2["กลุ่มออฟเซ็ตที่ผ่านการยืนยันแล้ว"] --> N1 --> N3["Lag"]
    N3 --> N4["ตรวจสอบขนาดคิวรอ"]
    N3 --> N5["ตรวจสอบแนวโน้มตามเวลา"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[dependencies.rules.yml · L58–63](../../../infra/prometheus/monitoring/dependencies.rules.yml#L58-L63)

```yaml
- alert: KafkaConsumerLagHigh
  expr: kafka_consumergroup_lag_sum > 100
  for: 5m
  labels: {severity: warning}
  annotations:
    summary: Consumer lag exceeds 100 records
```

กฎความล่าช้าสูงมองหาผลรวมความล่าช้าที่ส่งออกเกิน 100 เป็นเวลา 5 นาที อธิบายออฟเซตที่ยังไม่เสร็จสำหรับอนุกรมที่ตรงกัน มันไม่สามารถระบุอายุของการแจ้งเตือนเฉพาะได้

[dependencies.rules.yml · L70–75](../../../infra/prometheus/monitoring/dependencies.rules.yml#L70-L75)

```yaml
- alert: KafkaConsumerLagIncreasing
  expr: deriv(kafka_consumergroup_lag_sum[2m]) > 0
  for: 10m
  labels: {severity: warning}
  annotations:
    summary: Consumer lag continues to grow
```

กฎความล่าช้าเพิ่มขึ้นตรวจสอบว่าความชันในช่วง 2 นาทียังคงเป็นบวกเป็นเวลานาน 10 นาที พุ่มขนาดเล็กสามารถเติบโตอย่างสม่ำเสมอต่ำกว่า 100 ได้ พุ่มขนาดใหญ่ที่หดตัวยังสามารถกระตุ้นคำเตือนขนาดได้แม้จะไม่ตรงกับเงื่อนไขการเติบโตอีกต่อไป

## วิธีตรวจสอบ

เปรียบเทียบ [การแจ้งเตือนสมาชิกในกลุ่ม](../../../infra/prometheus/monitoring/dependencies.rules.yml#L64-L69) กับอนุกรมความล่าช้า อนุกรมที่หายไปไม่สรุปผล แม้ความล่าช้าเป็นศูนย์ก็ไม่สามารถตัด [การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic](dead-letter-topics.md) หรือเบราว์เซอร์ที่ขาดการเชื่อมต่อออกได้

---

ก่อนหน้า · [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](dead-letter-replay.md) · ถัดไป · [บทบาทของ Redis ในสองบริการ](redis-roles.md)
