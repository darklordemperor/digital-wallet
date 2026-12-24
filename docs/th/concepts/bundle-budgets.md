# ขีดจำกัดขนาดไฟล์ของ Angular Production Build

[English](../../en/concepts/bundle-budgets.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · คุณภาพและความครอบคลุมของชุดทดสอบ

## ฟีเจอร์ที่ทำงานถูกต้องอาจทำให้แอปมีขนาดใหญ่เกินไปได้ไหม?

การสร้าง production มีขีดจำกัดขนาดที่ชัดเจน คำเตือนจะแจ้งเตือนการเติบโตเพื่อตรวจสอบ การข้ามขีดจำกัดข้อผิดพลาดจะทำให้การสร้างล้มเหลว สิ่งนี้ให้สัญญาณแก่ผู้ตรวจสอบเมื่อการเปลี่ยนแปลงทำให้การดาวน์โหลดเริ่มต้นหรือ stylesheet ของส่วนประกอบใหญ่ขึ้น

```mermaid
flowchart TD
    N0["การสร้างแบบผลิต"] --> N1["วัดผลลัพธ์"]
    N1 --> N2["บันเดิลเริ่มต้น"] --> N3["เปรียบเทียบงบประมาณเริ่มต้น"]
    N1 --> N4["สไตล์ของส่วนประกอบ"] --> N5["เปรียบเทียบงบประมาณสไตล์"]
    N3 --> N6["เตือนหรือล้มเหลว"]
    N5 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[angular.json · L45–56](../../../frontend/angular.json#L45-L56)

```json
"budgets": [
  {
    "type": "initial",
    "maximumWarning": "500kB",
    "maximumError": "1MB"
  },
  {
    "type": "anyComponentStyle",
    "maximumWarning": "4kB",
    "maximumError": "8kB"
  }
],
```

ผลลัพธ์เริ่มต้นมีคำเตือน 500 kB และงบประมาณข้อผิดพลาด 1 MB ส่วนประกอบสไตล์แต่ละส่วนมีขีดจำกัด 4 kB และ 8 kB หมวดหมู่ทั้งสองชี้ไปยังสถานที่ต่างกันเพื่อตรวจสอบ

[frontend-ci.yml · L41–48](../../../.github/workflows/frontend-ci.yml#L41-L48)

```yaml
- name: API contract (generated types up to date + models compatible)
  run: npm run api:check

- name: Run unit tests
  run: npm test -- --watch=false

- name: Build production bundle
  run: npm run build
```

การสร้าง CI ของส่วน Frontend ดำเนินการหลังจากตรวจสอบความเข้ากันได้ของ API และการทดสอบหน่วยแล้ว การที่ผ่านการตรวจสอบเบื้องต้นเหล่านี้ไม่ได้ยืนยันว่าผลลัพธ์ในสภาพแวดล้อมการผลิตจะสอดคล้องกับงบประมาณที่กำหนดไว้

## วิธีตรวจสอบ

รันคำสั่ง `npm run build` ใน `frontend/` ตรวจสอบว่างบประมาณใดสร้างข้อความขึ้นมาก่อนจะทำการเปลี่ยนการนำเข้าหรือสไตล์ งบประมาณขนาด Bundle ไม่ได้วัดว่า Angular ใช้เวลานานเท่าใดในการเรนเดอร์รายการธุรกรรม

---

ก่อนหน้า · [SonarQube Cloud และเกณฑ์คุณภาพ](sonarqube.md) · ถัดไป · [GitHub Actions และการกรองตามเส้นทางไฟล์](github-actions.md)
