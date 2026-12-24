# LogQL และการเลือก Label

[English](../../en/concepts/logql.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Log และการเชื่อมโยงคำขอ

## แดชบอร์ดนับข้อความของคำขอเดียวโดยไม่ต้องทำดัชนีทุก Request ID ได้อย่างไร?

Label ของ stream จะจัดกลุ่มรายการ log การรวม label ใหม่จะสร้าง stream ที่ต่างกัน ดังนั้น label ที่ไม่ซ้ำกันสำหรับคำขอทุกตัวจะสร้าง stream เล็กจำนวนมาก แดชบอร์ดจึงใช้ label กว้างก่อนและค้นหาบรรทัดที่ตรงกับ ID

```mermaid
flowchart TD
    N0["เลือกบริการและระดับ"] --> N1["กรองบรรทัดด้วย ID และคำสำคัญ"] --> N2["นับเกินหนึ่งนาที"] --> N3["จัดกลุ่มตามบริการ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[config.alloy · L29–39](../../../infra/alloy/config.alloy#L29-L39)

```hcl
loki.process "wallet" {
  // ECS encodes Java stack traces inside a single JSON line.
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

Alloy อ่านระดับความรุนแรงจาก Java JSON และยกระดับเป็น label ระดับ Service และ environment จะจำกัดการค้นหาให้แคบลงก่อนที่ Loki จะตรวจสอบบรรทัดแต่ละบรรทัด ความรุนแรงที่เลือกสามารถตัดข้อความออกจากส่วนประกอบที่ไม่มี label ระดับได้

[digital-wallet-logs.json · L218–228](../../../infra/grafana/dashboards/digital-wallet-logs.json#L218-L228)

```json
{
  "refId": "A",
  "datasource": {
    "type": "loki",
    "uid": "wallet-loki"
  },
  "expr": "sum by (service) (count_over_time({project=~\".+\",environment=~\"$environment\",service=~\"$service\",level=~\"$level\"} |= ${requestId:doublequote} |= ${traceId:doublequote} |= ${keyword:doublequote} [1m]))",
  "queryType": "range",
  "legendFormat": "{{service}}",
  "maxLines": 300
}
```

คำขอ Grafana ใช้ตัวเลือกในวงเล็บปีกกาและตัวกรองบรรทัดสำหรับ ID คำขอ, trace ID และคำสำคัญ การนับหนึ่งนาทีจะถูกสรุปตาม service การชำระเงินเดียวสามารถสร้างบรรทัดได้หลายบรรทัด ดังนั้นแผงนี้จะนับข้อความแทนที่จะเป็นการชำระเงินที่เสร็จสมบูรณ์

## วิธีตรวจสอบ

เริ่มต้นด้วย [คำขอสอบถาม](../concepts.md#finding-a-delay) จำกัดช่วงเวลาก่อนและเพิ่มตัวกรองทีละตัว การล้างคำสำคัญที่ไม่เกี่ยวข้องสามารถเปิดเผยบรรทัดที่ถูกตัดออกโดยตัวกรองที่รวมกัน

---

ก่อนหน้า · [การเขียน Log แบบมีโครงสร้างด้วย ECS](structured-logging.md) · ถัดไป · [การกรองและกำหนดอายุ Log](log-retention.md)
