# การใช้ nginx เป็น Reverse Proxy

[English](../../en/concepts/nginx-proxy.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · nginx และการส่งข้อมูลให้เบราว์เซอร์

## เบราว์เซอร์เรียกแอป Java สองตัวผ่านที่อยู่เดียวกันได้อย่างไร?

ในโปรไฟล์แอป Compose พอร์ต 8088 บนโฮสต์จะเชื่อมถึง nginx บนพอร์ต 8080 ภายในคอนเทนเนอร์ frontend nginx ให้บริการไฟล์ Angular และเลือกบริการสำหรับคำขอ API เบราว์เซอร์สามารถใช้ URL แบบสัมพัทธ์ต่อไปได้

```mermaid
flowchart TD
    N0["เบราว์เซอร์บนพอร์ต 8088"] --> N1["nginx"]
    N1 --> N2["การแจ้งเตือนและกล่องจดหมาย"] --> N3["บริการแจ้งเตือน 8090"]
    N1 --> N4["เส้นทาง API อื่นๆ"] --> N5["Backend 8080"]
    N1 --> N6["ไฟล์คงที่และเส้นทางหน้าเว็บ"] --> N7["Angular"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[nginx.conf · L65–74](../../../frontend/nginx.conf#L65-L74)

```nginx
location ~ ^/api/v1/(?:notifications|mailbox)(?:/|$) {
    proxy_pass http://notification;
    error_page 502 504 = @notification_again;
}
location @notification_again {
    if ($upstream_bytes_sent !~ "^[0 ,:-]*$") {
        return 502;
    }
    proxy_pass http://notification;
}
```

ตำแหน่งการแจ้งเตือนและกล่องจดหมายจะส่งต่อเส้นทางที่ตรงกันไปยัง upstream การแจ้งเตือน โดยส่งโฮสต์ต้นฉบับ ข้อมูลการส่งต่อ และ request ID การส่งแบบเรียลไทม์มี [เส้นทางที่เฉพาะเจาะจงมากขึ้น](../../../frontend/nginx.conf#L64-L75)

[nginx.conf · L96–110](../../../frontend/nginx.conf#L96-L110)

```nginx
# REST API of the wallet. /actuator is intentionally not proxied.
location /api/ {
    proxy_pass http://backend;
    # An instance that is stopping refuses connections, and one that died does not answer. The request then goes to
    # another one. A POST that was already sent is never repeated: the client does that, with its Idempotency-Key.
    error_page 502 504 = @backend_again;
}
# nginx gives up when the list of instances changes while it waits for one that has just gone. Then it may ask again,
# but only if no instance has received a single byte of the request.
location @backend_again {
    if ($upstream_bytes_sent !~ "^[0 ,:-]*$") {
        return 502;
    }
    proxy_pass http://backend;
}
```

เส้นทาง wallet จะส่งต่อคำขอ API อื่นๆ ไปยัง backend ส่วนเติมหน้าของมันจะทิ้ง internal actuator endpoints ไว้ภายนอก API proxy นี้ การส่งต่อสำรองจะตรวจสอบว่า nginx ส่งไบต์คำขอใดๆ ไปยัง upstream หรือไม่ หากส่งแล้ว การส่งต่อสำรองจะส่งกลับ 502 แทนที่จะเล่นซ้ำการชำระเงินที่อาจไปถึง backend แล้ว

## วิธีตรวจสอบ

ติดตามคำขอจาก [การผูกมัดส่วนหน้า](../../../docker-compose.yml#L211-L221) ผ่านตำแหน่งเหล่านี้ หากการอัปเดตกล่องจดหมายหายไป ให้ตรวจสอบการส่งต่อการแจ้งเตือนก่อนมองหา wallet controller

---

ก่อนหน้า · [การอัปเดตทีละชุดและการหยุดระบบอย่างปลอดภัย](rolling-updates.md) · ถัดไป · [การค้นหาบริการและกระจายโหลด](nginx-balancing.md)
