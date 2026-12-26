# การเปิดเส้นทาง SPA และแคชในเบราว์เซอร์

[English](../../en/concepts/spa-routing.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · nginx และการส่งข้อมูลให้เบราว์เซอร์

## ทำไมรีเฟรชแดชบอร์ดภาษาไทยได้ แต่ไฟล์ JavaScript ที่หายไปกลับตอบ 404?

การเข้าเว็บโดยตรงไปยังเส้นทางฝั่งลูกข่ายจะไปถึง nginx ก่อนที่ Angular จะเริ่มทำงาน nginx ต้องส่ง HTML shell ที่ถูกต้องเพื่อให้ Angular แก้ไขเส้นทางได้ การร้องขอ asset ต้องการไฟล์จริง การส่ง HTML แทน JavaScript จะทำให้ซ่อนการติดตั้งที่เสียหาย

```mermaid
flowchart TD
    N0["คำขอจากเบราว์เซอร์"] --> N1["การเลือกเส้นทาง"]
    N1 --> N2["เส้นทางหน้าเว็บภาษาไทย"] --> N3["หน้าหลักภาษาไทย"]
    N1 --> N4["เส้นทางหน้าเว็บอื่นๆ"] --> N5["หน้าหลักค่าเริ่มต้น"]
    N1 --> N6["Asset"] --> N7["ไฟล์หรือ 404"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[nginx.conf · L121–132](../../../frontend/nginx.conf#L121-L132)

```nginx
location ~* \.(?:js|css|woff2?|svg|png|ico)$ {
    try_files $uri =404;
}

# Thai build (Angular i18n, built with subPath "th"): its own index.html for client-side routes.
location /th/ {
    try_files $uri $uri/ /th/index.html;
}

location / {
    try_files $uri $uri/ /index.html;
}
```

ตำแหน่ง asset ตรวจสอบว่ามีไฟล์หรือไม่และส่ง 404 เมื่อหายไป ส่วนต่อหน้าไทยจะ fallback ไปยัง index ของตัวเอง ตำแหน่งสุดท้ายจัดการเส้นทางหน้าอื่นๆ ทั้งสองส่วนสามารถให้บริการไฟล์ที่มีอยู่โดยตรง

[nginx.conf · L6–10](../../../frontend/nginx.conf#L6-L10)

```nginx
map $uri $wallet_cache_control {
    default "no-store";
    ~^/api/ "";
    "~*-[a-z0-9_-]{8}\.(?:js|css|woff2?|svg|png)$" "public, max-age=31536000, immutable";
}
```

แผนที่กำหนดค่าเริ่มต้นเป็น no-store และให้ asset ที่มีการจับคู่และพิมพ์ลายนิ้วมือมีอายุการใช้งานที่คงที่นานขึ้น API requests ถูกยกเว้นจาก header cache ที่แมปไว้ นโยบายนี้แยกจาก [การแคชรายงานของเดือนที่สิ้นสุดแล้ว](caching.md)

## วิธีตรวจสอบ

บน frontend ที่สร้างแล้ว ให้เปรียบเทียบการตอบรับสำหรับ /history, /th/history และไฟล์ .js ที่หายไป ตรวจสอบ Cache-Control บน HTML และบน bundle JavaScript ที่มีการแฮชจริง เปลือกเก่าที่อ้างอิง asset ที่หายไปอาจทำให้การเริ่มต้นเสียหาย

---

ก่อนหน้า · [การส่ง SSE ผ่าน nginx](nginx-streaming.md) · ถัดไป · [Kafka Broker และ KRaft Controller](kafka-kraft.md)
