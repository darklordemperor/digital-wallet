# Spring Profile และงานเมื่อเริ่มระบบ

[English](../../en/concepts/spring-profiles.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเริ่มระบบและเชื่อมส่วนประกอบ

## ทำไมนักพัฒนาจึงมีกระเป๋าเงินตัวอย่างพร้อมใช้เมื่อเริ่มระบบ?

โปรไฟล์ตั้งชื่อสภาพแวดล้อม ตัวสร้างข้อมูล dev ยังต้องการแฟล็กการเปิดใช้งานแยกต่างหาก ทั้งสองเงื่อนไขต้องตรงกันก่อนที่ Spring จะรันคอมโพเนนต์นี้ในช่วงเริ่มต้น

```mermaid
flowchart TD
    N0["โปรไฟล์ Dev"] --> N1["เงื่อนไขทั้งสองตรงกัน"]
    N2["เปิดใช้งานการหว่านเมล็ด"] --> N1 --> N3["Application runner"] --> N4["ขอ Database lock"] --> N5["ตรวจสอบเครื่องหมาย Demo"]
    N6["โปรไฟล์อื่นหรือปิดใช้งาน"] --> N7["Bean seeder ขาดหาย"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[DevDataSeeder.java · L35–38](../../../backend/src/main/java/com/example/wallet/config/DevDataSeeder.java#L35-L38)

```java
@Component
@Profile("dev")
@ConditionalOnProperty(name = "wallet.seed.enabled", havingValue = "true")
public class DevDataSeeder implements ApplicationRunner {
```

`@Profile` เลือก dev `@ConditionalOnProperty` จำกัดการลงทะเบียนเพิ่มเติมด้วยการตั้งค่า seed ที่เปิดใช้งาน `ApplicationRunner` ให้ Spring Boot จุดเข้าใช้งานเพื่อเรียกใช้หลังจากบริบทได้รับการเตรียมไว้แล้ว

[DevDataSeeder.java · L80–94](../../../backend/src/main/java/com/example/wallet/config/DevDataSeeder.java#L80-L94)

```java
public void run(ApplicationArguments args) {
    // Instances that start together: the second one waits, and then finds the data.
    jdbcClient.sql("SET LOCAL lock_timeout = '60s'").update();
    jdbcClient
            .sql("SELECT pg_advisory_xact_lock(:key)")
            .param("key", SEED_LOCK)
            .query()
            .singleRow();
    Integer existing = jdbcClient
            .sql("SELECT COUNT(*) FROM identity.users WHERE email = :email")
            .param("email", DEMO_EMAIL_MARKER)
            .query(Integer.class)
            .single();
    if (existing != null && existing > 0) {
        log.info("Dev mock data already seeded (found {}), skipping.", DEMO_EMAIL_MARKER);
```

กระบวนการสองกระบวนการสามารถปฏิบัติตามเงื่อนไขเดียวกันได้ การล็อกแบบแนะนำระดับธุรกรรมทำให้การรันต้นแบบที่แข่งขันกันรอคิวกัน การสอบถามเครื่องหมายตรวจสอบว่าผู้ใช้ตัวอย่างมีอยู่แล้วก่อนสร้างชุดข้อมูลเริ่มต้น

## วิธีตรวจสอบ

อ่านส่วนที่เหลือของการรันใน [`DevDataSeeder`](../../../backend/src/main/java/com/example/wallet/config/DevDataSeeder.java) เครื่องหมายที่มีอยู่แล้วข้ามการต้นแบบเริ่มต้น แต่โค้ดยังสามารถเพิ่มชื่อเล่นสำหรับฐานข้อมูลตัวอย่างที่เก่ากว่าได้

---

ก่อนหน้า · [การเลือก Bean ตามเงื่อนไข](conditional-beans.md) · ถัดไป · [Servlet Filter และบริบทของคำขอ](servlet-filters.md)
