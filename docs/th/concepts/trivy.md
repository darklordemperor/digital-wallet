# การสแกน Repository และ Image ด้วย Trivy

[English](../../en/concepts/trivy.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การตรวจสอบความปลอดภัย

## ทำไมต้องสแกนทั้งซอร์สโค้ดและ Image ที่สร้างเสร็จแล้ว?

รายการแพ็กเกจอธิบายการพึ่งพาของแอปพลิเคชัน ภาพยังประกอบด้วยซอฟต์แวร์จากภาพฐานและกระบวนการสร้าง กระบวนการความปลอดภัยครอบคลุมอินพุตทั้งสองในงานแยกกัน ดังนั้นผลลัพธ์ที่สะอาดของคลังจึงอยู่ร่วมกับผลการค้นหาของภาพได้

```mermaid
flowchart TD
    N0["ตรวจสอบออกจากร้านค้า"] --> N1["การตรวจสอบการพึ่งพาและรหัสลับ"] --> N2["ผลลัพธ์ร้านค้า"]
    N3["ประกอบการก่อสร้าง"] --> N4["รูปภาพฝั่งหลังบ้าน"] --> N5["ผลลัพธ์รูปภาพ"]
    N3 --> N6["รูปภาพการแจ้งเตือน"] --> N5
    N3 --> N7["รูปภาพฝั่งหน้าบ้าน"] --> N5
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[security.yml · L65–71](../../../.github/workflows/security.yml#L65-L71)

```yaml
- name: Trivy repo scan (dependencies + secrets)
  if: ${{ !cancelled() }}
  run: >
    docker run --rm -v "$PWD:/src:ro" aquasec/trivy:0.77.0 fs --offline-scan
    --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 --no-progress
    --ignorefile /src/.trivyignore --scanners vuln,secret
    --skip-dirs /src/frontend/node_modules,/src/backend/target,/src/notification-service/target /src
```

งานระบบไฟล์เปิดใช้งานการตรวจสอบช่องโหว่และข้อมูลลับ มันยกเว้นไดเรกทอรีการพึ่งพาและเป้าหมายที่สร้างและอ่าน [ไฟล์ repository ignore](../../../.trivyignore) เงื่อนไขของมันก็อนุญาตให้ขั้นตอนทำงานหลังจากความล้มเหลวของการตรวจสอบก่อนหน้า เว้นแต่การรันจะถูกยกเลิก

[security.yml · L124–130](../../../.github/workflows/security.yml#L124-L130)

```yaml
- name: Trivy image scan
  run: |
    for image in digital-wallet-backend:latest digital-wallet-notification:latest digital-wallet-frontend:latest; do
      docker run --rm -v /var/run/docker.sock:/var/run/docker.sock -v "$PWD:/src:ro" aquasec/trivy:0.77.0 image \
        --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 --no-progress \
        --ignorefile /src/.trivyignore "$image"
    done
```

ขั้นตอนภาพวนรอบสามภาพแอปพลิเคชันที่สร้าง ตัวกรองช่องโหว่ที่กำหนดเลือกความรุนแรงระดับสูงและวิกฤตและละเลยช่องโหว่ที่ไม่ได้รับการแก้ไข การค้นพบที่ผ่านการตรวจสอบให้รหัสออกที่ล้มเหลว วนรอบสามารถหยุดที่การเรียกใช้ครั้งแรกที่ล้มเหลว

## วิธีตรวจสอบ

อ่านบันทึกงานเพื่อสร้างชื่อภาพที่ประมวลผลจริง ผลลัพธ์ที่ผ่านใช้กับขอบเขตและตัวกรองที่กำหนด มันไม่ได้สร้างว่าทุกการพึ่งพาปราศจากปัญหาที่ทราบ

---

ก่อนหน้า · [Dependabot และ npm audit](dependency-updates.md) · ถัดไป · [การตรวจ Dependency ด้วย OWASP Dependency-Check](dependency-check.md)
