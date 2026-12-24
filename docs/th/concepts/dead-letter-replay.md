# การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ

[English](../../en/concepts/dead-letter-replay.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#kafka-and-event-driven-architecture) · [สารบัญ](../concepts.md#after-the-payment) · การลองใหม่และการกู้คืน

## ส่งเหตุการณ์แจ้งเตือนที่ล้มเหลวซ้ำแล้วจะโอนเงินซ้ำไหม?

เครื่องมือการเล่นซ้ำจะเผยแพร่บันทึก Kafka ใหม่ไปยังหัวข้อเดิม มันไม่เคยเรียก endpoint การโอน HTTP กลุ่มที่สมัครสมาชิกทั้งหมดสามารถเห็นบันทึกใหม่ได้ รวมถึงกลุ่มที่ประมวลผลสำเร็จก่อนแล้ว ID เหตุการณ์ที่เก็บไว้ของพวกมันปกป้องผลกระทบที่มีอยู่

```mermaid
flowchart TD
    N0["ตรวจสอบข้อมูลเมตา"] --> N1["แก้ไขสาเหตุ"] --> N2["เล่นเหตุการณ์เดิมซ้ำ"] --> N3["กลุ่มที่สมัครสมาชิกทั้งหมด"]
    N3 --> N4["ผ่านการประมวลผลแล้ว"] --> N5["ข้ามซ้ำ"]
    N3 --> N6["ล้มเหลวในครั้งก่อนหน้า"] --> N7["พยายามดำเนินการทางธุรกิจอีกครั้ง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[DeadLetters.java · L115–122](../../../infra/kafka/DeadLetters.java#L115-L122)

```java
Set<String> sent = new HashSet<>();
for (ConsumerRecord<byte[], byte[]> record : records) {
    // Each group that failed left its own copy, but sending one reaches all groups.
    if (!sent.add(record.topic() + " " + eventKey(record))) {
        done(consumer, record);
        continue;
    }
    String original = record.topic().substring(0, record.topic().length() - SUFFIX.length());
```

เครื่องมือจะรวมหลายสำเนาที่ล้มเหลวของเหตุการณ์ภายในการรันการเล่นซ้ำโดยใช้หัวข้อและ [คีย์เหตุการณ์](../../../infra/kafka/DeadLetters.java#L137-L140) ชุดในหน่วยความจำคงอยู่สำหรับการเรียกใช้ครั้งนั้น การป้องกันที่ทนทานต่อผลกระทบซ้ำซ้อนเป็นหน้าที่ของ Consumer แต่ละราย

[DeadLetters.java · L123–132](../../../infra/kafka/DeadLetters.java#L123-L132)

```java
// The same partition as before: the producer chooses it by the key.
ProducerRecord<byte[], byte[]> again = new ProducerRecord<>(original, record.key(), record.value());
for (Header header : record.headers()) {
    if (!header.key().startsWith(FAILURE_HEADERS)) {
        again.headers().add(header);
    }
}
producer.send(again).get(10, TimeUnit.SECONDS);
// Only now. If this fails, the event is sent twice, and the consumers skip the second one.
done(consumer, record);
```

ผู้ผลิตนำกลับมาใช้คีย์และค่าและคัดลอกส่วนหัวยกเว้นข้อมูลการล้มเหลวก่อนหน้า มันรอการยืนยันการส่งก่อน [การยืนยันการกู้คืน offset](../../../infra/kafka/DeadLetters.java#L142-L145) การล้มเหลวระหว่างขั้นตอนเหล่านี้อาจทำให้เกิดการเล่นซ้ำครั้งที่สอง ตำแหน่งเดิมและตำแหน่งในสตรีมไม่ได้ถูกกู้คืน

## วิธีตรวจสอบ

อ่าน [ตัวเลือกสคริปต์](../../../scripts/dead-letters.ps1#L21-L29) ก่อนดำเนินการ รายการแสดงข้อมูลเมตา Replay จะเผยแพร่ซ้ำและ Skip จะก้าวหน้าการกู้คืนโดยไม่ต้องส่ง หากละเว้นหัวข้อจะเลือกหัวข้อที่ตรงกันทั้งหมด ทั้งการกระทำที่แก้ไขมีผลต่อบันทึกที่รออยู่และควรปฏิบัติตามการวินิจฉัย

---

ก่อนหน้า · [การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic](dead-letter-topics.md) · ถัดไป · [การติดตามงานค้างของ Kafka Consumer](consumer-lag.md)
