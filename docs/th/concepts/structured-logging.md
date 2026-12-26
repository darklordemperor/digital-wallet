# การเขียน Log แบบมีโครงสร้างด้วย ECS

[English](../../en/concepts/structured-logging.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Log และการเชื่อมโยงคำขอ

## ทีมช่วยเหลือค้นหา Log โดยไม่ต้องอ่านทีละบรรทัดได้อย่างไร?

บันทึกที่มีโครงสร้างแสดงเหตุการณ์เป็นฟิลด์ที่มีชื่อ กระเป๋าเงินเขียน JSON ไปยังคอนโซลโดยใช้ Elastic Common Schema หรือ ECS ตัวรวบรวมสามารถอ่านความรุนแรงได้อย่างอิสระจากคำพูดของข้อความ

```mermaid
flowchart TD
    N0["กรอง API"] --> N1["บันทึกเหตุการณ์"] --> N2["ECS JSON บนคอนโซล"] --> N3["Alloy แยกเลเวล"] --> N4["ล็อกกี้สตรีม"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yml · L56–62](../../../backend/src/main/resources/application.yml#L56-L62)

```yaml
logging:
  structured:
    format:
      console: ecs
  level:
    root: INFO
    com.example.wallet: INFO
```

แบ็กเอนด์เลือก ECS และเปิดใช้งานการบันทึกในระดับ INFO [บริการแจ้งเตือน](../../../notification-service/src/main/resources/application.yml#L55-L60) ใช้รูปแบบคอนโซลเดียวกัน นั่นทำให้ตัวรวบรวมมีเลย์เอาต์ฟิลด์ทั่วไปข้ามแอปพลิเคชัน Java ทั้งสอง

[ApiAccessLogFilter.java · L21–28](../../../backend/src/main/java/com/example/wallet/config/ApiAccessLogFilter.java#L21-L28)

```java
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
    chain.doFilter(request, response);
    if (request.getRequestURI().startsWith("/api/") && !request.isAsyncStarted()) {
        LOG.info("API {} returned {}", request.getMethod(), response.getStatus());
    }
}
```

หลังจากโซ่คืนค่า ตัวกรองบันทึกวิธีการ HTTP และสถานะสำหรับคำขอ API ที่ไม่มีงานแบบอะซิงค์ที่กำลังดำเนินการ ข้อความละเว้น URL เนื้อหา และข้อมูลรับรอง การข้อยกเว้นที่หลุดออกจากโซ่สามารถข้ามบรรทัดนี้ได้ ดังนั้นจึงเป็นการนับที่ไม่สมบูรณ์ของคำขอ

## วิธีตรวจสอบ

อ่าน [ขั้นตอน Alloy JSON](../../../infra/alloy/config.alloy#L29-L39) และค้นหา `log.level` เปรียบเทียบการตอบกลับ API ปกติกับ [การส่งข้อมูลสดด้วย Server-Sent Events](sse.md) ที่เปิดอยู่ การสตรีมสามารถยังคงเป็นแบบอะซิงโครนัสหลังจากตัวกรองส่งคืนค่า

---

ก่อนหน้า · [Histogram และเวลา HTTP ที่เปอร์เซ็นไทล์ 95](http-histograms.md) · ถัดไป · [LogQL และการเลือก Label](logql.md)
