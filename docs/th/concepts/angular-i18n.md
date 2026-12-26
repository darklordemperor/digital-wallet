# Angular i18n และการสร้างเว็บแยกภาษา

[English](../../en/concepts/angular-i18n.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ภาษาและการแสดงผล

## ทำไมแอปภาษาไทยและภาษาอังกฤษจึงเปิดผ่านเส้นทางต่างกัน?

การสร้างผลผลิตไฟล์แอปพลิเคชันที่แปลภาษา ภาษาอังกฤษให้บริการจากราก ไทยอยู่ภายใต้ /th/ Angular ใช้ตัวระบุข้อความเพื่อเชื่อมโยงเทมเพลตที่ระบุไว้กับข้อความที่แปล ดังนั้นทั้งสองเวอร์ชันจึงแบ่งปันตรรกะแอปพลิเคชันเดียวกัน

```mermaid
flowchart TD
    N0["แม่แบบภาษาอังกฤษที่ระบุไว้"] --> N1["แยกข้อความ"] --> N2["การแปลภาษาไทย"] --> N3["การสร้างแบบแปลภาษา"]
    N3 --> N4["ภาษาอังกฤษที่ราก"]
    N3 --> N5["Thai under /th/"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[angular.json · L120–131](../../../frontend/angular.json#L120-L131)

```json
"i18n": {
  "sourceLocale": {
    "code": "en-US",
    "subPath": ""
  },
  "locales": {
    "th": {
      "translation": "src/locale/messages.th.xlf",
      "subPath": "th"
    }
  }
}
```

การกำหนดค่า locale ตั้งชื่อ en-US เป็นแหล่งที่มาและระบุไฟล์ XLIFF ไทย [การตั้งค่า production](../../../frontend/angular.json#L57-L59) เปิดใช้งานการแปลภาษาและถือว่าคำแปลที่ขาดหายไปเป็นข้อผิดพลาด

[messages.th.xlf · L1757–1761](../../../frontend/src/locale/messages.th.xlf#L1757-L1761)

```xml
<trans-unit id="login.enter-a-valid-email-address" datatype="html">
  <source> Enter a valid email address. </source>
  <target state="translated">กรุณากรอกอีเมลให้ถูกต้อง</target>
  <context-group purpose="location">
    <context context-type="sourcefile">src/app/features/auth/forgot-password.component.ts</context>
```

หน่วยแปลจับคู่ข้อความตรวจสอบอีเมลต้นฉบับกับเป้าหมายภาษาไทย ตัวระบุของหน่วยตรงกับ [เทมเพลตการเข้าสู่ระบบ](../../../frontend/src/app/features/auth/login.component.ts#L150-L154) เงื่อนไขการตัดสินใจว่าจะแสดงข้อความหรือไม่เหมือนกันในทั้งสองเวอร์ชัน

## วิธีตรวจสอบ

เปรียบเทียบ /auth/login และ /th/auth/login บนหน้าเว็บ nginx ที่สร้างแล้ว ส่งแบบฟอร์มว่างในภาษาแต่ละภาษา เบราว์เซอร์ควรแสดงข้อความตรวจสอบที่แปลแล้ว และภาษาของเอกสารต้องตรงกับเวอร์ชันที่เลือก

---

ก่อนหน้า · [NgRx DevTools และการปกปิดข้อมูลใน State](ngrx-devtools.md) · ถัดไป · [การดึงข้อความแปลและตรวจไฟล์ XLIFF](translation-workflow.md)
