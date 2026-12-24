# PromQL และ Recording Rules

[English](../../en/concepts/prometheus-recording-rules.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ระดับบริการและการแจ้งเตือน

## ค่าจาก Counter กลายเป็นเปอร์เซ็นต์บนแดชบอร์ดได้อย่างไร?

เคาน์เตอร์ HTTP สะสมคำขอตามเวลา กฎการบันทึกทำงานตามรอบเพื่อรันคำสั่งและเก็บผลลัพธ์เป็นอนุกรมเวลาที่มีชื่อ กฎอื่นสามารถนำผลลัพธ์นั้นไปใช้สำหรับกราฟหรือการแจ้งเตือน

```mermaid
flowchart TD
    N0["ตัวนับการโอนย้าย"] --> N1["อัตราห้านาที"] --> N2["รวมอนุกรมที่ตรงกัน"] --> N3["อัตราคำขอที่ผิดพลาด"] --> N4["หารด้วยปริมาณการโอนย้ายทั้งหมด"] --> N5["อัตราข้อผิดพลาดที่บันทึกไว้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[slo.rules.yml · L17–25](../../../infra/prometheus/slo/slo.rules.yml#L17-L25)

```yaml
- record: slo:bad_requests:rate5m
  labels: {slo: transfer-availability}
  expr: |
    sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status=~"5.."}[5m])) or 0 * sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST"}[5m]))
- record: slo:error_ratio:rate5m
  labels: {slo: transfer-availability}
  expr: |
    slo:bad_requests:rate5m{slo="transfer-availability"}
      / on () group_left () sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST"}[5m]))
```

กฎแรกใช้ `rate` ในระยะเวลา 5 นาทีเพื่อประมาณข้อผิดพลาดของเซิร์ฟเวอร์ต่อวินาที หากอนุกรมข้อผิดพลาดขาดหายแต่มีปริมาณการจราจรอยู่ การสำรองจะให้ค่าศูนย์ที่ตรงกัน กฎถัดไปหารด้วยอัตราการโอนรวมและเก็บป้ายชื่อเป้าหมาย

[slo.test.yml · L13–19](../../../infra/prometheus/slo/slo.test.yml#L13-L19)

```yaml
promql_expr_test:
  - expr: slo:error_ratio:rate5m{slo="transfer-availability"}
    eval_time: 75m
    exp_samples: [{labels: 'slo:error_ratio:rate5m{slo="transfer-availability"}', value: 0.05}]
  - expr: slo:error_ratio:rate5m{slo="transfer-latency"}
    eval_time: 75m
    exp_samples: [{labels: 'slo:error_ratio:rate5m{slo="transfer-latency"}', value: 0}]
```

ฟิกซ์ประเมินอัตราส่วนที่บันทึกไว้ที่นาทีที่ 75 ในหน้าต่างนั้น 5% ของคำขอส่งกลับข้อผิดพลาดของเซิร์ฟเวอร์ ในขณะที่คำขอที่เหลือรวดเร็ว อัตราส่วน 0.05 กลายเป็น 5% ในหน่วยแสดงผลเปอร์เซ็นต์

## วิธีตรวจสอบ

อ่าน [ชุดข้อมูลจำลอง](../../../infra/prometheus/slo/slo.test.yml#L4-L12) เปรียบเทียบตัวอย่างข้อผิดพลาดที่ขาดหายในช่วงการจราจรที่ใช้งานได้กับกรณีไม่มีจราจรเลย ตัวหารที่ขาดหายหรือเป็นศูนย์ไม่สามารถกำหนดเปอร์เซ็นต์ความสำเร็จที่แข็งแรงได้

---

ก่อนหน้า · [การส่งต่อ Trace ผ่าน Outbox และ Kafka](trace-propagation.md) · ถัดไป · [เป้าหมายระดับบริการของการโอนเงิน](transfer-slos.md)
