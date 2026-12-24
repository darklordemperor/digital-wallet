# การสร้าง Pipe สำหรับแสดงจำนวนเงินบาท

[English](../../en/concepts/currency-pipe.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ภาษาและการแสดงผล

## ทำไมระบบแสดงทศนิยมสองตำแหน่งแม้จำนวนเงินจะลงตัวเป็นบาท?

ท่อแสดงผลให้เทมเพลตมีวิธีหนึ่งในการเรนเดอร์จำนวนบาท มันรับค่าที่ API ส่งคืนและส่งไปยังฟังก์ชันจัดรูปแบบ ข้อความที่ลูกค้าเห็นควรไม่เคยนำกลับมาใช้ใหม่เป็นจำนวนที่ส่งไปยังเซิร์ฟเวอร์

```mermaid
flowchart TD
    N0["จำนวนและโหมดแสดงผล"] --> N1["ท่อ THB"]
    N2["ภาษาท้องถิ่นที่ใช้งานอยู่"] --> N1 --> N3["ตัวจัดรูปแบบตัวเลขที่แคชไว้"] --> N4["ข้อความแสดงผล"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[thb-currency.pipe.ts · L9–16](../../../frontend/src/app/shared/money/thb-currency.pipe.ts#L9-L16)

```typescript
@Pipe({ name: 'thbCurrency' })
export class ThbCurrencyPipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(value: number | string | null | undefined, display: ThbDisplay = 'code'): string {
    return formatThb(value, { display, locale: this.locale });
  }
}
```

ท่อรับ locale Angular ปัจจุบันจากการฉีดการพึ่งพา เทมเพลตสามารถขอโค้ด THB ทั่วไปหรือสัญลักษณ์ การเก็บตัวเลือกการแสดงผลนั้นอยู่นอกโมเดลข้อมูลทำให้หน้าจอต่างกันนำจำนวนเดียวกันกลับมาใช้ใหม่ได้

[thb-format.ts · L21–33](../../../frontend/src/app/shared/money/thb-format.ts#L21-L33)

```typescript
function formatter(locale: string, symbol: boolean): Intl.NumberFormat {
  const key = `${locale}|${symbol}`;
  let nf = formatters.get(key);
  if (!nf) {
    nf = new Intl.NumberFormat(locale, {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
      ...(symbol ? { style: 'currency', currency: 'THB', currencyDisplay: 'narrowSymbol' } : {}),
    });
    formatters.set(key, nf);
  }
  return nf;
}
```

ตัวช่วยเก็บแคช Intl.NumberFormat objects ตาม locale และโหมดสัญลักษณ์ โหมดทั้งคู่ใช้ทศนิยมสองหลัก [การแปลงค่า](../../../frontend/src/app/shared/money/thb-format.ts#L35-L59) ตรวจสอบค่าเข้าที่ผิดและเก็บสตริงทศนิยมไว้ผ่านการจัดรูปแบบ

## วิธีตรวจสอบ

เปรียบกฎการแสดงผลนี้กับ [จำนวนเงินทศนิยมและข้อกำหนดของ PostgreSQL](money.md) ค่าที่จัดรูปแบบอาจดูถูกต้องแม้การคำนวณเดิมจะผิด ทดสอบค่าเข้าที่ขาดและสตริงทศนิยมรวมถึงตัวเลขธรรมดา

---

ก่อนหน้า · [การเลือกภาษาและรักษาเส้นทาง URL](language-switching.md) · ถัดไป · [เมนูที่ปรับตามหน้าจอด้วย Tailwind](responsive-layout.md)
