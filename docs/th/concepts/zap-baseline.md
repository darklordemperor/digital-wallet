# การตรวจระบบขณะทำงานด้วย OWASP ZAP

[English](../../en/concepts/zap-baseline.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การตรวจสอบความปลอดภัย

## ทำไมจึงต้องตรวจ HTTP Response หลัง Build เสร็จ?

สแต็ก Compose ในท้องถิ่นให้บริการการตอบกลับจริงผ่านพร็อกซีหน้าเว็บ ขั้นตอนที่ตรวจสอบพื้นฐานของ ZAP ประเมินการตอบกลับที่สังเกตได้ สิ่งนี้อาจเปิดเผยหัวข้อที่ขาดหายไปสำหรับเบราว์เซอร์ที่การพึ่งพาอาศัยกันไม่เคยอธิบาย

```mermaid
flowchart TD
    N0["หน้าบ้านชั่วคราว"] --> N1["การตอบสนอง HTTP ที่สังเกตได้"] --> N2["นโยบายพื้นฐาน"]
    N2 --> N3["เตือนเท่านั้น"] --> N4["รายงานพร้อมใช้งาน"]
    N2 --> N5["การค้นพบที่บล็อก"] --> N6["ล้มเหลวงาน"]
    N2 --> N7["ข้อผิดพลาดในการดำเนินการ"] --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[rules.tsv · L2–8](../../../infra/zap/rules.tsv#L2-L8)

```text
10020	FAIL	(Missing anti-clickjacking header: nginx sends X-Frame-Options)
10021	FAIL	(X-Content-Type-Options missing: nginx sends nosniff)
10038	FAIL	(Content Security Policy header not set: nginx sends a CSP)
10037	FAIL	(Server leaks X-Powered-By)
10036	FAIL	(Server leaks version: server_tokens off)
10063	WARN	(Permissions-Policy header)
10035	IGNORE	(Strict-Transport-Security: local stack is plain HTTP; TLS terminates in front of nginx in production)
```

โปรเจกต์กำหนดสถานะการบล็อกให้กับผลการค้นหาหัวข้อที่เลือก ถือว่าการค้นหา Permissions-Policy เป็นคำเตือน ข้อยกเว้น HSTS มีการบันทึกไว้สำหรับสแต็กท้องถิ่นแบบ plain-HTTP ข้อยกเว้นนี้ไม่จัดหาหลักฐานเกี่ยวกับความกำหนดค่า TLS ที่ติดตั้งแล้ว

[security.yml · L138–147](../../../.github/workflows/security.yml#L138-L147)

```yaml
    code=$?
    echo "ZAP exit code $code (0 clean, 2 warnings only, 1 FAIL rule hit)"
    if [ "$code" -ne 0 ] && [ "$code" -ne 2 ]; then exit 1; fi
- name: Upload ZAP report
  if: always()
  uses: actions/upload-artifact@v4
  with:
    name: zap-report
    path: zap/zap-report.*
    if-no-files-found: ignore
```

กระบวนการทำงานยอมรับผลลัพธ์ที่สะอาดและเฉพาะคำเตือนเท่านั้น รหัสออกอื่นๆ ทำให้ขั้นตอนล้มเหลว มันพยายามอัปโหลดหลักฐาน HTML และ JSON เมื่อมีอยู่ ขั้นตอนที่สร้างภาพก่อนหน้าสามารถหยุดงานก่อนที่การตรวจสอบพื้นฐานจะเริ่มขึ้น

## วิธีตรวจสอบ

เมื่อทบทวนการทำงาน ให้แยกความล้มเหลวของนโยบายออกจากข้อผิดพลาดในการดำเนินการสแกน ผลลัพธ์การตรวจสอบพื้นฐานอธิบายเฉพาะการตอบกลับที่สังเกตได้ กระบวนการทำงานไม่ได้กำหนดขอบเขตการครอบคลุมของทุกหน้าจอที่ผ่านการตรวจสอบหรือการดำเนินการทางธุรกิจ

---

ก่อนหน้า · [การตรวจ Dependency ด้วย OWASP Dependency-Check](dependency-check.md) · ถัดไป · [การจัดเวอร์ชัน Migration ด้วย Flyway](flyway.md)
