# การแจ้งเตือนอัตราการใช้ Error Budget หลายช่วงเวลา

[English](../../en/concepts/burn-rate.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ระดับบริการและการแจ้งเตือน

## ทำไมระบบหยุดเตือนแล้วทั้งที่กราฟรายชั่วโมงยังไม่กลับมาปกติ?

อัตราการเผาผลาญเปรียบเทียบส่วนที่แย่ที่สังเกตได้กับส่วนที่อนุญาตที่ 1 บริการจะใช้จ่ายงบประมาณในจังหวะเป้าหมายที่ 14.4 เท่าของจังหวะนั้น ในหนึ่งชั่วโมงจะบริโภคประมาณ 2% ของงบประมาณ 30 วันภายใต้การจราจรที่เสถียร

```mermaid
flowchart TD
    N0["หน้าต่างยาวเกินเกณฑ์"] --> N1["เงื่อนไขทั้งหมดเป็นจริง"]
    N2["หน้าต่างสั้นยังคงสูง"] --> N1
    N3["มีคำขอที่ประเมินว่าแย่เพียงพอ"] --> N1 --> N4["แจ้งเตือนวิกฤต"]
    N5["หน้าต่างสั้นฟื้นตัว"] --> N6["คู่ไม่ทำงานอีกต่อไป"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[slo.rules.yml · L145–158](../../../infra/prometheus/slo/slo.rules.yml#L145-L158)

```yaml
- alert: ErrorBudgetBurnFast
  expr: |
    (
      slo:error_ratio:rate1h > on (slo) 14.4 * slo:error_budget:ratio
      and on (slo) slo:error_ratio:rate5m > on (slo) 14.4 * slo:error_budget:ratio
      and on (slo) slo:bad_requests:rate1h * 3600 >= 5
    )
    or
    (
      slo:error_ratio:rate6h > on (slo) 6 * slo:error_budget:ratio
      and on (slo) slo:error_ratio:rate30m > on (slo) 6 * slo:error_budget:ratio
      and on (slo) slo:bad_requests:rate6h * 21600 >= 5
    )
  labels: {severity: critical}
```

กฎที่รวดเร็วตรวจสอบหนึ่งชั่วโมงและห้านาทีร่วมกันที่ 14.4 เท่าของอนุญาต เส้นทางที่สองตรวจสอบหกชั่วโมงและ 30 นาทีที่หกเท่าของอนุญาต คู่ใดคู่หนึ่งสามารถกระตุ้นได้ แต่ละเส้นทางต้องการอย่างน้อยห้าคำขอที่ประเมินว่าแย่ในหน้าต่างยาว

[slo.test.yml · L20–32](../../../infra/prometheus/slo/slo.test.yml#L20-L32)

```yaml
alert_rule_test:
  - eval_time: 62m
    alertname: ErrorBudgetBurnFast
    exp_alerts: []
  - eval_time: 80m
    alertname: ErrorBudgetBurnFast
    exp_alerts:
      - exp_labels: {severity: critical, slo: transfer-availability}
        exp_annotations: {summary: "transfer-availability: 1.667% bad requests; the error budget will be gone in days"}
  # The hour still looks bad, but nothing fails any more.
  - eval_time: 115m
    alertname: ErrorBudgetBurnFast
    exp_alerts: []
```

การทดสอบกฎจำลองการระเบิดของคำตอบ 5xx คาดหวังไม่มีการแจ้งเตือนที่นาที 62 การแจ้งเตือนความพร้อมใช้งานที่สำคัญที่นาที 80 และไม่มีอะไรที่นาที 115 หน้าต่างที่ยาวกว่ายังคงรวมถึงความล้มเหลวหลังจากเหตุการณ์สิ้นสุด แต่หน้าต่างที่สั้นกว่าได้ฟื้นตัวแล้ว

## วิธีตรวจสอบ

เปรียบเทียบ [ขอบเขตการเตือน](../../../infra/prometheus/slo/slo.rules.yml#L161-L173) กับกฎที่สำคัญ เมื่อทำการตรวจสอบให้ตรวจสอบว่าคู่วัตถุประสงค์และหน้าต่างใดถูกกระตุ้นก่อนจะอนุมานว่าเหตุการณ์หยุดทำงานยังคงเป็นไปอยู่

---

ก่อนหน้า · [Error Budget และโควตาความผิดพลาดที่เหลือ](error-budgets.md) · ถัดไป · [การระงับและจัดเส้นทางแจ้งเตือน](alert-inhibition.md)
