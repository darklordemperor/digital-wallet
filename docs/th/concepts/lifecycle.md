# วงจรชีวิต Component และการคืนทรัพยากร

[English](../../en/concepts/lifecycle.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเริ่มระบบและกำหนดเส้นทางใน Angular

## ควรปิดการเชื่อมต่อรับแจ้งเตือนเมื่อใด?

เปลือกแอปพลิเคชันที่ลงชื่อเข้าใช้จะอยู่รอดผ่านหลายการเปลี่ยนหน้า เป็นเจ้าของตามธรรมชาติสำหรับการเชื่อมต่อที่ควรคงอยู่ตลอดการเปลี่ยนหน้าเหล่านั้น เมื่อเปลือกออกจากรูปหน้าจอ บริการต้องหยุดงานปัจจุบันและพยายามเชื่อมต่อใหม่ในอนาคต

```mermaid
flowchart TD
    N0["สร้างเชลล์"] --> N1["เซสชันลูกค้า"] --> N2["เปิดสตรีม"] --> N3["นำทางระหว่างลูกหลาน"] --> N4["รักษาสตรีม"]
    N5["ทำลายเชลล์"] --> N6["ยกเลิกตัวจับเวลา"] --> N7["ยกเลิกสตรีม"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[app-shell.component.ts · L441–449](../../../frontend/src/app/layout/app-shell.component.ts#L441-L449)

```typescript
ngOnInit(): void {
  if (!this.auth.isAdmin()) {
    this.notifications.connect();
  }
}

ngOnDestroy(): void {
  this.notifications.disconnect();
}
```

Angular เรียก ngOnInit เมื่อเปลือกถูกสร้าง เปลือกเชื่อมต่อสำหรับเซสชันลูกค้าและข้ามการเชื่อมต่อสำหรับผู้ดูแลระบบ หุ้ก ngOnDestroy ของเปลือกจะตัดการเชื่อมต่อบริการเมื่อ Angular ลบเปลือก

[notification-stream.service.ts · L17–33](../../../frontend/src/app/core/notifications/notification-stream.service.ts#L17-L33)

```typescript
connect(): void {
  if (this.active || typeof fetch === 'undefined') {
    return;
  }
  this.active = true;
  void this.openStream();
}

disconnect(): void {
  this.active = false;
  if (this.reconnectTimer) {
    clearTimeout(this.reconnectTimer);
    this.reconnectTimer = null;
  }
  this.abortController?.abort();
  this.abortController = null;
}
```

บริการป้องกันต่อต่อเชื่อมซ้ำ การตัดการเชื่อมต่อทำเครื่องหมายบริการว่าไม่ใช้งาน ล้างการเชื่อมต่อใหม่ที่กำหนดเวลาไว้ และยกเลิกคำขอปัจจุบัน การปิดเฉพาะคำขออาจทำให้พร้อมใช้งานพร้อมเปิดการเชื่อมต่อใหม่

## วิธีตรวจสอบ

เปรียบเทียบอายุของเปลือกกับ [การรับ SSE พร้อมยืนยันตัวตนในเบราว์เซอร์](angular-stream-client.md) ทดสอบการออกจากพื้นที่ที่ตรวจสอบสิทธิ์ขณะมีการเชื่อมต่อใหม่รออยู่และขณะสตรีมทำงาน

---

ก่อนหน้า · [Dependency Injection ระดับเส้นทาง](route-providers.md) · ถัดไป · [Reactive Forms และการกำหนดชนิดข้อมูล](reactive-forms.md)
