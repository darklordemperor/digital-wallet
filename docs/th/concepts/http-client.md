# การส่งพารามิเตอร์ผ่าน HttpClient

[English](../../en/concepts/http-client.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเรียกข้อมูลผ่าน HTTP ใน Angular

## Angular ขอรายชื่อผู้รับที่บันทึกไว้ตามเงื่อนไขอย่างไร?

การค้นหาแบบ autocomplete ค้นหาผู้รับที่บันทึกไว้ของลูกค้าที่ลงชื่อเข้าใช้เอง Angular สร้างพารามิเตอร์การสอบถามจากข้อความ ขนาดหน้า และตัวเลือกการเลือกธนาคาร (ถ้ามี) การค้นหาครั้งนี้มีวัตถุประสงค์ต่างจากการแก้ไขผู้รับสำหรับการชำระเงิน

```mermaid
flowchart TD
    N0["ค้นหาข้อความและธนาคาร"] --> N1["สร้าง HttpParams"] --> N2["ผู้รับที่บันทึกแล้ว GET"] --> N3["คำตอบแบบพิมพ์"]
    N4["ผู้รับการชำระเงิน"] --> N5["ค้นหา POST"] --> N6["ตัวอย่างผู้รับ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[recipient-api.service.ts · L32–39](../../../frontend/src/app/core/api/recipient-api.service.ts#L32-L39)

```typescript
/** Autocomplete over the caller's own saved recipients (never a system-wide lookup). */
searchSaved(query: string, bankCode: string, limit = 8): Observable<SavedRecipient[]> {
  let params = new HttpParams().set('q', query).set('limit', String(limit));
  if (bankCode) {
    params = params.set('bankCode', bankCode);
  }
  return this.http.get<SavedRecipient[]>('/api/v1/recipients/saved', { params });
}
```

HttpParams เป็นค่าคงที่ (immutable) ตัวกรองธนาคารต้องมอบคืนอินสแตนซ์ที่รับกลับมาให้กับ params อีกครั้ง หากไม่มีการมอบคืนดังกล่าว คำขอที่จะออกจะยังคงมีเฉพาะข้อความค้นหาและขีดจำกัดเดิม

[recipient-api.service.ts · L24–30](../../../frontend/src/app/core/api/recipient-api.service.ts#L24-L30)

```typescript
lookup(recipient: RecipientInput): Observable<RecipientPreview> {
  return this.http.post<RecipientPreview>('/api/v1/recipients/lookup', clean(recipient));
}

listSaved(): Observable<SavedRecipient[]> {
  return this.http.get<SavedRecipient[]>('/api/v1/recipients/saved');
}
```

การค้นหาส่งตัวแปรที่เป็นโครงสร้างไปยัง endpoint แยกต่างหาก รายการผู้รับที่บันทึกไว้แบบธรรมดาใช้ GET โดยไม่มีพารามิเตอร์การค้นหา ประเภทการตอบกลับของ Angular อธิบายรูปร่างที่คาดหวังในเวลาคอมไพล์ ไม่มีการตรวจสอบข้อมูลที่ไม่คาดคิดจากเซิร์ฟเวอร์ในเวลาทำงาน

## วิธีตรวจสอบ

ตรวจสอบการค้นหาผู้รับที่บันทึกไว้ทั้งที่มีและไม่มีธนาคารที่เลือก เปรียบเทียบ URL ที่ขอด้วย [RxJS Observable กับการค้นหาผู้รับเงิน](rxjs.md) การเปลี่ยนธนาคารควรเปลี่ยนการสอบถามแม้ข้อความจะไม่เปลี่ยนแปลง

---

ก่อนหน้า · [การควบคุมโครงสร้างหน้าจอด้วย Directive และ Effect](role-directive.md) · ถัดไป · [การแชร์ผล HTTP ด้วย shareReplay](observable-sharing.md)
