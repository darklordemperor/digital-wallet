# Standalone Component และการเริ่ม Angular

[English](../../en/concepts/angular-bootstrap.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#angular-frontend) · [สารบัญ](../concepts.md#angular-frontend) · การเริ่มระบบและกำหนดเส้นทางใน Angular

## ก่อนหน้าจอแรกของกระเป๋าเงินปรากฏ มีอะไรทำงานบ้าง?

เบราว์เซอร์โหลด Angular build สำหรับภาษาที่เลือก จุดเริ่มต้นเริ่มคอมโพเนนต์รากพร้อมชุดผู้ให้บริการแอปพลิเคชันหนึ่งชุด คอมโพเนนต์แบบแยกเดี่ยวประกาศการพึ่งพาเทมเพลตที่จำเป็นโดยตรงในนำเข้าของมัน

```mermaid
flowchart TD
    N0["เบราว์เซอร์โหลดหลัก"] --> N1["bootstrapApplication"]
    N2["การกำหนดค่าแอปพลิเคชัน"] --> N1 --> N3["แอปหลัก"]
    N3 --> N4["ปากทางออก Router"]
    N3 --> N5["โฮสต์ Toast"]
    N3 --> N6["คำเตือนเมื่อไม่ใช้งาน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[main.ts · L1–5](../../../frontend/src/main.ts#L1-L5)

```typescript
import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';

bootstrapApplication(App, appConfig).catch((err) => console.error(err));
```

จุดเริ่มต้นส่ง App และ appConfig เข้าด้วยกัน [application providers](../../../frontend/src/app/app.config.ts#L28-L45) ลงทะเบียนการกำหนดเส้นทาง HTTP บริการโดเมน และ NgRx ตัวเริ่มต้นยังตรวจสอบภาษาที่จดจำไว้ระหว่างการเริ่มต้น

[app.ts · L6–13](../../../frontend/src/app/app.ts#L6-L13)

```typescript
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ToastHostComponent, IdleWarningComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {}
```

คอมโพเนนต์รากนำเข้า router outlet, toast host และ idle warning [template](../../../frontend/src/app/app.html#L1-L3) ของมันวางพวกมันเคียงข้างกัน การเปลี่ยนเส้นทางสามารถแทนที่หน้าเพจที่ใช้งานในขณะที่โฮสต์ข้อความทั่วโลกยังคงติดตั้งอยู่

## วิธีตรวจสอบ

ติดตามข้อผิดพลาดการเข้าสู่ระบบจาก [การรายงานข้อผิดพลาด HTTP และปัญหาเครือข่าย](http-errors.md) ไปยัง toast host หน้าจอสามารถใช้โฮสต์ร่วมกันโดยไม่ต้องประกาศอีกอันในแต่ละฟีเจอร์

---

ก่อนหน้า · [การกู้คืนข้อมูลตามจุดเวลา](pitr.md) · ถัดไป · [เส้นทางซ้อนและ Router Outlet](angular-routing.md)
