# GitHub Actions และการกรองตามเส้นทางไฟล์

[English](../../en/concepts/github-actions.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · Continuous integration

## เมื่อเปิด Pull Request ระบบจะตรวจอะไรบ้าง?

ฐานข้อมูลแยกงานออกเป็นเวิร์กโฟลว์หกส่วน การเปลี่ยนแปลงในคลาส Java ส่วนประกอบเบราว์เซอร์หรือโครงสร้างเหตุการณ์ร่วมกันอาจต้องการการตรวจสอบที่แตกต่างกัน แต่ละเวิร์กโฟลว์ตัดสินใจอย่างอิสระว่าเหตุการณ์และเส้นทางที่เปลี่ยนแปลงตรงกันหรือไม่

```mermaid
flowchart TD
    N0["ดึงคำขอ"] --> N1["ประเมินตัวกรองเส้นทาง"]
    N1 --> N2["เบื้องหลังหรือการแจ้งเตือน CI"]
    N1 --> N3["CI ด้านหน้า"]
    N1 --> N4["ประกอบ E2E"]
    N0 --> N5["ขั้นตอนการทำงานด้านความปลอดภัย"]
    N0 --> N6["งาน Sonar แบบมีเงื่อนไข"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[backend-ci.yml · L3–17](../../../.github/workflows/backend-ci.yml#L3-L17)

```yaml
on:
  push:
    # Long-lived branches without a pull request are checked too.
    branches: [main, "refactor/**"]
    paths:
      - "backend/**"
      - "docs/openapi.json"
      - "docs/events/**"
      - ".github/workflows/backend-ci.yml"
  pull_request:
    paths:
      - "backend/**"
      - "docs/openapi.json"
      - "docs/events/**"
      - ".github/workflows/backend-ci.yml"
```

การตรวจสอบ CI ของ Backend จะตรวจสอบการ push ที่ตรงกับ main และ refactor branches รวมถึง pull requests ที่ตรงกัน การเปลี่ยนแปลงภายใต้ docs/events จะกระตุ้น [การแจ้งเตือน CI](../../../.github/workflows/notification-ci.yml#L4-L17) ด้วย ทำให้ทั้งสองฝ่ายสามารถทดสอบสัญญาข้อความได้

[e2e.yml · L9–25](../../../.github/workflows/e2e.yml#L9-L25)

```yaml
    paths:
      - "backend/**"
      - "notification-service/**"
      - "frontend/**"
      - "docker-compose.yml"
      - ".github/workflows/e2e.yml"
  pull_request:
    paths:
      - "backend/**"
      - "notification-service/**"
      - "frontend/**"
      - "docker-compose.yml"
      - ".github/workflows/e2e.yml"

concurrency:
  group: e2e-${{ github.ref }}
  cancel-in-progress: true
```

รายการเส้นทาง E2E ครอบคลุมทั้งสามไดเรกทอรีของแอปพลิเคชัน Compose และ workflow ของมันเอง การรันใหม่สำหรับ ref เดียวกันจะยกเลิกการรันเก่า Security ใช้ [กลุ่มแยกสำหรับเหตุการณ์และ ref](../../../.github/workflows/security.yml#L16-L19) ดังนั้นการ push จึงไม่ยกเลิกการตรวจสอบรายสัปดาห์

## วิธีตรวจสอบ

สำหรับ pull request ที่เปลี่ยนแปลงเฉพาะหน้า concept หน้าเหล่านี้ที่กรองด้วย path อาจขาดหายไป [Security](../../../.github/workflows/security.yml#L4-L11) ยังคงรับ pull request และ [Sonar](../../../.github/workflows/sonar.yml#L3-L12) มีเงื่อนไขของตัวเอง การรันที่ขาดหายไปและการรันที่ผ่านกันมีความหมายต่างกัน

---

ก่อนหน้า · [ขีดจำกัดขนาดไฟล์ของ Angular Production Build](bundle-budgets.md) · ถัดไป · [งาน Build และแคช Dependency ใน CI](ci-builds.md)
