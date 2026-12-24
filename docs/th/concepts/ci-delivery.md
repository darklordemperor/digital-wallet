# สภาพแวดล้อมชั่วคราวและขอบเขตการส่งมอบ

[English](../../en/concepts/ci-delivery.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · Continuous integration

## เมื่อผ่าน CI แล้ว ระบบจะถูกนำขึ้น Production ทันทีหรือไม่?

กระบวนการ E2E สร้างภาพแอปพลิเคชันและเริ่มสภาพแวดล้อม Compose ชั่วคราวบน runner ของมัน โดยทดสอบแอปพลิเคชันผ่าน frontend proxy กระบวนการทั้งหกที่ตรวจสอบแล้วไม่มีขั้นตอนใดที่ส่งเสริมการปล่อยสู่ staging หรือ production

```mermaid
flowchart TD
    N0["สร้างภาพท้องถิ่น"] --> N1["เริ่ม Compose บน runner"] --> N2["ตรวจสอบ frontend proxy"] --> N3["รันการทดสอบ Browser"] --> N4["รวบรวมข้อมูลวินิจฉัย"] --> N5["ลบสภาพแวดล้อมการทดสอบ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[e2e.yml · L49–61](../../../.github/workflows/e2e.yml#L49-L61)

```yaml
- name: Build images and start the stack
  run: docker compose --profile app up -d --build --wait --wait-timeout 300

- name: Wait for the frontend proxy to reach the API
  run: |
    for _ in $(seq 1 60); do
      code=$(curl -s -o /dev/null -w '%{http_code}' "$PLAYWRIGHT_BASE_URL/api/v1/banks" || true)
      if [ "$code" != "000" ] && [ "$code" != "502" ] && [ "$code" != "503" ]; then
        echo "API reachable (HTTP $code)"; exit 0
      fi
      sleep 2
    done
    echo "API not reachable through the frontend"; exit 1
```

Compose รอการเริ่มต้น ขั้นต่อไปจะขอ endpoint banks ผ่าน frontend และทำ retry กับข้อผิดพลาดในการเชื่อมต่อและคำตอบจาก gateway ที่เลือก เงื่อนไขตรวจสอบความสามารถในการเข้าถึง การทดสอบในเบราว์เซอร์ยังคงต้องตรวจสอบพฤติกรรมจริง

[e2e.yml · L88–94](../../../.github/workflows/e2e.yml#L88-L94)

```yaml
- name: Dump container logs
  if: failure()
  run: docker compose --profile app logs --no-color --tail 300

- name: Stop the stack
  if: always()
  run: docker compose --profile app down -v
```

เมื่อล้มเหลว งานจะรวบรวมผลลัพธ์จาก container ล่าสุด Cleanup ทำงานไม่ว่าผลการทดสอบจะเป็นอย่างไร Flag ของ volume-removal ของมันคือสำหรับ runner แบบ disposable นี้ อย่าคัดลอกคำสั่ง cleanup นั้นไปใช้กับ development stack ที่มีข้อมูลที่คุณต้องการเก็บไว้

## วิธีตรวจสอบ

[สคริปต์ตรวจสอบแบบท้องถิ่น](../../../scripts/verify-all.ps1#L16-L17) อธิบายนโยบาย volume ที่แตกต่างกัน ฐานข้อมูลแสดงสภาพแวดล้อม CI และทดสอบชั่วคราว การติดตั้งใดๆ ที่ทำโดยแพลตฟอร์มภายนอกต้องการหลักฐานแยกต่างหาก

---

ก่อนหน้า · [รายงาน CI และไฟล์สำหรับตรวจสอบข้อผิดพลาด](ci-artifacts.md) · ถัดไป · [การตรวจสอบบนเครื่องด้วย PowerShell](local-verification.md)
