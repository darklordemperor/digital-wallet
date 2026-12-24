# การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic

[English](../../en/concepts/dead-letter-topics.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การลองใหม่และการกู้คืน

## อีเมลที่อ่านไม่ได้หนึ่งฉบับจะขวางข้อความทั้งหมดที่ตามมาไหม?

หัวข้อจดหมายตายจัดเก็บบันทึกที่ล้มเหลวแยกต่างหากเพื่อให้การประมวลผลสามารถดำเนินต่อได้เมื่อการกู้คืนสำเร็จ การทำธุรกรรมทางธุรกิจเดิมอาจได้ commit ไปแล้ว จดหมายตายอธิบายปัญหาการส่งและไม่ย้อนกลับการโอน

```mermaid
flowchart TD
    N0["บันทึกอ่านไม่ได้"] --> N1["ผู้เผยแพร่การกู้คืน"] --> N2["หัวข้อต้นทางบวกด้วยต่อท้าย DLT"]
    N1 --> N3["การกู้คืนสำเร็จ"] --> N4["บันทึกถัดไปสามารถดำเนินการต่อได้"]
    N2 --> N5["ตรวจสอบและแก้ไขสาเหตุ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[KafkaConfig.java · L33–39](../../../notification-service/src/main/java/com/example/notification/config/KafkaConfig.java#L33-L39)

```java
/** The wallet declares its topics as well, so either side can start first. */
@Bean
NewTopics topics(@Value("${notification.kafka-replication-factor:1}") int replicas) {
    return new NewTopics(Stream.of(TRANSFER_COMPLETED_TOPIC, NOTIFICATION_REQUESTED_TOPIC, EMAIL_REQUESTED_TOPIC)
            .flatMap(name -> Stream.of(topic(name, replicas), topic(name + DEAD_LETTER_SUFFIX, replicas)))
            .toArray(NewTopic[]::new));
}
```

บริการแจ้งเตือนประกาศหัวข้อแหล่งที่มาและคู่ของมันด้วยนามสกุล .DLT [ผู้สร้างหัวข้อ](../../../notification-service/src/main/java/com/example/notification/config/KafkaConfig.java#L41-L53) ใช้สามพาร์ติชัน ชื่อจดหมายต้นแบบก็ตรงกับหัวข้อจดหมายตายเช่นกัน ดังนั้นทั้งคู่จึงขอการเก็บรักษาหนึ่งวัน

[NotificationServiceIntegrationTest.java · L201–209](../../../notification-service/src/test/java/com/example/notification/NotificationServiceIntegrationTest.java#L201-L209)

```java
void unreadableEventShouldGoToTheDeadLetterTopicAndNotBlockTheNextOne() throws Exception {
    UUID user = UUID.randomUUID();
    String key = "key"; // the same partition as the readable one after it
    kafkaTemplate.send(EMAIL_REQUESTED, key, "{not json").get(5, TimeUnit.SECONDS);
    send(EMAIL_REQUESTED, UUID.randomUUID(), emailRequested(user, "After"));

    waitUntil(() -> count("mock_emails", user) == 1);
    assertThat(deadLetterKeys(EMAIL_REQUESTED + ".DLT", key)).contains(key);
}
```

การทดสอบนี้ส่ง JSON จดหมายที่ผิดปกติตามด้วยคำขอที่ถูกต้อง ตรวจสอบว่ามีจดหมายที่จัดเก็บและคีย์ที่ล้มเหลวในหัวข้อจดหมายตาย ข้อความถัดไปที่ยังใช้งานได้และข้อความก่อนหน้าที่ถูกกักขังสามารถอยู่ร่วมกันได้

## วิธีตรวจสอบ

เปรียบเทียบ [การประกาศ backend](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L38-L51) สำหรับการเสร็จสิ้นและการย้อนกลับของการโอน ระบุกลุ่มเดิมก่อนตัดสินใจว่าจะ [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](dead-letter-replay.md) หัวข้อร่วมกันสามารถรองรับความล้มเหลวจาก Consumer ที่แตกต่างกัน

---

ก่อนหน้า · [การลองใหม่ของ Listener และการเว้นช่วงคงที่](kafka-retries.md) · ถัดไป · [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](dead-letter-replay.md)
