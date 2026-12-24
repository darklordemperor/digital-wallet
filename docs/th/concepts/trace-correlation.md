# ความสัมพันธ์ระหว่าง Request ID กับ Trace ID

[English](../../en/concepts/trace-correlation.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · การติดตามคำขอข้ามบริการ

## ทีมช่วยเหลือควรใช้รหัสอ้างอิงใดตรวจสอบข้อผิดพลาด?

รหัสคำขอช่วยระบุการแลกเปลี่ยน HTTP เฉพาะในบันทึก รหัสติดตามจัดกลุ่มงานข้ามการดำเนินการหลายครั้งที่มีเวลาเรียกว่าสแปน ลูกค้าที่รายงานข้อผิดพลาดสามารถแชร์รหัสอ้างอิงโดยไม่ต้องคัดลอกคำขอทั้งหมด

```mermaid
flowchart TD
    N0["ขอบเขตเซิร์ฟเวอร์ที่ใช้งาน"] --> N1["Trace ID"] --> N2["ส่วนหัวการตอบกลับ"]
    N1 --> N3["การตอบกลับปัญหา"]
    N4["ID คำขอ"] --> N5["ค้นหาบันทึก"] --> N1
    N1 --> N6["ค้นหา Jaeger เมื่อส่งออก"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TraceIdResponseFilter.java · L35–43](../../../backend/src/main/java/com/example/wallet/config/TraceIdResponseFilter.java#L35-L43)

```java
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
    String traceId = traceContextCodec.currentTraceId();
    if (traceId != null) {
        response.setHeader(TRACE_ID_HEADER, traceId);
    }
    chain.doFilter(request, response);
}
```

ตัวกรองอ่านการติดตามปัจจุบันก่อนดำเนินการต่อในโซ่ เพิ่มหัวเรื่องเฉพาะเมื่อมีการติดตาม [Servlet Filter และบริบทของคำขอ](servlet-filters.md) จัดการ `X-Request-Id` แยกกัน ค่าใดไม่ใช่ข้อมูลรับรองการพิสูจน์ตัวตนหรือคีย์การชำระเงินแบบลองใหม่

[TracingPropagationIntegrationTest.java · L93–97](../../../backend/src/test/java/com/example/wallet/TracingPropagationIntegrationTest.java#L93-L97)

```java
    String headerTraceId = result.getResponse().getHeader("X-Trace-Id");
    assertThat(headerTraceId).matches(HEX32);
    JsonNode problem = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(problem.get("traceId").asText()).isEqualTo(headerTraceId);
}
```

การทดสอบการผสานรวมส่งประเภทธุรกรรมที่ไม่ถูกต้อง คาดหวังว่ารหัสติดตามในหัวเรื่อง HTTP จะตรงกับเนื้อหาปัญหา นั่นสร้างความสัมพันธ์ที่ขอบเขตการตอบสนองโดยไม่ต้องใช้ตัวติดตามการทำงาน

## วิธีตรวจสอบ

เปรียบเทียบหัวเรื่องการตอบสนองสองหัวเรื่องบนข้อผิดพลาดของ API ค้นหา [การค้นหา Log ของคำขอด้วย Loki](loki.md) สำหรับรหัสคำขอก่อน หากลิงก์ติดตามไม่มีผลลัพธ์ ให้ตรวจสอบ [การสุ่มเก็บ Trace และส่งออกผ่าน OTLP](trace-export.md) ก่อนนำไปเป็นสาเหตุของการชำระเงินที่หายไป

---

ก่อนหน้า · [การกรองและกำหนดอายุ Log](log-retention.md) · ถัดไป · [การสุ่มเก็บ Trace และส่งออกผ่าน OTLP](trace-export.md)
