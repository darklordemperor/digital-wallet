# การตรวจสอบ OpenAPI Snapshot และสัญญา TypeScript

[English](../../en/concepts/openapi-tests.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · สถาปัตยกรรมและสัญญาข้อมูล

## จะตรวจพบการเปลี่ยนชื่อฟิลด์ API ก่อนเบราว์เซอร์พบข้อผิดพลาดได้อย่างไร?

โครงการเก็บคำอธิบาย API ที่ผ่านการทบทวนสำหรับทั้งแอปพลิเคชัน Spring Java tests เปรียบเทียบคำอธิบายที่สร้างกับ snapshots นั้น Angular check จากนั้นตรวจสอบ types ที่สร้างและการตรวจสอบความเข้ากันได้ของ type ของโครงการ

```mermaid
flowchart TD
    N0["จุดสิ้นสุด Spring"] --> N1["OpenAPI ที่สร้างแล้ว"] --> N2["เปรียบเทียบสแนปช็อตที่ตรวจสอบแล้ว"]
    N3["สแนปช็อตที่ตรวจสอบแล้ว"] --> N4["ตรวจสอบ TypeScript ที่สร้างแล้ว"] --> N5["คอมไพล์การทดสอบสัญญา"]
    N2 --> N6["ตรวจสอบความแตกต่าง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[OpenApiContractSnapshotTest.java · L72–79](../../../backend/src/test/java/com/example/wallet/OpenApiContractSnapshotTest.java#L72-L79)

```java
    assertThat(SNAPSHOT)
            .as("Missing %s. Create it with -Dopenapi.snapshot.update=true", SNAPSHOT.toAbsolutePath())
            .exists();
    JsonNode snapshot = normalize(JSON.readTree(readSnapshot()));
    if (!snapshot.equals(current)) {
        throw new AssertionError(describeDiff(snapshot, current));
    }
}
```

Backend test มาตรฐาน snapshot และเปรียบเทียบกับเอกสารปัจจุบัน ความแตกต่างทำให้เกิด assertion ที่อธิบายว่ามีการเปลี่ยนแปลงอะไร Snapshot ที่เปลี่ยนไปสมควรได้รับการทบทวนเพราะการอัปเดตมันจะเปลี่ยน expected contract

[package.json · L15–16](../../../frontend/package.json#L15-L16)

```json
"api:generate": "npx -y openapi-typescript@7.13.0 ../docs/openapi.json -o src/app/core/models/api-schema.d.ts && npx -y openapi-typescript@7.13.0 ../docs/openapi-notification.json -o src/app/core/models/api-notification-schema.d.ts",
"api:check": "npx -y openapi-typescript@7.13.0 ../docs/openapi.json -o src/app/core/models/api-schema.d.ts --check && npx -y openapi-typescript@7.13.0 ../docs/openapi-notification.json -o src/app/core/models/api-notification-schema.d.ts --check && tsc -p tsconfig.contract.json",
```

คำสั่ง generate เขียน definitions คำสั่ง check ตรวจสอบทั้ง API snapshots เทียบกับไฟล์ที่สร้างและรันโครงการ TypeScript contract การตรวจสอบเหล่านี้สามารถจับ definitions ที่ล้าสมัยได้แม้ว่า component test จะใช้ mock response

## วิธีตรวจสอบ

รัน `npm run api:check` ใน `frontend/` เปรียบเทียบ [ตัวกรองเส้นทางส่วนหน้า](../../../.github/workflows/frontend-ci.yml#L7-L15) กับ [การแจ้งเตือน CI](../../../.github/workflows/notification-ci.yml#L7-L17) การเปลี่ยนแปลงเพียงอย่างเดียวใน notification snapshot จะกระตุ้น notification CI แต่ขาดอยู่ในรายการ path ของ frontend

---

ก่อนหน้า · [กฎ ESLint สำหรับสถาปัตยกรรม Angular](eslint-boundaries.md) · ถัดไป · [การทดสอบสัญญาเหตุการณ์ Kafka](event-contracts.md)
