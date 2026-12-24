# คู่มือรับมือการแจ้งเตือนและการตรวจความครบถ้วน

[English](../../en/concepts/alert-runbooks.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ระดับบริการและการแจ้งเตือน

## ข้อความแจ้งเตือนช่วยให้เริ่มตรวจสอบปัญหาได้อย่างไร?

การแจ้งเตือนควรให้ขั้นตอนถัดไปแก่ผู้ตอบสนอง โครงการจับคู่ชื่อการแจ้งเตือนกับส่วนในคู่มือและตรวจสอบรายการทั้งสองใน CI ตัวอย่างเช่น HTTP percentile สูงนำไปสู่การตรวจสอบการรอฐานข้อมูลและความกดดันการเชื่อมต่อ

```mermaid
flowchart TD
    N0["ชื่อการแจ้งเตือน Prometheus"] --> N1["เปรียบเทียบเซต"]
    N2["หัวข้อของ Runbook"] --> N1
    N1 --> N3["หัวข้อที่ขาดหายหรือล้าสมัย"] --> N4["ทำให้การตรวจสอบล้มเหลว"]
    N1 --> N5["เซตที่ไม่ใช่ค่าว่างเดียวกัน"] --> N6["การครอบคลุมผ่าน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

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

การแจ้งเตือนมีชื่อ ค่าเกณฑ์ และระดับความรุนแรงที่เสถียร การจับคู่ [ส่วน HighP95Latency](../../observability/runbook.md#highp95latency) ชี้ให้ผู้ตอบสนองเปรียบเทียบการรอล็อค กิจกรรมพูลการเชื่อมต่อ และธุรกรรมยาว การชะลอตัวเพียงอย่างเดียวไม่สามารถระบุได้ว่าอันไหนเป็นผู้รับผิดชอบ

[check-runbook.mjs · L9–23](../../../scripts/check-runbook.mjs#L9-L23)

```javascript
const ruleFiles = globSync('infra/prometheus/*/*.rules.yml', { cwd: fileURLToPath(root) }).map((path) =>
  path.replaceAll('\\', '/'),
);
const rules = all(
  ['infra/prometheus/alerts.yml', ...ruleFiles].map(read).join('\n'),
  /^\s*- alert: (\w+)/gm,
);
const sections = all(read('docs/observability/runbook.md'), /^### (\w+)/gm);
const missing = [...rules].filter((name) => !sections.has(name));
const stale = [...sections].filter((name) => !rules.has(name));

if (rules.size === 0 || missing.length || stale.length) {
  console.error('Alerts without a section:', missing, 'sections without an alert:', stale);
  process.exit(1);
}
```

สคริปต์อ่านไฟล์การแจ้งเตือนหลักและไฟล์กฎในโฟลเดอร์ย่อย มันดึงชื่อการแจ้งเตือนและหัวข้อคู่มือระดับสาม แล้วล้มเหลวสำหรับชุดการแจ้งเตือนว่าง ส่วนที่หายไป หรือส่วนที่ล้าสมัย มันตรวจสอบชื่อ โดยปล่อยให้คุณภาพคำแนะนำไว้สำหรับการทบทวน

## วิธีตรวจสอบ

รัน `node scripts/check-runbook.mjs` จากรากโครงการ จากนั้นเปรียบเทียบส่วนหนึ่งกับคำสั่งสอบถามที่สอดคล้องกันและ [การทดสอบ Workflow และกฎแจ้งเตือน](monitoring-tests.md) หัวข้อที่ตรงกันเพียงอย่างเดียวไม่สามารถตรวจสอบเกณฑ์หรือการจัดส่ง

---

ก่อนหน้า · [การระงับและจัดเส้นทางแจ้งเตือน](alert-inhibition.md) · ถัดไป · [สถาปัตยกรรมที่ขับเคลื่อนด้วยเหตุการณ์](event-driven-architecture.md)
