# เมนูที่ปรับตามหน้าจอด้วย Tailwind

[English](../../en/concepts/responsive-layout.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การปรับหน้าจอและการเข้าถึง

## ทำไมเมนูอยู่ด้านบนบนคอมพิวเตอร์ แต่อยู่ด้านล่างบนมือถือ?

ชีลล์ประกาศภูมิภาคนำทางสองแห่ง คลาสจุดตัดของ Tailwind เลือกว่าอันไหนมองเห็นได้ ตัวเราเตอร์และบัญชีที่ใช้งานยังคงเหมือนเดิมเมื่อมุมมองเปลี่ยนไป ไม่มีแอปพลิเคชันมือถือแยกต่างหากเกี่ยวข้อง

```mermaid
flowchart TD
    N0["เปลือกแอปพลิเคชันที่แบ่งปันกัน"] --> N1["Viewport ต่ำกว่า md"] --> N2["การนำทางด้านล่าง"]
    N0 --> N3["Viewport ที่ md หรือกว้างขึ้น"] --> N4["การนำทางในหัว"]
    N2 --> N5["ลูกข่าย outlet เดียวกัน"]
    N4 --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[app-shell.component.ts · L56–61](../../../frontend/src/app/layout/app-shell.component.ts#L56-L61)

```typescript
<!-- Desktop & Tablet Navigation (>= md) -->
<nav
  class="hidden md:flex items-center gap-1"
  aria-label="Main navigation"
  i18n-aria-label="@@app-shell.main-navigation"
>
```

การนำทางที่หัวเริ่มต้นซ่อนอยู่และสลับเป็นเลย์เอาต์ flex ที่จุดตัดกลาง ชื่อที่เข้าถึงได้ระบุว่าเป็นการนำทางหลัก เทมเพลตใช้การตรวจสอบบทบาทภายในพื้นที่นำทาง

[app-shell.component.ts · L266–271](../../../frontend/src/app/layout/app-shell.component.ts#L266-L271)

```typescript
<!-- Mobile Bottom Navigation (< md) -->
<nav
  aria-label="Mobile navigation"
  i18n-aria-label="@@app-shell.mobile-navigation"
  class="md:hidden fixed bottom-0 inset-x-0 z-30 bg-white/95 backdrop-blur-md border-t border-slate-200 shadow-[0_-4px_16px_rgba(15,23,42,0.06)] pb-[env(safe-area-inset-bottom)]"
>
```

ภูมิภาคมือถือใช้กฎการมองเห็นแบบผกผัน มันยังคงยึดติดกับด้านล่างและรวมถึงส่วนขอบปลอดภัยของอุปกรณ์ [เนื้อหาหลัก](../../../frontend/src/app/layout/app-shell.component.ts#L227-L231) ใช้การเพิ่มพื้นที่ด้านล่างเพิ่มเติมบนหน้าจอเล็กเพื่อให้ควบคุมยังคงเข้าถึงได้เหนือการนำทาง

## วิธีตรวจสอบ

ปรับขนาดข้ามจุดตัดขณะยังคงอยู่ในเส้นทางเดียวกัน ตรวจสอบลิงก์ที่มองเห็นได้ โฟกัสคีย์บอร์ด และรายการสุดท้ายบนหน้าที่ยาว ดู [การทดสอบการนำทางบนมือถือ](../../../frontend/e2e/wallet-phase1.spec.ts#L129-L135) สำหรับคำยืนยันเรื่องส่วนเกิน

---

ก่อนหน้า · [การสร้าง Pipe สำหรับแสดงจำนวนเงินบาท](currency-pipe.md) · ถัดไป · [ตารางและการ์ดประวัติธุรกรรมตามขนาดหน้าจอ](responsive-history.md)
