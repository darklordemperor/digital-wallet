# การรับ SSE พร้อมยืนยันตัวตนในเบราว์เซอร์

[English](../../en/concepts/angular-stream-client.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · HTTP และการจัดการข้อผิดพลาด

## ทำไมกล่องแจ้งเตือนแบบสดจึงจัดการ Token เอง?

ไคลเอนต์การแจ้งเตือนอ่านสตรีมเหตุการณ์ระยะยาวผ่านเบราว์เซอร์ fetch API Interceptors ของ HttpClient ของ Angular ไม่ได้ห่อหุ้มคำขอนี้ บริการจัดหาหัว Bearer ของตัวเอง จัดการการต่ออายุและถอดรหัสไบต์ที่เข้ามา

```mermaid
flowchart TD
    N0["เปิดสตรีม"] --> N1["รับโทเค็น"] --> N2["ดึงสตรีมเหตุการณ์"]
    N2 --> N3["401"] --> N4["รีเฟรชและเชื่อมต่อใหม่"]
    N2 --> N5["อ่านไบต์"] --> N6["บัฟเฟอร์เหตุการณ์ที่ไม่สมบูรณ์"] --> N7["จัดการบล็อกที่สมบูรณ์"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[notification-stream.service.ts · L46–67](../../../frontend/src/app/core/notifications/notification-stream.service.ts#L46-L67)

```typescript
this.abortController = new AbortController();
try {
  const token =
    this.auth.accessToken() ?? (await firstValueFrom(this.auth.refresh())).accessToken;
  if (!this.active) {
    return;
  }
  const response = await fetch('/api/v1/notifications/stream', {
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'text/event-stream',
    },
    signal: this.abortController.signal,
  });

  if (response.status === 401) {
    // This is not an HttpClient call, so nothing else renews an expired token.
    await firstValueFrom(this.auth.refresh());
  }
  if (!response.ok || !response.body) {
    this.scheduleReconnect();
    return;
```

บริการได้รับโทเค็นจากหน่วยความจำหรือรอการรีเฟรช ตรวจสอบว่าสตรีมยังต้องการอยู่ก่อนเปิดคำขอ 401 กระตุ้นการต่ออายุและการตอบสนองที่ไม่สำเร็จกำหนดการเชื่อมต่ออีกครั้ง

[notification-stream.service.ts · L70–84](../../../frontend/src/app/core/notifications/notification-stream.service.ts#L70-L84)

```typescript
const reader = response.body.getReader();
const decoder = new TextDecoder();
let buffer = '';

while (this.active) {
  const { done, value } = await reader.read();
  if (done) {
    break;
  }
  buffer += decoder.decode(value, { stream: true });
  const blocks = buffer.split('\n\n');
  buffer = blocks.pop() ?? '';
  for (const block of blocks) {
    this.handleSseBlock(block);
  }
```

การอ่านเครือข่ายอาจมีเหตุการณ์ครึ่งหนึ่งหรือหลายเหตุการณ์ที่สมบูรณ์ ตัวถอดรหัสเพิ่มข้อความไปยังบัฟเฟอร์ แยกบล็อกที่สมบูรณ์บนบรรทัดว่างและเก็บส่วนที่ไม่สมบูรณ์สุดท้ายสำหรับการอ่านถัดไป

## วิธีตรวจสอบ

ตรวจสอบ [ตัวจับเวลา reconnect](../../../frontend/src/app/core/notifications/notification-stream.service.ts#L118-L125) และ [วงจรชีวิต Component และการคืนทรัพยากร](lifecycle.md) หากกล่องจดหมายที่เก็บไว้ถูกต้องแต่ข้อความสดล่าช้า ให้ตรวจสอบ [การส่ง SSE ผ่าน nginx](nginx-streaming.md) ด้วย

---

ก่อนหน้า · [การแปลงข้อผิดพลาด HTTP ด้วย Either](either.md) · ถัดไป · [การรับมือเมื่อโหลดไฟล์หน้าเว็บไม่สำเร็จ](chunk-recovery.md)
