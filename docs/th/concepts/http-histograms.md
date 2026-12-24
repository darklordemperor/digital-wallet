# Histogram และเวลา HTTP ที่เปอร์เซ็นไทล์ 95

[English](../../en/concepts/http-histograms.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ตัวชี้วัดและแดชบอร์ด

## ค่าเฉลี่ยดูปกติแต่ลูกค้าบางส่วนยังต้องรอนานได้ไหม?

ฮิสโตแกรมนับคำขอที่ขอบเขตระยะเวลาชุดหนึ่ง เปอร์เซ็นไทล์ที่ 95 ประมาณระยะเวลาที่หรือต่ำกว่าซึ่ง 95% ของคำขอเสร็จสิ้น กลุ่มที่ช้ากว่าสามารถมองเห็นได้ที่นี่แม้ว่าคำขอส่วนใหญ่จะเสร็จสิ้นอย่างรวดเร็ว

```mermaid
flowchart TD
    N0["ระยะเวลา HTTP"] --> N1["ถังสะสม"] --> N2["อัตราห้านาที"] --> N3["รวมตามขอบบน"] --> N4["ประมาณค่า p95"] --> N5["ประเมินคำเตือน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L93–100](../../../backend/src/main/resources/application.yml#L93-L100)

```yaml
metrics:
  distribution:
    # Histogram buckets for http.server.requests so the Grafana p95 panel and HighP95Latency alert work.
    percentiles-histogram:
      http.server.requests: true
    # An exact bucket for the latency objective in infra/prometheus/slo/slo.rules.yml.
    slo:
      http.server.requests: 500ms
```

เบื้องหลังเปิดใช้งานถังฮิสโตแกรมสำหรับคำขอ HTTP และตั้งค่าขอบเขตที่ 500 มิลลิวินาทีพอดี เพื่อให้เป้าหมายการโอนสามารถนับคำขอที่หรือต่ำกว่าระยะเวลาดังกล่าวได้โดยไม่ต้องประมาณค่าเปอร์เซ็นต์ไทล์

[alerts.yml · L148–154](../../../infra/prometheus/alerts.yml#L148-L154)

```yaml
- alert: HighP95Latency
  expr: histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket[5m]))) > 1
  for: 10m
  labels:
    severity: warning
  annotations:
    summary: "p95 HTTP latency above 1s"
```

คำสั่งคำนวณอัตราในช่วงห้านาทีและรวมถังที่มีขอบเขตบนเดียวกัน `le` แล้วประมาณค่า p95 ผ่านอนุกรม HTTP ที่ตรงกัน ผลลัพธ์ต้องคงอยู่เหนือหนึ่งวินาทีเป็นเวลาสิบนาทีเพื่อเปิดสัญญาณเตือน ไม่มีตัวกรองเส้นทางโอนในนิพจน์นี้

## วิธีตรวจสอบ

เปรียบเทียบสัญญาณเตือนกว้างกับ [เป้าหมายระดับบริการของการโอนเงิน](transfer-slos.md) จุดปลายที่ไม่เกี่ยวข้องช้าสามารถส่งผลต่อสัญญาณเตือนได้ การโอนที่ใช้เวลา 700 มิลลิวินาทีอาจพลาดเป้าหมายแม้ว่าสัญญาณเตือนกว้างจะเงียบอยู่

---

ก่อนหน้า · [Exporter สำหรับระบบโครงสร้างพื้นฐาน](prometheus-exporters.md) · ถัดไป · [การเขียน Log แบบมีโครงสร้างด้วย ECS](structured-logging.md)
