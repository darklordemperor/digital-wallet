# การทดสอบคำขอที่เกิดพร้อมกัน

[English](../../en/concepts/concurrency-tests.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบ Java

## จะทดสอบการใช้เงิน 500 บาทก้อนเดียวกันพร้อมกันสิบครั้งได้อย่างไร?

การขอข้อมูลตามลำดับ 10 ครั้งจะตรวจสอบกฎยอดคงเหลือแต่อาจไม่เปิดเผยปัญหาการแข่งขัน การทดสอบเตรียมตัวงาน 10 คนและปล่อยพร้อมกัน ทุกคำขอใช้คีย์ที่แตกต่างกัน ดังนั้นการกดทับซ้ำจึงไม่สามารถอธิบายผลลัพธ์ได้

```mermaid
flowchart TD
    N0["Ten workers ready"] --> N1["ปลดล็อก latch เริ่มต้น"] --> N2["Ten requests of 100 THB"]
    N2 --> N3["Five accepted"]
    N2 --> N4["Five insufficient funds"]
    N3 --> N5["ตรวจสอบยอดเงินทั้งสอง"]
    N4 --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TransferIntegrationTest.java · L191–206](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L191-L206)

```java
int totalRequests = 10;
CountDownLatch ready = new CountDownLatch(totalRequests);
CountDownLatch start = new CountDownLatch(1);
ExecutorService executor = Executors.newFixedThreadPool(totalRequests);

List<Future<TransferResult>> futures = new ArrayList<>();
int succeeded = 0;
int insufficientCount = 0;
try {
    for (int i = 0; i < totalRequests; i++) {
        String key = "race-" + i + "-" + UUID.randomUUID();
        futures.add(executor.submit(
                transferTask(ready, start, alice.userId(), key, bob.email(), new BigDecimal("100.00"))));
    }
    ready.await();
    start.countDown();
```

ลัตช์พร้อมใช้งานรอให้ตัวงานเสร็จ ลัตช์เริ่มต้นแยกปล่อยพวกมัน บ่อเธรดมีตัวงานเพียงพอที่จะไปถึงจุดกั้น ระบบปฏิบัติการและฐานข้อมูลยังคงกำหนดลำดับการดำเนินการ

[TransferIntegrationTest.java · L224–227](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L224-L227)

```java
assertThat(succeeded).isEqualTo(5);
assertThat(insufficientCount).isEqualTo(5);
assertThat(walletBalance(alice.walletId())).isEqualByComparingTo("0.00");
assertThat(walletBalance(bob.walletId())).isEqualByComparingTo("500.00");
```

ฟิกซ์เริ่มต้นด้วย 500 บาท ผลลัพธ์ที่คาดหวังคือการโอนสำเร็จ 5 ครั้งและการปฏิเสธ 5 ครั้งด้วยยอดคงเหลือ 0 บาทและได้รับ 500 บาท การทดสอบไม่ต้องการคำขอเฉพาะเจาะจงที่จะชนะ

## วิธีตรวจสอบ

เปรียบเทียบ [การโอนย้ายในทิศทางตรงกันข้าม](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L231) และ [การส่งซ้ำ](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L280) สิ่งเหล่านี้ฝึกการเรียงลำดับล็อคและความเป็นเอกลักษณ์ตามลำดับตามลำดับ การผ่านตารางเวลาหนึ่งไม่สามารถพิสูจน์ได้ว่าทุกการสลับที่ที่เป็นไปได้ปลอดภัย

---

ก่อนหน้า · [การทดสอบ Spring Boot ด้วย MockMvc](mockmvc.md) · ถัดไป · [การจำลองความขัดข้องและทดสอบการฟื้นตัว](chaos-testing.md)
