# การเลือกภาษาและรักษาเส้นทาง URL

[English](../../en/concepts/language-switching.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ภาษาและการแสดงผล

## เมื่อเปลี่ยนภาษา ใบเสร็จที่เปิดอยู่จะยังเป็นรายการเดิมไหม?

ตัวสลับภาษาโหลดแอปอื่นที่เส้นทางเทียบเท่า รหัสใบเสร็จเป็นส่วนหนึ่งของเส้นทาง ดังนั้นแอปใหม่จึงสามารถขอใบเสร็จอีกครั้ง สถานะหน้าในหน่วยความจำ พารามิเตอร์การสอบถาม และส่วน URL มีอายุการใช้งานต่างกัน

```mermaid
flowchart TD
    N0["เส้นทางปัจจุบัน"] --> N1["อ่านชื่อเส้นทาง"] --> N2["ลบคำนำภาษาไทยที่มีอยู่"] --> N3["นำคำนำที่เลือกไปใช้"] --> N4["โหลดการก่อสร้างอื่น"]
    N5["ความชอบที่จำไว้"] --> N6["ตรวจสอบการเริ่มต้น"] --> N7["ยันต์มากที่สุดหนึ่งครั้งพร้อมที่เก็บเซสชัน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[locale.service.ts · L17–25](../../../frontend/src/app/core/i18n/locale.service.ts#L17-L25)

```typescript
private readonly win = inject(BROWSER_WINDOW);
readonly current: AppLanguage = inject(LOCALE_ID).toLowerCase().startsWith('th') ? 'th' : 'en';

switchTo(language: AppLanguage): void {
  this.remember(language);
  if (language !== this.current) {
    this.win?.location.assign(this.urlFor(language));
  }
}
```

บริการระบุภาษาที่ใช้งานจาก LOCALE_ID และจดจำภาษาที่เลือก ภาษาที่ต่างกันทำให้เกิดการนำทางเอกสารทั้งหมด การแก้ไขที่ไม่บันทึกที่เก็บไว้ในหน่วยความจำส่วนประกอบอาจหายไป

[locale.service.ts · L28–42](../../../frontend/src/app/core/i18n/locale.service.ts#L28-L42)

```typescript
restorePreference(): void {
  const preferred = this.read();
  const session = this.sessionStorage();
  if (!preferred || preferred === this.current || session?.getItem(REDIRECT_GUARD)) {
    return;
  }
  session?.setItem(REDIRECT_GUARD, '1');
  this.win?.location.replace(this.urlFor(preferred));
}

urlFor(language: AppLanguage): string {
  const path = this.win?.location.pathname ?? '/';
  const route = path.replace(/^\/th(?=\/|$)/, '') || '/';
  return language === 'th' ? `/th${route === '/' ? '/' : route}` : route;
}
```

การตรวจสอบการเริ่มต้นเปรียบเทียบความชอบที่จดจำไว้กับแอปปัจจุบัน ธงใน session-storage ป้องกันการเปลี่ยนเส้นทางเริ่มต้นซ้ำ การสร้าง URL จาก pathname รักษาเส้นทางใบเสร็จและละเว้นสตริงการสอบถามและส่วน

## วิธีตรวจสอบ

อ่าน [การทดสอบพื้นที่](../../../frontend/src/app/core/i18n/locale.service.spec.ts#L21-L38) ตัวอย่างเช่น /th/history กลายเป็น /history เปรียบเทียบ [การทดสอบเบราว์เซอร์ใบเสร็จ](../../../frontend/e2e/i18n.spec.ts#L126-L136) กับ [การเก็บแบบร่างโอนเงินในหน่วยความจำ](transfer-draft.md) ก่อนสมมติว่าสถานะทั้งหมดรอดการเปลี่ยนภาษา

---

ก่อนหน้า · [การดึงข้อความแปลและตรวจไฟล์ XLIFF](translation-workflow.md) · ถัดไป · [การสร้าง Pipe สำหรับแสดงจำนวนเงินบาท](currency-pipe.md)
