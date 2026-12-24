# การส่งต่อ Trace ผ่าน Outbox และ Kafka

[English](../../en/concepts/trace-propagation.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · การติดตามคำขอข้ามบริการ

## งานที่เริ่มหลังส่ง HTTP Response ไปแล้วอยู่ใน Trace เดียวกันได้อย่างไร?

เธรดคำขอเสร็จสิ้นก่อนที่ผู้เผยแพร่พื้นหลังจะทำงานอย่างจำเป็น กระเป๋าดิจิทัลเก็บ W3C `traceparent` กับเหตุการณ์ มันพกพาเวอร์ชัน รหัสติดตาม รหัสสแปนผู้ปกครอง และธงข้ามช่องว่างนั้น

```mermaid
flowchart TD
    N0["ขอบเขตคำขอ"] --> N1["เก็บ traceparent"] --> N2["ผู้เผยแพร่กล่องออก"] --> N3["ช่วงเวลาผู้ผลิตลูก"] --> N4["หัวข้อ Kafka"] --> N5["ผู้รับฟังการแจ้งเตือนที่สังเกตได้"]
    N6["บริบทที่ขาดหายหรือไม่ใช้งานได้"] --> N7["เผยแพร่โดยไม่มีช่วงเวลาลูกนี้"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TraceContextCodec.java · L45–56](../../../backend/src/main/java/com/example/wallet/shared/config/TraceContextCodec.java#L45-L56)

```java
public <T> T runInChildSpan(
        String traceParent, String spanName, BiConsumer<String, String> headerSink, Work<T> body) throws Exception {
    Tracer current = tracer.getIfAvailable();
    Matcher parsed = traceParent == null ? null : W3C.matcher(traceParent);
    if (current == null || parsed == null || !parsed.matches()) {
        return body.run();
    }
    TraceContext parent = current.traceContextBuilder()
            .traceId(parsed.group(1))
            .spanId(parsed.group(2))
            .sampled("01".equals(parsed.group(3)))
            .build();
```

ผู้เผยแพร่ [การติดตามคำขอข้ามบริการด้วย Jaeger](jaeger.md) ไปยัง codec มันสร้างผู้ปกครองใหม่จากค่าที่ตรงกัน หากไม่มีตัวติดตามหรือค่าล้มเหลวการตรวจสอบรูปแบบ งานยังคงทำงานอยู่ การวัดผลเป็นตัวเลือกสำหรับการจัดส่ง

[TraceContextCodec.java · L57–70](../../../backend/src/main/java/com/example/wallet/shared/config/TraceContextCodec.java#L57-L70)

```java
Span span = current.spanBuilder()
        .setParent(parent)
        .name(spanName)
        .kind(Span.Kind.PRODUCER)
        .start();
try (Tracer.SpanInScope ignored = current.withSpan(span)) {
    headerSink.accept(TRACEPARENT, format(span.context()));
    return body.run();
} catch (Exception ex) {
    span.error(ex);
    throw ex;
} finally {
    span.end();
}
```

Producer span มี ID เป็นของตัวเองและเก็บ parent trace ID ไว้ Codec เขียน child context ลง outgoing header ก่อนดำเนินการ send operation ข้อยกเว้นจะทำเครื่องหมายที่ span และส่งต่อไปยัง caller ส่วน finally block จะปิด span

## วิธีตรวจสอบ

เปรียบเทียบ [ค่าที่เก็บไว้และ Kafka header](../../../backend/src/test/java/com/example/wallet/TracingPropagationIntegrationTest.java#L138-L153) การทดสอบคาดหวัง trace ID เดียวกันแต่ค่าสมบูรณ์ต่างกัน [listener การแจ้งเตือน](../../../notification-service/src/main/resources/application.yml#L36-L38) ช่วยเปิดใช้งานการสังเกตการณ์ การตรวจสอบ header เพียงอย่างเดียวไม่สามารถยืนยัน span downstream ที่มองเห็นได้ใน Jaeger

---

ก่อนหน้า · [การสุ่มเก็บ Trace และส่งออกผ่าน OTLP](trace-export.md) · ถัดไป · [PromQL และ Recording Rules](prometheus-recording-rules.md)
