# Timeout และการเว้นช่วงก่อนส่ง HTTP ซ้ำ

[English](../../en/concepts/http-retries.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การรับมือเมื่อ API ขัดข้อง

## Angular จะส่งคำขอที่ล้มเหลวอีกครั้งเมื่อใด?

ระยะเวลาหมดอายุบอกเบราว์เซอร์ว่าคำตอบช้าเกินไป มันไม่สามารถบอกได้ว่ามีการชำระเงินหรือไม่ ตัวจัดการความยืดหยุ่นตรวจสอบก่อนว่าทำซ้ำคำขอปลอดภัยหรือไม่ แล้วตัดสินใจว่าข้อผิดพลาดเป็นชั่วคราวหรือไม่

```mermaid
flowchart TD
    N0["ความล้มเหลว HTTP"] --> N1["ปลอดภัยที่จะทำซ้ำ"]
    N1 --> N2["ไม่ใช่"] --> N3["นำเสนอข้อผิดพลาด"]
    N1 --> N4["ใช่"] --> N5["ตรวจสอบสถานะและงบประมาณการลองใหม่"]
    N5 --> N6["Eligible"] --> N7["ล่าช้าแล้วลองใหม่"]
    N5 --> N8["Ineligible"] --> N3
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[resilience.interceptor.ts · L77–79](../../../frontend/src/app/core/errors/resilience.interceptor.ts#L77-L79)

```typescript
export function isSafeToRepeat(req: HttpRequest<unknown>): boolean {
  return req.method === 'GET' || req.method === 'HEAD' || req.headers.has('Idempotency-Key');
}
```

GET และ HEAD มีคุณสมบัติครบถ้วน การเขียนต้องการหัวเรื่อง Idempotency-Key ตัวจัดการยังรองรับการถอนการเลือกแบบชัดเจน [ระยะเวลาและงบประมาณการลองใหม่แบบเลือกได้](../../../frontend/src/app/core/errors/resilience.interceptor.ts#L11-L19) คือ 15 วินาทีต่อการพยายามและสูงสุดสองการพยายามเพิ่มเติม

[resilience.interceptor.ts · L82–98](../../../frontend/src/app/core/errors/resilience.interceptor.ts#L82-L98)

```typescript
export function retryDelayMs(err: unknown, retryCount: number): number | null {
  if (!(err instanceof HttpErrorResponse)) {
    return null;
  }
  if (err.status === 503) {
    const retryAfter = parseRetryAfter(err.headers?.get('Retry-After') ?? null);
    if (retryAfter === null || retryAfter > MAX_RETRY_AFTER_SECONDS) {
      return null;
    }
    return Math.max(retryAfter * 1000, BASE_DELAY_MS);
  }
  if (err.status === 0 || err.status === 502 || err.status === 504) {
    // Exponential back-off with jitter so many clients do not retry in lockstep.
    return BASE_DELAY_MS * 2 ** (retryCount - 1) + Math.floor(Math.random() * 100);
  }
  return null;
}
```

503 ต้องการ Retry-After ที่ใช้งานได้ไม่เกินห้าวินาที สถานะ 0, 502 และ 504 ใช้ความล่าช้าที่เพิ่มขึ้นพร้อมความแปรผันสุ่มเล็กน้อยเพื่อให้ลูกค้ากระจายการลองใหม่ของตน 429 ไม่เข้า EITHER สาขา

## วิธีตรวจสอบ

เปรียบเทียบเส้นทาง 503 และ 429 ทั้งคู่อาจมี header delay แต่มีเพียงหนึ่งเดียวที่เข้าข่ายที่นี่ สำหรับผลลัพธ์การโอนที่ไม่แน่นอน ให้ดู [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](idempotency.md) และเก็บคำสั่งเดิมไว้ด้วยกัน

---

ก่อนหน้า · [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](circuit-breaker.md) · ถัดไป · [Problem Details และรหัสคำขอ](problem-details.md)
