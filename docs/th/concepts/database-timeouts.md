# Timeout ของฐานข้อมูลและข้อผิดพลาดที่ลองใหม่ได้

[English](../../en/concepts/database-timeouts.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การค้นหาและการเชื่อมต่อ PostgreSQL

## ควรรอแถวที่ถูกล็อกนานเท่าไร?

นาฬิกาหลายตัวปกป้องขั้นตอนต่างๆ ของคำขอ การรอการเชื่อมต่อพูล การรอการล็อก และการรอการตอบกลับเครือข่ายเป็นปัญหาที่แตกต่างกัน ค่าระยะเวลาหมดอายุของพวกมันไม่ใช่กำหนดเวลาปลายทางถึงปลายทางแบบเดียว

```mermaid
flowchart TD
    N0["ยืมการเชื่อมต่อ"] --> N1["ประมวลผลคำสั่ง"] --> N2["รอสำหรับล็อกแถว"]
    N2 --> N3["หมดเวลาของล็อก"] --> N4["คำตอบฐานข้อมูลยุ่ง"]
    N1 --> N5["หมดเวลาของคำสั่ง"] --> N4
    N6["เครือข่ายเงียบ"] --> N7["หมดเวลา socket ของไดรเวอร์"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L12–18](../../../backend/src/main/resources/application.yml#L12-L18)

```yaml
data-source-properties:
  # Client-side guard for a silent network (packets dropped, no RST): without it a query waits forever.
  # Kept above statement_timeout so the server-side timeout (-> DATABASE_BUSY) normally fires first.
  socketTimeout: ${DB_SOCKET_TIMEOUT_SECONDS:35}
# Server-side guards for every pooled connection: a runaway query or a lock held by a stuck transaction
# fails (-> 503 DATABASE_BUSY, safe to retry with the same Idempotency-Key) instead of piling up requests.
connection-init-sql: "SET statement_timeout = '${DB_STATEMENT_TIMEOUT:30s}'; SET lock_timeout = '${DB_LOCK_TIMEOUT:5s}'"
```

เบื้องหลังใช้ค่าเริ่มต้นที่เวลาหมดอายุการล็อก 5 วินาที และเวลาหมดอายุคำสั่ง 30 วินาที เวลาหมดอายุซ็อกเก็ต 35 วินาทีเป็นเกราะป้องกันแยกต่างหากสำหรับการเชื่อมต่อแบบเงียบ พูลใช้การตั้งค่า SQL เมื่อสร้างการเชื่อมต่อ

[DatabaseResilienceIntegrationTest.java · L85–103](../../../backend/src/test/java/com/example/wallet/DatabaseResilienceIntegrationTest.java#L85-L103)

```java
try {
    mockMvc.perform(topup(bearer, key))
            .andExpect(status().isServiceUnavailable())
            .andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"))
            .andExpect(jsonPath("$.code").value("DATABASE_BUSY"))
            .andExpect(jsonPath("$.requestId").isNotEmpty());
} finally {
    release.countDown();
    holder.get(10, TimeUnit.SECONDS);
}

mockMvc.perform(topup(bearer, key)).andExpect(status().isCreated());
mockMvc.perform(topup(bearer, key)).andExpect(status().isCreated());
BigDecimal balance = jdbcClient
        .sql("SELECT balance FROM ledger.wallets WHERE id = :id")
        .param("id", walletId)
        .query(BigDecimal.class)
        .single();
assertThat(balance).isEqualByComparingTo("75.00");
```

การทดสอบการผสานรวมถือการล็อกแถว คาดหวัง HTTP 503 พร้อม DATABASE_BUSY และคำแนะนำการลองใหม่ จากนั้นปล่อยการล็อก มันส่งคีย์เติมเงินเดิมอีกครั้งและตรวจสอบเครดิต 75 บาท 1 ครั้ง

## วิธีตรวจสอบ

เปรียบเทียบ [การจำลองความขัดข้องและทดสอบการฟื้นตัว](chaos-testing.md) กับการทดสอบการล็อกนี้ แม้เบราว์เซอร์จะหมดเวลาเป็นอันดับแรก ให้เก็บคีย์การชำระเงินเดิมไว้เพื่อให้เซิร์ฟเวอร์สามารถระบุการลองใหม่ได้

---

ก่อนหน้า · [การใช้ Connection Pool ของ HikariCP](connection-pooling.md) · ถัดไป · [การสร้าง Docker Image แบบหลายขั้น](docker-images.md)
