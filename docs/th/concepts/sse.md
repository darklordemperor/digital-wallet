# การส่งข้อมูลสดด้วย Server-Sent Events

[English](../../en/concepts/sse.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · โครงสร้างพื้นฐานและการส่งข้อมูล

## ทำไมข้อความแจ้งเตือนจึงปรากฏได้โดยไม่ต้องรีเฟรชหน้า?

เบราว์เซอร์เปิดการเชื่อมต่อ HTTP ระยะยาว บริการการแจ้งเตือนสามารถส่งเหตุการณ์ที่มีชื่อผ่านการเชื่อมต่อดังกล่าวเมื่อรายการกล่องจดหมายใหม่ปรากฏขึ้น แต่ละแท็บที่เปิดสามารถมีการเชื่อมต่อแยกกันสำหรับผู้ใช้เดียวกัน

```mermaid
flowchart TD
    N0["เบราว์เซอร์เชื่อมต่อ"] --> N1["ลงทะเบียน emitter"] --> N2["เหตุการณ์ที่เชื่อมต่อ"]
    N3["อัปเดตกล่องจดหมาย"] --> N4["ค้นหาตัวปล่อยสำหรับผู้ใช้"] --> N5["ส่งไปยังแท็บที่เปิดอยู่"]
    N6["แท็บปิด"] --> N7["ลบตัวปล่อย"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[SseNotificationHub.java · L24–34](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/SseNotificationHub.java#L24-L34)

```java
Runnable cleanup = () -> removeEmitter(userId, emitter);
emitter.onCompletion(cleanup);
emitter.onTimeout(cleanup);
emitter.onError(ex -> cleanup.run());

try {
    emitter.send(SseEmitter.event().name("connected").data("{\"status\":\"connected\"}"));
} catch (IOException ex) {
    cleanup.run();
}
return emitter;
```

บริการลงทะเบียน callback การทำความสะอาดสำหรับการเสร็จสิ้น หมดเวลา และข้อผิดพลาด นอกจากนี้ยังส่งเหตุการณ์ที่เชื่อมต่อ ซึ่งเป็นการยืนยันสตรีม ไม่ใช่การชำระเงินใดๆ

[SseNotificationHub.java · L37–50](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/SseNotificationHub.java#L37-L50)

```java
public void sendToUser(UUID userId, String eventName, String json) {
    CopyOnWriteArrayList<SseEmitter> emitters = emittersByUser.get(userId);
    if (emitters == null || emitters.isEmpty()) {
        return;
    }
    for (SseEmitter emitter : emitters) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(json));
        } catch (IOException | IllegalStateException ex) {
            // The page was closed, maybe at this very moment.
            removeEmitter(userId, emitter);
        }
    }
}
```

การจัดส่งค้นหาการเชื่อมต่อของผู้ใช้เป้าหมายและส่งเหตุการณ์ที่มีชื่อไปยังแต่ละตัว ไม่มีหน้าเว็บที่ใช้งานได้หมายความว่าไม่มีงานสดที่ต้องทำ หากแท็บปิดระหว่างการส่ง ตัวปล่อยของมันจะถูกเอาออก

## วิธีตรวจสอบ

ตรวจสอบแผงเครือข่ายของเบราว์เซอร์ในขณะที่กล่องจดหมายเปิดอยู่ มองหาสตรีมเหตุการณ์ที่เปิดอยู่และเหตุการณ์ transfer-received หลังจากการจำลองการโอน เมื่อออฟไลน์ ให้ใช้กล่องจดหมายที่เก็บไว้เป็นแหล่งความจริง

---

ก่อนหน้า · [การกระจายข้อความด้วย Redis Pub/Sub](redis.md) · ถัดไป · [การเก็บตัวชี้วัดด้วย Prometheus](prometheus.md)
