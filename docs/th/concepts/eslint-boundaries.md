# กฎ ESLint สำหรับสถาปัตยกรรม Angular

[English](../../en/concepts/eslint-boundaries.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · สถาปัตยกรรมและสัญญาข้อมูล

## อะไรป้องกันไม่ให้ Use Case ใน Domain นำเข้า Angular Service?

ส่วนหน้ามีกฎ ESLint แบบกำหนดเองที่ตรวจสอบการพึ่งพาอาศัยกันตามตำแหน่งของไฟล์ต้นฉบับ สามารถปฏิเสธการนำเข้าแม้ TypeScript จะแก้ไขได้และแอปพลิเคชันยังสร้างงานสำเร็จ

```mermaid
flowchart TD
    N0["ไฟล์แหล่ง Angular"] --> N1["จัดหมวดหมู่ชั้น"] --> N2["ตรวจสอบการนำเข้า"]
    N2 --> N3["Allowed"] --> N4["Continue"]
    N2 --> N5["การละเมิดขอบเขต"] --> N6["ข้อผิดพลาด Lint"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[eslint.config.js · L39–46](../../../frontend/eslint.config.js#L39-L46)

```javascript
{
  // Layer boundaries (frontend counterpart of the backend ArchitectureTest): docs/frontend-architecture.md
  files: ['src/app/**/*.ts'],
  plugins: { architecture },
  rules: {
    'architecture/boundaries': 'error',
  },
},
```

การกำหนดค่าเปิดใช้งานปลั๊กอินสถาปัตยกรรมระดับท้องถิ่นบนไฟล์ TypeScript ของแอปพลิเคชัน การตั้งค่าความผิดพลาดทำให้การละเมิดที่รายงานทำให้ขั้นตอนการตรวจสอบ Lint ใน Frontend CI ล้มเหลว

[architecture-boundaries.js · L178–187](../../../frontend/eslint/architecture-boundaries.js#L178-L187)

```javascript
if (!source.value.startsWith('.')) {
  if (from.layer === 'domain' && !isSpec && source.value.startsWith('@angular/')) {
    context.report({
      node: source,
      messageId: 'domainFramework',
      data: { pkg: source.value },
    });
  }
  return;
}
```

สำหรับการนำเข้าที่ไม่ใช่แบบสัมพัทธ์ กฎจะตรวจจับแพ็กเกจ Angular ภายในไฟล์โดเมนแบบผลิตโดยเฉพาะ Specs มีโควตาแยกต่างหาก การนำเข้าแบบสัมพัทธ์ปฏิบัติตามชั้นและฟีเจอร์ของกฎในตำแหน่งอื่นของไฟล์

## วิธีตรวจสอบ

รัน `npm run lint` จาก `frontend/` เปรียบเทียบกรณีการใช้งานโดเมนกับการลงทะเบียนใน [injection.ts](../../../frontend/src/app/injection.ts) การเชื่อมต่อผู้ให้บริการเฉพาะเฟรมเวิร์กควรอยู่ในรากองค์ประกอบ

---

ก่อนหน้า · [การทดสอบขอบเขตความเป็นเจ้าของตาราง](table-ownership.md) · ถัดไป · [การตรวจสอบ OpenAPI Snapshot และสัญญา TypeScript](openapi-tests.md)
