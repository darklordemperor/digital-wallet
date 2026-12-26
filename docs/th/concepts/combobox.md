# การค้นหาอัตโนมัติที่รองรับคีย์บอร์ด

[English](../../en/concepts/combobox.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การปรับหน้าจอและการเข้าถึง

## มะลิเลือกผู้รับเงินโดยไม่ใช้เมาส์ได้อย่างไร?

การค้นหาผู้รับรักษาโฟกัสแป้นพิมพ์ไว้ในอินพุตขณะบอกลำดับที่ใช้งานอยู่ มันเชื่อมโยงอินพุตกับรายการและให้แต่ละตัวเลือกมี ID การจัดการแป้นพิมพ์และคุณลักษณะการเข้าถึงต้องอธิบายผลลัพธ์ที่เน้นเดียวกัน

```mermaid
flowchart TD
    N0["โฟกัสอินพุต"] --> N1["ปุ่มลูกศร"] --> N2["Active result ID"]
    N2 --> N3["บริบท Screen reader"]
    N2 --> N4["Enter"] --> N5["ส่งสัญญาณการเลือก"]
    N6["Escape"] --> N7["ปิดรายการ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[recipient-autocomplete.component.ts · L38–47](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L38-L47)

```typescript
[id]="inputId"
type="text"
role="combobox"
autocomplete="off"
aria-autocomplete="list"
[attr.aria-expanded]="open()"
[attr.aria-controls]="listId"
[attr.aria-activedescendant]="activeId()"
[formControl]="query"
(keydown)="onKeydown($event)"
```

combobox รายงานว่าขยายหรือไม่และรายการที่ควบคุมอะไร Descendant ที่ใช้งานชี้ไปที่ตัวเลือกที่เน้น [เทมเพลตรายการ](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L91-L105) มอบหมาย ID ที่ตรงกันและทำเครื่องหมายตำแหน่งที่เลือก

[recipient-autocomplete.component.ts · L186–197](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L186-L197)

```typescript
    case 'Enter':
      if (this.open() && this.active() >= 0) {
        event.preventDefault();
        this.choose(this.items()[this.active()]);
      }
      break;
    case 'Escape':
      this.dismissed.set(true);
      this.active.set(-1);
      break;
  }
}
```

Enter เลือกเฉพาะเมื่อรายการเปิดและมีผลลัพธ์ที่เน้น Escape ซ่อนรายการและล้างตำแหน่งที่ใช้งาน [ตัวจัดการลูกศร](../../../frontend/src/app/shared/recipient/recipient-autocomplete.component.ts#L170-L185) ย้ายผ่านตัวเลือกที่มีอยู่

## วิธีตรวจสอบ

ลองพิมพ์การค้นหา กด Down แล้วกด Enter ทำซ้ำด้วย Escape ตรวจสอบว่าคำค้นหาใหม่รีเซ็ตการเน้นและโฟกัสยังคงคาดเดาได้ อัตโนมัติ [การตรวจการเข้าถึงอัตโนมัติด้วย axe](accessibility-tests.md) ครอบคลุมเพียงส่วนหนึ่งของพฤติกรรมนี้

---

ก่อนหน้า · [เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล](template-control-flow.md) · ถัดไป · [การเริ่ม Spring Boot และค้นหา Component](spring-boot.md)
