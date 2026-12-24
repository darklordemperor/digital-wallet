# การระงับและจัดเส้นทางแจ้งเตือน

[English](../../en/concepts/alert-inhibition.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ระดับบริการและการแจ้งเตือน

## ทำไมมีกฎแจ้งเตือนทำงานหลายข้อ แต่ในกล่องแจ้งเตือนเห็นเหตุเดียว?

ความล้มเหลวของหนึ่งการพึ่งพาอาจทำให้เกิดอาการหลายอย่าง Alertmanager ใช้กฎการยับยั้งเพื่อยับยั้งการแจ้งเตือนที่เลือกไว้ในขณะที่สาเหตุที่เป็นไปได้ยังคงทำงานอยู่ Prometheus ยังคงแสดงการแจ้งเตือนพื้นฐานที่ทำงานอยู่

```mermaid
flowchart TD
    N0["แจ้งเตือนฐานข้อมูลกระเป๋าเงิน"] --> N1["กดทับอาการของเบื้องหลังที่ตรงกัน"]
    N2["แจ้งเตือน Kafka broker"] --> N3["กดทับอาการของการเผยแพร่ที่ตรงกัน"]
    N4["แจ้งเตือนอื่นๆ ที่ถูกเปิดใช้งาน"] --> N5["เส้นทางตามความรุนแรง"] --> N6["กล่องจดหมาย Webhook"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[alertmanager.yml · L21–31](../../../infra/alertmanager/alertmanager.yml#L21-L31)

```yaml
# The cause is enough: no messages about its consequences. They still show in Prometheus and Alertmanager.
inhibit_rules:
  # Without a database everything is slow or fails.
  - source_matchers: ['alertname="PostgreSQLDown"', 'server="wallet"']
    target_matchers: ['alertname=~"WalletBackendDown|HighServerErrorRate|HighP95Latency|HikariPoolExhaustion|LedgerReconciliationStale"']
  - source_matchers: ['alertname="PostgreSQLDown"', 'server="notification"']
    target_matchers: ['alertname="NotificationServiceDown"']
  - source_matchers: ['alertname="KafkaBrokerDown"']
    target_matchers: ['alertname=~"Outbox.+|KafkaConsumer.+"']
  - source_matchers: ['alertname="RedisDown"']
    target_matchers: ['alertname=~"RateLimit.+"']
```

เลเบลเซิร์ฟเวอร์แยกฐานข้อมูลกระเป๋าเงินออกจากฐานข้อมูลการแจ้งเตือน `KafkaBrokerDown` สามารถยับยั้งการแจ้งเตือน outbox และ consumer ได้ `RedisDown` สามารถยับยั้งการแจ้งเตือน rate-limit ได้ ตัวจับเหล่านี้บรรยายความสัมพันธ์ที่คาดหวังและไม่พิสูจน์สาเหตุของความล้มเหลวเฉพาะเจาะจง

[alertmanager.yml · L33–41](../../../infra/alertmanager/alertmanager.yml#L33-L41)

```yaml
receivers:
  - name: inbox
    webhook_configs:
      - url: http://alert-inbox:9099/alerts
        send_resolved: true
  - name: inbox-critical
    webhook_configs:
      - url: http://alert-inbox:9099/alerts?page=true
        send_resolved: true
```

ตัวรับทั้งสองใช้กล่องจดหมายแจ้งเตือนในท้องถิ่นที่มี URL ต่างกัน เส้นทางสำคัญเพิ่มธงหน้าเว็บ ทั้งคู่ยอมรับการอัปเดตที่แก้ไขแล้ว ฐานข้อมูลนี้จำลองเส้นทางเพจด้วยกล่องจดหมายเว็บฮุค การแจ้งเตือนที่ทำงานเพียงอย่างเดียวไม่ใช่หลักฐานว่าใครได้รับโทรศัพท์

## วิธีตรวจสอบ

เปรียบเทียบ [กฎการแจ้งเตือนและ Alertmanager](alertmanager.md) กับภาวะยับยั้ง ข้อความกลุ่มอาจรอเวลาจัดส่ง อาการที่ถูกยับยั้งอาจยังคงมองเห็นได้โดยไม่ต้องสร้างการแจ้งเตือนของตัวเอง

---

ก่อนหน้า · [การแจ้งเตือนอัตราการใช้ Error Budget หลายช่วงเวลา](burn-rate.md) · ถัดไป · [คู่มือรับมือการแจ้งเตือนและการตรวจความครบถ้วน](alert-runbooks.md)
