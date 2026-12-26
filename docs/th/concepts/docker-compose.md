# เครือข่ายของ Docker Compose

[English](../../en/concepts/docker-compose.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · โครงสร้างพื้นฐานและการส่งข้อมูล

## ทำไม Kafka บนเครื่องเดียวกันจึงมีสองที่อยู่?

แอปพลิเคชันที่เริ่มทำงานจากเดสก์ท็อปและแอปพลิเคชันที่ทำงานในคอนเทนเนอร์เห็นเครือข่ายที่แตกต่างกัน ภายในคอนเทนเนอร์ localhost ชี้กลับไปยังคอนเทนชันนั้น บริการ Compose สามารถระบุซึ่งกันและกันด้วยชื่อบริการแทน

```mermaid
flowchart TD
    N0["แอปพลิเคชันโฮสต์"] --> N1["localhost พอร์ต 9092"] --> N2["Kafka"]
    N3["คอนเทนเนอร์ Backend"] --> N4["kafka พอร์ต 29092"] --> N2
    N5["คอนเทนเนอร์การแจ้งเตือน"] --> N4
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[docker-compose.yml · L80–82](../../../docker-compose.yml#L80-L82)

```yaml
# PLAINTEXT (localhost:9092) is for apps on the host; INTERNAL (kafka:29092) for containers on this network.
KAFKA_LISTENERS: PLAINTEXT://:9092,INTERNAL://:29092,CONTROLLER://:9093
KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092,INTERNAL://kafka:29092
```

Kafka บอกให้ไคลเอนต์ทราบว่าจะเชื่อมต่อกลับไปที่ไหนเมื่อไคลเอนต์ขอข้อมูลเมตาดาต้าของ broker ที่อยู่ประกาศต้องสามารถเข้าถึงได้จากเครือข่ายของไคลเอนต์ เพียงมีพอร์ต bootstrap ที่เข้าถึงได้ไม่ได้พิสูจน์ว่าที่อยู่ที่ได้รับกลับมาใช้งานได้

[docker-compose.yml · L128](../../../docker-compose.yml#L128)

```yaml
KAFKA_BOOTSTRAP_SERVERS: kafka:29092
```

คอนเทนเนอร์ฝั่งหลังใช้ผู้รับฟังภายใน ชื่อโฮสต์ฐานข้อมูลคือ postgres ในขณะที่บริการแจ้งเตือนใช้ notification-postgres ฐานข้อมูลแยกกันทำให้แต่ละบริการเป็นเจ้าของสคีมาและการโยกย้ายของตัวเอง

## วิธีตรวจสอบ

เปรียบเทียบ [ภาพรวมระบบ](../../architecture/system-overview.svg) กับไฟล์ Compose สำหรับความล้มเหลวในการเชื่อมต่อให้ค้นหากระบวนการไคลเอนต์ก่อน จากนั้นตรวจสอบว่ากระบวนการนั้นสามารถเข้าถึงชื่อโฮสต์และพอร์ตใดได้

---

ก่อนหน้า · [การแบ่งหน้าด้วย Cursor](cursor-pagination.md) · ถัดไป · [การบันทึกเหตุการณ์ด้วย Transactional Outbox](outbox.md)
