# การผูกค่ากำหนดกับชนิดข้อมูล

[English](../../en/concepts/spring-properties.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเริ่มระบบและเชื่อมส่วนประกอบ

## ค่ากำหนดกลายเป็นโควตาคำขอได้อย่างไร?

แอปพลิเคชันจัดกลุ่มขีดจำกัดที่เกี่ยวข้องไว้ในบันทึกเดียว Spring จับคู่การตั้งค่าภายนอกกับฟิลด์ของมันระหว่างการเริ่มต้น การผิดพลาดในการตั้งค่าอาจปรากฏขึ้นก่อนที่ลูกค้าจะส่งคำขอ

```mermaid
flowchart TD
    N0["การตั้งค่าภายนอก"] --> N1["Bind rate limit record"]
    N2["ค่าที่ขาดหาย"] --> N3["ใช้ค่าเริ่มต้น"] --> N1
    N1 --> N4["งบประมาณที่เป็นบวก"] --> N5["การกำหนดความปลอดภัย"]
    N1 --> N6["ศูนย์หรือลบ"] --> N7["ปฏิเสธการกำหนดค่า"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[RateLimitProperties.java · L7–19](../../../backend/src/main/java/com/example/wallet/config/RateLimitProperties.java#L7-L19)

```java
@ConfigurationProperties(prefix = "wallet.rate-limit")
public record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("10") int authPerMinute,
        @DefaultValue("30") int refreshPerMinute,
        @DefaultValue("30") int transferPerMinute,
        @DefaultValue("30") int topupPerMinute) {

    public RateLimitProperties {
        if (authPerMinute < 1 || refreshPerMinute < 1 || transferPerMinute < 1 || topupPerMinute < 1) {
            throw new IllegalStateException("wallet.rate-limit.* budgets must be at least 1 per minute");
        }
    }
```

ส่วนต่อหน้าจัดกลุ่มการตั้งค่า ค่าที่ขาดหายไปมีค่าเริ่มต้น รวมถึงการรับรองความถูกต้องสิบคำขอต่อนาที ตัวสร้างคอมแพคตรวจสอบงบประมาณตัวเลขทุกตัว แม้เมื่อ enabled เป็น false

[SecurityConfig.java · L38–45](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L38-L45)

```java
@Configuration
@EnableConfigurationProperties({
    JwtProperties.class,
    RateLimitProperties.class,
    BankCatalogProperties.class,
    PaymentGatewayProperties.class
})
public class SecurityConfig {
```

`@EnableConfigurationProperties` ลงทะเบียนบันทึกพร้อมกับตั้งค่าอื่นๆ จากนั้นการตั้งค่าความปลอดภัยสามารถร้องขอวัตถุแบบมีชนิดเมื่อสร้างโซ่ตัวกรองได้ ค่าที่มีประสิทธิภาพอาจมาจากค่าที่ทับซ้อนจากสิ่งแวดล้อม

## วิธีตรวจสอบ

ติดตาม `transferPerMinute` ไปยัง [`RateLimitFilter`](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java) เปรียบเทียบค่าที่ขาดหายไปกับศูนย์ที่ชัดเจน เฉพาะค่าที่ขาดหายไปเท่านั้นที่รับค่าเริ่มต้น

---

ก่อนหน้า · [วงจรชีวิต Bean และการหยุดระบบ](bean-lifecycle.md) · ถัดไป · [การเลือก Bean ตามเงื่อนไข](conditional-beans.md)
