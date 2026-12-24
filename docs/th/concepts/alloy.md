# การรวบรวม Log ด้วย Grafana Alloy

[English](../../en/concepts/alloy.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Related · [การเขียน Log แบบมีโครงสร้างด้วย ECS](structured-logging.md)

## เราค้นหา Log ของแต่ละบริการจากหลายคอนเทนเนอร์ได้อย่างไร?

บรรทัดข้อความเพียงอย่างเดียวอาจไม่ระบุโปรแกรมที่สร้างมันออกมา Alloy ค้นหาคอนเทนเนอร์ Docker ติดป้ายกำกับที่เป็นประโยชน์ และส่งบันทึกที่ประมวลผลไปยัง Loki ป้ายกำกับช่วยให้ผู้ปฏิบัติงานจำกัดการค้นหาก่อนตรวจสอบบันทึกแต่ละรายการ

```mermaid
flowchart TD
    N0["คอนเทนเนอร์ Docker"] --> N1["การค้นพบและป้ายกำกับ"] --> N2{"Matches a drop rule?"}
    N2 -->|Yes| N3["ตัดสินใจบันทึก"]
    N2 -->|No| N4["ส่งต่อไปยัง Loki"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[config.alloy · L16–20](../../../infra/alloy/config.alloy#L16-L20)

```hcl
  rule {
    source_labels = ["__meta_docker_container_label_com_docker_compose_service"]
    target_label  = "service"
  }
}
```

ชื่อบริการ Compose กลายเป็นป้ายกำกับบริการ บันทึก Docker ยังประกอบด้วยป้ายกำกับโครงการและสภาพแวดล้อมเช่นกัน แหล่งที่มาส่งรายการเข้าสู่ขั้นตอนการประมวลผล

[config.alloy · L31–39](../../../infra/alloy/config.alloy#L31-L39)

```hcl
stage.match {
  selector = "{service=~\"backend|notification\"}"
  stage.json {
    expressions = { level = "log.level" }
  }
  stage.labels {
    values = { level = "" }
  }
}
```

สำหรับบันทึกส่วนหลังและแจ้งเตือน Alloy อ่านระดับจาก JSON ที่จัดโครงสร้าง ขั้นตอนหลังๆ จัดการบันทึก Kafka หลายบรรทัดและทิ้งรูปแบบที่เป็นความลับบางรูปแบบ การกรองเป็นมาตรการป้องกัน รหัสแอปพลิเคชันต้องหลีกเลี่ยงการบันทึกความลับไว้ด้วย

## วิธีตรวจสอบ

หากกระบวนการโฮสต์สร้างบันทึกแต่การสอบถาม Docker ไม่คืนค่าอะไร ให้ตรวจสอบแหล่งที่มาและการรวบรวมและป้ายกำกับสภาพแวดล้อม ดู [การตั้งค่าการบันทึก](../../observability/p0.md) สำหรับเส้นทางที่รองรับ

---

ก่อนหน้า · [การเก็บตัวชี้วัดด้วย Prometheus](prometheus.md) · ถัดไป · [การค้นหา Log ของคำขอด้วย Loki](loki.md)
