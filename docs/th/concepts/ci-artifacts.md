# รายงาน CI และไฟล์สำหรับตรวจสอบข้อผิดพลาด

[English](../../en/concepts/ci-artifacts.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · Continuous integration

## เมื่อตัวรัน CI หยุดไปแล้ว นักพัฒนายังตรวจข้อมูลใดได้บ้าง?

รายงานที่สร้างบน runner ชั่วคราวจะหายไปพร้อมกับไดเรกทอรีทำงาน เว้นแต่ workflow จะเก็บรักษาไว้ กระเป๋าเงินอัปโหลดรายงานที่แตกต่างกันภายใต้เงื่อนไขที่แตกต่างกัน ชื่อ artifact ช่วยในการค้นหาหลักฐานสำหรับการรันเฉพาะ

```mermaid
flowchart TD
    N0["ขั้นตอน PIT ของ Backend"] --> N1["พยายามอัปโหลด PIT เสมอ"]
    N2["ความล้มเหลวของ Browser"] --> N3["อัปโหลดรายงาน Playwright"]
    N4["รายงานความปลอดภัย"] --> N5["พยายามอัปโหลดรายงาน"]
    N1 --> N6["ชิ้นส่วนงานเวิร์กโฟลว์"]
    N3 --> N6
    N5 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[backend-ci.yml · L45–52](../../../.github/workflows/backend-ci.yml#L45-L52)

```yaml
- name: Upload PIT report
  if: always()
  uses: actions/upload-artifact@v4
  with:
    name: pit-report
    path: backend/target/pit-reports
    retention-days: 7
    if-no-files-found: ignore
```

การอัปโหลดรายงาน Mutation จะพยายามทำแม้หลังจากล้มเหลว ไดเรกทอรีที่ขาดหายไปจะถูกเพิกเฉย ดังนั้นขั้นตอนการอัปโหลดเพียงอย่างเดียวจึงไม่สามารถพิสูจน์ได้ว่า PIT ถึงขั้นตอนการเขียนรายงาน

[e2e.yml · L80–86](../../../.github/workflows/e2e.yml#L80-L86)

```yaml
- name: Upload Playwright report
  if: failure()
  uses: actions/upload-artifact@v4
  with:
    name: playwright-report
    path: frontend/playwright-report
    retention-days: 7
```

รายงานเบราว์เซอร์จะอัปโหลดเมื่อล้มเหลว ตัวอย่างทั้งสองขอการเก็บรักษาเจ็ดวัน [การตั้งค่าเบราว์เซอร์](../../../frontend/playwright.config.ts#L6-L12) ยังบันทึก trace บนการลองครั้งที่หนึ่งด้วย การล้มเหลวในการเริ่มต้นสตักก่อนหน้าอาจเกิดขึ้นก่อนที่รายงานเบราว์เซอร์จะมีอยู่

## วิธีตรวจสอบ

มองหา pit-report หรือ playwright-report บนรันที่ตรงกัน สำหรับงานด้านความปลอดภัย ตรวจสอบ [เส้นทางรายงาน Dependency-Check](../../../.github/workflows/security.yml#L97-L105) และ [เส้นทางรายงาน ZAP](../../../.github/workflows/security.yml#L139-L145) Artifact เป็นผลลัพธ์วินิจฉัย ไม่ใช่การเผยแพร่ที่ติดตั้งแล้ว

---

ก่อนหน้า · [งาน Build และแคช Dependency ใน CI](ci-builds.md) · ถัดไป · [สภาพแวดล้อมชั่วคราวและขอบเขตการส่งมอบ](ci-delivery.md)
