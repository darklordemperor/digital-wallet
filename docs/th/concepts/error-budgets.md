# Error Budget และโควตาความผิดพลาดที่เหลือ

[English](../../en/concepts/error-budgets.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ระดับบริการและการแจ้งเตือน

## เดือนนี้ยังเกิดข้อผิดพลาดได้อีกเท่าไรก่อนหลุดเป้าหมาย?

งบประมาณความผิดพลาดคือส่วนแบ่งของคำขอที่อาจพลาดเป้าหมาย กระเป๋าเงินใช้หน้าต่าง 30 วันแบบหมุนเวียน หากมีคำขอโอน 10,000 คำขอและเป้าหมายความพร้อมใช้งาน 99.9% โควตาจะเป็นความผิดพลาดของเซิร์ฟเวอร์ 10 ครั้ง ความผิดพลาด 4 ครั้งใช้ไป 40% ของโควตานั้น

```mermaid
flowchart TD
    N0["เศษส่วนที่วัดได้ไม่ดี"] --> N1["หารด้วยเศษส่วนที่อนุญาต"] --> N2["งบประมาณที่ใช้"] --> N3["ลบออกจากหนึ่ง"] --> N4["เศษส่วนที่เหลือ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[slo.rules.yml · L183–188](../../../infra/prometheus/slo/slo.rules.yml#L183-L188)

```yaml
- record: slo:error_budget_remaining:ratio30d
  labels: {slo: transfer-availability}
  expr: |
    1 - (sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status=~"5.."}[30d])) or 0 * sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST"}[30d])))
      / sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST"}[30d]))
      / 0.001
```

กฎความพร้อมใช้งานประมาณการสัดส่วนของคำขอโอนใน 30 วันที่มีคำตอบ 5xx หารด้วย 0.001 แล้วลบผลลัพธ์ออกจากหนึ่ง สัดส่วนที่เหลือ 0.6 หมายถึงเหลือโควตา 60% แม้คำตอบ 99.96% จะหลีกเลี่ยงความผิดพลาดของเซิร์ฟเวอร์

[slo.rules.yml · L189–194](../../../infra/prometheus/slo/slo.rules.yml#L189-L194)

```yaml
- record: slo:error_budget_remaining:ratio30d
  labels: {slo: transfer-latency}
  expr: |
    1 - (sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status!~"5.."}[30d])) - sum(rate(http_server_requests_seconds_bucket{uri="/api/v1/transfers",method="POST",status!~"5..",le="0.5"}[30d])))
      / sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status!~"5.."}[30d]))
      / 0.01
```

การคำนวณความหน่วงใช้ตัวส่วนที่ต่างออกไปและโควตา 0.01 นับคำตอบที่ไม่ใช่ 5xx ที่ช้าแยกกัน กฎทั้งสองสามารถต่ำกว่าศูนย์ได้เมื่อพลาดเป้าหมาย เหตุการณ์เก่าจะออกจากหน้าต่างเมื่อเวลาผ่านไป

## วิธีตรวจสอบ

ตรวจสอบทั้งสองอนุกรมที่ [แผงระดับบริการ](../../../infra/grafana/dashboards/digital-wallet-slo.json) ยืนยันว่าประวัติที่มีอยู่เท่าไหร่ การกำหนดค่าการสอบถาม 30 วันไม่สามารถกู้คืนตัวอย่างก่อนเริ่มการตรวจสอบได้

---

ก่อนหน้า · [เป้าหมายระดับบริการของการโอนเงิน](transfer-slos.md) · ถัดไป · [การแจ้งเตือนอัตราการใช้ Error Budget หลายช่วงเวลา](burn-rate.md)
