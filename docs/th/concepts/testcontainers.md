# Testcontainers และการเชื่อมบริการเข้ากับ Spring

[English](../../en/concepts/testcontainers.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบ Java

## ชุดทดสอบได้ฐานข้อมูลและ Message Broker แยกจากระบบจริงมาจากไหน?

Wallet ใช้ row locks ของ PostgreSQL และ Kafka events สำหรับ integration tests Spring สามารถเริ่ม instance จริงใน Docker containers ที่ใช้แล้วทิ้งและเชื่อมต่อแอปพลิเคชันกับบริการทดสอบเหล่านั้น ฐานข้อมูล wallet ที่ seeded ของนักพัฒนาไม่จำเป็นสำหรับ fixture นี้

```mermaid
flowchart TD
    N0["JUnit เริ่มบริบท Spring"] --> N1["นำเข้าการกำหนดค่าคอนเทนเนอร์"]
    N1 --> N2["PostgreSQL 18"]
    N1 --> N3["Kafka 3.9.2"]
    N2 --> N4["การเชื่อมต่อเซิร์ฟเวอร์ Spring"]
    N3 --> N4 --> N5["ฝึกฝนแอปพลิเคชัน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[TestcontainersConfiguration.java · L10–26](../../../backend/src/test/java/com/example/wallet/TestcontainersConfiguration.java#L10-L26)

```java
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    KafkaContainer kafkaContainer() {
        // JVM image: the native one sometimes segfaults on start, which failed CI runs. 3.9.0 (docker-compose.yml)
        // rejects the listener address that Testcontainers sets.
        return new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.2"));
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));
    }
}
```

แต่ละ bean อธิบาย container ServiceConnection ช่วยให้ Spring อนุมานรายละเอียดการเชื่อมต่อเมื่อ Docker มอบหมายพอร์ต Backend test fixture ใช้ Kafka 3.9.2 อย่างจงใจ คำอธิบายของคอมเมนต์อธิบายปัญหาความเข้ากันได้กับเวอร์ชัน Compose

[TransferIntegrationTest.java · L36–48](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L36-L48)

```java
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TransferIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcClient jdbcClient;
```

TransferIntegrationTest นำเข้าการตั้งค่านั้น เริ่มต้นบริบทแอปพลิเคชัน และรับทั้ง HTTP test client และ JdbcClient การทดสอบสามารถส่งการดำเนินการผ่านชั้นเว็บและตรวจสอบสถานะฐานข้อมูลที่ตามมา

## วิธีตรวจสอบ

เมื่อ Docker ทำงาน ให้รัน `.\mvnw.cmd "-Dtest=TransferIntegrationTest" test` จาก `backend/` หากการตั้งค่าล้มเหลวก่อนการตรวจสอบครั้งแรก ให้ตรวจสอบบันทึกการเริ่มต้นคอนเทนเนอร์และบันทึกการเชื่อมต่อก่อน

---

ก่อนหน้า · [การจำลอง Repository ด้วย Mockito](mockito.md) · ถัดไป · [การทดสอบ Spring Boot ด้วย MockMvc](mockmvc.md)
