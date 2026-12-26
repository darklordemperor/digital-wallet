# การตรวจ Startup, Readiness และ Liveness

[English](../../en/concepts/health-checks.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · Docker และการดูแลระบบขณะทำงาน

## ทำไมแอปที่กำลังทำงานจึงอาจยังไม่พร้อมรับคำขอ?

กระบวนการ Java อาจมีชีวิตอยู่ในขณะที่ PostgreSQL ไม่พร้อมใช้งาน Liveness อธิบายแอปพลิเคชันที่กำลังทำงาน Readiness อธิบายว่าสามารถรับ traffic ได้หรือไม่ Compose ยังใช้การพึ่งพาการเริ่มต้นก่อนจะเปิดตัวบริการบางตัว

```mermaid
flowchart TD
    N0["กระบวนการทำงาน"] --> N1["การตรวจสอบความมีชีวิต"]
    N0 --> N2["สถานะความพร้อมใช้งาน"] --> N3["การตรวจสอบความพร้อมใช้งาน"]
    N4["สุขภาพฐานข้อมูล"] --> N3 --> N5["สถานะสุขภาพ Docker"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L106–120](../../../backend/src/main/resources/application.yml#L106-L120)

```yaml
show-details: never
# Kubernetes-style probes. Orchestration (Docker HEALTHCHECK) uses readiness, which deliberately leaves
# Redis out: rate limiting fails open / degrades without it, so a Redis outage must not take the API down.
# /actuator/health (all indicators) and the "dependencies" group still show Redis for operators.
probes:
  enabled: true
# "redis" only exists with REDIS_HEALTH_ENABLED=true (RATE_LIMIT_STORE=redis); without it the group is just db.
validate-group-membership: false
group:
  liveness:
    include: livenessState
  readiness:
    include: readinessState,db
  dependencies:
    include: db,redis
```

Backend จัดกลุ่มสถานะ readiness และสุขภาพฐานข้อมูลเข้าด้วยกัน Redis สามารถเสื่อมสภาพเป็นตัวจำกัดท้องถิ่นและถูกยกเว้นจาก readiness กลุ่มสุขภาพการพึ่งพาที่กว้างขึ้นช่วยให้เจ้าหน้าที่เห็นความแตกต่าง

[Dockerfile · L31–36](../../../backend/Dockerfile#L31-L36)

```dockerfile
USER wallet
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=10s --timeout=5s --start-period=40s --retries=6 \
    CMD wget -qO- http://localhost:8080/actuator/health/readiness | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

Docker ตรวจสอบ endpoint readiness และมองหาสถานะ UP มีระยะเวลาการเริ่มต้นและการตั้งค่า retry การตรวจสอบสุขภาพนี้รายงานสถานะ ไม่มีการนำไปใช้การเริ่มต้นใหม่แบบเต็มหรือนโยบายการกำหนดเส้นทางคำขอ

## วิธีตรวจสอบ

เปรียบเทียบ [การประกอบ dependencies ครั้งแรก](../../../docker-compose.yml#L164-L170) กับกลุ่มสถานะสุขภาพที่กำลังทำงาน Redis ต้องกลายเป็นสถานะพร้อมใช้งานสำหรับการเริ่มต้น Compose ครั้งแรก แม้การหยุดทำงานของ Redis ในภายหลังจะไม่จำเป็นต้องทำให้ backend ไม่พร้อมใช้งาน

---

ก่อนหน้า · [Docker Volume และการแยกข้อมูลฐานข้อมูล](docker-volumes.md) · ถัดไป · [การอัปเดตทีละชุดและการหยุดระบบอย่างปลอดภัย](rolling-updates.md)
