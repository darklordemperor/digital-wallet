# เป้าหมายระดับบริการของการโอนเงิน

[English](../../en/concepts/transfer-slos.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ระดับบริการและการแจ้งเตือน

## ระบบใช้เกณฑ์อะไรตัดสินว่าบริการโอนเงินพร้อมใช้และตอบเร็วพอ?

ตัวชี้วัดวัดสิ่งที่ลูกค้าประสบ วัตถุประสงค์ระดับบริการกำหนดเป้าหมายสำหรับตัวชี้วัดนั้น ใน 30 วัน กระเป๋าเงินกำหนดเป้าหมาย 99.9% ของคำขอการโอนโดยไม่มีข้อผิดพลาดของเซิร์ฟเวอร์ และ 99% ของการตอบสนองเหล่านั้นภายใน 500 ms

```mermaid
flowchart TD
    N0["POST โอน"] --> N1["ข้อผิดพลาดของเซิร์ฟเวอร์"] --> N2["การขาดแคลนความพร้อมใช้งาน"]
    N0 --> N3["สถานะอื่น"] --> N4["ความพร้อมใช้งานสำเร็จ"]
    N3 --> N5["สูงสุด 500 มิลลิวินาที"] --> N6["ความหน่วงเวลาสำเร็จ"]
    N3 --> N7["Over 500 ms"] --> N8["ความหน่วงเวลาขาด"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[slo.rules.yml · L11–16](../../../infra/prometheus/slo/slo.rules.yml#L11-L16)

```yaml
- record: slo:error_budget:ratio
  labels: {slo: transfer-availability}
  expr: vector(0.001)
- record: slo:error_budget:ratio
  labels: {slo: transfer-latency}
  expr: vector(0.01)
```

กฎตั้งชื่อเศษส่วนที่อนุญาตให้ผิดพลาดสำหรับแต่ละวัตถุประสงค์ ความพร้อมใช้งานอนุญาตข้อผิดพลาดของเซิร์ฟเวอร์หนึ่งครั้งต่อหนึ่งพันคำขอ ความหน่วงอนุญาตการตอบสนองช้าหนึ่งครั้งต่อหนึ่งร้อยคำขอที่มีสิทธิ์ การตอบสนองด้วยยอดเงินไม่เพียงพออาจเป็นผลลัพธ์บริการที่ถูกต้องแม้ไม่มีเงินเคลื่อนย้าย

[slo.rules.yml · L80–88](../../../infra/prometheus/slo/slo.rules.yml#L80-L88)

```yaml
- record: slo:bad_requests:rate5m
  labels: {slo: transfer-latency}
  expr: |
    sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status!~"5.."}[5m])) - sum(rate(http_server_requests_seconds_bucket{uri="/api/v1/transfers",method="POST",status!~"5..",le="0.5"}[5m]))
- record: slo:error_ratio:rate5m
  labels: {slo: transfer-latency}
  expr: |
    slo:bad_requests:rate5m{slo="transfer-latency"}
      / on () group_left () sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status!~"5.."}[5m]))
```

ตัวชี้วัดหน้าต่างสั้นนี้ตัด 5xx ออกจากการคำนวณความหน่วง โดยลบอัตราการอยู่ภายใน bucket 0.5 วินาทีออกจากอัตราที่มีสิทธิ์เพื่อคำนวณการตอบสนองช้า การตอบสนองที่ 500 ms พอดีจะรวมอยู่ใน bucket เร็ว

## วิธีตรวจสอบ

จำแนกค่า 400 ที่ส่งกลับใน 700 ms และค่า 500 ที่ส่งกลับใน 50 ms ค่าแรกใช้งบประมาณความหน่วง (latency budget) เท่านั้น ส่วนค่าที่สองใช้งบประมาณความพร้อมใช้งาน (availability budget) และถูกตัดออกจากความหน่วง เปรียบเทียบ [หมายเหตุระดับบริการ](../../observability/slo.md)

---

ก่อนหน้า · [PromQL และ Recording Rules](prometheus-recording-rules.md) · ถัดไป · [Error Budget และโควตาความผิดพลาดที่เหลือ](error-budgets.md)
