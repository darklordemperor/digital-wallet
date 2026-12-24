# Problem Details และรหัสคำขอ

[English](../../en/concepts/problem-details.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การรับมือเมื่อ API ขัดข้อง

## ทีมช่วยเหลือจะค้นหาข้อผิดพลาดได้อย่างไรโดยไม่ขอข้อมูลเข้าสู่ระบบของลูกค้า?

เบื้องหลังใช้การตอบกลับปัญหาตาม RFC 9457 สถานะ HTTP ให้หมวดหมู่กว้างๆ รหัสแอปพลิเคชันระบุเงื่อนไข และตัวระบุ request กับ trace ช่วยค้นหากิจกรรมพื้นฐาน

```mermaid
flowchart TD
    N0["ข้อผิดพลาดของโดเมน"] --> N1["ตัวจัดการข้อยกเว้น"] --> N2["ส่วนเนื้อหาปัญหา"]
    N2 --> N3["รหัสสำหรับ UI"]
    N2 --> N4["รหัสคำขอสำหรับบันทึก"]
    N2 --> N5["รหัส Trace เมื่อมี"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[GlobalExceptionHandler.java · L412–426](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L412-L426)

```java
ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, detailMessage);
detail.setType(URI.create(ERROR_TYPE_BASE + slug));
detail.setTitle(title);
detail.setInstance(URI.create(request.getRequestURI()));
detail.setProperty("code", code);
String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
if (requestId != null) {
    detail.setProperty("requestId", requestId);
}
// Set by Micrometer Tracing for the server span; links the error to its distributed trace.
String traceId = MDC.get("traceId");
if (traceId != null && !traceId.isBlank()) {
    detail.setProperty("traceId", traceId);
}
return detail;
```

ผู้สร้างตั้งค่าประเภท หัวข้อ และเส้นทาง request ติดรหัสแอปพลิเคชัน และอ่านตัวระบุความสัมพันธ์จากบริบทการบันทึกข้อมูล ส่วน trace ขึ้นอยู่กับการมีอยู่ของบริบทการติดตาม

[GlobalExceptionHandler.java · L396–403](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L396-L403)

```java
private ResponseEntity<ProblemDetail> serviceUnavailable(
        String slug, String detailMessage, String code, long retryAfterSeconds, HttpServletRequest request) {
    ProblemDetail detail =
            buildProblem(HttpStatus.SERVICE_UNAVAILABLE, slug, "Service Unavailable", detailMessage, code, request);
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds))
            .body(detail);
}
```

สำหรับความไม่พร้อมใช้งานชั่วคราว ตัวจัดการห่อหุ้มโครงสร้างเดิมในคำตอบ 503 พร้อมหัวเรื่อง Retry-After เนื้อหาอธิบายความล้มเหลว ส่วนหัวบอกให้ไคลเอนต์รอตามเวลาที่เซิร์ฟเวอร์กำหนด

## วิธีตรวจสอบ

ติดตาม ID request ไปยัง [การค้นหา Log ของคำขอด้วย Loki](loki.md) และ ID trace ไปยัง [การติดตามคำขอข้ามบริการด้วย Jaeger](jaeger.md) UI แยกสาขาตามรหัสที่เสถียรโดยไม่ต้องแยกวิเคราะห์ข้อความมนุษย์ที่อ่านได้

---

ก่อนหน้า · [Timeout และการเว้นช่วงก่อนส่ง HTTP ซ้ำ](http-retries.md) · ถัดไป · [การลองใหม่และ Dead Letter Topic ใน Kafka](dead-letter.md)
