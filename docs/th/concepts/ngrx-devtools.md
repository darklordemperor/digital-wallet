# NgRx DevTools และการปกปิดข้อมูลใน State

[English](../../en/concepts/ngrx-devtools.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · RxJS และสถานะแบบ Reactive

## เมื่อเปิดเครื่องมือตรวจ State ของกระเป๋าเงินจะเห็นข้อมูลอะไรบ้าง?

Store DevTools สามารถบันทึกประวัติการเปลี่ยนสถานะและ actions ได้ โหลด wallet อาจรวมถึงชื่อ ที่อยู่อีเมล และยอดเงิน แอปพลิเคชันจะกำหนดการผสานรวมเฉพาะสำหรับการพัฒนาและซ่อนฟิลด์ที่เลือกก่อนส่ง snapshot ไปยังเครื่องมือ

```mermaid
flowchart TD
    N0["NgRx store"] --> N1["โหมดการพัฒนา"] --> N2["ตัวทำความสะอาดสถานะ"] --> N3["ประวัติ DevTools"]
    N4["การกระทำที่ส่งออกไปแล้ว"] --> N5["ตัวทำความสะอาดการกระทำ"] --> N3
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[app.config.ts · L47–56](../../../frontend/src/app/app.config.ts#L47-L56)

```typescript
// DevTools only in development, with personal data masked. The production build replaces ngDevMode with
// false, so it also leaves the DevTools code out of the bundle; isDevMode() would keep it.
ngDevMode
  ? provideStoreDevtools({
      maxAge: 25,
      connectInZone: true,
      stateSanitizer: maskWalletState,
      actionSanitizer: maskWalletAction,
    })
  : [],
```

ผู้ให้บริการลงทะเบียนเฉพาะในโหมด development และเก็บประวัติสูงสุด 25 รายการผ่าน maxAge สถานะและ action snapshot มี sanitizer แยกกันเพราะทั้งคู่อาจบรรจุ wallet object

[devtools-sanitizers.ts · L6–21](../../../frontend/src/app/core/state/wallet/devtools-sanitizers.ts#L6-L21)

```typescript
function maskWallet(wallet: Masked | null | undefined): Masked | null {
  return wallet ? { ...wallet, email: '***', fullName: '***', balance: '***' } : null;
}

export function maskWalletState(state: unknown): unknown {
  const s = state as { wallet?: { wallet?: Masked | null } } | null;
  if (!s?.wallet) {
    return state;
  }
  return { ...s, wallet: { ...s.wallet, wallet: maskWallet(s.wallet.wallet) } };
}

export function maskWalletAction(action: Action): Action {
  const a = action as Action & { wallet?: Masked };
  return a.wallet ? ({ ...a, wallet: maskWallet(a.wallet) } as Action) : action;
}
```

Sanitizer คืนค่าแบบ shallow copy โดยแทนที่ฟิลด์ wallet ที่เลือกด้วยเครื่องหมายดอกจัน โค้ดที่ใช้สถานะเดิมยังคงแสดงยอดเงินจริงได้ การซ่อนเป้าหมายที่เส้นทาง wallet ที่แสดงไว้ข้างต้น โดยไม่ครอบคลุมทุกฟิลด์ในแอปพลิเคชัน

## วิธีตรวจสอบ

ตรวจสอบ sanitizer ทุกครั้งที่มี action ใหม่ที่บรรจุข้อมูลส่วนตัว ตรวจสอบทั้ง action payload และสถานะผลลัพธ์ การตอบรับเครือข่ายเบราว์เซอร์ บันทึกแอปพลิเคชัน และเครื่องมืออื่นมีกฎการมองเห็นแยกกัน

---

ก่อนหน้า · [การทดสอบ RxJS ด้วย Marble และเวลาจำลอง](marble-tests.md) · ถัดไป · [Angular i18n และการสร้างเว็บแยกภาษา](angular-i18n.md)
