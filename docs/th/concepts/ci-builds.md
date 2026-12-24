# งาน Build และแคช Dependency ใน CI

[English](../../en/concepts/ci-builds.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · Continuous integration

## ทำไมจึงแยกงานตรวจ Backend กับ Frontend ออกจากกัน?

แอปพลิเคชันใช้ toolchains ที่ต่างกัน แต่ละงานเตรียม runtime และ dependencies ที่จำเป็นสำหรับการสร้างของตัวเอง การนำแพ็กเกจที่ดาวน์โหลดมาใหม่ใช้ลดเวลาการตั้งค่าโดยไม่ต้องนำผลการทดสอบก่อนหน้ากลับมาใช้

```mermaid
flowchart TD
    N0["Checkout"] --> N1["JDK 21 และ Maven cache"] --> N2["Java verify"]
    N0 --> N3["Node 24 และ npm cache"] --> N4["ติดตั้งใหม่แบบสะอาด"] --> N5["การตรวจสอบและการสร้าง Frontend"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[backend-ci.yml · L28–33](../../../.github/workflows/backend-ci.yml#L28-L33)

```yaml
- name: Set up JDK 21
  uses: actions/setup-java@v4
  with:
    distribution: temurin
    java-version: "21"
    cache: maven
```

งาน Java ขอ Temurin 21 และแคช Maven จากนั้นจึงรัน wrapper ของ repository เพื่อการจัดรูปแบบ การทดสอบ และรายงาน [การแจ้งเตือน CI](../../../.github/workflows/notification-ci.yml#L35-L39) รันการตรวจสอบของตัวเองแยกจากแอปพลิเคชัน

[frontend-ci.yml · L26–34](../../../.github/workflows/frontend-ci.yml#L26-L34)

```yaml
- name: Set up Node.js
  uses: actions/setup-node@v4
  with:
    node-version: "24"
    cache: npm
    cache-dependency-path: frontend/package-lock.json

- name: Install dependencies
  run: npm ci --ignore-scripts
```

งาน Node ใช้ lockfile ของ frontend เพื่อระบุแคชการพึ่งพา ยังคงรัน npm ci พร้อมสคริปต์วงจรชีวิตปิดระหว่างการติดตั้ง workflow เรียกใช้ [การตรวจสอบคุณภาพและการสร้าง](../../../.github/workflows/frontend-ci.yml#L36-L48) ตามมาอย่างชัดเจน

## วิธีตรวจสอบ

เมื่อแก้ไขปัญหา ให้แยกความล้มเหลวของการติดตั้งการพึ่งพาออกจากข้อผิดพลาดของ assertion การ hit cache บ่งชี้เพียงว่าข้อมูลใน cache ถูกกู้คืน ไม่สามารถแทนที่ lockfile, compiler หรือการรัน test ได้

---

ก่อนหน้า · [GitHub Actions และการกรองตามเส้นทางไฟล์](github-actions.md) · ถัดไป · [รายงาน CI และไฟล์สำหรับตรวจสอบข้อผิดพลาด](ci-artifacts.md)
