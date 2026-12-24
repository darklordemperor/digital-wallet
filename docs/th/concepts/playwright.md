# การทดสอบบนเบราว์เซอร์ด้วย Playwright

[English](../../en/concepts/playwright.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบบนเบราว์เซอร์และประสิทธิภาพ

## ลูกค้าเปิดและใช้งานแดชบอร์ดบนหน้าจอแคบได้จริงไหม?

การทดสอบส่วนประกอบสามารถตรวจสอบค่าในขณะที่การวางยังคงผลักดันการควบคุมสำคัญออกนอกหน้าจอ Playwright ทำงานเบราว์เซอร์ต่อต้านแอปพลิเคชัน งาน CI มุ่งเป้าไปที่ส่วนหน้า Compose ที่พอร์ต 8088 ผ่านพร็อกซีเดียวกันที่ใช้สำหรับคำขอ API

```mermaid
flowchart TD
    N0["Playwright"] --> N1["Chromium"] --> N2["ตัวแทนหน้างาน"] --> N3["บริการแอปพลิเคชัน"]
    N1 --> N4["ตรวจสอบการนำทางและการจัดวาง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[playwright.config.ts · L3–19](../../../frontend/playwright.config.ts#L3-L19)

```typescript
export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 2 : 0,
  reporter: 'html',
  use: {
    baseURL: process.env['PLAYWRIGHT_BASE_URL'] ?? 'http://localhost:4200',
    trace: 'on-first-retry',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
});
```

โปรเจกต์ที่กำหนดใช้ Chromium พอร์ตเริ่มต้นในท้องถิ่นคือ 4200 เว้นแต่จะทับซ้อน CI อนุญาตการลองสองครั้งและเก็บร่องรอยในการลองครั้งแรก การลองสามารถเปิดเผยปัญหาเรื่องเวลา ดังนั้นตรวจสอบความล้มเหลวครั้งแรกแม้ว่าความพยายามในภายหลังจะผ่าน

[wallet-phase1.spec.ts · L129–136](../../../frontend/e2e/wallet-phase1.spec.ts#L129-L136)

```typescript
  await expect(page).toHaveURL(/\/dashboard$/);
  await expect(page.getByRole('navigation', { name: /mobile navigation/i })).toBeVisible();

  const hasHorizontalOverflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
  );
  expect(hasHorizontalOverflow).toBe(false);
});
```

สถานการณ์มือถือรอแดชบอร์ด ค้นหาการนำทางโดยบทบาทที่เข้าถึงได้และเปรียบเทียบความกว้างของเอกสารกับความกว้างของมุมมอง เอกสารที่กว้างกว่าจะทำให้ต้องเลื่อนแนวนอน

## วิธีตรวจสอบ

ตรวจสอบ [งานไหลแบบ E2E](../../../.github/workflows/e2e.yml#L28-L32) ก่อนสร้างสถานการณ์ความล้มเหลวซ้ำ จาก `frontend/`, `npm run e2e` คาดหวังแอปพลิเคชันที่ทำงานและสร้างข้อมูลการทดสอบ ใช้สภาพแวดล้อมการทดสอบแบบใช้แล้วทิ้ง

---

ก่อนหน้า · [การทดสอบด้วย Angular TestBed และ Vitest](vitest.md) · ถัดไป · [การตรวจการเข้าถึงอัตโนมัติด้วย axe](accessibility-tests.md)
