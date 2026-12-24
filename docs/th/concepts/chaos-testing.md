# การจำลองความขัดข้องและทดสอบการฟื้นตัว

[English](../../en/concepts/chaos-testing.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบ Java

## ถ้า PostgreSQL ขาดการเชื่อมต่อชั่วคราว การลองใหม่จะเติมเงินซ้ำไหม?

ชุดการผสานรวม chaos วางความขึ้นอยู่กับทดสอบไว้เบื้องหลัง proxy ที่ควบคุมได้ มันสามารถขัดจังหวะการเชื่อมต่อและจากนั้นกู้คืนภายในหนึ่งการทดสอบ สิ่งนี้ทำให้ทีมตรวจสอบทั้งความล้มเหลวที่ลูกค้ามองเห็นและการเคลื่อนไหวของเงินในที่สุด

```mermaid
flowchart TD
    N0["โอนเงินเพิ่ม 75 บาท"] --> N1["ฐานข้อมูลทดสอบใช้งานไม่ได้"] --> N2["HTTP 503 ที่จำกัดขอบเขต"] --> N3["เชื่อมต่อแล้ว"] --> N4["ลองใหม่คีย์เดียวกัน"] --> N5["เล่นซ้ำคีย์เดียวกัน"] --> N6["เครดิตหนึ่งครั้ง 75 บาท"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[ChaosIntegrationTest.java · L139–151](../../../backend/src/test/java/com/example/wallet/ChaosIntegrationTest.java#L139-L151)

```java
void databaseOutageShouldFailFastWith503AndARetryWithTheSameKeyShouldCreditOnce() throws Exception {
    String token = register("chaos-outage");
    String key = "chaos-" + UUID.randomUUID();

    postgresProxy.disable();
    long started = System.nanoTime();
    MockHttpServletResponse failed = topup(token, key, "75.00");
    long elapsedMs = Duration.ofNanos(System.nanoTime() - started).toMillis();

    assertThat(failed.getStatus()).isEqualTo(503);
    assertThat(failed.getHeader("Retry-After")).isNotBlank();
    assertThat(json(failed).get("code").asText()).isEqualTo("SERVICE_UNAVAILABLE");
    assertThat(elapsedMs).as("fails fast instead of hanging").isLessThan(10_000);
```

การทดสอบวัดเวลาที่ใช้ไปและสถานะด้วย มันคาดหวังคำแนะนำในการลองใหม่และรหัสปัญหา service-unavailable ขอบเขตสิบวินาทีเป็นของสถานการณ์นี้ ไม่ใช่เป้าหมายความหน่วงเวลาของงานผลิต

[ChaosIntegrationTest.java · L153–162](../../../backend/src/test/java/com/example/wallet/ChaosIntegrationTest.java#L153-L162)

```java
postgresProxy.enable();
awaitReady();

MockHttpServletResponse first = topup(token, key, "75.00");
MockHttpServletResponse replay = topup(token, key, "75.00");
assertThat(first.getStatus()).isEqualTo(201);
assertThat(replay.getStatus()).as("idempotent replay").isIn(200, 201);
assertThat(json(replay).get("topupId").asText())
        .isEqualTo(json(first).get("topupId").asText());
assertThat(balance(token)).isEqualByComparingTo("75.00");
```

หลังจากกู้คืนการเชื่อมต่อ การทดสอบรอความพร้อมและทำซ้ำคำสั่งด้วยคีย์เดิม ID ของการตอบสนองต้องตรงกัน และยอดเงินสุดท้ายต้องมีการเครดิตหนึ่งครั้ง

## วิธีตรวจสอบ

ดู [สถานการณ์ Redis ช้า](../../../backend/src/test/java/com/example/wallet/ChaosIntegrationTest.java#L181-L202) การหยุดชะงักของฐานข้อมูลและตัวจำกัดอัตราที่เสื่อมสภาพใช้เส้นทางกู้คืนที่แตกต่างกัน ตรวจสอบผลลัพธ์ที่คาดหวังของผู้ใช้สำหรับแต่ละความขึ้นอยู่กับก่อนตีความความล้มเหลว

---

ก่อนหน้า · [การทดสอบคำขอที่เกิดพร้อมกัน](concurrency-tests.md) · ถัดไป · [การซ้อมสำรองและกู้คืนข้อมูล](restore-tests.md)
