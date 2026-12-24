# การทดสอบ Spring Boot ด้วย MockMvc

[English](../../en/concepts/mockmvc.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบ Java

## จะรู้ได้อย่างไรว่าเมื่อ API ตอบกลับเป็นข้อผิดพลาด ยอดเงินยังเท่าเดิม?

คำตอบ HTTP บอกให้ไคลเอนต์ทราบว่าเซิร์ฟเวอร์ตัดสินใจอย่างไร การตรวจสอบฐานข้อมูลบอกเราว่าเซิร์ฟเวอร์บันทึกอะไรจริง ๆ การทดสอบการโอนตรวจสอบทั้งสองอย่างหลังจากคำขอพยายามนำกุญแจการชำระเงินกลับมาใช้ใหม่พร้อมรายละเอียดที่เปลี่ยนแปลง

```mermaid
flowchart TD
    N0["MockMvc request"] --> N1["Spring filters และ controller"] --> N2["Transfer use case"] --> N3["PostgreSQL"]
    N2 --> N4["HTTP 409 และ problem code"]
    N3 --> N5["ตรวจสอบยอดเงินคงเหลือและรายการ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferIntegrationTest.java · L111–118](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L111-L118)

```java
mockMvc.perform(post("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.accessToken())
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(conflictingPayload))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));
```

MockMvc ฝึกฝนการจัดการคำขอของ Spring ภายในกระบวนการทดสอบ การทดสอบส่งคำขอ JSON ที่ผ่านการรับรองพร้อมกุญแจการชำระเงินเดิมและโหลดข้อมูลที่ขัดแย้ง แล้วตรวจสอบสถานะ ประเภทสื่อ และรหัสข้อผิดพลาดเฉพาะ

[TransferIntegrationTest.java · L120–130](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L120-L130)

```java
assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("749.50");
assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("250.50");

// Verify 2 ledger entries (TRANSFER_OUT + TRANSFER_IN), 1 audit log, 1 unpublished outbox event
Integer ledgerCount = jdbcClient
        .sql("SELECT COUNT(*) FROM ledger.ledger_entries WHERE reference_type = 'TRANSFER'"
                + " AND reference_id = :id")
        .param("id", transferId)
        .query(Integer.class)
        .single();
assertThat(ledgerCount).isEqualTo(2);
```

การตรวจสอบตรวจสอบยอดคงเหลือที่คาดหวังจากโอนครั้งแรก การสอบถาม JDBC นับรายการในบัญชีแยกประเภทสำหรับ ID การโอนนั้น ร่างข้อผิดพลาดที่ถูกต้องจะไม่เพียงพอหากมีการตัดเงินครั้งที่สองเกิดขึ้นแล้ว

## วิธีตรวจสอบ

เปรียบเทียบนี้กับ [การทดสอบบนเบราว์เซอร์ด้วย Playwright](playwright.md) MockMvc ครอบคลุมการกำหนดเส้นทางและการคงอยู่ของ Spring ที่นี่ ในขณะที่การทดสอบเบราว์เซอร์ยังพบหน้าเว็บ ตัวแทน และตัวควบคุมที่แสดงผล

---

ก่อนหน้า · [Testcontainers และการเชื่อมบริการเข้ากับ Spring](testcontainers.md) · ถัดไป · [การทดสอบคำขอที่เกิดพร้อมกัน](concurrency-tests.md)
