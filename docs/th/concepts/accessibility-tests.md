# การตรวจการเข้าถึงอัตโนมัติด้วย axe

[English](../../en/concepts/accessibility-tests.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบบนเบราว์เซอร์และประสิทธิภาพ

## ทำไมหน้าจอที่ทำงานได้จึงยังใช้งานยากสำหรับผู้ใช้บางกลุ่ม?

การคลิกที่สำเร็จไม่ได้บอกเราว่าตัวควบคุมมีชื่อที่ใช้งานได้หรือไม่ หรือว่าแบบฟอร์มเข้าใจได้กับเทคโนโลยีช่วยเหลือหรือไม่ โครงการรัน axe บนหน้าจอที่เรนเดอร์แล้วและจัดหมวดหมู่ผลการค้นหาตามผลกระทบ

```mermaid
flowchart TD
    N0["Playwright เข้าถึงหน้าจอ"] --> N1["รันการตรวจสอบ axe ที่เลือก"] --> N2["จำแนกผลกระทบ"]
    N2 --> N3["ร้ายแรงหรือวิกฤต"] --> N4["ทำให้การทดสอบล้มเหลว"]
    N2 --> N5["น้อยหรือปานกลาง"] --> N6["บันทึกสำหรับการทบทวน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[accessibility.spec.ts · L11–12](../../../frontend/e2e/accessibility.spec.ts#L11-L12)

```typescript
const WCAG_TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'];
const BLOCKING = new Set(['serious', 'critical']);
```

แท็กเหล่านี้เลือกกฎที่เกี่ยวข้องกับระดับ A และ AA ของ WCAG 2.0 และ 2.1 ชุดการบล็อกกำหนดว่าผลกระทบที่รายงานใดบ้างที่ล้มเหลวในการตรวจสอบอัตโนมัติของโครงการนี้

[accessibility.spec.ts · L15–24](../../../frontend/e2e/accessibility.spec.ts#L15-L24)

```typescript
async function expectAccessible(page: Page, screen: string): Promise<void> {
  const results = await new AxeBuilder({ page }).withTags(WCAG_TAGS).analyze();
  const blocking = results.violations.filter((v) => BLOCKING.has(v.impact ?? ''));
  const nonBlocking = results.violations.filter((v) => !BLOCKING.has(v.impact ?? ''));
  if (nonBlocking.length > 0) {
    console.log(
      `[a11y] ${screen}: ${nonBlocking.length} minor/moderate finding(s): ` +
        nonBlocking.map((v) => `${v.id} (${v.nodes.length})`).join(', '),
    );
  }
```

ตัวช่วยสแกนหน้าเว็บในสถานะปัจจุบันและแยกผลการค้นหา [การยืนยันสุดท้าย](../../../frontend/e2e/accessibility.spec.ts#L35-L38) คาดหวังรายการบล็อกที่ว่างเปล่า ไดอะล็อกที่ไม่ได้เยี่ยมชมหรือหน้าจอจัดการแบบมีเงื่อนไขอาจไม่ได้รับการสแกน

## วิธีตรวจสอบ

อ่าน [ข้อกำหนดเบื้องต้นของ admin](../../../frontend/e2e/accessibility.spec.ts#L4-L10) ตรวจสอบการนำทางด้วยคีย์บอร์ดโฟกัสหลังจากไดอะล็อกปิดและการประกาศของหน้าจออ่านที่มีความหมายด้วยตนเอง การผ่านตรวจสอบอัตโนมัติเพียงอย่างเดียวไม่สามารถกำหนดการเข้าถึงที่สมบูรณ์ได้

---

ก่อนหน้า · [การทดสอบบนเบราว์เซอร์ด้วย Playwright](playwright.md) · ถัดไป · [การทดสอบโหลดด้วย k6](k6.md)
