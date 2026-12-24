# การเก็บตัวชี้วัดด้วย Prometheus

[English](../../en/concepts/prometheus.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Related · [การค้นหาเป้าหมายของ Prometheus](prometheus-discovery.md)

## เราจะรู้ได้อย่างไรว่างานในคิวหยุดเดิน?

outbox สามารถมีข้อความสดใหม่หลายข้อความหรือข้อความเก่ามากเพียงหนึ่งข้อความ การนับวัดปริมาณ อายุของเหตุการณ์ที่ค้างอยู่เก่าที่สุดวัดความล่าช้า การอ่านทั้งสองช่วยแยกแยะการระเบิดชั่วคราวจากปัญหาถาวร

```mermaid
flowchart TD
    N0["แถวที่ยังไม่เผยแพร่"] --> N1["มาตรวัด Micrometer"] --> N2["จุดปลายทาง Actuator"] --> N3["ตัวอย่าง Prometheus"] --> N4["อนุกรมเวลา"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[OutboxMetrics.java · L32–39](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/OutboxMetrics.java#L32-L39)

```java
private static double oldestPendingAgeSeconds(JdbcClient jdbcClient) {
    Double age = jdbcClient.sql("""
                    SELECT COALESCE(EXTRACT(EPOCH FROM (NOW() - MIN(created_at))), 0)::float8
                    FROM shared.outbox_events
                    WHERE published_at IS NULL
                    """).query(Double.class).single();
    return age == null ? 0 : age;
}
```

คำสั่ง gauge ค้นหาแถวที่ไม่เผยแพร่ที่เก่าที่สุดและลบเวลาสร้างออกจากเวลาปัจจุบัน มันคืนค่าศูนย์สำหรับคิวที่ว่าง แถวที่เผยแพร่แล้วไม่ได้อีกต่อไปมีส่วนร่วม

[prometheus.yml · L25–31](../../../infra/prometheus/prometheus.yml#L25-L31)

```yaml
- job_name: digital-wallet-backend
  metrics_path: /actuator/prometheus
  static_configs:
    # Backend on the host. The instances in docker-compose (--profile app) are found below.
    - targets: ["host.docker.internal:8080"]
      labels:
        environment: local-dev
```

Prometheus ดึงตัวชี้วัดจาก endpoint actuator ของ backend เป้าหมายที่แสดงคือกระบวนการโฮสต์ ไฟล์เดียวกันยังจัดการการค้นพบ Compose ชื่อตัวชี้วัดสำหรับอายุเป็นวินาทีคือ `wallet_outbox_oldest_pending_age_seconds`

## วิธีตรวจสอบ

สำหรับ [การจับการเปลี่ยนแปลงข้อมูลด้วย Debezium](change-data-capture.md) ตรวจสอบ [Logical Replication Slot และ WAL ที่ค้าง](replication-slots.md) เพราะแถว CDC หลบผ่านเซตที่ค้างอยู่ สำหรับผู้เผยแพร่แอปพลิเคชัน ให้เปรียบเทียบ `wallet_outbox_oldest_pending_age_seconds` กับ `wallet_outbox_pending` อนุกรมที่ขาดหายอาจหมายถึงการดึงข้อมูลล้มเหลว ตรวจสอบเป้าหมายก่อนจะตีความแผงที่ว่างเป็นคิวค้างงานเป็นศูนย์

---

ก่อนหน้า · [การส่งข้อมูลสดด้วย Server-Sent Events](sse.md) · ถัดไป · [การรวบรวม Log ด้วย Grafana Alloy](alloy.md)
