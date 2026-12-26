# การจำกัดคำขอและ HTTP 429

[English](../../en/concepts/rate-limiting.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การรับมือเมื่อ API ขัดข้อง

## ทำไมคำขอที่ถูกต้องจึงอาจต้องรอ?

เบื้องหลังจัดงบประมาณคำขอตามการดำเนินการ ลูกค้าหลายรายบนเครือข่ายเดียวกันอาจใช้อินเทอร์เน็ตเดียวกัน ในขณะที่ลูกค้ารายเดียวสามารถใช้หลายอุปกรณ์ได้ กฎนี้ตัดสินใจว่าตัวจำกัดจะใช้อัตลักษณ์ใด

```mermaid
flowchart TD
    N0["คำขอ"] --> N1["ตรงกับเส้นทาง"]
    N1 --> N2["ไม่มีกฎ"] --> N3["Continue"]
    N1 --> N4["สร้างกฎและคีย์เอกลักษณ์"] --> N5["ใช้โทเค็น"]
    N5 --> N6["Available"] --> N3
    N5 --> N7["รอให้ครบตามกำหนด"] --> N8["HTTP 429"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RateLimitFilter.java · L47–59](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L47-L59)

```java
Rule rule = ruleFor(request.getRequestURI());
if (rule != null) {
    String key = rule.name + ':' + (rule.perUser ? userKey(request) : "ip:" + request.getRemoteAddr());
    long retryAfter = limiter.tryConsume(key, rule.perMinute);
    if (retryAfter > 0) {
        meterRegistry
                .counter("wallet.ratelimit.rejected", "rule", rule.name)
                .increment();
        writeTooManyRequests(request, response, retryAfter);
        return;
    }
}
filterChain.doFilter(request, response);
```

ตัวกรองรวมชื่อกฎกับที่อยู่หรือคีย์ผู้ใช้ การเข้าสู่ระบบ การลงทะเบียน passkey และลิงก์จากอีเมลใช้งบประมาณ auth ร่วมกัน ที่อยู่คือที่อยู่ที่ nginx เห็น สิ่งที่ผู้เรียกเขียนเองใน `X-Forwarded-For` ไม่มีผล การโอนและการเติมเงินมีกฎแยกกันต่อผู้ใช้ [ตารางกฎ](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L62-L79) กำหนดเส้นทางที่ครอบคลุม

[RateLimitFilter.java · L98–104](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L98-L104)

```java
private static void writeTooManyRequests(HttpServletRequest request, HttpServletResponse response, long retryAfter)
        throws IOException {
    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
    response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
```

คำขอที่ถูกปฏิเสธจะส่งกลับความหน่วงเป็นวินาทีผ่าน Retry-After และปัญหาการตอบกลับ ตัวกรองออกก่อนเรียกตัวควบคุม ตัวนับบันทึกชื่อกฎเพื่อให้ผู้ปฏิบัติงานสามารถเห็นงบประมาณใดถูกใช้หมด

## วิธีตรวจสอบ

เปรียบเทียบสิ่งนี้กับ [การล็อกบัญชีชั่วคราว](account-lockout.md) และ [วงเงินโอนรายวัน](daily-limits.md) 429 อธิบายความถี่ของคำขอ ขอบเขตรายวันเกี่ยวข้องกับเงิน THB ที่ส่งทั้งหมด แม้ว่าการชำระเงินแต่ละครั้งจะห่างกันเป็นนาทีก็ตาม

---

ก่อนหน้า · [การประสานคำขอ Refresh ระหว่างแท็บ](refresh-coordination.md) · ถัดไป · [Token Bucket และการใช้โควตาร่วมกัน](token-bucket.md)
