# Servlet Filter และบริบทของคำขอ

[English](../../en/concepts/servlet-filters.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · คำขอและข้อผิดพลาด

## รหัสอ้างอิงเดียวกันติดตามคำขอผ่านหลายชั้นได้อย่างไร?

ตัวกรองสามารถทำงานก่อนและหลังการส่งคำขอผ่านห่วงโซ่ กระเป๋าเงินใช้ขอบเขตนี้เพื่อมอบหมาย ID คำขอให้เร็วพอสำหรับการบันทึกและคำตอบที่ส่งต่อให้แชร์

```mermaid
flowchart TD
    N0["คำขอ HTTP เข้ามา"] --> N1["เลือก ID คำขอ"] --> N2["ตั้งค่าบริบทบันทึกและหัวข้อความตอบกลับ"] --> N3["ต่อเนื่องในสาย"]
    N3 --> N4["การคืนค่าปกติ"] --> N5["ลบ ID"]
    N3 --> N6["Exception"] --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RequestIdFilter.java · L15–20](../../../backend/src/main/java/com/example/wallet/shared/config/RequestIdFilter.java#L15-L20)

```java
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String REQUEST_ID_MDC_KEY = "requestId";
```

ส่วนประกอบขยาย `OncePerRequestFilter` และมีลำดับความสำคัญสูงสุด หัวข้อคือชื่อสาธารณะ คีย์ MDC ระบุรายการในบริบทการบันทึกที่ใช้โดยโค้ดที่ทำงานบนเธรดนี้

[RequestIdFilter.java · L25–35](../../../backend/src/main/java/com/example/wallet/shared/config/RequestIdFilter.java#L25-L35)

```java
String incoming = request.getHeader(REQUEST_ID_HEADER);
String requestId = (incoming != null && !incoming.isBlank() && incoming.length() <= 64)
        ? incoming.trim()
        : "req-" + UUID.randomUUID();
MDC.put(REQUEST_ID_MDC_KEY, requestId);
response.setHeader(REQUEST_ID_HEADER, requestId);
try {
    filterChain.doFilter(request, response);
} finally {
    MDC.remove(REQUEST_ID_MDC_KEY);
}
```

ID เข้ามาที่ไม่เป็นว่างและมีขนาดไม่เกิน 64 ตัวอักษรจะถูกตัดขอบ มิฉะนั้นตัวกรองจะสร้างหนึ่งตัว บล็อก finally ลบค่าแม้ว่าโค้ดภายหลังจะโยน ดังนั้นคำขอถัดไปในเธรดนั้นจึงไม่สามารถสืบทอดได้

## วิธีตรวจสอบ

เปรียบเทียบนี้กับ [Problem Details และรหัสคำขอ](problem-details.md) ติดตามว่าตัวควบคุมการโอนเงินอ่านคีย์เดียวกันอย่างไร ID คำขอใช้สำหรับการสัมพันธ์และไม่สามารถกำหนดตัวตนของผู้ส่ง

---

ก่อนหน้า · [Spring Profile และงานเมื่อเริ่มระบบ](spring-profiles.md) · ถัดไป · [ลำดับ Filter ใน Spring Security](security-filter-chain.md)
