# Docker Volume และการแยกข้อมูลฐานข้อมูล

[English](../../en/concepts/docker-volumes.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · Docker และการดูแลระบบขณะทำงาน

## เมื่อเปลี่ยนคอนเทนเนอร์ของแอป ข้อมูลกระเป๋าเงินจะหายไหม?

PostgreSQL เก็บไฟล์ไว้ภายนอกคอนเทนเนอร์ Java Compose ติดตั้ง volumes ที่ตั้งชื่อแยกต่างหากให้กับคอนเทนเนอร์ PostgreSQL ทั้งสอง การนำกลับมาใช้ volume เดียวกันจะรักษาข้อมูลไว้ตลอดการแทนที่คอนเทนเนอร์ การสำรองข้อมูลอิสระยังคงจำเป็นหาก volume นั้นเสียหายหรือถูกลบออก

```mermaid
flowchart TD
    N0["ฐานข้อมูลกระเป๋าเงิน"] --> N1["postgres_data"]
    N2["ฐานข้อมูลการแจ้งเตือน"] --> N3["notification_postgres_data"]
    N4["ภาชนะฐานข้อมูลกระเป๋าเงินใหม่"] --> N1
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[docker-compose.yml · L9–17](../../../docker-compose.yml#L9-L17)

```yaml
ports:
  - "5439:5432"
volumes:
  - postgres_data:/var/lib/postgresql
healthcheck:
  test: ["CMD-SHELL", "pg_isready -U wallet -d wallet"]
  interval: 5s
  timeout: 5s
  retries: 10
```

โฮสต์เข้าถึงฐานข้อมูลกระเป๋าเงินบนพอร์ต 5439 Volume ติดต่อกับไดเรกทอรีพ่อแม่ของ PostgreSQL 18 คำสั่งความพร้อมใช้งานตรวจสอบว่า PostgreSQL รับการเชื่อมต่อหรือไม่ มันไม่ได้ตรวจสอบยอดคงเหลือหรือการโยกย้าย

[docker-compose.yml · L27–35](../../../docker-compose.yml#L27-L35)

```yaml
ports:
  - "${NOTIFICATION_DB_PORT:-5441}:5432"
volumes:
  - notification_postgres_data:/var/lib/postgresql
healthcheck:
  test: ["CMD-SHELL", "pg_isready -U notification -d notification"]
  interval: 5s
  timeout: 5s
  retries: 10
```

ฐานข้อมูลการแจ้งเตือนรับฟังบนพอร์ตภายในเดียวกันแต่ใช้การผูกโฮสต์ที่ต่างกัน โดยค่าเริ่มต้นคือ 5441 ปริมาณข้อมูล (volume) ของมันแยกอิสระ การกู้คืนปริมาณข้อมูลแรกจึงไม่กู้คืนปริมาณข้อมูลที่สอง

## วิธีตรวจสอบ

ใช้ `docker compose config --volumes` เพื่อตรวจสอบชื่อที่ประกาศไว้ [การทำความสะอาด E2E](../../../.github/workflows/e2e.yml#L92-L94) จะลบปริมาณข้อมูลแบบใช้แล้วทิ้งออก ให้แยกการทำความสะอาดนั้นออกจากฐานข้อมูลการพัฒนา ดู [การสำรองข้อมูลแบบ Logical ด้วย pg_dump](logical-backups.md) สำหรับสำเนาแบบพกพา

---

ก่อนหน้า · [โปรไฟล์และไฟล์เสริมของ Docker Compose](compose-profiles.md) · ถัดไป · [การตรวจ Startup, Readiness และ Liveness](health-checks.md)
