# การทดสอบ Workflow และกฎแจ้งเตือน

[English](../../en/concepts/monitoring-tests.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · Continuous integration

## จะตรวจได้อย่างไรว่ากฎแจ้งเตือนทำงานถูกเวลา?

เวิร์กโฟลว์ด้านความปลอดภัยยังตรวจสอบการกำหนดค่าการดำเนินงาน งานแยกต่างหากตรวจสอบคำนิยามเวิร์กโฟลว์ กฎการตรวจสอบ การกำหนดเส้นทางแจ้งเตือน และครอบคลุม runbook การกำหนดค่าที่ถูกต้องยังสามารถเข้ารหัสเวลาที่ไม่ถูกต้องได้ ดังนั้นโครงการจึงจัดเตรียมประวัติเมตริกจำลอง

```mermaid
flowchart TD
    N0["ไฟล์เวิร์กโฟลว์"] --> N1["actionlint"]
    N2["การตั้งค่า Prometheus"] --> N3["ตรวจสอบการกำหนดค่า"] --> N4["ตัวอย่างเมตริกจำลอง"] --> N5["การแจ้งเตือนที่คาดหวัง"]
    N6["การตั้งค่า Alertmanager"] --> N7["ตรวจสอบตัวรับ"]
    N8["ชื่อการแจ้งเตือน"] --> N9["ครอบคลุม Runbook"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[security.yml · L33–48](../../../.github/workflows/security.yml#L33-L48)

```yaml
- name: Alert rules
  run: |
    promtool() { docker run --rm -v "$PWD/infra/prometheus:/etc/prometheus:ro" --entrypoint promtool prom/prometheus:v3.2.1 "$@"; }
    promtool check config /etc/prometheus/prometheus.yml
    for file in infra/prometheus/*/*.test.yml; do promtool test rules "/etc/${file#infra/}"; done
- name: Alert routing
  run: |
    amtool() { docker run --rm -v "$PWD/infra/alertmanager:/etc/alertmanager:ro" --entrypoint amtool prom/alertmanager:v0.28.1 "$@"; }
    config=/etc/alertmanager/alertmanager.yml
    amtool check-config "$config"
    amtool config routes test --config.file="$config" --verify.receivers=inbox-critical severity=critical
    amtool config routes test --config.file="$config" --verify.receivers=inbox severity=warning
- name: Kubernetes manifests
  run: helm lint --strict infra/helm/wallet && helm template infra/helm/wallet > /dev/null
- name: Runbook covers every alert
  run: node scripts/check-runbook.mjs
```

Promtool ตรวจสอบการกำหนดค่าและรัน fixture กฎแต่ละตัวในโฟลเดอร์ย่อย Amtool ตรวจสอบการกำหนดค่า Alertmanager และตรวจสอบเส้นทางสำคัญและคำเตือน สคริปต์สุดท้ายตรวจสอบว่าชื่อแจ้งเตือนมีส่วนของ runbook ที่สอดคล้องกัน

[dependencies.test.yml · L33–41](../../../infra/prometheus/monitoring/dependencies.test.yml#L33-L41)

```yaml
alert_rule_test:
  - eval_time: 15s
    alertname: PostgreSQLArchivingFailed
    exp_alerts: []
  - eval_time: 1m
    alertname: PostgreSQLArchivingFailed
    exp_alerts:
      - exp_labels: {severity: critical, server: wallet}
        exp_annotations: {summary: "PostgreSQL cannot archive its log: wallet"}
```

Fixture คาดหวังไม่มีการแจ้งเตือนจัดเก็บที่ 15 วินาทีและการแจ้งเตือนสำคัญที่หนึ่งนาทีสำหรับซีรีส์ที่จัดเตรียมไว้ ความล่าช้าที่เปลี่ยนไป label หรือสรุปสามารถทำลายผลลัพธ์ที่คาดหวังได้โดยไม่มีการผิดพลาดไวยากรณ์ YAML

## วิธีตรวจสอบ

รัน `node scripts/check-runbook.mjs` จาก root ของ repository เพื่อครอบคลุมเอกสาร [Actionlint](../../../.github/workflows/security.yml#L22-L27) ตรวจสอบคำนิยามเวิร์กโฟลว์แยกกัน การตรวจสอบเหล่านี้ไม่ส่งแจ้งเตือนสด

---

ก่อนหน้า · [การตรวจสอบบนเครื่องด้วย PowerShell](local-verification.md) · ถัดไป · [Dependabot และ npm audit](dependency-updates.md)
