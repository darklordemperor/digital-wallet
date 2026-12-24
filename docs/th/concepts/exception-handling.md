# Controller Advice และการจัดการข้อยกเว้น

[English](../../en/concepts/exception-handling.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · คำขอและข้อผิดพลาด

## ทำไมคำขอที่ผิดสองแบบจึงได้รหัสข้อผิดพลาดต่างกัน?

หัวข้อที่หายไปและจำนวนเงินที่ไม่ถูกต้องต้องการการแก้ไขที่แตกต่างกัน [คำแนะนำ controller](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L58-L59) ที่แบ่งปันเลือกตัวจัดการโดยประเภทข้อยกเว้นเพื่อให้ตัวควบคุมสามารถใช้รูปแบบข้อผิดพลาดเดียวกันโดยไม่ต้องตรรกะการตอบกลับซ้ำซ้อน

```mermaid
flowchart TD
    N0["ความล้มเหลว MVC"] --> N1["หัวข้อที่จำเป็นขาดหาย"] --> N2["MISSING_HEADER"] --> N3["HTTP 400"]
    N0 --> N4["ร่างที่ไม่ถูกต้อง"] --> N5["VALIDATION_ERROR"] --> N3
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[GlobalExceptionHandler.java · L74–88](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L74-L88)

```java
@ExceptionHandler(MethodArgumentNotValidException.class)
ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
    Map<String, String> fieldErrors = new LinkedHashMap<>();
    for (FieldError error : ex.getBindingResult().getFieldErrors()) {
        fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
    }
    ProblemDetail detail = buildProblem(
            HttpStatus.BAD_REQUEST,
            "validation-error",
            "Validation Failed",
            "One or more fields are invalid.",
            "VALIDATION_ERROR",
            request);
    detail.setProperty("errors", fieldErrors);
    return detail;
```

เมื่อการตรวจสอบเนื้อหาทำให้เกิด `MethodArgumentNotValidException` ตัวจัดการจะรวบรวมข้อความแรกสำหรับแต่ละฟิลด์ มันแนบแผนที่นั้นกับคำตอบปัญหาเพื่อให้ UI สามารถระบุอินพุตที่ต้องการความสนใจ

[GlobalExceptionHandler.java · L201–210](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L201-L210)

```java
@ExceptionHandler(MissingRequestHeaderException.class)
ProblemDetail handleMissingHeader(MissingRequestHeaderException ex, HttpServletRequest request) {
    return buildProblem(
            HttpStatus.BAD_REQUEST,
            "missing-header",
            "Missing Request Header",
            "Required header '" + ex.getHeaderName() + "' is missing.",
            "MISSING_HEADER",
            request);
}
```

หัวข้อที่จำเป็นที่ไม่เคยได้รับตามเส้นทางที่แตกต่างกัน ข้อความให้ชื่อหัวข้อ หัวข้อที่มีอยู่แล้วแต่ว่างเปล่าเผชิญข้อจำกัดของตัวเอง ตัวกรองยังสามารถเขียนคำตอบก่อนที่คำแนะนำนี้จะทำงาน

## วิธีตรวจสอบ

เปรียบเทียบ Idempotency-Key ที่หายไปกับหัวข้อที่ถูกต้องและจำนวนเงินเป็นศูนย์ รักษาฟิลด์อื่นให้ถูกต้องและผู้ใช้ผ่านการตรวจสอบสิทธิ์ อ่าน [การทดสอบตัวจัดการ](../../../backend/src/test/java/com/example/wallet/config/web/GlobalExceptionHandlerTest.java) เพื่อดูรายละเอียดข้อยกเว้นที่ไม่คาดคิดใด ๆ ที่ยังคงอยู่นอกการตอบกลับ

---

ก่อนหน้า · [การตรวจข้อมูลด้วย Jakarta Bean Validation](bean-validation.md) · ถัดไป · [การแยกงานส่วนกลางด้วย Spring AOP](spring-aop.md)
