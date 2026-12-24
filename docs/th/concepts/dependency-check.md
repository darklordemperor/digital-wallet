# การตรวจ Dependency ด้วย OWASP Dependency-Check

[English](../../en/concepts/dependency-check.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การตรวจสอบความปลอดภัย

## ทำไมบาง Pull Request จึงไม่มีรายงานตรวจ Dependency ของ Java แบบละเอียด?

Dependency-Check ใช้ฐานข้อมูลช่องโหว่ที่สามารถมีค่าใช้จ่ายสูงในการอัปเดตใหม่ _repository นี้กำหนดตารางเวลาสำหรับงานรายสัปดาห์และเสนอการส่งมอบแบบแมนนวล Pull Request ทั่วไปใช้การตรวจสอบการพึ่งพาอื่น ๆ

```mermaid
flowchart TD
    N0["เหตุการณ์ที่กำหนดเวลาหรือแบบแมนนวล"] --> N1["กู้คืนฐานข้อมูล cache"] --> N2["วิเคราะห์โปรเจกต์ Java"] --> N3["ใช้เกณฑ์ CVSS"] --> N4["อัปโหลดรายงานที่มีอยู่"]
    N5["คำขอ pull ทั่วไป"] --> N6["การตรวจสอบการพึ่งพาอื่นๆ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[security.yml · L73–77](../../../.github/workflows/security.yml#L73-L77)

```yaml
# Weekly and on demand only: the NVD download is slow and often rate limited (HTTP 429) without NVD_API_KEY.
# Trivy and npm audit above check dependencies on every pull request.
dependency-check:
  if: github.event_name == 'schedule' || github.event_name == 'workflow_dispatch'
  runs-on: ubuntu-latest
```

เงื่อนไขระดับงานจำกัดส่วนนี้ของเวิร์กโฟลว์ความปลอดภัย [ขั้นตอนการดำเนินการ](../../../.github/workflows/security.yml#L84-L96) ข้อมูล cache และเรียกโปรไฟล์ Maven ความปลอดภัยสำหรับโครงการ Java ทั้งสองโครงการพร้อมกับการทดสอบและครอบคลุมที่ข้ามไป การทำงาน Java ทั่วไปให้หลักฐานการทดสอบ

[pom.xml · L393–405](../../../backend/pom.xml#L393-L405)

```xml
<groupId>org.owasp</groupId>
<artifactId>dependency-check-maven</artifactId>
<version>13.1.0</version>
<configuration>
	<failBuildOnCVSS>7</failBuildOnCVSS>
	<nvdApiKeyEnvironmentVariable>NVD_API_KEY</nvdApiKeyEnvironmentVariable>
	<suppressionFiles>
		<suppressionFile>${project.basedir}/dependency-check-suppressions.xml</suppressionFile>
	</suppressionFiles>
	<formats>
		<format>HTML</format>
		<format>JSON</format>
	</formats>
```

โปรไฟล์ backend กำหนดเกณฑ์ความล้มเหลว CVSS ที่ 7 และรายงาน HTML และ JSON นอกจากนี้ยังอ้างอิงไฟล์การกดทับ บริการแจ้งเตือนกำหนด [ค่าเกณฑ์ของตัวเอง](../../../notification-service/pom.xml#L248) คะแนนเป็นมาตรการความรุนแรง ไม่ใช่เปอร์เซ็นต์การครอบคลุมการทดสอบ

## วิธีตรวจสอบ

ยืนยันประเภทเหตุการณ์และว่าการเรียกใช้แต่ละครั้งเสร็จสมบูรณ์หรือไม่ จากนั้นตรวจสอบ [รายงานที่อัปโหลด](../../../.github/workflows/security.yml#L97-L105) งานที่ข้ามไป การอัปเดตฐานข้อมูลที่ถูกขัดจังหวะ และการสแกนที่เสร็จสมบูรณ์โดยไม่มีแมตช์ที่บล็อกคือผลลัพธ์ที่แตกต่างกันสามแบบ

---

ก่อนหน้า · [การสแกน Repository และ Image ด้วย Trivy](trivy.md) · ถัดไป · [การตรวจระบบขณะทำงานด้วย OWASP ZAP](zap-baseline.md)
