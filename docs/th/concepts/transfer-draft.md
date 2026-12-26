# การเก็บแบบร่างโอนเงินในหน่วยความจำ

[English](../../en/concepts/transfer-draft.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · ฟอร์มและการสื่อสารระหว่าง Component

## แบบร่างการโอนยังอยู่ไหมเมื่อเปลี่ยนหน้าหรือรีเฟรชเบราว์เซอร์?

ส่วนประกอบการโอนอาจหายไปขณะที่ลูกค้าตรวจสอบกล่องจดหมายจำลอง บริการที่รากให้รักษาคำแนะนำที่รอดำเนินการไว้ในหน่วยความจำตลอดการเปลี่ยนเส้นทางเหล่านั้น การโหลดเอกสารใหม่จะเริ่มแอปพลิเคชัน Angular ใหม่และสูญเสียสำเนาในหน่วยความจำนั้น

```mermaid
flowchart TD
    N0["ยืนยันการชำระเงิน"] --> N1["บันทึกไว้ในหน่วยความจำ"] --> N2["เข้าไปเยี่ยมกล่องจดหมาย"] --> N3["กลับไปโอน"]
    N3 --> N4["ภายในห้านาที"] --> N5["กู้คืนร่าง"]
    N3 --> N6["Expired"] --> N7["ทิ้งร่าง"]
    N8["Logout"] --> N9["ล้างร่าง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[transfer-session.service.ts · L23–41](../../../frontend/src/app/features/transfer/data-access/transfer-session.service.ts#L23-L41)

```typescript
const PENDING_TTL_MS = 5 * 60 * 1000;

@Injectable({ providedIn: 'root' })
export class TransferSessionService {
  private pending: PendingTransfer | null = null;
  private savedAt = 0;

  constructor() {
    // Cleared on logout without core importing this feature.
    inject(SessionCleanupService).register(() => this.clear());
  }

  save(state: PendingTransfer): void {
    this.pending = {
      ...state,
      recipient: { ...state.recipient },
    };
    this.savedAt = Date.now();
  }
```

บริการบันทึกร่างและเวลาบันทึกไว้ โดยคัดลอกวัตถุผู้รับและลงทะเบียน callback ทำความสะอาดกับบริการเซสชัน ซึ่งช่วยให้ตรรกะออกจากระบบหลักเคลียร์ข้อมูลฟีเจอร์โดยไม่ต้องนำเข้าฟีเจอร์การโอน

[transfer-session.service.ts · L43–52](../../../frontend/src/app/features/transfer/data-access/transfer-session.service.ts#L43-L52)

```typescript
get(): PendingTransfer | null {
  if (!this.pending) {
    return null;
  }
  if (Date.now() - this.savedAt > PENDING_TTL_MS) {
    this.pending = null;
    return null;
  }
  return this.pending;
}
```

ตัว getter ตรวจสอบอายุเมื่อผู้เรียกขอร่าง โดยบังคับขีดจำกัดห้านาทีในการเข้าถึง ส่วนการท้าทายอนุมัติของเซิร์ฟเวอร์มีอายุแยกต่างหากและยังคงเป็นอำนาจสูงสุด

## วิธีตรวจสอบ

ปฏิบัติตาม [การทำความสะอาดการออกจากระบบ](../../../frontend/src/app/core/auth/auth.service.ts#L189-L195) เปรียบเทียบการกลับทาง Angular navigation กับ [การเลือกภาษาและรักษาเส้นทาง URL](language-switching.md) ซึ่งโหลดเอกสารใหม่

---

ก่อนหน้า · [การเปลี่ยนค่าและกู้คืนฟอร์มโดยไม่ส่ง Event](form-events.md) · ถัดไป · [Signal Input, Output และการผูกข้อมูลสองทาง](component-bindings.md)
