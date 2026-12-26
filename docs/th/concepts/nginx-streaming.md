# การส่ง SSE ผ่าน nginx

[English](../../en/concepts/nginx-streaming.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · nginx และการส่งข้อมูลให้เบราว์เซอร์

## ทำไมแจ้งเตือนที่บันทึกแล้วจึงแสดงช้าในแท็บที่เปิดอยู่?

คำขอกล่องจดหมายจะส่งกลับเอกสารที่สมบูรณ์ การส่งเหตุการณ์แบบเรียลไทม์จะเปิดอยู่และส่งชิ้นส่วนเล็กๆ ตลอดเวลา Proxy ที่รวบรวมผลลัพธ์ก่อนส่งต่ออาจทำให้ชิ้นส่วนเหล่านั้นล่าช้า แม้บริการจะกำลังส่งอยู่

```mermaid
flowchart TD
    N0["กล่องจดหมายถูก commit แล้ว"] --> N1["อัปเดตแบบเรียลไทม์"] --> N2["Spring SSE emitter"] --> N3["ตำแหน่ง stream ของ nginx"] --> N4["เปิดแท็บเบราว์เซอร์"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[nginx.conf · L51–62](../../../frontend/nginx.conf#L51-L62)

```nginx
location = /api/v1/notifications/stream {
    proxy_pass http://notification;
    # An instance that died is noticed quickly, and the request goes to another one.
    proxy_connect_timeout 1s;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_set_header Host $host;
    proxy_set_header X-Request-Id $request_id;
    proxy_buffering off;
    proxy_cache off;
    proxy_read_timeout 1h;
}
```

ตำแหน่ง stream ที่แน่นอนจะเลือกบริการการแจ้งเตือน ปิดการบัฟเฟอร์และ proxy caching และล้าง header การเชื่อมต่อสำหรับ HTTP/1.1 ระยะเวลาอ่านหนึ่งชั่วโมงเกี่ยวข้องกับกิจกรรมที่ไม่มีการอ่านระหว่างอ่าน ไม่ใช่การรับประกันอายุการเชื่อมต่อหนึ่งชั่วโมง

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

บริการจะส่งเหตุการณ์ที่มีชื่อไปยัง emitters ในท้องถิ่นที่สังกัดผู้ใช้เป้าหมาย โดยลบการเชื่อมต่อที่ล้มเหลวระหว่างการส่ง ผู้ใช้ออฟไลน์ยังสามารถอ่านกล่องจดหมายที่ทนทานได้เมื่อเปิดหน้าเว็บอีกครั้ง

## วิธีตรวจสอบ

หากรายการปรากฏขึ้นหลังจากรีเฟรช ให้เปรียบเทียบ stream ที่เปิดของเบราว์เซอร์กับกล่องจดหมายที่เก็บไว้ ตรวจสอบ [การกระจายข้อความด้วย Redis Pub/Sub](redis.md) หากมีอินสแตนซ์การแจ้งเตือนที่สองเกี่ยวข้อง

---

ก่อนหน้า · [การค้นหาบริการและกระจายโหลด](nginx-balancing.md) · ถัดไป · [การเปิดเส้นทาง SPA และแคชในเบราว์เซอร์](spa-routing.md)
