# การค้นหาเป้าหมายของ Prometheus

[English](../../en/concepts/prometheus-discovery.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · ตัวชี้วัดและแดชบอร์ด

## ระบบติดตามผลค้นพบ Backend อินสแตนซ์ที่สองได้อย่างไร?

Prometheus ต้องการที่อยู่สำหรับแต่ละกระบวนการที่วัด การตั้งค่าท้องถิ่นครอบคลุมนักพัฒนาที่รัน Java บนโฮสต์และคอนเทนเนอร์เบื้องหลังหนึ่งหรือมากกว่า เป้าหมายคือที่อยู่สำหรับสคราป แม้ไม่มีอะไรรับฟังที่นั่น

```mermaid
flowchart TD
    N0["ที่อยู่โฮสต์"] --> N1["งานการขูดข้อมูลหลังบ้าน"]
    N2["DNS ของ Docker"] --> N3["ที่อยู่คอนเทนเนอร์"] --> N1
    N1 --> N4["ตัวอย่างสตรีมหนึ่งตัวอย่างต่อเป้าหมาย"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[prometheus.yml · L24–31](../../../infra/prometheus/prometheus.yml#L24-L31)

```yaml
scrape_configs:
  - job_name: digital-wallet-backend
    metrics_path: /actuator/prometheus
    static_configs:
      # Backend on the host. The instances in docker-compose (--profile app) are found below.
      - targets: ["host.docker.internal:8080"]
        labels:
          environment: local-dev
```

ที่อยู่แบบคงที่ใช้สะพานโฮสต์และพอร์ต 8080 ตัวสคราปอ่านจุดปลายทาง Actuator Prometheus และติดป้ายเป้าหมายโฮสต์ `local-dev` นักพัฒนาที่รันเฉพาะสแต็กคอนเทนเนอร์สามารถเห็นเป้าหมายโฮสต์ที่ลงและคอนเทนเนอร์ที่แข็งแรง

[prometheus.yml · L32–42](../../../infra/prometheus/prometheus.yml#L32-L42)

```yaml
# One target per running instance.
dns_sd_configs:
  - names: ["backend"]
    type: A
    port: 8080
    refresh_interval: 15s
relabel_configs:
  - source_labels: [__meta_dns_name]
    regex: backend
    target_label: environment
    replacement: docker
```

ส่วน DNS discovery อัปเดตที่อยู่ Backend ทุก 15 วินาที แต่ละที่อยู่เป็น target แยกกัน ผู้ดูแลจึงตรวจทีละ instance ได้แม้ nginx จะกระจายคำขอของลูกค้าไปหลาย instance

## วิธีตรวจสอบ

เปิดมุมมอง Targets และเปรียบเทียบป้าย instance และ environment ก่อนตีความศูนย์ในเมตริก `up` ตรวจสอบ [งานแจ้งเตือน](../../../infra/prometheus/prometheus.yml#L43-L53) ที่ตรงกันสำหรับพอร์ตแยก

---

ก่อนหน้า · [Gauge และความสดใหม่ของข้อมูล](metric-gauges.md) · ถัดไป · [Exporter สำหรับระบบโครงสร้างพื้นฐาน](prometheus-exporters.md)
