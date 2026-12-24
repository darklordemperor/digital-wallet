# การดึงข้อความแปลและตรวจไฟล์ XLIFF

[English](../../en/concepts/translation-workflow.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ภาษาและการแสดงผล

## ข้อความภาษาอังกฤษที่เพิ่มใหม่เข้าสู่แอปภาษาไทยได้อย่างไร?

โปรเจกต์เก็บข้อความแปลภาษาไทยในพจนานุกรมที่คีย์ด้วย ID ข้อความ Angular ดึงข้อความต้นทาง สคริปต์ในคลังรวมหน่วยที่ดึงมาพร้อมกับพจนานุกรมและเขียนไฟล์ XLIFF ภาษาไทยที่การก่อสร้างใช้

```mermaid
flowchart TD
    N0["เครื่องหมายแม่แบบ"] --> N1["Extract messages.xlf"] --> N2["จับคู่ ID ข้อความ"]
    N3["พจนานุกรมไทย"] --> N2 --> N4["กู้คืนตัวแปรแทน"] --> N5["ตรวจสอบรายการที่ขาดหายและเก่า"] --> N6["เขียน Thai XLIFF"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[build-th-xlf.mjs · L21–29](../../../frontend/scripts/build-th-xlf.mjs#L21-L29)

```javascript
// {INTERPOLATION}, {ICU}, {START_TAG_SPAN}… in th.json stand for the source's <x id="…"/> placeholders.
const placeholders = Object.fromEntries(
  [...body.matchAll(/<x id="([^"]+)"[^>]*\/>/g)].map((m) => [m[1], m[0]]),
);
const target = escape(thai).replace(
  /\{([A-Za-z][A-Za-z0-9_]*)\}/g,
  (token, name) => placeholders[name] ?? token,
);
return `<trans-unit id="${id}"${attrs}>${body}</source>\n        <target state="translated">${target}</target>`;
```

ข้อความอาจมีค่าที่แทรกหรือ markup สคริปต์แมปชื่อ placeholder ไปยังองค์ประกอบ XML ต้นทางและวางองค์ประกอบที่สอดคล้องกลับเข้าไปในข้อความที่แปล ผู้แปลสามารถวางค่าในตำแหน่งที่ลำดับคำภาษาไทยต้องการ

[build-th-xlf.mjs · L32–39](../../../frontend/scripts/build-th-xlf.mjs#L32-L39)

```javascript
const stale = Object.keys(dictionary).filter((id) => !ids.has(id));
if (missing.length || stale.length) {
  if (missing.length) console.error(`Missing Thai translations: ${missing.join(', ')}`);
  if (stale.length) console.error(`Entries in th.json no longer used: ${stale.join(', ')}`);
  process.exit(1);
}
writeFileSync('src/locale/messages.th.xlf', output);
console.log(`messages.th.xlf: ${ids.size} messages translated`);
```

สคริปต์ปฏิเสธการแปลที่ขาดหายและรายการพจนานุกรมที่ไม่ตรงกับ ID ที่ดึงมาอีกต่อไป สิ่งนี้ทำให้การลบหรือเปลี่ยนชื่อเครื่องหมายมองเห็นได้ระหว่างการสร้างใหม่ การตรวจสอบ ID ที่ผ่านไม่สามารถรับประกันว่าคำแปลชัดเจน

## วิธีตรวจสอบ

หลังจากเปลี่ยนเครื่องหมาย ให้รัน `npm run i18n:th` ใน `frontend/` และทบทวนการเปลี่ยนแปลงที่สร้าง [นิยามสคริปต์](../../../frontend/package.json#L17) รันการดึงก่อน การก่อสร้างการผลิตปกติใช้ไฟล์การแปลที่มีอยู่

---

ก่อนหน้า · [Angular i18n และการสร้างเว็บแยกภาษา](angular-i18n.md) · ถัดไป · [การเลือกภาษาและรักษาเส้นทาง URL](language-switching.md)
