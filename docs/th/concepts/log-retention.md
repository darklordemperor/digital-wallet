# การกรองและกำหนดอายุ Log

[English](../../en/concepts/log-retention.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Log และการเชื่อมโยงคำขอ

## ทำไมอาจค้นหาคำขอบางรายการใน Loki ไม่เจอ?

ข้อความต้องถูกปล่อยออกมา รวบรวม และเก็บไว้นานพอที่จะปรากฏในการค้นหา บรรทัดที่มองเห็นใน container อาจหายไปก่อนการดัชนี รายการเก่าอาจอยู่นอกหน้าต่างการเก็บรักษาที่กำหนดไว้แล้ว

```mermaid
flowchart TD
    N0["บรรทัดของ Container"] --> N1["ตัวกรอง Alloy"]
    N1 --> N2["รูปแบบตรงกัน"] --> N3["ตัดทิ้งบรรทัดทั้งหมด"]
    N1 --> N4["Pass"] --> N5["การจัดเก็บ Loki"] --> N6["Compactor ใช้การเก็บรักษา"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[config.alloy · L48–53](../../../infra/alloy/config.alloy#L48-L53)

```hcl
  // Suppress credentials, SQL statement dumps and raw proxy error URLs.
  stage.drop {
    expression = "(?i)(authorization|cookie|bearer |password|secret|token|encryption.key|api.key|private.key|request.body|statement:|parameters:|[?][^ ]*=|eyJ[A-Za-z0-9_-]+\\.)"
  }
  forward_to = [loki.write.wallet.receiver]
}
```

ขั้นตอน drop จะกดทับบรรทัดทั้งหมดที่ตรงกับรูปแบบสำหรับข้อมูลประจำตัว การสำรองข้อมูล SQL หรือ query string สามารถละเลยบรรทัดที่บริสุทธิ์ซึ่งมีคำที่ตรงกัน กฎมีผลเฉพาะการส่งต่อจากตัวเก็บข้อมูลนี้เท่านั้น โค้ดแอปพลิเคชันยังคงต้องเก็บค่าที่ละเอียดอ่อนออกจากข้อความต้นฉบับ

[loki.yml · L23–28](../../../infra/loki/loki.yml#L23-L28)

```yaml
limits_config:
  retention_period: 168h
compactor:
  working_directory: /loki/compactor
  retention_enabled: true
  delete_request_store: filesystem
```

Loki มีระยะเวลาการเก็บรักษา 168 ชั่วโมงและเปิดใช้งานการเก็บรักษาของ compactor นี่คือนโยบายเจ็ดวันสำหรับที่เก็บนี้ ไม่ได้อธิบายอายุการใช้งานของบันทึก Docker ตัวอย่าง Prometheus หรือบันทึกการตรวจสอบ

## วิธีตรวจสอบ

หากหา log ไม่พบ ให้ตรวจเวลาและป้ายกำกับบริการ จากนั้นใช้ข้อความตัวอย่างที่ไม่มีข้อมูลสำคัญทดสอบว่าตัวกรองตรงกับรูปแบบข้อความหรือไม่ เปรียบเทียบ [การเขียน Log แบบมีโครงสร้างด้วย ECS](structured-logging.md) ก่อนสรุปว่า Loki ทำข้อมูลคำขอหาย

---

ก่อนหน้า · [LogQL และการเลือก Label](logql.md) · ถัดไป · [ความสัมพันธ์ระหว่าง Request ID กับ Trace ID](trace-correlation.md)
