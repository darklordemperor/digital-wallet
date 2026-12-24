# การแยกงานส่วนกลางด้วย Spring AOP

[English](../../en/concepts/spring-aop.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเรียกเมธอดและธุรกรรม

## ระบบจับเวลาการโอนได้อย่างไรแม้รายการล้มเหลว?

Aspect จัดกลุ่มพฤติกรรมที่แบ่งปันกันข้ามการดำเนินการ ที่นี่ annotation เลือกการเรียกเพื่อวัดเวลา Spring ห่อหุ้มบริการที่จัดการไว้ใน proxy ที่รันโค้ดวัดเวลารอบการเรียกวิธีที่ตรงกัน

```mermaid
flowchart TD
    N0["การเรียกใช้แบบมีคำอธิบาย"] --> N1["เริ่มจับเวลา"] --> N2["ดำเนินการต่อ"]
    N2 --> N3["คืนค่า"] --> N4["บันทึกความสำเร็จ"]
    N2 --> N5["Exception"] --> N6["บันทึกข้อผิดพลาด"] --> N7["ส่งต่อข้อผิดพลาดไปยังผู้เรียก"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[ExecutionTimingAspect.java · L40–49](../../../backend/src/main/java/com/example/wallet/shared/config/ExecutionTimingAspect.java#L40-L49)

```java
@Around("@annotation(track)")
public Object time(ProceedingJoinPoint joinPoint, TrackExecutionTime track) throws Throwable {
    long start = System.nanoTime();
    String outcome = "success";
    try {
        return joinPoint.proceed();
    } catch (Throwable ex) {
        outcome = "error";
        throw ex;
    } finally {
```

pointcut เลือกเมธอดที่ติด annotation สำหรับติดตามผลและผูก annotation นั้นกับ track เมื่อเรียก proceed การทำงานจะเข้าสู่ขั้นตอนถัดไป หากเกิด exception ตัว advice จะระบุว่าผลลัพธ์เป็นข้อผิดพลาดและส่ง exception เดิมต่อไป

[ExecutionTimingAspect.java · L50–60](../../../backend/src/main/java/com/example/wallet/shared/config/ExecutionTimingAspect.java#L50-L60)

```java
long elapsed = System.nanoTime() - start;
Timer.builder(METRIC)
        .description("Duration of use-case entry points (includes the transaction commit)")
        .tag("operation", track.value())
        .tag("outcome", outcome)
        .register(registry)
        .record(elapsed, TimeUnit.NANOSECONDS);
long millis = TimeUnit.NANOSECONDS.toMillis(elapsed);
if (millis >= SLOW_THRESHOLD_MS) {
    log.warn("Slow use case {} took {} ms ({})", track.value(), millis, outcome);
}
```

finally block บันทึกเวลาที่ใช้ไปลงใน Micrometer timer พร้อมแท็ก operation และ outcome [ลำดับคำแนะนำ](../../../backend/src/main/java/com/example/wallet/shared/config/ExecutionTimingAspect.java#L20-L28) วาง timer รอบการเสร็จสิ้น transaction การล้มเหลวของ commit จึงอาจปรากฏเป็น error แม้ method body จะ return แล้ว

## วิธีตรวจสอบ

อ่าน [การยืนยันยอดเงินไม่เพียงพอ](../../../backend/src/test/java/com/example/wallet/ExecutionTimingIntegrationTest.java#L65-L74) การยกเว้นการโอนถึง caller และจำนวน error เพิ่มขึ้นครั้งเดียว เปรียบเทียบ [Spring Proxy และการเรียกเมธอดในคลาสเดียวกัน](spring-proxies.md) เพื่อเข้าใจจำนวนตัวอย่าง

---

ก่อนหน้า · [Controller Advice และการจัดการข้อยกเว้น](exception-handling.md) · ถัดไป · [Spring Proxy และการเรียกเมธอดในคลาสเดียวกัน](spring-proxies.md)
