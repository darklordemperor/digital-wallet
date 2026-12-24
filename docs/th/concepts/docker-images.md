# การสร้าง Docker Image แบบหลายขั้น

[English](../../en/concepts/docker-images.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · Docker และการดูแลระบบขณะทำงาน

## ทำไมตอนเปิดใช้งานระบบจึงไม่ต้องมี Java Compiler หรือ Node.js?

Dockerfiles แยกการประกอบแอปพลิเคชันออกจากบริการมัน A build stage แก้ไขแพ็กเกจและคอมไพล์โค้ด ส่วนที่หลังคัดลอกเฉพาะชิ้นส่วนที่จำเป็นสำหรับการรันบริการ สิ่งนี้ยังเก็บเครื่องมือการก่อสร้างที่ดาวน์โหลดไว้ให้พ้นจากสภาพแวดล้อมการรันเวลาของแอปพลิเคชัน

```mermaid
flowchart TD
    N0["แหล่งที่มา Java และ Maven"] --> N1["การสร้าง JDK"] --> N2["แยกชั้น Spring"] --> N3["ภาพ JRE"]
    N4["แหล่ง Angular และ npm"] --> N5["การสร้าง Node"] --> N6["ไฟล์สถิต"] --> N7["ภาพ nginx"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[Dockerfile · L4–16](../../../backend/Dockerfile#L4-L16)

```dockerfile
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Resolve dependencies first so code changes reuse the cached layer.
COPY .mvn .mvn
COPY mvnw pom.xml ./
# Guard against CRLF line endings from a Windows checkout.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
COPY config config
RUN ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/wallet-0.0.1-SNAPSHOT.jar extract --layers --launcher --destination target/extracted
```

ฝั่งหลังคัดลอก wrapper และ POM ก่อนไฟล์แหล่งที่มาเพื่อให้ Docker สามารถใช้ชั้นการพึ่งพาเมื่อมีเพียงโค้ด Java เท่านั้นที่เปลี่ยนแปลง มันยังทำให้บรรทัดสิ้นสุดของ Windows เป็นมาตรฐาน การแพ็กเกจที่นี่ข้ามการทดสอบ ซึ่ง [CI backend](../../../.github/workflows/backend-ci.yml#L35-L43) รันแยกกัน

[Dockerfile · L4–22](../../../frontend/Dockerfile#L4-L22)

```dockerfile
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund --ignore-scripts
COPY . .
RUN npm run build

# ---- Runtime stage: static files + reverse proxy to the backend ----
FROM nginx:1.29-alpine
# Pick up Alpine security fixes released after the base image was built (Trivy gate in verify-all -Security).
RUN apk upgrade --no-cache
COPY nginx.conf /etc/nginx/conf.d/default.conf
# On its own, because infra/k8s replaces it.
COPY nginx-upstreams.conf /etc/nginx/conf.d/upstreams.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
# Run without root: nginx only needs to write its cache and pid file, and listens above port 1024.
RUN touch /run/nginx.pid && chown -R nginx:nginx /var/cache/nginx /run/nginx.pid
USER nginx
EXPOSE 8080
```

ฝั่งหน้าคอมไพล์ Angular ด้วย Node และคัดลอกผลลัพธ์ของเบราว์เซอร์เข้าไปใน nginx กระบวนการสุดท้ายทำงานในฐานะผู้ใช้ nginx บนพอร์ต 8080 การเปลี่ยนแปลงในแหล่ง Angular ต้องการการก่อสร้างใหม่เพื่อให้ถึงไฟล์สถิตเหล่านี้

## วิธีตรวจสอบ

เปรียบเทียบ [ชั้น runtime ของ Java](../../../backend/Dockerfile#L18-L36) กับขั้นตอนคัดลอกฝั่งหน้า การสร้างภาพที่สำเร็จเป็นการตรวจสอบการแพ็กเกจ การตรวจสอบสุขภาพและการทดสอบเบราว์เซอร์ให้หลักฐานแยกต่างหากว่าภาพเริ่มต้นและให้บริการการตอบสนองที่เป็นประโยชน์

---

ก่อนหน้า · [Timeout ของฐานข้อมูลและข้อผิดพลาดที่ลองใหม่ได้](database-timeouts.md) · ถัดไป · [โปรไฟล์และไฟล์เสริมของ Docker Compose](compose-profiles.md)
