# Dependabot และ npm audit

[English](../../en/concepts/dependency-updates.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การตรวจสอบความปลอดภัย

## ถ้าไลบรารีเปลี่ยนหลังรวมโค้ดแล้ว ระบบจะติดตามอย่างไร?

ฐานข้อมูลจัดตารางการตรวจสอบเวอร์ชันสำหรับ dependencies แยกต่างหาก ส่วน Security workflow ประเมิน dependencies frontend ที่ติดตั้งแล้วเทียบกับคำแนะนำด้านความปลอดภัยที่รู้จัก การอัปเดตเวอร์ชันที่เสนอและการตรวจสอบช่องโหว่ที่ล้มเหลวต้องการการตัดสินใจทบทวนที่แตกต่างกัน

```mermaid
flowchart TD
    N0["การตรวจสอบ Dependabot รายสัปดาห์"] --> N1["การอัปเดตที่เสนอ"] --> N2["ตรวจสอบความเข้ากันได้"]
    N3["ขั้นตอนการทำงานด้านความปลอดภัย"] --> N4["ติดตั้งการพึ่งพา frontend ที่ถูกล็อก"] --> N5["npm audit"] --> N6["ใช้เกณฑ์ความรุนแรง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[dependabot.yml · L1–18](../../../.github/dependabot.yml#L1-L18)

```yaml
version: 2
updates:
  - package-ecosystem: maven
    directory: "/backend"
    schedule:
      interval: weekly
  - package-ecosystem: maven
    directory: "/notification-service"
    schedule:
      interval: weekly
  - package-ecosystem: npm
    directory: "/frontend"
    schedule:
      interval: weekly
  - package-ecosystem: github-actions
    directory: "/"
    schedule:
      interval: weekly
```

การกำหนดค่าครอบคลุม Maven ในแต่ละโปรเจกต์ Java, npm ในส่วน frontend และ GitHub Actions ที่ระดับราก แต่ละระบบนิเวศมีตารางการอัปเดตรายสัปดาห์ ตารางนั้นไม่ได้กำหนดว่าอัปเดตที่เสนอจะเข้ากันได้หรือไม่

[security.yml · L60–64](../../../.github/workflows/security.yml#L60-L64)

```yaml
- name: npm audit (high+)
  working-directory: frontend
  run: |
    npm ci --no-fund --ignore-scripts
    npm audit --audit-level=high
```

งาน frontend ติดตั้งจาก lockfile และตั้งค่า high เป็นเกณฑ์ความล้มเหลวของ npm audit ผลการค้นพบระดับความรุนแรงต่ำกว่ายังสามารถปรากฏในผลลัพธ์ได้เช่นกัน workflow ยังทำงานบน [ตารางเวลารายสัปดาห์](../../../.github/workflows/security.yml#L4-L11) เพราะคำแนะนำอาจเปลี่ยนแปลงระหว่าง commit

## วิธีตรวจสอบ

เมื่อทบทวนการอัปเดต ให้ระบุแอปพลิเคชันใดนำเข้า dependency นั้นและอ่านการทดสอบของแอปพลิเคชันนั้น โปรเจกต์ Maven มี [การตรวจ Dependency ด้วย OWASP Dependency-Check](dependency-check.md) แยกต่างหาก

---

ก่อนหน้า · [การทดสอบ Workflow และกฎแจ้งเตือน](monitoring-tests.md) · ถัดไป · [การสแกน Repository และ Image ด้วย Trivy](trivy.md)
