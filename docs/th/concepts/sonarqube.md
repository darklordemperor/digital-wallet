# SonarQube Cloud และเกณฑ์คุณภาพ

[English](../../en/concepts/sonarqube.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · คุณภาพและความครอบคลุมของชุดทดสอบ

## ส่งผลวิเคราะห์สำเร็จแปลว่าผ่านเกณฑ์คุณภาพแล้วหรือยัง?

งานเตรียมแหล่งที่มาคลาสที่คอมไพล์และหลักฐานครอบคลุมสำหรับ SonarQube Cloud บริการประเมินการวิเคราะห์เทียบกับเงื่อนไขที่กำหนดไว้ การทำงานของเวิร์กโฟลว์ความสมบูรณ์ของการวิเคราะห์และสิทธิ์ในการรวมเป็นคำตัดสินที่แยกจากกัน

```mermaid
flowchart TD
    N0["เหตุการณ์ที่มีสิทธิ์"] --> N1["ตรวจสอบตัวแปรในตัวเก็บข้อมูล"]
    N1 --> N2["การตั้งค่าที่ขาดหายไป"] --> N3["งานถูกข้าม"]
    N1 --> N4["Configured"] --> N5["สร้างและรวบรวมรายงาน"] --> N6["ส่งการวิเคราะห์"] --> N7["ประตูคุณภาพบนคลาวด์"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[sonar.yml · L3–16](../../../.github/workflows/sonar.yml#L3-L16)

```yaml
on:
  push:
    branches: [main]
  pull_request:
    types: [opened, synchronize, reopened]

jobs:
  sonar:
    runs-on: ubuntu-latest
    if: ${{ vars.SONAR_PROJECT_KEY != '' && vars.SONAR_ORGANIZATION != '' }}
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0
```

workflow ทำงานเมื่อมีการ push เข้า main หรือเกิดเหตุการณ์ pull request ตามที่ระบุ งานนี้ต้องใช้ตัวแปรของโปรเจกต์และองค์กร หากงานถูกข้าม เราจะไม่มีผลตรวจจากงานนี้ให้ใช้สรุปคุณภาพของโค้ด

[sonar.yml · L40–53](../../../.github/workflows/sonar.yml#L40-L53)

```yaml
- name: Test frontend and generate LCOV report
  working-directory: frontend
  run: |
    npm ci --ignore-scripts
    npm run test:coverage

- name: SonarQube Cloud Scan
  uses: SonarSource/sonarqube-scan-action@v5
  env:
    SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}
  with:
    args: >
      -Dsonar.projectKey=${{ vars.SONAR_PROJECT_KEY }}
      -Dsonar.organization=${{ vars.SONAR_ORGANIZATION }}
```

หลังจากสร้าง Java ทั้งสองครั้ง งานจะสร้างรายงาน coverage ของ frontend และเรียกใช้ action scan พร้อมการตั้งค่าของ repository [คุณสมบัติของโครงการ](../../../sonar-project.properties#L7-L16) ระบุขอบเขตแหล่งที่มาและไฟล์ coverage งานเวิร์กโฟลว์ไม่ได้รอที่ gate อย่างชัดเจนหรือตั้งค่าเกณฑ์

## วิธีตรวจสอบ

สำหรับการเปลี่ยนแปลงเฉพาะ ให้เปรียบเทียบ revision กับผลการวิเคราะห์และตรวจสอบเงื่อนไขของ gate แต่ละตัว ไฟล์เวิร์กโฟลว์เพียงอย่างเดียวไม่สามารถบอกผลลัพธ์ปัจจุบันหรือว่ากฎสาขาของ repository ต้องการผลลัพธ์นั้นหรือไม่

---

ก่อนหน้า · [การทดสอบคุณภาพชุดทดสอบด้วย PIT](mutation-testing.md) · ถัดไป · [ขีดจำกัดขนาดไฟล์ของ Angular Production Build](bundle-budgets.md)
